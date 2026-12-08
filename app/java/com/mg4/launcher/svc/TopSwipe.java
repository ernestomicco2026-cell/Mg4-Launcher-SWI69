package com.mg4.launcher.svc;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import com.mg4.launcher.ui.Cam360;
import com.mg4.launcher.ui.Prefs;

/**
 * 1.0.6 (issue #42): "Consenti lo scorrimento dall'alto a schermo intero" (opzione nelle impostazioni Home, spenta di
 * serie).
 * <p>
 * Il launcher usa già il modo immersivo "sticky" di Android, ma sulla MG4 il gesto dall'alto a schermo intero non fa
 * comparire niente (issue #42). Con l'opzione accesa c'è una striscia invisibile alta 12 dp sul bordo alto, sopra il
 * launcher e le app a schermo intero (finestra del servizio di accessibilità, come "Scorri in su per tornare"):
 * scorrendo in giù per almeno 60 dp si apre la tendina di sistema (impostazioni rapide, con la luminosità) con il
 * comando di Android per i servizi di accessibilità. La barra di stato e la tendina si richiudono da sole come sempre.
 * Mai sopra i pannelli di sistema e la telecamera/360. Log tendina.gesto.
 * <p>
 * 0.4.6 (SWI69): la spia fendinebbia della SystemUI è una finestra a sé nell'angolo in alto a sinistra (x = 20 px,
 * 56/117 px): la striscia lascia libero quell'angolo (stessa misura usata dalla home, CarFeatures.systemLightInset),
 * così la spia resta com'è e si tocca come sempre.
 * 0.4.8 (dalla SWI68 1.0.8, punto 8): il comando di Android per le impostazioni rapide risponde "fatto" ma il sistema SAIC
 * non mostra niente: si apre la tendina del launcher ({@link com.mg4.launcher.ui.TopPanel}). Log: una riga all'avvio,
 * una a ogni cambio dell'opzione e una a ogni uso. Con il menu rapido acceso l'angolo in alto a sinistra resta libero.
 * <p>
 * 0.6.0 (SWI68 1.3.0, punto 4): la tendina nuova segue il dito: dopo 12 dp parte e scende insieme al dito; lasciando, si
 * apre o si richiude ({@link com.mg4.launcher.ui.TopPanel#endDrag}).
 */
public final class TopSwipe {
    private static final int STRIP_DP = 12;
    private static View strip;
    private static AccessibilityService owner;
    private static String lastLog = "";

    private TopSwipe() {}

    /** App in primo piano cambiata (dal servizio di accessibilità). */
    public static void onForeground(AccessibilityService svc, String pkg) {
        Context c = svc.getApplicationContext();
        String why = blockedBy(c, pkg);
        if (why == null) show(svc, pkg);
        else hide(why);
    }

    /** Opzione cambiata nelle impostazioni: con l'opzione spenta la striscia sparisce subito. */
    public static void refresh(Context c) {
        if (!new Prefs(c).topSwipe()) hide("opzione spenta");
        else if (strip != null && owner != null) {   // menu rapido acceso/spento: l'angolo morto cambia
            AccessibilityService svc = owner;
            hide(null);
            show(svc, "");
        }
    }

    private static String blockedBy(Context c, String pkg) {
        if (!new Prefs(c).topSwipe()) return "opzione spenta";
        if (pkg == null || pkg.isEmpty()) return "app sconosciuta";
        if ("com.android.systemui".equals(pkg)) return "pannelli di sistema";
        if (BootWatcher.MG_HOME.equals(pkg)) return "home MG";
        if (RetroReturn.isCamera(pkg)) return "telecamera/retromarcia";   // 0.4.6 (SWI69): anche EVS/AVM/RVC
        if (Cam360.ORIG_PKG.equals(pkg) || pkg.equals(Cam360.mg4Package(c)) || OrigCamera.isAnyCamera(c, pkg)
                || BottomSwipe.isKnown360(pkg)) return "telecamera/360";   // 0.6.9: anche MG4 Vista e le app 360 note
        // 0.6.9 (come SWI68 1.3.8, punto 3): gesti accesi di serie: mai in retromarcia né durante una chiamata
        if (SafetyPause.reverse()) return "retromarcia";
        if (EdgeGestures.inCall(c)) return "chiamata";
        String cam = new Prefs(c).cam360();
        if (cam.startsWith(Prefs.CAM_APP) && pkg.equals(cam.substring(Prefs.CAM_APP.length()))) return "telecamera/360 (app scelta)";
        return null;
    }

    private static void show(AccessibilityService svc, String pkg) {
        if (strip != null && owner == svc) return;
        hide(null);
        try {
            WindowManager wm = (WindowManager) svc.getSystemService(Context.WINDOW_SERVICE);
            float d = svc.getResources().getDisplayMetrics().density;
            int h = Math.round(STRIP_DP * d);
            View v = new View(svc);
            final float[] downY = {Float.NaN};
            final boolean[] started = {false};
            final android.view.VelocityTracker[] vt = {null};
            final float startAt = 12 * d;   // 1.3.0: dopo 12 dp la tendina segue il dito
            v.setOnTouchListener((view, e) -> {
                if (vt[0] == null) vt[0] = android.view.VelocityTracker.obtain();
                vt[0].addMovement(e);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY[0] = e.getRawY();
                        started[0] = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        if (Float.isNaN(downY[0])) return true;
                        float dy = e.getRawY() - downY[0];
                        if (!started[0] && dy >= startAt) {
                            // 0.6.9: niente tendina nostra in retromarcia, chiamata o con il pannello rapido della SystemUI aperto
                            String no = SafetyPause.reverse() ? "retromarcia" : EdgeGestures.inCall(svc) ? "chiamata"
                                    : MenuRapido.isOpen() ? "pannello rapido della SystemUI aperto" : null;
                            if (no != null) {
                                downY[0] = Float.NaN;
                                Diag.put("tendina.gesto", "non aperta: " + no);
                                return true;
                            }
                            if (com.mg4.launcher.ui.TopPanel.isOpen()) {
                                downY[0] = Float.NaN;
                                return true;
                            }
                            started[0] = true;
                            Diag.put("tendina.gesto", "usato: tendina del launcher aperta");
                            com.mg4.launcher.ui.TopPanel.beginDrag(svc);
                        }
                        if (started[0]) com.mg4.launcher.ui.TopPanel.dragTo(dy);
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        float vy = 0;
                        if (vt[0] != null) {
                            vt[0].computeCurrentVelocity(1000);
                            vy = vt[0].getYVelocity();
                        }
                        if (started[0]) com.mg4.launcher.ui.TopPanel.endDrag(e.getActionMasked() == MotionEvent.ACTION_UP ? vy : 0);
                        started[0] = false;
                        downY[0] = Float.NaN;
                        if (vt[0] != null) {
                            vt[0].recycle();
                            vt[0] = null;
                        }
                        return true;
                    }
                    default:
                        return true;
                }
            });
            // SWI69: angolo della spia fendinebbia lasciato libero; 0.4.8: angolo morto anche verso il menu rapido
            int skip = CarFeatures.hasSystemLightIndicator(svc) ? Math.round(CarFeatures.systemLightInset(svc) * d) : 0;
            int gap = Math.max(skip, new Prefs(svc).quickMenu() ? Math.round(72 * d) : 0);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(svc.getResources().getDisplayMetrics().widthPixels - gap, h,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = gap;
            wm.addView(v, lp);
            strip = v;
            owner = svc;
            log("attiva" + (skip > 0 ? " · angolo della spia libero (" + skip + " px)" : ""));
        } catch (Throwable e) {
            log("striscia non aggiunta: " + e.getClass().getSimpleName());
        }
    }

    private static void hide(String why) {
        if (strip != null && owner != null) {
            try {
                ((WindowManager) owner.getSystemService(Context.WINDOW_SERVICE)).removeView(strip);
            } catch (Throwable ignored) {
            }
        }
        strip = null;
        owner = null;
        // nel log solo lo stato dell'opzione, non ogni app sopra cui la striscia si nasconde
        if ("opzione spenta".equals(why)) log("spenta (opzione)");
    }

    private static void log(String txt) {
        if (txt.equals(lastLog)) return;
        lastLog = txt;
        Diag.put("tendina.gesto", txt);
    }
}
