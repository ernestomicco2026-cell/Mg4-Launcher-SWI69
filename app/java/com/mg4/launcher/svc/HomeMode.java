// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * "Usa come home predefinita" e "Modalità officina".
 * <ul>
 *   <li>Interruttore spento (permanente): home predefinita = home MG, niente avvio all'accensione, niente
 *       riconferma della home. Il launcher resta usabile come app normale.</li>
 *   <li>Officina (1.0.3: solo quella comune a tutte le app MG4, Settings.Global mg4_officina_fino): torna la home MG,
 *       il launcher non viene davanti da solo, niente aggiornamenti né popup. Alla fine l'interruttore torna com'era
 *       e il launcher si riapre se lo era.</li>
 * </ul>
 */
public final class HomeMode {
    private static final String K_ENABLED = "homePredefinita", K_UNTIL = "officinaFinoA", K_PREV = "officinaHomePrima";

    private HomeMode() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
    }

    /** Valore dell'interruttore (spento anche durante l'officina). */
    public static boolean enabled(Context c) {
        // 1.0.3 (avvio prima dello sblocco): valore di serie (acceso) salvo officina comune; nessuna preferenza CE
        if (!StartGuard.unlocked(c)) return !OfficinaComune.active(c);
        return sp(c).getBoolean(K_ENABLED, true) && !inOfficina(c);
    }

    /**
     * 1.0.3 (punto 4, regola comune «officina comune»): c'è una sola officina, quella comune a tutte le app MG4
     * (Settings.Global mg4_officina_fino). L'officina propria del launcher (1/3/7 giorni) non esiste più: se era attiva
     * all'aggiornamento si passa nella chiave comune (vedi {@link #migrate}).
     */
    public static boolean inOfficina(Context c) {
        if (StartGuard.unlocked(c)) migrate(c);   // il passaggio dalla vecchia officina solo dopo lo sblocco
        return OfficinaComune.active(c);
    }

    /** verifica.officina: chiave letta, permesso di scrivere, osservatore, stato, cosa ha fatto il launcher. */
    public static void verify(Context c) {
        long u = OfficinaComune.until(c);
        if (!StartGuard.unlocked(c)) {   // 1.0.3: riga ridotta, senza preferenze
            Diag.put("verifica.officina", "— prima dello sblocco: chiave mg4_officina_fino " + (u > System.currentTimeMillis() ? "accesa" : "spenta")
                    + " · osservatore " + (OfficinaComune.observing() ? "registrato" : "non registrato") + " · controllo completo allo sblocco");
            return;
        }
        boolean act = u > System.currentTimeMillis();
        String da = OfficinaComune.by(c);
        Diag.put("verifica.officina", "✓ chiave mg4_officina_fino letta (" + (u > 0 ? String.valueOf(u) : "vuota/0") + ")"
                + " · permesso di scrivere " + (OfficinaComune.canWrite(c) ? "sì" : "no (si accende da MG4 Store)")
                + " · osservatore " + (OfficinaComune.observing() ? "registrato" : "non registrato")
                + " · stato " + (act ? "attiva fino al " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(u))
                + (da.isEmpty() ? "" : " (accesa da " + da + ")") : "spenta")
                + " · launcher: " + (act ? "home MG ridata, niente aggiornamenti né finestre" : "come sempre (home " + (sp(c).getBoolean(K_ENABLED, true) ? "nostra" : "MG per scelta") + ")"));
    }

    /** Inizio/fine dell'officina comune: torna la home MG; alla fine tutto com'era (interruttore e launcher davanti). */
    static void commonChanged(Context c, boolean active) {
        if (!StartGuard.unlocked(c)) return;   // 1.0.3: lo rifà il controllo completo allo sblocco
        SharedPreferences s = sp(c);
        if (active) {
            boolean on = s.getBoolean(K_ENABLED, true);
            s.edit().putBoolean(K_PREV, on).apply();
            apply(c, false);
            TemaChiave.stop(c, "officina");   // 1.0.3 (punto 4): le altre app seguono di nuovo il sistema
            if (on) openMg(c);
        } else {
            boolean on = s.getBoolean(K_PREV, s.getBoolean(K_ENABLED, true));
            s.edit().remove(K_PREV).putBoolean(K_ENABLED, on).apply();
            apply(c, on);
            TemaChiave.resume(c, "fine dell'officina");
            if (on) openOurs(c);
        }
    }

    /** Logica di avvio e riconferma della home attive? */
    public static boolean active(Context c) {
        if (!StartGuard.unlocked(c)) return enabled(c);   // 1.0.3: HomeLock legge le preferenze, prima dello sblocco no
        return enabled(c) && !HomeLock.uninstalling(c);   // 1.0.4: durante la disinstallazione comanda la home MG
    }

    public static String reason(Context c) {
        if (!StartGuard.unlocked(c)) return OfficinaComune.active(c) ? "officina (tutte le app MG4)" : "attiva (prima dello sblocco: valore di serie)";
        if (HomeLock.uninstalling(c)) return "disinstallazione in corso";
        if (OfficinaComune.active(c)) return "officina (tutte le app MG4)";
        return sp(c).getBoolean(K_ENABLED, true) ? "attiva" : "interruttore spento";
    }

    /** Officina attiva (comune). */
    public static boolean officina(Context c) {
        return inOfficina(c);
    }

    public static long officinaUntil(Context c) {
        return OfficinaComune.until(c);
    }

    public static String officinaDate(Context c) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(officinaUntil(c)));
    }

    /** Controllo della scadenza (all'accensione e periodicamente). */
    public static void checkExpiry(Context c) {
        if (!StartGuard.unlocked(c)) return;   // 1.0.3: allo sblocco
        migrate(c);
        OfficinaComune.check(c, "controllo periodico");
    }

    /** Interruttore "Usa come home predefinita". Durante l'officina comune resta solo salvato per la fine. */
    public static void setEnabled(Context c, boolean on) {
        if (on) HomeDefault.request(c);   // 1.0.0: solo un gesto dell'utente toglie la home a un altro launcher
        if (OfficinaComune.active(c)) {
            sp(c).edit().putBoolean(K_PREV, on).putBoolean(K_ENABLED, on).apply();
            Diag.put("officina.stato", "interruttore della home " + (on ? "acceso" : "spento") + " durante l'officina: vale alla fine");
            return;
        }
        sp(c).edit().putBoolean(K_ENABLED, on).apply();
        apply(c, on);
        if (on) TemaChiave.resume(c, "home predefinita riaccesa");
        else TemaChiave.stop(c, "home MG predefinita");
        if (on) openOurs(c);
        else openMg(c);
    }

    /** «Attiva» in Impostazioni → Sistema: accende l'officina per tutte le app MG4. false = chiave non scrivibile. */
    public static boolean startOfficina(Context c, int days) {
        long until = System.currentTimeMillis() + days * 24L * 60 * 60 * 1000;
        boolean ok = OfficinaComune.write(c, until);
        if (ok) OfficinaComune.check(c, "Attiva dal launcher");
        return ok;
    }

    /** «Termina»: spegne l'officina per tutte le app MG4 (scrive «0»). */
    public static boolean end(Context c, String why) {
        boolean ok = OfficinaComune.write(c, 0);
        if (ok) OfficinaComune.check(c, why);
        return ok;
    }

    /**
     * Passaggio dalla vecchia officina del launcher: se all'aggiornamento era attiva, la sua fine va nella chiave comune
     * (solo se più lontana di quella già scritta), poi il vecchio stato si cancella. Una volta sola.
     */
    static void migrate(Context c) {
        if (!StartGuard.unlocked(c)) {   // 1.0.3: mai prima dello sblocco
            OfficinaComune.BOOT.defer("passaggio dalla vecchia officina");
            return;
        }
        SharedPreferences s = sp(c);
        long own = s.getLong(K_UNTIL, 0);
        if (own <= 0) return;
        // l'interruttore torna quello di prima della vecchia officina: se la chiave comune è attiva, commonChanged lo
        // salva di nuovo e lo rimette alla fine
        s.edit().remove(K_UNTIL).putBoolean(K_ENABLED, s.getBoolean(K_PREV, true)).remove(K_PREV).apply();
        long now = System.currentTimeMillis();
        long common = OfficinaComune.until(c);
        String what;
        if (OfficinaRule.migrateTo(own, common, now) > 0) {
            boolean ok = OfficinaComune.write(c, own);
            what = ok ? "scritta nella chiave comune fino al " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(own))
                    : "chiave comune non scrivibile: officina finita";
        } else {
            what = own <= now ? "era già scaduta" : "la chiave comune finisce più tardi: resta quella";
        }
        Diag.put("officina.stato", "passaggio dalla vecchia officina del launcher: " + what);
    }

    /** Effetto dell'interruttore sulla home predefinita. */
    private static void apply(Context c, boolean on) {
        new Thread(() -> {
            if (on) {
                HomeLock.apply(c, "interruttore acceso");
            } else {
                HomeLock.release(c, inOfficina(c) ? "officina" : "interruttore spento");
                HomeDefault.setMg(c);
            }
            diag(c);
        }, "mg4-home").start();
    }

    public static void diag(Context c) {
        if (!StartGuard.unlocked(c)) {   // 1.0.3: riga ridotta prima dello sblocco
            Diag.put("home.impostazione", "prima dello sblocco: " + reason(c));
            return;
        }
        String v = active(c) ? "nostra" : "MG (" + reason(c) + ")";
        Diag.put("home.impostazione", v);
    }

    private static void openMg(Context c) {
        // 0.7.1 (punto 1): mai una home sopra la telecamera
        if (!Front.canTakeFront(c, "home MG (interruttore/officina)", true, () -> openMg(c))) return;
        HomeLock.release(c, "home MG aperta");
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(HomeDefault.MG)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable e) {
            Diag.error("home MG", e.toString());
        }
    }

    /** 0.4.2: launcher aperto dal launcher stesso (avvio/sostituzione della home MG), non dal tasto Home dell'utente. */
    public static final String EXTRA_AUTO = "mg4_aperto_da_launcher";

    public static void openOurs(Context c) {
        long hold = MenuRapido.holdMs("launcher davanti (avvio/sostituzione della home)");   // 0.6.9 (punto 4C)
        if (hold > 0) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> openOurs(c), hold);
            return;
        }
        // 0.7.1 (punto 1): ultimo cancello, valido per tutti quelli che passano da qui (avvio, tasto Home,
        // home predefinita, fine officina). Chi chiama ha già il suo nuovo tentativo: qui solo il blocco.
        if (!Front.canTakeFront(c, "launcher davanti (HomeMode.openOurs)", false)) return;
        RetroReturn.noteBroughtBy("avvio/sostituzione home (HomeMode.openOurs)");
        try {
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(HomeDefault.ours(c))
                    .putExtra(EXTRA_AUTO, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Throwable e) {
            Diag.error("avvio launcher", e.toString());
        }
    }
}
