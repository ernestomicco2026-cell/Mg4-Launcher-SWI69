// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * 0.6.9 (come SWI68 1.3.8, adattato al firmware SWI69 R45): marcia e ricarica wireless lette anche con il launcher in
 * secondo piano, per la rete di sicurezza della retromarcia, l'icona della ricarica wireless e lo studio della SystemUI.
 * Solo letture: nessun comando all'auto.
 * <p>
 * Differenza dalla SWI68: sulla SWI69 non ci sono i servizi «vehiclesettings» della SWI68 con gli avvisi (addListener).
 * Si legge come fa già il launcher quando è visibile, solo più spesso e in un thread suo:
 * <ul>
 *   <li>marcia: ICarStateService.getGearState (CarAdapterService, sottoservizio 11, codice 5; 1 P, 2 R, 3 N), solo con
 *   isServiceReady (3) vero, una lettura ogni 1 s (il ripiego della SWI68 è lo stesso);</li>
 *   <li>ricarica wireless: proprietà CarService 0x2140f445 (CarBMSManager.ID_PHONE_WIRELESS_CHAEGER_WORKING_STATE),
 *   una lettura ogni 10 s; presenza del caricatore da ICarConfigService.getWirelessChargingConfig (sottoservizio 2,
 *   codice 57) letta una volta: 1, 2, 3 = presente; 0 o -1 = assente.</li>
 * </ul>
 * Una lettura che fallisce non ferma niente: si riprova al giro dopo, senza raffiche. Riga auto.avvisi all'avvio.
 */
public final class VehicleEvents {
    static final int BIND_STATE = 11, ST_SERVICE_READY = 3, ST_GEAR = 5;
    static final String STATE_DESC = "com.saicmotor.carapi.carstate.ICarStateService";
    static final String CFG = "com.saicmotor.carapi.config.ICarConfigService";
    static final int CFG_HUB = 2, CFG_WIRELESS = 57;
    public static final int WIRELESS_STATE = 0x2140f445;
    static final long GEAR_POLL_MS = 1000, WIRELESS_POLL_MS = 10_000;
    /** Valori speciali di {@link #wirelessConfig()}. */
    public static final int CFG_UNKNOWN = Integer.MIN_VALUE;

    /** Chi vuole i cambi (tutti sul thread "mg4-auto-avvisi"). */
    public interface Listener {
        default void onGear(int gear, long at) {}

        default void onWireless(int value, long at) {}
    }

    private static final java.util.List<Listener> LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile Handler h;
    private static volatile int gear = Integer.MIN_VALUE, wireless = Integer.MIN_VALUE, config = CFG_UNKNOWN;
    private static volatile boolean gearOk, wirelessOk;
    private static volatile String wirelessWhy = "non ancora letta";
    /** Per le prove: marcia e ricarica finte (null = vere). */
    static volatile java.util.function.IntSupplier testGear, testWireless, testConfig;

    private VehicleEvents() {}

    public static void add(Listener l) {
        if (!LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void remove(Listener l) {
        LISTENERS.remove(l);
    }

    public static int gear() {
        return gear;
    }

    public static int wireless() {
        return wireless;
    }

    /** getWirelessChargingConfig (57): 1, 2, 3 = caricatore presente; 0 o -1 = assente; CFG_UNKNOWN = non letta. */
    public static int wirelessConfig() {
        return config;
    }

    /** Testo per i controlli: come arriva il dato. */
    public static String mode(String what) {
        if (h == null) return "non avviato";
        if ("ricarica".equals(what)) return wirelessOk ? "lettura ogni 10 s (proprietà 0x2140f445)" : "proprietà 0x2140f445: " + wirelessWhy;
        return gearOk ? "marcia letta ogni 1 s (servizio stato auto)" : "marcia non ancora letta (servizio stato auto)";
    }

    /** Dal servizio di accessibilità, una volta per processo. */
    public static synchronized void start() {
        if (h != null) return;
        HandlerThread t = new HandlerThread("mg4-auto-avvisi");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(GEAR_POLL, 1000);   // 0.7.3: prima lettura dopo 1 s (era 6 s): R all'accensione vista prima
        h.postDelayed(WIRELESS_POLL, 20_000);
        h.postDelayed(() -> Diag.put("auto.avvisi", "SWI69: nessun servizio con gli avvisi · " + mode("condizioni") + " · ricarica wireless: "
                + mode("ricarica") + " · caricatore: " + configText(config)), 25_000);
    }

    static String configText(int c) {
        if (c == CFG_UNKNOWN) return "configurazione non letta";
        return c >= 1 && c <= 3 ? "presente (getWirelessChargingConfig = " + c + ")" : "assente (getWirelessChargingConfig = " + c + ")";
    }

    static IBinder sub(int code) {
        VehicleClient v = SelfCheck.vehicle();
        return v == null ? null : v.subService(code);
    }

    static void readGear() {
        int g;
        java.util.function.IntSupplier tg = testGear;
        if (tg != null) g = tg.getAsInt();
        else {
            IBinder st = sub(BIND_STATE);
            if (st == null) return;
            try {
                Boolean ok = Rpc.call(st, STATE_DESC, ST_SERVICE_READY, Rpc.NONE, p -> p.readInt() != 0);
                if (ok == null || !ok) return;
                g = Rpc.callInt(st, STATE_DESC, ST_GEAR);
            } catch (Throwable e) {
                return;
            }
        }
        if (g == Integer.MIN_VALUE || g < 0 || g > 11) return;
        gearOk = true;
        gearReadAt = android.os.SystemClock.uptimeMillis();
        setGear(g);
    }

    /** 1.0.2 aggiunta H: ultima lettura riuscita della marcia (uptime, -1 = mai) e lettura subito. */
    private static volatile long gearReadAt = -1;

    public static long gearReadAt() {
        return gearReadAt;
    }

    public static void readGearNow() {
        try {
            readGear();
        } catch (Throwable ignored) {
        }
    }

    /** Anche dal VehicleClient (launcher visibile): stessa marcia, nessun doppio avviso. */
    public static void setGear(int g) {
        // 0.7.3: controllo e scrittura insieme (la chiamano due thread); gli avvisi in ordine, sotto lo stesso lucchetto
        // della regola della retromarcia (Front.LOGIC), come Front.reverse()
        synchronized (Front.LOGIC) {
            if (g == gear || g < 0) return;
            gear = g;
            long at = System.currentTimeMillis();
            for (Listener l : LISTENERS) l.onGear(g, at);
        }
    }

    static void readConfig() {
        if (config != CFG_UNKNOWN) return;
        java.util.function.IntSupplier tc = testConfig;
        if (tc != null) {
            config = tc.getAsInt();
            return;
        }
        IBinder b = sub(CFG_HUB);
        if (b == null) return;
        try {
            int v = Rpc.callInt(b, CFG, CFG_WIRELESS);
            if (v != Integer.MIN_VALUE) config = v;
        } catch (Throwable ignored) {
        }
    }

    static void readWireless() {
        readConfig();
        int w;
        java.util.function.IntSupplier tw = testWireless;
        if (tw != null) w = tw.getAsInt();
        else {
            CarProps cp = VehicleClient.carProps();
            if (cp == null || !cp.ready()) {
                wirelessWhy = "CarService non pronto";
                return;
            }
            Boolean av = cp.available(WIRELESS_STATE);
            if (Boolean.FALSE.equals(av)) {
                wirelessWhy = "proprietà assente su questa auto";
                return;
            }
            if (av == null) {
                wirelessWhy = "elenco dell'auto non ancora letto";
                return;
            }
            w = cp.getIntQuiet(WIRELESS_STATE);
        }
        if (w == Integer.MIN_VALUE) {
            wirelessWhy = "lettura non riuscita";
            return;
        }
        wirelessOk = true;
        if (w == wireless) return;
        wireless = w;
        long at = System.currentTimeMillis();
        for (Listener l : LISTENERS) l.onWireless(w, at);
    }

    private static final Runnable GEAR_POLL = new Runnable() {
        @Override
        public void run() {
            Handler hh = h;
            if (hh == null) return;
            readGear();
            hh.postDelayed(this, GEAR_POLL_MS);
        }
    };

    private static final Runnable WIRELESS_POLL = new Runnable() {
        @Override
        public void run() {
            Handler hh = h;
            if (hh == null) return;
            readWireless();
            hh.postDelayed(this, WIRELESS_POLL_MS);
        }
    };

    /** Per le prove: un giro di letture subito. */
    static void pollOnceForTest() {
        readGear();
        readWireless();
    }

    /** Per le prove. */
    static synchronized void resetForTest(Handler hh) {
        h = hh;
        gear = wireless = Integer.MIN_VALUE;
        config = CFG_UNKNOWN;
        gearOk = wirelessOk = false;
        wirelessWhy = "non ancora letta";
        LISTENERS.clear();
    }
}
