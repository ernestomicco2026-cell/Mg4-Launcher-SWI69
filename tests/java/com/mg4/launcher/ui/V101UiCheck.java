// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import java.util.Arrays;
import java.util.List;

/** 1.0.1: scelta dei tasti Guida (GuidaChoice) e regola dei margini (MarginRule), senza Android. */
public final class V101UiCheck {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    public static void main(String[] a) {
        String[] all = {"lka", "opd", "acc", "riscaldamento", "profili", "modalita", "recupero", "pedale"};
        eq("di serie: tutte nell'ordine di oggi", GuidaChoice.parse(null, all, all.length, all.length), Arrays.asList(all));
        eq("ordine scelto", GuidaChoice.parse("acc,lka", all, 8, 8), Arrays.asList("acc", "lka"));
        eq("id sconosciuti e doppioni tolti", GuidaChoice.parse("acc, x ,acc,opd", all, 8, 8), Arrays.asList("acc", "opd"));
        eq("niente scelto", GuidaChoice.parse("", all, 8, 8), Arrays.asList());
        eq("al massimo max", GuidaChoice.parse("lka,opd,acc", all, 8, 2), Arrays.asList("lka", "opd"));
        List<String> tiles = Arrays.asList("lka", "opd", "acc", "riscaldamento", "pedale");
        eq("tasti: righe (profili, modalità, recupero) fuori, ordine scelto",
                GuidaChoice.tiles(Arrays.asList("profili", "acc", "modalita", "lka", "recupero"), tiles, Arrays.asList(all)),
                Arrays.asList("acc", "lka"));
        eq("tasti: quello che l'auto non ha non compare",
                GuidaChoice.tiles(Arrays.asList("acc", "pedale"), tiles, Arrays.asList("acc")), Arrays.asList("acc"));

        int[] n = MarginRule.margins(false), r = MarginRule.margins(true);
        eq("normali", Arrays.toString(n), "[20, 16, 14]");
        eq("ridotti", Arrays.toString(r), "[8, 10, 8]");
        for (int i = 0; i < 3; i++) eq("ridotti mai sotto lo spazio minimo (" + i + ")", r[i] >= MarginRule.MIN_GAP, true);
        eq("ridotti mai più grandi dei normali", r[0] <= n[0] && r[1] <= n[1] && r[2] <= n[2], true);
        n[0] = 99;
        eq("copia, non l'originale", MarginRule.margins(false)[0], 20);
        for (int bar : new int[]{120, 150}) {   // barra normale e grande
            int hn = MarginRule.topHeight(720, bar, false), hr = MarginRule.topHeight(720, bar, true);
            eq("barra " + bar + ": riquadri più alti con i margini ridotti", hr > hn, true);
            eq("barra " + bar + ": tutto dentro 720", 2 * r[0] + r[2] + bar + hr, 720);
        }
        int wn = MarginRule.rightWidth(1920, 700, false), wr = MarginRule.rightWidth(1920, 700, true);
        eq("riquadro di destra più largo con i margini ridotti", wr - wn, 2 * (20 - 8) + (16 - 10));
        eq("tutto dentro 1920", 2 * r[0] + 700 + r[1] + wr, 1920);
        if (errors == 0) System.out.println("TUTTE OK");
        System.exit(errors == 0 ? 0 : 1);
    }
}
