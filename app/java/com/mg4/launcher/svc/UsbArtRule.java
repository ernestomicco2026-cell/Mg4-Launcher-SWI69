// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.4 (punto 7, issue SWI132 #7): regole della copertina della musica USB (USB e USB 2), senza Android (V104Check).
 * Ordine della ricerca, sulla sola sessione media della USB: ALBUM_ART, ART, DISPLAY_ICON, icona della descrizione,
 * indirizzi *_URI (solo locali: content://, file://, android.resource://, mai internet), poi l'immagine della voce in onda
 * nella coda della stessa sessione. I file della chiavetta non si aprono mai. L'immagine si riduce a {@link #MAX_PX} (la
 * misura più grande in cui si mostra) e si tiene solo quella del brano in onda: al cambio di brano quella vecchia sparisce.
 */
public final class UsbArtRule {
    private UsbArtRule() {}

    /** Lato più lungo dell'immagine tenuta (riquadro Media grande). */
    public static final int MAX_PX = 360;
    /** Immagine oltre questo numero di pixel = rotta o enorme: non si usa. */
    public static final long MAX_PIXELS = 4096L * 4096L;

    /** Indirizzo locale leggibile senza internet. */
    public static boolean local(String uri) {
        if (uri == null) return false;
        String u = uri.trim().toLowerCase(java.util.Locale.ROOT);
        return u.startsWith("content://") || u.startsWith("file://") || u.startsWith("android.resource://");
    }

    /** Tipo dell'indirizzo per il log (mai il percorso). */
    public static String kind(String uri) {
        if (uri == null || uri.trim().isEmpty()) return "vuoto";
        if (local(uri)) return "locale";
        String u = uri.trim().toLowerCase(java.util.Locale.ROOT);
        return u.startsWith("http://") || u.startsWith("https://") ? "internet" : "altro";
    }

    /** Immagine utilizzabile (misure sensate). */
    public static boolean usable(int w, int h) {
        return w > 0 && h > 0 && (long) w * h <= MAX_PIXELS;
    }

    /** Misura ridotta {w, h} con il lato lungo al più MAX_PX (mai ingrandita). */
    public static int[] scaled(int w, int h) {
        int m = Math.max(w, h);
        if (m <= MAX_PX) return new int[]{w, h};
        float k = MAX_PX / (float) m;
        return new int[]{Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k))};
    }

    /** Conteggio dei brani con e senza copertina in questo avvio (per impronta del brano, mai titoli). */
    public static final class Tally {
        private final java.util.Map<Integer, String> seen = new java.util.LinkedHashMap<>();
        private final java.util.Map<String, Integer> from = new java.util.TreeMap<>();

        /** Primo esito per il brano (key = impronta); fonte vuota = senza copertina. Un brano si conta una volta sola, ma
         * se all'inizio era senza e poi arriva la copertina passa tra quelli con. */
        public synchronized void note(int key, String source) {
            String old = seen.get(key);
            if (old != null && (!old.isEmpty() || source.isEmpty())) return;
            seen.put(key, source);
        }

        public synchronized int with() {
            int n = 0;
            for (String s : seen.values()) if (!s.isEmpty()) n++;
            return n;
        }

        public synchronized int without() {
            return seen.size() - with();
        }

        public synchronized String sources() {
            from.clear();
            for (String s : seen.values()) if (!s.isEmpty()) from.put(s, from.containsKey(s) ? from.get(s) + 1 : 1);
            if (from.isEmpty()) return "nessuna";
            StringBuilder b = new StringBuilder();
            for (java.util.Map.Entry<String, Integer> e : from.entrySet()) b.append(b.length() == 0 ? "" : ", ").append(e.getKey()).append(" ×").append(e.getValue());
            return b.toString();
        }
    }
}
