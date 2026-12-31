// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.3 (aggiunta finale, punto 1): una decorazione delle feste non deve mai chiudere il launcher. Nella SWI68 2.0.2
 * «radius must be > 0» in Festive.Bats.draw (RadialGradient con raggio 0) ha chiuso il launcher durante la Prova del tema
 * di Halloween. Regole senza Android (prove in tests/java, V103Check):
 * <ul>
 *   <li>raggio, densità o coordinate non valide (≤ 0, NaN, infinito) = quel giro non si disegna (contato);</li>
 *   <li>vista a misura zero = niente feste in quel giro;</li>
 *   <li>al primo errore le decorazioni si spengono fino al prossimo avvio (riga tema.errore una volta al giorno).</li>
 * </ul>
 */
public final class FestiveSafe {
    private FestiveSafe() {}

    private static volatile boolean disabled;
    private static volatile int skipped, errors;
    private static volatile String lastError = "";

    /** Raggio (o densità) usabile per un RadialGradient: > 0 e finito. */
    public static boolean okRadius(float r) {
        return r > 0 && !Float.isNaN(r) && !Float.isInfinite(r);
    }

    /** Coordinate finite. */
    public static boolean finite(float... v) {
        for (float x : v) if (Float.isNaN(x) || Float.isInfinite(x)) return false;
        return true;
    }

    /** Misure della vista pronte (larghezza, altezza, densità). */
    public static boolean viewReady(int w, int h, float density) {
        return w > 0 && h > 0 && okRadius(density);
    }

    /** Esito di un giro di disegno di pipistrelli o fuochi (stesse regole di HomeView.dispatchDraw e di Festive). */
    public static final int DRAW = 0, SKIP_VIEW = 1, SKIP_RADIUS = 2, NO_SPOT = 3, OFF = 4;

    public static int frame(int w, int h, float density, float rad, int freeSpots) {
        if (disabled) return OFF;
        if (!viewReady(w, h, density)) return SKIP_VIEW;
        if (!okRadius(rad) || !okRadius(rad * 2.2f)) return SKIP_RADIUS;
        return freeSpots <= 0 ? NO_SPOT : DRAW;
    }

    /** Giro saltato per misure non valide. */
    public static void skip() {
        skipped++;
    }

    /** Primo errore nel disegno delle feste: decorazioni spente fino al prossimo avvio. true = era il primo. */
    public static synchronized boolean fail(Throwable e) {
        errors++;
        lastError = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        boolean first = !disabled;
        disabled = true;
        return first;
    }

    public static boolean disabled() {
        return disabled;
    }

    public static int skipped() {
        return skipped;
    }

    public static int errors() {
        return errors;
    }

    public static String lastError() {
        return lastError;
    }

    /** Solo per le prove. */
    static void resetForTest() {
        disabled = false;
        skipped = errors = 0;
        lastError = "";
    }
}
