package com.mg4.launcher.svc;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 0.6.2 (come la SWI68 1.3.2, issue SWI68 #57): pannelli della SystemUI SAIC visti quando si apre e si chiude la
 * tendina del launcher.
 * <p>
 * Causa (codice della SystemUI R45 della SWI69, uguale alla SWI68): il "menu SAIC a sinistra" è il dock di sistema,
 * cioè la barra di navigazione di Android (finestra "NavigationBar", tipo 2019, 142×640 in basso a sinistra sui
 * 1920×720, classe DockBar). Il launcher la nasconde con lo schermo intero (SYSTEM_UI_FLAG_HIDE_NAVIGATION). La finestra
 * della tendina prendeva il fuoco senza chiedere lo schermo intero: Android allora rimostrava dock e barra di stato. La
 * SystemUI R45 non li rinasconde mai da sola (nessun setSystemUiVisibility per le barre), quindi restavano lì.
 * <p>
 * Nel codice del launcher non c'è nessun comando di sistema per le impostazioni rapide o le notifiche
 * (performGlobalAction, expandNotificationsPanel, StatusBarManager): la tendina è solo la nostra. La striscia del gesto
 * (TopSwipe) consuma già tutto il gesto (DOWN, MOVE, UP).
 * <p>
 * Qui: elenco delle finestre della SystemUI visibili (dal servizio di accessibilità, solo nome e misura, nessun
 * contenuto), confronto prima/dopo, azione e riga tendina.sistema. Se compare il pannello rapido SAIC ("QSPanel") lo si
 * chiude col broadcast della SystemUI R45 (com.system.menu.visibility, visibility 3 = nascondi). L'esito dell'ultima
 * apertura serve al Controllo funzioni ("Tendina senza pannelli di sistema").
 */
public final class SystemPanels {
    private static final String SYSUI = "com.android.systemui";
    static final long CHECK_MS = 300;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static List<String> beforeOpen = new ArrayList<>();
    /** Esito dell'ultima apertura: null = non ancora aperta in questo avvio. */
    private static volatile String lastOpen;
    private static volatile boolean lastOpenOk;
    /** Solo per le prove: finestre finte al posto di quelle vere, contesto al posto del servizio. */
    static volatile List<String> testWindows;
    static volatile android.content.Context testContext;
    /** Chi rimette lo schermo intero del launcher (MainActivity), se è davanti. */
    private static volatile Runnable relauncherFullscreen;

    private SystemPanels() {}

    public static void setLauncherFullscreen(Runnable r) {
        relauncherFullscreen = r;
    }

    /** Finestre della SystemUI visibili adesso: nomi come "NavigationBar (dock)", "StatusBar", "QSPanel". */
    public static List<String> visible(AccessibilityService s) {
        List<String> t = testWindows;
        if (t != null) return new ArrayList<>(t);
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        try {
            List<AccessibilityWindowInfo> ws = s.getWindows();
            if (ws == null) return out;
            for (AccessibilityWindowInfo w : ws) {
                if (w == null || w.getType() != AccessibilityWindowInfo.TYPE_SYSTEM) continue;
                CharSequence title = w.getTitle();
                AccessibilityNodeInfo n = w.getRoot();
                CharSequence pkg = n == null ? null : n.getPackageName();
                if (n != null) n.recycle();
                String tt = title == null ? "" : title.toString();
                boolean sysui = pkg != null ? SYSUI.contentEquals(pkg) : known(tt);
                if (!sysui) continue;
                Rect b = new Rect();
                w.getBoundsInScreen(b);
                out.add(name(tt, b));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static boolean known(String t) {
        String l = t.toLowerCase(Locale.ROOT);
        // titoli delle finestre della SystemUI R45 (DockBar, StatusBar, QSPanel, dialoghi del clima)
        return l.contains("navigationbar") || l.contains("statusbar") || l.contains("qspanel") || l.contains("hvacdialog")
                || l.contains("hvaclargedialog");
    }

    /** Nome della finestra: il titolo se c'è, altrimenti dalla posizione (dock a sinistra, barra in alto). */
    static String name(String title, Rect b) {
        if (title != null && !title.isEmpty()) {
            return "NavigationBar".equals(title) ? "NavigationBar (dock)" : title;
        }
        if (b.left <= 0 && b.width() <= 220 && b.height() >= 300) return "NavigationBar (dock)";
        if (b.top <= 0 && b.height() <= 120 && b.width() >= 600) return "StatusBar";
        return "finestra di sistema " + b.width() + "×" + b.height();
    }

    static List<String> added(List<String> now, List<String> before) {
        List<String> out = new ArrayList<>(now);
        for (String x : before) out.remove(x);
        return out;
    }

    private static String list(List<String> l) {
        return l.isEmpty() ? "nessuno" : android.text.TextUtils.join(", ", l);
    }

    /** Subito prima di aggiungere la finestra della tendina: cosa c'era già. */
    public static void beforeOpen(AccessibilityService s) {
        beforeOpen = visible(s);
    }

    /** 300 ms dopo l'apertura: comparso qualcosa? Se sì lo si chiude e si ricontrolla. */
    public static void afterOpen(AccessibilityService s) {
        MAIN.postDelayed(() -> {
            List<String> extra = added(visible(s), beforeOpen);
            if (extra.isEmpty()) {
                lastOpenOk = true;
                lastOpen = "nessun pannello di sistema all'apertura";
                Diag.put("tendina.sistema", "apertura: nessun pannello di sistema · già visibili prima: " + list(beforeOpen));
                return;
            }
            String act = fix(s, extra);
            MAIN.postDelayed(() -> {
                List<String> still = added(visible(s), beforeOpen);
                lastOpenOk = false;   // è comparso qualcosa: il controllo lo segnala anche se poi è stato chiuso
                lastOpen = "comparsi all'apertura: " + list(extra) + " → " + act + " · dopo: " + list(still);
                Diag.put("tendina.sistema", "apertura: comparsi " + list(extra) + " → " + act + " · dopo 300 ms: "
                        + (still.isEmpty() ? "chiusi" : "ancora " + list(still)));
            }, CHECK_MS);
        }, CHECK_MS);
    }

    /** 300 ms dopo la chiusura: deve restare solo quello che c'era prima dell'apertura. */
    public static void afterClose(AccessibilityService s) {
        MAIN.postDelayed(() -> {
            List<String> left = added(visible(s), beforeOpen);
            if (left.isEmpty()) {
                Diag.put("tendina.sistema", "chiusura: nessun pannello di sistema rimasto");
                return;
            }
            String act = fix(s, left);
            MAIN.postDelayed(() -> {
                List<String> still = added(visible(s), beforeOpen);
                Diag.put("tendina.sistema", "chiusura: rimasti " + list(left) + " → " + act + " · dopo 300 ms: "
                        + (still.isEmpty() ? "chiusi" : "ancora " + list(still)));
            }, CHECK_MS);
        }, CHECK_MS);
    }

    /**
     * Chiude quello che si può chiudere: il pannello rapido SAIC col broadcast della SystemUI R45, le barre col
     * launcher davanti. I dialoghi del clima SAIC non hanno un comando di chiusura: si scrive solo che c'erano.
     */
    private static String fix(AccessibilityService s, List<String> extra) {
        List<String> done = new ArrayList<>();
        boolean bars = false;
        for (String x : extra) {
            String l = x.toLowerCase(Locale.ROOT);
            if (l.contains("qspanel")) done.add(closeQs(s) ? "pannello rapido SAIC chiuso" : "pannello rapido SAIC: comando non riuscito");
            else if (l.contains("hvac")) done.add("dialogo clima SAIC lasciato (nessun comando di chiusura)");
            else if (x.startsWith("NavigationBar") || x.startsWith("StatusBar")) bars = true;
        }
        if (bars) {
            Runnable r = relauncherFullscreen;
            if (r != null) {
                r.run();
                done.add("schermo intero del launcher rimesso");
            } else {
                done.add("barre lasciate all'app davanti");
            }
        }
        return done.isEmpty() ? "nessuna azione possibile" : android.text.TextUtils.join(", ", done);
    }

    /** Pannello rapido SAIC: WindowController della SystemUI R45, "com.system.menu.visibility" con visibility 3 = nascondi. */
    static final String QS_ACTION = "com.system.menu.visibility";

    private static boolean closeQs(AccessibilityService svc) {
        android.content.Context s = svc != null ? svc : testContext;
        if (s == null) return false;
        try {
            s.sendBroadcast(new android.content.Intent(QS_ACTION).putExtra("visibility", 3).setPackage(SYSUI));
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Per il Controllo funzioni: esito dell'ultima apertura (null = non ancora aperta in questo avvio). */
    public static String lastOpen() {
        return lastOpen;
    }

    public static boolean lastOpenOk() {
        return lastOpenOk;
    }

    /** Solo per le prove. */
    static void resetForTest() {
        beforeOpen = new ArrayList<>();
        lastOpen = null;
        lastOpenOk = false;
        testWindows = null;
        testContext = null;
        relauncherFullscreen = null;
    }

    /** Flag dello schermo intero per le finestre del launcher sopra le altre (tendina). */
    public static final int IMMERSIVE = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
}
