// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 0.5.4 (porting della SWI68 1.2.3). Sulla SWI68 questa classe fa due cose:
 * <ol>
 *   <li>la pausa di sicurezza di 60 s dopo READY o un cambio di marcia, solo per il servizio radio dei firmware vecchi
 *       R40–R59. Sulla SWI69 quel servizio non c'è: la pausa qui è sempre 0 ({@link #left()}, {@link #why()});</li>
 *   <li>segue marcia, velocità (a 10 km/h), READY e accensione per la scatola nera, solo quando cambiano, e dice se
 *       l'auto è spenta in P (fine normale quando si spegne lo schermo). Questa parte vale anche qui.</li>
 * </ol>
 * Valori della SWI69: marcia del servizio stato auto (1 P, 2 R, 3 N, altro D), READY da SENSOR_EPTRDY (1 READY),
 * accensione IGNITION_STS (0 spenta, 1 accessori, 2 quadro acceso, 3 avviamento).
 */
public final class SafetyPause {
    private static final int NONE = Integer.MIN_VALUE;

    private static int lastGear = NONE, lastReady = NONE, lastIgn = NONE, lastSpeed10 = NONE;
    private static volatile float lastSpeedRaw = Float.NaN;

    private SafetyPause() {}

    /** Millisecondi di pausa che restano: sulla SWI69 sempre 0 (niente servizio radio dei firmware vecchi). */
    public static long left() {
        return 0;
    }

    /** Motivo della pausa, sempre null sulla SWI69. */
    public static String why() {
        return null;
    }

    /** Dal VehicleClient a ogni lettura di marcia, velocità, READY e accensione (-1 = non letta). */
    static synchronized void vehicle(int gear, float speed, int ready, int ignition) {
        int s10 = Float.isNaN(speed) ? -1 : Math.round(Math.abs(speed) / 10f) * 10;
        if (gear != lastGear || ready != lastReady || ignition != lastIgn || s10 != lastSpeed10) {
            BlackBox.line("auto: marcia " + VehicleClient.gearName(gear) + " · velocità " + (s10 < 0 ? "?" : s10 + " km/h")
                    + " · READY " + ready + " · accensione " + ignition);
        }
        Studio.vehicle(gear, speed, ready, ignition);   // 0.6.8 (come SWI68 1.3.7): studi (solo letture)
        StudyTrip.vehicle(ready);   // 1.0.3 (aggiunta finale, punto 5): studio.fineViaggio, solo letture
        lastSpeedRaw = speed;
        lastGear = gear;
        lastReady = ready;
        lastIgn = ignition;
        lastSpeed10 = s10;
    }

    /** 0.6.8 (come SWI68 1.3.7): retromarcia inserita (ultima lettura; 2 = R come nella SWI68). */
    public static synchronized boolean reverse() {
        // 0.6.9 (come SWI68 1.3.8): con il launcher in secondo piano la marcia arriva da VehicleEvents (lettura ogni 1 s)
        int g = VehicleEvents.gear();
        return g != Integer.MIN_VALUE ? g == 2 : lastGear == 2;
    }

    /** 0.6.8 (come SWI68 1.3.7): riga dell'auto con l'ultimo stato letto (per la fine normale), null se non ancora letta. */
    static synchronized String snapshot() {
        if (lastGear == NONE) return null;
        return "auto: marcia " + VehicleClient.gearName(lastGear) + " · velocità " + (lastSpeed10 < 0 ? "?" : lastSpeed10 + " km/h")
                + " · READY " + lastReady + " · accensione " + lastIgn;
    }

    /** 1 in P e ferma, 0 no, -1 non si sa ancora (servizio dell'auto non letto). */
    public static synchronized int parked() {
        if (lastGear == NONE || lastGear < 0 || Float.isNaN(lastSpeedRaw)) return -1;
        return lastGear == VehicleClient.GEAR_P && Math.abs(lastSpeedRaw) < 1f ? 1 : 0;
    }

    /**
     * In P, ferma e auto spenta (non READY, accensione 0 o 1): lo schermo che si spegne adesso è una fine normale.
     * 0.6.0 (SWI69): nei log del 05/12 l'accensione su alcune auto non si legge (-1); in quel caso basta READY 0 letto.
     */
    public static synchronized boolean carOffParked() {
        if (parked() != 1 || lastReady == NONE) return false;
        if (lastIgn == NONE || lastIgn < 0) return lastReady == 0;
        return lastReady != 1 && lastIgn <= 1;
    }
}
