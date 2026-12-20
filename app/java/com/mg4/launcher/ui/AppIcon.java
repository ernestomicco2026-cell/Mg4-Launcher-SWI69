// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import com.mg4.launcher.R;
import com.mg4.launcher.svc.Diag;

/**
 * 0.7.4 (regola di Ernesto per tutte le app MG4): l'icona del launcher in due versioni, scura (ic_launcher, quella del
 * manifest) e chiara (ic_launcher_giorno: fondo E3E8F0, simbolo 111318, riga colorata uguale). La chiara è indicata
 * anche nel manifest con il meta-data «mg4.icona_giorno», così Store e launcher la trovano. Dentro l'app, dove serve
 * l'icona del launcher, si usa {@link #res} con il tema in uso.
 */
public final class AppIcon {
    public static final String META = "mg4.icona_giorno";
    private static volatile String lastLine = "";

    private AppIcon() {}

    /** Icona del tema in uso: chiara di giorno, scura di notte. */
    public static int res(boolean day) {
        return day ? R.drawable.ic_launcher_giorno : R.drawable.ic_launcher;
    }

    /** Verifica nel sistema: le due icone si caricano, il meta-data punta alla chiara. Una riga solo quando cambia. */
    public static void verify(Context c, boolean day) {
        try {
            boolean dark = loads(c, R.drawable.ic_launcher), light = loads(c, R.drawable.ic_launcher_giorno);
            boolean meta = metaOk(c);
            String line = (dark && light && meta ? "✓ " : "✗ ") + "scura " + (dark ? "✓" : "✗") + " · chiara " + (light ? "✓" : "✗")
                    + " · meta-data " + META + " " + (meta ? "✓" : "✗") + " · tema in uso " + (day ? "giorno" : "notte")
                    + " · mostrata " + (day ? "chiara" : "scura");
            if (line.equals(lastLine)) return;
            lastLine = line;
            Diag.put("verifica.icona", line);
        } catch (Throwable e) {
            Diag.put("verifica.icona", "✗ controllo non riuscito: " + e.getClass().getSimpleName());
        }
    }

    private static boolean loads(Context c, int id) {
        try {
            return c.getDrawable(id) != null;
        } catch (Throwable e) {
            return false;
        }
    }

    static boolean metaOk(Context c) {
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(c.getPackageName(), PackageManager.GET_META_DATA);
            Bundle b = ai.metaData;
            return b != null && b.getInt(META, 0) == R.drawable.ic_launcher_giorno;
        } catch (Throwable e) {
            return false;
        }
    }
}
