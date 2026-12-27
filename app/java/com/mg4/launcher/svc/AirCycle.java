// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto C): giro del tasto «Direzione dell'aria» del menu Clima. Codici SAIC 0..6, gli stessi di MG4
 * Clima (HvacClient.directions): 0 viso, 1 viso+piedi, 2 piedi, 3 parabrezza+piedi, 4 solo parabrezza (nuovo), 5 tutti,
 * 6 parabrezza+viso. Il giro è 0 → 1 → 2 → 3 → 4 → 0; se l'auto ha rifiutato il 4 (rilettura diversa), il 4 esce dal
 * giro. Da 5/6 (scelti da un'altra app o dall'auto) si riparte da 0. Senza Android, provata in tests.
 */
public final class AirCycle {
    private AirCycle() {}

    public static final int GLASS_ONLY = 4;

    public static int next(int mode, boolean glassOnlyOk) {
        switch (mode) {
            case 0: return 1;
            case 1: return 2;
            case 2: return 3;
            case 3: return glassOnlyOk ? GLASS_ONLY : 0;
            default: return 0;
        }
    }

    /** Modalità del giro, per verifica.direzioneAria. */
    public static String cycleText(boolean glassOnlyOk) {
        return "viso → viso+piedi → piedi → parabrezza+piedi" + (glassOnlyOk ? " → solo parabrezza" : " (solo parabrezza tolto: l'auto non l'ha accettato)");
    }

    public static String name(int mode) {
        switch (mode) {
            case 0: return "viso";
            case 1: return "viso+piedi";
            case 2: return "piedi";
            case 3: return "parabrezza+piedi";
            case 4: return "solo parabrezza";
            case 5: return "tutti";
            case 6: return "parabrezza+viso";
            default: return "non letta";
        }
    }
}
