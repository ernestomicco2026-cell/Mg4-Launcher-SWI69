// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 1.0.5 (studio dei dati 4G): protezione dei log, segnale, contatori di rete. Senza Android. Stampa «TUTTE OK». */
public final class StudyCheck {
    private static int fails;

    private static void eq(String what, Object got, Object want) {
        boolean ok = got == null ? want == null : got.equals(want);
        System.out.println((ok ? "OK   " : "ERRORE ") + what + (ok ? "" : " → " + got + " invece di " + want));
        if (!ok) fails++;
    }

    private static Map<String, long[]> net(Object... v) {
        Map<String, long[]> m = new LinkedHashMap<>();
        for (int i = 0; i < v.length; i += 3) m.put((String) v[i], new long[]{((Number) v[i + 1]).longValue(), ((Number) v[i + 2]).longValue()});
        return m;
    }

    private static String b(Map<String, long[]> m, String k) {
        long[] v = m == null ? null : m.get(k);
        return v == null ? "-" : v[0] + "/" + v[1];
    }

    /** Righe vere dei log delle auto (fine dicembre 2026, 01/01/2027): devono restare identiche. */
    private static final String[] REAL = {
            "aggiornamento.stato = ultimo controllo 01/01 10:47 · installata 1.0.2 · trovata 1.0.3 · minima - · esito: nuova versione, avviso mostrato",
            "aggiornamenti.rete = dati · animazione di ricarica \"Piccadilly Blue\" · 963 kB · chiesto all'utente",
            "animControllo.black-pearl-nero16.tentativo = 1798814839474",
            "aa.avvio = CarPlay al collegamento: tutto schermo (riquadro mappe del launcher non scelto)",
            "voceNavPrima = 6",
            "pannello MG: SystemUI R45 SignalController → ITboxService (servizio 16) · isServiceReady sì · isConnected sì · getCSQ 23 · getWANStatus 4 (4G) · DATA_SWITCH_CONFIG 1",
            "strati: AppWindowToken{9ea71e7 token=Token{e74a3a6 ActivityRecord{9ab9901 u0 .ProjectionActivity t12}}}",
            "01-01 11:49:05.659 F/DEBUG   (11968):     #09 pc 000000000008309c  /system/lib64/libc.so (__pthread_start(void*)+36)",
            "native: #02 pc 000000000001408c  /system/lib64/libutils.so (android::Looper::pollOnce(int, int*, int*, void**)+60)",
            "12-31 10:20:06.053 F/DEBUG   ( 4673):     x24 0000007262399910  x25 000000726239976e  x26 0000007262399bde  x27 0000007265261280",
            "12-31 11:09:05.742 F/DEBUG   ( 5067):     x28 000000725013209e  x29 000000724fadada0",
            "12-31 18:27:25.423 F/libc    ( 3633): FORTIFY: vsnprintf: size 18446744073709551614 > SSIZE_MAX",
            "01-01 00:21:42.839 I/OpenGLRenderer( 3397): Davey! duration=1197ms; Flags=0, IntendedVsync=32831908911, Vsync=33915242201, OldestInputEvent=9223372036854775807, NewestInputEvent=0",
            "01-01 10:00:00.000 E/AndroidRuntime( 3200): java.lang.RuntimeException: Unable to create service com.saicmotor.service.systemsettings.SettingsService: java.lang.SecurityException: App not allowed to read or update stored WiFi Ap config (uid = 1000)",
            "aggiornamento.stato = ultimo controllo 01/01 20:23 · installata 1.0.3 · trovata 1.0.3 · minima - · esito: già aggiornato",
            "aggiornamenti.rete = dati · radyo logoları (Türkiye) · 786 kB · chiesto all'utente",
            "controllo.riquadroMappe = ✓ carplay · parte utile 1920×640 · mappa 1144×381 · scala 0,596 · striscia 135 px · bande 0 · taglio 0",
            "aggiornamenti.controllo = ultima 1.0.3",
            "aggiornamenti.rete = dati · logos des radios (France) · 3,2 MB · launcher non davanti: aspetto il Wi-Fi (si chiede alla prossima occasione)",
            "animControllo.arctic-white = 1798806199405",
    };

    /** Righe con codici FINTI: {riga, come deve uscire}. */
    private static final String[][] FAKE = {
            {"saic: avnid=AVN000FINTO1 pronto", "saic: avnid=<nascosto> pronto"},
            {"avn_id : 0001-FINTO, stato 3", "avn_id : <nascosto>, stato 3"},
            {"{\"token\":\"abc.DEF-finto\",\"code\":0}", "{\"token\":<nascosto>,\"code\":0}"},
            {"{\\\"accessToken\\\":\\\"finto123\\\",\\\"x\\\":1}", "{\\\"accessToken\\\":<nascosto>,\\\"x\\\":1}"},
            {"url?uid=77123&sign=0aFinto9&v=2", "url?uid=<nascosto>&sign=<nascosto>&v=2"},
            {"Headers: token: Bearer finto.finto.finto fine", "Headers: token: <nascosto> fine"},
            {"aesKey = [1, 2, 3, 4] ok", "aesKey = <nascosto> ok"},
            {"imsi:999990000000001;iccid=89000000000000000001", "imsi:<nascosto>;iccid=<nascosto>"},
            {"errore IMEI1=350000000000006", "errore IMEI1=<nascosto>"},
            {"VIN: LSJFINTO000000001 letto", "VIN: <nascosto> letto"},
            {"numero sciolto 999990000000001 nel testo", "numero sciolto <nascosto> nel testo"},
            {"body token%3Dfinto99&a=1", "body token%3D<nascosto>&a=1"},
    };

    private static void shield() {
        eq("20 righe vere", REAL.length, 20);
        for (String l : REAL) eq("identica: " + l.substring(0, Math.min(50, l.length())), LogShield.clean(l, null), l);
        for (String[] f : FAKE) eq("nascosta: " + f[1], LogShield.clean(f[0], null), f[1]);
        for (String w : new String[]{"assign=3", "design: nuovo", "Vincolo: marcia P", "Vincolo = nessuno", "liquid=2", "tokens 5", "vincitore: 1", "assegnato uid mancante"})
            eq("parola nostra: " + w, LogShield.clean(w, null), w);
        int[] n = {0};
        String once = LogShield.clean("token=aaa\nriga normale\nuid: 5512 sign=zz 999990000000001", n);
        eq("valori contati", n[0], 4);
        eq("riga normale rimasta", once.contains("\nriga normale\n"), true);
        eq("due passaggi = uno", LogShield.clean(once, n), once);
        eq("già nascosti non ricontati", n[0], 0);
        eq("un campo a fine testo", LogShield.clean("token=", null), "token=");
        eq("virgoletta mai chiusa: le righe dopo restano", LogShield.clean("token=\"finto\nriga buona\nsign='finto\naltra", null), "token=<nascosto>\nriga buona\nsign=<nascosto>\naltra");
        eq("vuoto", LogShield.clean("", null), "");
        eq("null", LogShield.clean(null, null), null);
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 40_000; i++) big.append("\"x");   // virgolette spaiate: niente attese infinite
        long t = System.nanoTime();
        LogShield.clean(big + " token=\"" + big, null);
        eq("testo enorme in meno di 2 s", (System.nanoTime() - t) / 1_000_000 < 2000, true);
    }

    private static void signal() {
        eq("99 = non noto", DataStudyRule.band(99), "assente");
        eq("0", DataStudyRule.band(0), "assente");
        eq("9", DataStudyRule.band(9), "debole");
        eq("10", DataStudyRule.band(10), "medio");
        eq("19", DataStudyRule.band(19), "medio");
        eq("20", DataStudyRule.band(20), "buono");
        eq("31", DataStudyRule.band(31), "buono");
        eq("-1", DataStudyRule.band(-1), "fuori scala");
        eq("4G", DataStudyRule.wan(4), "4G");
        eq("7", DataStudyRule.wan(7), "fuori scala");
        for (int c = 0; c < 100; c++) if (DataStudyRule.allowed(c) != (c == 3 || c == 4 || c == 8 || c == 9)) eq("codice " + c, "permesso", "vietato");
        eq("verifica giusta", DataStudyRule.verify(0, 0, 2).startsWith("✓ solo letture"), true);
        eq("comando vietato", DataStudyRule.verify(0, 1, 0).startsWith("✗"), true);
        eq("due tentativi", DataStudyRule.verify(2, 0, 0).startsWith("✗"), true);
    }

    private static void counters() {
        DataStudyRule.Counter c = new DataStudyRule.Counter();
        eq("prima lettura", c.add("b1", "2027-01-02", net("eth0", 1000, 100, "wlan0", 50, 5)), true);
        eq("uguale: niente da salvare", c.add("b1", "2027-01-02", net("eth0", 1000, 100, "wlan0", 50, 5)), false);
        c.add("b1", "2027-01-02", net("eth0", 1500, 120));
        eq("somma del giorno", b(c.days.get("2027-01-02"), "eth0"), "1500/120");
        c.add("b1", "2027-01-02", net("eth0", 1600, 130, "wlan0", 60, 6));
        eq("sparita e tornata con lo stesso contatore", b(c.days.get("2027-01-02"), "wlan0"), "60/6");
        c.add("b1", "2027-01-02", net("eth0", 1600, 130, "wlan0", 20, 2));
        eq("tornata da zero: si riparte senza sottrarre", b(c.days.get("2027-01-02"), "wlan0"), "80/8");
        c.add("b1", "2027-01-03", net("eth0", 1700, 140, "wlan0", 20, 2));
        eq("mezzanotte: giorno nuovo", b(c.days.get("2027-01-03"), "eth0"), "100/10");
        eq("mezzanotte: giorno vecchio fermo", b(c.days.get("2027-01-02"), "eth0"), "1600/130");
        eq("in questo avvio tutto", b(c.thisBoot, "eth0"), "1700/140");
        c.add("b2", "2027-01-03", net("eth0", 5000, 400));
        eq("avvio nuovo già più alto del vecchio", b(c.days.get("2027-01-03"), "eth0"), "5100/410");
        eq("avvio nuovo: conto dell'avvio", b(c.thisBoot, "eth0"), "5000/400");
        eq("orologio non giusto: si aspetta", c.add("b2", "", net("eth0", 6000, 500)), false);
        c.add("b2", "2027-01-03", net("eth0", 7000, 600));
        eq("orologio giusto: recuperato", b(c.days.get("2027-01-03"), "eth0"), "7100/610");
        c.add("b2", "2027-01-02", net("eth0", 7100, 610));
        eq("orologio indietro: niente di perso o doppio", b(c.days.get("2027-01-02"), "eth0"), "1700/140");
        DataStudyRule.Counter r = DataStudyRule.Counter.load(c.save());
        eq("salvato e riletto", r.save(), c.save());
        r.add("b2", "2027-01-03", net("eth0", 7150, 610));
        eq("launcher ripartito nello stesso avvio", b(r.days.get("2027-01-03"), "eth0"), "7150/610");
        eq("testo rovinato", DataStudyRule.Counter.load("B|x|y\nL|eth0|a|b\n\nG|1\nzz").save(), "B|\n");
        eq("nullo", DataStudyRule.Counter.load(null).save(), "B|\n");
        for (int i = 10; i < 60; i++) r.add("b2", "2028-01-" + i, net("eth0", 7150 + i, 610));
        eq("ultimi 40 giorni", r.days.size(), 40);
        eq("valori negativi saltati", b(one(net("eth0", -1, 5)).thisBoot, "eth0"), "-");
        eq("testo", DataStudyRule.Counter.text(net("wlan0", 400_000, 0, "eth0", 12_600_000, 1_000_000)), "eth0 13 MB ricevuti e 1 inviati, wlan0 0 MB ricevuti e 0 inviati");
        eq("niente", DataStudyRule.Counter.text(null), "niente");
        eq("MAC nel nome", DataStudyRule.ifName("enx0011aabbccdd"), "enx…");
        Map<String, long[]> p = DataStudyRule.procNetDev(Arrays.asList("Inter-|   Receive  |  Transmit", " face |bytes packets",
                "    lo: 99 1 0 0 0 0 0 0 99 1 0 0 0 0 0 0", "  eth0:123456 10 0 0 0 0 0 0 789 3 0 0 0 0 0 0", " rotta: x 1", "wlan0: 5 1 0 0 0 0 0 0 7 1 0 0 0 0 0 0"));
        eq("/proc/net/dev", p.size() + " " + b(p, "eth0") + " " + b(p, "wlan0"), "2 123456/789 5/7");
        eq("nessuna riga", DataStudyRule.procNetDev(Collections.<String>emptyList()).size(), 0);
    }

    private static DataStudyRule.Counter one(Map<String, long[]> m) {
        DataStudyRule.Counter c = new DataStudyRule.Counter();
        c.add("b", "2027-01-02", m);
        return c;
    }

    public static void main(String[] a) {
        shield();
        signal();
        counters();
        System.out.println(fails == 0 ? "TUTTE OK" : fails + " ERRORI");
        if (fails > 0) System.exit(1);
    }
}
