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

    private static final java.util.regex.Pattern PROCESS = java.util.regex.Pattern.compile("Process: ([^,\\s]+)"),
            TOMB = java.util.regex.Pattern.compile(">>> (.+?) <<<"), PID_NAME = java.util.regex.Pattern.compile("pid (\\d+) \\(([^)]*)\\)"),
            TOMB_PID = java.util.regex.Pattern.compile("pid: (\\d+), tid:");

    private static String find(java.util.regex.Pattern p, CharSequence s, int g) {
        java.util.regex.Matcher m = p.matcher(s);
        return m.find() ? m.group(g) : null;
    }

    /** 1.0.5 (punto 5): app dell'arresto (pacchetto, senza il nome del processo dopo i due punti). */
    public static String app(Block b) {
        String t = b.text.toString(), n = find(PROCESS, t, 1);
        if (n == null) n = find(TOMB, t, 1);
        if (n == null) n = find(PID_NAME, t, 2);   // nome tagliato dal sistema a 15 caratteri: meglio di niente
        if (n == null && t.contains("FATAL EXCEPTION IN SYSTEM PROCESS")) n = "system_server";
        if (n == null || n.trim().isEmpty()) return "app non riconosciuta";
        n = n.trim();
        if (n.startsWith("/")) n = n.substring(n.lastIndexOf('/') + 1);
        int k = n.indexOf(':');
        return k > 0 ? n.substring(0, k) : n;
    }

    /** Un arresto nativo scrive due blocchi («Fatal signal» e poi il rapporto «*** ***») con lo stesso pid: è uno solo. */
    static List<Block> single(List<Block> bs) {
        List<Block> out = new ArrayList<>();
        java.util.Set<String> reports = new java.util.HashSet<>();
        for (Block b : bs) {
            String pid = find(TOMB_PID, b.text, 1);
            if (pid != null) reports.add(pid);
        }
        for (Block b : bs) {
            String t = b.text.toString(), pid = find(PID_NAME, t, 1);
            if (t.contains("Fatal signal") && find(TOMB, t, 1) == null && pid != null && reports.contains(pid)) continue;
            out.add(b);
        }
        return out;
    }

    /**
     * verifica.crashRecenti. 1.0.5 (punto 5): di chi sono gli arresti dopo l'ultimo aggiornamento. ✗ solo se tra questi
     * c'è il launcher, · se sono di altre app, ✓ se non ce ne sono. Quelli con ora non affidabile (orologio non ancora
     * impostato all'accensione) contano tra questi, e lo si scrive.
     */
    public static String verify(List<Block> bs, long updateMs, String version, String launcher) {
        int nOld = 0, nUnsure = 0, ours = 0, others = 0;
        java.util.Map<String, Integer> who = new java.util.LinkedHashMap<>();
        for (Block b : single(bs)) {
            if (beforeUpdate(b, updateMs)) {
                nOld++;
                continue;
            }
            if (b.at <= 0) nUnsure++;
            String a = app(b);
            if (a.equals(launcher)) ours++;
            else {
                others++;
                who.put(a, who.containsKey(a) ? who.get(a) + 1 : 1);
            }
        }
        List<java.util.Map.Entry<String, Integer>> l = new ArrayList<>(who.entrySet());
        l.sort((x, y) -> y.getValue() - x.getValue());
        StringBuilder names = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : l) names.append(names.length() == 0 ? "" : ", ").append(e.getKey()).append(" ×").append(e.getValue());
        return (ours > 0 ? "✗ " : others > 0 ? "· " : "✓ ")
                + (others == 0 ? "nessun arresto di altre app" : others + (others == 1 ? " arresto" : " arresti") + " di altre app: " + names)
                + " · launcher " + ours + " · versione " + version + " · prima dell'aggiornamento " + nOld
                + (nUnsure > 0 ? " · " + nUnsure + " con ora non affidabile (orologio non sincronizzato)" : "")
                + (updateMs > 0 ? "" : " · ora dell'aggiornamento non letta");
    }
}
