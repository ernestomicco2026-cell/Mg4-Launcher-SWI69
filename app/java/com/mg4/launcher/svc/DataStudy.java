// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 1.0.5: studio dei dati 4G dell'auto, in SOLA LETTURA e solo nei log (nessuna scheda, tasto, impostazione o avviso).
 * Parte dopo lo sblocco dell'utente (BootAccessibility.start). Prima (1.0.3) era una riga per avvio in StudyTrip.
 * <ul>
 *   <li><b>studio.dati4g</b>: T-Box con com.saicmotor.carapi.tbox.ITboxService (hub CarAdapterService, servizio 16):
 *   isServiceReady 3, isConnected 4, getCSQ 8 (segnale), getWANStatus 9 (0 nessuna rete, 1 circuit switch, 2..4 = 2G..4G).
 *   Ogni 5 minuti, solo con la home davanti e mai in retromarcia o con una telecamera davanti; una riga solo quando cambia
 *   qualcosa. Segnale a fasce; valore grezzo solo nella prima riga della giornata. Se «dati accesi» si possa leggere dalla
 *   T-Box: non previsto su questa variante (DATA_SWITCH_CONFIG è solo la copia nelle impostazioni di Android). I codici 6 e
 *   7 cambiano lo stato della T-Box: {@link #read} rifiuta tutto quello che non è nell'elenco.</li>
 *   <li><b>studio.dati4g.traffico</b> (GB del server MG) e <b>studio.dati4g.operatore</b>: nel firmware della SWI69 non c'è
 *   una strada sicura, quindi «non previsto» e nessun tentativo.</li>
 *   <li><b>studio.dati4g.schermo</b>: MB passati dallo schermo per interfaccia di rete, letti dai contatori del sistema ogni
 *   5 minuti. iSmart e le chiamate di emergenza passano dalla T-Box e da qui NON si vedono; sull'interfaccia interna può
 *   passare anche traffico tra centraline, che non consuma la SIM.</li>
 * </ul>
 * Mai indirizzi IP o MAC, nomi di reti o APN: di una rete si prende solo il nome dell'interfaccia e il tipo.
 */
public final class DataStudy {
    private DataStudy() {}

    static final int HUB_TBOX = 16;
    static final String TBOX = "com.saicmotor.carapi.tbox.ITboxService";
    static final long FIRST_MS = 30_000, STEP_MS = 60_000, EVERY_MS = 5 * 60_000L;
    /** 31/12/2026: prima di questa data l'orologio dell'auto non è ancora quello giusto (all'avvio può valere 2019). */
    static final long CLOCK_OK = 1_798_675_200_000L;
    private static final String FILE = "mg4studio", K_NET = "traffico", K_RAW = "grezzo_giorno";
    private static final String NO = "non previsto su questa variante";

    private static volatile Context app;
    private static volatile Handler h;
    private static long tboxAt = Long.MIN_VALUE, netAt = Long.MIN_VALUE;
    private static String lastLine;
    private static DataStudyRule.Counter counter;
    private static volatile int forbidden;

    /** Da BootAccessibility.start (dopo lo sblocco). */
    public static synchronized void start(Context c) {
        if (app != null || !StartGuard.unlocked(c)) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-studio-dati");
        t.start();
        h = new Handler(t.getLooper());
        h.postDelayed(LOOP, FIRST_MS);
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_SHUTDOWN);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context x, Intent i) {
                    // fine dell'avvio: l'ultima lettura dei contatori, se c'è il tempo
                    if (Intent.ACTION_SHUTDOWN.equals(i.getAction()) || SafetyPause.carOffParked()) h.post(() -> safe(true));
                }
            }, f);
        } catch (Throwable e) {
            Diag.error("studio.dati4g", "ricevitore: " + e.getClass().getSimpleName());
        }
    }

    private static final Runnable LOOP = new Runnable() {
        @Override
        public void run() {
            safe(false);
            h.postDelayed(this, STEP_MS);
        }
    };

    private static void safe(boolean end) {
        try {
            tick(SystemClock.elapsedRealtime(), end);
        } catch (Throwable e) {
            Diag.put("studio.dati4g.errore", e.getClass().getSimpleName());
        }
    }

    /** Un giro: T-Box ogni 5 minuti con la home davanti, contatori di rete ogni 5 minuti (e alla fine dell'avvio). */
    static void tick(long now, boolean end) {
        Context c = app;
        if (c == null) return;
        if (netAt == Long.MIN_VALUE) {
            Diag.put("studio.dati4g.traffico", NO);
            Diag.put("studio.dati4g.operatore", NO);
        }
        if (!end && due(tboxAt, now) && VehicleClient.homeShown && !SafetyPause.reverse() && !Front.reverse()) {
            tboxAt = now;
            tbox(c);
        }
        if (end || due(netAt, now)) {
            netAt = now;
            net(c, end);
        }
        Diag.put("verifica.studioDati", DataStudyRule.verify(0, forbidden, Diag.hiddenInLastLog()));
    }

    private static boolean due(long at, long now) {
        return at == Long.MIN_VALUE || now - at >= EVERY_MS;
    }

    /** aaaa-mm-gg, vuoto se l'orologio dell'auto non è ancora giusto. */
    private static String day() {
        long t = System.currentTimeMillis();
        return t < CLOCK_OK ? "" : new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(t));
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- studio.dati4g --------------------------------------------------------------------------------------------
    private static void tbox(Context c) {
        StringBuilder sb = new StringBuilder("T-Box (ITboxService, servizio 16): ");
        Integer csq = null;
        VehicleClient v = SelfCheck.vehicle();
        IBinder b = v == null ? null : v.subService(HUB_TBOX);
        String step = v == null ? "home del launcher non ancora pronta" : !v.hubConnected() ? "hub CarAdapterService non collegato"
                : b == null ? "servizio 16: binder nullo" : null;
        if (step == null) step = descriptor(b);
        if (step != null) sb.append("lettura ferma a: ").append(step);
        else {
            Integer ready = read(b, DataStudyRule.TB_READY), conn = read(b, DataStudyRule.TB_CONNECTED);
            sb.append("servizio pronto ").append(yes(ready)).append(" · collegata ").append(yes(conn));
            csq = read(b, DataStudyRule.TB_CSQ);
            Integer wan = read(b, DataStudyRule.TB_WAN);
            sb.append(" · segnale ").append(csq == null ? "nessuna risposta" : DataStudyRule.band(csq))
                    .append(" · rete ").append(wan == null ? "nessuna risposta" : DataStudyRule.wan(wan));
        }
        sb.append(" · dati accesi dalla T-Box: ").append(NO);
        sb.append(" · DATA_SWITCH_CONFIG ").append(sys(c, "DATA_SWITCH_CONFIG")).append(" · PRIVACY_POLICY_CONFIG ").append(sys(c, "PRIVACY_POLICY_CONFIG"));
        sb.append(" · Android: ").append(androidNet(c)).append(" · dati mobili Android ").append(NetToggles.state(c, NetToggles.DATA) < 0 ? "non disponibili (nessuna SIM vista)" : "sì")
                .append(" · hotspot ").append(SysSettings.hotspot() == 1 ? "acceso" : SysSettings.hotspot() == 0 ? "spento" : "non letto");
        String line = sb.toString();
        if (line.equals(lastLine)) return;
        lastLine = line;
        // valore grezzo solo nella prima riga della giornata
        String today = day();
        if (csq != null && !today.isEmpty() && !today.equals(prefs(c).getString(K_RAW, ""))) {
            prefs(c).edit().putString(K_RAW, today).apply();
            line += " · segnale grezzo getCSQ " + csq;
        }
        Diag.put("studio.dati4g", line);
    }

    /** null = il binder è proprio ITboxService; altrimenti dove ci si ferma (e non si chiama niente). */
    static String descriptor(IBinder b) {
        try {
            return TBOX.equals(b.getInterfaceDescriptor()) ? null : "descrittore diverso da ITboxService";
        } catch (Throwable e) {
            return "descrittore non letto (" + e.getClass().getSimpleName() + ")";
        }
    }

    /** L'unica strada verso la T-Box: codici fuori dall'elenco rifiutati e contati (verifica.studioDati ✗). */
    static Integer read(IBinder b, int code) {
        if (!DataStudyRule.allowed(code)) {
            forbidden++;
            return null;
        }
        try {
            return Rpc.callInt(b, TBOX, code);
        } catch (Throwable e) {
            return null;
        }
    }

    private static String yes(Integer x) {
        return x == null ? "nessuna risposta" : x != 0 ? "sì" : "no";
    }

    private static String sys(Context c, String key) {
        try {
            return String.valueOf(android.provider.Settings.System.getInt(c.getContentResolver(), key));
        } catch (Throwable e) {
            return "assente";
        }
    }

    private static String type(NetworkCapabilities nc) {
        return nc == null ? "tipo non letto" : nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "ethernet"
                : nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "cellulare" : "altra";
    }

    private static String androidNet(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "rete non leggibile";
            StringBuilder sb = new StringBuilder();
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc == null) continue;
                sb.append(sb.length() == 0 ? "" : ", ").append(type(nc))
                        .append(nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? " con internet" : " senza internet");
            }
            return sb.length() == 0 ? "nessuna rete" : "reti " + sb;
        } catch (Throwable e) {
            return "rete non leggibile (" + e.getClass().getSimpleName() + ")";
        }
    }

    // ---- studio.dati4g.schermo ------------------------------------------------------------------------------------
    private static String source = "";

    private static void net(Context c, boolean end) {
        Map<String, long[]> now = counters();
        String day = day();
        if (now.isEmpty()) {
            Diag.put("studio.dati4g.schermo", "contatori non leggibili · " + defaultNet(c));
            return;
        }
        if (day.isEmpty()) {
            Diag.put("studio.dati4g.schermo", "orologio dell'auto non ancora giusto: si conta appena lo è · " + defaultNet(c));
            return;
        }
        if (counter == null) counter = DataStudyRule.Counter.load(prefs(c).getString(K_NET, ""));
        if (counter.add(BlackBox.bootId(), day, now)) {
            SharedPreferences.Editor e = prefs(c).edit().putString(K_NET, counter.save());
            if (end) e.commit();   // allo spegnimento non c'è tempo per la scrittura rimandata (thread dello studio)
            else e.apply();
        }
        Diag.put("studio.dati4g.schermo", defaultNet(c) + " · in questo avvio: " + DataStudyRule.Counter.text(counter.thisBoot)
                + " · oggi: " + DataStudyRule.Counter.text(counter.days.get(day)) + " · contatori da " + source);
    }

    /** Rete predefinita di Android: solo nome dell'interfaccia e tipo. */
    private static String defaultNet(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            if (n == null) return "rete predefinita nessuna";
            LinkProperties lp = cm.getLinkProperties(n);
            return "rete predefinita " + DataStudyRule.ifName(lp == null ? null : lp.getInterfaceName()) + " (" + type(cm.getNetworkCapabilities(n)) + ")";
        } catch (Throwable e) {
            return "rete predefinita non letta (" + e.getClass().getSimpleName() + ")";
        }
    }

    /** Solo per le prove: contatori finti al posto di quelli del sistema. */
    static volatile Map<String, long[]> testCounters;

    /** /sys/class/net/…/statistics, oppure /proc/net/dev (stessi contatori), oppure il totale di TrafficStats. */
    private static Map<String, long[]> counters() {
        Map<String, long[]> t = testCounters;
        if (t != null) {
            source = "prova";
            return t;
        }
        Map<String, long[]> out = new LinkedHashMap<>();
        String[] names = new File("/sys/class/net").list();
        if (names != null) for (String n : names) {
            if (DataStudyRule.skip(n)) continue;
            long rx = number("/sys/class/net/" + n + "/statistics/rx_bytes"), tx = number("/sys/class/net/" + n + "/statistics/tx_bytes");
            if (rx >= 0 && tx >= 0) out.put(DataStudyRule.ifName(n), new long[]{rx, tx});   // mai un MAC, nemmeno in memoria
        }
        source = "/sys/class/net";
        if (!out.isEmpty()) return out;
        source = "/proc/net/dev";
        out = DataStudyRule.procNetDev(lines("/proc/net/dev"));
        if (!out.isEmpty()) return out;
        source = "TrafficStats (solo il totale)";
        long rx = android.net.TrafficStats.getTotalRxBytes(), tx = android.net.TrafficStats.getTotalTxBytes();
        if (rx >= 0 && tx >= 0) out.put("totale", new long[]{rx, tx});
        return out;
    }

    private static long number(String path) {
        List<String> l = lines(path);
        try {
            return l.isEmpty() ? -1 : Long.parseLong(l.get(0).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static List<String> lines(String path) {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"))) {
            String l;
            while ((l = r.readLine()) != null && out.size() < 200) out.add(l);
        } catch (Throwable ignored) {   // non leggibile: si prova la strada dopo
        }
        return out;
    }

    /** Solo per le prove. */
    static synchronized void reset() {
        if (h != null) h.getLooper().quit();
        app = null;
        h = null;
        tboxAt = netAt = Long.MIN_VALUE;
        lastLine = null;
        counter = null;
        forbidden = 0;
        testCounters = null;
    }

    /** Solo per le prove: contesto senza il giro automatico. */
    static void attach(Context c) {
        app = c;
    }
}
