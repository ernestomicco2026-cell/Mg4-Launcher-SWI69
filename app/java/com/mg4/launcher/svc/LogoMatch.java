// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Map;

/**
 * 1.0.2 (punto 1a): come si abbina il nome di una stazione a un file di logo. Senza Android, provata in
 * tests/test_v102.py. Solo tre regole, nessuna corrispondenza «furba» automatica:
 * <ol>
 *   <li>nome esatto normalizzato (minuscole, solo lettere e cifre), anche con o senza «radio» davanti
 *   («Radio Comercial» = radiocomercial = comercial);</li>
 *   <li>alias del pacchetto (alias.txt, scritto a mano: sigla RDS o nome trasmesso = file);</li>
 *   <li>inizio del nome: un file di almeno 7 caratteri con cui il nome comincia («RTL 102.5 Traffic» → rtl1025),
 *   mai tagliando un numero («radio10» non vale per «radio101»). Solo nei paesi scelti.</li>
 * </ol>
 * Con la sola frequenza («FM 92.60») non c'è niente da abbinare: la stazione resta senza logo.
 */
public final class LogoMatch {
    /** 1.0.2 aggiunta J (issue SWI68 #81): almeno 4 caratteri, su un confine di parola, un solo candidato. */
    public static final int MIN_PREFIX = 4;

    private LogoMatch() {
    }

    /** Regole 1 e 2 su un pacchetto: chiave del file trovato, oppure null. */
    public static String exact(Map<String, ?> files, Map<String, String> alias, String norm) {
        if (norm == null || norm.isEmpty() || onlyFrequency(norm)) return null;
        if (files.containsKey(norm)) return norm;
        String a = alias.get(norm);
        if (a != null && files.containsKey(a)) return a;
        if (norm.startsWith("radio") && files.containsKey(norm.substring(5))) return norm.substring(5);
        if (files.containsKey("radio" + norm)) return "radio" + norm;
        if (norm.startsWith("radio")) {
            a = alias.get(norm.substring(5));
            if (a != null && files.containsKey(a)) return a;
        }
        return null;
    }

    /**
     * Regola 3 (1.0.2 aggiunta J): file con cui il nome comincia, solo se il file ha almeno MIN_PREFIX caratteri, finisce
     * su un confine di parola del nome trasmesso (raw, con spazi e segni) ed è L'UNICO candidato. Più candidati = nessun
     * logo per inizio parola (prima vinceva il più lungo: «90s90s» poteva prendere il logo di un'altra stazione).
     */
    public static String prefix(Iterable<String> keys, String norm, String raw) {
        java.util.List<String> c = prefixCandidates(keys, norm, raw);
        return c.size() == 1 ? c.get(0) : null;
    }

    /** Tutti i file validi per inizio parola (per contare i candidati anche tra più pacchetti). */
    public static java.util.List<String> prefixCandidates(Iterable<String> keys, String norm, String raw) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (norm == null || norm.isEmpty() || onlyFrequency(norm)) return out;
        java.util.Set<Integer> ends = wordEnds(raw);
        for (String k : keys) {
            if (k.length() < MIN_PREFIX || k.length() >= norm.length() || !norm.startsWith(k)) continue;
            if (!ends.contains(k.length())) continue;   // deve finire dove finisce una parola del nome
            if (!out.contains(k)) out.add(k);
        }
        return out;
    }

    /** Lunghezze (nel nome normalizzato) alle quali finisce una parola del nome trasmesso. */
    static java.util.Set<Integer> wordEnds(String raw) {
        java.util.Set<Integer> ends = new java.util.HashSet<>();
        if (raw == null) return ends;
        int len = 0;
        for (String w : raw.split("[^\\p{L}\\p{N}]+")) {
            int n = norm(w).length();
            if (n == 0) continue;
            len += n;
            ends.add(len);
        }
        return ends;
    }

    /** Nome normalizzato per i file dei loghi: minuscole, senza accenti, solo lettere e cifre. */
    public static String norm(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /** «fm9260», «fm10780», «9260»: solo la frequenza, nessun nome RDS. */
    public static boolean onlyFrequency(String norm) {
        return norm.matches("(fm|am|dab)\\d{3,6}|\\d{4,6}");
    }
}
