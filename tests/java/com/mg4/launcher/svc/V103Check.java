// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.3: regole senza Android dei punti 1-8 (levetta, loghi, MG4 Radio, officina e tema, grafico, barra, clima). */
public final class V103Check {
    private static int ko;

    private static void eq(String what, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        System.out.println((ok ? "OK  " : "KO  ") + what + (ok ? "" : " · avuto " + got + ", atteso " + want));
        if (!ok) ko++;
    }

    public static void main(String[] a) {
        // 1. levetta
        eq("1 300 = avanti", LeverRoute.kind(300, -1, -1), LeverRoute.NEXT);
        eq("1 299 = indietro", LeverRoute.kind(299, -1, -1), LeverRoute.PREV);
        eq("1 301 = pressione", LeverRoute.kind(301, -1, -1), LeverRoute.PLAY);
        eq("1 87/88/85/126 di Android", LeverRoute.kind(87, -1, -1) * 100 + LeverRoute.kind(88, -1, -1) * 10 + LeverRoute.kind(85, -1, -1), 123);
        eq("1 SWI69: 297 è il volume, non la levetta", LeverRoute.kind(297, -1, -1), LeverRoute.NONE);
        eq("1 codice imparato", LeverRoute.kind(286, 286, -1), LeverRoute.NEXT);
        eq("1 Home (3) mai", LeverRoute.kind(3, -1, -1), LeverRoute.NONE);
        eq("1 auto che cambia stazione entro 500 ms → niente", LeverRoute.carDid("1|A|101500", true, "1|B|94300", true), true);
        eq("1 auto che mette in pausa da sola → niente", LeverRoute.carDid("1|A", true, "1|A", false), true);
        eq("1 auto che non cambia → il launcher esegue", LeverRoute.carDid("1|A", true, "1|A", true), false);
        eq("1 chiamata → ignorato", LeverRoute.target(true, false, 1, false, true), LeverRoute.T_CALL);
        eq("1 retromarcia → ignorato", LeverRoute.target(false, true, 1, false, true), LeverRoute.T_REVERSE);
        eq("1 Android Auto → non toccare", LeverRoute.target(false, false, 6, false, true), LeverRoute.T_PROJECTION);
        eq("1 CarPlay → non toccare", LeverRoute.target(false, false, 5, false, true), LeverRoute.T_PROJECTION);
        eq("1 radio senza MG4 Radio → radio del launcher", LeverRoute.target(false, false, 1, false, true), LeverRoute.T_RADIO);
        eq("1 radio con MG4 Radio → MG4 Radio", LeverRoute.target(false, false, 1, true, true), LeverRoute.T_MG4RADIO);
        eq("1 USB → sessione", LeverRoute.target(false, false, 2, false, true), LeverRoute.T_SESSION);
        eq("1 nessuna sorgente → ignorato", LeverRoute.ignored(LeverRoute.target(false, false, 0, false, false)), true);
        eq("1 300 e 87 a 100 ms = una pressione", LeverRoute.samePress(LeverRoute.NEXT, 1100, LeverRoute.NEXT, 1000), true);
        eq("1 due pressioni a 600 ms = due", LeverRoute.samePress(LeverRoute.NEXT, 1600, LeverRoute.NEXT, 1000), false);
        eq("1 MG4 Radio: pressione in onda = pausa", LeverRoute.mg4RadioCmd(LeverRoute.PLAY, true), "pausa");
        eq("1 testo mai «—»: auto", LeverRoute.text(LeverRoute.T_RADIO, null, 230), "auto (da sola in 230 ms)");
        eq("1 testo sessione", LeverRoute.text(LeverRoute.T_SESSION, "USB 2", -1), "launcher → sessione USB 2");

        // 2. loghi
        eq("2 «radio» da solo non conta", LogoMatch.generic("radio"), true);
        eq("2 «radiofm» generico", LogoMatch.generic("radiofm"), true);
        eq("2 «teddy» non generico", LogoMatch.generic("teddy"), false);
        eq("2 RADIO UNERHÖRT non prende «radio»", LogoMatch.prefix(java.util.Arrays.asList("radio", "rtl1025"), LogoMatch.norm("RADIO UNERHÖRT"), "RADIO UNERHÖRT"), null);
        eq("2 Radio TEDDY non prende «radio»", LogoMatch.prefix(java.util.Arrays.asList("radio"), LogoMatch.norm("Radio TEDDY"), "Radio TEDDY"), null);
        eq("2 RTL 102.5 Traffic → rtl1025 (resta)", LogoMatch.prefix(java.util.Arrays.asList("radio", "rtl1025"), LogoMatch.norm("RTL 102.5 Traffic"), "RTL 102.5 Traffic"), "rtl1025");
        eq("2 «#RTL 102.5» senza #", LogoMatch.stripDab("#RTL 102.5"), "RTL 102.5");
        eq("2 «  ##Radio X» senza #", LogoMatch.stripDab("  ##Radio X"), "Radio X");
        eq("2 DAB: senza SId non si salva", DabLogoRule.decide(0, 9000, "k", 1, "k", 1, 2000), DabLogoRule.NO_SID);
        eq("2 DAB: appena sintonizzata", DabLogoRule.decide(0x5201, 1000, "k", 1, "k", 1, 2000), DabLogoRule.JUST_TUNED);
        eq("2 DAB: prima lettura", DabLogoRule.decide(0x5201, 9000, "k", 1, null, 0, -1), DabLogoRule.FIRST_READ);
        eq("2 DAB: immagine diversa (segnale debole)", DabLogoRule.decide(0x5201, 9000, "k", 2, "k", 1, 2000), DabLogoRule.DIFFERENT);
        eq("2 DAB: stessa immagine due volte → salva", DabLogoRule.decide(0x5201, 9000, "k", 1, "k", 1, 2000), DabLogoRule.SAVE);
        eq("2 DAB: stazione cambiata fra le letture", DabLogoRule.decide(0x5201, 9000, "k2", 1, "k", 1, 2000), DabLogoRule.FIRST_READ);
        eq("2 orologio al 01/01/2020 non è giusto", CheckGate.clockOk(1577836800000L), false);
        eq("2 orologio al 28/12/2026 giusto", CheckGate.clockOk(1798416000000L), true);
        eq("2 non pronto dopo 30 s → aspetta", CheckGate.state(false, 30_000), CheckGate.WAIT);
        eq("2 non pronto dopo 2 min → non controllato", CheckGate.state(false, 120_000), CheckGate.GIVE_UP);
        eq("2 pronto → scrive", CheckGate.state(true, 5_000), CheckGate.READY);

        // 3. MG4 Radio
        eq("3 meta-data 1", RadioLinkRule.version("1"), 1);
        eq("3 meta-data 1.0", RadioLinkRule.version("1.0"), 1);
        eq("3 meta-data assente", RadioLinkRule.version(null), 0);
        eq("3 meta-data strano", RadioLinkRule.version("sì"), 0);
        eq("3 rilettura: radio visibile e 30 s passati", RadioLinkRule.reread(true, false, true, 31_000), true);
        eq("3 rilettura: radio NON visibile (altra app davanti) → niente", RadioLinkRule.reread(true, false, false, 31_000), false);
        eq("3 rilettura: letta da poco → niente", RadioLinkRule.reread(true, false, true, 5_000), false);
        eq("3 rilettura: provider che non risponde → niente", RadioLinkRule.reread(true, true, true, 31_000), false);
        eq("3 MG4 Radio assente → niente", RadioLinkRule.reread(false, false, true, 31_000), false);
        eq("3 banda FM", RadioLinkRule.band("FM", 1, 2), 1);
        eq("3 banda DAB", RadioLinkRule.band("dab", 1, 2), 2);
        eq("3 nessuna stazione", RadioLinkRule.band("", 1, 2), -1);

        // 4. officina comune e tema
        eq("4 chiave vuota = spenta", OfficinaRule.active("", 1000), false);
        eq("4 chiave 0 = spenta", OfficinaRule.active("0", 1000), false);
        eq("4 chiave testo = spenta", OfficinaRule.active("domani", 1000), false);
        eq("4 chiave passata = spenta", OfficinaRule.active("900", 1000), false);
        eq("4 chiave futura = accesa", OfficinaRule.active("2000", 1000), true);
        eq("4 passaggio: vecchia più lontana → scritta", OfficinaRule.migrateTo(5000, 3000, 1000), 5000L);
        eq("4 passaggio: comune più lontana → resta quella", OfficinaRule.migrateTo(2000, 3000, 1000), 0L);
        eq("4 passaggio: vecchia già scaduta → niente", OfficinaRule.migrateTo(900, 0, 1000), 0L);
        eq("4 tema: home nostra, giorno", TemaRule.value(true, true, true, false), "giorno");
        eq("4 tema: notte", TemaRule.value(true, false, true, false), "notte");
        eq("4 tema: officina → «»", TemaRule.value(true, true, true, true), "");
        eq("4 tema: home MG → «»", TemaRule.value(true, false, false, false), "");

        // 5B. grafico dei consumi
        ConsumptionMath m = new ConsumptionMath();
        for (int i = 0; i < 4; i++) m.sample(15f, 100f);   // 15 kW a 100 km/h = 15 kWh/100 km
        eq("5B due punti dopo 4 s", m.count(), 2);
        eq("5B consumo 15 kWh/100 km", Math.round(m.value(0)), 15);
        for (int i = 0; i < 2; i++) m.sample(-20f, 50f);   // recupero: −40 kWh/100 km
        eq("5B recupero sotto lo zero", m.value(2) < 0, true);
        eq("5B scala fissa: −40 resta sul bordo basso", ConsumptionMath.y01(-40f), 1f);
        eq("5B scala fissa: 30 in alto", ConsumptionMath.y01(30f), 0f);
        eq("5B zero a 3/4", ConsumptionMath.y01(0f), 0.75f);
        ConsumptionMath still = new ConsumptionMath();
        still.sample(2f, 0f);
        still.sample(2f, 0f);
        eq("5B da fermo nessun valore", Float.isNaN(still.value(0)), true);
        m.reset();
        eq("5B nuova accensione: da zero", m.count(), 0);
        eq("5B media senza distanza = —", Float.isNaN(m.average()), true);

        // 7. barra
        eq("7 Sempre → musica nella barra", BarMusicRule.hideBarMusic(true, true, true), false);
        eq("7 Solo se non nella home, musica nella home → via", BarMusicRule.hideBarMusic(false, true, true), true);
        eq("7 Solo se non nella home, home sulla mappa → resta", BarMusicRule.hideBarMusic(false, true, false), false);

        // 8. tocchi vicini
        TouchGuard g = new TouchGuard();
        eq("8 primo tocco sul sedile passeggero", g.accept("sedile destro", 1000), true);
        eq("8 tocco veloce ripetuto sullo stesso tasto passa", g.accept("sedile destro", 1200), true);
        eq("8 tocco sul volante entro 400 ms → ignorato", g.accept("volante", 1400), false);
        eq("8 tocco sul volante dopo 400 ms → passa", g.accept("volante", 1700), true);

        // aggiunta: avvio prima dello sblocco (non ripetere il crash della SWI68 2.0.2)
        // servizio connesso → osservatore scatta → sblocco: zero accessi alle preferenze prima, passaggio e controllo una volta dopo
        LockedBoot b = new LockedBoot();
        int prefsBefore = 0, full = 0;
        int r = b.connected(false, 1000);
        if (r != LockedBoot.KEY_ONLY) prefsBefore++;
        r = b.observer(false);
        if (r != LockedBoot.KEY_ONLY) prefsBefore++;
        r = b.observer(false);
        if (r != LockedBoot.KEY_ONLY) prefsBefore++;
        eq("avvio bloccato: zero accessi alle preferenze prima dello sblocco", prefsBefore, 0);
        if (b.unlocked(13500)) full++;
        if (b.unlocked(14000)) full++;   // sblocco visto due volte (servizio + MainActivity)
        if (b.observer(true) == LockedBoot.FULL) full++;
        eq("avvio bloccato: passaggio e primo controllo una volta sola", full, 1);
        eq("avvio bloccato: dopo lo sblocco l'osservatore fa solo il controllo", b.observer(true), LockedBoot.CHECK);
        eq("avvio bloccato: accessi rimandati contati", b.deferredCount(), 3);
        eq("avvio bloccato: sblocco dopo 12.5 s nel testo", b.text().contains("12.5 s"), true);
        LockedBoot u = new LockedBoot();
        eq("avvio a utente sbloccato: controllo subito", u.connected(true, 0), LockedBoot.FULL);
        eq("avvio a utente sbloccato: niente doppio allo sblocco", u.unlocked(10), false);
        LockedBoot o = new LockedBoot();
        o.connected(false, 0);
        eq("osservatore scattato dopo lo sblocco ma prima dello start: controllo completo", o.observer(true), LockedBoot.FULL);
        eq("…e lo start non lo rifà", o.unlocked(50), false);

        // aggiunta: crash recenti divisi per l'ultimo aggiornamento
        java.util.List<String> tx = java.util.Arrays.asList("12-29 10:00:00.000 E/AndroidRuntime( 100): FATAL EXCEPTION: main",
                "12-29 10:00:00.001 E/AndroidRuntime( 100): java.lang.IllegalStateException",
                "01-01 00:00:05.000 F/libc ( 200): Fatal signal 11", "12-30 11:00:00.000 E/AndroidRuntime( 300): FATAL EXCEPTION: main");
        java.util.List<Long> at = java.util.Arrays.asList(1000L, 1000L, -1L, 3000L);
        java.util.List<CrashSplit.Block> bs = CrashSplit.blocks(tx, at);
        eq("crash: tre arresti", bs.size(), 3);
        eq("crash: il primo è di prima dell'aggiornamento", CrashSplit.beforeUpdate(bs.get(0), 2000), true);
        eq("crash: ora non affidabile non è «prima»", CrashSplit.beforeUpdate(bs.get(1), 2000), false);
        String f = CrashSplit.format(bs, 2000, "1.0.3");
        eq("crash: quelli di prima in fondo con il conteggio", f.indexOf("1 arresto di prima dell'aggiornamento a 1.0.3") > f.indexOf("300"), true);
        eq("crash: ora non affidabile scritta", f.contains("ora non affidabile"), true);

        System.out.println(ko == 0 ? "TUTTE OK" : ko + " KO");
        System.exit(ko == 0 ? 0 : 1);
    }
}
