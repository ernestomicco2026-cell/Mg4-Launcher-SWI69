// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 1, regola comune dei 4 launcher): chi esegue i tasti della levetta destra del volante.
 *
 * <p>Tabella comune dei 4 launcher (1.0.4, issue SWI132 #6). Avviso SAIC (com.saic.keyevent.hardkey.report) e codice
 * KEY_CODE della SystemUI: 297 / 1 = volume +, 298 / 2 = volume − (rotella: mai della levetta), 299 / 4 = indietro,
 * 300 / 5 = avanti, 301 / 3 = pressione. Alcune auto mandano anche i tasti di Android 87/88 e 85/79/126/127. Sulla SWI69
 * la tabella era già giusta dalla 1.0.3 (WheelKeys, home EH32 SwcManager); dalla 1.0.4 297 e 298 non si possono
 * neanche più imparare come avanti/indietro (WheelKeys.EXCLUDED).</p>
 *
 * <p>Regola: si ricorda sorgente e stato, si aspetta fino a {@link #WAIT_MS}; se nel frattempo l'auto ha cambiato
 * stazione/brano o stato da sola il launcher non fa niente, altrimenti esegue il comando sulla sorgente in onda. Mai in
 * retromarcia con la telecamera davanti, mai durante una chiamata, mai con Android Auto / CarPlay. Classe senza Android:
 * provata in tests/java (V103Check).</p>
 */
public final class LeverRoute {
    private LeverRoute() {}

    public static final long WAIT_MS = 500;
    /** Due codici dello stesso tasto (es. 300 e 87) entro questo tempo sono una sola pressione. */
    public static final long SAME_PRESS_MS = 300;

    public static final int NONE = 0, NEXT = 1, PREV = 2, PLAY = 3;

    /** Sorgenti (stessi numeri di MediaClient.SRC_*). */
    static final int SRC_RADIO = 1, SRC_CARPLAY = 5, SRC_AAUTO = 6;

    public static final int T_CALL = 1, T_REVERSE = 2, T_PROJECTION = 3, T_RADIO = 4, T_MG4RADIO = 5, T_SESSION = 6, T_NOTHING = 7;

    /** Codici dell'avviso SAIC della rotella del volume. */
    public static final int VOL_UP = 297, VOL_DOWN = 298;
    /** Codici in uso per la levetta (per verifica.levetta). */
    public static final String CODES = "avanti 300, indietro 299, pressione 301";

    /** 297 / 298: rotella del volume, mai della levetta. */
    public static boolean isVolume(int code) {
        return code == VOL_UP || code == VOL_DOWN;
    }

    /** Tasto della levetta per questo codice (codici imparati nel Controllo funzioni compresi). 297/298 = volume, sempre NONE. */
    public static int kind(int code, int learnedNext, int learnedPrev) {
        if (code <= 0 || isVolume(code)) return NONE;   // 1.0.4: anche se imparati in passato
        if (code == learnedNext) return NEXT;
        if (code == learnedPrev) return PREV;
        switch (code) {
            case 87:
            case 300:
                return NEXT;
            case 88:
            case 299:
                return PREV;
            case 301:
            case 85:
            case 79:
            case 126:
            case 127:
                return PLAY;
            default:
                return NONE;
        }
    }

    /** Dove va il comando, deciso al momento della pressione (prima dell'attesa). */
    public static int target(boolean inCall, boolean reverseCamera, int source, boolean mg4RadioLinked, boolean hasSource) {
        if (inCall) return T_CALL;
        if (reverseCamera) return T_REVERSE;
        if (source == SRC_CARPLAY || source == SRC_AAUTO) return T_PROJECTION;
        if (!hasSource) return T_NOTHING;
        if (source == SRC_RADIO) return mg4RadioLinked ? T_MG4RADIO : T_RADIO;
        return T_SESSION;
    }

    /** Il launcher non deve fare niente: tasto da lasciare (chiamata, R, AA/CarPlay, nessuna sorgente). */
    public static boolean ignored(int target) {
        return target == T_CALL || target == T_REVERSE || target == T_PROJECTION || target == T_NOTHING;
    }

    /** L'auto ha già eseguito il tasto da sola: stazione/brano o stato «in riproduzione» cambiati durante l'attesa. */
    public static boolean carDid(String keyBefore, boolean playingBefore, String keyAfter, boolean playingAfter) {
        return !eq(keyBefore, keyAfter) || playingBefore != playingAfter;
    }

    /** Una seconda pressione arrivata troppo presto dopo la prima (doppio codice dello stesso tasto). */
    public static boolean samePress(int kind, long at, int lastKind, long lastAt) {
        return kind != NONE && kind == lastKind && lastAt >= 0 && at - lastAt >= 0 && at - lastAt < SAME_PRESS_MS;
    }

    /** Comando del contratto MG4 Radio per il tasto. */
    public static String mg4RadioCmd(int kind, boolean playing) {
        switch (kind) {
            case NEXT: return "avanti";
            case PREV: return "indietro";
            case PLAY: return playing ? "pausa" : "play";
            default: return "";
        }
    }

    /** 1.0.5 (punto 1, log): quanto si aspetta l'effetto del comando del launcher prima di scrivere ✗. */
    public static final long VERIFY_STEP_MS = 500;

    public static long verifyMs(int target) {
        return target == T_RADIO || target == T_MG4RADIO ? 4000 : 1500;
    }

    /** Testo dell'instradamento per media.tastiVolante (mai «—»). */
    public static String text(int target, String session, long carMs) {
        if (carMs >= 0) return "auto (da sola in " + carMs + " ms)";
        switch (target) {
            case T_CALL: return "ignorato (chiamata)";
            case T_REVERSE: return "ignorato (R)";
            case T_PROJECTION: return "ignorato (AA-CarPlay)";
            case T_NOTHING: return "ignorato (nessuna sorgente)";
            case T_RADIO: return "launcher → radio";
            case T_MG4RADIO: return "launcher → MG4 Radio";
            default: return "launcher → sessione " + (session == null || session.isEmpty() ? "media" : session);
        }
    }

    public static String name(int kind) {
        switch (kind) {
            case NEXT: return "avanti";
            case PREV: return "indietro";
            case PLAY: return "pressione";
            default: return "nessuno";
        }
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }
}
