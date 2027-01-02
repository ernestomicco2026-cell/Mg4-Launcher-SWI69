// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 1.0.5 (studio dei dati 4G): regole senza Android di {@link DataStudy}: quali codici della T-Box si possono chiamare,
 * fasce del segnale, conteggio dei byte per interfaccia di rete (giorno e avvio).
 */
public final class DataStudyRule {
    private DataStudyRule() {}

    // com.saicmotor.carapi.tbox.ITboxService, servizio 16 dell'hub (ricontrollati in CarAdapterService e SystemUI R45)
    static final int TB_READY = 3, TB_CONNECTED = 4, TB_CSQ = 8, TB_WAN = 9;
    /** Massimo di richieste al giorno al server MG (sulla SWI69 non ce n'è nessuna: la lettura non è prevista). */
    static final int MAX_TRIES = 1;

    /** Solo queste letture, tutte senza argomenti. Il 6 e il 7 cambiano lo stato della T-Box: mai. */
    static boolean allowed(int code) {
        return code == TB_READY || code == TB_CONNECTED || code == TB_CSQ || code == TB_WAN;
    }

    /** getCSQ: 0..31, 99 = non noto (scala dei modem). */
    static String band(int csq) {
        if (csq == 99 || csq == 0) return "assente";
        if (csq < 0 || csq > 31) return "fuori scala";
        return csq < 10 ? "debole" : csq < 20 ? "medio" : "buono";
    }

    static String wan(int w) {
        return w == 0 ? "nessuna rete" : w == 1 ? "circuit switch" : w >= 2 && w <= 4 ? w + "G" : "fuori scala";
    }

    /** verifica.studioDati: ✗ se i tentativi superano il massimo o se è stato richiesto un comando vietato. */
    static String verify(int tries, int forbidden, int hidden) {
        boolean ok = tries <= MAX_TRIES && forbidden == 0;
        return (ok ? "✓ solo letture" : "✗ " + (forbidden > 0 ? "comandi vietati richiesti (e fermati) " + forbidden : "troppi tentativi"))
                + " · GB dal server MG: tentativi di oggi " + tries + " su " + MAX_TRIES + " al massimo · valori nascosti nell'ultimo log " + hidden;
    }

    /** Nome da scrivere: gli adattatori USB possono avere l'indirizzo MAC nel nome (enx…, wlx…): si toglie. */
    static String ifName(String n) {
        if (n == null) return "?";
        String t = n.replaceAll("[^A-Za-z0-9_.:-]", "");
        return t.replaceAll("(?i)[0-9a-f]{12}", "…");
    }

    /** Interfacce che non portano traffico verso l'esterno. */
    static boolean skip(String n) {
        return n.isEmpty() || "lo".equals(n) || n.startsWith("dummy") || n.startsWith("sit") || n.startsWith("ip6tnl") || n.startsWith("ip_vti");
    }

    /** /proc/net/dev: nome → ricevuti, inviati (1ª e 9ª colonna). Righe non leggibili saltate. */
    static Map<String, long[]> procNetDev(List<String> lines) {
        Map<String, long[]> out = new LinkedHashMap<>();
        for (String l : lines) {
            int c = l.lastIndexOf(':');
            if (c <= 0) continue;
            String n = l.substring(0, c).trim();
            String[] p = l.substring(c + 1).trim().split("\\s+");
            if (p.length < 9 || skip(n)) continue;
            try {
                out.put(ifName(n), new long[]{Long.parseLong(p[0]), Long.parseLong(p[8])});
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    /**
     * Byte per interfaccia. I contatori del sistema partono da zero a ogni avvio (e quando un'interfaccia sparisce e torna):
     * con un avvio nuovo, o con un valore più basso del precedente, si riparte da lì senza sottrarre. Quello che passa tra
     * due letture va al giorno della seconda (al massimo 5 minuti di errore a mezzanotte).
     */
    static final class Counter {
        static final int DAYS = 40;
        String boot = "";
        final Map<String, long[]> last = new TreeMap<>(), thisBoot = new TreeMap<>();
        final TreeMap<String, Map<String, long[]>> days = new TreeMap<>();

        /** True se qualcosa è cambiato. day vuoto = orologio dell'auto non ancora giusto: non si conta, si recupera dopo. */
        boolean add(String bootNow, String day, Map<String, long[]> now) {
            if (day == null || day.isEmpty() || now.isEmpty()) return false;
            boolean changed = false;
            if (!boot.equals(bootNow)) {
                boot = bootNow;
                last.clear();
                thisBoot.clear();
                changed = true;
            }
            for (Map.Entry<String, long[]> e : now.entrySet()) {
                long[] v = e.getValue(), p = last.get(e.getKey());
                if (v[0] < 0 || v[1] < 0) continue;
                boolean fresh = p == null || v[0] < p[0] || v[1] < p[1];
                long rx = fresh ? v[0] : v[0] - p[0], tx = fresh ? v[1] : v[1] - p[1];
                if (fresh || rx > 0 || tx > 0) changed = true;
                last.put(e.getKey(), new long[]{v[0], v[1]});
                if (rx == 0 && tx == 0) continue;
                sum(thisBoot, e.getKey(), rx, tx);
                Map<String, long[]> d = days.get(day);
                if (d == null) days.put(day, d = new TreeMap<>());
                sum(d, e.getKey(), rx, tx);
            }
            while (days.size() > DAYS) days.pollFirstEntry();
            return changed;
        }

        private static void sum(Map<String, long[]> m, String k, long rx, long tx) {
            long[] o = m.get(k);
            m.put(k, o == null ? new long[]{rx, tx} : new long[]{o[0] + rx, o[1] + tx});
        }

        /** Testo da salvare: una riga per voce, campi separati da «|». */
        String save() {
            StringBuilder sb = new StringBuilder("B|").append(boot).append('\n');
            rows(sb, "L|", last);
            rows(sb, "A|", thisBoot);
            for (Map.Entry<String, Map<String, long[]>> d : days.entrySet()) rows(sb, "G|" + d.getKey() + "|", d.getValue());
            return sb.toString();
        }

        private static void rows(StringBuilder sb, String head, Map<String, long[]> m) {
            for (Map.Entry<String, long[]> e : m.entrySet())
                sb.append(head).append(e.getKey()).append('|').append(e.getValue()[0]).append('|').append(e.getValue()[1]).append('\n');
        }

        static Counter load(String s) {
            Counter c = new Counter();
            if (s == null) return c;
            for (String l : s.split("\n")) {
                String[] p = l.split("\\|", -1);
                try {
                    if (p.length == 2 && "B".equals(p[0])) c.boot = p[1];
                    else if (p.length == 4 && "L".equals(p[0])) c.last.put(p[1], new long[]{Long.parseLong(p[2]), Long.parseLong(p[3])});
                    else if (p.length == 4 && "A".equals(p[0])) c.thisBoot.put(p[1], new long[]{Long.parseLong(p[2]), Long.parseLong(p[3])});
                    else if (p.length == 5 && "G".equals(p[0])) {
                        Map<String, long[]> d = c.days.get(p[1]);
                        if (d == null) c.days.put(p[1], d = new TreeMap<>());
                        d.put(p[2], new long[]{Long.parseLong(p[3]), Long.parseLong(p[4])});
                    }
                } catch (NumberFormatException ignored) {   // riga rovinata: si salta
                }
            }
            return c;
        }

        /** «eth0 120 MB ricevuti e 8 inviati, wlan0 …»: le 6 interfacce con più traffico. */
        static String text(Map<String, long[]> m) {
            if (m == null || m.isEmpty()) return "niente";
            List<Map.Entry<String, long[]>> l = new ArrayList<>(m.entrySet());
            l.sort((a, b) -> Long.compare(b.getValue()[0] + b.getValue()[1], a.getValue()[0] + a.getValue()[1]));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < l.size() && i < 6; i++)
                sb.append(i == 0 ? "" : ", ").append(ifName(l.get(i).getKey())).append(' ').append(mb(l.get(i).getValue()[0]))
                        .append(" MB ricevuti e ").append(mb(l.get(i).getValue()[1])).append(" inviati");
            return sb.toString();
        }
    }

    /** MB da 1.000.000 di byte, arrotondati. */
    static long mb(long bytes) {
        return (bytes + 500_000) / 1_000_000;
    }
}
