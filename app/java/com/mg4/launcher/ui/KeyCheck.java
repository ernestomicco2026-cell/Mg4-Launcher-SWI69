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

    private static final long START = android.os.SystemClock.uptimeMillis();
    private static boolean retryPosted;

    /**
     * 1.0.3 (punto 2): la riga si scrive solo con l'orologio giusto (all'accensione è al 01/01 e i tasti non sono ancora
     * impaginati); se non lo diventa entro 2 minuti scrive «non controllato», mai ✗.
     */
    private static void write() {
        int g = com.mg4.launcher.svc.CheckGate.state(com.mg4.launcher.svc.CheckGate.clockOk(System.currentTimeMillis()),
                android.os.SystemClock.uptimeMillis() - START);
        if (g == com.mg4.launcher.svc.CheckGate.WAIT) {
            if (!retryPosted) {
                retryPosted = true;
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    synchronized (KeyCheck.class) {
                        retryPosted = false;
                        write();
                    }
                }, 10_000);
            }
            return;
        }
        if (g == com.mg4.launcher.svc.CheckGate.GIVE_UP) {
            String text = "non controllato: l'orologio non è diventato giusto nei primi 2 minuti";
            if (text.equals(last)) return;
            last = text;
            Diag.put("verifica.tasti", text);
            return;
        }
        boolean ok = true;
        StringBuilder sb = new StringBuilder();
        for (String v : SEEN.values()) {
            if (v.startsWith("✗")) ok = false;
            sb.append(sb.length() == 0 ? "" : " · ").append(v.substring(2));
        }
        String text = (ok ? "✓ " : "✗ ") + sb + " · nessuna X per chiudere il launcher · levetta: se l'auto non esegue il tasto entro 500 ms lo fa il launcher";
        if (text.equals(last)) return;
        last = text;
        Diag.put("verifica.tasti", text);
    }
}
