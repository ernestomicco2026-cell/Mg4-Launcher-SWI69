// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 1.0.3 (punto 4, ALLEGATO 1 «officina comune», sostituisce il punto G della 1.0.2): una sola officina per tutte le
 * app MG4. Settings.Global «mg4_officina_fino» = ora di fine in millisecondi UTC, come testo (vuota, 0, non numerica o
 * passata = spenta); «mg4_officina_da» = pacchetto di chi l'ha accesa (solo per i log). Qualunque app MG4 e lo Store la
 * accendono e la spengono; il launcher la scrive dalla voce di Impostazioni → Sistema (serve WRITE_SECURE_SETTINGS, che
 * con la firma platform c'è), la legge all'avvio, la segue dal vivo (ContentObserver) e alla scadenza torna com'era da
 * solo. Nel manifest il meta-data «mg4.officina_comune» = 1. Log officina.stato, verifica.officina.
 */
public final class OfficinaComune {
    public static final String KEY = "mg4_officina_fino", KEY_BY = "mg4_officina_da";
    private static final String K_SEEN = "officinaComuneFino";
    private static boolean started;
    private static Handler main;

    private OfficinaComune() {}

    /** Fine dell'officina comune in ms (0 = nessuna). Testo non numerico = nessuna. */
    public static long until(Context c) {
        try {
            String v = android.provider.Settings.Global.getString(c.getContentResolver(), KEY);
            return parse(v);
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Regola senza Android in OfficinaRule (provata in tests). */
    public static long parse(String v) {
        return OfficinaRule.parse(v);
    }

    public static boolean active(Context c) {
        return until(c) > System.currentTimeMillis();
    }

    /** Chi l'ha accesa (facoltativo, solo per i log). */
    public static String by(Context c) {
        try {
            String v = android.provider.Settings.Global.getString(c.getContentResolver(), KEY_BY);
            return v == null ? "" : v.trim();
        } catch (Throwable e) {
            return "";
        }
    }

    /** Il launcher può scrivere la chiave (WRITE_SECURE_SETTINGS concesso dalla firma platform). */
    public static boolean canWrite(Context c) {
        return c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private static volatile boolean observing;

    public static boolean observing() {
        return observing;
    }

    /** Scrive la fine (0 = Termina) e chi l'ha accesa. false = chiave non scrivibile (riga nel log, mai un errore in rosso). */
    public static boolean write(Context c, long until) {
        try {
            if (!canWrite(c)) throw new SecurityException("manca WRITE_SECURE_SETTINGS");
            android.provider.Settings.Global.putString(c.getContentResolver(), KEY_BY, c.getPackageName());
            android.provider.Settings.Global.putString(c.getContentResolver(), KEY, String.valueOf(Math.max(0, until)));
            return true;
        } catch (Throwable e) {
            Diag.put("officina.stato", "chiave comune non scritta (" + e.getClass().getSimpleName() + "): si accende da MG4 Store");
            return false;
        }
    }

    /** 1.0.3 (avvio prima dello sblocco): conto degli accessi rimandati, per verifica.avvioBloccato. */
    public static final LockedBoot BOOT = new LockedBoot();

    /**
     * Osservatore della chiave comune (Settings.Global, leggibile anche prima dello sblocco). Prima dello sblocco è
     * l'unica cosa che si fa: niente preferenze del launcher (memoria CE), niente passaggio dalla vecchia officina.
     */
    public static synchronized void observe(Context ctx) {
        Context c = ctx.getApplicationContext();
        if (main == null) main = new Handler(Looper.getMainLooper());
        if (observing) return;
        try {
            c.getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor(KEY), false,
                    new ContentObserver(main) {
                        @Override
                        public void onChange(boolean selfChange) {
                            int what = BOOT.observer(StartGuard.unlocked(c));
                            if (what == LockedBoot.KEY_ONLY) {
                                Diag.put("officina.stato", "chiave comune cambiata prima dello sblocco (" + (active(c) ? "accesa" : "spenta")
                                        + "): controllo completo allo sblocco");
                                return;
                            }
                            if (what == LockedBoot.FULL) full(c, "cambio della chiave");
                            else if (what == LockedBoot.CHECK) check(c, "cambio della chiave");
                        }
                    });
            observing = true;
        } catch (Throwable e) {
            Diag.put("officina.stato", "ascolto della chiave non registrato: " + e.getClass().getSimpleName());
        }
    }

    /** Servizio di accessibilità collegato: prima dello sblocco solo l'osservatore. */
    public static void connected(Context ctx) {
        observe(ctx);
        if (BOOT.connected(StartGuard.unlocked(ctx), android.os.SystemClock.elapsedRealtime()) == LockedBoot.FULL) full(ctx.getApplicationContext(), "avvio");
        else Diag.put("verifica.avvioBloccato", BOOT.text());
    }

    /** Avvio a utente sbloccato (MainActivity, BootWatcher, servizio allo sblocco): osservatore + controllo completo una volta. */
    public static synchronized void start(Context ctx) {
        Context c = ctx.getApplicationContext();
        if (!StartGuard.unlocked(c)) {   // per sicurezza: chi chiama prima dello sblocco ha solo l'osservatore
            observe(c);
            BOOT.defer("officina comune: avvio chiesto prima dello sblocco");
            return;
        }
        observe(c);
        if (started) return;
        started = true;
        // passaggio e primo controllo una volta sola: se li ha già fatti il servizio collegato a utente sbloccato, niente
        if (BOOT.unlocked(android.os.SystemClock.elapsedRealtime())) full(c, "avvio");
        Diag.put("verifica.avvioBloccato", BOOT.text());
    }

    /** Passaggio dalla vecchia officina + controllo: solo a utente sbloccato. */
    private static void full(Context c, String why) {
        HomeMode.migrate(c);
        check(c, why);
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    private static String when(long t) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(t));
    }

    private static final String K_DAY = "officinaComuneGiorno";

    /** Confronta la chiave con l'ultima vista: accesa, spenta (scaduta o Termina). Una riga per cambio, al più una al giorno mentre è attiva. */
    public static synchronized void check(Context c, String why) {
        if (!StartGuard.unlocked(c)) {   // 1.0.3: prima dello sblocco nessuna preferenza; il controllo completo allo sblocco
            BOOT.defer("officina comune: controllo (" + why + ")");
            return;
        }
        long u = until(c), now = System.currentTimeMillis();
        boolean act = u > now;
        long seen = sp(c).getLong(K_SEEN, 0);
        String da = by(c);
        if (act && seen != u) {
            sp(c).edit().putLong(K_SEEN, u).apply();
            Diag.put("officina.stato", "accesa da " + (da.isEmpty() ? "?" : da) + " fino al " + when(u) + " (" + why + ")");
            if (seen <= 0) HomeMode.commonChanged(c, true);
        } else if (!act && seen > 0) {
            sp(c).edit().remove(K_SEEN).apply();
            Diag.put("officina.stato", "spenta (" + (now >= seen ? "scaduta il " + when(seen) : "Termina da " + (da.isEmpty() ? "?" : da)) + ")");
            HomeMode.commonChanged(c, false);
        } else if (act) {
            String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));
            if (!day.equals(sp(c).getString(K_DAY, ""))) {
                sp(c).edit().putString(K_DAY, day).apply();
                Diag.put("officina.stato", "accesa da " + (da.isEmpty() ? "?" : da) + " fino al " + when(u) + " (controllo del giorno)");
            }
        }
        if (act && main != null) {   // alla scadenza esce da sola, anche senza un nuovo cambio della chiave
            main.removeCallbacksAndMessages(OfficinaComune.class);
            main.postAtTime(() -> check(c, "scadenza"), OfficinaComune.class,
                    android.os.SystemClock.uptimeMillis() + Math.min(u - now + 1000, 24L * 3600 * 1000));
        }
        HomeMode.verify(c);
    }
}
