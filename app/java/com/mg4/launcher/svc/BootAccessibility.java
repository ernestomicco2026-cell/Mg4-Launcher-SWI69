// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.SystemClock;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

/**
 * Servizio di accessibilità del launcher, usato SOLO per sapere quale app passa in primo piano
 * (TYPE_WINDOW_STATE_CHANGED, nessun contenuto delle finestre). Android lo collega all'avvio del sistema, prima
 * di BOOT_COMPLETED: così la home MG aperta dal firmware si sostituisce prima.
 */
public final class BootAccessibility extends AccessibilityService {
    private static final long EXPIRY_CHECK_MS = 30 * 60_000L;
    private final Handler h = new Handler(Looper.getMainLooper());

    /** Attiva il servizio in modo permanente (WRITE_SECURE_SETTINGS, firma platform), senza toccare gli altri. */
    // --- 0.9.6: se un'altra app riscrive l'elenco dei servizi di accessibilità e ci toglie, ci si rimette ---
    private static volatile boolean watching;
    private static final java.util.ArrayDeque<Long> readds = new java.util.ArrayDeque<>();

    public static synchronized void watchList(Context ctx) {
        if (watching) return;
        watching = true;
        Context c = ctx.getApplicationContext();
        try {
            c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                    false, new android.database.ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            if (!StartGuard.unlocked(c) || !HomeMode.active(c)) return;
                            String me = new ComponentName(c, BootAccessibility.class).flattenToString();
                            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                            if (cur != null && cur.toLowerCase().contains(me.toLowerCase())) return;
                            long now = android.os.SystemClock.elapsedRealtime();
                            while (!readds.isEmpty() && now - readds.peekFirst() > 10 * 60_000L) readds.removeFirst();
                            if (readds.size() >= 5) {
                                Diag.put("avvio.accessibilitaTolta", "tolta di nuovo da un'altra app: smetto per 10 minuti");
                                return;
                            }
                            readds.addLast(now);
                            Diag.put("avvio.accessibilitaTolta", "un'altra app l'aveva tolta (elenco: " + cur + "): rimessa");
                            ensureEnabled(c);
                        }
                    });
        } catch (Throwable e) {
            Diag.put("avvio.accessibilitaTolta", "controllo non disponibile: " + e);
        }
    }

    public static void ensureEnabled(Context c) {
        try {
            String me = new ComponentName(c, BootAccessibility.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            boolean listed = false;
            if (!TextUtils.isEmpty(cur)) for (String s : cur.split(":")) if (s.equalsIgnoreCase(me)) listed = true;
            int on = Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0);
            if (listed && on == 1) {
                Diag.put("avvio.accessibilita", StartGuard.a11yConnected ? "attivo" : "abilitato, in attesa di collegamento");
                return;
            }
            if (!listed) {
                Settings.Secure.putString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        TextUtils.isEmpty(cur) ? me : cur + ":" + me);
            }
            Settings.Secure.putInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 1);
            Diag.put("avvio.accessibilita", "attivato ora");
        } catch (Throwable e) {
            Diag.put("avvio.accessibilita", "errore: " + e);
        }
    }

    /** 0.4.2 (punto 6): telecamere aperte/chiuse (stessi broadcast che ascolta la home originale). */
    private boolean cameraRegistered;
    private final BroadcastReceiver camera = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            RetroReturn.onCameraBroadcast(c, "com.saicmotor.360camera.show".equals(i.getAction()));
        }
    };

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            HomeMode.checkExpiry(c);
            StartGuard.openWindow(c, "risveglio schermo");
            scheduleAutoHome("risveglio");
        }
    };

    // ---- "Premi Home da solo dopo l'accensione" (opzione) ---------------------------------------

    private final Runnable autoHome = this::autoHomeNow;
    private String autoHomeWhy = "";
    /** Fino a quando riprovare se la home MG non è ancora comparsa (0.3.4). */
    private long autoHomeUntil;
    private static final long AUTO_HOME_RETRY_MS = 5000, AUTO_HOME_WAIT_MS = 180_000L;

    /** Una sola volta dopo l'accensione o il risveglio, dopo i secondi scelti nelle impostazioni. */
    private void scheduleAutoHome(String why) {
        h.removeCallbacks(autoHome);
        int sec = com.mg4.launcher.ui.Prefs.autoHomeSeconds(getSharedPreferences("mg4launcher", MODE_PRIVATE));
        if (sec <= 0) {
            Diag.put("avvio.premiHome", "spento");
            return;
        }
        autoHomeWhy = why;
        autoHomeUntil = android.os.SystemClock.elapsedRealtime() + AUTO_HOME_WAIT_MS;
        Diag.put("avvio.premiHome", "tra " + sec + " s (" + why + ")");
        h.postDelayed(autoHome, sec * 1000L);
    }

    /**
     * Preme Home solo se in primo piano c'è la home MG: non interviene se il launcher è già davanti o se c'è un'altra app
     * (retrocamera, 360°, CarPlay/Android Auto, chiamata...).
     */
    private void autoHomeNow() {
        long hold = MenuRapido.holdMs("Home all'avvio");   // 0.6.9 (punto 4C)
        if (hold > 0) {
            h.postDelayed(autoHome, hold);
            return;
        }
        String top = StartGuard.topPackage(this);
        String result;
        if (getPackageName().equals(top)) {
            // la home MG può arrivare dopo: si ricontrolla finché non compare
            if (!StartGuard.mgSeenInWindow() && android.os.SystemClock.elapsedRealtime() < autoHomeUntil) {
                Diag.put("avvio.premiHome", "launcher davanti, in attesa della home MG · " + autoHomeWhy);
                h.postDelayed(autoHome, AUTO_HOME_RETRY_MS);
                return;
            }
            result = "non serviva (launcher già davanti)";
        } else if (BootWatcher.MG_HOME.equals(top)) {
            boolean ok = performGlobalAction(GLOBAL_ACTION_HOME);
            result = ok ? "premuto Home (c'era la home MG)" : "Home non riuscito";
        } else {
            result = "no: in primo piano " + (top == null ? "sconosciuto" : top);
        }
        Diag.put("avvio.premiHome", result + " · " + autoHomeWhy);
    }

    private final Runnable expiry = new Runnable() {
        @Override
        public void run() {
            HomeMode.checkExpiry(BootAccessibility.this);
            h.postDelayed(this, EXPIRY_CHECK_MS);
        }
    };

    /** 0.3.4: collegato prima dello sblocco → si parte all'arrivo di USER_UNLOCKED. */
    private boolean started, unlockRegistered;
    private final BroadcastReceiver unlock = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            Diag.put("avvio.accessibilita", "utente sbloccato: avvio");
            start();
        }
    };

    @Override
    protected void onServiceConnected() {
        if (Firmware.wrong(this)) {
            Diag.put("avvio.accessibilita", "inattivo (firmware non SWI69)");
            return;
        }
        BlackBox.start(this);   // 0.5.4 (SWI68 1.2.3): scatola nera, anche prima dello sblocco (memoria device protected)
        StartGuard.markA11y();
        BottomSwipe.start(this);   // 0.5.0 (porting SWI68 1.2.0): la striscia c'è anche prima che si apra il launcher
        Salvavita.avvia(this);
        watchList(this);
        // 1.0.3 (officina comune, regola «avvio prima dello sblocco»): prima dello sblocco SOLO l'osservatore di
        // Settings.Global; passaggio dalla vecchia officina e primo controllo allo sblocco (start → OfficinaComune.start)
        OfficinaComune.connected(this);
        if (!StartGuard.unlocked(this)) {
            Diag.put("avvio.accessibilita", "collegato prima dello sblocco: aspetto lo sblocco");
            try {
                registerReceiver(unlock, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
                unlockRegistered = true;
            } catch (Throwable ignored) {
            }
            // sblocco avvenuto nel frattempo?
            if (StartGuard.unlocked(this)) start();
            return;
        }
        start();
    }

    /** Avvio vero e proprio, una sola volta, a utente sbloccato. */
    private void start() {
        if (started) return;
        started = true;
        StartGuard.a11yConnected = true;
        VehicleEvents.start();   // 0.6.9 (come SWI68 1.3.8): marcia e ricarica wireless anche con il launcher in secondo piano
        Studio.start(this);   // 0.6.8 (come SWI68 1.3.7, punti 8A, 8B, 9): studi in sola lettura
        StudyTrip.start(this);   // 1.0.3 (aggiunta finale, punto 5): studio.fineViaggio, solo letture
        DataStudy.start(this);   // 1.0.5: studio dei dati 4G (studio.dati4g…), solo letture
        RetroNet.start(this);   // 0.6.9 (come SWI68 1.3.8, punto 6): rete di sicurezza della retromarcia
        Front.start();   // 0.7.1 (come SWI68 1.4.0, punto 1): regola «mai sopra una telecamera» (uscita dalla R anche in secondo piano)
        WirelessCharge.start(this);   // 0.6.9 (come SWI68 1.3.8, punto 4A): icona della ricarica wireless
        MenuRapido.start(this);   // 0.6.9 (punto 4C): il pannello rapido della SystemUI non si richiude per colpa nostra
        Diag.put("avvio.accessibilita", "attivo");
        OfficinaComune.start(this);   // 1.0.3: a utente sbloccato, una volta sola (verifica.avvioBloccato)
        HomeMode.checkExpiry(this);
        StartGuard.openWindow(this, "accensione");
        // 0.6.4 (SWI68 1.3.4): dock di sistema d'accordo con l'opzione (spenta = valore di prima rimesso, se era rimasto il nostro)
        new Thread(() -> DockHide.sync(this, "avvio"), "mg4-dock").start();
        // 1.0.6 (issue #43): ripresa della sorgente a ogni accensione (solo se Android è partito da poco)
        if (SystemClock.elapsedRealtime() < 4 * 60_000L) MediaClient.powerOnFromSystem("accensione (servizio di accessibilità)");
        // la home MG potrebbe essere già in primo piano
        StartGuard.onForeground(this, StartGuard.topPackage(this));
        scheduleAutoHome("accensione");
        StartGuard.resolvedHome(this);
        new Thread(() -> StartGuard.reportKeyApps(getApplicationContext()), "mg4-tasti").start();
        try {
            registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
        } catch (Throwable ignored) {
        }
        try {
            IntentFilter pf = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
            pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED);   // 0.4.8: telecamera originale ricontrollata (MG4 360 tolta)
            pf.addDataScheme("package");
            registerReceiver(packages, pf);
            packagesRegistered = true;
        } catch (Throwable ignored) {
        }
        try {
            IntentFilter cam = new IntentFilter("com.saicmotor.360camera.show");
            cam.addAction("com.saicmotor.360camera.close");
            registerReceiver(camera, cam);
            cameraRegistered = true;
        } catch (Throwable ignored) {
        }
        h.postDelayed(expiry, EXPIRY_CHECK_MS);
        // 0.9.6: avvio sicuro riconfermato a ogni accensione; se la home MG non compare, si apre comunque il launcher
        new Thread(() -> {
            HomeLock.apply(this, "accensione");
            HomeLock.verificaAvvio(this, "servizio di accessibilità");   // 1.0.0 (punto 2b)
        }, "mg4-homelock").start();
        // 0.4.8: telecamera originale controllata all'avvio, e retromarcia senza telecamera nel log
        OrigCamera.ensureAsync(this, "avvio");
        OrigCamera.watchReverse(this);
        h.postDelayed(() -> StartGuard.lateCheck(this), 8000);
        h.postDelayed(() -> StartGuard.lateCheck(this), 20000);
    }

    // ---- 0.4.0 (punto 1): tasto Home touch del quadro di sistema -------------------------------
    // Con l'avvio sicuro la home MG (com.saicmotor.launcher) è disabilitata: il quadro di sistema prova comunque a
    // risolvere la sua activity per aprirla e, non trovandola, non fa nulla (nessun intent implicito, nessun
    // broadcast da intercettare). Soluzione: intercettare il tocco sull'icona Home del quadro di sistema
    // (com.android.systemui, id bt_home/iv_home) e premere Home al posto suo con performGlobalAction, SENZA
    // riattivare la home MG. Si legge solo l'id della vista toccata, non il resto del contenuto della finestra.
    private static final java.util.Set<String> SYSTEM_HOME_IDS = new java.util.HashSet<>(java.util.Arrays.asList(
            "bt_home", "iv_home"));

    private void onSystemHomeTouch() {
        String top = StartGuard.topPackage(this);
        if (getPackageName().equals(top)) return;   // già davanti: non serve fare nulla
        boolean ok = performGlobalAction(GLOBAL_ACTION_HOME);
        Diag.put("home.tastoTouch", (top == null ? "sconosciuto" : top) + " · performGlobalAction(HOME) · "
                + (ok ? "riuscito" : "non riuscito"));
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (started) Studio.onWindows();   // 0.6.8 (come SWI68 1.3.7): dialogo clima e pannello rapido (solo lettura)
            // 0.6.9 (punto 4C): finestra aggiunta o tolta (anche il QSPanel aperto con il dito): si rilegge lo stato del pannello
            if (started && (e.getWindowChanges() & (AccessibilityEvent.WINDOWS_CHANGE_ADDED | AccessibilityEvent.WINDOWS_CHANGE_REMOVED)) != 0)
                MenuRapido.onSystemUiWindows();
            if (started) EdgeGestures.onWindowsChanged(this);   // 0.4.8: tastiera aperta/chiusa → i gesti si nascondono/ricompaiono
            return;
        }
        if (e.getPackageName() == null) return;
        // 0.6.8 (come SWI68 1.3.7, issue SWI68 #59): una finestra del launcher SOPRA un'altra app (striscia del gesto,
        // «Apertura…», Indietro galleggiante, menu rapido, tendina) non vuol dire che il launcher è tornato davanti:
        // prima contava come «davanti: com.mg4.launcher» 0,3 s dopo l'app rapida. Contano solo le attività vere.
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && getPackageName().equals(e.getPackageName().toString())
                && !ourActivity(this, e.getClassName())) {
            overlayEvent(e.getClassName());
            return;
        }
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !StartGuard.otherDisplay(e.getPackageName().toString())) {
            String fp = e.getPackageName().toString();
            BlackBox.foreground(fp, "com.android.systemui".equals(fp)
                    ? SystemPanels.describe(this, e) : null);   // 0.6.4 (SWI68 1.3.4): per la SystemUI anche il nome della finestra (mai il contenuto)
            AaConnect.onForeground(this, fp);   // 0.6.8 (punto 8C)
            Studio.onForeground(fp);
            RetroNet.onForeground(fp);   // 0.6.9 (come SWI68 1.3.8, punto 6): chi risponde alla R
            MenuRapido.onForeground(fp);   // 0.6.9 (punto 4C): per dire cosa ha chiuso il pannello rapido
        }
        if (!started || !StartGuard.a11yConnected) return;   // firmware sbagliato o utente non ancora sbloccato
        String pkg = e.getPackageName().toString();

        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (!"com.android.systemui".equals(pkg)) return;
            Studio.sysUiClick();   // 0.6.8: per sapere se il pannello clima è sceso dopo un tocco
            android.view.accessibility.AccessibilityNodeInfo src = e.getSource();
            if (src == null) return;
            try {
                String vid = src.getViewIdResourceName();   // es. "com.android.systemui:id/bt_home"
                if (vid != null) {
                    int sep = vid.indexOf(':');
                    String name = sep >= 0 && vid.length() > sep + 4 ? vid.substring(sep + 4) : vid;   // dopo ":id/"
                    if (SYSTEM_HOME_IDS.contains(name)) onSystemHomeTouch();
                }
            } finally {
                src.recycle();
            }
            return;
        }

        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if ("android".equals(pkg)) onResolver(e);   // 0.4.8 (punto 3): finestra "Sempre / Solo questa volta"
        if (StartGuard.otherDisplay(pkg)) return;   // 0.4.6 (dalla SWI68 1.0.6): proiezione sul quadro, non è "davanti"
        guardAndroidSettings(pkg);   // 0.4.4 (issue #29): impostazioni di Android aperte → home MG riaccesa in anticipo
        EdgeGestures.onForeground(this, pkg);   // 0.4.8 (punto 7): gesti dal bordo (bordo basso a due zone, Indietro, menu rapido)
        TopSwipe.onForeground(this, pkg);    // 0.4.6 (punto 12): tendina dall'alto a schermo intero (opzione)
        // 0.4.2 (punto 6): retromarcia (telecamere) e app da riaprire dopo; prima di StartGuard, che sostituisce la home MG
        try {
            RetroReturn.onForeground(this, pkg);
        } catch (Throwable t) {
            Diag.error("retro.ritorno", t.toString());
        }
        StartGuard.onForeground(this, pkg, e.getClassName() == null ? null : e.getClassName().toString(), true);
        if (getPackageName().equals(pkg)) probeSystemButton();
        // il nostro launcher deve restare in primo piano 5 s: si ricontrolla senza aspettare un altro evento
        if (getPackageName().equals(pkg) && StartGuard.windowOpen()) {
            h.postDelayed(() -> StartGuard.onForeground(this, StartGuard.topPackage(this)), 5200);
        }
    }

    private long lastProbe;

    // ---- 0.6.8 (come SWI68 1.3.7, issue SWI68 #59): finestre del launcher sopra le altre app ---------------------

    private static volatile java.util.Set<String> activities;
    private int overlayEvents;
    private String lastOverlay = "";

    /** true se la classe è un'attività del launcher (MainActivity…), letta dal manifest una volta. */
    static boolean ourActivity(Context c, CharSequence cls) {
        if (cls == null) return false;
        java.util.Set<String> a = activities;
        if (a == null) {
            a = new java.util.HashSet<>();
            try {
                android.content.pm.ActivityInfo[] ai = c.getPackageManager().getPackageInfo(c.getPackageName(),
                        android.content.pm.PackageManager.GET_ACTIVITIES).activities;
                if (ai != null) for (android.content.pm.ActivityInfo x : ai) a.add(x.name);
            } catch (Throwable ignored) {
            }
            // riserva: se il manifest non si legge, conta tutto come prima
            if (a.isEmpty()) return true;
            activities = a;
        }
        return a.contains(cls.toString());
    }

    private void overlayEvent(CharSequence cls) {
        overlayEvents++;
        String k = String.valueOf(cls);
        if (!k.equals(lastOverlay)) {
            lastOverlay = k;
            Diag.putQuiet("davanti.finestraLauncher", "finestra del launcher sopra l'app davanti (" + k + "): non conta come launcher davanti · "
                    + overlayEvents + " eventi");
        }
    }

    // ---- 0.4.4 (issue #29, dalla SWI68 1.0.4): impostazioni di Android aperte → home MG riaccesa in anticipo -----
    //
    // Se il launcher viene tolto dal menu App di Android non ha modo di riaccendere la home MG (l'auto resterebbe su
    // "Smartphone starting"). Per questo, appena davanti ci sono le impostazioni di Android o la conferma di
    // disinstallazione, la schermata della home MG si riaccende subito: la home predefinita resta la nostra, quindi
    // non cambia niente per chi guida. Tornati nel launcher l'avvio sicuro la rispegne (MainActivity.onResume).
    private static final java.util.Set<String> ANDROID_SETTINGS = new java.util.HashSet<>(java.util.Arrays.asList(
            "com.android.settings", "com.android.packageinstaller", "com.google.android.packageinstaller"));
    private long settingsGuardAt;

    private void guardAndroidSettings(String pkg) {
        if (!ANDROID_SETTINGS.contains(pkg)) return;
        long now = SystemClock.uptimeMillis();
        if (now - settingsGuardAt < 3000) return;
        settingsGuardAt = now;
        // 0.4.8 (punto 3): l'installatore che riguarda un'altra app non riaccende la home MG (con due home attive
        // Android dimentica quella predefinita e chiede "Sempre / Solo questa volta"). Per il launcher stesso, o se la
        // finestra non si legge ancora, la protezione resta quella di prima.
        String other = !"com.android.settings".equals(pkg) && !HomeLock.uninstalling(this) ? installerForOtherApp() : null;
        if (other != null) {
            Diag.putQuiet("home.avvioSicuro", "installatore aperto per un'altra app: home MG lasciata spenta (" + other + ")");
            return;
        }
        new Thread(() -> {
            if (HomeLock.mgDisabled(this)) HomeLock.release(this, "impostazioni di Android aperte (" + pkg + ")");
        }, "mg4-homelock").start();
    }

    /**
     * Legge la finestra dell'installatore: se c'è scritto il nome del launcher riguarda noi (null). Se la finestra c'è e
     * il nome non compare, riguarda un'altra app: restituisce un motivo breve per il log (mai il nome dell'altra app).
     */
    private String installerForOtherApp() {
        android.view.accessibility.AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null || root.getPackageName() == null || !ANDROID_SETTINGS.contains(root.getPackageName().toString())) return null;
            for (String label : ourLabels()) {
                java.util.List<android.view.accessibility.AccessibilityNodeInfo> hit = root.findAccessibilityNodeInfosByText(label);
                boolean found = hit != null && !hit.isEmpty();
                if (hit != null) for (android.view.accessibility.AccessibilityNodeInfo n : hit) n.recycle();
                if (found) return null;
            }
            return root.getChildCount() > 0 ? "nome del launcher non presente nella finestra" : null;
        } catch (Throwable e) {
            return null;
        } finally {
            if (root != null) root.recycle();
        }
    }

    /** Nomi con cui Android mostra il launcher (etichetta dell'app e della schermata home). */
    private java.util.List<String> ourLabels() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            String app = String.valueOf(pm.getApplicationLabel(getApplicationInfo()));
            if (!app.isEmpty()) out.add(app);
            String act = String.valueOf(pm.getActivityInfo(HomeDefault.ours(this), 0).loadLabel(pm));
            if (!act.isEmpty() && !out.contains(act)) out.add(act);
        } catch (Throwable ignored) {
        }
        return out;
    }

    // ---- 0.4.8 (punto 3): finestra "Sempre / Solo questa volta" -------------------------------------------------
    //
    // Se la domanda della home compare lo stesso (ResolverActivity del pacchetto android con il launcher tra le
    // scelte), si rimette la nostra home predefinita, si chiude la finestra e si preme Home: torna il launcher.
    private long resolverAt;

    private void onResolver(AccessibilityEvent e) {
        CharSequence cls = e.getClassName();
        if (cls == null || !cls.toString().contains("ResolverActivity")) return;
        long now = SystemClock.uptimeMillis();
        if (now - resolverAt < 5000) return;
        if (!HomeMode.active(this)) return;
        if (HomeDefault.leaveAlone(this)) {   // 1.0.0: più launcher installati, sceglie l'utente
            resolverAt = now;
            Diag.put("home.scelta", "domanda della home lasciata all'utente");
            return;
        }
        boolean ours = false;
        android.view.accessibility.AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root != null) for (String label : ourLabels()) {
                java.util.List<android.view.accessibility.AccessibilityNodeInfo> hit = root.findAccessibilityNodeInfosByText(label);
                if (hit != null && !hit.isEmpty()) ours = true;
                if (hit != null) for (android.view.accessibility.AccessibilityNodeInfo n : hit) n.recycle();
            }
        } catch (Throwable ignored) {
        } finally {
            if (root != null) root.recycle();
        }
        if (!ours) return;   // un'altra scelta ("Apri con…"): non è la home, non si tocca
        resolverAt = now;
        String cause = HomeDefault.lastCause();
        new Thread(() -> {
            HomeDefault.ensure(this, "finestra di scelta della home");
            h.post(() -> {
                boolean back = performGlobalAction(GLOBAL_ACTION_BACK);
                h.postDelayed(() -> {
                    boolean home = performGlobalAction(GLOBAL_ACTION_HOME);
                    Diag.put("home.scelta", "comparsa la domanda della home · causa: " + cause
                            + " · scelta rimessa, finestra " + (back ? "chiusa" : "non chiusa") + ", Home " + (home ? "premuto" : "non riuscito"));
                }, 300);
            });
        }, "mg4-home").start();
    }

    // ---- 0.4.8 (punto 3): app installate o aggiornate → home predefinita riconfermata subito ----------------------
    private boolean packagesRegistered;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction() == null ? "" : i.getAction();
            Context app = c.getApplicationContext();
            String pkg = i.getData() == null ? "" : String.valueOf(i.getData().getSchemeSpecificPart());
            // telecamera originale riaccesa se un'app tolta o cambiata l'aveva spenta (solo senza app 360 sostitutive)
            boolean removed = Intent.ACTION_PACKAGE_REMOVED.equals(a) && !i.getBooleanExtra(Intent.EXTRA_REPLACING, false);
            if (removed || Intent.ACTION_PACKAGE_CHANGED.equals(a) && OrigCamera.concerns(pkg))
                OrigCamera.ensureAsync(app, removed ? "app disinstallata (" + pkg + ")" : "app cambiata (" + pkg + ")");
            if (Intent.ACTION_PACKAGE_REMOVED.equals(a)) return;
            String what = Intent.ACTION_PACKAGE_ADDED.equals(a) ? "app installata"
                    : Intent.ACTION_PACKAGE_REPLACED.equals(a) ? "app aggiornata" : "app cambiata";
            HomeDefault.noteCause(what);
            new Thread(() -> HomeDefault.ensure(app, what), "mg4-home").start();
        }
    };


    /**
     * 0.4.0 (punto 12, SOLO verifica): registra nella diagnostica se la finestra di SystemUI (barra con i
     * tasti di sistema e il fendinebbia posteriore) è presente e visibile mentre il launcher è in primo piano.
     * Non nasconde né modifica nulla.
     */
    private void probeSystemButton() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastProbe < 30_000L) return;
        lastProbe = now;
        try {
            java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws = getWindows();
            StringBuilder sb = new StringBuilder("launcher in primo piano · finestre: ").append(ws == null ? 0 : ws.size());
            int sys = 0;
            if (ws != null) {
                for (android.view.accessibility.AccessibilityWindowInfo w : ws) {
                    android.view.accessibility.AccessibilityNodeInfo r = w.getRoot();
                    if (r == null) continue;
                    try {
                        if (!"com.android.systemui".contentEquals(r.getPackageName() == null ? "" : r.getPackageName())) continue;
                        sys++;
                        android.graphics.Rect b = new android.graphics.Rect();
                        w.getBoundsInScreen(b);
                        boolean fog = !r.findAccessibilityNodeInfosByViewId("com.android.systemui:id/iv_car_lamp").isEmpty();   // vista mIvRearFog di StatusBarView
                        sb.append(" | systemui tipo ").append(w.getType()).append(" layer ").append(w.getLayer())
                                .append(" ").append(b.toShortString()).append(fog ? " · contiene il tasto fendinebbia (iv_car_lamp)" : "");
                    } finally {
                        r.recycle();
                    }
                }
            }
            sb.append(sys == 0 ? " | nessuna finestra SystemUI visibile" : "");
            Diag.put("luci.barraSistema", sb.toString());
        } catch (Throwable t) {
            Diag.error("luci.barraSistema", t.toString());
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        StartGuard.a11yConnected = false;
        OrigCamera.stopWatching();
        h.removeCallbacksAndMessages(null);
        if (started) {
            try {
                unregisterReceiver(screenOn);
            } catch (Throwable ignored) {
            }
        }
        if (packagesRegistered) {
            try {
                unregisterReceiver(packages);
            } catch (Throwable ignored) {
            }
        }
        if (cameraRegistered) {
            try {
                unregisterReceiver(camera);
            } catch (Throwable ignored) {
            }
        }
        if (unlockRegistered) {
            try {
                unregisterReceiver(unlock);
            } catch (Throwable ignored) {
            }
        }
        super.onDestroy();
    }
}
