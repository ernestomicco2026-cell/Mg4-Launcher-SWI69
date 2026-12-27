// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto F): «Levetta: solo stazioni preferite». Avanti/indietro passano alla preferita successiva o
 * precedente, in ordine, ricominciando dall'inizio alla fine della lista. Se la stazione in onda non è tra le preferite
 * si va alla prima. Senza preferite: -1 (come oggi, tutte le stazioni). Senza Android, provata in tests.
 */
public final class FavCycle {
    private FavCycle() {}

    /** n preferite, current = posizione della stazione in onda tra le preferite (-1 se non c'è). */
    public static int next(int n, int current, boolean forward) {
        if (n <= 0) return -1;
        if (current < 0 || current >= n) return 0;
        return forward ? (current + 1) % n : (current - 1 + n) % n;
    }

    /** Stessa stazione: FM/AM per frequenza, DAB per SId (o per nome se il SId non è noto). */
    public static boolean same(boolean dabA, int khzA, long sidA, String nameA, boolean dabB, int khzB, long sidB, String nameB) {
        if (dabA != dabB) return false;
        if (!dabA) return khzA > 0 && khzA == khzB;
        if (sidA != 0 && sidB != 0) return sidA == sidB;
        return nameA != null && nameB != null && !nameA.trim().isEmpty() && nameA.trim().equalsIgnoreCase(nameB.trim());
    }
}
