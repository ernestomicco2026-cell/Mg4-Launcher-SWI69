// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.3 (punto 2): verifiche che partivano troppo presto all'accensione (radio non ancora in onda, orologio al 01/01) e
 * segnavano ✗ per sbaglio. Si scrivono solo quando la condizione è pronta; se non succede entro 2 minuti dall'avvio
 * scrivono «non controllato», mai ✗. Senza Android: prove in tests/java (V103Check).
 */
public final class CheckGate {
    private CheckGate() {}

    public static final long MAX_WAIT_MS = 120_000;
    public static final int READY = 0, WAIT = 1, GIVE_UP = 2;

    /** Orologio giusto: dopo il 1° gennaio 2026 (all'accensione l'infotainment parte dal 01/01 di un anno vecchio). */
    public static boolean clockOk(long epochMs) {
        return epochMs >= 1767225600000L;   // 2026-01-01T00:00:00Z
    }

    public static int state(boolean ready, long sinceStartMs) {
        if (ready) return READY;
        return sinceStartMs >= MAX_WAIT_MS ? GIVE_UP : WAIT;
    }
}
