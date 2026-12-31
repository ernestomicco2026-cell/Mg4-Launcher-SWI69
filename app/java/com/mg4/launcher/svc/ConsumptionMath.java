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
    public static final float MIN = -10f, MAX = 30f, MIN_KM = 0.01f;

    private final float[] kwh = new float[POINTS], km = new float[POINTS];
    private int count, samples;
    private float e, d;
    private double tripKwh, tripKm;

    public synchronized void reset() {
        count = samples = 0;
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
        }
        if (++samples < SAMPLES_PER_POINT) return;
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
        if (i < 0 || i >= count || km[i] < MIN_KM) return Float.NaN;
        return kwh[i] / km[i] * 100f;
    }

    /** Media dall'accensione in kWh/100 km; NaN se non si è ancora percorsa distanza. */
    public synchronized float average() {
        return tripKm < MIN_KM ? Float.NaN : (float) (tripKwh / tripKm * 100.0);
    }

    /** Posizione verticale (0 = alto, 1 = basso) con la scala fissa; valori fuori scala restano sul bordo. */
    public static float y01(float v) {
        float c = Math.max(MIN, Math.min(MAX, v));
        return (MAX - c) / (MAX - MIN);
    }
}
