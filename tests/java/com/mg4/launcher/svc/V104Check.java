// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import com.mg4.launcher.ui.FigureRule;

/** 1.0.4 (versione correttiva, punti 1-7): prove senza Android. Stampa «TUTTE OK». */
public final class V104Check {
    private static int fails;

    private static void eq(String what, Object got, Object want) {
        boolean ok = got == null ? want == null : got.equals(want);
        System.out.println((ok ? "OK   " : "ERRORE ") + what + (ok ? "" : " → " + got + " invece di " + want));
        if (!ok) fails++;
    }

    public static void main(String[] a) {
        // 1. levetta: tabella comune
        eq("1 297 = volume +, nessuna azione", LeverRoute.kind(297, -1, -1), LeverRoute.NONE);
        eq("1 298 = volume −, nessuna azione", LeverRoute.kind(298, -1, -1), LeverRoute.NONE);
        eq("1 297 imparato come avanti in passato: nessuna azione", LeverRoute.kind(297, 297, 298), LeverRoute.NONE);
        eq("1 298 imparato come indietro in passato: nessuna azione", LeverRoute.kind(298, 297, 298), LeverRoute.NONE);
        eq("1 300 = avanti", LeverRoute.kind(300, -1, -1), LeverRoute.NEXT);
        eq("1 299 = indietro", LeverRoute.kind(299, -1, -1), LeverRoute.PREV);
        eq("1 301 = pressione", LeverRoute.kind(301, -1, -1), LeverRoute.PLAY);
        eq("1 300 con un altro codice imparato: avanti resta", LeverRoute.kind(300, 123, 124), LeverRoute.NEXT);
        eq("1 codice imparato diverso (123) resta avanti", LeverRoute.kind(123, 123, 124), LeverRoute.NEXT);
        eq("1 isVolume 297/298", LeverRoute.isVolume(297) && LeverRoute.isVolume(298) && !LeverRoute.isVolume(300), true);
        eq("1 un solo comando: stesso tasto entro 300 ms", LeverRoute.samePress(LeverRoute.NEXT, 1100, LeverRoute.NEXT, 1000), true);
        eq("1 l'auto ha già cambiato: niente", LeverRoute.carDid("a", true, "b", true), true);

        // 2. grafico: nessun punto vuoto a 2, 5, 10, 17, 50 km/h
        for (float v : new float[]{2, 5, 10, 17, 50}) {
            ConsumptionMath m = new ConsumptionMath();
            for (int i = 0; i < 40; i++) m.sample(8f, v);
            boolean none = true;
            for (int i = 0; i < m.count(); i++) if (Float.isNaN(m.value(i))) none = false;
            eq("2 " + v + " km/h: nessun punto vuoto", none && m.emptyAbove3() == 0 && m.emptyMoving() == 0, true);
        }
        ConsumptionMath st = new ConsumptionMath();
        for (int i = 0; i < 10; i++) st.sample(1.5f, 0f);
        eq("2 da fermo: punto vuoto", Float.isNaN(st.value(0)), true);
        eq("2 da fermo: non è un vuoto in marcia", st.emptyMoving(), 0);
        ConsumptionMath sg = new ConsumptionMath();
        sg.sample(20f, 1f);
        sg.sample(-5f, 0f);   // partenza e fermata nello stesso punto
        float y = ConsumptionMath.y01(sg.value(0));
        eq("2 partenza e fermata: nessun errore, dentro la scala", Float.isNaN(sg.value(0)) || (y >= 0 && y <= 1), true);
        ConsumptionMath av = new ConsumptionMath();
        for (int i = 0; i < 20; i++) av.sample(10f, 1f);   // 20 s a 1 km/h = 0,0056 km: media non ancora (soglia 0,01 km)
        eq("2 media: soglia di prima (0,01 km)", Float.isNaN(av.average()), true);
        for (int i = 0; i < 40; i++) av.sample(10f, 36f);
        eq("2 media dall'accensione come prima", Math.abs(av.average() - (10f * 60 / 3600f) / ((20 * 1f + 40 * 36f) / 3600f) * 100f) < 0.01f, true);
        eq("2 soglia della media separata", ConsumptionMath.AVG_MIN_KM, 0.01f);
        eq("2 soglia di un punto 0,001 km", ConsumptionMath.POINT_MIN_KM, 0.001f);
        ConsumptionMath slow = new ConsumptionMath();
        for (int i = 0; i < 4; i++) slow.sample(3f, 1f);
        eq("2 sotto 1,8 km/h: vuoto in marcia contato, non errore", slow.emptyMoving() == 2 && slow.emptyAbove3() == 0, true);
        ConsumptionMath nan = new ConsumptionMath();
        nan.sample(Float.NaN, 30f);
        nan.sample(Float.NaN, 30f);
        eq("2 potenza non letta: non è un errore del grafico", nan.emptyAbove3(), 0);

        // 3. titoli turchi
        eq("3 Çakýl Taþlarý → Çakıl Taşları", TitleFix.fix("Çakýl Taþlarý"), "Çakıl Taşları");
        eq("3 maiuscole Ý Þ Ð", TitleFix.fix("ÝÞÐ ýþð"), "İŞĞ ışğ");
        eq("3 turco già giusto resta uguale", TitleFix.fix("Çakıl Taşları"), "Çakıl Taşları");
        eq("3 italiano: niente", TitleFix.shown("Çakýl Taþlarý", "it", true), "Çakýl Taþlarý");
        eq("3 ceco: niente", TitleFix.shown("Mýto", "cs", true), "Mýto");
        eq("3 islandese: niente", TitleFix.shown("Þórður", "is", true), "Þórður");
        eq("3 turco ma radio: niente", TitleFix.shown("Taþ", "tr", false), "Taþ");
        eq("3 turco e USB: corretto", TitleFix.shown("Taþ", "tr", true), "Taş");
        eq("3 vuoto", TitleFix.fix(""), "");
        eq("3 nullo", TitleFix.fix(null), null);
        eq("3 conteggio senza titoli", TitleFix.fixedCount() >= 1, true);
        String vl = TitleFix.verifyLine("tr", true);
        eq("3 verifica senza titoli", vl != null && vl.contains("correzione attiva") && !vl.contains("Taş"), true);

        // 5. gomme in marcia
        eq("5 interruttore spento: nessuna lettura", TyreTempRule.plan(false, false, true, false, 100_000, 0, 0), TyreTempRule.SKIP);
        eq("5 interruttore spento in P: nessuna lettura", TyreTempRule.plan(false, true, true, false, 100_000, 0, 0), TyreTempRule.SKIP);
        eq("5 in marcia dopo 10 s: lettura", TyreTempRule.plan(true, false, true, false, 20_000, 10_000, 0), TyreTempRule.READ);
        eq("5 in marcia dopo 9 s: niente", TyreTempRule.plan(true, false, true, false, 19_000, 10_000, 0), TyreTempRule.SKIP);
        eq("5 in P dopo 5,1 s: lettura", TyreTempRule.plan(true, true, false, false, 15_100, 10_000, 0), TyreTempRule.READ);
        eq("5 in R: nessuna lettura", TyreTempRule.plan(true, false, true, true, 100_000, 0, 0), TyreTempRule.SKIP);
        eq("5 home non davanti: nessuna lettura in marcia", TyreTempRule.plan(true, false, false, false, 100_000, 0, 0), TyreTempRule.SKIP);
        int f = 0;
        long pu = 0;
        for (int i = 0; i < 5; i++) {
            f = TyreTempRule.fails(false, f);
            pu = TyreTempRule.pauseAfter(f, 1000 + i * 10_000L, pu);
        }
        eq("5 dopo 5 giri falliti: pausa di 1 minuto", pu, 41_000L + 60_000L);
        eq("5 durante la pausa: niente", TyreTempRule.plan(true, false, true, false, 60_000, 41_000, pu), TyreTempRule.SKIP);
        eq("5 dopo la pausa: lettura", TyreTempRule.plan(true, false, true, false, 101_001, 41_000, pu), TyreTempRule.READ);
        // 30 minuti di marcia con letture valide: sempre visibili
        boolean always = true;
        float last = Float.NaN;
        long lastAt = -1;
        for (long t = 0; t <= 30 * 60_000L; t += 1000) {
            float fresh = t % 10_000 == 0 ? 30 + (t / 60_000f) : Float.NaN;
            if (!Float.isNaN(fresh)) {
                last = fresh;
                lastAt = t;
            }
            if (Float.isNaN(TyreTempRule.show(fresh, last, lastAt, t))) always = false;
        }
        eq("5 30 minuti di marcia: valori sempre visibili e aggiornati", always && last > 50, true);
        eq("5 letture non valide: ultimo valore fino a 10 min", TyreTempRule.show(Float.NaN, 30f, 0, 10 * 60_000L), 30f);
        eq("5 poi niente", Float.isNaN(TyreTempRule.show(Float.NaN, 30f, 0, 10 * 60_000L + 1)), true);
        eq("5 verifica ✗ con 0 riuscite su 10", TyreTempRule.movingBroken(0, 10), true);
        eq("5 verifica ok con 1 riuscita", TyreTempRule.movingBroken(1, 20), false);
        eq("5 testo in marcia", TyreTempRule.movingText(TyreTempRule.LAST_VALID, 42), "in marcia: ultimo valido da 42 s");

        // 6. fari sulla figura
        int lv = FigureRule.level(0, 0, 0, 3);
        eq("6 posizione 3, anabbaglianti 0, leva 0: fari (livello 2)", FigureRule.draw(true, lv, 0, false).beam, 2);
        eq("6 posizione 0: spenti", FigureRule.draw(true, FigureRule.level(0, 0, 0, 0), 0, false).beam, 0);
        eq("6 abbaglianti 1: livello 3", FigureRule.level(1, 0, 0, 3), 3);
        eq("6 non letti: niente, nessun errore", FigureRule.level(-1, -1, -1, -1), -1);
        eq("6 non letti disegnati come spenti", FigureRule.draw(true, -1, -1, false).beam, 0);
        eq("6 voce spenta: niente", FigureRule.draw(false, lv, 0, false).beam, -1);
        eq("6 livello 1 mai usato", FigureRule.level(0, 0, 0, 1) != 1 && FigureRule.level(0, 0, 0, 2) != 1, true);
        eq("6 verifica ok", FigureRule.ok(true, lv, FigureRule.draw(true, lv, 0, false)), true);
        FigureRule.Draw wrong = FigureRule.draw(true, 1, 0, false);
        eq("6 verifica ✗ se accese ma non disegnate", FigureRule.ok(true, 2, wrong), false);

        // 7. copertine USB
        eq("7 content:// locale", UsbArtRule.local("content://media/external/audio/albumart/3"), true);
        eq("7 file:// locale", UsbArtRule.local("file:///storage/usb/a.jpg"), true);
        eq("7 android.resource locale", UsbArtRule.local("android.resource://x/1"), true);
        eq("7 internet ignorato", UsbArtRule.local("https://example.com/a.jpg"), false);
        eq("7 tipo internet", UsbArtRule.kind("http://x/a.jpg"), "internet");
        eq("7 tipo vuoto", UsbArtRule.kind(""), "vuoto");
        eq("7 immagine enorme: non usata", UsbArtRule.usable(10000, 10000), false);
        eq("7 immagine rotta: non usata", UsbArtRule.usable(0, 300), false);
        int[] sc = UsbArtRule.scaled(1200, 600);
        eq("7 ridotta alla misura mostrata", sc[0] == 360 && sc[1] == 180, true);
        int[] small = UsbArtRule.scaled(200, 200);
        eq("7 mai ingrandita", small[0] == 200, true);
        UsbArtRule.Tally t = new UsbArtRule.Tally();
        t.note(1, "");
        t.note(1, "ALBUM_ART");
        t.note(2, "");
        t.note(3, "coda");
        eq("7 conteggio brani con/senza", t.with() == 2 && t.without() == 1, true);
        eq("7 fonti", t.sources(), "ALBUM_ART ×1, coda ×1");

        System.out.println(fails == 0 ? "TUTTE OK" : fails + " ERRORI");
        System.exit(fails == 0 ? 0 : 1);
    }
}
