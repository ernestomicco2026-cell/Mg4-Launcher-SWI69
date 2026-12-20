// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 1.0.1 (punto 4a, SWI68 #76): scelta e ordine dei tasti del menu Guida, senza Android (provabile a parte). Le voci
 * salvate sono «id,id,…»: solo id noti, senza doppioni, al massimo max; se non c'è niente di salvato, i primi defaultN
 * nell'ordine di serie (quello di oggi).
 */
public final class GuidaChoice {
    private GuidaChoice() {}

    public static List<String> parse(String saved, String[] all, int defaultN, int max) {
        List<String> out = new ArrayList<>();
        if (saved == null) {
            for (int i = 0; i < Math.min(defaultN, all.length); i++) out.add(all[i]);
            return out;
        }
        for (String p : saved.split(",")) {
            p = p.trim();
            if (Arrays.asList(all).contains(p) && !out.contains(p) && out.size() < max) out.add(p);
        }
        return out;
    }

    /** Tasti da mostrare: le voci scelte, nel loro ordine, che sono tasti (non righe) e che l'auto ha. */
    public static List<String> tiles(List<String> chosen, List<String> tileIds, List<String> carHas) {
        List<String> out = new ArrayList<>();
        for (String id : chosen) if (tileIds.contains(id) && carHas.contains(id)) out.add(id);
        return out;
    }
}
