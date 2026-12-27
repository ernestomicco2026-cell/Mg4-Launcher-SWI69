// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/** 1.0.2 (punto 3a): interruttore delle luci sulla figura (acceso = visibili). */
public final class V102UiCheck {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    public static void main(String[] a) {
        FigureRule.Draw off = FigureRule.draw(false, 2, 1, true);
        eq("spento: nessuna luce disegnata", off.beam, -1);
        eq("spento: niente frecce", off.lever, 0);
        eq("spento: niente temperatura gomme", off.tyreTemp, false);
        FigureRule.Draw on = FigureRule.draw(true, 2, 1, true);
        eq("acceso: anabbaglianti visibili", on.beam, 2);
        eq("acceso: freccia sinistra", on.lever, 1);
        eq("acceso: temperatura gomme con il suo interruttore", on.tyreTemp, true);
        eq("acceso, gomme spente: temperatura non disegnata", FigureRule.draw(true, 1, 0, false).tyreTemp, false);
        eq("acceso, fari non letti: spenti (mai quelli vecchi)", FigureRule.draw(true, -1, -1, false).beam, 0);
        eq("acceso, leva non letta: niente frecce", FigureRule.draw(true, 0, -1, false).lever, 0);
        if (errors == 0) System.out.println("TUTTE OK");
        System.exit(errors == 0 ? 0 : 1);
    }
}
