// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/**
 * 1.0.2 (punto 3a, issue SWI68 #78): cosa si disegna sulla figura dell'auto. Senza Android, provata in tests/test_v102.py.
 * Interruttore «Luci e gomme» acceso = luci, frecce e temperatura gomme (se ha anche il suo interruttore) visibili;
 * spento = niente di tutto questo. Prima, a interruttore spento, restavano i fari del disegno vecchio (0.4.2) e
 * accendendolo potevano sparire: sembrava invertito.
 */
public final class FigureRule {
    /** Cosa disegnare: fari (-1 = niente, 0 spenti, 1 posizione, 2 anabbaglianti, 3 abbaglianti), frecce, gomme. */
    public static final class Draw {
        public int beam = -1;
        public int lever;
        public boolean tyreTemp;

        public String describe(boolean on) {
            return "interruttore " + (on ? "acceso" : "spento") + " · luci " + (beam < 0 ? "non disegnate" : beam == 0 ? "spente (lette dall'auto)"
                    : beam == 1 ? "posizione" : beam == 2 ? "anabbaglianti" : "abbaglianti") + " · frecce " + (lever > 0 ? "accese" : on ? "spente" : "non disegnate")
                    + " · temperatura gomme " + (tyreTemp ? "disegnata" : "non disegnata");
        }
    }

    private FigureRule() {
    }

    /**
     * 1.0.4 (punto 6, issue SWI68 #92): livello dei fari letto dall'auto. L'auto non dice mai che gli anabbaglianti sono
     * accesi (in tutti i log delle 4 varianti «anabbaglianti» e leva valgono 0, anche di notte in marcia): cambia solo la
     * luce di posizione, che vale 3 con le luci accese. Quindi posizione 3, oppure anabbaglianti, oppure leva su acceso
     * = fari accesi, livello 2; abbaglianti letti = 3; luci spente = 0; niente letto = -1. Il livello 1 («posizione») NON
     * si usa più per questo dato: l'auto non distingue posizione e anabbaglianti. Non tornare indietro.
     */
    public static int level(int highBeam, int lowBeam, int lightSwitch, int sideLight) {
        boolean known = lowBeam >= 0 || sideLight >= 0;
        if (!known && highBeam < 0) return -1;
        if (highBeam == 1) return 3;
        if (lowBeam == 1 || lightSwitch == 1 || sideLight == 3) return 2;
        return 0;
    }

    /** verifica.luci: ✗ se la voce è attiva, le luci risultano accese e i fari non sono disegnati. */
    public static boolean ok(boolean on, int beamRead, Draw d) {
        if (on != (d.beam >= 0)) return false;
        return !(on && beamRead >= 2 && d.beam < 2);
    }

    /**
     * @param on        interruttore «Luci e gomme»
     * @param beamRead  fari letti (-1 non letti, 0..3 come sopra)
     * @param lever     leva delle frecce (0 spenta, 1 sinistra, 2 destra, 3 quattro frecce; &lt;0 non letta)
     * @param tyreOn    interruttore della temperatura gomme
     */
    public static Draw draw(boolean on, int beamRead, int lever, boolean tyreOn) {
        Draw d = new Draw();
        if (!on) return d;
        d.beam = beamRead < 0 ? 0 : beamRead;
        d.lever = lever < 0 ? 0 : lever;
        d.tyreTemp = tyreOn;
        return d;
    }
}
