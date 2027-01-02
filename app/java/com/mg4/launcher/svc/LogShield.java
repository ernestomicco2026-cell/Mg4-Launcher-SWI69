// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.0.5 (studio dei dati 4G, punto 5): protezione dei log. L'unica funzione che toglie i dati riservati dal testo che esce
 * dal launcher (log inviati, log salvati, rapporti, file rimasti in coda): passa da {@link Diag#outgoing}.
 * <p>
 * Si nasconde il VALORE, la riga resta: campi avnid, avn_id, token, uid, sign, aesKey, imsi, iccid, imei, vin seguiti da
 * «=» o «:» (anche accessToken, "token":"…", token%3D…) e i numeri di 15 cifre o più. Il confronto è sul nome del campo:
 * «assign», «design», «Vincolo» non c'entrano.
 * <p>
 * Restano, perché servono e non sono dati di nessuno (righe vere dei log delle auto): il token di una finestra Android
 * (token=Token{… ActivityRecord{…}), l'uid di un processo Android accanto al pid o in una
 * SecurityException, gli indirizzi di 16 cifre dei crash
 * nativi («#07 pc 000000000008309c», «x12  …»), i massimi dei numeri scritti dal sistema (OldestInputEvent, size_t) e le
 * cifre dopo la virgola di un numero. Senza Android: si prova con java.
 */
public final class LogShield {
    private LogShield() {}

    public static final String HIDDEN = "<nascosto>";

    /** Nome del campo (gruppo 1), separatore (2), valore (3). */
    private static final Pattern FIELD = Pattern.compile(
            "((?i:avn_?id|token|imsi|iccid|imei|aes_?key)|(?<![A-Za-z0-9])(?i:uid|sign|vin)|(?<=[a-z0-9])(?:Uid|UID|Sign|Vin|VIN))"
                    + "(\\d?[\"'\\\\]{0,3}[ \\t]{0,4}(?:[=:]|%3[DdAa])[ \\t]{0,4})"
                    + "(\\\\?\"[^\"\n]*\"?|'[^'\n]*'?|\\[[^\\]\\n]*\\]?|(?i:bearer|basic)[ \\t]+[^\\s,;&\"'}]+|[^\\s,;&\"'(){}\\[\\]]+)");

    private static final Pattern DIGITS = Pattern.compile("(?<!\\d)(?<!\\d\\.)\\d{15,}");
    /** Registro o indirizzo di un crash nativo, subito prima delle 16 cifre. */
    private static final Pattern NATIVE = Pattern.compile("(?:^|\\s)(?:pc|sp|lr|ip|fp|pst|x\\d{1,2}|r\\d{1,2})\\s+$");
    private static final Pattern PID = Pattern.compile("(?i)pid\\s*[=:]\\s*\\d+\\W*$");

    /** Testo ripulito; in hidden[0], se c'è, il numero dei valori nascosti adesso (quelli già nascosti non contano). */
    public static String clean(String s, int[] hidden) {
        if (s == null || s.isEmpty()) return s;
        int n = 0;
        Matcher m = FIELD.matcher(s);
        StringBuilder out = null;
        int from = 0;
        while (m.find()) {
            if (keepField(s, m)) continue;
            if (out == null) out = new StringBuilder(s.length());
            out.append(s, from, m.start(3)).append(HIDDEN);
            from = m.end(3);
            n++;
        }
        String t = out == null ? s : out.append(s, from, s.length()).toString();
        m = DIGITS.matcher(t);
        out = null;
        from = 0;
        while (m.find()) {
            if (keepDigits(t, m.start(), m.end())) continue;
            if (out == null) out = new StringBuilder(t.length());
            out.append(t, from, m.start()).append(HIDDEN);
            from = m.end();
            n++;
        }
        if (hidden != null && hidden.length > 0) hidden[0] = n;
        return out == null ? t : out.append(t, from, t.length()).toString();
    }

    private static boolean keepField(String s, Matcher m) {
        String v = m.group(3);
        if (v.startsWith(HIDDEN) || "null".equals(v)) return true;
        String f = m.group(1);
        int e = m.end(3);
        if ("token".equalsIgnoreCase(f)) return "Token".equals(v) && e < s.length() && s.charAt(e) == '{';
        if (!"uid".equalsIgnoreCase(f) || v.length() > 7 || !allDigits(v)) return false;
        // uid di Android: un numero breve subito dopo «pid=…», o nella riga di una SecurityException di Android
        String before = s.substring(Math.max(s.lastIndexOf('\n', m.start()) + 1, m.start() - 250), m.start());
        return PID.matcher(before).find() || before.contains("SecurityException");
    }

    private static boolean keepDigits(String s, int a, int b) {
        String d = s.substring(a, b);
        if ("9223372036854775807".equals(d) || "9223372036854775808".equals(d)) return true;
        if (b - a == 20 && d.startsWith("1844674407370955")) return true;   // size_t «-1» e vicini, scritto da libc
        // 16 cifre esadecimali intere («000000000008309c»): il pezzo di sole cifre può essere più corto
        int from = a, to = b;
        while (from > 0 && hex(s.charAt(from - 1))) from--;
        while (to < s.length() && hex(s.charAt(to))) to++;
        return to - from == 16 && NATIVE.matcher(s.substring(Math.max(0, from - 8), from)).find();
    }

    private static boolean hex(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'f';
    }

    private static boolean allDigits(String v) {
        for (int i = 0; i < v.length(); i++) if (v.charAt(i) < '0' || v.charAt(i) > '9') return false;
        return !v.isEmpty();
    }
}
