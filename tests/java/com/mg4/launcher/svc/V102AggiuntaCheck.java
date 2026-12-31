// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.2 aggiunta: regole senza Android dei punti C, F, G, H, I, M, P. */
public final class V102AggiuntaCheck {
    private static int ko;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "OK  " : "KO  ") + what + (ok ? "" : " · avuto " + got + ", atteso " + want));
        if (!ok) ko++;
    }

    public static void main(String[] a) {
        // C: giro della direzione dell'aria
        eq("C giro: viso → viso+piedi", AirCycle.next(0, true), 1);
        eq("C giro: parabrezza+piedi → solo parabrezza (4, come MG4 Clima)", AirCycle.next(3, true), 4);
        eq("C giro: solo parabrezza → viso", AirCycle.next(4, true), 0);
        eq("C 4 rifiutato dall'auto: parabrezza+piedi → viso", AirCycle.next(3, false), 0);
        eq("C da 5 (scelto da altri) → viso", AirCycle.next(5, true), 0);

        // F: solo preferite
        eq("F avanti tra 3: 0 → 1", FavCycle.next(3, 0, true), 1);
        eq("F avanti alla fine ricomincia: 2 → 0", FavCycle.next(3, 2, true), 0);
        eq("F indietro dall'inizio: 0 → 2", FavCycle.next(3, 0, false), 2);
        eq("F stazione non tra le preferite → la prima", FavCycle.next(3, -1, false), 0);
        eq("F senza preferite → come prima (-1)", FavCycle.next(0, -1, true), -1);
        eq("F stessa FM per frequenza", FavCycle.same(false, 102500, 0, "", false, 102500, 0, "x"), true);
        eq("F DAB per SId", FavCycle.same(true, 0, 0x5201, "a", true, 0, 0x5201, "b"), true);
        eq("F DAB senza SId per nome", FavCycle.same(true, 0, 0, "Radio Deejay", true, 0, 0, "radio deejay"), true);
        eq("F FM e DAB diverse", FavCycle.same(false, 102500, 0, "", true, 0, 1, ""), false);

        // G: officina comune
        long now = 1_800_000_000_000L;
        eq("G chiave vuota = nessuna", OfficinaRule.active("", now), false);
        eq("G chiave 0 = nessuna", OfficinaRule.active("0", now), false);
        eq("G testo = nessuna", OfficinaRule.active("domani", now), false);
        eq("G già passata = nessuna", OfficinaRule.active(String.valueOf(now - 1), now), false);
        eq("G nel futuro = attiva", OfficinaRule.active(" " + (now + 3600_000) + " ", now), true);
        eq("G (1.0.3: solo la comune) vecchia attiva e più lontana → si scrive", OfficinaRule.migrateTo(2000, 1000, 500), 2000L);

        // H: R all'avvio confermata solo con due letture a 500 ms o la telecamera
        RetroLogic r = new RetroLogic();
        r.startupWindow(0);
        r.gear(RetroLogic.REVERSE, 100);
        eq("H prima R all'avvio: non ancora R", r.reverse(), false);
        eq("H prima R all'avvio: in attesa di conferma", r.pendingStartReverse(), true);
        r.gear(4, 400);
        eq("H poi D: R scartata", r.reverse() || r.pendingStartReverse(), false);
        eq("H esito scartata nel log", r.startNote.startsWith("scartata"), true);
        RetroLogic r2 = new RetroLogic();
        r2.startupWindow(0);
        r2.gear(RetroLogic.REVERSE, 100);
        r2.gear(RetroLogic.REVERSE, 300);
        eq("H seconda lettura a 200 ms: ancora non confermata", r2.reverse(), false);
        r2.gear(RetroLogic.REVERSE, 700);
        eq("H seconda lettura a 600 ms: R confermata", r2.reverse(), true);
        RetroLogic r3 = new RetroLogic();
        r3.startupWindow(0);
        r3.gear(RetroLogic.REVERSE, 100);
        r3.top("com.saicmotor.camera", true, false, false, 200);
        eq("H telecamera davanti conferma la R", r3.reverse(), true);
        RetroLogic r4 = new RetroLogic();
        r4.startupWindow(0);
        r4.gear(4, 100);
        r4.gear(RetroLogic.REVERSE, 20_000);
        eq("H dopo la finestra di avvio la R vale subito", r4.reverse(), true);
        eq("H R non riletta da 4 s: vecchia", r4.staleReverse(24_100, 3000), true);
        eq("H Home con R e telecamera visibile: la telecamera resta", RetroLogic.homeDecision(true, true) != null, true);
        eq("H Home con R ma nessuna telecamera: launcher davanti", RetroLogic.homeDecision(true, false), null);
        eq("H Home in D: launcher davanti", RetroLogic.homeDecision(false, true), null);

        // I: temperature gomme
        eq("I valore nuovo", TyreTempRule.show(31f, 28f, 0, 1000), 31f);
        eq("I non valido: ultimo valido entro 10 min", TyreTempRule.show(Float.NaN, 28f, 0, 9 * 60_000), 28f);
        eq("I ultimo valido più vecchio di 10 min: niente", Float.isNaN(TyreTempRule.show(Float.NaN, 28f, 0, 11 * 60_000)), true);
        eq("I stato", TyreTempRule.stateText(TyreTempRule.state(false, true)), "ultimo valido");

        // M: rianimazione dell'app nel riquadro
        eq("M immagine ferma 25 s a 50 km/h: rianima", FrozenRule.revive(30_000, 5_000, -1, 50f), true);
        eq("M ferma 25 s ma auto ferma: no", FrozenRule.revive(30_000, 5_000, -1, 0f), false);
        eq("M ferma 15 s: no", FrozenRule.revive(20_000, 5_000, -1, 50f), false);
        eq("M rianimata 10 s fa: aspetta", FrozenRule.revive(40_000, 5_000, 30_000, 50f), false);

        // P: home della prima configurazione rimasta attiva
        eq("P provision con configurazione finita: si spegne", HomeRule.fixProvision("com.android.provision", 1, 1, true, true), true);
        eq("P configurazione non finita: mai", HomeRule.fixProvision("com.android.provision", 0, 1, true, true), false);
        eq("P senza home di riserva: mai", HomeRule.fixProvision("com.android.provision", 1, 1, false, true), false);
        eq("P home non nostra attiva (officina): mai", HomeRule.fixProvision("com.android.provision", 1, 1, true, false), false);
        eq("P home MG: niente", HomeRule.fixProvision("com.saicmotor.launcher", 1, 1, true, true), false);

        // Allineamento, punto 1: chiave = servizio + codice
        java.util.Map<Long, Integer> holds = new java.util.HashMap<>();
        int VS = 8, HVAC = 7;   // BIND_VS e BIND_HVAC della SWI69
        holds.put(HoldKey.of(VS, 77), 1);      // cartelli (come nella SWI68, codice 77)
        holds.put(HoldKey.of(HVAC, 77), 3);    // sedile del guidatore, stesso codice in un altro servizio
        eq("1 cartelli e sedile con lo stesso codice non si mescolano", holds.get(HoldKey.of(VS, 77)), 1);
        eq("1 il sedile tiene il suo livello", holds.get(HoldKey.of(HVAC, 77)), 3);
        eq("1 53 abbaglianti ≠ 53 potenza del clima", HoldKey.of(VS, 53) != HoldKey.of(HVAC, 53), true);
        eq("1 chiavi interne e batteria separate", HoldKey.of(-1, 90502) != HoldKey.of(-2, 90502), true);
        holds.remove(HoldKey.of(VS, 77));
        eq("1 togliere i cartelli non tocca il sedile", holds.get(HoldKey.of(HVAC, 77)), 3);

        // Allineamento, punto 3: luce di stop (regola della SWI68)
        eq("3 recupero 2,5 kW: accesa", com.mg4.launcher.ui.BrakeRule.next(true, false, -2.5f), true);
        eq("3 recupero 1,5 kW da spenta: resta spenta", com.mg4.launcher.ui.BrakeRule.next(true, false, -1.5f), false);
        eq("3 recupero 1,5 kW da accesa: resta accesa (niente lampeggio)", com.mg4.launcher.ui.BrakeRule.next(true, true, -1.5f), true);
        eq("3 sopra −1 kW: spenta", com.mg4.launcher.ui.BrakeRule.next(true, true, -0.8f), false);
        eq("3 interruttore delle luci della figura spento: mai", com.mg4.launcher.ui.BrakeRule.next(false, false, -10f), false);
        eq("3 consumo non letto: spenta", com.mg4.launcher.ui.BrakeRule.next(true, true, Float.NaN), false);

        System.out.println(ko == 0 ? "TUTTE OK" : ko + " KO");
        System.exit(ko == 0 ? 0 : 1);
    }
}
