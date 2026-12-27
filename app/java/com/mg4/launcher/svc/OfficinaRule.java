// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto G): lettura della chiave comune «mg4_officina_fino» (ora di fine in ms UTC, come testo). Vuota,
 * 0, testo non numerico o già passata = nessuna officina comune. Senza Android, provata in tests.
 */
public final class OfficinaRule {
    private OfficinaRule() {}

    public static long parse(String v) {
        if (v == null) return 0;
        try {
            long t = Long.parseLong(v.trim());
            return t > 0 ? t : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean active(String v, long nowMs) {
        return parse(v) > nowMs;
    }

    /** In officina se è attiva quella del launcher OPPURE quella comune. */
    public static boolean inOfficina(boolean own, boolean common) {
        return own || common;
    }
}
