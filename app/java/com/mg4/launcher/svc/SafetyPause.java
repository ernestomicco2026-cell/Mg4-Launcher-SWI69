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
        lastSpeedRaw = speed;
        lastGear = gear;
        lastReady = ready;
        lastIgn = ignition;
        lastSpeed10 = s10;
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
