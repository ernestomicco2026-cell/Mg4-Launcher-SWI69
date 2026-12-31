// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 8, dai log del 25/12): tocchi vicini su volante e sedili riscaldati. Regolando il sedile del passeggero con
 * tocchi veloci un tocco era finito sul tasto del volante e l'aveva spento. Un tocco su volante o sedili che arriva entro
 * {@link #WINDOW_MS} da un tocco su un ALTRO di questi tasti si ignora; tocchi ripetuti sullo stesso tasto passano. Vale
 * per la barra e per il menu Clima. Senza Android: prove in tests/java (V103Check).
 */
public final class TouchGuard {
    public static final long WINDOW_MS = 400;
    private String lastId;
    private long lastAt = -1;

    /** true = esegui il tocco; false = ignoralo (troppo vicino a un tocco su un altro tasto). */
    public synchronized boolean accept(String id, long nowMs) {
        boolean ok = lastId == null || id.equals(lastId) || lastAt < 0 || nowMs - lastAt >= WINDOW_MS || nowMs < lastAt;
        if (ok) {
            lastId = id;
            lastAt = nowMs;
        }
        return ok;
    }

    public static final TouchGuard HEAT = new TouchGuard();
}
