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
 *   <li>Officina (1/3/7 giorni): salva lo stato dell'interruttore, lo spegne, sospende aggiornamenti e popup.
 *       Finisce alla scadenza (controllata all'accensione e periodicamente), se l'utente la annulla aprendo il
 *       launcher, o se riaccende l'interruttore; alla fine l'interruttore torna com'era.</li>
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
        return sp(c).getBoolean(K_ENABLED, true) && !inOfficina(c);
    }

    /** 1.0.2 aggiunta G: in officina se è attiva quella del launcher OPPURE quella comune (MG4 Store). */
    public static boolean inOfficina(Context c) {
        return OfficinaRule.inOfficina(officina(c), OfficinaComune.active(c));
    }

    /** verifica.officina con la fonte (launcher, comune, nessuna). */
    public static void verify(Context c) {
        boolean own = officina(c), common = OfficinaComune.active(c);
        String src = own && common ? "launcher e comune" : own ? "launcher" : common ? "comune (MG4 Store)" : "nessuna";
        Diag.put("verifica.officina", "✓ officina " + (own || common ? "attiva" : "non attiva") + " · fonte " + src
                + (own ? " · launcher fino al " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(officinaUntil(c))) : "")
                + (common ? " · comune fino al " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(OfficinaComune.until(c))) : "")
                + " · la chiave comune la scrive solo lo Store");
    }

    /** 1.0.2 aggiunta G: inizio/fine dell'officina comune: stesso effetto dell'officina del launcher. */
    static void commonChanged(Context c, boolean active) {
        if (active) {
            if (officina(c)) return;   // già in officina con la nostra: niente da cambiare
            apply(c, false);
            if (sp(c).getBoolean(K_ENABLED, true)) openMg(c);
        } else {
            if (officina(c)) return;   // resta la nostra officina
            boolean on = sp(c).getBoolean(K_ENABLED, true);
            apply(c, on);
            if (on) openOurs(c);
        }
    }

    /** Logica di avvio e riconferma della home attive? */
    public static boolean active(Context c) {
        return enabled(c) && !HomeLock.uninstalling(c);   // 1.0.4: durante la disinstallazione comanda la home MG
    }

    public static String reason(Context c) {
        if (HomeLock.uninstalling(c)) return "disinstallazione in corso";
        if (officina(c)) return "officina";
        if (OfficinaComune.active(c)) return "officina comune (MG4 Store)";
        return sp(c).getBoolean(K_ENABLED, true) ? "attiva" : "interruttore spento";
    }

    /** Officina attiva (la scadenza la chiude da sola). */
    public static boolean officina(Context c) {
        long until = sp(c).getLong(K_UNTIL, 0);
        if (until <= 0) return false;
        if (System.currentTimeMillis() >= until) {
            end(c, "scadenza");
            return false;
        }
        return true;
    }

    public static long officinaUntil(Context c) {
        return sp(c).getLong(K_UNTIL, 0);
    }

    public static String officinaDate(Context c) {
        return new SimpleDateFormat("dd/MM", Locale.US).format(new Date(officinaUntil(c)));
    }

    /** Controllo della scadenza (all'accensione e periodicamente). */
    public static void checkExpiry(Context c) {
        officina(c);
        OfficinaComune.check(c, "controllo periodico");
    }

    /** Interruttore "Usa come home predefinita". Riaccenderlo durante l'officina la annulla. */
    public static void setEnabled(Context c, boolean on) {
        if (on) HomeDefault.request(c);   // 1.0.0: solo un gesto dell'utente toglie la home a un altro launcher
        if (on && sp(c).getLong(K_UNTIL, 0) > 0) {
            sp(c).edit().putBoolean(K_PREV, true).apply();
            end(c, "interruttore");
            return;
        }
        sp(c).edit().putBoolean(K_ENABLED, on).apply();
        apply(c, on);
        if (on) openOurs(c);
        else openMg(c);
    }

    /** Attiva l'officina per alcuni giorni. */
    public static void startOfficina(Context c, int days) {
        boolean prev = sp(c).getBoolean(K_ENABLED, true);
        long until = System.currentTimeMillis() + days * 24L * 60 * 60 * 1000;
        sp(c).edit().putBoolean(K_PREV, prev).putBoolean(K_ENABLED, false).putLong(K_UNTIL, until).apply();
        Diag.put("officina", "attiva fino al " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(until)));
        apply(c, false);
        openMg(c);
    }

    /** Fine dell'officina: interruttore com'era, aggiornamenti di nuovo attivi, launcher riaperto se serve. */
    public static void end(Context c, String why) {
        SharedPreferences s = sp(c);
        if (s.getLong(K_UNTIL, 0) <= 0) return;
        boolean prev = s.getBoolean(K_PREV, true);
        s.edit().remove(K_UNTIL).remove(K_PREV).putBoolean(K_ENABLED, prev).apply();
        Diag.put("officina", "disattiva (motivo: " + why + ")");
        if (OfficinaComune.active(c)) {   // 1.0.2 aggiunta G: resta l'officina comune dello Store
            Diag.put("officina", "disattiva la nostra, resta quella comune fino al "
                    + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(OfficinaComune.until(c))));
            return;
        }
        apply(c, prev);
        if (prev) openOurs(c);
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
