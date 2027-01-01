// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4 (punto 3, issue SWI68 #89): titoli turchi della musica USB. I tag scritti in Windows-1254 arrivano già letti come
 * Latin-1 («Çakýl Taþlarý»): qui si rimettono a posto sei lettere (ý→ı, þ→ş, ð→ğ, Ý→İ, Þ→Ş, Ð→Ğ). Solo per quello che si
 * mostra (riquadro Media, barra in basso, elenco dei brani USB), solo con la sorgente USB o USB 2 e solo con la lingua del
 * launcher turca (o quella di Android col launcher su automatico): in islandese queste lettere sono giuste, e la ý anche in
 * ceco e slovacco. Per riconoscere o avviare un brano si usa sempre il testo originale. Classe senza Android (V104Check).
 */
public final class TitleFix {
    private TitleFix() {}

    private static final java.util.Set<Integer> FIXED = new java.util.HashSet<>();
    private static volatile String lastState = "";

    /** Le sei lettere; null o vuoto restano come sono. */
    public static String fix(String s) {
        if (s == null || s.isEmpty()) return s;
        StringBuilder b = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i), r;
            switch (c) {
                case 'ý': r = 'ı'; break;
                case 'þ': r = 'ş'; break;
                case 'ð': r = 'ğ'; break;
                case 'Ý': r = 'İ'; break;
                case 'Þ': r = 'Ş'; break;
                case 'Ð': r = 'Ğ'; break;
                default: r = c;
            }
            if (r != c && b == null) b = new StringBuilder(s);
            if (b != null) b.setCharAt(i, r);
        }
        return b == null ? s : b.toString();
    }

    /** true se la correzione si applica: lingua effettiva turca e sorgente USB (usb = sorgente USB o USB 2). */
    public static boolean active(String lang, boolean usb) {
        return usb && "tr".equals(lang);
    }

    /** Motivo per verifica.titoliUsb. */
    public static String reason(String lang, boolean usb) {
        if (!"tr".equals(lang)) return "lingua " + (lang == null ? "?" : lang) + " (solo col turco)";
        return usb ? "lingua turca e sorgente USB" : "sorgente non USB";
    }

    /** Testo da mostrare; conta i titoli corretti (senza tenerli: solo un'impronta). */
    public static String shown(String s, String lang, boolean usb) {
        if (!active(lang, usb)) return s;
        String f = fix(s);
        if (f != null && !f.equals(s)) {
            synchronized (FIXED) {
                FIXED.add(s.hashCode());
            }
        }
        return f;
    }

    public static int fixedCount() {
        synchronized (FIXED) {
            return FIXED.size();
        }
    }

    /** Riga di verifica.titoliUsb (mai i titoli); null se non è cambiato niente dall'ultima. */
    public static String verifyLine(String lang, boolean usb) {
        boolean on = active(lang, usb);
        String line = (on ? "✓ correzione attiva" : "· correzione non attiva") + " · motivo: " + reason(lang, usb)
                + " · titoli corretti in questo avvio " + fixedCount();
        if (line.equals(lastState)) return null;
        lastState = line;
        return line;
    }

    /** Solo per le prove. */
    static void resetForTest() {
        synchronized (FIXED) {
            FIXED.clear();
        }
        lastState = "";
    }
}
