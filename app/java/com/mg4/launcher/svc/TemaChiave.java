// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;

/**
 * 1.0.3 (punto 4, ALLEGATO 2 «tema dal launcher»): oltre a UiModeManager il launcher scrive Settings.Global
 * «mg4_tema» = «giorno» / «notte» a ogni cambio di tema (automatico, sole, fari, sensore o scelta manuale) e «» quando
 * smette di decidere (officina, home MG tornata predefinita, disinstallazione). Le altre app MG4 seguono la chiave.
 * Meta-data mg4.tema_fonte = 1 nel manifest. Log tema.chiave, verifica.tema.
 */
public final class TemaChiave {
    private TemaChiave() {}

    public static final String KEY = "mg4_tema";
    private static volatile String decided = "";
    private static volatile String written;

    /** Tema deciso dal launcher (true giorno): si scrive se il launcher decide (home nostra, niente officina). */
    public static void decided(Context c, boolean day, String why) {
        decided = day ? "giorno" : "notte";
        if (!StartGuard.unlocked(c)) {   // 1.0.3: il valore dipende dalle impostazioni del launcher: si calcola allo sblocco
            OfficinaComune.BOOT.defer("tema mg4_tema");
            return;
        }
        write(c, TemaRule.value(true, day, HomeMode.active(c), HomeMode.inOfficina(c)), why);
    }

    /** Il launcher smette di decidere (officina, home MG, disinstallazione): chiave vuota. */
    public static void stop(Context c, String why) {
        write(c, "", why);
    }

    /** Il launcher torna a decidere (fine officina, interruttore riacceso): si riscrive l'ultimo tema deciso. */
    public static void resume(Context c, String why) {
        if (decided.isEmpty() || !StartGuard.unlocked(c)) return;
        write(c, TemaRule.value(true, "giorno".equals(decided), HomeMode.active(c), HomeMode.inOfficina(c)), why);
    }

    private static synchronized void write(Context c, String v, String why) {
        if (v.equals(written)) return;
        boolean ok;
        try {
            ok = android.provider.Settings.Global.putString(c.getContentResolver(), KEY, v);
        } catch (Throwable e) {
            ok = false;
        }
        written = ok ? v : written;
        Diag.put("tema.chiave", (v.isEmpty() ? "«» (il launcher non decide: " : "«" + v + "» (") + why + ")" + (ok ? "" : " · NON scritta (permesso mancante)"));
        Diag.put("verifica.tema", (ok ? "✓ " : "✗ ") + "chiave mg4_tema " + (ok ? "scritta" : "non scritta") + " = «" + v + "»"
                + " · tema deciso " + (decided.isEmpty() ? "nessuno ancora" : decided)
                + (v.isEmpty() || v.equals(decided) ? " · uguale al tema deciso" : " · DIVERSA dal tema deciso")
                + " · meta-data mg4.tema_fonte = 1");
    }
}
