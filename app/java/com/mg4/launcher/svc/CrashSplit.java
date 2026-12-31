// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.0.3 (aggiunta, come la SWI68 2.0.3 punto 4): «crash recenti» divisi per l'ultimo aggiornamento del launcher.
 * Ogni arresto (blocco di righe che comincia con un'eccezione o un segnale fatale) ha l'ora della sua prima riga; quelli
 * di prima di PackageInfo.lastUpdateTime vanno in fondo con un conteggio, «prima dell'aggiornamento a <versione>».
 * Ora non affidabile (orologio al 01/01 all'accensione) = lo si scrive. Senza Android: prove in tests/java (V103Check).
 */
public final class CrashSplit {
    private CrashSplit() {}

    public static final class Block {
        public final long at;   // -1 orologio non impostato, 0 sconosciuta
        public final StringBuilder text = new StringBuilder();

        Block(long at) {
            this.at = at;
        }
    }

    public static boolean starts(String l) {
        return l.contains("FATAL EXCEPTION") || l.contains("Fatal signal") || l.contains("*** *** ***") || l.contains("beginning of crash");
    }

    /** Righe (testo + ora) divise in arresti. */
    public static List<Block> blocks(List<String> texts, List<Long> ats) {
        List<Block> out = new ArrayList<>();
        Block cur = null;
        for (int i = 0; i < texts.size(); i++) {
            String t = texts.get(i);
            if (t.startsWith("--------- beginning of")) continue;
            if (cur == null || starts(t)) {
                cur = new Block(ats.get(i));
                out.add(cur);
            }
            cur.text.append(t).append('\n');
        }
        return out;
    }

    /** true = arresto di prima dell'ultimo aggiornamento (solo con ora affidabile). */
    public static boolean beforeUpdate(Block b, long updateMs) {
        return b.at > 0 && updateMs > 0 && b.at < updateMs;
    }

    /** Testo per il log: prima gli arresti di dopo l'aggiornamento, in fondo quelli di prima raggruppati e contati. */
    public static String format(List<Block> bs, long updateMs, String version) {
        StringBuilder now = new StringBuilder(), old = new StringBuilder();
        int nOld = 0, nUnsure = 0;
        for (Block b : bs) {
            if (beforeUpdate(b, updateMs)) {
                nOld++;
                old.append(b.text);
            } else {
                if (b.at <= 0) {
                    nUnsure++;
                    now.append("[ora non affidabile: orologio non ancora sincronizzato all'accensione]\n");
                }
                now.append(b.text);
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(now.length() == 0 ? "nessun arresto dopo l'aggiornamento a " + version + "\n" : now);
        if (nOld > 0) sb.append("----- ").append(nOld).append(nOld == 1 ? " arresto" : " arresti")
                .append(" di prima dell'aggiornamento a ").append(version).append(" -----\n").append(old);
        if (nUnsure > 0) sb.append("(").append(nUnsure).append(" con ora non affidabile: non si sa se prima o dopo l'aggiornamento)\n");
        return sb.toString();
    }

    public static String verify(List<Block> bs, long updateMs, String version) {
        int nOld = 0, nNew = 0, nUnsure = 0;
        for (Block b : bs) {
            if (beforeUpdate(b, updateMs)) nOld++;
            else if (b.at <= 0) nUnsure++;
            else nNew++;
        }
        return "✓ " + nNew + " dopo l'aggiornamento a " + version + " · " + nOld + " di prima (in fondo, contati)"
                + (nUnsure > 0 ? " · " + nUnsure + " con ora non affidabile (orologio non sincronizzato)" : "")
                + (updateMs > 0 ? "" : " · ora dell'aggiornamento non letta");
    }
}
