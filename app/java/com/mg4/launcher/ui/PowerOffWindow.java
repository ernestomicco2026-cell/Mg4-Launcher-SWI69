// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.mg4.launcher.svc.Diag;
import com.mg4.launcher.svc.EdgeGestures;
import com.mg4.launcher.svc.SelfCheck;
import com.mg4.launcher.svc.SystemPanels;
import com.mg4.launcher.svc.VehicleClient;

/**
 * 1.0.5 (punto 4): la conferma di «Spegni la vettura» ({@link PowerOff#ask}, la stessa del Menu rapido) chiesta dal
 * riquadro della tendina. La tendina si può aprire sopra qualsiasi app, quindi la conferma sta in una finestra del servizio
 * di accessibilità, come il Menu rapido. Qui non c'è nessun comando all'auto: solo la finestra che la ospita. Mai con una
 * telecamera davanti, in R o in chiamata, nemmeno se arrivano mentre la conferma è aperta.
 */
final class PowerOffWindow {
    private PowerOffWindow() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Dopo «Spegni» l'esito arriva in un attimo: la finestra vuota lo aspetta senza prendere i tocchi. */
    private static final long EMPTY_MS = 2000, WATCH_MS = 500;
    private static FrameLayout root;
    private static WindowManager wm;
    private static WindowManager.LayoutParams lp;

    static boolean isOpen() {
        return root != null && root.getChildCount() > 0;
    }

    static void open(AccessibilityService svc) {
        if (isOpen()) return;   // una sola conferma
        remove();
        Context c = svc.getApplicationContext();
        String no = EdgeGestures.powerBlocked(c);
        if (no != null) {
            Diag.put("tendina.riquadro", "spegni la vettura → niente conferma: " + no);
            return;
        }
        VehicleClient v = SelfCheck.vehicle();
        if (v == null) {
            Diag.put("tendina.riquadro", "spegni la vettura → servizio dell'auto non collegato");
            return;
        }
        FrameLayout r = new FrameLayout(svc);
        r.setSystemUiVisibility(SystemPanels.IMMERSIVE);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        p.systemUiVisibility = SystemPanels.IMMERSIVE;
        WindowManager w = (WindowManager) svc.getSystemService(Context.WINDOW_SERVICE);
        try {
            w.addView(r, p);
        } catch (Throwable e) {
            Diag.put("tendina.riquadro", "spegni la vettura → conferma non mostrata: " + e.getClass().getSimpleName());
            return;
        }
        root = r;
        wm = w;
        lp = p;
        r.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                MAIN.removeCallbacks(REMOVE);
                touchable(true);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
                if (r != root || r.getChildCount() > 0) return;
                touchable(false);
                MAIN.removeCallbacks(REMOVE);
                MAIN.postDelayed(REMOVE, EMPTY_MS);
            }
        });
        Prefs prefs = new Prefs(c);
        boolean shown = PowerOff.ask(r, Theme.current(c, prefs), v);
        Diag.put("tendina.riquadro", "spegni la vettura → " + (shown ? "conferma mostrata" : "non in P"));
        MAIN.postDelayed(WATCH, WATCH_MS);
    }

    private static final Runnable REMOVE = PowerOffWindow::remove;

    /** Conferma aperta: se arrivano la R, una telecamera o una chiamata sparisce subito, come con Annulla. */
    private static final Runnable WATCH = new Runnable() {
        @Override
        public void run() {
            FrameLayout r = root;
            if (r == null) return;
            String no = EdgeGestures.powerBlocked(r.getContext());
            if (no != null) {
                Diag.put("tendina.riquadro", "spegni la vettura → conferma tolta: " + no);
                remove();
                return;
            }
            MAIN.postDelayed(this, WATCH_MS);
        }
    };

    private static void touchable(boolean on) {
        if (root == null || lp == null) return;
        int f = on ? lp.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : lp.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (f == lp.flags) return;
        lp.flags = f;
        try {
            wm.updateViewLayout(root, lp);
        } catch (Throwable ignored) {
            // finestra già andata col servizio di accessibilità
        }
    }

    static void remove() {
        FrameLayout r = root;
        WindowManager w = wm;
        root = null;
        wm = null;
        lp = null;
        MAIN.removeCallbacks(REMOVE);
        MAIN.removeCallbacks(WATCH);
        if (r == null || w == null) return;
        try {
            w.removeView(r);
        } catch (Throwable ignored) {
            // già tolta
        }
    }
}
