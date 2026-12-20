// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 1.0.1 (punto 7a): conto di controllo.retroAvvio diviso per versione. Ogni riga salvata è {@code ora|telecamera|versione}
 * (le righe vecchie, senza versione, valgono come «prima»). Fa ✗ solo quello che è successo con la versione installata;
 * il resto si scrive a parte come «prima di &lt;versione&gt;», senza ✗. Senza Android, provata in tests/test_retro_count.py.
 */
public final class RetroCount {
    public static final long WEEK_MS = 7L * 24 * 3600 * 1000;

    private RetroCount() {
    }

    /** Riga da salvare per un evento. */
    public static String line(long at, String cam, String version) {
        return at + "|" + cam + "|" + version;
    }

    /** [ok, testo] per controllo.retroAvvio. */
    public static Object[] check(String stored, long now, String version, TimeZone tz) {
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.ITALY);
        if (tz != null) f.setTimeZone(tz);
        StringBuilder cur = new StringBuilder(), old = new StringBuilder();
        int nCur = 0, nOld = 0;
        for (String l : (stored == null ? "" : stored).split("\n")) {
            String[] p = l.split("\\|", -1);
            if (p.length < 2) continue;
            long at;
            try {
                at = Long.parseLong(p[0]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (now - at > WEEK_MS) continue;
            String item = f.format(new Date(at)) + " " + p[1];
            if (p.length >= 3 && version.equals(p[2])) {
                nCur++;
                cur.append(cur.length() == 0 ? "" : ", ").append(item);
            } else {
                nOld++;
                old.append(old.length() == 0 ? "" : ", ").append(item);
            }
        }
        String before = nOld == 0 ? "" : " · prima di " + version + ": " + nOld + (nOld == 1 ? " volta" : " volte") + " (" + old + ")";
        if (nCur == 0) {
            return new Object[]{true, "dalla " + version + " il launcher non è mai venuto davanti sopra una telecamera" + before};
        }
        return new Object[]{false, nCur + (nCur == 1 ? " volta" : " volte") + " sopra una telecamera in retromarcia con la " + version
                + ": " + cur + before};
    }
}
