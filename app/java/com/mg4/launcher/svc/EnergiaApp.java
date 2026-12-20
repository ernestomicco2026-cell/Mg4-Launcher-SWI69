// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;

/**
 * 1.0.1 (punto 3a, issue MG4-Energy #3 di rinoa78): quando MG4 Energia sostituisce l'app Energia originale, il
 * launcher apre direttamente MG4 Energia (riquadro dell'auto, tasti, menu, elenco app): niente schermata SAIC per un
 * attimo. MG4 Energia sostituisce l'originale con il suo servizio di accessibilità, che spegne quando l'utente toglie la
 * sostituzione: «sostituisce» = installata, attiva, servizio di accessibilità acceso. Se non c'è, si apre l'originale.
 * Lettura sola: il launcher non cambia niente di MG4 Energia.
 */
public final class EnergiaApp {
    public static final String PKG = "com.mg4.energia";
    private static volatile String lastLine = "";

    private EnergiaApp() {}

    /** Intent di MG4 Energia da aprire al posto dell'originale, oppure null; why[0] = motivo (per il log). */
    static Intent mg4Energia(Context c, String[] why) {
        PackageManager pm = c.getPackageManager();
        ApplicationInfo ai;
        try {
            ai = pm.getApplicationInfo(PKG, 0);
        } catch (PackageManager.NameNotFoundException e) {
            why[0] = "MG4 Energia non installata";
            return null;
        }
        if (!ai.enabled) {
            why[0] = "MG4 Energia disabilitata";
            return null;
        }
        String a11y;
        try {
            a11y = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        } catch (Throwable e) {
            a11y = null;
        }
        if (a11y == null || !a11y.toLowerCase(java.util.Locale.ROOT).contains(PKG + "/")) {
            why[0] = "sostituzione non attiva (servizio di accessibilità di MG4 Energia spento)";
            return null;
        }
        Intent i = pm.getLaunchIntentForPackage(PKG);
        if (i == null) {
            why[0] = "MG4 Energia senza schermata di avvio";
            return null;
        }
        why[0] = "sostituisce l'originale";
        return i;
    }

    /** È l'app Energia originale? */
    public static boolean isOriginal(String pkg) {
        return com.mg4.launcher.apps.MgApps.ENERGY_PKG.equals(pkg);
    }

    /**
     * Apre MG4 Energia se sostituisce l'originale, altrimenti chiama original (l'app originale come prima).
     * @return true se è stata aperta MG4 Energia
     */
    public static boolean open(Context ctx, String from, Runnable original) {
        Context c = ctx.getApplicationContext();
        String[] why = {""};
        Intent i = mg4Energia(c, why);
        if (i != null) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                log(c, "MG4 Energia", from, why[0]);
                return true;
            } catch (Throwable e) {
                why[0] = "apertura di MG4 Energia non riuscita (" + e.getClass().getSimpleName() + ")";
            }
        }
        original.run();
        log(c, "app Energia originale", from, why[0]);
        return false;
    }

    /** Riga verifica.energia: app aperta dal launcher, perché, e se il dock SAIC resta nelle app SAIC. */
    static void log(Context c, String opened, String from, String why) {
        boolean dockOn = false;
        int saic = 0;
        try {
            dockOn = new com.mg4.launcher.ui.Prefs(c).hideDock();
            saic = DockHide.saicExceptions(c).size();
        } catch (Throwable ignored) {
        }
        String line = "✓ aperta " + opened + " (" + why + ") da " + from + " · barra SAIC nelle app SAIC: "
                + (dockOn ? "sì (" + saic + " app SAIC con il dock, nascosta nelle app esterne)" : "sì (opzione «Nascondi dock» spenta)");
        if (line.equals(lastLine)) return;
        lastLine = line;
        Diag.put("verifica.energia", line);
    }

    /** Testo per il Controllo funzioni: [0] 1 sostituisce, 0 originale, -1 non installata. */
    public static Object[] check(Context c) {
        String[] why = {""};
        Intent i = mg4Energia(c, why);
        if (i != null) return new Object[]{1, "il launcher apre MG4 Energia al posto dell'originale"};
        boolean installed = !why[0].startsWith("MG4 Energia non installata");
        return new Object[]{installed ? 0 : -1, "il launcher apre l'app Energia originale: " + why[0]};
    }
}
