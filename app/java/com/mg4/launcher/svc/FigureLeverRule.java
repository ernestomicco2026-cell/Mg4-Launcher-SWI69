// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.5 (punto 2): leva delle frecce per la figura dell'auto, senza Android (prove in V105Check). Tiene l'ultimo valore
 * arrivato da una delle fonti e dice quando la freccia va spenta:
 * <ul>
 *   <li>AVVISO: l'auto manda da sola la posizione della leva (TurnLever, anche in marcia);</li>
 *   <li>AVM: proprietà di sistema dell'AVM (360° originale), solo in marcia e solo se l'avviso non c'è;</li>
 *   <li>TELECAMERA: valore già letto dalla telecamera delle frecce, come prima della 1.0.5;</li>
 *   <li>LETTURA: lettura di sempre, in P e ferma.</li>
 * </ul>
 * Se le fonti non sono d'accordo vale la più recente. Mai una freccia rimasta accesa: collegamento perso, home non più
 * davanti o nessuna fonte che la possa spegnere = spenta.
 */
public final class FigureLeverRule {
    public static final int NONE = 0, LETTURA = 1, TELECAMERA = 2, AVM = 3, AVVISO = 4;
    /** Ogni quanto si legge la proprietà dell'AVM in marcia. */
    public static final long AVM_MS = 500;

    private int value = -1, src = NONE;
    private long at = Long.MIN_VALUE;
    private boolean hooked;

    /** Valore valido della leva: 0 spenta, 1 sinistra, 2 destra, 3 quattro frecce. Il resto = spenta. */
    public static int clean(int v) {
        return v >= 1 && v <= 3 ? v : 0;
    }

    /** -1 = nessuna fonte (la figura non disegna frecce). */
    public int value() {
        return value;
    }

    public int source() {
        return src;
    }

    public boolean hooked() {
        return hooked;
    }

    /** L'avviso dell'auto è agganciato o no. Perso con la freccia accesa = freccia spenta. */
    public void hooked(boolean on) {
        if (hooked && !on && src != AVM) clear();
        hooked = on;
    }

    /** Valore da una fonte, letto (o arrivato) al tempo when. Uno più vecchio dell'ultimo non conta. */
    public void offer(int v, long when, int from) {
        if (when < at) return;
        int c = clean(v);
        at = when;
        // stesso valore dell'avviso agganciato: resta dell'avviso, che poi lo spegnerà
        if (c == value && src == AVVISO && hooked) return;
        value = c;
        src = from;
    }

    /** Giro senza nessuna lettura (in marcia, senza telecamera delle frecce): un valore che nessuno aggiornerà si spegne. */
    public void nothingRead() {
        if (!hooked && (src == LETTURA || src == TELECAMERA)) clear();
    }

    /** La proprietà dell'AVM non c'è (più). */
    public void noAvm() {
        if (src == AVM) clear();
    }

    /** Home non più davanti, voce spenta. */
    public void reset() {
        clear();
        hooked = false;
        at = Long.MIN_VALUE;
    }

    private void clear() {
        value = -1;
        src = NONE;
    }

    /** Si legge adesso la proprietà dell'AVM? Solo in marcia, con la figura in ascolto e senza l'avviso dell'auto. */
    public static boolean readAvm(boolean listening, boolean hooked, boolean moving) {
        return listening && !hooked && moving;
    }

    public static String name(int s) {
        switch (s) {
            case AVVISO: return "avviso";
            case AVM: return "AVM";
            case TELECAMERA: return "telecamera delle frecce";
            case LETTURA: return "lettura in P";
            default: return "nessuna";
        }
    }

    /** verifica.frecceFigura: ✗ se una freccia è arrivata e non è stata disegnata, · se non ne è arrivata nessuna. */
    public static String mark(int arrived, int missed) {
        return missed > 0 ? "✗" : arrived == 0 ? "·" : "✓";
    }
}
