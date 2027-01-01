// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 5B, dalla PR #86 «Grafico consumi» di rocchellid, adattata): calcoli del grafico dei consumi senza
 * Android (prove in tests/java, V103Check). Un campione al secondo (potenza kW e velocità km/h), un punto ogni 2
 * secondi (energia / distanza) per gli ultimi 10 minuti; la media è di tutto il viaggio dall'accensione. Scala fissa da
 * {@link #MIN} a {@link #MAX} kWh/100 km (decisione di Ernesto: niente scala automatica). Niente storico salvato: a ogni
 * accensione si riparte da zero (lo storico dei consumi andrà in MG4 Energia).
 */
public final class ConsumptionMath {
    public static final int POINTS = 300, SAMPLES_PER_POINT = 2;
    public static final float MIN = -10f, MAX = 30f;
    /**
     * 1.0.4 (punto 2, dalla PR SWI68 #93 di rocchellid): distanza minima per disegnare un punto di 2 s: 0,001 km, circa
     * 1,8 km/h, uguale nei 4 launcher. Prima era 0,01 km e sotto i 18 km/h il grafico si interrompeva.
     */
    public static final float POINT_MIN_KM = 0.001f;
    /** Distanza minima per la media dall'accensione: la soglia di sempre (0,01 km), separata da quella dei punti. */
    public static final float AVG_MIN_KM = 0.01f;
    /** Velocità sopra la quale un punto vuoto in marcia è un errore (verifica.grafico). */
    public static final float EMPTY_ERR_KMH = 3f;

    private final float[] kwh = new float[POINTS], km = new float[POINTS];
    private int count, samples, validSamples;
    private float kmhSum;
    private int emptyMoving, emptyAbove3;
    private float e, d;
    private double tripKwh, tripKm;

    public synchronized void reset() {
        count = samples = validSamples = 0;
        kmhSum = 0;
        emptyMoving = emptyAbove3 = 0;
        e = d = 0;
        tripKwh = tripKm = 0;
    }

    /** Un campione di 1 s. Valori non letti (NaN) = niente energia né distanza per quel secondo. */
    public synchronized void sample(float kw, float kmh) {
        if (!Float.isNaN(kw) && !Float.isNaN(kmh) && kmh >= 0) {
            float de = kw / 3600f, dd = kmh / 3600f;
            e += de;
            d += dd;
            tripKwh += de;
            tripKm += dd;
            validSamples++;
            kmhSum += kmh;
        }
        if (++samples < SAMPLES_PER_POINT) return;
        // 1.0.4: punto vuoto in marcia (potenza e velocità lette, auto in movimento): contato per verifica.grafico
        if (validSamples == SAMPLES_PER_POINT && kmhSum > 0 && d < POINT_MIN_KM) {
            emptyMoving++;
            if (kmhSum / validSamples > EMPTY_ERR_KMH) emptyAbove3++;
        }
        validSamples = 0;
        kmhSum = 0;
        if (count == POINTS) {
            System.arraycopy(kwh, 1, kwh, 0, POINTS - 1);
            System.arraycopy(km, 1, km, 0, POINTS - 1);
            count--;
        }
        kwh[count] = e;
        km[count++] = d;
        e = d = 0;
        samples = 0;
    }

    public synchronized int count() {
        return count;
    }

    /** kWh/100 km del punto i; NaN se l'auto era (quasi) ferma. */
    public synchronized float value(int i) {
        if (i < 0 || i >= count || km[i] < POINT_MIN_KM) return Float.NaN;
        return kwh[i] / km[i] * 100f;
    }

    /** Media dall'accensione in kWh/100 km; NaN se non si è ancora percorsa distanza. */
    public synchronized float average() {
        return tripKm < AVG_MIN_KM ? Float.NaN : (float) (tripKwh / tripKm * 100.0);
    }

    /** Punti vuoti in marcia dall'accensione (velocità > 0, sotto circa 1,8 km/h). */
    public synchronized int emptyMoving() {
        return emptyMoving;
    }

    /** Punti vuoti sopra i 3 km/h con potenza e velocità lette: devono essere 0. */
    public synchronized int emptyAbove3() {
        return emptyAbove3;
    }

    /** Posizione verticale (0 = alto, 1 = basso) con la scala fissa; valori fuori scala restano sul bordo. */
    public static float y01(float v) {
        float c = Math.max(MIN, Math.min(MAX, v));
        return (MAX - c) / (MAX - MIN);
    }
}
