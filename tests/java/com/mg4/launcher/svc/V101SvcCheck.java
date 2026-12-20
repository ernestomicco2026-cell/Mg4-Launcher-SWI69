// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import java.util.TimeZone;

/** 1.0.1: conto di controllo.retroAvvio per versione (RetroCount) e confronto delle stazioni (StationSame). */
public final class V101SvcCheck {
    private static int errors;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": " + got + " invece di " + want));
    }

    private static void has(String what, String got, String part) {
        boolean ok = got.contains(part);
        if (!ok) errors++;
        System.out.println((ok ? "ok   " : "NO   ") + what + (ok ? "" : ": «" + got + "» senza «" + part + "»"));
    }

    public static void main(String[] a) {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        long now = 1_766_000_000_000L, h = 3600_000L;
        Object[] r = RetroCount.check("", now, "1.0.1", utc);
        eq("niente salvato: ✓", r[0], true);
        String old = (now - 2 * h) + "|rvc\n" + (now - 3 * h) + "|avm|1.0.0";
        r = RetroCount.check(old, now, "1.0.1", utc);
        eq("solo righe di versioni precedenti: ✓", r[0], true);
        has("scritte a parte come «prima di»", (String) r[1], "prima di 1.0.1: 2 volte");
        String mixed = old + "\n" + RetroCount.line(now - h, "rvc", "1.0.1");
        r = RetroCount.check(mixed, now, "1.0.1", utc);
        eq("una con la versione installata: ✗", r[0], false);
        has("conta solo quella", (String) r[1], "1 volta sopra una telecamera in retromarcia con la 1.0.1");
        has("le altre a parte", (String) r[1], "prima di 1.0.1: 2 volte");
        r = RetroCount.check(RetroCount.line(now - 8 * 24 * h, "rvc", "1.0.1"), now, "1.0.1", utc);
        eq("più vecchia di una settimana: non conta", r[0], true);
        eq("riga salvata", RetroCount.line(5, "rvc", "1.0.1"), "5|rvc|1.0.1");

        String fmNum = StationSame.id(StationSame.FM, 87600, 0, ""), fmName = StationSame.id(StationSame.FM, 87600, 0, "Easy Rock");
        eq("FM: stesso nome stessa frequenza", StationSame.compare(fmName, fmName), 0);
        eq("FM: arriva il nome RDS sulla stessa frequenza = aggiornamento", StationSame.compare(fmNum, fmName), 1);
        eq("FM: nome RDS diverso, stessa frequenza = aggiornamento", StationSame.compare(fmName, StationSame.id(1, 87600, 0, "EASYROCK")), 1);
        eq("FM: frequenza diversa = cambio", StationSame.changed(fmName, StationSame.id(1, 101500, 0, "Easy Rock")), true);
        eq("banda diversa = cambio", StationSame.changed(fmName, StationSame.id(StationSame.DAB, 0, 0xC2A1, "Easy Rock")), true);
        String dab = StationSame.id(StationSame.DAB, 0, 0xC2A1, "Radio 2");
        eq("DAB: SId arrivato dopo, stesso nome = aggiornamento", StationSame.compare(StationSame.id(4, 0, 0, "Radio 2"), dab), 1);
        eq("DAB: SId aggiornato, stesso nome = aggiornamento", StationSame.compare(StationSame.id(4, 0, 0xC2A2, "Radio 2"), dab), 1);
        eq("DAB: stesso SId, nome cambiato = aggiornamento", StationSame.compare(StationSame.id(4, 0, 0xC2A1, "R2 Pop"), dab), 1);
        eq("DAB: servizio diverso = cambio", StationSame.changed(StationSame.id(4, 0, 0xC2B0, "Radio 3"), dab), true);
        eq("DAB: SId sconosciuto e nome diverso = cambio", StationSame.changed(StationSame.id(4, 0, 0, "Radio 3"), dab), true);
        if (errors == 0) System.out.println("TUTTE OK");
        System.exit(errors == 0 ? 0 : 1);
    }
}
