// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto I, issue SWI68 #80): temperature delle gomme. In marcia il launcher non fa letture nuove (scelta
 * di sempre) e fino alla 1.0.1 azzerava i valori, così sparivano appena l'auto partiva. Ora: valore nuovo valido = si
 * mostra; valore non valido o nessuna lettura = l'ultimo valido, finché non ha più di 10 minuti; poi niente.
 * Senza Android, provata in tests.
 */
public final class TyreTempRule {
    private TyreTempRule() {}

    public static final long MAX_AGE_MS = 10 * 60 * 1000L;
    public static final int FRESH = 0, LAST_VALID = 1, NONE = 2;

    /** Valore da mostrare: fresh (NaN = non valido o non letto), last = ultimo valido letto a lastAt (-1 = mai). */
    public static float show(float fresh, float last, long lastAt, long now) {
        if (!Float.isNaN(fresh)) return fresh;
        if (!Float.isNaN(last) && lastAt >= 0 && now - lastAt <= MAX_AGE_MS) return last;
        return Float.NaN;
    }

    /** Stato per il log gomme.temp: visibili (lettura nuova), ultimo valido, non disponibili. */
    public static int state(boolean anyFresh, boolean anyShown) {
        return anyFresh ? FRESH : anyShown ? LAST_VALID : NONE;
    }

    public static String stateText(int st) {
        switch (st) {
            case FRESH: return "visibili";
            case LAST_VALID: return "ultimo valido";
            default: return "non disponibili";
        }
    }
}
