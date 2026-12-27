// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * 1.0.2 (punto 9, issue SWI69 #13): STUDIO IN SOLA LETTURA dei due tasti ★ del volante e del tasto SOS («salvavita»).
 * Nessun comando, nessuna impostazione scritta, nessun tasto preso. Fatti del firmware R45 (resoconto in
 * studio-tasti-volante.md):
 * <ul>
 *   <li>funzione dei tasti ★: Settings.System «star_key_function» (sinistro) e «right_star_key_function» (destro),
 *   scritte da CarAdapterService (CarAdapterVendorClusterManager.refineLeftKeyFunction) dalla proprietà del quadro
 *   0x21407B19 (557873945): sulle EH32 2 → recupero di energia (4), 3 → modalità di guida (5), 4 → telecamera (3);</li>
 *   <li>pressioni: i tasti del volante arrivano come broadcast «com.saic.keyevent.hardkey.report» (extra keycode, down,
 *   longpress) che SystemUI ascolta; ★ sinistro 42, ★ destro 43 (KEYCODE_SWC_SCREEN_LEFT/RIGHT_STAR);</li>
 *   <li>SOS/eCall: il tasto è della TBox, non di Android. Android ne vede solo lo stato: ICarStateService.getEcallState
 *   (CarAdapterService, servizio 11, codice 4; 1 attivo, 0 no), che l'app ECall usa per la sua finestra.</li>
 * </ul>
 * Righe studio.tastiStella e studio.salvavita solo quando arriva un evento o cambia qualcosa.
 */
public final class WheelKeyStudy {
    static final String STAR = "star_key_function", RIGHT_STAR = "right_star_key_function";
    static final String KEY_ACTION = "com.saic.keyevent.hardkey.report";
    static final int KEY_LEFT_STAR = 42, KEY_RIGHT_STAR = 43;
    private static boolean started;
    private static String lastStar = "", lastSos = "";

    private WheelKeyStudy() {
    }

    public static synchronized void start(Context c) {
        if (started) return;
        started = true;
        Context app = c.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        logFunctions(app, "avvio");
        try {
            ContentObserver o = new ContentObserver(h) {
                @Override
                public void onChange(boolean self) {
                    logFunctions(app, "funzione cambiata");
                }
            };
            app.getContentResolver().registerContentObserver(Settings.System.getUriFor(STAR), false, o);
            app.getContentResolver().registerContentObserver(Settings.System.getUriFor(RIGHT_STAR), false, o);
        } catch (Throwable e) {
            Diag.put("studio.tastiStella", "osservatore delle impostazioni non registrato: " + e.getClass().getSimpleName());
        }
        try {
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent i) {
                    if (i == null) return;
                    int k = i.getIntExtra("android.intent.extra.hardkey.keycode", -1);
                    if (k != KEY_LEFT_STAR && k != KEY_RIGHT_STAR) return;   // solo i ★: degli altri tasti non si scrive niente
                    boolean down = i.getBooleanExtra("android.intent.extra.hardkey.down", false);
                    boolean longPress = i.getBooleanExtra("android.intent.extra.hardkey.longpress", false);
                    Diag.put("studio.tastiStella", "evento: ★ " + (k == KEY_LEFT_STAR ? "sinistro" : "destro") + " (" + k + ") "
                            + (down ? "premuto" : "rilasciato") + (longPress ? ", pressione lunga" : "") + " · funzione "
                            + functionName(read(ctx, k == KEY_LEFT_STAR ? STAR : RIGHT_STAR)) + " · solo ascolto, nessun comando");
                }
            }, new IntentFilter(KEY_ACTION));
        } catch (Throwable e) {
            Diag.put("studio.tastiStella", "ascolto dei tasti non registrato: " + e.getClass().getSimpleName());
        }
    }

    private static void logFunctions(Context c, String why) {
        String line = "★ sinistro " + functionName(read(c, STAR)) + " · ★ destro " + functionName(read(c, RIGHT_STAR))
                + " (Settings.System " + STAR + " / " + RIGHT_STAR + ") · solo lettura";
        synchronized (WheelKeyStudy.class) {
            if (line.equals(lastStar)) return;
            lastStar = line;
        }
        Diag.put("studio.tastiStella", why + " · " + line);
    }

    static int read(Context c, String key) {
        try {
            return Settings.System.getInt(c.getContentResolver(), key, -1);
        } catch (Throwable e) {
            return Integer.MIN_VALUE;
        }
    }

    /** Valori di CarHardKey (firmware R45). */
    static String functionName(int v) {
        switch (v) {
            case Integer.MIN_VALUE: return "non letta";
            case -1: return "-1 (nessuna)";
            case 1: return "1 (Hi Board)";
            case 2: return "2 (apre CarPlay/Android Auto)";
            case 3: return "3 (telecamera)";
            case 4: return "4 (recupero di energia)";
            case 5: return "5 (modalità di guida)";
            case 6: return "6 (sorgente audio)";
            case 15: return "15 (impostazioni auto)";
            case 16: return "16 (alimentazione)";
            default: return v + " (sconosciuta)";
        }
    }

    /** Dal giro di VehicleClient: stato eCall (1 attivo, 0 no, altro non leggibile). */
    static void ecall(int v, String err) {
        String line = err != null ? "stato eCall non letto: " + err
                : "stato eCall " + v + (v == 1 ? " = chiamata di emergenza ATTIVA" : v == 0 ? " = non attiva" : " = valore sconosciuto")
                + " (ICarStateService.getEcallState, servizio 11, codice 4) · il tasto SOS è della TBox: nessun comando, mai";
        synchronized (WheelKeyStudy.class) {
            if (line.equals(lastSos)) return;
            lastSos = line;
        }
        Diag.put("studio.salvavita", line);
    }
}
