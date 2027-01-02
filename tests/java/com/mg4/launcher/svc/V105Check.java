// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import com.mg4.launcher.ui.GuidaChoice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 1.0.5 (punti 1, 2, 3, 5): prove senza Android. Stampa «TUTTE OK». */
public final class V105Check {
    private static int fails;

    private static void eq(String what, Object got, Object want) {
        boolean ok = got == null ? want == null : got.equals(want);
        System.out.println((ok ? "OK   " : "ERRORE ") + what + (ok ? "" : " → " + got + " invece di " + want));
        if (!ok) fails++;
    }

    private static CrashSplit.Block[] crash(long at, String... lines) {
        List<String> t = Arrays.asList(lines);
        List<Long> a = new ArrayList<>();
        for (String ignored : lines) a.add(at);
        return CrashSplit.blocks(t, a).toArray(new CrashSplit.Block[0]);
    }

    private static CrashSplit.Block[] java(long at, String pkg) {
        return crash(at, "E/AndroidRuntime( 31): FATAL EXCEPTION: main", "E/AndroidRuntime( 31): Process: " + pkg + ", PID: 31", "E/AndroidRuntime( 31): java.lang.X");
    }

    private static String verify(CrashSplit.Block[]... bs) {
        List<CrashSplit.Block> l = new ArrayList<>();
        for (CrashSplit.Block[] b : bs) l.addAll(Arrays.asList(b));
        return CrashSplit.verify(l, 1000, "1.0.5", "com.mg4.launcher");
    }

    public static void main(String[] x) {
        // 1. controllo: preferite in giro (con l'opzione «solo preferite» accesa)
        eq("1 dalla 2 avanti: la 3", FavCycle.next(5, 1, true), 2);
        eq("1 dalla 2 indietro: la 1", FavCycle.next(5, 1, false), 0);
        eq("1 dalla 5 avanti: la 1", FavCycle.next(5, 4, true), 0);
        eq("1 dalla 1 indietro: la 5", FavCycle.next(5, 0, false), 4);
        eq("1 stazione non preferita: la prima", FavCycle.next(5, -1, true), 0);
        eq("1 nessuna preferita: elenco", FavCycle.next(0, -1, true), -1);
        eq("1 FM e DAB non si confondono", FavCycle.same(false, 98000, 0, "A", true, 98000, 5, "A"), false);
        eq("1 radio: fino a 4 s prima di ✗", LeverRoute.verifyMs(LeverRoute.T_RADIO), 4000L);
        eq("1 altre sorgenti: 1,5 s", LeverRoute.verifyMs(LeverRoute.T_SESSION), 1500L);
        eq("1 297 e 298: nessun comando", LeverRoute.kind(297, -1, -1) == LeverRoute.NONE && LeverRoute.kind(298, -1, -1) == LeverRoute.NONE, true);

        // 2. frecce sulla figura
        FigureLeverRule r = new FigureLeverRule();
        eq("2 nessuna fonte: niente", r.value(), -1);
        r.hooked(true);
        for (int v : new int[]{1, 2, 3, 0}) {
            r.offer(v, 100 + v, FigureLeverRule.AVVISO);
            if (v == 0) r.offer(v, 200, FigureLeverRule.AVVISO);
            r.nothingRead();   // in marcia, senza telecamera
            eq("2 in marcia, avviso " + v, r.value(), v);
        }
        r.offer(2, 300, FigureLeverRule.AVVISO);
        r.offer(0, 250, FigureLeverRule.LETTURA);
        eq("2 lettura più vecchia dell'avviso: vale l'avviso", r.value(), 2);
        r.offer(0, 350, FigureLeverRule.LETTURA);
        eq("2 lettura più recente: vale la lettura", r.value(), 0);
        r.offer(1, 400, FigureLeverRule.AVVISO);
        r.offer(1, 450, FigureLeverRule.LETTURA);
        eq("2 stesso valore: resta dell'avviso", r.source(), FigureLeverRule.AVVISO);
        r.hooked(false);
        eq("2 collegamento perso con la freccia accesa: spenta", r.value(), -1);
        r.offer(1, 500, FigureLeverRule.LETTURA);
        r.nothingRead();
        eq("2 senza avviso: la lettura in P non resta accesa in marcia", r.value(), -1);
        r.offer(2, 600, FigureLeverRule.TELECAMERA);
        r.nothingRead();
        eq("2 telecamera chiusa: spenta", r.value(), -1);
        r.offer(2, 700, FigureLeverRule.AVM);
        r.nothingRead();
        eq("2 AVM: resta finché l'AVM la dice", r.value(), 2);
        r.noAvm();
        eq("2 AVM sparita: spenta", r.value(), -1);
        r.offer(1, 800, FigureLeverRule.AVM);
        r.reset();
        eq("2 home non più davanti: spenta", r.value(), -1);
        r.offer(3, 5, FigureLeverRule.AVVISO);
        eq("2 al ritorno si riparte dal valore nuovo", r.value(), 3);
        eq("2 valori strani = spenta", FigureLeverRule.clean(7) + FigureLeverRule.clean(-4), 0);
        eq("2 AVM solo in marcia, in ascolto e senza avviso", FigureLeverRule.readAvm(true, false, true) && !FigureLeverRule.readAvm(true, false, false)
                && !FigureLeverRule.readAvm(true, true, true) && !FigureLeverRule.readAvm(false, false, true), true);
        eq("2 AVM ogni 500 ms", FigureLeverRule.AVM_MS, 500L);
        eq("2 verifica: · ✓ ✗", FigureLeverRule.mark(0, 0) + FigureLeverRule.mark(3, 0) + FigureLeverRule.mark(3, 1), "·✓✗");

        // 3. riscaldamento nella Guida
        List<String> saved = Arrays.asList("lka", "riscaldamento", "acc", "opd"), no = Arrays.asList("lka", "acc", "opd"), all = Arrays.asList("lka", "riscaldamento", "acc", "opd");
        eq("3 stato non leggibile: resta acceso", GuidaChoice.keep("riscaldamento", Arrays.asList("acc", "lka", "opd"), no, true), true);
        eq("3 stato non leggibile e spento: resta spento", GuidaChoice.keep("riscaldamento", Arrays.asList("acc", "lka"), no, false), false);
        eq("3 stesso posto spostando un'altra voce", GuidaChoice.save(Arrays.asList("acc", "lka", "opd"), saved, no), Arrays.asList("acc", "riscaldamento", "lka", "opd"));
        eq("3 leggibile e spento dall'utente", GuidaChoice.keep("riscaldamento", Arrays.asList("lka", "acc"), all, true), false);
        eq("3 leggibile e spento: fuori dall'elenco", GuidaChoice.save(Arrays.asList("lka", "acc"), saved, all), Arrays.asList("lka", "acc"));
        eq("3 leggibile e acceso dall'utente", GuidaChoice.keep("riscaldamento", Arrays.asList("lka", "riscaldamento"), all, false), true);
        eq("3 tutte le altre spente: resta", GuidaChoice.save(new ArrayList<String>(), saved, no), Arrays.asList("riscaldamento"));

        // 4. tendina: chi non ha mai scelto ritrova i primi 8 di sempre, chi ha scelto la sua scelta
        String[] tp = {"wifi", "bluetooth", "dati", "hotspot", "notte", "gesto", "voceNav", "schermo", "luminositaAuto", "spegni"};
        eq("4 di serie i primi 8 di sempre", GuidaChoice.parse(null, tp, 8, 8), Arrays.asList("wifi", "bluetooth", "dati", "hotspot", "notte", "gesto", "voceNav", "schermo"));
        eq("4 scelta salvata invariata", GuidaChoice.parse("notte,wifi", tp, 8, 8), Arrays.asList("notte", "wifi"));

        // 5. arresti col nome dell'app
        String v = verify(java(2000, "com.saicvehicleservice"), java(2100, "com.saicvehicleservice"), java(2200, "com.saicmotor.weathers"), java(2300, "com.saicvehicleservice"));
        eq("5 solo altre app: ·", v.startsWith("· 4 arresti di altre app: com.saicvehicleservice ×3, com.saicmotor.weathers ×1 · launcher 0"), true);
        v = verify(java(2000, "com.saicvehicleservice"), java(2100, "com.mg4.launcher"));
        eq("5 launcher tra questi: ✗", v.startsWith("✗ 1 arresto di altre app: com.saicvehicleservice ×1 · launcher 1"), true);
        eq("5 nessuno: ✓", verify().startsWith("✓ "), true);
        v = verify(java(500, "com.mg4.launcher"));
        eq("5 launcher prima dell'aggiornamento: non è ✗", v.startsWith("✓ ") && v.contains("launcher 0") && v.contains("prima dell'aggiornamento 1"), true);
        v = verify(crash(2000, "F/libc    ( 2801): Fatal signal 11 (SIGSEGV), code 1 in tid 3335 (RenderThread), pid 2801 (ndroid.systemui)",
                "F/DEBUG   ( 8611): *** *** *** *** ***", "F/DEBUG   ( 8611): pid: 2801, tid: 3335, name: RenderThread  >>> com.android.systemui <<<"));
        eq("5 arresto nativo contato una volta, col nome intero", v.startsWith("· 1 arresto di altre app: com.android.systemui ×1 ·"), true);
        v = verify(crash(2000, "F/DEBUG: *** *** ***", "F/DEBUG: pid: 9, tid: 9, name: X  >>> com.allgo.app.androidauto:AndroidAutoServer <<<"));
        eq("5 processo con i due punti: il pacchetto", v.contains("com.allgo.app.androidauto ×1"), true);
        eq("5 ora non affidabile scritta", verify(java(-1, "com.x")).contains("1 con ora non affidabile"), true);

        System.out.println(fails == 0 ? "TUTTE OK" : fails + " ERRORI");
        System.exit(fails == 0 ? 0 : 1);
    }
}
