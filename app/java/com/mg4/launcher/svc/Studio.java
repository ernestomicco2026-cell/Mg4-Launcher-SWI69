package com.mg4.launcher.svc;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityWindowInfo;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 0.6.8 (stessa logica della SWI68 1.3.7, adattata al firmware SWI69 R45): moduli di STUDIO, solo letture (regola di
 * Ernesto: prima si studia, poi si sviluppa). Nessun comando all'auto, nessun comando alla SystemUI, nessuna finestra,
 * nessun broadcast mandato, nessuna voce nelle impostazioni.
 * <ul>
 *   <li><b>studio.finestrini</b> (punto 8A): sulla SWI69 i finestrini sono proprietà del CarService (CarCabinManager,
 *   decimali, area globale): VEHICLE_DRIVERWINDOW 0x11603801, PSGWINDOW 0x11603802, RLWINDOW 0x11603803, RRWINDOW
 *   0x11603804 (le legge anche CarAdapterCabinManager.getVehicleWindowValue 0..3, codice 186 di
 *   ICarVehicleSettingService), più WINDOW_POS / WINDOW_LOCK di Android. Una volta per accensione, ad auto ferma in P;
 *   all'uscita da READY con la leva in P rilegge a 5, 20, 40 e 60 s.</li>
 *   <li><b>studio.climaAvvio</b> (punto 8B): famiglia B (SWI69/SWI132), nessun servizio di comando nella SystemUI
 *   (SystemUIService.onBind = null): nei primi 60 s dopo l'accensione se il dialogo grande del clima
 *   (HvacLargeDialogImplEH32) o il piccolo (HvacDialogImpl) compare, dopo quanti secondi, da solo o dopo il comando al
 *   volante (0x21407b14 = 2) o un tasto.</li>
 *   <li><b>studio.systemui</b> (punto 9): identità della SystemUI, barra di stato (dumpsys statusbar), launcher
 *   originale vivo, funzione del comando al volante 0x21407b14 con l'app davanti e il dialogo a 200/500/1000/2000 ms,
 *   pannello rapido QSPanel aperto/chiuso con l'evento di poco prima (app davanti, sorgente audio, broadcast
 *   com.system.menu.visibility ascoltato, tasto), ricarica wireless (getWirelessChargingConfig 57 all'avvio, stato
 *   0x2140f445 a ogni cambio).</li>
 * </ul>
 * Limiti: righe con l'ora al millisecondo; studio.systemui al massimo 200 righe al giorno; tutti i moduli si spengono da
 * soli 14 giorni dopo il primo avvio della 0.6.8; niente letture in retromarcia o con una telecamera davanti; ogni
 * lettura che fallisce o supera 300 ms scrive una riga e si salta.
 */
public final class Studio {
    static final long DAYS_14 = 14L * 24 * 3600_000L;
    static final int SYSUI_MAX_PER_DAY = 200;
    static final long SLOW_MS = 300;
    private static final String SYSUI = "com.android.systemui";
    /** Famiglia A (SWI68/SWI133): servizio con interfaccia. Sulla SWI69 non c'è: si controlla e si scrive. */
    private static final String START_SERVICE = "com.android.systemui.StartActivityService";
    private static final String START_ACTION = "com.android.systemui.saicmotor.action.StartActivity";
    /** Famiglia B (SWI69/SWI132): titoli delle finestre della SystemUI R45 (gli stessi di SystemPanels). */
    private static final String HVAC_LARGE = "hvaclargedialog", HVAC_SMALL = "hvacdialogimpl", QS_TITLE = "qspanel";
    private static final String HVAC_TITLE = HVAC_LARGE;
    /** Finestrini SWI69 (CarCabinManager, decimali, area globale 0x1000000) e proprietà di Android. */
    static final int[] WIN_PROPS = {0x11603801, 0x11603802, 0x11603803, 0x11603804};
    static final int WINDOW_POS = 0x13400bc0, WINDOW_LOCK = 0x13200bc4;
    /** Funzione del comando al volante (YFVehicleProperty.SWC_FUNCTION_CHANGE_SWA): 2 = clima. */
    static final int SWC_FUNCTION = 0x21407b14;
    /** Ricarica wireless: stato (CarBMSManager.ID_PHONE_WIRELESS_CHAEGER_WORKING_STATE) e configurazione. */
    static final int WIRELESS_STATE = 0x2140f445;
    private static final String CFG = "com.saicmotor.carapi.config.ICarConfigService";
    static final int CFG_HUB = 2, CFG_WIRELESS = 57;
    static final String[] WIN_NAMES = {"guidatore", "passeggero", "posteriore sx", "posteriore dx"};
    /** Valori dello stato (dalla SystemUI R45 usati 2 «in carica» e 5 «controllo dell'area»; gli altri come SWI68). */
    static final String[] WIRELESS_TEXT = {"0 spento/riservato", "1 in attesa", "2 in carica", "3 sovratensione", "4 sottotensione",
            "5 oggetto estraneo", "6 sovratemperatura", "7 altro guasto", "8 bloccata dalla chiave (PEPS)"};

    private static volatile Context app;
    private static volatile java.lang.ref.WeakReference<AccessibilityService> svcRef;
    private static volatile Handler h;
    private static volatile boolean off;
    private static volatile String offWhy = "";
    private static volatile String descriptor = "", sysuiVer = "";
    /** Per le prove: ora finta (null = vera). */
    static volatile java.util.function.LongSupplier testNow;

    // eventi recenti (per "cosa è successo poco prima")
    private static volatile String lastFg = "";
    private static volatile long lastFgAt, lastHvacCmdAt, lastProjAt, lastReverseAt, lastKeyAt, lastSysClickAt, lastSourceAt,
            lastMenuAt, lastSwcAt;
    private static volatile String lastHvacCmd = "", lastProj = "", lastKey = "", lastSource = "", lastMenu = "";

    private Studio() {}

    static long now() {
        java.util.function.LongSupplier t = testNow;
        return t != null ? t.getAsLong() : System.currentTimeMillis();
    }

    static String ms(long t) {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date(t));
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("mg4studio", Context.MODE_PRIVATE);
    }

    /** true se gli studi sono ancora attivi (14 giorni dal primo avvio della 0.6.8). */
    static boolean active(Context c) {
        if (off) return false;
        try {
            SharedPreferences p = sp(c);
            long first = p.getLong("primoAvvio068", 0);
            if (first == 0) {
                first = now();
                p.edit().putLong("primoAvvio068", first).apply();
            }
            if (now() - first > DAYS_14) {
                off = true;
                offWhy = "spento da solo: 14 giorni dal primo avvio della 0.6.8 (" + new SimpleDateFormat("dd/MM", Locale.ROOT).format(new Date(first)) + ")";
                Diag.put("studio.systemui", offWhy);
                return false;
            }
            return true;
        } catch (Throwable e) {
            off = true;
            offWhy = "preferenze non leggibili (" + e.getClass().getSimpleName() + ")";
            return false;
        }
    }

    /** Righe studio.systemui di oggi (al massimo 200). */
    static boolean sysuiLine(String text) {
        Context c = app;
        if (c == null) return false;
        try {
            SharedPreferences p = sp(c);
            String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(now()));
            int n = day.equals(p.getString("giorno", "")) ? p.getInt("righe", 0) : 0;
            if (n >= SYSUI_MAX_PER_DAY) return false;
            n++;
            p.edit().putString("giorno", day).putInt("righe", n).apply();
            Diag.put("studio.systemui", ms(now()) + " " + text + (n == SYSUI_MAX_PER_DAY ? " · (200 righe oggi: basta fino a domani)" : ""));
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    static int linesToday() {
        Context c = app;
        if (c == null) return 0;
        SharedPreferences p = sp(c);
        String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date(now()));
        return day.equals(p.getString("giorno", "")) ? p.getInt("righe", 0) : 0;
    }

    // ---- avvio ---------------------------------------------------------------------------------------------------

    /** Dal servizio di accessibilità, una volta per processo dopo lo sblocco. */
    public static synchronized void start(AccessibilityService svc) {
        svcRef = new java.lang.ref.WeakReference<>(svc);
        if (h != null) return;
        app = svc.getApplicationContext();
        if (!active(app)) return;
        HandlerThread t = new HandlerThread("mg4-studio");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(Studio::startupInfo, 15_000);   // dopo l'avvio, a sistema calmo
        h.postDelayed(WIRELESS_POLL, 20_000);
        h.postDelayed(SWC_POLL, 16_000);
        // broadcast del pannello rapido ascoltato (è una lettura: il launcher non ne manda)
        try {
            app.registerReceiver(new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    lastMenu = "com.system.menu.visibility = " + i.getIntExtra("visibility", -1);
                    lastMenuAt = now();
                }
            }, new android.content.IntentFilter("com.system.menu.visibility"), null, h);
        } catch (Throwable e) {
            Diag.putQuiet("studio.systemui.broadcast", "non registrato: " + e.getClass().getSimpleName());
        }
    }

    static boolean familyA(Context c) {
        try {
            c.getPackageManager().getServiceInfo(new ComponentName(SYSUI, START_SERVICE), 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Punto 9: una volta all'avvio. */
    static void startupInfo() {
        Context c = app;
        if (c == null || !active(c)) return;
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(SYSUI, 0);
            boolean upd = (pi.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
            sysuiVer = pi.versionName;
            sysuiLine("avvio · SystemUI " + pi.versionName + " (" + pi.getLongVersionCode() + ") · " + pi.applicationInfo.sourceDir
                    + " · aggiornata in /data " + (upd ? "SÌ" : "no") + " · ultimo aggiornamento "
                    + new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(new Date(pi.lastUpdateTime)));
        } catch (Throwable e) {
            sysuiLine("avvio · SystemUI non letta (" + e.getClass().getSimpleName() + ")");
        }
        StringBuilder comp = new StringBuilder();
        for (String a : new String[]{START_ACTION, "com.android.systemui.service.MESSENGER", "com.android.systemui.service.SYNC_MESSENGER"}) {
            boolean there = false;
            try {
                there = c.getPackageManager().resolveService(new Intent(a).setPackage(SYSUI), 0) != null;
            } catch (Throwable ignored) {
            }
            comp.append(comp.length() == 0 ? "" : " · ").append(a.substring(a.lastIndexOf('.') + 1)).append(there ? " sì" : " no");
        }
        sysuiLine("componenti · " + comp + " · famiglia " + (familyA(c) ? "A (pannello clima «hvac page»)"
                : "B (SWI69/SWI132: dialogo grande del clima HvacLargeDialogImplEH32, pannello rapido QSPanel; nessun servizio di comando)"));
        if (familyA(c)) readDescriptor(c);
        statusBarDump();
        originalLauncher(c);
        wirelessConfig();
    }

    /** 0.6.8: il launcher originale (com.saicmotor.launcher) è vivo con MG4 Launcher come home? Una volta all'avvio. */
    static void originalLauncher(Context c) {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            boolean alive = false;
            List<android.app.ActivityManager.RunningAppProcessInfo> ps = am.getRunningAppProcesses();
            if (ps != null) for (android.app.ActivityManager.RunningAppProcessInfo pi : ps)
                if ("com.saicmotor.launcher".equals(pi.processName)) alive = true;
            android.content.pm.ResolveInfo ri = c.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            String home = ri == null || ri.activityInfo == null ? "?" : ri.activityInfo.packageName;
            sysuiLine("launcher originale · processo com.saicmotor.launcher " + (alive ? "VIVO" : "non attivo") + " · home di Android " + home);
        } catch (Throwable e) {
            sysuiLine("launcher originale · non letto (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** 0.6.8: ICarConfigService.getWirelessChargingConfig (hub 2, codice 57): 1, 2, 3 = caricatore presente; 0/-1 assente. */
    static void wirelessConfig() {
        VehicleClient v = SelfCheck.vehicle();
        IBinder b = v == null ? null : v.subService(CFG_HUB);
        if (b == null) {
            sysuiLine("ricarica wireless · configurazione: servizio config non collegato");
            return;
        }
        String r = read(b, CFG, CFG_WIRELESS, false);
        String what = "1".equals(r) || "2".equals(r) || "3".equals(r) ? "caricatore presente" : "0".equals(r) || "-1".equals(r) ? "assente" : "?";
        sysuiLine("ricarica wireless · getWirelessChargingConfig (57) = " + r + " · " + what);
    }

    /** Collegamento UNA volta a StartActivityService: solo getInterfaceDescriptor() e pingBinder(), poi si scollega. */
    static void readDescriptor(Context c) {
        if (!familyA(c)) {
            sysuiLine("interfaccia del pannello clima · servizio StartActivityService assente");
            return;
        }
        final long t0 = SystemClock.uptimeMillis();
        ServiceConnection conn = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder b) {
                Handler hh = h;
                if (hh == null) return;
                ServiceConnection self = this;
                hh.post(() -> {
                    String d;
                    boolean ping;
                    long r0 = SystemClock.uptimeMillis();
                    try {
                        d = b.getInterfaceDescriptor();
                        ping = b.pingBinder();
                    } catch (Throwable e) {
                        d = "errore " + e.getClass().getSimpleName();
                        ping = false;
                    }
                    descriptor = d == null ? "" : d;
                    String kind = "com.saicmotor.sdk.external.IPageService".equals(d) ? "IPageService (openHvac/closeHvac)"
                            : "com.android.systemui.IStartActivityService".equals(d) ? "IStartActivityService (startHvac/stopHVAC)" : "sconosciuta";
                    sysuiLine("interfaccia del pannello clima · " + d + " · " + kind + " · pingBinder " + (ping ? "sì" : "no")
                            + " · lettura " + (SystemClock.uptimeMillis() - r0) + " ms · collegamento " + (r0 - t0) + " ms · scollegato");
                    try {
                        c.unbindService(self);
                    } catch (Throwable ignored) {
                    }
                });
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
            }
        };
        try {
            boolean ok = c.bindService(new Intent(START_ACTION).setComponent(new ComponentName(SYSUI, START_SERVICE)), conn, Context.BIND_AUTO_CREATE);
            if (!ok) sysuiLine("interfaccia del pannello clima · collegamento non riuscito");
        } catch (Throwable e) {
            sysuiLine("interfaccia del pannello clima · collegamento rifiutato (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** dumpsys statusbar (permesso DUMP), una volta, al massimo 300 ms; si tiene solo un riassunto. */
    static void statusBarDump() {
        String out = dump("statusbar", SLOW_MS);
        if (out == null) {
            sysuiLine("barra di stato · dumpsys non riuscito o oltre 300 ms: saltato");
            return;
        }
        String disabled = "", icons = "";
        for (String l : out.split("\n")) {
            String t = l.trim();
            if (t.startsWith("mDisabled1=") || t.startsWith("mDisabled2=")) disabled += (disabled.isEmpty() ? "" : " ") + t;
            if (t.startsWith("mIcons")) icons = t;
        }
        boolean bar = out.contains("mBar") || out.contains("registered");
        sysuiLine("barra di stato · dumpsys " + out.length() + " caratteri · " + (disabled.isEmpty() ? "disable —" : disabled)
                + " · barra registrata: " + (bar ? "sì (scritto nel dump)" : "non scritto nel dump di Android 9") + (icons.isEmpty() ? "" : " · " + icons));
    }

    /** Dump di un servizio di sistema in un tubo, con tempo massimo; null se fallisce o è lento. */
    static String dump(String service, long maxMs) {
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, service);
            if (b == null) return null;
            android.os.ParcelFileDescriptor[] p = android.os.ParcelFileDescriptor.createPipe();
            Thread w = new Thread(() -> {
                try {
                    b.dump(p[1].getFileDescriptor(), new String[0]);
                } catch (Throwable ignored) {
                } finally {
                    try {
                        p[1].close();
                    } catch (Throwable ignored) {
                    }
                }
            }, "mg4-studio-dump");
            w.start();
            long until = SystemClock.uptimeMillis() + maxMs;
            StringBuilder sb = new StringBuilder();
            try (java.io.FileInputStream in = new java.io.FileInputStream(p[0].getFileDescriptor())) {
                byte[] buf = new byte[4096];
                while (SystemClock.uptimeMillis() < until) {
                    if (in.available() <= 0) {
                        if (!w.isAlive() && in.available() <= 0) break;
                        Thread.sleep(10);
                        continue;
                    }
                    int n = in.read(buf);
                    if (n <= 0) break;
                    if (sb.length() < 32_000) sb.append(new String(buf, 0, n, "UTF-8"));
                }
            } finally {
                p[0].close();
            }
            if (w.isAlive()) return null;   // oltre il tempo massimo: si salta
            return sb.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    // ---- eventi --------------------------------------------------------------------------------------------------

    /** App davanti sullo schermo centrale. */
    public static void onForeground(String pkg) {
        if (pkg == null) return;
        lastFg = pkg;
        lastFgAt = now();
    }

    /** Comando del pannello clima mandato dal launcher (SysHvacPanel): openHvac / closeHvac. */
    public static void hvacCommand(String what) {
        lastHvacCmd = what;
        lastHvacCmdAt = now();
    }

    /** CarPlay / Android Auto collegato o scollegato. */
    public static void projection(String what) {
        lastProj = what;
        lastProjAt = now();
    }

    /** Tasto al volante (codice SAIC). */
    public static void key(int code) {
        lastKey = "KEY_CODE " + code;
        lastKeyAt = now();
    }

    /** Tocco su un pulsante della SystemUI (per esempio il tasto clima della barra). */
    public static void sysUiClick() {
        lastSysClickAt = now();
    }

    /** 0.6.8: sorgente audio cambiata (dal giro del MediaClient, nessuna lettura in più). */
    public static void audioSource(String name) {
        if (name == null || name.equals(lastSource)) return;
        lastSource = name;
        lastSourceAt = now();
    }

    static boolean blocked(Context c) {
        if (SafetyPause.reverse()) return true;
        String fg = lastFg;
        return c != null && OrigCamera.isAnyCamera(c, fg);
    }

    // ---- clima: accensione e pannello (punti 8B e 9) --------------------------------------------------------------

    private static int lastPower = -1;
    private static volatile long ignitionAt, hvacOnAt;
    private static volatile boolean climaReported, hvacShown, expandShown;
    private static volatile long qsOpenAt, hvacShownAt;

    /** Da VehicleClient a ogni lettura (ogni 2 s): accensione del clima 0 → 1. */
    public static void hvacPower(int power) {
        int before = lastPower;
        lastPower = power;
        Context c = app;
        if (c == null || h == null || before != 0 || power != 1 || !active(c)) return;
        long t = now();
        hvacOnAt = t;
        if (blocked(c)) {
            sysuiLine("clima acceso alle " + ms(t) + " · retromarcia o telecamera davanti: niente letture");
            return;
        }
        String fg = lastFg;
        int[] at = {200, 500, 1000, 2000};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < at.length; i++) {
            final int k = i;
            h.postDelayed(() -> {
                String w = hvacState();
                sb.append(sb.length() == 0 ? "" : " · ").append(at[k]).append(" ms ").append(w);
                if (k == at.length - 1) sysuiLine("clima acceso (lettura ogni 2 s: ora entro 2 s) alle " + ms(t) + " · davanti " + fg
                        + " · dialogo clima: " + sb);
            }, at[i]);
        }
    }

    /** 0.6.8 (famiglia B): dialogo grande o piccolo del clima, con la misura; "no" se nessuno dei due. */
    static String hvacState() {
        String l = windowState(HVAC_LARGE);
        if (l.startsWith("visibile")) return "grande " + l;
        String sm = windowState(HVAC_SMALL);
        if (sm.startsWith("visibile")) return "piccolo " + sm;
        return l.startsWith("errore") || l.startsWith("lenta") || l.startsWith("non") ? l : "no";
    }

    /** Titolo di finestra: "visibile", "presente non attiva" o "no" (finestre dell'accessibilità, solo lettura). */
    static String windowState(String title) {
        AccessibilityService s = svcRef == null ? null : svcRef.get();
        if (s == null) return "non leggibile";
        long t0 = SystemClock.uptimeMillis();
        try {
            List<AccessibilityWindowInfo> ws = s.getWindows();
            String r = "no";
            if (ws != null) for (AccessibilityWindowInfo w : ws) {
                CharSequence tt = w == null ? null : w.getTitle();
                if (tt != null && tt.toString().toLowerCase(Locale.ROOT).contains(title)) {
                    android.graphics.Rect b = new android.graphics.Rect();
                    w.getBoundsInScreen(b);
                    r = (b.height() > 0 ? "visibile " + b.width() + "×" + b.height() + " a y " + b.top : "presente, altezza 0");
                    break;
                }
            }
            long d = SystemClock.uptimeMillis() - t0;
            return d > SLOW_MS ? "lenta (" + d + " ms)" : r;
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }

    /** Dal servizio di accessibilità: finestre cambiate. Tendina «expand page» e pannello «hvac page». */
    public static void onWindows() {
        Context c = app;
        Handler hh = h;
        if (c == null || hh == null || off) return;
        hh.post(() -> {
            if (!active(c) || blocked(c)) return;
            // 0.6.8 (famiglia B): pannello rapido QSPanel al posto della tendina «expand page» della SWI68
            boolean ex = windowState(QS_TITLE).startsWith("visibile");
            if (ex != expandShown) {
                long t = now();
                String dur = !ex && qsOpenAt > 0 ? " dopo " + (t - qsOpenAt) + " ms" : "";
                if (ex) qsOpenAt = t;
                expandShown = ex;
                sysuiLine("pannello rapido QSPanel " + (ex ? "aperto" : "chiuso" + dur) + " · prima: " + recent());
            }
            String hs = hvacState();
            boolean hv = hs.startsWith("grande") || hs.startsWith("piccolo");
            if (hv != hvacShown) {
                hvacShown = hv;
                if (hv) {
                    hvacShownAt = now();
                    climaShown(c, hs);
                } else {
                    sysuiLine("dialogo clima chiuso dopo " + (now() - hvacShownAt) + " ms · prima: " + recent());
                }
            }
        });
    }

    /** 1.3.7: intervallo tra 0 e max (un orologio che torna indietro non deve far sembrare recente un evento vecchio). */
    static boolean within(long d, long max) {
        return d >= 0 && d < max;
    }

    /** Eventi negli ultimi 3 s prima di adesso. */
    static String recent() {
        long t = now();
        StringBuilder sb = new StringBuilder();
        if (within(t - lastHvacCmdAt, 3000)) sb.append("comando ").append(lastHvacCmd).append(" ").append(t - lastHvacCmdAt).append(" ms prima; ");
        if (within(t - lastProjAt, 3000)) sb.append(lastProj).append(" ").append(t - lastProjAt).append(" ms prima; ");
        if (within(t - lastReverseAt, 3000)) sb.append("retromarcia ").append(t - lastReverseAt).append(" ms prima; ");
        if (within(t - hvacOnAt, 3000)) sb.append("clima acceso ").append(t - hvacOnAt).append(" ms prima; ");
        if (within(t - lastSysClickAt, 3000)) sb.append("tocco sulla SystemUI ").append(t - lastSysClickAt).append(" ms prima; ");
        if (within(t - lastKeyAt, 3000)) sb.append("tasto ").append(lastKey).append(" ").append(t - lastKeyAt).append(" ms prima; ");
        if (within(t - lastFgAt, 3000)) sb.append("app davanti cambiata in ").append(lastFg).append(" ").append(t - lastFgAt).append(" ms prima; ");
        if (within(t - lastSourceAt, 3000)) sb.append("sorgente audio ").append(lastSource).append(" ").append(t - lastSourceAt).append(" ms prima; ");
        if (within(t - lastMenuAt, 3000)) sb.append("broadcast ").append(lastMenu).append(" ").append(t - lastMenuAt).append(" ms prima; ");
        if (within(t - lastSwcAt, 3000)) sb.append("comando al volante → funzione ").append(lastSwc).append(" ").append(t - lastSwcAt).append(" ms prima; ");
        return sb.length() == 0 ? "niente negli ultimi 3 s · davanti " + lastFg : sb.toString().trim() + " davanti " + lastFg;
    }

    /** Punto 8B: la schermata clima compare. Nei primi 60 s dopo l'accensione una riga studio.climaAvvio. */
    static void climaShown(Context c, String which) {
        long t = now();
        String why = within(t - lastSwcAt, 2500) && lastSwc == 2 ? "dopo il comando al volante (funzione 2 = clima)"
                : within(t - lastSysClickAt, 1500) ? "dal tasto clima della barra" : within(t - lastKeyAt, 1500) ? "dopo il tasto " + lastKey
                : within(t - hvacOnAt, 4000) ? "da sola, dopo l'accensione del clima" : "da sola (nessun tasto, clima non appena acceso)";
        sysuiLine("dialogo clima " + which + " aperto alle " + ms(t) + " · " + why + " · davanti " + lastFg + " · prima: " + recent());
        long since = ignitionAt == 0 ? -1 : (t - ignitionAt) / 1000;
        if (!climaReported && ignitionAt > 0 && since >= 0 && since <= 60) {
            climaReported = true;
            Diag.put("studio.climaAvvio", ms(t) + " · schermata clima comparsa sì, dopo " + since + " s dall'accensione · " + why
                    + " · dialogo " + (which.startsWith("grande") ? "grande (HvacLargeDialogImplEH32)" : "piccolo (HvacDialogImpl)")
                    + " · servizi: " + (familyA(c) ? "StartActivityService sì" : "nessun servizio di comando (famiglia B)")
                    + (descriptor.isEmpty() ? "" : " (" + descriptor + ")") + " · davanti " + lastFg);
        }
    }

    // ---- auto: accensione, READY, leva (punti 8A e 8B) ------------------------------------------------------------

    private static int lastIgn = Integer.MIN_VALUE, lastReady = Integer.MIN_VALUE, lastGear = Integer.MIN_VALUE;
    private static boolean windowsReadThisIgnition;

    /** Da SafetyPause a ogni lettura dell'auto (marcia 1 P, 2 R, 3 N, 4 D). */
    static void vehicle(int gear, float speed, int ready, int ignition) {
        int ig0 = lastIgn, rd0 = lastReady;
        lastIgn = ignition;
        lastReady = ready;
        lastGear = gear;
        if (gear == 2) lastReverseAt = now();
        Context c = app;
        Handler hh = h;
        if (c == null || hh == null || off) return;
        boolean on = ignition >= 2 || ready == 1;
        boolean was = ig0 >= 2 || rd0 == 1;
        if (on && !was) {
            // nuova accensione
            ignitionAt = now();
            climaReported = false;
            windowsReadThisIgnition = false;
            hh.removeCallbacks(CLIMA_TIMEOUT);
            hh.postDelayed(CLIMA_TIMEOUT, 61_000);
        }
        boolean parked = gear == 1 && !Float.isNaN(speed) && Math.abs(speed) < 1f;
        if (on && parked && !windowsReadThisIgnition) {
            windowsReadThisIgnition = true;
            hh.postDelayed(() -> readWindows("accensione, auto ferma in P"), 3000);
        }
        if (rd0 == 1 && ready == 0) {
            String ev = "READY 1 → 0 alle " + ms(now()) + " · leva " + VehicleClient.gearName(gear) + " · velocità "
                    + (Float.isNaN(speed) ? "?" : Math.round(speed) + " km/h") + " · accensione " + ignition;
            if (!active(c)) return;
            Diag.put("studio.finestrini", ev + (gear == 1 ? " · letture a 5, 20, 40, 60 s" : " · leva non in P: nessuna lettura"));
            if (gear == 1) for (int s : new int[]{5, 20, 40, 60}) hh.postDelayed(() -> readWindows(s + " s dopo l'uscita da READY"), s * 1000L);
        }
    }

    private static final Runnable CLIMA_TIMEOUT = () -> {
        Context c = app;
        if (c == null || climaReported || !active(c)) return;
        climaReported = true;
        Diag.put("studio.climaAvvio", ms(now()) + " · schermata clima comparsa no nei primi 60 s dall'accensione · servizi: "
                + (familyA(c) ? "StartActivityService sì" : "nessun servizio di comando (famiglia B)") + (descriptor.isEmpty() ? "" : " (" + descriptor + ")")
                + " · clima " + (lastPower == 1 ? "acceso" : lastPower == 0 ? "spento" : "non letto"));
    };

    /** Punto 8A: le quattro posizioni e getWindowControl. Solo letture, nessun comando. */
    static void readWindows(String when) {
        Context c = app;
        if (c == null || !active(c)) return;
        if (SafetyPause.reverse() || lastGear != 1) {
            Diag.put("studio.finestrini", ms(now()) + " · " + when + " · leva non in P: lettura saltata");
            return;
        }
        CarProps cp = VehicleClient.carProps();
        if (cp == null || !cp.ready()) {
            Diag.put("studio.finestrini", ms(now()) + " · " + when + " · CarService non collegato");
            return;
        }
        // 0.6.8 (SWI69): proprietà del CarService, solo getFloatProperty (nessun set)
        StringBuilder sb = new StringBuilder("CarService · ");
        for (int i = 0; i < WIN_PROPS.length; i++) {
            long t0 = SystemClock.uptimeMillis();
            Boolean av = cp.available(WIN_PROPS[i]);
            boolean there = Boolean.TRUE.equals(av);
            float f = there ? cp.getFloatQuiet(WIN_PROPS[i], 0x1000000) : Float.NaN;
            long d = SystemClock.uptimeMillis() - t0;
            sb.append(WIN_NAMES[i]).append(" 0x").append(Integer.toHexString(WIN_PROPS[i])).append(" = ")
                    .append(av == null ? "elenco dell'auto non ancora letto" : !there ? "non nell'elenco" : Float.isNaN(f) ? "nessuna risposta" : String.valueOf(f))
                    .append(d > SLOW_MS ? " (lenta " + d + " ms)" : "").append(" · ");
        }
        int[] posAreas = cp.areasOf(WINDOW_POS);
        sb.append("WINDOW_POS ").append(Boolean.TRUE.equals(cp.available(WINDOW_POS)) ? posAreas.length + " aree" : "non nell'elenco")
                .append(" · WINDOW_LOCK ").append(Boolean.TRUE.equals(cp.available(WINDOW_LOCK)) ? "sì" : "non nell'elenco");
        Diag.put("studio.finestrini", ms(now()) + " · " + when + " · READY " + lastReady + " · accensione " + lastIgn + " · " + sb);
    }

    /** Una lettura senza argomenti (float o int): valore, "lenta N ms" o "errore Classe". */
    static String read(IBinder b, String desc, int code, boolean isFloat) {
        if (b == null) return "—";
        long t0 = SystemClock.uptimeMillis();
        try {
            String v = isFloat ? String.valueOf(Rpc.callFloat(b, desc, code)) : String.valueOf(Rpc.callInt(b, desc, code));
            long d = SystemClock.uptimeMillis() - t0;
            return d > SLOW_MS ? v + " (lenta " + d + " ms)" : v;
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }

    // ---- ricarica wireless (punto 9) -------------------------------------------------------------------------------

    private static int lastWireless = Integer.MIN_VALUE;
    private static final Runnable WIRELESS_POLL = new Runnable() {
        @Override
        public void run() {
            Context c = app;
            Handler hh = h;
            if (c == null || hh == null || !active(c)) return;
            if (!blocked(c)) {
                // 0.6.8 (SWI69): proprietà 0x2140f445 del CarService (CarBMSManager), come la SystemUI R45
                CarProps cp = VehicleClient.carProps();
                if (cp != null && cp.ready()) {
                    long t0 = SystemClock.uptimeMillis();
                    Boolean av = cp.available(WIRELESS_STATE);
                    if (av == null) {   // elenco dell'auto non ancora letto: si riprova al prossimo giro
                        hh.postDelayed(this, 10_000);
                        return;
                    }
                    int w = av ? cp.getIntQuiet(WIRELESS_STATE) : Integer.MIN_VALUE + 1;
                    long d = SystemClock.uptimeMillis() - t0;
                    if (w == Integer.MIN_VALUE) w = Integer.MIN_VALUE + 1;
                    if (w != lastWireless) {
                        String before = lastWireless == Integer.MIN_VALUE ? "prima lettura" : "prima " + wirelessText(lastWireless);
                        lastWireless = w;
                        sysuiLine("ricarica wireless · 0x2140f445 = " + wirelessText(w) + " · " + before + (d > SLOW_MS ? " · lenta " + d + " ms" : ""));
                    }
                }
            }
            hh.postDelayed(this, 10_000);
        }
    };

    static String wirelessText(int w) {
        if (w == Integer.MIN_VALUE + 1) return "non leggibile (proprietà non nell'elenco dell'auto)";
        return w >= 0 && w < WIRELESS_TEXT.length ? WIRELESS_TEXT[w] : String.valueOf(w) + " (sconosciuto)";
    }

    // ---- comando al volante (punto 9, famiglia B) ---------------------------------------------------------------------

    private static volatile int lastSwc = Integer.MIN_VALUE;
    private static long lastBurstAt;
    /**
     * 0.6.8: funzione del comando al volante (0x21407b14) letta ogni secondo dal CarService (lettura locale, leggera). A
     * ogni cambio una riga con l'ora, l'app davanti e il dialogo del clima a 200, 500, 1000 e 2000 ms (al massimo una
     * serie ogni 2 s). Se la proprietà non è nell'elenco dell'auto si scrive una volta e non si legge più.
     */
    private static final Runnable SWC_POLL = new Runnable() {
        @Override
        public void run() {
            Context c = app;
            Handler hh = h;
            if (c == null || hh == null || !active(c)) return;
            CarProps cp = VehicleClient.carProps();
            if (cp != null && cp.ready()) {
                if (Boolean.FALSE.equals(cp.available(SWC_FUNCTION))) {
                    if (lastSwc != Integer.MIN_VALUE + 1) {
                        lastSwc = Integer.MIN_VALUE + 1;
                        sysuiLine("comando al volante · 0x21407b14 non nell'elenco dell'auto: non si legge");
                    }
                    return;   // niente altri giri
                }
                if (!blocked(c)) {
                    long t0 = SystemClock.uptimeMillis();
                    int v = cp.getIntQuiet(SWC_FUNCTION);
                    long d = SystemClock.uptimeMillis() - t0;
                    if (d > SLOW_MS) {
                        sysuiLine("comando al volante · lettura lenta (" + d + " ms): saltata");
                    } else if (v != Integer.MIN_VALUE && v != lastSwc) {
                        int before = lastSwc;
                        lastSwc = v;
                        long t = now();
                        lastSwcAt = t;
                        if (before != Integer.MIN_VALUE) swcChanged(c, before, v, t);
                    }
                }
            }
            hh.postDelayed(this, 1000);
        }
    };

    static void swcChanged(Context c, int before, int v, long t) {
        String fg = lastFg;
        String kind = fg.startsWith("com.allgo") ? " (CarPlay/Android Auto)" : fg.startsWith("com.saicmotor.hvac") ? " (clima originale)" : "";
        if (t - lastBurstAt < 2000) {
            sysuiLine("comando al volante · funzione " + before + " → " + v + (v == 2 ? " (clima)" : "") + " alle " + ms(t) + " · davanti "
                    + fg + kind + " · dialogo non riletto (meno di 2 s dall'ultima serie)");
            return;
        }
        lastBurstAt = t;
        int[] at = {200, 500, 1000, 2000};
        StringBuilder sb = new StringBuilder();
        Handler hh = h;
        if (hh == null) return;
        for (int i = 0; i < at.length; i++) {
            final int k = i;
            hh.postDelayed(() -> {
                sb.append(sb.length() == 0 ? "" : " · ").append(at[k]).append(" ms ").append(hvacState());
                if (k == at.length - 1) sysuiLine("comando al volante · funzione " + before + " → " + v + (v == 2 ? " (clima)" : "")
                        + " alle " + ms(t) + " (lettura ogni 1 s) · davanti " + fg + kind + " · dialogo clima: " + sb);
            }, at[i]);
        }
    }

    // ---- Controllo funzioni ----------------------------------------------------------------------------------------

    /** verifica.systemui: [ok, testo]. */
    public static Object[] check(Context c) {
        if (!active(c)) return new Object[]{false, "non disponibile: " + (offWhy.isEmpty() ? "spento" : offWhy)};
        if (h == null) return new Object[]{false, "non disponibile: servizio di accessibilità non ancora attivo"};
        return new Object[]{true, "letture attive · SystemUI " + (sysuiVer.isEmpty() ? "?" : sysuiVer) + " · famiglia "
                + (familyA(c) ? "A · interfaccia " + (descriptor.isEmpty() ? "non ancora letta" : descriptor) : "B (nessun servizio di comando)")
                + " · comando al volante 0x21407b14 " + (lastSwc == Integer.MIN_VALUE ? "non letto" : lastSwc == Integer.MIN_VALUE + 1 ? "non nell'elenco dell'auto" : String.valueOf(lastSwc))
                + " · righe oggi " + linesToday() + "/" + SYSUI_MAX_PER_DAY
                + " · ricarica wireless " + (lastWireless == Integer.MIN_VALUE ? "non ancora letta" : lastWireless == Integer.MIN_VALUE + 1 ? "non leggibile" : wirelessText(lastWireless))};
    }

    /** Per le prove. */
    static synchronized void resetForTest(Context c) {
        app = c;
        off = false;
        offWhy = "";
        lastPower = -1;
        lastIgn = lastReady = lastGear = Integer.MIN_VALUE;
        ignitionAt = hvacOnAt = 0;
        climaReported = hvacShown = expandShown = false;
        lastSwc = Integer.MIN_VALUE;
        lastBurstAt = 0;
        qsOpenAt = hvacShownAt = 0;
        windowsReadThisIgnition = false;
        lastWireless = Integer.MIN_VALUE;
        descriptor = "";
        if (c != null) sp(c).edit().clear().apply();
    }

    static void setHandlerForTest(Handler hh) {
        h = hh;
    }
}
