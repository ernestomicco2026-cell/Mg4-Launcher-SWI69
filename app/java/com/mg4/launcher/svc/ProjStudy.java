// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;

import java.util.List;

/**
 * 1.0.1 (punto 6, SOLO STUDIO): come nasce l'immagine di Android Auto / CarPlay. Nessuna finestra, nessuno schermo
 * virtuale creato, nessun comando ad AllGo o a MG4 Link: si guarda soltanto.
 *
 * <p>Una riga {@code studio.proiezione} quando cambia qualcosa di questo: tipo di telefono collegato, app di AllGo
 * presenti con la versione (e se il pacchetto Android Auto espone il servizio PROJECTION_TILE, cioè se al suo posto c'è
 * MG4 Link), elenco degli schermi di Android con misura, densità e flag (lo schermo dell'auto e gli eventuali schermi
 * virtuali di AllGo o di altre app), app davanti sullo schermo centrale. Il resoconto è in studio-proiezione.md.</p>
 */
public final class ProjStudy {
    static final String AA_PKG = "com.allgo.app.androidauto";
    static final String CP_PKG = "com.allgo.carplay.service";
    static final String TILE_ACTION = "com.allgo.app.androidauto.PROJECTION_TILE";

    private static String last = "";
    private static int phone;
    private static String top = "";

    private ProjStudy() {
    }

    /** Dal collegamento del telefono (0 nessuno, 1 CarPlay, 2 Android Auto). */
    public static void phone(Context c, int type) {
        phone = type;
        check(c);
    }

    /** Dall'app davanti: conta solo quando c'entra AllGo (o se ne va). */
    public static void foreground(Context c, String pkg) {
        String p = pkg == null ? "" : pkg;
        boolean was = top.startsWith("com.allgo"), is = p.startsWith("com.allgo");
        top = p;
        if (was || is) check(c);
    }

    static synchronized void check(Context c) {
        if (c == null) return;
        try {
            String text = describe(c);
            if (text.equals(last)) return;
            last = text;
            Diag.put("studio.proiezione", text);
        } catch (Throwable t) {
            Diag.put("studio.proiezione", "lettura non riuscita: " + t.getClass().getSimpleName());
        }
    }

    private static String describe(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append(phone == 0 ? "nessun telefono" : phone == 1 ? "CarPlay collegato" : "Android Auto collegato");
        PackageManager pm = c.getPackageManager();
        sb.append(" · AA ").append(version(pm, AA_PKG));
        List<ResolveInfo> tile = pm.queryIntentServices(new Intent(TILE_ACTION).setPackage(AA_PKG), 0);
        sb.append(tile != null && !tile.isEmpty() ? " (servizio PROJECTION_TILE presente: MG4 Link)" : " (AllGo originale, niente PROJECTION_TILE)");
        sb.append(" · CarPlay ").append(version(pm, CP_PKG));
        DisplayManager dm = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE);
        Display[] all = dm == null ? new Display[0] : dm.getDisplays();
        sb.append(" · schermi ").append(all.length).append(':');
        for (Display d : all) {
            DisplayMetrics m = new DisplayMetrics();
            d.getRealMetrics(m);
            sb.append(" [").append(d.getDisplayId()).append(' ').append(d.getName()).append(' ')
                    .append(m.widthPixels).append('×').append(m.heightPixels).append(" dpi ").append(m.densityDpi)
                    .append(" flag 0x").append(Integer.toHexString(d.getFlags()))
                    .append(d.getDisplayId() == Display.DEFAULT_DISPLAY ? " auto" : "").append(']');
        }
        sb.append(" · davanti ").append(top.isEmpty() ? "?" : top);
        return sb.toString();
    }

    private static String version(PackageManager pm, String pkg) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (PackageManager.NameNotFoundException e) {
            return "assente";
        }
    }
}
