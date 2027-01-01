// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

/**
 * 0.4.3 (punto 5): tasti al volante. Sulla SWI69 R45 arrivano come broadcast com.saic.keyevent.hardkey.report (lo
 * ascolta la SystemUI originale, HardKeyManager) con gli extra android.intent.extra.hardkey.keycode (codici KeyEvent di
 * Android: 87 avanti, 88 indietro, 24/25 volume…), android.intent.extra.hardkey.down e android.intent.extra.hardkey.longpress.
 * Qui si ascoltano: per il log media.tastiVolante, per la prova del Controllo funzioni e per la USB 2 (avanti/indietro
 * passano alla sessione USB 2 solo se il sistema non l'ha già fatto, vedi MediaClient.onWheelSkip).
 * <p>
 * 0.4.6 (punto 15): nel Controllo funzioni compaiono anche i codici 297 e 298. Nella home originale EH32 (SwcManager →
 * ModeManager) 297/298 sono volume + / volume − (rotella: CarAudio volumeUp/volumeDown; dalla 1.0.4 esclusi, non si
 * imparano più), 299/300 indietro/avanti
 * (skipToPrevious/skipToNext alla sessione media), 301 play/pausa. Le auto possono essere diverse, quindi c'è un passo
 * guidato ("premi AVANTI", "premi INDIETRO") che registra il codice di ciascun tasto: i codici imparati diversi da
 * 87/88 diventano avanti/indietro anche per il launcher. Log tasti.volante.
 */
public final class WheelKeys {
    public static final String ACTION = "com.saic.keyevent.hardkey.report";
    private static final String EX_CODE = "android.intent.extra.hardkey.keycode", EX_DOWN = "android.intent.extra.hardkey.down",
            EX_LONG = "android.intent.extra.hardkey.longpress";
    public static final int NEXT = 87, PREV = 88;
    /** Codici della home originale EH32 (SwcManager): 299 indietro, 300 avanti. */
    public static final int EH32_PREV = 299, EH32_NEXT = 300;
    private static final String K_NEXT = "tastoAvanti", K_PREV = "tastoIndietro";
    private static volatile int learnedNext = -1, learnedPrev = -1;

    /**
     * 0.6.6: codici che non possono mai essere AVANTI o INDIETRO. Sono tasti di sistema e di navigazione, o codici che
     * Android usa già per altro. Il passo guidato li rifiuta; se erano già stati imparati (fino alla 0.6.5 il passo
     * salvava il primo tasto premuto, anche Home), all'avvio si cancellano; e non fanno mai uno skip.
     * Esempio: SWI69 4b86b690 e 595e5d3c con "tastoIndietro" = 3: Home cambiava la stazione 1,5 s dopo.
     */
    private static final android.util.SparseArray<String> EXCLUDED = new android.util.SparseArray<>();

    static {
        EXCLUDED.put(3, "Home");                 // KEYCODE_HOME
        EXCLUDED.put(4, "Indietro");             // KEYCODE_BACK
        EXCLUDED.put(5, "Chiamata");             // KEYCODE_CALL
        EXCLUDED.put(6, "Riaggancia");           // KEYCODE_ENDCALL
        EXCLUDED.put(24, "Volume +");            // KEYCODE_VOLUME_UP
        EXCLUDED.put(25, "Volume −");            // KEYCODE_VOLUME_DOWN
        EXCLUDED.put(26, "Accensione");          // KEYCODE_POWER
        EXCLUDED.put(82, "Menu");                // KEYCODE_MENU
        EXCLUDED.put(84, "Cerca");               // KEYCODE_SEARCH
        EXCLUDED.put(85, "Play/pausa");          // KEYCODE_MEDIA_PLAY_PAUSE
        EXCLUDED.put(86, "Stop");                // KEYCODE_MEDIA_STOP
        EXCLUDED.put(91, "Microfono muto");      // KEYCODE_MUTE
        EXCLUDED.put(126, "Play");               // KEYCODE_MEDIA_PLAY
        EXCLUDED.put(127, "Pausa");              // KEYCODE_MEDIA_PAUSE
        EXCLUDED.put(164, "Muto");               // KEYCODE_VOLUME_MUTE
        EXCLUDED.put(187, "App recenti");        // KEYCODE_APP_SWITCH
        EXCLUDED.put(219, "Assistente");         // KEYCODE_ASSIST
        EXCLUDED.put(220, "Luminosità −");       // KEYCODE_BRIGHTNESS_DOWN
        EXCLUDED.put(221, "Luminosità +");       // KEYCODE_BRIGHTNESS_UP
        EXCLUDED.put(223, "Spegni schermo");     // KEYCODE_SLEEP
        EXCLUDED.put(224, "Accendi schermo");    // KEYCODE_WAKEUP
        EXCLUDED.put(231, "Assistente vocale");  // KEYCODE_VOICE_ASSIST
        // 1.0.4 (punto 1b, tabella comune dei 4 launcher): rotella del volume dell'avviso SAIC, mai avanti/indietro.
        // Se erano stati imparati, repair() li cancella al primo avvio dopo lo sblocco (riga tasti.volante.riparati)
        EXCLUDED.put(LeverRoute.VOL_UP, "Volume + (rotella)");
        EXCLUDED.put(LeverRoute.VOL_DOWN, "Volume − (rotella)");
    }

    /** 0.6.6: nome del tasto escluso (Home, Indietro, …) oppure null se il codice può essere avanti/indietro. */
    public static String excluded(int code) {
        return code < 0 ? null : EXCLUDED.get(code);
    }

    public interface Listener {
        void onKey(int code, boolean down, boolean longPress);
    }

    private static boolean registered;
    private static volatile Listener probe, media;
    private static int count;
    private static final java.util.TreeMap<Integer, Integer> perCode = new java.util.TreeMap<>();

    private WheelKeys() {}

    public static synchronized void start(Context c) {
        if (registered) return;
        android.content.SharedPreferences sp = c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        learnedNext = sp.getInt(K_NEXT, -1);
        learnedPrev = sp.getInt(K_PREV, -1);
        repair(sp);
        try {
            c.getApplicationContext().registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent i) {
                    int code = i.getIntExtra(EX_CODE, -1);
                    boolean down = i.getBooleanExtra(EX_DOWN, false), lp = i.getBooleanExtra(EX_LONG, false);
                    note(code, down, lp);
                    if (!down && !lp) unhandled(code);
                    Listener l = probe;
                    if (l != null) l.onKey(code, down, lp);
                    Listener m = media;
                    if (m != null) m.onKey(code, down, lp);
                }
            }, new IntentFilter(ACTION));
            registered = true;
            Diag.put("media.tastiVolante", "in ascolto (" + ACTION + ") · nessun tasto visto finora");
        } catch (Throwable e) {
            Diag.error("media.tastiVolante", e.toString());
        }
    }

    /**
     * 0.6.6: riparazione delle auto già sbagliate. Un codice escluso salvato come avanti o indietro si cancella; si
     * torna ai codici di serie (87/88, 299/300). Log tasti.volante.riparati, solo quando cancella qualcosa (poi il
     * codice non c'è più, quindi una volta).
     */
    private static void repair(android.content.SharedPreferences sp) {
        // 1.0.4: 297/298 (volume) sono in EXCLUDED: se salvati come avanti/indietro si cancellano qui, gli altri restano
        StringBuilder sb = new StringBuilder();
        android.content.SharedPreferences.Editor e = sp.edit();
        String n = excluded(learnedNext), p = excluded(learnedPrev);
        if (n != null) {
            sb.append("avanti ").append(learnedNext).append(" (").append(n).append(")");
            e.remove(K_NEXT);
            learnedNext = -1;
        }
        if (p != null) {
            sb.append(sb.length() == 0 ? "" : " · ").append("indietro ").append(learnedPrev).append(" (").append(p).append(")");
            e.remove(K_PREV);
            learnedPrev = -1;
        }
        if (sb.length() == 0) return;
        e.apply();
        Diag.put("tasti.volante.riparati", "tolto " + sb + ": tasto di sistema, non può essere avanti/indietro · ora in uso: " + learnedText());
    }

    /** 0.6.6: Impostazioni → Media «Azzera»: si torna ai codici di serie. */
    public static void reset(Context c) {
        c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).edit().remove(K_NEXT).remove(K_PREV).apply();
        String was = "avanti " + learnedNext + " · indietro " + learnedPrev;
        learnedNext = -1;
        learnedPrev = -1;
        Diag.put("tasti.volante", "azzerati dalle impostazioni (prima: " + was + ") · ora in uso: " + learnedText());
    }

    /** 0.6.6: codici imparati (-1 = nessuno): avanti, indietro. */
    public static int[] learnedCodes() {
        return new int[]{learnedNext, learnedPrev};
    }

    /** Prova del Controllo funzioni: riceve i tasti finché non si rimette null. */
    public static void setProbe(Listener l) {
        probe = l;
    }

    /** MediaClient: avanti/indietro per la USB 2. */
    static void setMedia(Listener l) {
        media = l;
    }

    /**
     * 1.0.2 aggiunta E (segnalazione SWI132 R25): pressione della levetta destra = play/pausa. Le auto mandano 301
     * (codice della home EH32, migliaia di volte nei log SWI69/132/133); alcune anche i codici di Android 85, 79, 126,
     * 127. Il 301 lo eseguiva solo la home MG quando era in vita: il launcher non l'ha mai gestito, così la pressione non
     * faceva più niente. Home (3) resta escluso: non cambia mai sorgente né stazione.
     */
    public static boolean isPlayPause(int code) {
        return LeverRoute.kind(code, learnedNext, learnedPrev) == LeverRoute.PLAY;
    }

    private static final java.util.Map<Integer, String> unhandledDay = new java.util.HashMap<>();

    /** Log tasti.volante solo per un tasto che il launcher non gestisce: una riga per codice al giorno. */
    private static synchronized void unhandled(int code) {
        if (code < 0 || isSkip(code) || isPlayPause(code)) return;
        String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        if (day.equals(unhandledDay.get(code))) return;
        unhandledDay.put(code, day);
        Diag.put("tasti.volante", "codice " + code + " (" + name(code) + "): non gestito dal launcher, lasciato al sistema"
                + (code == 3 ? " (Home: mai cambio di sorgente o stazione)" : ""));
    }

    public static boolean isSkip(int code) {
        return direction(code) != 0;
    }

    /** 1 avanti, -1 indietro, 0 nessuno dei due: codici di Android, della home EH32 e quelli imparati nel passo guidato. */
    public static int direction(int code) {
        // 0.6.6: Home, Indietro, Menu… non sono mai uno skip, anche se fossero stati imparati
        if (code < 0 || excluded(code) != null) return 0;
        if (code == learnedNext) return 1;
        if (code == learnedPrev) return -1;
        if (code == NEXT || code == EH32_NEXT) return 1;
        if (code == PREV || code == EH32_PREV) return -1;
        return 0;
    }

    /** Codice imparato nel passo guidato del Controllo funzioni. */
    public static boolean learned(int code) {
        return code > 0 && (code == learnedNext || code == learnedPrev);
    }

    /** true per i codici che il sistema esegue già da solo (87/88 di Android): il launcher non li ripete. */
    public static boolean standard(int code) {
        return code == NEXT || code == PREV;
    }

    /** Passo guidato del Controllo funzioni: codici di AVANTI e INDIETRO (-1 = non premuto). */
    public static void learn(Context c, int next, int prev) {
        // 0.6.6: un codice escluso non si salva mai (il passo guidato li rifiuta già; questo è il ripiego)
        if (excluded(next) != null) next = -1;
        if (excluded(prev) != null) prev = -1;
        android.content.SharedPreferences.Editor e = c.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).edit();
        if (next > 0) {
            learnedNext = next;
            e.putInt(K_NEXT, next);
        }
        if (prev > 0 && prev != next) {
            learnedPrev = prev;
            e.putInt(K_PREV, prev);
        }
        e.apply();
        Diag.put("tasti.volante", "imparati: avanti " + (next > 0 ? next + " (" + name(next) + ")" : "non premuto")
                + " · indietro " + (prev > 0 ? prev + " (" + name(prev) + ")" : "non premuto")
                + (next > 0 && next == prev ? " · stesso codice per i due tasti: indietro non salvato" : "")
                + " · in uso: avanti " + learnedNext + ", indietro " + learnedPrev);
    }

    public static String learnedText() {
        return "avanti " + (learnedNext > 0 ? String.valueOf(learnedNext) : "87/300") + " · indietro " + (learnedPrev > 0 ? String.valueOf(learnedPrev) : "88/299");
    }

    public static String name(int code) {
        switch (code) {
            case 24: return "volume +";
            case 25: return "volume −";
            case 164: return "muto";
            case 85: return "play/pausa";
            case PREV: return "indietro";
            case NEXT: return "avanti";
            case 297: return "volume +";   // 1.0.4: mai della levetta, neanche se imparato in passato
            case 298: return "volume −";
            case EH32_PREV: return "indietro (home EH32)";
            case EH32_NEXT: return "avanti (home EH32)";
            case 301: return "play/pausa (home EH32)";
            case 3: return "home";
            case 5: return "chiama";
            case 6: return "riaggancia";
            case 220: case 221: return "luminosità";
            default: return code == learnedNext ? "avanti (imparato)" : code == learnedPrev ? "indietro (imparato)" : "codice " + code;
        }
    }

    private static synchronized void note(int code, boolean down, boolean lp) {
        Studio.key(code);   // 1.3.7
        count++;
        Integer n = perCode.get(code);
        perCode.put(code, n == null ? 1 : n + 1);
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<Integer, Integer> e : perCode.entrySet()) {
            sb.append(sb.length() == 0 ? "" : ", ").append(e.getKey()).append(" ").append(name(e.getKey())).append(" ×").append(e.getValue());
        }
        int kind = LeverRoute.kind(code, learnedNext, learnedPrev);
        String route = kind == LeverRoute.NONE ? "sistema (non è un tasto della levetta)"
                : down || lp ? "al rilascio (una pressione lunga è un solo salto)" : "in attesa dell'auto (fino a " + LeverRoute.WAIT_MS + " ms)";
        lastLine = "ultimo codice " + code + " (" + name(code) + ") giù " + down + " lungo " + lp
                + " · sorgente " + MediaClient.currentSourceName() + " · visti " + count + " eventi: " + sb;
        Diag.put("media.tastiVolante", lastLine + " · instradamento " + route);
    }

    private static volatile String lastLine = "";

    /** 1.0.3 (punto 1): instradamento deciso da MediaClient per l'ultimo tasto della levetta (mai «—»). */
    static void route(int code, String route) {
        Diag.put("media.tastiVolante", lastLine + " · instradamento " + route);
    }
}
