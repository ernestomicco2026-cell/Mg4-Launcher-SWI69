// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

/** 1.0.3 (aggiunta finale, punto 1): le decorazioni delle feste non chiudono mai il launcher. Stampa «TUTTE OK». */
public final class FestiveSafeCheck {
    private static int fails;

    private static void ok(boolean c, String what) {
        System.out.println((c ? "OK   " : "ERRORE ") + what);
        if (!c) fails++;
    }

    public static void main(String[] a) {
        FestiveSafe.resetForTest();
        ok(!FestiveSafe.okRadius(0f), "raggio 0: non si disegna");
        ok(!FestiveSafe.okRadius(-3f), "raggio negativo: non si disegna");
        ok(!FestiveSafe.okRadius(Float.NaN), "raggio NaN: non si disegna");
        ok(!FestiveSafe.okRadius(Float.POSITIVE_INFINITY), "raggio infinito: non si disegna");
        ok(FestiveSafe.okRadius(26f), "raggio 26: si disegna");
        ok(!FestiveSafe.finite(10f, Float.NaN), "coordinata NaN: alone saltato");
        ok(FestiveSafe.finite(10f, 20f), "coordinate normali");

        // Prova del tema di Halloween (pipistrelli, raggio 26 dp) e di Capodanno (fuochi, 34 dp) con la vista a misura zero
        for (String tema : new String[]{"halloween", "capodanno"}) {
            float dp = tema.equals("halloween") ? 26 : 34;
            ok(FestiveSafe.frame(0, 0, 1.5f, dp * 1.5f, 5) == FestiveSafe.SKIP_VIEW, tema + ": prova con la vista 0×0 → giro saltato");
            ok(FestiveSafe.frame(1920, 720, 0f, 0f, 5) == FestiveSafe.SKIP_VIEW, tema + ": densità 0 (raggio 0) → giro saltato");
            ok(FestiveSafe.frame(1920, 720, 1.5f, 0f, 5) == FestiveSafe.SKIP_RADIUS, tema + ": raggio 0 → giro saltato");
            ok(FestiveSafe.frame(1920, 720, 1.5f, -1f, 5) == FestiveSafe.SKIP_RADIUS, tema + ": raggio negativo → giro saltato");
            ok(FestiveSafe.frame(1920, 720, 1.5f, Float.NaN, 5) == FestiveSafe.SKIP_RADIUS, tema + ": raggio NaN → giro saltato");
            ok(FestiveSafe.frame(1920, 720, 1.5f, dp * 1.5f, 0) == FestiveSafe.NO_SPOT, tema + ": nessuna zona libera → niente disegno");
            ok(FestiveSafe.frame(1920, 720, 1.5f, dp * 1.5f, 5) == FestiveSafe.DRAW, tema + ": misure buone → si disegna");
        }
        int before = FestiveSafe.skipped();
        FestiveSafe.skip();
        ok(FestiveSafe.skipped() == before + 1, "giri saltati contati per verifica.temaFeste");

        // primo errore: decorazioni spente fino al prossimo avvio, un solo «primo»
        ok(FestiveSafe.fail(new IllegalArgumentException("radius must be > 0")), "primo errore riconosciuto");
        ok(!FestiveSafe.fail(new IllegalStateException("x")), "secondo errore: non è più il primo");
        ok(FestiveSafe.disabled(), "decorazioni spente dopo l'errore");
        ok(FestiveSafe.errors() == 2, "errori contati");
        ok(FestiveSafe.frame(1920, 720, 1.5f, 39f, 5) == FestiveSafe.OFF, "dopo l'errore nessun giro di feste");
        ok(FestiveSafe.lastError().startsWith("IllegalStateException"), "ultimo errore nel testo");
        FestiveSafe.resetForTest();
        ok(!FestiveSafe.disabled(), "nuovo avvio: decorazioni di nuovo accese");

        System.out.println(fails == 0 ? "TUTTE OK" : fails + " ERRORI");
        System.exit(fails == 0 ? 0 : 1);
    }
}
