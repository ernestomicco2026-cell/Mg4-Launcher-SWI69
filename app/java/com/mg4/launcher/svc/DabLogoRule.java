// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 2, regola comune, SWI68 #81): quando un logo trasmesso in DAB (slideshow / logo del servizio) si può
 * salvare. Con ricezione debole un'immagine di un'altra stazione dello stesso multiplex finiva salvata sotto il nome
 * della stazione in onda («90s90s»). Si salva solo se:
 * <ul>
 *   <li>la stazione in onda è nota per SId (logo legato al servizio, non al solo nome);</li>
 *   <li>la stazione non è cambiata mentre arrivava (niente sintonia negli ultimi {@link #AFTER_TUNE_MS});</li>
 *   <li>doppia lettura uguale (scelta confermata da Ernesto il 28/12): la stessa immagine vista due volte di fila per la
 *   stessa stazione, a distanza di almeno {@link #MIN_GAP_MS}. Sulla SWI69 il servizio radio non dà una misura del
 *   segnale: la doppia lettura ne fa le veci (con segnale debole l'immagine cambia o si interrompe).</li>
 * </ul>
 * Altrimenti il logo si mostra ma non si salva. Senza Android: prove in tests/java (V103Check).
 */
public final class DabLogoRule {
    private DabLogoRule() {}

    public static final long AFTER_TUNE_MS = 3000, MIN_GAP_MS = 800;

    public static final int SAVE = 0, NO_SID = 1, JUST_TUNED = 2, FIRST_READ = 3, DIFFERENT = 4;

    public static int decide(long sid, long sinceTuneMs, String key, long hash, String prevKey, long prevHash, long sincePrevMs) {
        if (sid == 0) return NO_SID;
        if (sinceTuneMs >= 0 && sinceTuneMs < AFTER_TUNE_MS) return JUST_TUNED;
        if (prevKey == null || !prevKey.equals(key) || sincePrevMs < 0) return FIRST_READ;
        if (prevHash != hash) return DIFFERENT;
        if (sincePrevMs < MIN_GAP_MS) return FIRST_READ;
        return SAVE;
    }

    public static String text(int d) {
        switch (d) {
            case SAVE: return "salvato (stessa immagine letta due volte, stazione invariata)";
            case NO_SID: return "non salvato: stazione senza SId (logo non legato al servizio)";
            case JUST_TUNED: return "non salvato: stazione appena cambiata";
            case DIFFERENT: return "non salvato: immagine diversa dalla lettura prima (segnale debole o altra stazione)";
            default: return "in attesa della seconda lettura";
        }
    }
}
