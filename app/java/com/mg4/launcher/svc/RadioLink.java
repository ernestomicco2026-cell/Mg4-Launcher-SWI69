// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.os.UserManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 1.0.3 (punto 3): collegamento con MG4 Radio (contratto versione 1, da MG4 Radio 0.1.9). Se MG4 Radio è installata
 * con il meta-data mg4.radio_collegamento = 1, stazione, nome già pulito, testo RDS/DLS, preferite e loghi arrivano dal
 * suo provider (sola lettura) e i comandi vanno a lei con un broadcast protetto dal permesso di firma. Senza MG4 Radio,
 * o se il provider non risponde entro 5 s, il launcher fa da solo come prima e riprova al prossimo cambio di sorgente.
 *
 * <p>Letture: ContentObserver su /stato e /preferite (MG4 Radio avvisa a ogni cambio). Scelta di Ernesto (28/12): una
 * rilettura ogni 30 s (tiene MG4 Radio in ascolto, il suo provider legge la radio per 60 s dopo ogni lettura) solo quando
 * la home o la barra mostrano la radio; con un'altra app davanti o la home non visibile, nessuna lettura. Regola in
 * {@link RadioLinkRule}, provata senza Android.</p>
 */
public final class RadioLink {
    private RadioLink() {}

    public static final String PKG = "com.mg4.radio";
    static final String AUTH = "com.mg4.radio.collegamento";
    static final Uri STATO = Uri.parse("content://" + AUTH + "/stato"), PREFERITE = Uri.parse("content://" + AUTH + "/preferite");
    static final String ACTION_CMD = "com.mg4.radio.action.COMANDO", ACTION_ESITO = "com.mg4.radio.action.ESITO";
    static final String RECEIVER = "com.mg4.radio.Comandi";

    /** Stato letto dal provider (una riga). */
    public static final class Stato {
        public String banda = "", nome = "", testo = "", logo = "", genere = "";
        public int frequenza, pty;
        public long sid, eid, indice, canale;
        public boolean playing, preferita, pronta;
        public long readAt;
    }

    public static final class Preferita {
        public int posizione, frequenza;
        public String nome = "", banda = "", logo = "";
        public long sid, eid, indice, canale;
    }

    private static Context app;
    private static Handler bg;
    private static Runnable onChange;
    private static volatile boolean contract, failing, observing;
    private static volatile String reason = "non controllato";
    private static volatile Stato stato;
    private static volatile List<Preferita> preferite = new ArrayList<>();
    private static volatile boolean radioShown;
    private static volatile long lastRead = -1;
    private static int cmdToday;
    private static final Map<String, Bitmap> logoCache = new HashMap<>();
    private static final ExecutorService EX = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mg4-radiolink");
        t.setDaemon(true);
        return t;
    });
    /** Aspetta la lettura (al massimo 5 s) senza fermare il thread della musica del launcher. */
    private static final ExecutorService WAIT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mg4-radiolink-attesa");
        t.setDaemon(true);
        return t;
    });

    /** MediaClient: thread delle letture e chi avvisare quando cambia qualcosa. */
    public static synchronized void start(Context c, Handler worker, Runnable changed) {
        app = c.getApplicationContext();
        bg = worker;
        onChange = changed;
        check("avvio");
    }

    /** Controllo della presenza di MG4 Radio col contratto (all'avvio e a ogni cambio di sorgente). */
    public static synchronized void check(String why) {
        if (app == null) return;
        int v = contractVersion(app);
        boolean had = contract;
        contract = v == RadioLinkRule.CONTRACT;
        if (!contract) {
            stopObserving();
            String r = v < 0 ? "MG4 Radio non installata" : v == 0 ? "MG4 Radio senza collegamento (versione vecchia)" : "contratto " + v + " non conosciuto";
            setFonte("launcher (" + r + ")", r);
            return;
        }
        if (failing && !"cambio di sorgente".equals(why) && !"avvio".equals(why)) return;
        failing = false;
        startObserving();
        readAsync(why);
        if (!had) Diag.put("verifica.collegamentoRadio", "— MG4 Radio col contratto 1 trovata (" + why + "): prima lettura in corso");
    }

    /** Il launcher usa MG4 Radio come fonte (contratto presente e provider che risponde). */
    public static boolean active() {
        return contract && !failing && stato != null && stato.pronta;
    }

    public static Stato stato() {
        return active() ? stato : null;
    }

    public static List<Preferita> preferite() {
        return active() ? preferite : new ArrayList<>();
    }

    /**
     * HomeView: la radio è visibile (home davanti con la radio nel riquadro o nella barra). Solo allora c'è la rilettura
     * ogni 30 s; appena non è più visibile, niente letture.
     */
    public static void setRadioShown(boolean shown) {
        if (radioShown == shown) return;
        radioShown = shown;
        Handler h = bg;
        if (h == null) return;
        h.removeCallbacks(TICK);
        if (shown && contract && !failing) h.postDelayed(TICK, RadioLinkRule.REREAD_MS);
        Diag.put("radio.collegamento.letture", shown ? "radio visibile: rilettura ogni 30 s" : "radio non visibile: nessuna lettura periodica");
    }

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            Handler h = bg;
            if (h == null) return;
            if (RadioLinkRule.reread(contract, failing, radioShown, SystemClock.uptimeMillis() - lastRead)) readAsync("rilettura ogni 30 s");
            if (radioShown && contract && !failing) h.postDelayed(this, RadioLinkRule.REREAD_MS);
        }
    };

    private static void startObserving() {
        if (observing || app == null || bg == null) return;
        try {
            ContentObserver o = new ContentObserver(bg) {
                @Override
                public void onChange(boolean self, Uri uri) {
                    readAsync("avviso di MG4 Radio");
                }
            };
            ContentResolver cr = app.getContentResolver();
            cr.registerContentObserver(STATO, false, o);
            cr.registerContentObserver(PREFERITE, false, o);
            observer = o;
            observing = true;
        } catch (Throwable e) {
            Diag.error("radio.fonte", "osservatore non registrato: " + e);
        }
    }

    private static ContentObserver observer;

    private static void stopObserving() {
        if (!observing || app == null) return;
        try {
            app.getContentResolver().unregisterContentObserver(observer);
        } catch (Throwable ignored) {
        }
        observing = false;
    }

    private static volatile boolean reading;

    /** Lettura di /stato e /preferite in un thread a parte, con 5 s al massimo: poi si torna a fare da soli. */
    static void readAsync(String why) {
        Handler h = bg;
        if (h == null || reading) return;
        reading = true;
        WAIT.execute(() -> {
            long t0 = SystemClock.uptimeMillis();
            Future<Object[]> f = EX.submit(RadioLink::readNow);
            try {
                Object[] r = f.get(RadioLinkRule.TIMEOUT_MS, TimeUnit.MILLISECONDS);
                Stato s = (Stato) r[0];
                @SuppressWarnings("unchecked") List<Preferita> p = (List<Preferita>) r[1];
                if (s == null) throw new IllegalStateException("provider senza risposta (cursor vuoto)");
                s.readAt = System.currentTimeMillis();
                boolean first = stato == null;
                stato = s;
                preferite = p;
                lastRead = SystemClock.uptimeMillis();
                failing = false;
                setFonte(s.pronta ? "MG4 Radio (contratto 1)" : "launcher (MG4 Radio non pronta)", null);
                Diag.put("verifica.collegamentoRadio", (s.pronta ? "✓ fonte MG4 Radio" : "— MG4 Radio collegata ma la radio non è pronta")
                        + " · letta in " + (SystemClock.uptimeMillis() - t0) + " ms (" + why + ")"
                        + " · " + (s.banda.isEmpty() ? "nessuna stazione" : s.banda + " " + (s.banda.equals("FM") ? s.frequenza + " kHz" : "sid " + s.sid))
                        + (s.nome.isEmpty() ? "" : " «" + s.nome + "»") + " · " + (s.playing ? "suona" : "in pausa")
                        + " · logo " + (s.logo.isEmpty() ? "no" : unlocked() ? "sì" : "dopo lo sblocco") + " · preferite " + p.size()
                        + " · osservatore " + (observing ? "sì" : "no") + " · rilettura 30 s " + (radioShown ? "attiva (radio visibile)" : "ferma (radio non visibile)")
                        + " · comandi oggi " + cmdToday);
                if (first) Diag.put("radio.collegamento", "prima lettura riuscita (" + why + ")");
            } catch (Throwable e) {
                f.cancel(true);
                failing = true;
                String m = e instanceof java.util.concurrent.TimeoutException ? "il provider non risponde da 5 s" : String.valueOf(e.getCause() == null ? e : e.getCause());
                setFonte("launcher (" + m + ")", m);
                Diag.put("verifica.collegamentoRadio", "✗ MG4 Radio installata ma " + m + ": il launcher fa da solo, riprova al prossimo cambio di sorgente");
            } finally {
                reading = false;
            }
            Runnable r = onChange;
            Handler hh = bg;
            if (r != null && hh != null) hh.post(r);
        });
    }

    private static Object[] readNow() {
        ContentResolver cr = app.getContentResolver();
        Stato s = null;
        try (Cursor c = cr.query(STATO, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                s = new Stato();
                s.banda = str(c, "banda");
                s.frequenza = (int) lng(c, "frequenza");
                s.sid = lng(c, "sid");
                s.eid = lng(c, "eid");
                s.indice = lng(c, "indice");
                s.canale = lng(c, "canale");
                s.nome = str(c, "nome");
                s.testo = str(c, "testo");
                s.playing = lng(c, "in_riproduzione") == 1;
                s.preferita = lng(c, "preferita") == 1;
                s.logo = str(c, "logo");
                s.genere = str(c, "genere");
                s.pty = (int) lng(c, "pty");
                s.pronta = lng(c, "pronta") == 1;
            }
        }
        List<Preferita> p = new ArrayList<>();
        try (Cursor c = cr.query(PREFERITE, null, null, null, null)) {
            while (c != null && c.moveToNext()) {
                Preferita f = new Preferita();
                f.posizione = (int) lng(c, "posizione");
                f.nome = str(c, "nome");
                f.banda = str(c, "banda");
                f.frequenza = (int) lng(c, "frequenza");
                f.sid = lng(c, "sid");
                f.eid = lng(c, "eid");
                f.indice = lng(c, "indice");
                f.canale = lng(c, "canale");
                f.logo = str(c, "logo");
                p.add(f);
            }
        }
        return new Object[]{s, p};
    }

    /** Logo dal provider (solo dopo lo sblocco; in cache per uri). */
    public static Bitmap logo(String uri) {
        if (uri == null || uri.isEmpty() || app == null || !unlocked()) return null;
        synchronized (logoCache) {
            if (logoCache.containsKey(uri)) return logoCache.get(uri);
        }
        Bitmap b = null;
        try (ParcelFileDescriptor pfd = app.getContentResolver().openFileDescriptor(Uri.parse(uri), "r")) {
            if (pfd != null) b = BitmapFactory.decodeFileDescriptor(pfd.getFileDescriptor());
        } catch (Throwable e) {
            Diag.put("radio.collegamento.logo", "logo non letto: " + e.getClass().getSimpleName());
        }
        synchronized (logoCache) {
            if (logoCache.size() > 80) logoCache.clear();
            logoCache.put(uri, b);
        }
        return b;
    }

    /** «Aggiorna» dei loghi: anche la cache dei loghi presi da MG4 Radio. */
    public static void clearLogos() {
        synchronized (logoCache) {
            logoCache.clear();
        }
    }

    /** Comando a MG4 Radio (broadcast esplicito col permesso). false = contratto non attivo: lo fa il launcher. */
    public static boolean command(Context c, String cmd) {
        return command(c, cmd, null, 0, 0);
    }

    public static boolean command(Context c, String cmd, String banda, int khz, long sid) {
        if (!active() || cmd == null || cmd.isEmpty()) return false;
        try {
            Intent i = new Intent(ACTION_CMD).setClassName(PKG, RECEIVER).putExtra("cmd", cmd)
                    .putExtra("rispondi_a", c.getPackageName()).putExtra("id", cmd + "-" + SystemClock.uptimeMillis());
            if ("sintonizza".equals(cmd)) {
                i.putExtra("banda", banda);
                if ("FM".equals(banda)) i.putExtra("frequenza", khz);
                else i.putExtra("sid", sid);
            }
            c.sendBroadcast(i, RadioLinkRule.PERMISSION);
            cmdToday++;
            Diag.put("radio.collegamento.comando", cmd + ("sintonizza".equals(cmd) ? " " + banda + " " + ("FM".equals(banda) ? khz + " kHz" : "sid " + sid) : "")
                    + " inviato a MG4 Radio · comandi " + cmdToday);
            return true;
        } catch (Throwable e) {
            Diag.error("radio.collegamento.comando", cmd + ": " + e);
            return false;
        }
    }

    /** Esito di un comando (ricevitore registrato da MainActivity/MediaClient col permesso). */
    public static void onEsito(Intent i) {
        Diag.put("radio.collegamento.esito", i.getStringExtra("cmd") + " → " + i.getStringExtra("esito")
                + (i.getStringExtra("motivo") == null ? "" : " (" + i.getStringExtra("motivo") + ")"));
    }

    private static void setFonte(String fonte, String why) {
        String line = "fonte " + fonte;
        if (!line.equals(reason)) {
            reason = line;
            Diag.put("radio.fonte", fonte);
        }
    }

    public static String fonte() {
        return reason;
    }

    /** Versione del contratto nel manifest di MG4 Radio: -1 non installata, 0 senza meta-data. */
    static int contractVersion(Context c) {
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(PKG, PackageManager.GET_META_DATA);
            if (ai.metaData == null) return 0;
            Object v = ai.metaData.get("mg4.radio_collegamento");
            return RadioLinkRule.version(v == null ? null : String.valueOf(v));
        } catch (PackageManager.NameNotFoundException e) {
            return -1;
        } catch (Throwable e) {
            return 0;
        }
    }

    private static boolean unlocked() {
        try {
            UserManager um = (UserManager) app.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Throwable e) {
            return false;
        }
    }

    private static String str(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        if (i < 0 || c.isNull(i)) return "";
        String v = c.getString(i);
        return v == null ? "" : v.trim();
    }

    private static long lng(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        if (i < 0 || c.isNull(i)) return 0;
        try {
            return c.getLong(i);
        } catch (Throwable e) {
            return 0;
        }
    }
}
