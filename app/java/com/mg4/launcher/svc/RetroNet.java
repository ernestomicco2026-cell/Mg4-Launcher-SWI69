package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import com.mg4.launcher.ui.Cam360;

/**
 * 0.7.1 (come SWI68 1.4.0, punto 1): elenco unico Cameras, regola Front «mai sopra una telecamera», correzione se il
 * launcher resta sopra la telecamera (3 tentativi a 1 s).
 * <p>
 * 0.6.9 (come SWI68 1.3.8, punto 6): rete di sicurezza della retromarcia. Regola di sempre: in retromarcia una telecamera deve SEMPRE
 * comparire. Se 1,5 s (0.7.0, decisione di Ernesto; 0.6.9: 3 s) dopo l'inserimento della R davanti non c'è nessuna app delle telecamere (originale, MG4 Vista,
 * com.drivehub.kamera, com.mg4mod.view360, retrocamera originale), il launcher apre direttamente la schermata della
 * telecamera originale, senza toccare i ricevitori di altre app. SWI69: le app originali sono com.saicmotor.evs,
 * com.saicmotor.avm e com.saicmotor.hmi.aroundview (OrigCamera.ORIGINALS): si apre l'attività principale della prima
 * installata, come fa il tasto 360 con l'originale. Mai sopra una telecamera già aperta, una
 * sola apertura per retromarcia. Log retro.reteSicurezza (motivo, app aperta, ms).
 * <p>
 * Il launcher NON riaccende ricevitori spenti da altre app: scrive chi risponde davvero alla R (retro.chiRisponde) e lo
 * stato dei ricevitori dell'originale; Android non registra quale app li ha spenti, quindi si elencano le app 360
 * sostitutive installate. Controllo verifica.retromarcia.
 * <p>
 * La marcia arriva da VehicleEvents (servizio stato auto letto ogni 1 s in un thread suo), quindi funziona anche con il
 * launcher in secondo piano (la lettura ogni 2 s del launcher si ferma quando non è visibile).
 */
public final class RetroNet {
    // 0.7.0 (come SWI68 1.3.9, punto 8): 1,5 s invece di 3 (decisione di Ernesto)
    static final long WAIT_MS = 1500, AFTER_MS = 2500;
    /**
     * 0.7.0, solo SWI69: se il sistema ha già annunciato la sua retrocamera (broadcast com.saicmotor.360camera.show, che
     * arriva nel momento della R), la si aspetta fino a 4,5 s dalla R prima di aprirla noi. Nei log della 0.6.9 (4b86b690,
     * c9ea995c) EVS è arrivata da sola dopo 2,2-3,4 s, ma la rete a 3 s la apriva lo stesso: due aperture, e a fine R la
     * schermata aperta da noi restava davanti e CarPlay non tornava. Senza annuncio si apre a 1,5 s.
     */
    static final long ANNOUNCED_MAX_MS = 4500, POLL_MS = 250, ANNOUNCE_BEFORE_MS = 2500;
    static final int REVERSE = 2;

    private static volatile Context app;
    private static volatile Handler h;
    private static volatile boolean reversing, opened;
    private static volatile long reverseAt;
    private static volatile String responder = "", lastResponderLogged = "", lastResult = "";
    private static volatile int reverses, nets;
    /** 0.7.0 (SWI69): annuncio della retrocamera del sistema (broadcast), quando è arrivato e se è ancora aperta. */
    private static volatile boolean announced;
    private static volatile long announcedAt = -1, netOpenedAt = -1, waitedMs;
    /** Per le prove: app davanti finta, apertura finta. */
    static volatile java.util.function.Supplier<String> testTop;
    static volatile java.util.function.Predicate<Intent> testStart;
    static volatile java.util.function.Function<Context, Intent> testOriginal;

    private RetroNet() {}

    public static synchronized void start(Context c) {
        if (h != null) return;
        app = c.getApplicationContext();
        HandlerThread t = new HandlerThread("mg4-retro-rete");
        t.start();
        h = new Handler(t.getLooper());
        VehicleEvents.add(new VehicleEvents.Listener() {
            @Override
            public void onGear(int gear, long at) {
                Handler hh = h;
                if (hh != null) hh.post(() -> gear(gear));
            }
        });
    }

    static String top(Context c) {
        java.util.function.Supplier<String> t = testTop;
        return t != null ? t.get() : StartGuard.topPackage(c);
    }

    /** App delle telecamere: 0.7.1 (come SWI68 1.4.0, punto 1a) elenco unico {@link Cameras}. */
    static boolean isCamera(Context c, String pkg) {
        return Cameras.isCamera(c, pkg);
    }

    /** 0.7.1 (punto 1c): tentativi di correzione dopo l'apertura dell'originale, a 1 s di distanza. */
    static final int FIX_TRIES = 3;
    static final long FIX_MS = 1000;
    /** Per le prove: launcher tolto da davanti (finto). */
    static volatile java.util.function.BooleanSupplier testMoveBack;
    /**
     * 0.7.1 (come SWI68 1.4.0): con un'app 360 sostitutiva installata (sulla SWI69 MG4 Vista in modalità retrocamera) si
     * aspetta ancora 1,5 s prima di aprire l'originale, per non avere due telecamere una sopra l'altra.
     */
    static final long EXTRA_MS = 1500;
    private static volatile boolean extended;
    /** Per le prove: app 360 sostitutiva installata (null = si legge davvero). */
    static volatile java.util.function.Supplier<String> testSubstitute;

    /** Prima app 360 sostitutiva installata (MG4 Vista, app di altri), o null. */
    static String substitute(Context c) {
        java.util.function.Supplier<String> t = testSubstitute;
        if (t != null) return t.get();
        try {
            for (String[] k : Cam360.KNOWN) if (Cam360.installed(c, k[0])) return k[0];
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Attività principale della prima telecamera originale installata (SWI69), null se nessuna. */
    static Intent originalIntent(Context c) {
        java.util.function.Function<Context, Intent> f = testOriginal;
        if (f != null) return f.apply(c);
        for (String o : OrigCamera.ORIGINALS) {
            try {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(o);
                if (i != null) return i;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 0.7.0 (SWI69): broadcast delle telecamere SAIC (da RetroReturn): show = la retrocamera del sistema sta arrivando. */
    public static void onCameraAnnounced(boolean show) {
        announced = show;
        if (show) announcedAt = SystemClock.uptimeMillis();
    }

    /** 0.7.1: tempo massimo in cui un annuncio senza chiusura blocca il launcher (se il «nascondi» non arriva mai). */
    static final long ANNOUNCE_HOLD_MS = 8000;

    /** 0.7.1: retrocamera annunciata dal sistema e non ancora chiusa (al massimo da 8 s, oppure finché dura la R). */
    static boolean cameraAnnouncedNow() {
        if (!announced || announcedAt < 0) return false;
        return reversing || SystemClock.uptimeMillis() - announcedAt < ANNOUNCE_HOLD_MS;
    }

    /** La retrocamera del sistema è stata annunciata per questa retromarcia (anche poco prima che la marcia si legga). */
    static boolean announcedForThisReverse() {
        return announced && announcedAt >= 0 && announcedAt >= reverseAt - ANNOUNCE_BEFORE_MS;
    }

    /** 0.7.0: true se in questa retromarcia (o appena finita) la telecamera l'ha aperta la rete di sicurezza. */
    public static boolean openedByNet() {
        return opened && netOpenedAt >= 0 && netOpenedAt >= reverseAt;
    }

    /** 0.7.0: retromarcia letta adesso (per il ritorno: non si toglie la telecamera finché la marcia è in R). */
    public static boolean inReverse() {
        return reversing;
    }

    static void gear(int g) {
        Front.noteGear(g);   // 0.7.1: la regola «mai sopra una telecamera» conosce l'uscita dalla R
        Context c = app;
        Handler hh = h;
        if (c == null || hh == null) return;
        if (g == REVERSE && !reversing) {
            reversing = true;
            opened = false;
            extended = false;
            responder = "";
            waitedMs = 0;
            netOpenedAt = -1;
            reverseAt = SystemClock.uptimeMillis();
            reverses++;
            hh.removeCallbacks(CHECK);
            hh.postDelayed(CHECK, WAIT_MS);
        } else if (g != REVERSE && reversing) {
            reversing = false;
            hh.removeCallbacks(CHECK);
        }
    }

    /** Dal servizio di accessibilità: app davanti cambiata (chi risponde alla R). */
    public static void onForeground(String pkg) {
        Context c = app;
        if (c == null || !reversing || pkg == null) return;
        if (!responder.isEmpty()) {
            // 0.7.1 (punto 1): il launcher è venuto davanti sopra la telecamera durante la R (da qualunque parte arrivi):
            // si registra per controllo.retroAvvio e si rimette davanti la telecamera
            if (pkg.equals(c.getPackageName())) overCamera(c, responder);
            return;
        }
        if (isCamera(c, pkg)) {
            responder = pkg;
            long ms = SystemClock.uptimeMillis() - reverseAt;
            lastResult = "✓ risponde " + pkg + " dopo " + ms + " ms" + (opened ? " (dopo l'apertura della rete: nessuna seconda apertura)" : "");
            if (!pkg.equals(lastResponderLogged)) {
                lastResponderLogged = pkg;
                Diag.put("retro.chiRisponde", "alla R risponde " + pkg + " (dopo " + ms + " ms)"
                        + (opened ? " · dopo l'apertura della rete di sicurezza (nessuna seconda apertura)" : "") + " · " + receivers(c));
            }
        }
    }

    /** Riferimento a CHECK per riprogrammarlo da dentro la lambda. */
    private static final Runnable[] CHECK_REF = new Runnable[1];

    static final Runnable CHECK = () -> {
        Context c = app;
        if (c == null || !reversing || opened) return;
        String top = top(c);
        if (isCamera(c, top)) {
            onForeground(top);
            return;
        }
        long ms = SystemClock.uptimeMillis() - reverseAt;
        // 0.7.0 (SWI69): telecamera del sistema annunciata e non ancora davanti: la si aspetta (al massimo fino a 4,5 s)
        if (announcedForThisReverse() && ms < ANNOUNCED_MAX_MS) {
            waitedMs = ms;
            Handler hh = h;
            if (hh != null) hh.postDelayed(CHECK_REF[0], Math.min(POLL_MS, ANNOUNCED_MAX_MS - ms));
            return;
        }
        // 0.7.1 (punto 1c): MG4 Vista o un'altra app 360 installata: ancora 1,5 s prima dell'originale (in tutto 3 s)
        if (!extended && waitedMs == 0 && substitute(c) != null) {
            extended = true;
            Handler hh = h;
            if (hh != null) {
                hh.postDelayed(CHECK_REF[0], EXTRA_MS);
                return;
            }
        }
        Intent orig = originalIntent(c);
        if (orig == null) {
            lastResult = "✗ nessuna app ha risposto alla R e la telecamera originale non c'è";
            Diag.put("retro.reteSicurezza", "R da " + ms + " ms · davanti " + top + " · nessuna telecamera e niente telecamera originale da aprire · "
                    + receivers(c));
            return;
        }
        opened = true;
        netOpenedAt = SystemClock.uptimeMillis();
        nets++;
        Intent i = new Intent(orig).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        final String origName = i.getComponent() != null ? i.getComponent().flattenToShortString() : String.valueOf(i.getPackage());
        boolean ok;
        String err = "";
        try {
            java.util.function.Predicate<Intent> ts = testStart;
            if (ts != null) ok = ts.test(i);
            else {
                c.startActivity(i);
                ok = true;
            }
        } catch (Throwable e) {
            ok = false;
            err = e.getClass().getSimpleName();
        }
        final boolean sent = ok;
        final String why = "dopo " + ms + " ms in R nessuna telecamera davanti (davanti " + top + ")"
                + (waitedMs > 0 ? " · retrocamera del sistema annunciata ma non arrivata entro " + ANNOUNCED_MAX_MS + " ms" : "")
                + (extended ? " · atteso anche l'app 360 installata" : "");
        if (!sent) {
            lastResult = "✗ nessuna app ha risposto alla R; apertura dell'originale non riuscita (" + err + ")";
            Diag.put("retro.reteSicurezza", why + " · apertura di " + origName + " non riuscita (" + err + ") · " + receivers(c));
            return;
        }
        Handler hh = h;
        if (hh != null) hh.postDelayed(() -> afterOpen(c, why, i, origName, 0), AFTER_MS);
    };

    /**
     * 0.7.1 (come SWI68 1.4.0, punto 1c): dopo l'apertura dell'originale. Se la telecamera NON è davanti e davanti c'è il
     * launcher (09/12, auto di Ernesto: il controllo dell'avvio l'aveva messo sopra), il launcher si toglie da davanti e la
     * telecamera si riapre; al massimo 3 tentativi a 1 s, poi solo log. Se davanti c'è un'altra app (sulla SWI69 EVS può
     * metterci 2,3-4,8 s anche quando la apre la rete) non si tocca niente: mai due telecamere una sopra l'altra.
     */
    static void afterOpen(Context c, String why, Intent cam, String origName, int tries) {
        String now = top(c);
        boolean seen = isCamera(c, now);
        long at = SystemClock.uptimeMillis() - reverseAt;
        if (seen || !reversing || tries >= FIX_TRIES || !c.getPackageName().equals(now)) {
            lastResult = "✗ nessuna app ha risposto alla R da sola: aperta la telecamera originale dalla rete di sicurezza"
                    + (seen ? (tries > 0 ? " (rimessa davanti al tentativo " + tries + ")" : "") : " (non ancora davanti)");
            Diag.put("retro.reteSicurezza", why + " · aperta la telecamera originale (" + origName + ") · davanti dopo "
                    + at + " ms: " + (seen ? "sì (" + now + ")" : "NO (" + now + ")")
                    + (tries > 0 ? " · tentativi di correzione " + tries + (seen ? "" : !reversing ? " (R finita)" : tries >= FIX_TRIES
                    ? " (finiti: solo log)" : " (davanti un'altra app: non si tocca)") : "")
                    + " · " + receivers(c));
            return;
        }
        int n = tries + 1;
        boolean back = moveBack();
        boolean ok = startCam(c, cam);
        Diag.put("retro.reteSicurezza", "tentativo " + n + " di " + FIX_TRIES + " dopo " + at + " ms: davanti il launcher sopra la telecamera · launcher "
                + (back ? "tolto da davanti" : "non tolto (Android non l'ha permesso)") + " · telecamera originale " + (ok ? "riaperta" : "NON riaperta"));
        Handler hh = h;
        if (hh != null) hh.postDelayed(() -> afterOpen(c, why, cam, origName, n), FIX_MS);
    }

    private static boolean moveBack() {
        java.util.function.BooleanSupplier tb = testMoveBack;
        try {
            return tb != null ? tb.getAsBoolean() : com.mg4.launcher.MainActivity.moveBackIfFront();
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean startCam(Context c, Intent i) {
        try {
            java.util.function.Predicate<Intent> ts = testStart;
            if (ts != null) return ts.test(i);
            c.startActivity(i);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static volatile long overAt;

    /** 0.7.1: launcher sopra la telecamera in R → registra e rimette davanti la telecamera (3 tentativi a 1 s). */
    static void overCamera(Context c, String cam) {
        Front.noteOverCamera(c, cam);
        Handler hh = h;
        long now = SystemClock.uptimeMillis();
        if (hh == null || (overAt > 0 && now - overAt < FIX_TRIES * FIX_MS + 500)) return;   // una correzione alla volta
        overAt = now;
        Intent i = null;
        try {
            i = c.getPackageManager().getLaunchIntentForPackage(cam);
        } catch (Throwable ignored) {
        }
        if (i == null) i = originalIntent(c);
        if (i == null) {
            Diag.put("retro.reteSicurezza", "launcher venuto davanti sopra " + cam + " in R · nessuna telecamera da riaprire: solo log");
            return;
        }
        final Intent camI = new Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        hh.postDelayed(() -> fixOver(c, cam, camI, 0), 300);
    }

    static void fixOver(Context c, String cam, Intent i, int tries) {
        String now = top(c);
        long at = SystemClock.uptimeMillis() - reverseAt;
        if (isCamera(c, now) || !reversing || tries >= FIX_TRIES || !c.getPackageName().equals(now)) {
            Diag.put("retro.reteSicurezza", "launcher venuto davanti sopra " + cam + " in R · dopo " + tries + " tentativi davanti: "
                    + (now == null ? "nessuna app" : now) + (isCamera(c, now) ? " ✓" : !reversing ? " (R finita)" : " ✗ (solo log)"));
            return;
        }
        boolean back = moveBack();
        boolean ok = startCam(c, i);
        Diag.put("retro.reteSicurezza", "launcher sopra " + cam + " in R (dopo " + at + " ms) · tentativo " + (tries + 1) + " di " + FIX_TRIES
                + " · launcher " + (back ? "tolto da davanti" : "non tolto") + " · telecamera " + (ok ? "rimessa davanti" : "NON riaperta"));
        Handler hh = h;
        if (hh != null) hh.postDelayed(() -> fixOver(c, cam, i, tries + 1), FIX_MS);
    }

    static {
        CHECK_REF[0] = CHECK;
    }

    /** Stato dei ricevitori dell'originale e app 360 sostitutive (chi li può aver spenti). */
    static String receivers(Context c) {
        String state;
        try {
            state = OrigCamera.read(c).text();
        } catch (Throwable e) {
            state = "non letta";
        }
        StringBuilder subs = new StringBuilder();
        for (String[] k : Cam360.KNOWN) if (Cam360.installed(c, k[0])) subs.append(subs.length() == 0 ? "" : ", ").append(k[0]);
        return "telecamera originale " + state + " · app 360 installate: " + (subs.length() == 0 ? "nessuna" : subs)
                + (state.startsWith("SPENTA") ? " (Android non dice chi l'ha spenta: il launcher non la riaccende)" : "");
    }

    /** verifica.retromarcia: [ok, testo]. */
    public static Object[] check(Context c) {
        if (h == null) return new Object[]{false, "non attiva: servizio di accessibilità non ancora partito"};
        String rec = receivers(c);
        if (lastResult.isEmpty()) return new Object[]{true, "nessuna retromarcia vista da questo avvio · rete di sicurezza pronta ("
                + VehicleEvents.mode("condizioni") + ") · " + rec};
        return new Object[]{lastResult.startsWith("✓"), lastResult.substring(2) + " · retromarce " + reverses + ", interventi della rete "
                + nets + " · " + rec};
    }

    /** Per le prove. */
    static synchronized void resetForTest(Context c, Handler hh) {
        app = c;
        h = hh;
        reversing = opened = announced = extended = false;
        overAt = 0;
        testSubstitute = null;
        testMoveBack = null;
        announcedAt = netOpenedAt = -1;
        waitedMs = 0;
        responder = lastResponderLogged = lastResult = "";
        reverses = nets = 0;
    }
}
