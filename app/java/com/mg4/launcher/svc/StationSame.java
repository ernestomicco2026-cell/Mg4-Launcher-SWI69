// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Locale;

/**
 * 1.0.1 (punto 7b): è la stessa stazione? Per il controllo «Home senza cambio stazione». Senza Android, provata in
 * tests/test_station_same.py.
 * <ul>
 *   <li>FM/AM: conta la frequenza. Il nome RDS che arriva dopo (fm_8760 → fm_easyrock sulla stessa frequenza) non è un
 *   cambio di stazione.</li>
 *   <li>DAB: stesso nome di servizio = stessa stazione, anche se l'identificativo (SId) è cambiato o è arrivato solo
 *   adesso (aggiornamento dell'identificativo). Nomi diversi: stessa stazione solo con lo stesso SId noto.</li>
 * </ul>
 * Formato di una stazione: {@code banda|kHz|SId esadecimale|nome}.
 */
public final class StationSame {
    public static final int AM = 0, FM = 1, DAB = 4;

    private StationSame() {
    }

    public static String id(int band, int khz, long sid, String name) {
        return band + "|" + Math.max(0, khz) + "|" + Long.toHexString(Math.max(0, sid)) + "|" + (name == null ? "" : name);
    }

    /** Esito del confronto: 0 stessa stazione, 1 solo aggiornamento (nome o identificativo), 2 cambio vero. */
    public static int compare(String before, String after) {
        if (before.equals(after)) return 0;
        String[] a = before.split("\\|", -1), b = after.split("\\|", -1);
        if (a.length < 4 || b.length < 4) return 2;
        if (!a[0].equals(b[0])) return 2;   // banda diversa
        int band = parse(a[0]);
        if (band != DAB) {
            int ka = parse(a[1]), kb = parse(b[1]);
            if (ka > 0 && kb > 0) return ka == kb ? 1 : 2;
            return norm(a[3]).equals(norm(b[3])) && !norm(a[3]).isEmpty() ? 1 : 2;
        }
        String na = norm(a[3]), nb = norm(b[3]);
        if (!na.isEmpty() && na.equals(nb)) return 1;   // stesso servizio, identificativo aggiornato
        boolean sidA = !"0".equals(a[2]), sidB = !"0".equals(b[2]);
        if (sidA && sidB && a[2].equals(b[2])) return 1;   // stesso servizio, nome aggiornato
        return 2;
    }

    public static boolean changed(String before, String after) {
        return compare(before, after) == 2;
    }

    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
