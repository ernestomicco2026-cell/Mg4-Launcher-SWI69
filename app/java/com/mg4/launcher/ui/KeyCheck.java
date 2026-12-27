// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import com.mg4.launcher.svc.Diag;

import java.util.Map;
import java.util.TreeMap;

/**
 * 1.0.1 (punto 8): riga verifica.tasti con le misure vere dei tasti dopo l'impaginazione: le due rotelle (tendina ed
 * elenco app) devono essere TASTO GRANDE, la X delle impostazioni TASTO PICCOLO. Il launcher non ha una X per chiudersi.
 * Si scrive solo quando cambia.
 */
final class KeyCheck {
    private static final Map<String, String> SEEN = new TreeMap<>();
    private static String last = "";

    private KeyCheck() {
    }

    static synchronized void note(String where, int w, int h, int want) {
        if (w <= 0 || h <= 0) return;
        boolean ok = Math.abs(w - want) <= 1 && Math.abs(h - want) <= 1;
        SEEN.put(where, (ok ? "✓ " : "✗ ") + where + " tasto grande " + w + "×" + h + (ok ? "" : " (atteso " + want + ")"));
        write();
    }

    static synchronized void small(String where, int w, int h, int want) {
        if (w <= 0 || h <= 0) return;
        boolean ok = Math.abs(w - want) <= 1 && Math.abs(h - want) <= 1;
        SEEN.put(where, (ok ? "✓ " : "✗ ") + where + " tasto piccolo " + w + "×" + h + (ok ? "" : " (atteso " + want + ")"));
        write();
    }

    private static void write() {
        boolean ok = true;
        StringBuilder sb = new StringBuilder();
        for (String v : SEEN.values()) {
            if (v.startsWith("✗")) ok = false;
            sb.append(sb.length() == 0 ? "" : " · ").append(v.substring(2));
        }
        String text = (ok ? "✓ " : "✗ ") + sb + " · nessuna X per chiudere il launcher · pressione della levetta = play/pausa (301 dalla home MG se attiva, altrimenti dal launcher; 85/126/127 dal sistema)";
        if (text.equals(last)) return;
        last = text;
        Diag.put("verifica.tasti", text);
    }
}
