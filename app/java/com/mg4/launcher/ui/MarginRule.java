// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.1 (punto 1d, SWI68 #74, SWI133 #5): margini della home in dp, senza Android (provabile a parte).
 * Normali: 20 attorno, 16 tra i due riquadri in alto, 14 sopra la barra. «Margini ridotti»: 8 / 10 / 8, così la home
 * riempie meglio lo schermo 1920×720. I riquadri restano separati (spazio mai sotto {@link #MIN_GAP}).
 */
public final class MarginRule {
    public static final int OUTER = 0, BETWEEN = 1, ABOVE_BAR = 2;
    public static final int MIN_GAP = 8;
    private static final int[] NORMAL = {20, 16, 14}, REDUCED = {8, 10, 8};

    private MarginRule() {}

    /** {attorno, tra i riquadri in alto, sopra la barra} in dp. */
    public static int[] margins(boolean reduced) {
        return (reduced ? REDUCED : NORMAL).clone();
    }

    /** Larghezza in dp del riquadro di destra (mappa/media) con il riquadro dell'auto largo carW, schermo largo screenW. */
    public static int rightWidth(int screenW, int carW, boolean reduced) {
        int[] m = margins(reduced);
        return screenW - 2 * m[OUTER] - carW - m[BETWEEN];
    }

    /** Altezza in dp dei riquadri in alto, con la barra alta barH. */
    public static int topHeight(int screenH, int barH, boolean reduced) {
        int[] m = margins(reduced);
        return screenH - 2 * m[OUTER] - m[ABOVE_BAR] - barH;
    }
}
