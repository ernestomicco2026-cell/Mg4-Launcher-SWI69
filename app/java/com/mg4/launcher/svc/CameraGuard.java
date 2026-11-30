package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.SystemClock;

/**
 * 0.4.8 (aggiunta al prompt): la telecamera originale resta sempre disponibile. Sulla SWI68 di Ernesto, dopo aver
 * disinstallato MG4 360, né la retromarcia né il tasto 360 aprivano più la telecamera: probabilmente MG4 360 aveva spento
 * qualcosa dell'app originale, e quello stato era rimasto.
 * <p>
 * SWI69: le app originali delle telecamere sono com.saicmotor.evs (EVS), com.saicmotor.avm (AVM) e
 * com.saicmotor.hmi.aroundview (AVM del quadro), a seconda della configurazione dell'auto. Si controllano tutte quelle
 * installate: pacchetto abilitato (getApplicationEnabledSetting) e nessun componente spento a mano
 * (getComponentEnabledSetting diverso da DEFAULT/ENABLED). Componenti spenti già nel manifest non contano.
 * <p>
 * Se MG4 360 NON è installata e qualcosa è spento, si riaccende (DEFAULT, permesso CHANGE_COMPONENT_ENABLED_STATE
 * con la firma platform). Non si spegne mai niente. Se MG4 360 è installata non si tocca niente: decide lei.
 * Log barra.tasto360 con lo stato vero; retro.nessunaTelecamera se in R dopo 3 s non c'è nessuna telecamera davanti.
 */
public final class CameraGuard {
    public static final String[] ORIGINALS = {"com.saicmotor.evs", "com.saicmotor.avm", "com.saicmotor.hmi.aroundview"};

    private static volatile String state = "non controllata";
    private static volatile boolean allOn = true;
    private static String lastLog = "";

    private CameraGuard() {}

    /** Stato breve per i log: "telecamera originale attiva" oppure "telecamera originale SPENTA (…)". */
    public static String state() {
        return state;
    }

    /** True se l'ultimo controllo ha trovato le app originali tutte accese (o se non ci sono). */
    public static boolean allOn() {
        return allOn;
    }

    private static boolean off(int s) {
        return s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED || s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
                || s == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
    }

    private static PackageInfo info(PackageManager pm, String pkg) {
        try {
            return pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES | PackageManager.GET_RECEIVERS
                    | PackageManager.GET_PROVIDERS | PackageManager.MATCH_DISABLED_COMPONENTS);
        } catch (Throwable e) {
            return null;
        }
    }

    private static void collect(PackageManager pm, String pkg, ComponentInfo[] list, java.util.List<ComponentName> out) {
        if (list == null) return;
        for (ComponentInfo ci : list) {
            ComponentName cn = new ComponentName(pkg, ci.name);
            try {
                if (off(pm.getComponentEnabledSetting(cn))) out.add(cn);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Componenti spenti a mano di un pacchetto (null = pacchetto non installato). Il pacchetto stesso, se spento, è il primo (cls vuota). */
    private static java.util.List<ComponentName> offParts(PackageManager pm, String pkg) {
        PackageInfo pi = info(pm, pkg);
        if (pi == null) return null;
        java.util.List<ComponentName> out = new java.util.ArrayList<>();
        try {
            if (off(pm.getApplicationEnabledSetting(pkg))) out.add(new ComponentName(pkg, ""));
        } catch (Throwable ignored) {
        }
        collect(pm, pkg, pi.activities, out);
        collect(pm, pkg, pi.services, out);
        collect(pm, pkg, pi.receivers, out);
        collect(pm, pkg, pi.providers, out);
        return out;
    }

    private static String describe(java.util.Map<String, java.util.List<ComponentName>> offs) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, java.util.List<ComponentName>> e : offs.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append(": ");
            int n = 0;
            for (ComponentName cn : e.getValue()) {
                if (n++ > 0) sb.append(", ");
                String cls = cn.getClassName();
                sb.append(cls.isEmpty() ? "app spenta" : cls.substring(cls.lastIndexOf('.') + 1));
                if (n >= 6 && e.getValue().size() > 6) {
                    sb.append(" e altri ").append(e.getValue().size() - 6);
                    break;
                }
            }
        }
        return sb.toString();
    }

    /**
     * Controlla le app originali e, se serve e si può, le riaccende. Da un thread di lavoro.
     * Scrive barra.tasto360 solo quando il risultato cambia.
     */
    public static String ensure(Context c, String why) {
        return ensure(c, why, true);
    }

    /** fix false: solo controllo e log, senza riaccendere niente. */
    public static synchronized String ensure(Context c, String why, boolean fix) {
        PackageManager pm = c.getPackageManager();
        java.util.Map<String, java.util.List<ComponentName>> offs = new java.util.LinkedHashMap<>();
        boolean any = false;
        for (String p : ORIGINALS) {
            java.util.List<ComponentName> o = offParts(pm, p);
            if (o == null) continue;
            any = true;
            offs.put(p, o);
        }
        if (!any) {
            state = "telecamera originale assente";
            allOn = true;
            return log(why, state);
        }
        String offTxt = describe(offs);
        if (offTxt.isEmpty()) {
            state = "telecamera originale attiva";
            allOn = true;
            return log(why, state);
        }
        allOn = false;
        String mg4 = com.mg4.launcher.ui.Cam360.mg4Package(c);
        // SWI69: molte auto non hanno telecamere e il firmware può tenere spenti apposta pezzi di queste app. Si riaccende
        // solo se la configurazione dell'auto dice che le telecamere ci sono (letta, non supposta).
        VehicleClient v = SelfCheck.vehicle();
        Boolean cams = v == null ? null : VehicleClient.cameraPresent(v.last().cameraConfig);
        if (fix && !Boolean.TRUE.equals(cams)) {
            state = "telecamera originale SPENTA (" + offTxt + ")";
            return log(why, state + " · " + (cams == null ? "configurazione delle telecamere non ancora letta" : "auto senza telecamere")
                    + ": non si tocca");
        }
        if (!fix) {
            state = "telecamera originale SPENTA (" + offTxt + ")";
            return log(why, state);
        }
        if (mg4 != null) {
            state = "telecamera originale SPENTA (" + offTxt + ")";
            return log(why, state + " · MG4 360 installata (" + mg4 + "): non si tocca, decide lei");
        }
        String err = "";
        for (java.util.Map.Entry<String, java.util.List<ComponentName>> e : offs.entrySet()) {
            for (ComponentName cn : e.getValue()) {
                try {
                    if (cn.getClassName().isEmpty()) pm.setApplicationEnabledSetting(cn.getPackageName(), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, 0);
                    else pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
                } catch (Throwable t) {
                    if (err.isEmpty()) err = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
                }
            }
        }
        // rilettura
        java.util.Map<String, java.util.List<ComponentName>> after = new java.util.LinkedHashMap<>();
        for (String p : offs.keySet()) {
            java.util.List<ComponentName> o = offParts(pm, p);
            if (o != null) after.put(p, o);
        }
        String afterTxt = describe(after);
        String res;
        if (afterTxt.isEmpty()) {
            allOn = true;
            res = "telecamera originale SPENTA (" + offTxt + ") · riattivata dal launcher";
            state = "telecamera originale attiva (riattivata dal launcher)";
        } else {
            res = "telecamera originale SPENTA (" + offTxt + ") · non riattivabile: " + (err.isEmpty() ? "ancora spenta (" + afterTxt + ")" : err);
            state = "telecamera originale SPENTA (" + afterTxt + ")";
        }
        return log(why, res);
    }

    private static String log(String why, String txt) {
        if (!txt.equals(lastLog)) {
            lastLog = txt;
            Diag.put("barra.tasto360", txt + " · " + why);
        }
        return txt;
    }

    /** Per la diagnostica completa: stato di ogni app originale e di tutti i suoi componenti. */
    public static String report(Context c) {
        PackageManager pm = c.getPackageManager();
        StringBuilder r = new StringBuilder();
        for (String p : ORIGINALS) {
            PackageInfo pi = info(pm, p);
            if (pi == null) {
                r.append(p).append(": non installata\n");
                continue;
            }
            int as;
            try {
                as = pm.getApplicationEnabledSetting(p);
            } catch (Throwable e) {
                as = -1;
            }
            r.append(p).append(" ").append(pi.versionName).append(": app ").append(stateName(as))
                    .append(pi.applicationInfo != null && !pi.applicationInfo.enabled ? " (spenta)" : "").append('\n');
            line(pm, p, "attività", pi.activities, r);
            line(pm, p, "servizio", pi.services, r);
            line(pm, p, "ricevitore", pi.receivers, r);
            line(pm, p, "provider", pi.providers, r);
        }
        return r.toString();
    }

    private static void line(PackageManager pm, String pkg, String kind, ComponentInfo[] list, StringBuilder r) {
        if (list == null) return;
        for (ComponentInfo ci : list) {
            int s;
            try {
                s = pm.getComponentEnabledSetting(new ComponentName(pkg, ci.name));
            } catch (Throwable e) {
                s = -1;
            }
            r.append("  ").append(kind).append(' ').append(ci.name.substring(ci.name.lastIndexOf('.') + 1)).append(": ")
                    .append(stateName(s)).append(ci.enabled ? "" : " (spento nel manifest)").append('\n');
        }
    }

    private static String stateName(int s) {
        switch (s) {
            case PackageManager.COMPONENT_ENABLED_STATE_DEFAULT: return "predefinito";
            case PackageManager.COMPONENT_ENABLED_STATE_ENABLED: return "acceso";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED: return "SPENTO";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER: return "SPENTO dall'utente";
            case PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED: return "SPENTO fino all'uso";
            default: return "non leggibile";
        }
    }

    // ---- retromarcia: nessuna telecamera davanti dopo 3 s (solo log) ------------------------------------------------
    private static final Handler H;

    static {   // letture della marcia (binder) fuori dal thread principale
        android.os.HandlerThread t = new android.os.HandlerThread("mg4-retro-telecamera");
        t.start();
        H = new Handler(t.getLooper());
    }
    private static int lastGear = Integer.MIN_VALUE;
    private static volatile Context appCtx;
    private static volatile boolean watching;

    private static final Runnable gearTick = new Runnable() {
        @Override
        public void run() {
            Context c = appCtx;
            if (c == null || !watching) return;
            int g = VehicleClient.gear();
            if (g == VehicleClient.GEAR_REVERSE && lastGear != VehicleClient.GEAR_REVERSE && lastGear != Integer.MIN_VALUE) {
                final long at = SystemClock.elapsedRealtime();
                H.postDelayed(() -> checkReverse(c, at), 3000);
            }
            if (g != Integer.MIN_VALUE) lastGear = g;
            H.postDelayed(this, 1000);
        }
    };

    /** Avvia il controllo della retromarcia (dal servizio di accessibilità, che resta acceso). */
    public static void watchReverse(Context c) {
        appCtx = c.getApplicationContext();
        if (watching) return;
        watching = true;
        H.post(gearTick);
    }

    public static void stopWatching() {
        watching = false;
        H.removeCallbacks(gearTick);
    }

    private static void checkReverse(Context c, long at) {
        if (VehicleClient.gear() != VehicleClient.GEAR_REVERSE) return;   // R già tolta
        String front = RetroReturn.front();
        String mg4 = com.mg4.launcher.ui.Cam360.mg4Package(c);
        if (RetroReturn.isCamera(front) || (mg4 != null && mg4.equals(front))) return;
        ensure(c, "retromarcia senza telecamera", false);   // solo controllo: in R la telecamera la apre il sistema
        Diag.put("retro.nessunaTelecamera", "marcia R da " + (SystemClock.elapsedRealtime() - at) / 1000 + " s · davanti "
                + (front == null || front.isEmpty() ? "non noto" : front) + " · " + state);
    }
}
