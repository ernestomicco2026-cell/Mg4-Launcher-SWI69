// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 1.0.3 (aggiunta finale, punti 4 e 5): due studi in SOLA LETTURA. Nessun comando all'auto o alla T-Box, nessun avviso,
 * nessun suono, nessuna impostazione, nessuna finestra. Solo dopo lo sblocco, mai in retromarcia o con una telecamera
 * davanti. Nomi e codici presi dal firmware SWI69 R45 (SystemUI_eh32_ll, CarAdapterService_eh32_ll), non inventati.
 * <ul>
 *   <li><b>studio.dati4g</b>: il pannello MG (SystemUI R45, SignalController) legge la rete 4G dalla T-Box con
 *   com.saicmotor.carapi.tbox.ITboxService (hub CarAdapterService, servizio 16): isServiceReady 3, isConnected 4,
 *   getCSQ 8 (segnale), getWANStatus 9 (0 nessuna rete, 1 circuit switch, 2..4 = 2G..4G). L'interruttore dei dati non
 *   passa da Android (TelephonyManager): la SystemUI e l'app ECall scrivono Settings.System DATA_SWITCH_CONFIG e
 *   PRIVACY_POLICY_CONFIG e mandano alla T-Box apnAllowedRequest(int) (codice 6) e isAgree(int) (codice 7). Qui si
 *   leggono solo 3, 4, 8, 9 e le due impostazioni: 6 e 7 hanno un argomento e cambiano lo stato, quindi MAI chiamati.
 *   Una riga per avvio, 30 s dopo lo sblocco.</li>
 *   <li><b>studio.fineViaggio</b> (issue SWI68 #91): all'uscita da READY e poi a 5, 20 e 60 s: tergicristalli
 *   (FRT_WIPER_MD_STS 0x2140d72f, WIPER_SW_STS 0x2140d727, sensibilità FRT_WIPER_INTMT_SNSTVT_SW_STS 0x2140d72e),
 *   leva delle luci (LIGHT_SWITCH_POS_STS 0x21409337: 0 spente, 1 auto, 2 posizione, 3 anabbaglianti, 4 sconosciuta; e
 *   ICarLampService.getLightSwitchPosition 44), cintura (SEAT_BELT_BUCKLED 0x15200b82, ogni area del sedile), porta
 *   (DLOCK_DOOR_OPEN_STS 0x2640c623, ogni area della porta: 0 chiusa, 1 aperta, 2 socchiusa, 3 tutta aperta), marcia
 *   (GEAR_SELECTION 0x11400400 e ICarStateService.getGearState 5). Per ognuna: proprietà, valore, se è cambiata dalla
 *   prima lettura. Al massimo 12 righe per avvio del launcher.</li>
 * </ul>
 */
public final class StudyTrip {
    private StudyTrip() {}

    // T-Box (ITboxService, hub 16): solo letture senza argomenti
    static final int HUB_TBOX = 16, TB_READY = 3, TB_CONNECTED = 4, TB_CSQ = 8, TB_WAN = 9;
    static final String TBOX = "com.saicmotor.carapi.tbox.ITboxService";
    // proprietà del CarService (YFVehicleProperty / VehicleProperty del firmware R45)
    static final int FRT_WIPER_MD_STS = 0x2140d72f, WIPER_SW_STS = 0x2140d727, FRT_WIPER_INTMT_SNSTVT_SW_STS = 0x2140d72e;
    static final int LIGHT_SWITCH_POS_STS = 0x21409337, SEAT_BELT_BUCKLED = 0x15200b82, DLOCK_DOOR_OPEN_STS = 0x2640c623;
    static final int GEAR_SELECTION = 0x11400400;
    static final int HUB_LAMP = 13, LAMP_SWITCH_POS = 44, HUB_STATE = 11, STATE_GEAR = 5;
    static final String LAMP = "com.saicmotor.carapi.lamp.ICarLampService", STATE = "com.saicmotor.carapi.carstate.ICarStateService";
    static final int MAX_TRIP_LINES = 12;
    static final int[] DELAYS_S = {0, 5, 20, 60};

    private static volatile Context app;
    private static volatile Handler h;
    private static volatile boolean dataDone;
    private static int tripLines, lastReady = Integer.MIN_VALUE;
    private static String first;   // prima lettura della serie (per «cambiato sì/no»)

    /** Da BootAccessibility.start (dopo lo sblocco). */
    public static synchronized void start(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-studio-viaggio");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(StudyTrip::dati4g, 30_000);
    }

    private static String ms() {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
    }

    private static boolean blocked(Context c) {
        return c == null || !StartGuard.unlocked(c) || SafetyPause.reverse() || Front.reverse();
    }

    // ---- studio.dati4g --------------------------------------------------------------------------------------------
    static void dati4g() {
        Context c = app;
        if (dataDone || c == null || !StartGuard.unlocked(c)) return;
        dataDone = true;
        StringBuilder sb = new StringBuilder("pannello MG: SystemUI R45 SignalController → ITboxService (servizio 16) · ");
        VehicleClient v = SelfCheck.vehicle();
        IBinder b = v == null ? null : v.subService(HUB_TBOX);
        if (b == null) sb.append("T-Box: servizio 16 non raggiungibile");
        else {
            sb.append("isServiceReady ").append(bool(b, TBOX, TB_READY)).append(" · isConnected ").append(bool(b, TBOX, TB_CONNECTED));
            int csq = num(b, TBOX, TB_CSQ), wan = num(b, TBOX, TB_WAN);
            sb.append(" · getCSQ ").append(csq == Integer.MIN_VALUE ? "nessuna risposta" : String.valueOf(csq))
                    .append(" · getWANStatus ").append(wan == Integer.MIN_VALUE ? "nessuna risposta" : wan + " (" + wanText(wan) + ")");
        }
        sb.append(" · DATA_SWITCH_CONFIG ").append(sys(c, "DATA_SWITCH_CONFIG")).append(" · PRIVACY_POLICY_CONFIG ").append(sys(c, "PRIVACY_POLICY_CONFIG"));
        sb.append(" · Android: ").append(androidNet(c)).append(" · dati mobili Android ").append(NetToggles.state(c, NetToggles.DATA) < 0 ? "non disponibili (nessuna SIM vista)" : "sì")
                .append(" · hotspot ").append(SysSettings.hotspot() == 1 ? "acceso" : SysSettings.hotspot() == 0 ? "spento" : "non letto");
        sb.append(" · comandi apnAllowedRequest (6) e isAgree (7) NON chiamati");
        Diag.put("studio.dati4g", sb.toString());
    }

    static String wanText(int w) {
        return w == 0 ? "nessuna rete" : w == 1 ? "circuit switch" : w >= 2 && w <= 4 ? w + "G" : "fuori scala";
    }

    private static String sys(Context c, String key) {
        try {
            return String.valueOf(android.provider.Settings.System.getInt(c.getContentResolver(), key));
        } catch (Throwable e) {
            return "assente";
        }
    }

    private static String androidNet(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "rete non leggibile";
            StringBuilder sb = new StringBuilder();
            for (android.net.Network n : cm.getAllNetworks()) {
                android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc == null) continue;
                String t = nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                        : nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) ? "ethernet (T-Box)"
                        : nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ? "cellulare" : "altra";
                sb.append(sb.length() == 0 ? "" : ", ").append(t)
                        .append(nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? " con internet" : " senza internet");
            }
            return sb.length() == 0 ? "nessuna rete" : "reti " + sb;
        } catch (Throwable e) {
            return "rete non leggibile (" + e.getClass().getSimpleName() + ")";
        }
    }

    private static String bool(IBinder b, String d, int code) {
        try {
            return Rpc.callBool(b, d, code) ? "sì" : "no";
        } catch (Throwable e) {
            return "errore " + e.getClass().getSimpleName();
        }
    }

    private static int num(IBinder b, String d, int code) {
        try {
            return Rpc.callInt(b, d, code);
        } catch (Throwable e) {
            return Integer.MIN_VALUE;
        }
    }

    // ---- studio.fineViaggio ---------------------------------------------------------------------------------------
    /** Da SafetyPause a ogni lettura dell'auto. */
    static synchronized void vehicle(int ready) {
        int r0 = lastReady;
        lastReady = ready;
        Handler hh = h;
        if (hh == null || r0 != 1 || ready != 0 || tripLines >= MAX_TRIP_LINES) return;
        first = null;
        for (int s : DELAYS_S) hh.postDelayed(() -> readTrip(s == 0 ? "uscita da READY" : s + " s dopo l'uscita da READY"), s * 1000L);
    }

    static void readTrip(String when) {
        Context c = app;
        synchronized (StudyTrip.class) {
            if (tripLines >= MAX_TRIP_LINES) return;
            tripLines++;
        }
        if (blocked(c)) {
            Diag.put("studio.fineViaggio", ms() + " · " + when + " · lettura saltata (retromarcia, telecamera o utente non sbloccato)");
            return;
        }
        CarProps cp = VehicleClient.carProps();
        VehicleClient v = SelfCheck.vehicle();
        StringBuilder sb = new StringBuilder();
        if (cp == null || !cp.ready()) sb.append("CarService non collegato · ");
        else {
            sb.append("tergicristalli: modo FRT_WIPER_MD_STS 0x2140d72f = ").append(i(cp, FRT_WIPER_MD_STS))
                    .append(", leva WIPER_SW_STS 0x2140d727 = ").append(i(cp, WIPER_SW_STS))
                    .append(", sensibilità 0x2140d72e = ").append(i(cp, FRT_WIPER_INTMT_SNSTVT_SW_STS)).append(" · ");
            sb.append("leva luci LIGHT_SWITCH_POS_STS 0x21409337 = ").append(light(cp.getIntQuiet(LIGHT_SWITCH_POS_STS))).append(" · ");
            sb.append("cintura SEAT_BELT_BUCKLED 0x15200b82 = ").append(areas(cp, SEAT_BELT_BUCKLED, true)).append(" · ");
            sb.append("porta DLOCK_DOOR_OPEN_STS 0x2640c623 = ").append(areas(cp, DLOCK_DOOR_OPEN_STS, false)).append(" · ");
            int g = cp.getIntQuiet(GEAR_SELECTION);
            sb.append("marcia GEAR_SELECTION = ").append(g == Integer.MIN_VALUE ? "non letta" : String.valueOf(g)).append(" · ");
        }
        IBinder lamp = v == null ? null : v.subService(HUB_LAMP), st = v == null ? null : v.subService(HUB_STATE);
        int lp = lamp == null ? Integer.MIN_VALUE : num(lamp, LAMP, LAMP_SWITCH_POS);
        int gs = st == null ? Integer.MIN_VALUE : num(st, STATE, STATE_GEAR);
        sb.append("ICarLampService.getLightSwitchPosition = ").append(light(lp)).append(" · ICarStateService.getGearState = ")
                .append(gs == Integer.MIN_VALUE ? "non letta" : String.valueOf(gs));
        String now = sb.toString();
        String f;
        synchronized (StudyTrip.class) {
            f = first;
            if (f == null) first = now;
        }
        Diag.put("studio.fineViaggio", ms() + " · " + when + " · " + now + " · " + (f == null ? "prima lettura" : changes(f, now)));
    }

    private static String i(CarProps cp, int prop) {
        Boolean av = cp.available(prop);
        if (Boolean.FALSE.equals(av)) return "non nell'elenco";
        int x = cp.getIntQuiet(prop);
        return x == Integer.MIN_VALUE ? "nessuna risposta" : String.valueOf(x);
    }

    static String light(int x) {
        if (x == Integer.MIN_VALUE) return "non letta";
        String[] t = {"spente", "auto", "posizione", "anabbaglianti", "sconosciuta"};
        return x + (x >= 0 && x < t.length ? " (" + t[x] + ")" : "");
    }

    private static String areas(CarProps cp, int prop, boolean bool) {
        if (Boolean.FALSE.equals(cp.available(prop))) return "non nell'elenco";
        int[] a = cp.areasOf(prop);
        if (a.length == 0) return "nessuna area";
        StringBuilder sb = new StringBuilder();
        for (int ar : a) {
            int x = bool ? cp.getBoolAreaQuiet(prop, ar) : cp.getIntAreaQuiet(prop, ar);
            sb.append(sb.length() == 0 ? "" : ", ").append("area 0x").append(Integer.toHexString(ar)).append(' ')
                    .append(bool ? (x == 1 ? "allacciata" : x == 0 ? "slacciata" : "non letta") : x == Integer.MIN_VALUE ? "non letta" : String.valueOf(x));
        }
        return sb.toString();
    }

    /** Parti cambiate tra la prima lettura e questa (pezzi separati da « · »). */
    static String changes(String a, String b) {
        String[] x = a.split(" · "), y = b.split(" · ");
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < Math.min(x.length, y.length); k++) {
            if (x[k].equals(y[k])) continue;
            int eq = y[k].indexOf(" = ");
            sb.append(sb.length() == 0 ? "" : "; ").append(eq > 0 ? y[k].substring(0, eq) : y[k]);
        }
        return sb.length() == 0 ? "nessun cambiamento dalla prima lettura" : "cambiato dalla prima lettura: " + sb;
    }
}
