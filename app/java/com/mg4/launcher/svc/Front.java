// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Regola unica «MAI SOPRA UNA TELECAMERA» (1.4.0, riscritta nella 1.4.2). Nessuna parte del launcher porta il launcher
 * davanti (o apre un'altra app) mentre:
 * <ul>
 * <li>la leva è in R;</li>
 * <li>sono passati meno di 3 s dall'uscita dalla R;</li>
 * <li>davanti c'è una telecamera (aperta dall'auto, dal tasto fisico o dal nostro tasto 360: il launcher non ne apre
 * più, quindi ogni telecamera davanti è voluta), e l'apertura non l'ha chiesta l'utente con un tocco o un gesto.</li>
 * </ul>
 * Fuori dalla R (e dai 3 s dopo) il tasto Home porta sempre al launcher. Le regole stanno in {@link RetroLogic} (si
 * provano in tests/), qui c'è solo Android.
 * <p>
 * Se la regola dice no: non si fa niente, si scrive front.bloccato (chi e perché) e, se il chiamante lo chiede, si
 * riprova UNA volta quando la regola lo permette (al massimo dopo 2 min, poi si lascia perdere).
 * <p>
 * Nessuna eccezione: il launcher non apre MAI telecamere (decisione di Ernesto, 1.4.2).
 */
public final class Front {
    static final long RETRY_POLL_MS = 500, RETRY_MAX_MS = 120_000;
    static final int REVERSE = RetroLogic.REVERSE;

    private static final Handler H = new Handler(Looper.getMainLooper());
    /** 1.4.2: le regole della retromarcia, condivise con RetroNet (accesso sempre sincronizzato su LOGIC). */
    static final RetroLogic LOGIC = new RetroLogic();
    private static volatile boolean started;
    private static volatile String lastBlocked = "";
    /** Per le prove: marcia, app davanti e orologio finti (null = veri). */
    static volatile java.util.function.IntSupplier testGear;
    static volatile java.util.function.Supplier<String> testTop;
    static volatile java.util.function.LongSupplier testUptime;

    private Front() {}

    static long uptime() {
        java.util.function.LongSupplier t = testUptime;
        return t != null ? t.getAsLong() : SystemClock.uptimeMillis();
    }

    /** Ascolta la marcia anche con il launcher in secondo piano (avvisi del servizio dell'auto). */
    public static synchronized void start() {
        if (started) return;
        started = true;
        VehicleEvents.add(new VehicleEvents.Listener() {
            @Override
            public void onGear(int gear, long at) {
                noteGear(gear);
            }
        });
    }

    /**
     * Ogni lettura della marcia (avvisi dell'auto o lettura della home) passa da qui. I tempi della retromarcia si
     * contano dalla prima lettura che ha visto la R (punto f). Integer.MIN_VALUE = marcia non letta (non cambia niente).
     */
    public static void noteGear(int gear) {
        boolean was, now, ended, parked = false;
        RetroLogic.Ended snap = null;
        int bad;
        boolean first;
        String startNote;
        boolean pending;
        synchronized (LOGIC) {
            first = !gearSeen && RetroLogic.validGear(gear);
            if (first) {
                gearSeen = true;
                if (startupConfirm) LOGIC.startupWindow(uptime());   // 1.0.2 aggiunta H: prima marcia del processo = accensione
            }
            if (RetroLogic.validGear(gear)) {   // 0.7.3: sotto il lucchetto (tre thread)
                parked = gear == RetroLogic.PARK && lastValidGear != RetroLogic.PARK;
                lastValidGear = gear;
            }
            int badBefore = LOGIC.lastBadGear;
            was = LOGIC.reverse();
            ended = LOGIC.gear(gear, uptime());
            now = LOGIC.reverse();
            // 0.7.4 (revisione, SWI69): la marcia si legge ogni 1 s, l'avviso «aperte» può arrivare prima della R letta
            if (!was && now && RetroNet.announcedOpen()) LOGIC.cameraOpenedNotice(com.mg4.launcher.ui.Cam360.ORIG_PKG, uptime());
            if (ended) snap = LOGIC.ended();   // 0.7.3/1.4.4: dati della R presi qui, prima che una R nuova li azzeri
            bad = LOGIC.lastBadGear != badBefore ? LOGIC.lastBadGear : Integer.MIN_VALUE;
            startNote = LOGIC.startNote;
            LOGIC.startNote = "";
            pending = LOGIC.pendingStartReverse();
        }
        if (!startNote.isEmpty()) noteStartR(startNote);   // 1.0.2 aggiunta H
        // 1.0.2 aggiunta H: la prima marcia era una R in attesa; confermata più tardi vale come «accensione con la R»
        if (first && pending) startFirstPending = true;
        boolean confirmedFirst = startFirstPending && !was && now;
        if (!pending) startFirstPending = false;
        // 1.0.2 aggiunta H: R dell'avvio non ancora confermata: si rilegge la marcia dopo 0,6 s (l'avviso arriva solo ai cambi)
        if (pending) H.postDelayed(() -> noteGear(freshGear()), RetroLogic.START_CONFIRM_MS + 100);
        if (bad != Integer.MIN_VALUE && bad != 0 && bad != -1)
            Diag.put("retro.marciaScartata", "codice di marcia " + bad + " fuori da 1–" + RetroLogic.MAX_GEAR + ": non conta né per iniziare né per finire una R");
        if (was != now) RetroNet.gearChanged(now);
        if (first && now || confirmedFirst) H.post(RetroNet::firstGearIsReverse);   // 1.0.0: accensione con la R inserita
        if (ended) RetroNet.reverseEnded(snap);   // 1.4.3: dopo le letture delle finestre in corso
        // sicurezza della telecamera: controllo a riposo a ogni passaggio in P (non a ogni lettura)
        if (parked) CameraGuard.parked("P");
    }

    private static volatile int lastValidGear = Integer.MIN_VALUE;
    /** 1.0.0: in questo processo è già stata letta una marcia valida (sotto il lucchetto di LOGIC). */
    private static boolean gearSeen;

    /** Marcia letta adesso (avvisi del servizio, poi l'ultima lettura della home), Integer.MIN_VALUE se non si sa. */
    static int gearNow() {
        java.util.function.IntSupplier t = testGear;
        if (t != null) return t.getAsInt();
        // SWI69: la marcia arriva dal servizio stato auto (0 tra due marce, 1 P, 2 R, 3 N, 4+ D), letta ogni 1 s da
        // VehicleEvents anche in secondo piano; poi l'ultima lettura della home. 0 e negativi = lettura non valida.
        int g = VehicleEvents.gear();
        if (RetroLogic.validGear(g)) return g;   // fuori da 1–MAX_GEAR = lettura non valida
        // 1.4.4 (dalla SWI133 0.6.2 e SWI132 0.6.3): se il servizio ha già risposto (anche con un codice non valido) vale solo
        // lui: la lettura della home può essere vecchia (ferma a R mentre la home era dietro) e farebbe ripartire una R
        if (g != Integer.MIN_VALUE) return Integer.MIN_VALUE;
        try {
            VehicleClient v = SelfCheck.vehicle();
            if (v != null && RetroLogic.validGear(v.last().gear)) return v.last().gear;   // SWI69: servizio stato auto
        } catch (Throwable ignored) {
        }
        return Integer.MIN_VALUE;
    }

    /**
     * 1.0.2 aggiunta H: se la R dura e la marcia non è stata riletta da più di 3 s (lettura di sfondo ferma), la si
     * rilegge subito invece di fidarsi del valore vecchio. Log retro.marciaRiletta una volta per R.
     */
    static int freshGear() {
        refreshIfStale();
        return gearNow();
    }

    /** Rilettura della marcia se la R dura senza letture da più di 3 s. Fuori dal lucchetto LOGIC (chiamata al servizio). */
    private static void refreshIfStale() {
        boolean rev;
        synchronized (LOGIC) {
            rev = LOGIC.reverse() || LOGIC.pendingStartReverse();
        }
        long readAt = VehicleEvents.gearReadAt();   // -1 = la marcia non si legge su questa auto: niente riletture a vuoto
        if (rev && testGear == null && readAt >= 0 && android.os.SystemClock.uptimeMillis() - readAt > 3000) {
            VehicleEvents.readGearNow();
            if (!staleLogged) {
                staleLogged = true;
                Diag.put("retro.marciaRiletta", "R senza letture da più di 3 s: marcia riletta subito, ora " + VehicleEvents.gear());
            }
        }
        if (!rev) staleLogged = false;
    }

    private static volatile boolean staleLogged;
    /** 1.0.2 aggiunta H: R dell'avvio in attesa di conferma alla prima marcia; regola attiva (le prove vecchie la spengono). */
    private static volatile boolean startFirstPending;
    static volatile boolean startupConfirm = true;
    private static volatile String lastStartR = "nessuna R all'avvio", lastHome = "nessun Home con la R in memoria";

    /** 1.0.2 aggiunta H: log retro.avvioR e verifica.retro. */
    public static void noteStartR(String note) {
        lastStartR = "R all'avvio " + note;
        Diag.put("retro.avvioR", lastStartR);
        verifyRetro();
    }

    /** 1.0.2 aggiunta H: log retro.home e verifica.retro. */
    public static void noteHomeDecision(String text) {
        lastHome = text;
        Diag.put("retro.home", text);
        verifyRetro();
    }

    private static void verifyRetro() {
        Diag.put("verifica.retro", "✓ R all'avvio solo se confermata (2 letture a " + RetroLogic.START_CONFIRM_MS
                + " ms o telecamera davanti) · Home davanti tranne R letta adesso + telecamera visibile · ultima: " + lastStartR + " · " + lastHome);
    }

    /** 1.0.2 aggiunta H: tasto Home dell'utente (non le aperture del launcher), per la regola di onResume. */
    private static volatile long homeAt = -1;

    public static void markHomePress() {
        homeAt = uptime();
    }

    /** Home premuto da meno di 2 s (onResume che segue il tasto Home). */
    public static boolean homePressedRecently() {
        return homeAt >= 0 && uptime() - homeAt < 2000;
    }

    /** Marcia letta adesso (riletta se vecchia) = R. */
    public static boolean gearIsReverseNow() {
        return freshGear() == REVERSE;
    }

    /** Leva in R: l'ultima marcia valida dice R (una lettura non valida non fa finire la R). */
    static boolean reverse() {
        // 0.7.3: lettura e annotazione sotto lo stesso lucchetto degli avvisi della marcia: una lettura fatta qui non può
        // arrivare dopo un avviso più nuovo di un altro thread e riaprire (o chiudere) la R per sbaglio
        refreshIfStale();   // 1.0.2 aggiunta H: prima del lucchetto, non dentro
        synchronized (LOGIC) {
            int g = gearNow();
            noteGear(g);
            return g == REVERSE || LOGIC.reverse();
        }
    }

    static String top(Context c) {
        java.util.function.Supplier<String> t = testTop;
        return t != null ? t.get() : StartGuard.topPackage(c);
    }

    /**
     * Motivo per cui adesso il launcher NON può venire davanti né aprire un'altra app (null = può).
     *
     * @param user true se l'ha chiesto l'utente con un tocco o un gesto
     */
    public static String blockReason(Context c, boolean user) {
        boolean r = reverse();
        String top = null;
        boolean cam = false;
        if (!user && !r) {
            top = top(c);
            cam = Cameras.isCamera(c, top);
            // SWI69: telecamera annunciata dal sistema (360camera.show) e non ancora chiusa = telecamera davanti
            if (!cam && RetroNet.cameraAnnouncedNow()) {
                top = "retrocamera annunciata dal sistema";
                cam = true;
            }
        }
        synchronized (LOGIC) {
            return LOGIC.blockReason(uptime(), r, top, cam, user);
        }
    }

    /** d) il tasto Home porta al launcher adesso? (fuori dalla R e dai 3 s dopo: sempre) */
    public static boolean homeAllowed() {
        boolean r = reverse();
        synchronized (LOGIC) {
            return LOGIC.homeAllowed(uptime(), r);
        }
    }

    /** Tasto 360: l'utente ha aperto una telecamera (protetta anche prima che compaia, al massimo 5 s). */
    public static void noteUser360(String pkg) {
        synchronized (LOGIC) {
            LOGIC.user360(pkg, uptime());
        }
    }

    /** d) tasto Home (intent HOME del sistema) fuori dalla R: la protezione del tasto 360 finisce. */
    public static void noteHome() {
        boolean r = reverse();
        synchronized (LOGIC) {
            if (LOGIC.homeAllowed(uptime(), r)) LOGIC.homePressed();
        }
    }

    /** true se si può; altrimenti scrive front.bloccato e non fa niente. */
    public static boolean canTakeFront(Context c, String who, boolean user) {
        return canTakeFront(c, who, user, null);
    }

    /**
     * Come sopra; se bloccato e retry != null, riprova UNA volta (sul thread principale) quando la regola lo permette di
     * nuovo, entro 2 min.
     */
    public static boolean canTakeFront(Context c, String who, boolean user, Runnable retry) {
        String why = blockReason(c, user);
        if (why == null) return true;
        String line = who + " · fermato: " + why + (retry != null ? " · riprovo una volta quando si può" : "");
        if (!line.equals(lastBlocked)) {
            lastBlocked = line;
            Diag.put("front.bloccato", line);
        }
        if (retry != null) {
            final long until = SystemClock.uptimeMillis() + RETRY_MAX_MS;
            H.postDelayed(new Runnable() {
                @Override
                public void run() {
                    String w = blockReason(c, user);
                    if (w == null) {
                        Diag.put("front.bloccato", who + " · ripreso adesso (regola libera)");
                        try {
                            retry.run();
                        } catch (Throwable e) {
                            Diag.error("front.ripresa", who + ": " + e.getClass().getSimpleName());
                        }
                    } else if (SystemClock.uptimeMillis() < until) {
                        H.postDelayed(this, RETRY_POLL_MS);
                    } else {
                        Diag.put("front.bloccato", who + " · lasciato perdere dopo 2 min (" + w + ")");
                    }
                }
            }, RETRY_POLL_MS);
        }
        return false;
    }

    // --- 1.4.0 (punto 1e): aperture del launcher sopra una telecamera, per controllo.retroAvvio -------------------
    // 1.4.2: chiave nuova, la storia della 1.4.1 (vecchio sistema) non conta più
    private static final String K_OVER = "frontSopraTelecamera142";
    static final long WEEK_MS = 7L * 24 * 3600 * 1000;
    /** Per le prove: ora finta (null = vera). */
    static volatile java.util.function.LongSupplier testNow;

    static long now() {
        java.util.function.LongSupplier t = testNow;
        return t != null ? t.getAsLong() : System.currentTimeMillis();
    }

    /** Il launcher è venuto davanti sopra la telecamera cam (in R): si tiene una settimana (al massimo 10 righe). */
    public static synchronized void noteOverCamera(Context c, String cam) {
        try {
            android.content.SharedPreferences sp = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
            StringBuilder out = new StringBuilder();
            long t = now();
            String[] old = sp.getString(K_OVER, "").split("\n");
            int kept = 0;
            for (int i = Math.max(0, old.length - 9); i < old.length; i++) {
                String l = old[i];
                int bar = l.indexOf('|');
                if (bar <= 0) continue;
                try {
                    if (t - Long.parseLong(l.substring(0, bar)) > WEEK_MS) continue;
                } catch (NumberFormatException e) {
                    continue;
                }
                out.append(l).append('\n');
                kept++;
            }
            out.append(RetroCount.line(t, cam, version(c)));   // 1.0.1 (punto 7a): con la versione
            sp.edit().putString(K_OVER, out.toString()).apply();
            Diag.put("front.sopraTelecamera", "launcher davanti sopra " + cam + " in retromarcia (" + (kept + 1) + " volte in 7 giorni)");
        } catch (Throwable ignored) {
        }
    }

    /** controllo.retroAvvio: [ok, testo]. 1.0.1 (punto 7a): ✗ solo per la versione installata (RetroCount). */
    public static Object[] checkOverCamera(Context c) {
        try {
            android.content.SharedPreferences sp = c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
            return RetroCount.check(sp.getString(K_OVER, ""), now(), version(c), null);
        } catch (Throwable e) {
            return new Object[]{true, "non letto (" + e.getClass().getSimpleName() + ")"};
        }
    }

    /** Versione installata del launcher (per il conto per versione). */
    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "?";
        }
    }

    /** Per le prove. */
    static void resetForTest() {
        testNow = null;
        testUptime = null;
        synchronized (LOGIC) {
            LOGIC.reset();
        }
        lastValidGear = Integer.MIN_VALUE;
        gearSeen = false;
        startFirstPending = false;
        startupConfirm = false;   // 1.0.2: le prove vecchie partono senza la conferma dell'avvio (la prova V102RetroTest la accende)
        lastBlocked = "";
        testGear = null;
        testTop = null;
        H.removeCallbacksAndMessages(null);
    }
}
