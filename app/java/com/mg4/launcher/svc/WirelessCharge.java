package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/**
 * 0.6.9 (come SWI68 1.3.8, punto 4A): icona della ricarica wireless del telefono nella barra del launcher. Opzione
 * SPENTA di serie.
 * <p>
 * Solo lettura. SWI69: stato dalla proprietà CarService 0x2140f445 (CarBMSManager.ID_PHONE_WIRELESS_CHAEGER_WORKING_STATE,
 * la stessa della SystemUI R45), letta da VehicleEvents ogni 10 s. Valori: 0 riservato/spento, 1 in attesa, 2 in carica,
 * 3 sovratensione, 4 sottotensione, 5 oggetto estraneo, 6 sovratemperatura, 7 altro guasto, 8 bloccata dal sistema
 * chiave (PEPS).
 * <p>
 * Presenza del caricatore (diversa dalla SWI68): ICarConfigService.getWirelessChargingConfig (57), come la SystemUI R45:
 * 1, 2, 3 = presente; 0 o -1 = assente, e allora la voce nelle impostazioni non compare. Solo se la configurazione non si
 * legge si usa la regola della SWI68: presente dopo il primo valore diverso da 0. Log ricarica.wireless, controllo
 * verifica.ricaricaWireless.
 */
public final class WirelessCharge {
    public static final int HIDDEN = 0, CHARGING = 1, WARNING = 2;

    /** Per la barra della home (sul thread principale). */
    public interface Listener {
        void onWireless(int value);
    }

    private static volatile int value = Integer.MIN_VALUE;
    /** Primo valore diverso da 0 visto (ripiego se la configurazione non si legge). */
    private static volatile boolean seen;
    private static volatile boolean fodToastDone;
    private static volatile Listener ui;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private WirelessCharge() {}

    public static void start(Context c) {
        VehicleEvents.add(new VehicleEvents.Listener() {
            @Override
            public void onWireless(int v, long at) {
                update(v);
            }
        });
        int v = VehicleEvents.wireless();
        if (v != Integer.MIN_VALUE) update(v);
    }

    static synchronized void update(int v) {
        int before = value;
        if (v == before) return;
        value = v;
        boolean wasPresent = present();
        if (v != 0 && v != Integer.MIN_VALUE) seen = true;
        Diag.put("ricarica.wireless", "valore " + Studio.wirelessText(v) + " (prima " + (before == Integer.MIN_VALUE ? "nessuna lettura" : Studio.wirelessText(before))
                + ") · caricatore " + presenceText(wasPresent)
                + " · icona " + (state(v) == CHARGING ? "in carica" : state(v) == WARNING ? "avviso" : "nascosta")
                + " · " + VehicleEvents.mode("ricarica"));
        Listener l = ui;
        if (l != null) MAIN.post(() -> l.onWireless(v));
    }

    public static void setListener(Listener l) {
        ui = l;
        if (l != null && value != Integer.MIN_VALUE) {
            int v = value;
            MAIN.post(() -> l.onWireless(v));
        }
    }

    /** Opzione cambiata: la barra si ridisegna con l'ultimo valore. */
    public static void refreshUi() {
        Listener l = ui;
        int v = value;
        if (l != null && v != Integer.MIN_VALUE) MAIN.post(() -> l.onWireless(v));
    }

    public static int value() {
        return value;
    }

    /** Caricatore presente: dalla configurazione dell'auto (57), oppure, se non si legge, primo valore diverso da 0. */
    public static boolean present() {
        int cfg = VehicleEvents.wirelessConfig();
        if (cfg != VehicleEvents.CFG_UNKNOWN) return cfg >= 1 && cfg <= 3;
        return seen;
    }

    static String presenceText(boolean wasPresent) {
        int cfg = VehicleEvents.wirelessConfig();
        if (cfg != VehicleEvents.CFG_UNKNOWN) return (cfg >= 1 && cfg <= 3 ? "presente" : "assente") + " (getWirelessChargingConfig = " + cfg + ")";
        return seen ? (wasPresent ? "presente" : "presente (primo valore diverso da 0, configurazione non letta)") : "non ancora visto (configurazione non letta)";
    }

    /** Cosa mostra l'icona per un valore. */
    public static int state(int v) {
        if (v == 2) return CHARGING;
        if (v >= 3 && v <= 7) return WARNING;
        return HIDDEN;   // 0, 1, 8 e valori sconosciuti
    }

    /** Il messaggio «oggetto estraneo» si mostra una volta sola per accensione. */
    public static synchronized boolean takeFodToast() {
        if (fodToastDone) return false;
        fodToastDone = true;
        return true;
    }

    /** verifica.ricaricaWireless: [ok, testo]. */
    public static Object[] check(Context c) {
        boolean on = new com.mg4.launcher.ui.Prefs(c).wirelessIcon();
        String v = value == Integer.MIN_VALUE ? "non ancora letta" : Studio.wirelessText(value);
        if (value == Integer.MIN_VALUE) return new Object[]{false, "non disponibile: lettura della ricarica wireless non riuscita finora ("
                + VehicleEvents.mode("ricarica") + ")"};
        if (!present()) return new Object[]{true, "caricatore " + presenceText(false) + " · valore " + v + ": voce nascosta"};
        return new Object[]{true, "caricatore presente · valore " + v + " · icona " + (on ? "accesa" : "spenta (di serie)")
                + " · " + VehicleEvents.mode("ricarica")};
    }

    /** Per le prove. */
    static synchronized void resetForTest() {
        value = Integer.MIN_VALUE;
        seen = false;
        fodToastDone = false;
        ui = null;
    }
}
