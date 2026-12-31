// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.3 (punto 3): regole del collegamento con MG4 Radio, senza Android (prove in tests/java, V103Check). */
public final class RadioLinkRule {
    private RadioLinkRule() {}

    public static final int CONTRACT = 1;
    public static final long TIMEOUT_MS = 5000;
    /** Scelta di Ernesto (28/12): rilettura ogni 30 s, solo con la radio visibile nella home o nella barra. */
    public static final long REREAD_MS = 30000;
    public static final String PERMISSION = "com.mg4.radio.permission.COLLEGAMENTO";

    /** Valore del meta-data mg4.radio_collegamento (Android lo salva come numero): versione, 0 se assente o strano. */
    public static int version(String raw) {
        if (raw == null) return 0;
        String v = raw.trim();
        if (v.endsWith(".0")) v = v.substring(0, v.length() - 2);
        try {
            int n = Integer.parseInt(v);
            return n > 0 ? n : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Rilettura periodica: solo con contratto attivo, provider che risponde, radio visibile e ultima lettura vecchia. */
    public static boolean reread(boolean contract, boolean failing, boolean radioShown, long sinceLastMs) {
        return contract && !failing && radioShown && (sinceLastMs < 0 || sinceLastMs >= REREAD_MS - 500);
    }

    /** Banda del contratto → banda del launcher (MediaClient: 1 FM, 2 DAB… passate da fuori). -1 = nessuna stazione. */
    public static int band(String banda, int fm, int dab) {
        if ("FM".equalsIgnoreCase(banda)) return fm;
        if ("DAB".equalsIgnoreCase(banda)) return dab;
        return -1;
    }
}
