// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.2 (allineamento dei 4 launcher, punto comune 3, regola della SWI68): luce di stop sulla figura. Solo disegno, solo
 * con l'interruttore delle luci della figura acceso. Si accende quando si recupera oltre 2 kW (consumo sotto −2 kW) e si
 * spegne appena si torna sopra −1 kW, così non lampeggia. Consumo non letto = spenta. Senza Android, provata in tests.
 */
public final class BrakeRule {
    private BrakeRule() {}

    public static final float ON_BELOW_KW = -2f, OFF_ABOVE_KW = -1f;

    public static boolean next(boolean figureOn, boolean wasOn, float kw) {
        if (!figureOn || Float.isNaN(kw)) return false;
        if (!wasOn) return kw < ON_BELOW_KW;
        return kw <= OFF_ABOVE_KW;
    }
}
