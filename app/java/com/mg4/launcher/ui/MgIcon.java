// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;

import com.mg4.launcher.svc.Diag;

import java.util.Map;
import java.util.TreeMap;

/**
 * 1.0.1 (regola «Icone col tema», 19/12): icone delle app MG4 mostrate dal launcher (scorciatoie della barra, elenco
 * delle app). Col tema chiaro l'icona chiara indicata dal meta-data «mg4.icona_giorno» dell'app, col tema scuro
 * android:icon (la scura). App senza meta-data (versione vecchia): android:icon, senza errori. Le app degli altri
 * autori (AllGo, SAIC, app scelte dall'utente) restano con l'icona originale.
 */
public final class MgIcon {
    /** Ultima variante usata per ogni app MG4 mostrata: «chiara», «scura» o «senza meta-data». */
    private static final Map<String, String> SHOWN = new TreeMap<>();
    /** Misura delle icone nella barra (px): icone del launcher e scorciatoie alle app. */
    private static volatile int barIcon = -1, barApp = -1;
    private static volatile String lastLine = "";

    private MgIcon() {}

    /** App MG4: pacchetti com.mg4.* e it.mg4.* (Task Manager). */
    public static boolean mg4(String pkg) {
        return pkg != null && (pkg.startsWith("com.mg4.") || pkg.startsWith("it.mg4."));
    }

    /** Icona dell'app per il tema in uso: per le app MG4 la variante giusta, per le altre l'icona originale. */
    public static Drawable load(Context c, String pkg, boolean day) throws PackageManager.NameNotFoundException {
        PackageManager pm = c.getPackageManager();
        if (!mg4(pkg)) return pm.getApplicationIcon(pkg);
        ApplicationInfo ai = pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA);
        int light = ai.metaData != null ? ai.metaData.getInt(AppIcon.META, 0) : 0;
        if (light == 0) {
            note(pkg, "senza meta-data");
            return pm.getApplicationIcon(ai);
        }
        if (!day) {
            note(pkg, "scura");
            return pm.getApplicationIcon(ai);
        }
        try {
            Resources r = pm.getResourcesForApplication(ai);
            Drawable d = r.getDrawable(light, null);
            if (d != null) {
                note(pkg, "chiara");
                return d;
            }
        } catch (Throwable ignored) {
            // risorsa non leggibile: si usa android:icon e lo si scrive nella verifica
        }
        note(pkg, "chiara non leggibile");
        return pm.getApplicationIcon(ai);
    }

    private static synchronized void note(String pkg, String how) {
        SHOWN.put(pkg, how);
    }

    /** Misure in px delle icone della barra: icone del launcher e scorciatoie alle app esterne. */
    public static void barSizes(int launcherIcon, int appIcon) {
        barIcon = launcherIcon;
        barApp = appIcon;
    }

    /** Svuota l'elenco al cambio di tema (le icone si ricaricano tutte). */
    public static synchronized void reset() {
        SHOWN.clear();
    }

    /**
     * Riga verifica.icone: tema, icone MG4 nella variante giusta, quelle senza meta-data (con il pacchetto), misure della
     * barra. ✗ se un'icona MG4 col meta-data è nella variante sbagliata o se le misure della barra non coincidono.
     */
    public static void verify(boolean day) {
        int right = 0, wrong = 0;
        StringBuilder noMeta = new StringBuilder(), bad = new StringBuilder();
        synchronized (MgIcon.class) {
            for (Map.Entry<String, String> e : SHOWN.entrySet()) {
                String v = e.getValue();
                if (v.equals("senza meta-data")) {
                    noMeta.append(noMeta.length() == 0 ? "" : ", ").append(e.getKey());
                } else if (v.equals(day ? "chiara" : "scura")) {
                    right++;
                } else {
                    wrong++;
                    bad.append(bad.length() == 0 ? "" : ", ").append(e.getKey()).append(" ").append(v);
                }
            }
        }
        boolean sizes = barApp < 0 || barApp == barIcon;
        String line = (wrong == 0 && sizes ? "✓" : "✗") + " tema " + (day ? "giorno" : "notte")
                + " · icone app MG4 nella variante giusta " + right
                + (wrong > 0 ? " · variante sbagliata: " + bad : "")
                + " · senza meta-data " + (noMeta.length() == 0 ? "nessuna" : noMeta)
                + " · barra: icone " + barIcon + " px, scorciatoie app " + (barApp < 0 ? "nessuna" : barApp + " px")
                + (sizes ? "" : " (misure diverse)");
        if (line.equals(lastLine)) return;
        lastLine = line;
        Diag.put("verifica.icone", line);
    }
}
