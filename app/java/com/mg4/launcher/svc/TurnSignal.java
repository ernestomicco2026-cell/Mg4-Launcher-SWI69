// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.1.0: leva degli indicatori di direzione.
 * <p>
 * L'AVM dell'auto pubblica lo stato della leva nella proprietà di sistema
 * {@code arcsoft.avm.mCurCarTurnLamp}: 0 = spenta, 1 = sinistra, 2 = destra, 3 = quattro frecce.
 * La classe {@code android.os.SystemProperties} non è nell'SDK: si legge per riflessione, come le
 * altre app di sistema su questa piattaforma.
 * <p>
 * 0.5.3 (SWI69, porting della SWI68 1.2.2): sulla SWI69 R45 l'AVM non è nel firmware di serie, quindi quella proprietà
 * può mancare. In quel caso si legge la leva dal CarService, come fa il CarAdapterService R45
 * (CarAdapterLampManager.getTurnSignal: proprietà 557880102, 0 spenta, 1 sinistra, 2 destra; valori uguali a
 * CarLamp.TURN_SIGNAL_*). Fonte usata in {@link #source()} per il log.
 */
public final class TurnSignal {

    public static final int OFF = 0, LEFT = 1, RIGHT = 2, HAZARD = 3;

    private static final String PROP = "arcsoft.avm.mCurCarTurnLamp";
    /** 0.5.3: leva degli indicatori nel CarService R45 (CarAdapterLampManager, proprietà globale). */
    static final int CAR_TURN_SIGNAL = 557880102;
    private static volatile String source = "";

    private static java.lang.reflect.Method getter;
    private static boolean probed;

    private TurnSignal() {
    }

    /** Stato corrente della leva; {@link #OFF} se la proprietà non c'è o non si legge. */
    public static int read() {
        String value = value(PROP);
        if (!value.isEmpty()) {
            source = "AVM";
            try {
                int n = Integer.parseInt(value.trim());
                return n == LEFT || n == RIGHT || n == HAZARD ? n : OFF;
            } catch (Throwable e) {
                return OFF;
            }
        }
        // 0.5.3 (SWI69): senza AVM si legge la leva dal CarService
        CarProps p = VehicleClient.carProps();
        int n = p == null ? Integer.MIN_VALUE : p.getIntQuiet(CAR_TURN_SIGNAL);
        if (n == Integer.MIN_VALUE) {
            source = "non leggibile";
            return OFF;
        }
        source = "CarService";
        return n == LEFT || n == RIGHT || n == HAZARD ? n : OFF;
    }

    /** 1.0.5: la lettura di {@link #read()} è andata a buon fine (spenta davvero, non «non leggibile»). */
    public static boolean readable() {
        return !"non leggibile".equals(source);
    }

    /**
     * 1.0.5 (punto 2): solo la proprietà di sistema dell'AVM, mai il CarService: 0 spenta, 1 sinistra, 2 destra, 3 quattro
     * frecce, -1 se la proprietà non c'è.
     */
    public static int avm() {
        String v = value(PROP);
        if (v.isEmpty()) return -1;
        try {
            return FigureLeverRule.clean(Integer.parseInt(v.trim()));
        } catch (Throwable e) {
            return -1;
        }
    }

    /** 0.5.3: da dove arriva la leva (AVM, CarService, non leggibile), per il log. */
    public static String source() {
        return source;
    }

    private static String value(String key) {
        try {
            if (!probed) {
                probed = true;
                Class<?> sp = Class.forName("android.os.SystemProperties");
                getter = sp.getMethod("get", String.class, String.class);
            }
            if (getter == null) return "";
            Object v = getter.invoke(null, key, "");
            return v == null ? "" : (String) v;
        } catch (Throwable e) {
            return "";
        }
    }
}
