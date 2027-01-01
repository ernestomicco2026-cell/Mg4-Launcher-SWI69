// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto I, issue SWI68 #80): temperature delle gomme. Fino alla 1.0.3 in marcia il launcher non faceva
 * letture nuove (dalla 1.0.4 sì, vedi {@link #plan}) e fino alla 1.0.1 azzerava i valori, così sparivano appena l'auto partiva. Ora: valore nuovo valido = si
 * mostra; valore non valido o nessuna lettura = l'ultimo valido, finché non ha più di 10 minuti; poi niente.
 * Senza Android, provata in tests.
 */
public final class TyreTempRule {
    private TyreTempRule() {}

    public static final long MAX_AGE_MS = 10 * 60 * 1000L;
    /**
     * 1.0.4 (punto 5, issue SWI68 #80): in marcia, con l'interruttore acceso e la home davanti, le 4 temperature si
     * leggono ogni 10 s (le stesse proprietà che il modulo Gomme del quadro legge già in marcia); in P ogni 5 s come
     * sempre. Giro fallito (nessuna risposta, valori non validi o lettura più lenta di {@link #SLOW_MS}) = si salta; dopo
     * {@link #MAX_FAILS} giri falliti di fila in marcia si aspetta {@link #PAUSE_MS}. In R o con una telecamera davanti
     * nessuna lettura nuova. Il limite di 10 minuti resta come riserva.
     */
    public static final long PARKED_EVERY_MS = 5000, MOVING_EVERY_MS = 10_000, SLOW_MS = 1000, PAUSE_MS = 60_000;
    public static final int MAX_FAILS = 5;
    public static final int SKIP = 0, READ = 1;

    /** Si legge adesso? */
    public static int plan(boolean wanted, boolean parked, boolean homeShown, boolean reverseOrCamera, long now, long lastAt, long pauseUntil) {
        if (!wanted || reverseOrCamera) return SKIP;
        if (parked) return now - lastAt > PARKED_EVERY_MS ? READ : SKIP;
        if (!homeShown || now < pauseUntil) return SKIP;
        return now - lastAt >= MOVING_EVERY_MS ? READ : SKIP;
    }

    /** Dopo un giro in marcia: nuovo numero di giri falliti di fila (0 se riuscito). */
    public static int fails(boolean ok, int failsBefore) {
        return ok ? 0 : failsBefore + 1;
    }

    /** Fine della pausa dopo il giro (pauseUntil invariato se non serve pausa). */
    public static long pauseAfter(int failsNow, long now, long pauseUntil) {
        return failsNow >= MAX_FAILS ? now + PAUSE_MS : pauseUntil;
    }

    /** Testo di gomme.temp in marcia. */
    public static String movingText(int st, long ageS) {
        switch (st) {
            case FRESH: return "in marcia: lettura nuova";
            case LAST_VALID: return "in marcia: ultimo valido da " + ageS + " s";
            default: return "non disponibili";
        }
    }

    /** verifica.gomme: ✗ se in marcia non riesce nessuna lettura su almeno 10 giri. */
    public static boolean movingBroken(int ok, int failed) {
        return ok == 0 && ok + failed >= 10;
    }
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
