// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 0.6.9 (punto 4C, decisione di Ernesto dell'08/12): il pannello rapido della SystemUI (QSPanel, famiglia B: SWI69 e
 * SWI132) non deve richiudersi per colpa del launcher.
 * <p>
 * Dal firmware R45 decompilato (RESOCONTO-SYSTEMUI.md, 5.1): la SystemUI chiude il QSPanel a ogni cambio di app in primo
 * piano (WindowController «onTaskChanged») e a ogni cambio di sorgente audio. Quindi, per 3 s dopo che il pannello si è
 * aperto, il launcher non porta davanti attività e non cambia l'audio da solo: le sue azioni automatiche (ripresa
 * dell'audio, ritorno della home al collegamento del telefono, ripresa dell'app nel riquadro, home all'avvio) si
 * rimandano alla fine dei 3 s con una riga menu.rapido. Le azioni dell'utente non si toccano.
 * <p>
 * Come si sa che è aperto: broadcast com.system.menu.visibility (2 apri, 3 chiudi, 1 alterna; si ascolta soltanto) e,
 * per l'apertura con il dito, un dumpsys mirato «dumpsys window -a QSPanel» (solo lettura, al massimo 300 ms) dopo un
 * evento delle finestre della SystemUI, al massimo uno ogni 2 s.
 * <p>
 * Se il pannello deve chiudersi per un motivo nostro si usa il comando giusto del firmware: broadcast
 * com.system.menu.visibility con visibility = 3 (mai StatusBarManager.collapsePanels/disable: su queste auto non fanno
 * niente). Un solo caso: retromarcia con il pannello aperto (niente deve coprire la telecamera). Log menu.rapido,
 * controllo verifica.menuRapido.
 */
public final class MenuRapido {
    public static final String ACTION = "com.system.menu.visibility";
    static final int TOGGLE = 1, OPEN = 2, CLOSE = 3;
    static final long HOLD_MS = 3000, DUMP_MIN_MS = 2000, STALE_MS = 60_000;

    private static volatile Context app;
    private static volatile Handler h;
    private static volatile boolean open;
    private static volatile long openedAt, lastDumpAt, lastFgAt, lastSourceAt;
    private static volatile String openedBy = "", lastFg = "", lastSource = "", last = "";
    private static volatile int opens, closesByUs, postponed, heldSinceOpen;
    /** Per le prove: ora finta, invio finto del broadcast e dump finto (null = veri). */
    static volatile java.util.function.LongSupplier testNow;
    static volatile java.util.function.Consumer<Intent> testSend;
    static volatile java.util.function.Supplier<Boolean> testDumpOpen;

    private MenuRapido() {}

    static long now() {
        java.util.function.LongSupplier t = testNow;
        return t != null ? t.getAsLong() : SystemClock.uptimeMillis();
    }

    static String clock() {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date());
    }

    /** Dal servizio di accessibilità, una volta per processo. */
    public static synchronized void start(Context c) {
        if (h != null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-menu-rapido");
        t.start();
        h = new Handler(t.getLooper());
        try {
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context x, Intent i) {
                    onBroadcast(i.getIntExtra("visibility", -1));
                }
            }, new IntentFilter(ACTION), null, h);
        } catch (Throwable e) {
            Diag.put("menu.rapido", "broadcast " + ACTION + " non ascoltato (" + e.getClass().getSimpleName() + "): solo il dump delle finestre");
        }
        VehicleEvents.add(new VehicleEvents.Listener() {
            @Override
            public void onGear(int gear, long at) {
                if (gear == 2 && open) close("retromarcia: niente deve coprire la telecamera");
            }
        });
    }

    static void onBroadcast(int v) {
        if (v == OPEN) opened("broadcast visibility = 2");
        else if (v == CLOSE) closed("broadcast visibility = 3");
        else if (v == TOGGLE) {
            // «alterna»: lo stato vero si rilegge con il dump poco dopo
            if (open) closed("broadcast visibility = 1 (alterna)");
            else opened("broadcast visibility = 1 (alterna)");
            Handler hh = h;
            if (hh != null) hh.postDelayed(() -> verify("dopo «alterna»"), 300);
        }
    }

    /** Dal servizio di accessibilità: finestre della SystemUI cambiate (apertura o chiusura con il dito). */
    public static void onSystemUiWindows() {
        Handler hh = h;
        if (hh == null) return;
        long wait = DUMP_MIN_MS - (now() - lastDumpAt);
        hh.removeCallbacks(VERIFY);
        hh.postDelayed(VERIFY, Math.max(0, wait));
    }

    private static final Runnable VERIFY = () -> verify("finestre della SystemUI cambiate");

    static void verify(String why) {
        if (SafetyPause.reverse()) return;   // in retromarcia nessuna lettura
        lastDumpAt = now();
        Boolean vis;
        java.util.function.Supplier<Boolean> td = testDumpOpen;
        if (td != null) vis = td.get();
        else {
            java.util.Map<String, SysWindows.Win> m = SysWindows.quickPanel();
            if (m == null) return;   // lenta o non riuscita: si salta
            SysWindows.Win w = m.get(SysWindows.QS);
            vis = w != null && w.visible;
        }
        if (vis == null) return;
        if (vis && open) openedAt = Math.max(openedAt, now() - HOLD_MS);   // confermato aperto: non è uno stato vecchio
        if (vis && !open) opened("dito o SystemUI (" + why + ")");
        else if (!vis && open) closed("SystemUI (" + why + ")");
    }

    static synchronized void opened(String by) {
        if (open) return;
        open = true;
        openedAt = now();
        openedBy = by;
        opens++;
        heldSinceOpen = 0;
        log("aperto alle " + clock() + " · da " + by + " · per 3 s il launcher non porta davanti app e non cambia l'audio da solo");
    }

    static synchronized void closed(String by) {
        if (!open) return;
        open = false;
        long d = now() - openedAt;
        String cause = "";
        long t = now();
        if (lastFgAt > 0 && t - lastFgAt >= 0 && t - lastFgAt < 1500) cause += " · app davanti cambiata in " + lastFg + " " + (t - lastFgAt) + " ms prima";
        if (lastSourceAt > 0 && t - lastSourceAt >= 0 && t - lastSourceAt < 3000) cause += " · sorgente audio " + lastSource + " " + (t - lastSourceAt) + " ms prima";
        log("chiuso dopo " + d + " ms · da " + by + (cause.isEmpty() ? "" : cause)
                + (heldSinceOpen > 0 ? " · azioni automatiche del launcher rimandate mentre era aperto: " + heldSinceOpen : ""));
    }

    /** Dal servizio di accessibilità: app davanti cambiata (per dire cosa ha chiuso il pannello). */
    public static void onForeground(String pkg) {
        if (pkg == null || pkg.equals(lastFg) && now() - lastFgAt < 500) return;
        lastFg = pkg;
        lastFgAt = now();
    }

    /** Dal MediaClient: sorgente audio cambiata. */
    public static void audioSource(String name) {
        if (name == null || name.equals(lastSource)) return;
        lastSource = name;
        lastSourceAt = now();
    }

    /**
     * Pannello rapido aperto (ultimo stato noto). Se nessuna lettura lo conferma da più di 60 s si considera chiuso: uno
     * stato rimasto «aperto» per una chiusura non vista non deve bloccare la nostra tendina.
     */
    public static boolean isOpen() {
        return open && now() - openedAt < STALE_MS;
    }

    /**
     * Per le azioni AUTOMATICHE del launcher (attività portate davanti, cambi di audio): 0 = si può fare adesso, altrimenti
     * quanti ms aspettare (fine dei 3 s dall'apertura del pannello). Scrive una riga menu.rapido con l'azione rimandata.
     */
    public static long holdMs(String what) {
        if (!open) return 0;
        long since = now() - openedAt;
        if (since < 0 || since >= HOLD_MS) return 0;   // orologio strano o 3 s passati: nessuna attesa
        long left = HOLD_MS - since;
        postponed++;
        heldSinceOpen++;
        log("rimandato di " + left + " ms: " + what + " (pannello rapido aperto da " + (HOLD_MS - left) + " ms)");
        return left + 50;
    }

    /** Chiusura per un motivo nostro: broadcast com.system.menu.visibility = 3, il comando del firmware. */
    static void close(String why) {
        Context c = app;
        if (c == null || !open) return;
        Intent i = new Intent(ACTION).putExtra("visibility", CLOSE);
        try {
            java.util.function.Consumer<Intent> ts = testSend;
            if (ts != null) ts.accept(i);
            else c.sendBroadcast(i);
            closesByUs++;
            closed("launcher con " + ACTION + " = 3 (" + why + ")");
        } catch (Throwable e) {
            log("chiusura non riuscita (" + e.getClass().getSimpleName() + ") · perché: " + why);
        }
    }

    private static void log(String s) {
        last = s;
        Diag.put("menu.rapido", s);
    }

    /** verifica.menuRapido: [ok, testo]. */
    public static Object[] check(Context c) {
        if (h == null) return new Object[]{false, "non attivo: servizio di accessibilità non ancora partito"};
        return new Object[]{true, "ascolto attivo (" + ACTION + " e dumpsys mirato del QSPanel) · adesso " + (open ? "aperto" : "chiuso")
                + " · aperture viste " + opens + " · azioni del launcher rimandate " + postponed + " · chiusure nostre " + closesByUs
                + (last.isEmpty() ? "" : " · ultima: " + last)};
    }

    /** Per le prove. */
    static synchronized void resetForTest(Context c, Handler hh) {
        app = c;
        h = hh;
        open = false;
        openedAt = lastDumpAt = lastFgAt = lastSourceAt = 0;
        openedBy = lastFg = lastSource = last = "";
        opens = closesByUs = postponed = heldSinceOpen = 0;
    }
}
