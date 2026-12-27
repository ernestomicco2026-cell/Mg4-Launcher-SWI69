// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * Di chi è la home (senza Android, provabile a parte). Il launcher prende la home solo se non ce l'ha nessuno, se ce
 * l'ha il sistema o la home MG, o se l'utente accende l'interruttore. Un altro launcher scelto dall'utente resta al suo
 * posto, e se Android deve ancora chiedere quale usare la domanda si lascia a schermo.
 */
public final class HomeRule {
    public enum Action {
        /** è già la nostra */ KEEP,
        /** la prendiamo */ TAKE,
        /** l'utente usa un altro launcher */ LEAVE,
        /** Android sta per chiedere: sceglie l'utente */ ASK
    }

    private HomeRule() {}

    /** true se pkg è un launcher installato dall'utente (non nostro, non MG, non di Android). */
    public static boolean thirdParty(String pkg, String us) {
        return pkg != null && !pkg.isEmpty() && !pkg.equals(us) && !pkg.equals("android")
                && !pkg.startsWith("com.android.") && !pkg.startsWith("com.saicmotor");
    }

    /**
     * @param current   pacchetto che Android aprirebbe ora come home ("android" = finestra di scelta, "" = nessuno)
     * @param chosen    altro launcher usato l'ultima volta come home e ancora installato, oppure null
     * @param ask       c'è un altro launcher su cui l'utente non ha ancora scelto ({@link #newLauncher})
     * @param requested l'utente ha appena acceso "usa come home predefinita"
     */
    public static Action decide(String current, String us, String chosen, boolean ask, boolean requested) {
        if (us.equals(current)) return Action.KEEP;
        if (requested) return Action.TAKE;
        if (thirdParty(current, us) || chosen != null) return Action.LEAVE;
        return "android".equals(current) && ask ? Action.ASK : Action.TAKE;
    }

    /**
     * 1.0.0 (punto 2b): esito della riga verifica.avvio. ✗ solo se la home MG è spenta e manca la riserva di Android
     * (rischio di schermo fermo sul logo), oppure se la home dovrebbe essere la nostra e non lo è.
     */
    public static boolean avvioOk(boolean riserva, boolean mgSpenta, boolean dovrebbeNostra, boolean nostra) {
        if (mgSpenta && !riserva) return false;
        return !dovrebbeNostra || nostra;
    }

    /**
     * 1.0.0: c'è un launcher installato che non c'era quando la home era la nostra? Allora la scelta è dell'utente.
     *
     * @param others altri launcher installati e attivi adesso
     * @param seen   quelli presenti l'ultima volta che la home era la nostra (null = mai annotati)
     */
    public static boolean newLauncher(java.util.Collection<String> others, java.util.Collection<String> seen) {
        return !others.isEmpty() && (seen == null || !seen.containsAll(others));
    }

    /**
     * 1.0.2 aggiunta P (log SWI69, 3 auto): la home risulta com.android.provision, la schermata della PRIMA
     * CONFIGURAZIONE di Android, rimasta attiva anche a configurazione finita. Ha priorità più alta dei launcher e Android
     * la sceglie sempre, ignorando la home predefinita. A fine configurazione Android la spegne da sé; si spegne qui solo
     * se: la home risolta è quella, la configurazione è davvero finita (user_setup_complete=1 E device_provisioned=1),
     * c'è la home di riserva di Android (FallbackHome) e la nostra home è attiva. Mai durante una configurazione vera.
     */
    public static boolean fixProvision(String current, int userSetupComplete, int deviceProvisioned, boolean fallback, boolean oursActive) {
        return "com.android.provision".equals(current) && userSetupComplete == 1 && deviceProvisioned == 1 && fallback && oursActive;
    }
}
