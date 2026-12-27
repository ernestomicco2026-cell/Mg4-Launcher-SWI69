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
 * 1.0.2 aggiunta (punto G): «Modalità officina per tutte le app», chiave comune con MG4 Store. In Settings.Global la
 * chiave «mg4_officina_fino» = ora di fine in millisecondi (UTC, come testo); vuota, 0 o già passata = nessuna officina
 * comune. La scrive solo lo Store: il launcher la legge all'avvio e ne segue i cambi (ContentObserver), e alla scadenza
 * esce da solo. L'officina del launcher (1/3/7 giorni, HomeMode) resta e NON scrive la chiave: il launcher è in officina
 * se è attiva la sua OPPURE quella comune. Nel manifest il meta-data «mg4.officina_comune» = 1 dice allo Store che la
 * seguiamo. Log officina.comune, verifica.officina.
 */
public final class OfficinaComune {
    public static final String KEY = "mg4_officina_fino";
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

    public static synchronized void start(Context ctx) {
        Context c = ctx.getApplicationContext();
        if (started) return;
        started = true;
        main = new Handler(Looper.getMainLooper());
        try {
            c.getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor(KEY), false,
                    new ContentObserver(main) {
                        @Override
                        public void onChange(boolean selfChange) {
                            check(c, "cambio della chiave");
                        }
                    });
        } catch (Throwable e) {
            Diag.error("officina.comune", "ascolto della chiave non registrato: " + e);
        }
        check(c, "avvio");
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    private static String when(long t) {
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(t));
    }

    /** Confronta la chiave con l'ultima vista: inizio, fine o annullamento. Si chiama anche da HomeMode.checkExpiry. */
    public static synchronized void check(Context c, String why) {
        long u = until(c), now = System.currentTimeMillis();
        boolean act = u > now;
        long seen = sp(c).getLong(K_SEEN, 0);
        if (act && seen != u) {
            sp(c).edit().putLong(K_SEEN, u).apply();
            Diag.put("officina.comune", "attiva fino al " + when(u) + " (" + why + ")");
            HomeMode.commonChanged(c, true);
        } else if (!act && seen > 0) {
            sp(c).edit().remove(K_SEEN).apply();
            Diag.put("officina.comune", now >= seen ? "finita (scadenza " + when(seen) + ")" : "annullata dallo Store (" + why + ")");
            HomeMode.commonChanged(c, false);
        }
        if (act && main != null) {   // alla scadenza esce da sola, anche senza un nuovo cambio della chiave
            main.removeCallbacksAndMessages(OfficinaComune.class);
            main.postAtTime(() -> check(c, "scadenza"), OfficinaComune.class,
                    android.os.SystemClock.uptimeMillis() + Math.min(u - now + 1000, 24L * 3600 * 1000));
        }
        HomeMode.verify(c);
    }
}
