// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.SystemClock;

import com.mg4.launcher.ui.Cam360;

/**
 * La telecamera originale resta sempre disponibile (0.4.8, unita alla OrigCamera della SWI68 1.1.0 nella 0.4.9).
 * <p>
 * SWI69: le app originali delle telecamere sono com.saicmotor.evs (EVS), com.saicmotor.avm (AVM) e
 * com.saicmotor.hmi.aroundview, a seconda della configurazione dell'auto. Si controllano tutte quelle installate:
 * pacchetto abilitato e nessun componente spento a mano. I componenti spenti già nel manifest non contano.
 * <p>
 * Si riaccende (stato DEFAULT, firma platform) solo se: nessuna app 360 sostitutiva è installata (MG4 360, MG4 Camera
 * Mod com.mg4mod.view360, l'app scelta nel tasto 360 se non è l'originale) E la configurazione dell'auto dice che le
 * telecamere ci sono (letta, non supposta: molte SWI69 non ne hanno e il firmware può tenere spenti dei pezzi apposta).
 * Con un'app sostitutiva si scrive solo "non toccata: c'è &lt;app&gt;". Non si spegne mai niente.
 * Log barra.tasto360 solo quando lo stato cambia; retro.nessunaTelecamera se in R dopo 6 s (0.5.0: la telecamera originale si apre in circa 5 s) non c'è nessuna telecamera
 * davanti (anche le sostitutive contano come telecamera).
 */
public final class OrigCamera {
    public static final String PKG = Cam360.ORIG_PKG;
    public static final String[] ORIGINALS = {"com.saicmotor.evs", "com.saicmotor.avm", "com.saicmotor.hmi.aroundview"};
    /** App 360 sostitutive conosciute (oltre a MG4 360, che si trova da Cam360.mg4Package). */
    public static final String[] KNOWN_SUBSTITUTES = {"com.mg4mod.view360", "com.drivehub.kamera"};   // 0.5.0: + DriveHub Kamera

    private static String lastLog = "";

    private OrigCamera() {}

    /**
     * 1.1.0: pacchetto di un'app 360 sostitutiva installata (MG4 360, quelle conosciute, l'app scelta nel tasto 360 se
     * non è l'originale), altrimenti null.
     */
    public static String substitute(Context ctx) {
        Context c = ctx.getApplicationContext();
        String mg4 = Cam360.mg4Package(c);
        if (mg4 != null) return mg4;
        PackageManager pm = c.getPackageManager();
        for (String k : KNOWN_SUBSTITUTES) {
            try {
                pm.getPackageInfo(k, 0);
                return k;
            } catch (Exception ignored) {
            }
        }
        String chosen = chosenApp(c);
        if (chosen != null) {
            try {
                pm.getPackageInfo(chosen, 0);
                return chosen;
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /** 1.1.0: pacchetto dell'app scelta nel tasto 360 ("un'altra app"), se non è l'originale; altrimenti null. */
    private static String chosenApp(Context c) {
        try {
            String v = new com.mg4.launcher.ui.Prefs(c).cam360();
            if (v == null || !v.startsWith(com.mg4.launcher.ui.Prefs.CAM_APP)) return null;
            String pkg = v.substring(com.mg4.launcher.ui.Prefs.CAM_APP.length());
            return pkg.isEmpty() || PKG.equals(pkg) ? null : pkg;
        } catch (Throwable e) {
            return null;
        }
    }

    /**
     * 1.1.0: true se pkg è una telecamera: quelle di sistema (RetroReturn.isCamera), MG4 360, le sostitutive conosciute e
     * l'app scelta nel tasto 360. Per retro.nessunaTelecamera e per il ripiego del tasto 360.
     */
    public static boolean isAnyCamera(Context c, String pkg) {
        if (pkg == null) return false;
        if (Cameras.isCamera(c, pkg)) return true;   // 1.4.0: elenco unico
        if (RetroReturn.isCamera(pkg)) return true;
        for (String k : KNOWN_SUBSTITUTES) if (k.equals(pkg)) return true;
        if (pkg.equals(Cam360.mg4Package(c))) return true;
        return pkg.equals(chosenApp(c));
    }

    /** True se un cambio a questo pacchetto può riguardare le telecamere (originali, app MG4, sostitutive). */
    public static boolean concerns(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (pkg.startsWith("com.mg4.")) return true;
        for (String k : ORIGINALS) if (k.equals(pkg)) return true;
        for (String k : KNOWN_SUBSTITUTES) if (k.equals(pkg)) return true;
        return false;
    }

    /** Stato delle app originali: assenti, attive, o spente con l'elenco di cosa è spento. */
    public static final class State {
        public boolean installed;
        /** Pacchetto -> componenti spenti a mano (nome classe vuoto = app intera spenta). */
        public final java.util.Map<String, java.util.List<ComponentName>> off = new java.util.LinkedHashMap<>();

        public boolean active() {
            for (java.util.List<ComponentName> l : off.values()) if (!l.isEmpty()) return false;
            return true;
        }

        /** "assente", "attiva" oppure "SPENTA (com.saicmotor.evs: app spenta, …)". */
        public String text() {
            if (!installed) return "assente";
            return active() ? "attiva" : "SPENTA (" + describe(off) + ")";
        }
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

    /** Legge lo stato di tutte le app originali (chiamate al PackageManager: meglio da un thread di lavoro). */
    public static State read(Context c) {
        PackageManager pm = c.getPackageManager();
        State st = new State();
        for (String p : ORIGINALS) {
            java.util.List<ComponentName> o = offParts(pm, p);
            if (o == null) continue;
            st.installed = true;
            st.off.put(p, o);
        }
        return st;
    }

    /**
     * Controlla e, se serve e si può, riaccende. why: chi lo chiede (avvio, pacchetto tolto/cambiato, tasto 360).
     * Restituisce lo stato dopo. Da un thread di lavoro.
     */
    public static State ensure(Context c, String why) {
        return ensure(c, why, true);
    }

    /** fix false: solo controllo e log, senza riaccendere niente. */
    public static synchronized State ensure(Context ctx, String why, boolean fix) {
        Context c = ctx.getApplicationContext();
        State st = read(c);
        if (!st.installed) {
            log("telecamera originale assente", why);
            return st;
        }
        if (st.active()) {
            log("telecamera originale attiva", why);
            return st;
        }
        String before = st.text();
        if (!fix) {
            log("telecamera originale " + before, why);
            return st;
        }
        String sub = substitute(c);
        // 0.7.3 (come SWI68 1.4.2, punto 1b): con «Telecamera» = Originale scelta si riaccende anche con un'app esterna installata
        boolean origChosen = com.mg4.launcher.ui.Prefs.CAM_ORIGINAL.equals(new com.mg4.launcher.ui.Prefs(c).cam360());
        if (sub != null && !origChosen) {   // c'è un'app 360 sostitutiva: decide lei, non si tocca niente
            log("telecamera originale " + before + " · non toccata: c'è " + sub, why);
            return st;
        }
        // 0.7.3 (controllo di sicurezza): con un'app esterna installata l'originale si riaccende solo ad auto ferma in P
        // (all'avvio o a un'app installata in marcia si rimanda: lo rifà il controllo della telecamera alla P dopo)
        if (sub != null && !CameraGuard.stillParked()) {
            log("telecamera originale " + before + " · Originale scelta: riaccensione rimandata alla P (auto non ferma in P)", why);
            return st;
        }
        VehicleClient v = SelfCheck.vehicle();
        Boolean cams = v == null ? null : VehicleClient.cameraPresent(v.last().cameraConfig);
        if (!Boolean.TRUE.equals(cams)) {
            log("telecamera originale " + before + " · non toccata: "
                    + (cams == null ? "configurazione delle telecamere non ancora letta" : "auto senza telecamere"), why);
            return st;
        }
        // 1.4.3 (punto 2c): niente battaglia. Se un'app 360 la rispegne dopo una nostra riaccensione non si riaccende più,
        // finché l'utente non cambia la scelta «Telecamera» o l'app non viene tolta (lo decide CameraGuard)
        com.mg4.launcher.ui.Prefs pr = new com.mg4.launcher.ui.Prefs(c);
        String blocked = pr.camBlockedBy();
        if (!blocked.isEmpty() && com.mg4.launcher.ui.Cam360.installed(c, blocked)) {
            log("telecamera originale " + st.text() + " · rispenta da " + blocked + ": non la riaccendo", why);
            return st;
        }
        PackageManager pm = c.getPackageManager();
        String err = null;
        for (java.util.List<ComponentName> l : st.off.values()) {
            for (ComponentName cn : l) {
                try {
                    if (cn.getClassName().isEmpty()) pm.setApplicationEnabledSetting(cn.getPackageName(), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);   // 0.7.3: solo riaccendere, mai chiudere il processo
                    else pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
                } catch (Throwable t) {
                    if (err == null) err = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
                }
            }
        }
        State after = read(c);
        // 1.4.3 (punto 2c): riaccesa da noi con un'app 360 installata: se la si ritrova spenta, è la battaglia
        if (err == null && after.active() && sub != null) CameraGuard.markRelit(c);
        if (err == null && after.active()) log("telecamera originale " + before + " · riattivata dal launcher", why);
        else log("telecamera originale " + before + " · non riattivabile: " + (err != null ? err : "ancora " + after.text()), why);
        return after;
    }

    /** Riga nel log solo quando lo stato cambia (il motivo da solo non basta: niente righe a ogni app installata). */
    private static void log(String state, String why) {
        if (state.equals(lastLog)) return;
        lastLog = state;
        Diag.put("barra.tasto360", state + " · " + why);
    }

    /** Controllo in sottofondo (avvio, pacchetti). */
    public static void ensureAsync(Context ctx, String why) {
        Context c = ctx.getApplicationContext();
        new Thread(() -> ensure(c, why), "mg4-telecamera").start();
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

    // ---- retromarcia: nessuna telecamera davanti dopo 6 s (solo log) ------------------------------------------------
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
                H.postDelayed(() -> checkReverse(c, at), 6000);   // 0.5.0: era 3 s, la telecamera si apre in circa 5 s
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
        if (isAnyCamera(c, front)) return;   // contano anche MG4 360, le sostitutive e l'app scelta nel tasto 360
        // 0.7.4 (porting SWI68 1.4.3, punto 3b): la telecamera c'è già stata in questa R (anche come finestra sopra le
        // altre) o il sistema ha annunciato «telecamere aperte» (finestra di sistema): non è «nessuna telecamera»
        if (RetroNet.cameraSeenInReverse() || RetroNet.cameraAnnouncedNow()) return;
        State st = ensure(c, "retromarcia senza telecamera", false);   // solo controllo: in R la telecamera la apre il sistema
        String sub = substitute(c);
        Diag.put("retro.nessunaTelecamera", "marcia R da " + (SystemClock.elapsedRealtime() - at) / 1000 + " s · davanti "
                + (front == null || front.isEmpty() ? "non noto" : front) + " · telecamera originale " + st.text()
                + " · app 360 sostitutiva " + (sub == null ? "nessuna" : sub));
    }
}
