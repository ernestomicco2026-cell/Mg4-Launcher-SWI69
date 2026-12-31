// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 1.0.3 (aggiunta «avvio prima dello sblocco», per non ripetere il crash della SWI68 2.0.2): prima che l'utente sia
 * sbloccato le preferenze del launcher (memoria cifrata CE) non si toccano. L'officina comune all'avvio:
 * <ul>
 *   <li>servizio collegato prima dello sblocco → solo l'osservatore di Settings.Global (chiave comune);</li>
 *   <li>l'osservatore scatta prima dello sblocco → si legge solo la chiave comune, il controllo completo si rimanda;</li>
 *   <li>allo sblocco → passaggio dalla vecchia officina e primo controllo completo, UNA volta sola.</li>
 * </ul>
 * Tiene il conto degli accessi rimandati per «verifica.avvioBloccato». Senza Android: prove in tests/java (V103Check).
 */
public final class LockedBoot {
    public static final int KEY_ONLY = 1, FULL = 2, NOTHING = 0, CHECK = 3;

    private final Set<String> deferred = new LinkedHashSet<>();
    private int deferredCount;
    private long connectedAt = -1, unlockedAt = -1;
    private boolean fullDone, lockedAtConnect;

    /** Servizio di accessibilità (o ricevitore) partito. */
    public synchronized int connected(boolean unlocked, long nowMs) {
        if (connectedAt < 0) connectedAt = nowMs;
        if (unlocked) return claimFull() ? FULL : NOTHING;
        lockedAtConnect = true;
        defer("officina comune: passaggio e controllo completo");
        return KEY_ONLY;
    }

    /** L'osservatore della chiave comune è scattato. */
    public synchronized int observer(boolean unlocked) {
        if (!unlocked) {
            defer("officina comune: controllo al cambio della chiave");
            return KEY_ONLY;
        }
        if (!fullDone) return claimFull() ? FULL : NOTHING;
        return CHECK;   // dopo lo sblocco ogni cambio della chiave fa solo il controllo normale (niente passaggio)
    }

    /** Lettura delle impostazioni rimandata (es. tema mg4_tema calcolato, interruttore della home). */
    public synchronized void defer(String what) {
        deferred.add(what);
        deferredCount++;
    }

    /** Utente sbloccato: true = fare ora passaggio e primo controllo (una volta sola). */
    public synchronized boolean unlocked(long nowMs) {
        if (unlockedAt < 0) unlockedAt = nowMs;
        return claimFull();
    }

    private boolean claimFull() {
        if (fullDone) return false;
        fullDone = true;
        return true;
    }

    public synchronized boolean fullDone() {
        return fullDone;
    }

    public synchronized int deferredCount() {
        return deferredCount;
    }

    /** Riga di verifica.avvioBloccato. */
    public synchronized String text() {
        if (!lockedAtConnect) return "✓ avvio a utente già sbloccato: nessun accesso da rimandare";
        String wait = connectedAt >= 0 && unlockedAt >= connectedAt ? String.format(java.util.Locale.US, "%.1f", (unlockedAt - connectedAt) / 1000.0) + " s" : "non ancora";
        return (fullDone ? "✓ " : "— ") + deferredCount + " accessi rimandati allo sblocco (" + String.join("; ", deferred) + ")"
                + " · sblocco arrivato dopo " + wait + " dal collegamento · nessuna lettura delle preferenze prima dello sblocco";
    }
}
