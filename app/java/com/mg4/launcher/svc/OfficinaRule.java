// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * Lettura della chiave comune «mg4_officina_fino» (ora di fine in ms UTC, come testo). Vuota, 0, testo non numerico o
 * già passata = officina spenta. 1.0.3: c'è solo l'officina comune (regola dei 4 launcher). Senza Android, provata in tests.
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

    /**
     * 1.0.3 (punto 4): passaggio dalla vecchia officina del launcher. Ritorna la fine da scrivere nella chiave comune, 0
     * se non va scritta (vecchia già scaduta, oppure la comune finisce più tardi).
     */
    public static long migrateTo(long ownUntil, long commonUntil, long nowMs) {
        if (ownUntil <= nowMs) return 0;
        return ownUntil > commonUntil ? ownUntil : 0;
    }
}
