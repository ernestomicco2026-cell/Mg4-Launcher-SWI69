// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 (punto 6): valori di abbaglianti automatici e riconoscimento cartelli, come l'app originale R45
 * (VehicleSettings_eh32_ll, pagine EhLightFragment ed EhMgPilotFragment). Senza Android, provata in tests/test_v102.py.
 * <ul>
 *   <li>abbaglianti automatici (ICarLampService get 5 / set 4): 1 acceso, 0 spento, in lettura e nel comando;</li>
 *   <li>cartelli (ICarVehicleSettingService getSLIFWarningState 53 / set 52): in lettura il modello 83 dà 1 = acceso,
 *   gli altri 0 = acceso; nel comando i modelli 69, 85 e 86 mandano il valore invertito (acceso → 0), gli altri no.
 *   Le SWI69 nei log sono modello 69: lettura 0 = acceso, comando acceso → 0.</li>
 * </ul>
 * L'app originale li lascia cambiare sempre, anche in marcia.
 */
public final class LightSignRule {
    private LightSignRule() {
    }

    /** Abbaglianti automatici: 1 acceso, 0 spento, -1 non valido. */
    public static int ihcOn(int raw) {
        return raw == 1 ? 1 : raw == 0 ? 0 : -1;
    }

    public static int ihcCommand(boolean on) {
        return on ? 1 : 0;
    }

    /** Cartelli: 1 acceso, 0 spento, -1 non valido o modello non letto. */
    public static int signsOn(int model, int raw) {
        if (model == Integer.MIN_VALUE || (raw != 0 && raw != 1)) return -1;
        if (model == 83) return raw == 1 ? 1 : 0;
        return raw == 0 ? 1 : 0;
    }

    /** Valore da mandare a setSLIFWarningState per accendere (true) o spegnere. */
    public static int signsCommand(int model, boolean on) {
        boolean inverted = model == 69 || model == 85 || model == 86;
        return inverted ? (on ? 0 : 1) : (on ? 1 : 0);
    }
}
