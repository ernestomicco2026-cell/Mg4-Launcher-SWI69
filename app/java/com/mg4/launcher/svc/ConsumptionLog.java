// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.Looper;

/**
 * 1.0.3 (punto 5B, dalla PR #86 di rocchellid): raccolta dei consumi per il grafico. Gira SOLO col grafico acceso e
 * la home davanti: accende la lettura continua della potenza (VehicleClient.keepPower) e prende un campione al secondo;
 * si ferma quando il grafico si spegne, l'auto si spegne (READY tolto) o davanti c'è un'altra app (correzione della
 * regia). A ogni accensione riparte da zero. Log consumi.grafico.
 */
public final class ConsumptionLog {
    private ConsumptionLog() {}

    public static final ConsumptionMath DATA = new ConsumptionMath();
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static boolean running;
    private static String where = "";
    private static int wasReady = -1;
    private static long lastLog;
    private static boolean visible = true;
    /** 1.0.4 (punto 2): prima parte di verifica.grafico (dove è disegnato), scritta dal grafico. */
    public static volatile String drawn = "grafico non ancora disegnato";
    private static int lastEmpty = -1;
    private static long lastVerify;

    /** verifica.grafico: ✗ se c'è anche un solo punto vuoto sopra i 3 km/h con potenza e velocità lette. */
    public static void verify() {
        int empty = DATA.emptyMoving(), bad = DATA.emptyAbove3();
        Diag.put("verifica.grafico", (bad > 0 ? "✗ " : "✓ ") + drawn + " · punti vuoti in marcia " + empty
                + " (sopra i 3 km/h " + bad + ", sotto circa 1,8 km/h sono normali) · soglia di un punto 0,001 km");
    }

    /** Ultimo campione (per il consumo di adesso nella scheda «Consumi»). */
    public static volatile float nowKw = Float.NaN, nowKmh = Float.NaN;

    /** Home davanti (true) o un'altra app davanti / home non visibile (false): senza home niente letture. */
    public static void setVisible(boolean v) {
        if (visible == v) return;
        visible = v;
        if (!running) return;
        VehicleClient vc = SelfCheck.vehicle();
        if (vc != null) vc.keepPower(v && vc.last().ready == 1);
        Diag.put("consumi.grafico", where + " · " + (v ? "home davanti: lettura ripresa" : "un'altra app davanti: lettura ferma"));
    }

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            H.postDelayed(this, 1000);
            VehicleClient v = SelfCheck.vehicle();
            if (v == null) return;
            VehicleClient.State s = v.last();
            int ready = s.ready;
            if (ready == 1 && wasReady == 0) {   // nuova accensione: si riparte da zero
                DATA.reset();
                Diag.put("consumi.grafico", where + " · nuova accensione: grafico ripartito da zero");
            }
            if (ready != wasReady && ready >= 0) {
                wasReady = ready;
                v.keepPower(ready == 1 && visible);   // auto spenta: niente lettura continua
            }
            if (ready != 1 || !visible) return;
            float kw = v.powerNow(), kmh = s.speedKmh;
            nowKw = kw;
            nowKmh = kmh;
            DATA.sample(kw, kmh);
            long now = System.currentTimeMillis();
            int empty = DATA.emptyMoving();
            if (empty != lastEmpty && now - lastVerify > 60_000L) {   // al più una riga al minuto, solo se cambia
                lastEmpty = empty;
                lastVerify = now;
                verify();
            }
            if (now - lastLog > 10 * 60_000L) {
                lastLog = now;
                Diag.put("consumi.grafico", where + " · fonte potenza BMS (corrente × tensione) " + (Float.isNaN(kw) ? "non letta" : "ok")
                        + " / velocità " + (Float.isNaN(kmh) ? "non letta" : "ok") + " · punti " + DATA.count());
            }
        }
    };

    /** Grafico acceso nella posizione data («riquadro dell'auto» / «pannello media»): parte la raccolta. */
    public static void start(String position) {
        where = position;
        if (running) return;
        running = true;
        wasReady = -1;
        VehicleClient v = SelfCheck.vehicle();
        if (v != null && v.last().ready != 0 && visible) v.keepPower(true);
        H.post(TICK);
        Diag.put("consumi.grafico", position + " · raccolta accesa (lettura continua della potenza)");
    }

    /** Grafico spento: si ferma la lettura continua; il launcher legge come prima. */
    public static void stop() {
        if (!running) return;
        running = false;
        H.removeCallbacks(TICK);
        VehicleClient v = SelfCheck.vehicle();
        if (v != null) v.keepPower(false);
        Diag.put("consumi.grafico", "spento · lettura continua della potenza ferma");
    }

    public static boolean running() {
        return running;
    }
}
