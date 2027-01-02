// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * 1.0.5 (punto 2): frecce sulla figura dell'auto anche in marcia. Con «Luci e gomme» accesa e la home davanti ascolta
 * l'avviso della leva ({@link TurnLever}, lo stesso collegamento della telecamera delle frecce: uno solo per tutti e due).
 * Se l'avviso non c'è, sulle auto con la 360° originale legge ogni 500 ms, solo in marcia, la proprietà di sistema
 * dell'AVM (nessuna domanda al CarService). Regole in {@link FigureLeverRule}. Nessun comando, nessuna telecamera aperta,
 * niente prima dello sblocco. Tutto sul thread principale.
 */
public final class FigureLever {
    private FigureLever() {}

    /** La figura della home. */
    public interface Figure {
        /** Nuova posizione della leva (-1 = nessuna fonte: frecce spente). */
        void lever(int position);

        /** Quante frecce sono state davvero disegnate finora. */
        int painted();

        /** La figura si vede adesso (non è nascosta da altro nella home). */
        boolean visible();
    }

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final long CHECK_MS = 700, OLD_MS = 4000;
    private static final FigureLeverRule RULE = new FigureLeverRule();

    private static Figure figure;
    private static int arrived, painted, missed, best;
    private static String lastKey = "";

    private static final TurnLever.Receiver NOTICE = new TurnLever.Receiver() {
        @Override
        public void lever(int position) {
            if (figure == null) return;
            change(() -> {
                RULE.hooked(true);
                RULE.offer(position, SystemClock.elapsedRealtime(), FigureLeverRule.AVVISO);
            });
        }

        @Override
        public void link(boolean live) {
            if (figure == null) return;
            change(() -> RULE.hooked(live));
            if (live) best = Math.max(best, FigureLeverRule.AVVISO);
            verify();
        }
    };

    private static final Runnable AVM_TICK = new Runnable() {
        @Override
        public void run() {
            if (figure == null) return;
            readAvm();
            UI.postDelayed(this, FigureLeverRule.AVM_MS);
        }
    };

    private static void readAvm() {
        if (!FigureLeverRule.readAvm(figure != null, RULE.hooked(), SafetyPause.parked() == 0)) return;
        int v = TurnSignal.avm();
        if (v < 0) {
            change(RULE::noAvm);
            return;
        }
        best = Math.max(best, FigureLeverRule.AVM);
        change(() -> RULE.offer(v, SystemClock.elapsedRealtime(), FigureLeverRule.AVM));
    }

    /** Home davanti con la voce accesa: si ascolta. Chiamarla di nuovo con la stessa figura non fa niente. */
    public static void start(Context c, Figure f) {
        if (f == figure || !StartGuard.unlocked(c)) return;
        boolean first = figure == null;
        figure = f;
        if (!first) {   // home ricostruita: stesso collegamento, la figura nuova riparte dal valore di adesso
            f.lever(RULE.value());
            return;
        }
        RULE.reset();
        RULE.hooked(TurnLever.live());
        int v = TurnLever.last();   // collegamento già aperto dalla telecamera delle frecce
        if (v >= 0) change(() -> RULE.offer(v, TurnLever.lastAt(), FigureLeverRule.AVVISO));
        TurnLever.listen(c, NOTICE);
        UI.removeCallbacks(AVM_TICK);
        AVM_TICK.run();
        if (lastKey.isEmpty()) UI.postDelayed(FigureLever::verify, 3000);   // riga anche se non c'è nessuna fonte
    }

    /** Home non più davanti, voce spenta o home chiusa: frecce spente e nessun ascolto. */
    public static void stop(Figure f) {
        if (f == null || f != figure) return;
        TurnLever.quit(NOTICE);
        UI.removeCallbacks(AVM_TICK);
        RULE.reset();
        figure = null;
        f.lever(-1);
    }

    public static boolean active(Figure f) {
        return f != null && f == figure;
    }

    /** Valore letto dal servizio dell'auto (in P, oppure quello della telecamera delle frecce); -1 = niente letto. */
    public static void offer(int lever, long at, boolean parked) {
        if (figure == null) return;
        long now = SystemClock.elapsedRealtime();
        boolean old = at > 0 && now - at > OLD_MS;   // tornando nella home lo stato può essere di prima: non si usa
        change(() -> {
            if (lever < 0 || old) RULE.nothingRead();
            else RULE.offer(lever, at > 0 ? at : now, parked ? FigureLeverRule.LETTURA : FigureLeverRule.TELECAMERA);
        });
    }

    public static int value() {
        return RULE.value();
    }

    /** Per home.figura: da dove arriva il valore. */
    public static String sourceName() {
        return FigureLeverRule.name(RULE.source());
    }

    private static void change(Runnable r) {
        int before = RULE.value();
        r.run();
        int now = RULE.value();
        Figure f = figure;
        if (now == before || f == null) return;
        boolean on = now > 0 && before <= 0, moving = SafetyPause.parked() == 0;
        int painted0 = on ? f.painted() : 0;
        f.lever(now);
        if (!on || !moving) return;
        arrived++;
        UI.postDelayed(() -> {
            if (f.painted() > painted0) painted++;
            // ✗ solo se la freccia è ancora accesa, la home è davanti e la figura si vede, ma non è stata disegnata
            else if (figure == f && RULE.value() > 0 && f.visible()) missed++;
            verify();
        }, CHECK_MS);
    }

    /** Una riga solo quando cambia l'esito (o la fonte migliore vista); i conteggi si aggiornano senza righe nuove. */
    private static void verify() {
        String mark = FigureLeverRule.mark(arrived, missed), key = mark + best;
        String line = mark + " frecce sulla figura · fonte " + FigureLeverRule.name(best) + " · in marcia arrivate " + arrived
                + " · disegnate " + painted + (missed > 0 ? " · NON disegnate " + missed : "");
        if (key.equals(lastKey)) Diag.putQuiet("verifica.frecceFigura", line);
        else {
            lastKey = key;
            Diag.put("verifica.frecceFigura", line);
        }
    }

    /** Solo per le prove. */
    static void resetForTest() {
        if (figure != null) stop(figure);
        arrived = painted = missed = best = 0;
        lastKey = "";
    }
}
