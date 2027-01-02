// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;

import java.util.HashMap;
import java.util.Map;

/**
 * Veicolo, versione SWI69 (EH32 Color Radio). Stessa interfaccia della versione SWI68, ma con i servizi della SWI69:
 * <ul>
 *   <li>com.saicmotor.caradapter: "hub" (ICarAdapterService.queryClient(codice)) che restituisce i binder di
 *       ricarica, clima, luci, configurazione, quadro e impostazioni veicolo, come la home originale (carapi);</li>
 *   <li>gestore batteria "bms" del CarService (CarBms): percentuale, potenza e i comandi di ricarica, come la
 *       pagina Gestione ricarica dell'app Energia (com.saicmotor.saicev, schede EH32 EU/UK);</li>
 *   <li>proprietà del CarService (CarProps): pressione pneumatici e temperatura interna.</li>
 * </ul>
 */
public final class VehicleClient {
    private static final String PKG = "com.saicmotor.caradapter";
    private static final String ACTION = "com.saicmotor.caradapter.CarAdapterService";

    private static final String HUB = "com.saicmotor.carapi.ICarAdapterService";
    private static final int HUB_QUERY_CLIENT = 1;
    private static final int BIND_EV = 4, BIND_HVAC = 7, BIND_CONFIG = 2, BIND_LAMP = 13, BIND_IPK = 5, BIND_VS = 8;

    private static final String EV = "com.saicmotor.carapi.ev.ICarEvService";
    private static final int EV_PERCENT = 3;          // int  getChargePercentChange
    private static final int EV_STATUS = 4;           // int  getChargeStatus (stessi codici della SWI68)
    private static final int EV_REMAIN_TIME = 6;      // int  getChargingRemainTime (minuti)
    private static final int EV_DISCHG_TIME = 7;      // int  getDisChargingRemainTime
    private static final int EV_UNITS = 11;           // int  getDistanceUnits (0 = km, 1 = miglia)
    private static final int EV_RANGE = 12;           // int  getCurrentRange
    private static final int EV_CHG_CTRL = 20;        // int  getChargeCtrlStatus
    private static final int EV_DISCHG_CTRL = 24;     // int  getDisChargeCtrl
    public static final int CTRL_START = 1, CTRL_STOP = 2, CTRL_PREPARING = 3;
    /** Correnti di ricarica AC ammesse dall'auto (codici 1..4, CarBMSManager.ALTNG_CHRG_CRNT_*). */
    public static final String[] CURRENT_LABELS = {"6 A", "8 A", "16 A", "Max"};

    private static final String AC = "com.saicmotor.carapi.hvac.ICarHvacService";
    private static final int AC_SWITCH_POWER = 5;     // void switchHvacPowerStatus()
    private static final int AC_GET_POWER = 6;        // bool getHvacPowerStatus
    private static final int AC_SWITCH_AUTO = 9;      // void switchAutoStatus()
    private static final int AC_GET_AUTO = 10;        // bool getAutoStatus
    private static final int AC_SET_FAN = 19;         // void setFanSpeed(int)
    private static final int AC_GET_FAN = 20;         // int  getFanSpeed
    private static final int AC_SET_DRV_TEMP = 21;    // void setDriverTemperature(float)
    private static final int AC_GET_DRV_TEMP = 22;    // float getDriverTemperature
    private static final int AC_GET_OUT_TEMP = 25;    // float getOutSideTemperature
    private static final int AC_SWITCH_AC = 7, AC_GET_AC = 8;                 // switchACStatus / getACStatus
    private static final int AC_SWITCH_DEFROST = 27, AC_GET_DEFROST = 28;     // parabrezza
    /**
     * 0.4.6 (punto 10, PR #39 della SWI68 di sommistica): direzione dell'aria e lunotto, come l'app clima originale EH32
     * (HvacMainFragment t11_eh32): setFanDirection(int) / getFanDirection, gli stessi 7 modi SAIC della SWI68 (0 viso … 6)
     * (0 viso, 1 viso+piedi, 2 piedi, 3 parabrezza+piedi, 4 parabrezza, 5 tutti, 6 parabrezza+viso);
     * lunotto switchRearDefrostStatus() che commuta, getRearDefrostStatus (boolean).
     */
    private static final int AC_SET_FAN_DIR = 17, AC_GET_FAN_DIR = 18, AC_SWITCH_REAR_DEFROST = 29, AC_GET_REAR_DEFROST = 30;
    // ricircolo, come la barra clima della home originale: "cambia" senza argomenti; 0 interno, 1 esterno, 2 auto
    private static final int AC_SWITCH_LOOP = 15, AC_GET_LOOP = 16;
    /** 0.4.2 (punto 9): come l'app clima originale EH32: sedili switchSeatHeatStatus(1 sinistro / 2 destro), getSeatHeatStatus(lato);
     *  volante setSteeringWheelHeatStatus(1) che commuta, getSteeringWheelHeatStatus (3 = acceso). */
    private static final int AC_SWITCH_SEAT_HEAT = 31, AC_GET_SEAT_HEAT = 32, AC_SET_WHEEL_HEAT = 70, AC_GET_WHEEL_HEAT = 71;

    // fendinebbia, come la schermata dell'auto originale: set(1) = "premuto" (commuta), get 1 = acceso
    private static final String LAMP = "com.saicmotor.carapi.lamp.ICarLampService";
    private static final int LAMP_SET_REAR_FOG = 30, LAMP_GET_REAR_FOG = 31, LAMP_SET_FRONT_FOG = 40, LAMP_GET_FRONT_FOG = 41;
    /** 0.4.2: anabbaglianti (0/1), luci di posizione (3 = accese), interruttore luci (1 = anabbaglianti a mano), come la home originale. */
    private static final int LAMP_GET_DIPD_BEAM = 42, LAMP_GET_SIDE_LIGHT = 43, LAMP_GET_SWITCH_POS = 44;
    private static final String CONFIG = "com.saicmotor.carapi.config.ICarConfigService";
    private static final int CONFIG_FRONT_FOG = 60;   // getFrontFrogConfigData: 0 = fendinebbia anteriori presenti
    // assistenza alla guida, come l'app Impostazioni veicolo originale della SWI69 R45 (ICarConfigService)
    private static final int CONFIG_LKA = 20;         // getLkaConfigData: 0 = LKA presente, 1 assente
    private static final int CONFIG_ONE_PEDAL = 43;
    /** getRvcAvmConfigData, come la home originale SWI69 R45: 0 = nessuna telecamera; 1, 2, 4 = EVS; 3 = AVM; 5 = AVM quadro. */
    private static final int CONFIG_RVC_AVM = 11;
    /** 0.4.2 (punto 9): configurazione usata dall'app clima originale EH32 (HvacService/HvacMainFragment t11_eh32). */
    private static final int CONFIG_CAR_MODEL = 8, CONFIG_SEAT_HEAT = 23, CONFIG_WHEEL_HEAT = 52;
    /** Modelli per cui l'app clima originale mostra il volante riscaldato (AppCache.hasSteeringWheelHeatEH32CarModeConfig). */
    private static final int[] WHEEL_HEAT_MODELS = {69, 130, 131, 166, 173, 177, 132, 198, 200};   // getOnePedalConfig: 0 = One Pedal presente (H17A), 1 assente
    private static final String VS = "com.saicmotor.carapi.vs.ICarVehicleSettingService";
    // LKA (getLasMode/setLasMode): 0 nessuna richiesta, 1 spento, 2 LDW, 3 LDP, 4 LKA, 5 ELK
    private static final int VS_SET_LAS = 30, VS_GET_LAS = 31;
    // One Pedal: setSignalPedalState / getSignalPedalState (1 acceso, 0 spento) / getSignalPedalEnable (blocco:
    // 1 limite di carica, 2 sistema frenante, 3 condizioni, 0 nessuno)
    private static final int VS_SET_OPD = 162, VS_GET_OPD = 163, VS_GET_OPD_INHIBIT = 164;
    // chiavi dello stato "previsto" (diverse dai codici delle luci: 31 è anche il retronebbia)
    private static final int K_LKA = 80031, K_OPD = 80163;
    // assistente di guida (ACC/TJA) e pedale del freno (0.3.8 / 0.2.5): stesse proprietà dell'auto della SWI68
    private static final int VS_SET_ACC_TJA = 152, VS_GET_ACC_TJA = 153, VS_SET_PEDAL = 156, VS_GET_PEDAL = 157;
    private static final int K_ACC_TJA = 80153, K_PEDAL = 80157;
    private static final String IPK = "com.saicmotor.carapi.ipk.ICarIpkService";
    private static final int IPK_TYRE_UNIT = 29;      // 0 bar, 1 kPa, 2 psi (scelta dell'utente sul quadro)
    private static final int IPK_DAY_NIGHT = 23;      // 0.4.2: getClusterDayNightMode (solo diagnostica tema.candidati)

    /**
     * 0.5.0 (porting SWI68 1.2.0 punto 10): modalità di guida, recupero e voci Custom sullo stesso servizio
     * ICarVehicleSettingService EH32 (CarAdapterSettingManager R45, proprietà passate così come sono):
     * setDrivingMode 62 / getDrivingMode 63 (2 Eco, 3 Normal, 4 Sport, 6 Snow, 7 Custom, come DrivingModeTile della
     * SystemUI R45); setRegenerativeLevel 159 / getRegenerativeLevel 160 (0 Basso, 1 Medio, 2 Alto, 3 Adattivo, come
     * RegenerativeTile); getRegenerativeLevelEnable 161 (solo log: il significato del valore non è scritto nel
     * firmware); setSteeringMode 154 / getSteeringMode 155; setPowerTrainCustomMode 177 / getPowerTrainCustomMode 178.
     * Il pedale del freno (Custom) è VS_SET_PEDAL / VS_GET_PEDAL qui sotto.
     */
    private static final int VS_SET_DRIVE_MODE = 62, VS_GET_DRIVE_MODE = 63, VS_SET_REGEN = 159, VS_GET_REGEN = 160,
            VS_GET_REGEN_ENABLE = 161, VS_SET_STEERING = 154, VS_GET_STEERING = 155, VS_SET_POWERTRAIN = 177,
            VS_GET_POWERTRAIN = 178;
    private static final int K_DRIVE = 80063, K_REGEN = 80160, K_STEER = 80155, K_POWER = 80178;

    /** Ventola come la barra del launcher: 0 = clima spento, 1..11, 15 = automatico. */
    public static final int FAN_OFF = 0, FAN_AUTO = 15;
    private static final int FAN_MIN = 1, FAN_MAX = 11;
    /** Per quanto tempo il valore impostato dall'utente prevale sulle letture (che arrivano in ritardo). */
    private static final long HOLD_MS = 4000;

    /**
     * Temperatura nella barra: MG4 EU/UK su SWI69 va da 16 a 30 °C, con LO = 15,5 e HI = 30,5
     * (CarModel.isTempRange16to30CarModel della home originale). Nel launcher: 15 = "LO", 31 = "HI".
     */
    public static final int TEMP_MIN = 15;   // "LO"
    public static final int TEMP_MAX = 31;   // "HI"
    private static final float CAR_LO = 15.5f, CAR_HI = 30.5f;

    /** Istantanea dello stato del veicolo letta dai servizi. */
    public static final class State {
        public boolean connected;
        /** 1.0.4: presa di ricarica BMS_CHRG_PLUG_CNCTNIO (0 cavo inserito, 1 no, -1 non letta). */
        public int plugProp = -1;
        /**
         * 0.4.5: READY vero da SENSOR_EPTRDY (servizio stato auto SAIC, ICarStateService.getSensorEptrdyState):
         * 1 = READY, 0 = non in READY, -1 = sconosciuto. L'accensione (quadro acceso) NON è READY.
         */
        public int ready = -1;
        public String readySource = "non letto";
        /** 0.4.5: marcia dal servizio stato auto (CarState: 1 P, 2 R, 3 N, 4-11 avanti, 0 tra due marce); -1 non letta. */
        public int gear = -1;
        public float speedKmh = Float.NaN;
        public float soc = -1;            // %
        public int rangeKm = -1;
        public int chargingStatus = -1;   // codici SAIC (uguali alla SWI68), vedi chargeText
        public int predictMinutes = -1;
        public float chargeKw = 0;
        /** 0.4.7: tensione della batteria di trazione (BMS PACK_VOL), -1 = non letta. */
        public float batteryVolts = -1;
        public int chargeLimit = -1;      // % (convertito dal codice SAIC)
        public int chargeLimitCode = -1;  // 1..7
        public int currentLimit = -1;     // 1..4 (6 A, 8 A, 16 A, Max), 0 = non disponibile
        public int chargeLock = -1;       // 0.4.0 (punto 6): 1 bloccata, 2 sbloccata, -1 non letta
        public int chargeControl = -1;    // 1 in carica, 2 fermo, 3 in preparazione
        public int dischargeControl = -1; // idem per il V2L
        public int dischargeLimit = -1;   // % sotto cui il V2L si ferma
        public int dischargeMinutes = -1;
        public boolean bmsAvailable;
        public int distUnit = -1;         // 0 km, 1 miglia (dal quadro)
        public int tyreUnitCluster = -1;  // unità pressione del quadro: 0 bar, 1 kPa, 2 psi
        public int dischargeStatus = -1;
        public int loopMode = -1;         // ricircolo: 0 interno, 1 esterno, 2 auto, -1 non supportato
        public int acTemp = -1;           // 15 = LO, 16..30, 31 = HI
        public int hvacPower = -1;
        public int acOn = -1, autoOn = -1, defrostOn = -1;   // 1 acceso, 0 spento, -1 sconosciuto
        /** 0.4.6: direzione dell'aria (modo SAIC 0..6) e lunotto (1/0); -1 non disponibile. */
        public int blowerMode = -1, rearDefrostOn = -1;
        /** Riscaldamento batteria DRVNG_PTC_HEAT: 0.4.9 letto 0 acceso, 1 spento, altro non disponibile (vedi heatOn); MIN_VALUE non leggibile. */
        public int batteryHeat = Integer.MIN_VALUE;
        public int seatLeft = -1, seatRight = -1;          // 0.4.2: livello 0..3, -1 = pulsante nascosto (auto senza o scelta Nascondi)
        public int wheelHeat = -1;                         // 0.4.2: 1 acceso, 0 spento, -1 nascosto
        /** 0.4.2: fari dall'auto: anabbaglianti 0/1, luci di posizione (3 = accese), interruttore (1 = a mano); -1 non letti. */
        public int lowBeam = -1, sideLight = -1, lightSwitch = -1;
        /**
         * 0.6.5 (issue #10): figura dell'auto con «Luci e gomme» accesa. Abbaglianti 0/1 (MAIN_BEAM_LGHT), leva delle
         * frecce 0/1/2/3 ({@link TurnSignal}), temperatura gomme in °C (AS, AD, PS, PD); -1 / NaN = non letti.
         * Letture nuove solo in P e ferma; in marcia restano i valori che il launcher legge già (fari, leva della
         * telecamera delle frecce).
         */
        public int highBeam = -1, lever = -1;
        /** 1.0.5 (punto 2): quando è stata letta la leva (elapsedRealtime, 0 = adesso) e se in P e ferma. */
        public long leverAt;
        public boolean leverParked;
        public float[] tireTemp = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
        /** 0.4.2 (punto 7d): limite di ricarica visibile (auto che supporta il comando o scelta Mostra). */
        public boolean chargeLimitShown;
        /** 0.4.2 (punto 7d): ricarica programmata: modo 1 orario, 2 spenta, 3 fino al limite; -1 = l'auto non la supporta. */
        public int schedMode = -1, schedStartH = -1, schedStartM = -1, schedEndH = -1, schedEndM = -1;
        public float[] tireBar = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};   // AS, AD, PS, PD
        public float insideTemp = Float.NaN;
        public String insideSource = "";            // 0.4.3: da dove arriva la temperatura interna ("" = nessuna fonte valida)
        public int rearFog = -1, frontFog = -1;           // 1 acceso, 0 spento, -1 non disponibile
        public boolean hasFrontFog;
        /** Configurazione telecamere (getRvcAvmConfigData); Integer.MIN_VALUE finché non si sa. */
        public int cameraConfig = Integer.MIN_VALUE;
        public int lka = -1;              // 1 acceso, 0 spento, -1 non disponibile
        public int ihc = -1, signs = -1;  // 1.0.2 (punto 6): abbaglianti automatici e riconoscimento cartelli (1/0/-1)
        public int lkaMode = -1;          // valore grezzo dell'auto (vedi VS_GET_LAS)
        /** Assistente di guida (valori dell'auto): 1 ACC, 2 TJA, 4 spento; -1 non disponibile. */
        public int accTja = -1;
        /** Risposta del pedale del freno (voce della modalità Custom): 1 Comfort, 0 Normal, 2 Sport; -1 non disponibile. */
        public int pedal = -1;
        /** 1.2.0: modalità di guida 2 Eco, 3 Normal, 4 Sport, 6 Snow, 7 Custom; -1 non disponibile. */
        public int driveMode = -1;
        /** 1.2.0: recupero 0 Basso, 1 Medio, 2 Alto, 3 Adattivo; -1 non disponibile. */
        public int regen = -1;
        /** 1.2.0: recupero bloccato dall'auto (getRegenerativeLevelDisable diverso da 0, es. risparmio energetico). */
        public boolean regenLocked;
        /** 1.2.0: frenata rigenerativa (getRegenerativeBrakeSwitch) 1 accesa, 0 spenta, -1 non letta. */
        public int regenSwitch = -1;
        /** 1.2.0: voci Custom potenza e sterzo 1/2/3; -1 non disponibile. */
        public int powertrain = -1, steering = -1;
        public int opd = -1;              // One Pedal Drive: 1 acceso, 0 spento, -1 non disponibile
        public int opdInhibit;            // motivo del blocco OPD (1 in carica, 2 sistema, 3 condizioni), 0 nessuno
        public int fanLevel = -1;         // 0 spenta, 1..max, 15 auto
        public int fanMin = FAN_MIN, fanMax = FAN_MAX;
        public float outsideTemp = -10000f;   // °C
    }

    public interface Listener {
        void onVehicleState(State s);
    }

    private final Context ctx;
    private final ServiceLink hub;
    private final CarBms bms;
    private final Map<Integer, IBinder> subs = new HashMap<>();
    private final HandlerThread thread = new HandlerThread("mg4-vehicle");
    private Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile State last = new State();
    private volatile int pendingTemp = -1, pendingFan = -1;
    private volatile int heldTemp = -1, heldFan = -1;
    private volatile long tempHoldUntil, fanHoldUntil;
    private boolean running;

    public VehicleClient(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        hub = new ServiceLink(ctx, "veicolo", ServiceLink.byAction(PKG, ACTION));
        bms = new CarBms(ctx);
        hub.setOnConnected(() -> {
            synchronized (subs) {
                subs.clear();
            }
            if (bg != null) bg.post(this::poll);
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public State last() {
        return last;
    }

    public void start() {
        if (running) return;
        running = true;
        if (bg == null) {
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        hub.start();
        bms.start();
        bg.post(loop);
        // 1.0.2 aggiunta D (segnalazione SWI132 R25): se la home ha messo l'ascoltatore del consumo prima dell'avvio
        // (bg ancora nullo), il giro della potenza non partiva mai: resume() esce perché running è già vero. Partiva solo
        // spegnendo e riaccendendo «Entrambe» (home ricostruita). Ora parte anche qui.
        if (powerListener != null || powerWanted) restartPower();
    }

    public void stop() {
        pause();
        hub.stop();
    }

    /** Sospende le letture (launcher non visibile) senza scollegarsi dai servizi. */
    public void pause() {
        running = false;
        if (bg != null) {
            bg.removeCallbacks(loop);
            bg.removeCallbacks(powerLoop);
        }
    }

    // ---- 0.4.7 (punto 9, dalla SWI68 1.0.7): consumo istantaneo (potenza della batteria) ---------------------------
    /** kW smussati: positivo = consumo, negativo = recupero; NaN = non leggibile. Sul thread principale. */
    public interface PowerListener {
        void onPower(float kw);
    }

    private volatile PowerListener powerListener;
    private float powerSmooth = Float.NaN;
    private static volatile boolean powerLogged;
    private static final long POWER_MS = 500;   // al massimo 2 volte al secondo

    /**
     * Potenza istantanea = corrente × tensione della batteria di trazione. SWI69 (EH32): proprietà BMS di CarService
     * PACK_CRNT (560002055, A) × PACK_VOL (560002054, V), le stesse della potenza di ricarica. Come sulla SWI68 si
     * considera la corrente positiva in consumo e negativa in recupero: il verso va confermato dai log in auto
     * (consumo.fonte). Solo letture. null = ferma. Solo mentre il launcher è visibile (pause() la ferma).
     */
    public void setPowerListener(PowerListener l) {
        powerListener = l;
        restartPower();
    }

    /**
     * Riparte da zero il giro della potenza. Tutto sul thread di sfondo: lì il giro non può essere a metà, quindi non
     * restano mai due giri insieme (che leggerebbero 4 volte al secondo).
     */
    private void restartPower() {
        Handler h = bg;
        if (h == null) return;
        h.post(() -> {
            h.removeCallbacks(powerLoop);
            powerSmooth = Float.NaN;
            if (powerListener != null || powerWanted) h.post(powerLoop);
        });
    }

    private volatile boolean powerWanted;
    private volatile float powerShown = Float.NaN;

    /** 1.0.3 (punto 5B, PR #86 di rocchellid): ultima potenza letta (kW, smussata; NaN = non letta). */
    public float powerNow() {
        return powerShown;
    }

    /**
     * 1.0.3 (punto 5B): lettura continua della potenza per il grafico dei consumi, anche con la home non visibile.
     * Parte SOLO col grafico acceso e si ferma quando lo si spegne o si spegne l'auto: col grafico spento si legge
     * come prima (solo per la barra del consumo o la luce di stop, home visibile).
     */
    public void keepPower(boolean on) {
        if (powerWanted == on) return;
        powerWanted = on;
        if (!on) powerShown = Float.NaN;
        restartPower();
    }

    /** Toglie l'ascoltatore solo se è ancora quello dato (una home ricostruita ha già messo il suo). */
    public void clearPowerListener(PowerListener l) {
        if (powerListener == l) setPowerListener(null);
    }

    private final Runnable powerLoop = new Runnable() {
        @Override
        public void run() {
            PowerListener l = powerListener;
            if ((l == null && !powerWanted) || !running) return;
            float kw = Float.NaN;
            try {
                if (last.connected && bms.isReady()) {
                    float a = bms.getFloat(CarBms.PACK_CRNT), v = bms.getFloat(CarBms.PACK_VOL);
                    // tensione fuori scala o valori non letti = dato non valido
                    if (ok(a) && ok(v) && v > 100 && v < 1000 && Math.abs(a) < 1000) kw = a * v / 1000f;
                    if (!powerLogged) {
                        powerLogged = true;
                        Diag.put("consumo.fonte", "BMS PACK_CRNT 560002055 × PACK_VOL 560002054 · "
                                + (Float.isNaN(kw) ? "non leggibile (" + a + " A / " + v + " V)"
                                : String.format(java.util.Locale.US, "primo valore %.1f kW (%.1f A × %.0f V, ricarica %d)", kw, a, v, last.chargingStatus)));
                    }
                }
            } catch (Exception ignored) {
            }
            // smussatura esponenziale: la barra non balla a ogni lettura
            if (Float.isNaN(kw)) powerSmooth = Float.NaN;
            else powerSmooth = Float.isNaN(powerSmooth) ? kw : powerSmooth + 0.3f * (kw - powerSmooth);
            final float out = powerSmooth;
            powerShown = out;
            main.post(() -> {
                PowerListener cur = powerListener;
                if (cur != null) cur.onPower(out);
            });
            if (bg != null) bg.postDelayed(this, POWER_MS);
        }
    };

    /** true se la potenza della batteria si legge (per mostrare l'opzione nelle impostazioni). */
    public static boolean powerReadable(State s) {
        return s != null && s.connected && s.batteryVolts > 100 && s.batteryVolts < 1000;
    }

    public void resume() {
        if (bg == null || running) return;
        running = true;
        bg.post(loop);
        if (powerListener != null || powerWanted) restartPower();
    }

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            poll();
            bg.postDelayed(this, 2000);
        }
    };

    private IBinder sub(int code) throws RemoteException {
        synchronized (subs) {
            IBinder b = subs.get(code);
            if (b != null && b.isBinderAlive()) return b;
        }
        IBinder h = hub.binder();
        if (h == null) return null;
        IBinder b = Rpc.callBinder(h, HUB, HUB_QUERY_CLIENT, p -> p.writeInt(code));
        if (b != null) {
            synchronized (subs) {
                subs.put(code, b);
            }
        }
        return b;
    }

    /** 1.0.5 (studio dei dati 4G): l'hub CarAdapterService è collegato. */
    boolean hubConnected() {
        return hub.isConnected();
    }

    /** 0.4.7 (diagnostica completa): servizio del hub per codice, solo per letture; null se non c'è. */
    public IBinder subService(int code) {
        try {
            return sub(code);
        } catch (Throwable e) {
            return null;
        }
    }

    private void forget(int code) {
        synchronized (subs) {
            subs.remove(code);
        }
    }

    /** Limite di ricarica: codice 1 = 40% … 7 = 100% (CarBMSManager.CHRG_TRGT_SOC_*). */
    static int limitPercent(int code) {
        if (code >= 1 && code <= 7) return (code + 3) * 10;
        return -1;
    }

    /** Temperatura dell'auto (°C, a mezzi gradi) → valore della barra (15 = LO … 31 = HI). */
    static int tempFromCar(float f) {
        if (Float.isNaN(f) || f <= 0) return -1;
        if (f <= CAR_LO + 0.01f) return TEMP_MIN;
        if (f >= CAR_HI - 0.01f) return TEMP_MAX;
        return Math.max(TEMP_MIN + 1, Math.min(TEMP_MAX - 1, Math.round(f)));
    }

    /** Valore della barra → temperatura da inviare all'auto. */
    static float tempToCar(int v) {
        if (v <= TEMP_MIN) return CAR_LO;
        if (v >= TEMP_MAX) return CAR_HI;
        return v;
    }

    private static boolean ok(float v) {
        return !Float.isNaN(v);
    }

    private int distUnit = -1;

    private void poll() {
        State s = new State();
        s.connected = hub.isConnected();
        long now = android.os.SystemClock.uptimeMillis();
        if (s.connected) {
            try {
                IBinder e = sub(BIND_EV);
                if (e != null) {
                    s.soc = Rpc.callInt(e, EV, EV_PERCENT);
                    s.rangeKm = Rpc.callInt(e, EV, EV_RANGE);
                    s.chargingStatus = Rpc.callInt(e, EV, EV_STATUS);
                    s.predictMinutes = Rpc.callInt(e, EV, EV_REMAIN_TIME);
                    s.dischargeStatus = Rpc.callInt(e, EV, EV_DISCHG_CTRL);
                    if (isDischarging(s.chargingStatus)) s.dischargeMinutes = Rpc.callInt(e, EV, EV_DISCHG_TIME);
                    if (distUnit < 0) distUnit = Rpc.callInt(e, EV, EV_UNITS);
                    s.distUnit = distUnit;
                    Diag.put("veicolo.autonomia", s.rangeKm + " (unità " + distUnit + ")");
                    Diag.put("veicolo.statoRicarica", s.chargingStatus);
                    Diag.put("veicolo.minutiRicarica", s.predictMinutes);
                    Diag.put("veicolo.comandoRicarica(ev)", Rpc.callInt(e, EV, EV_CHG_CTRL));
                    Diag.put("veicolo.statoScarica(V2L)", s.dischargeStatus);
                }
            } catch (Exception ex) {
                Diag.error("ricarica", ex.toString());
                forget(BIND_EV);
            }
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) {
                    sendPending(a);
                    boolean power = Rpc.callBool(a, AC, AC_GET_POWER);
                    boolean auto = Rpc.callBool(a, AC, AC_GET_AUTO);
                    float drv = Rpc.callFloat(a, AC, AC_GET_DRV_TEMP);
                    int readTemp = tempFromCar(drv);
                    s.acTemp = (now < tempHoldUntil && heldTemp > 0) ? heldTemp : readTemp;
                    int speed = Rpc.callInt(a, AC, AC_GET_FAN);
                    int readFan = !power ? FAN_OFF : auto ? FAN_AUTO : speed;
                    s.fanLevel = (now < fanHoldUntil && heldFan >= 0) ? heldFan : readFan;
                    s.hvacPower = power ? 1 : 0;
                    Studio.hvacPower(s.hvacPower);   // 0.6.8 (come SWI68 1.3.7): studio della SystemUI (nessuna lettura in più)
                    s.outsideTemp = Rpc.callFloat(a, AC, AC_GET_OUT_TEMP);
                    // 0.9.3: valore non valido (flag del firmware, come il SystemUI originale) o -40 di "nessun dato": non si mostra
                    float rawOut = s.outsideTemp;
                    int outV = outValid;
                    // 0.3.8/0.2.5: qui "nessun dato" vale 0, uguale a 0 °C veri: lo 0 si mostra solo se l'auto lo dà per valido
                    boolean outBad = outV == 1 || rawOut <= -39.5f || (rawOut == 0f && outV != 0);
                    if (outBad) s.outsideTemp = -10000f;
                    else lastOutside = rawOut;
                    Diag.put("clima.tempEsterna", rawOut + (outV == Integer.MIN_VALUE ? "" : " · validità " + (outV == 0 ? "ok" : outV == 1 ? "NON valida" : String.valueOf(outV)))
                            + (outBad ? " → nascosta" : ""));
                    Diag.put("clima.tempGuidatore", drv + (s.acTemp != readTemp ? " (richiesta " + s.acTemp + ")" : ""));
                    Diag.put("clima.ventola", speed + (auto ? " auto" : "") + (s.fanLevel != readFan ? " (richiesta " + s.fanLevel + ")" : ""));
                    Diag.put("clima.accensione", power);
                    s.acOn = held(BIND_HVAC, AC_GET_AC, Rpc.callBool(a, AC, AC_GET_AC) ? 1 : 0, now);
                    s.autoOn = held(BIND_HVAC, AC_GET_AUTO, auto ? 1 : 0, now);
                    s.defrostOn = held(BIND_HVAC, AC_GET_DEFROST, Rpc.callBool(a, AC, AC_GET_DEFROST) ? 1 : 0, now);
                    Diag.put("clima.ac/auto/sbrinamento", s.acOn + " / " + s.autoOn + " / " + s.defrostOn);
                    // 0.4.6: letture facoltative, isolate (se non vanno non fermano il resto del clima)
                    if (dirSupported) {
                        try {
                            int mode = Rpc.callInt(a, AC, AC_GET_FAN_DIR);
                            s.blowerMode = held(BIND_HVAC, AC_GET_FAN_DIR, mode >= 0 && mode <= 6 ? mode : -1, now);
                        } catch (Exception ex) {
                            dirSupported = false;
                            Diag.put("clima.direzione", "non supportata: " + ex.getClass().getSimpleName());
                        }
                    }
                    if (rearSupported) {
                        try {
                            s.rearDefrostOn = held(BIND_HVAC, AC_GET_REAR_DEFROST, Rpc.callBool(a, AC, AC_GET_REAR_DEFROST) ? 1 : 0, now);
                        } catch (Exception ex) {
                            rearSupported = false;
                            Diag.put("clima.lunotto", "non supportato: " + ex.getClass().getSimpleName());
                        }
                    }
                    Diag.putQuiet("clima.direzione/lunotto", s.blowerMode + " / " + s.rearDefrostOn);
                    if (loopSupported) {
                        try {
                            int loop = Rpc.callInt(a, AC, AC_GET_LOOP);
                            s.loopMode = held(BIND_HVAC, AC_GET_LOOP, loop >= 0 && loop <= 2 ? loop : -1, now);
                            Diag.put("clima.ricircolo", loop + " (0 interno, 1 esterno, 2 auto)");
                        } catch (Exception ex) {
                            loopSupported = false;   // non si richiede più: il pulsante resta nascosto
                            Diag.put("clima.ricircolo", "non supportato: " + ex.getClass().getSimpleName());
                        }
                    }
                }
            } catch (Exception ex) {
                Diag.error("clima", ex.toString());
                forget(BIND_HVAC);
            }
            readHeat(s, now);
            readCluster(s);
        }
        readLamps(s);
        readBms(s, now);
        readCarProps(s);
        readInside(s);
        readChargeSignals(s);
        last = s;
        lastShared = s;
        main.post(() -> {
            if (listener != null) listener.onVehicleState(s);
        });
    }

    private boolean loopSupported = true;
    private boolean limitSupported;

    /** Unità della pressione scelta sul quadro (per "Automatica"). */
    private void readCluster(State s) {
        if (clusterUnit != Integer.MIN_VALUE && android.os.SystemClock.uptimeMillis() - clusterAt < 60_000) {
            s.tyreUnitCluster = clusterUnit;
            return;
        }
        try {
            IBinder ipk = sub(BIND_IPK);
            if (ipk != null) {
                clusterUnit = Rpc.callInt(ipk, IPK, IPK_TYRE_UNIT);
                clusterAt = android.os.SystemClock.uptimeMillis();
                try {
                    clusterDayNight = Rpc.callInt(ipk, IPK, IPK_DAY_NIGHT);
                } catch (Exception ignored) {
                }
                Diag.put("tpms.unitàQuadro", clusterUnit + " (0 bar, 1 kPa, 2 psi)");
            }
        } catch (Exception e) {
            forget(BIND_IPK);
        }
        s.tyreUnitCluster = clusterUnit == Integer.MIN_VALUE ? -1 : clusterUnit;
    }

    private int clusterUnit = Integer.MIN_VALUE;
    private volatile int clusterDayNight = Integer.MIN_VALUE;
    private long clusterAt;

    /** Gestore batteria: percentuale con decimali, potenza, limite e comandi di ricarica (come l'app Energia). */
    private void readBms(State s, long now) {
        if (!bms.isReady()) {
            Diag.put("bms.letture", "non disponibile");
            return;
        }
        s.bmsAvailable = true;
        s.batteryHeat = batteryHeat();   // 0.4.6 (punto 11): sola lettura
        float socDsp = bms.getFloat(CarBms.PACK_SOC_DSP);
        if (ok(socDsp) && socDsp >= 0 && socDsp <= 100) s.soc = socDsp;
        int code = bms.getInt(CarBms.CHRG_TRGT_SOC);
        if (code >= 1 && code <= 7) {
            s.chargeLimitCode = code;
            s.chargeLimit = limitPercent(code);
        }
        // 0.4.2 (punto 7d): limite mostrato solo se l'auto supporta il comando (lettura valida), o per scelta dell'utente
        if (code >= 1 && code <= 7) limitSupported = true;
        String lm = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getString("limiteRicaricaModo", "auto");
        s.chargeLimitShown = "show".equals(lm) || (!"hide".equals(lm) && limitSupported);
        Diag.putQuiet("ricarica.limite", "supportato " + (limitSupported ? "sì" : "no") + " · valore letto " + code
                + (code >= 1 && code <= 7 ? " (" + limitPercent(code) + "%)" : "") + " · scelta " + lm + " · mostrato " + (s.chargeLimitShown ? "sì" : "no"));
        readSchedule(s, now);
        int lim = held(S_BMS, CarBms.CHRG_TRGT_SOC, s.chargeLimitCode, now);
        if (lim >= 1 && lim != s.chargeLimitCode) {
            s.chargeLimitCode = lim;
            s.chargeLimit = limitPercent(lim);
        }
        int cur = bms.getInt(CarBms.ALTNG_CHRG_CRNT);
        s.currentLimit = held(S_BMS, CarBms.ALTNG_CHRG_CRNT, cur >= 0 && cur <= 4 ? cur : -1, now);
        int ctl = bms.getInt(CarBms.CHRG_CTRL);
        s.chargeControl = held(S_BMS, CarBms.CHRG_CTRL, ctl == Integer.MIN_VALUE ? -1 : ctl, now);
        int v2x = bms.getInt(CarBms.V2X);
        s.dischargeControl = held(S_BMS, CarBms.V2X, v2x == Integer.MIN_VALUE ? -1 : v2x, now);
        int lk = bms.getInt(CarBms.CHRG_LOCK);
        s.chargeLock = held(S_BMS, CarBms.CHRG_LOCK, lk == 1 || lk == 2 ? lk : -1, now);
        Diag.putQuiet("ricarica.bloccoPresa", s.chargeLock > 0 ? (s.chargeLock == 1 ? "bloccata" : "sbloccata") : "non letto");
        int dl = bms.getInt(CarBms.V2X_SP_SOC);
        s.dischargeLimit = dl >= 0 && dl <= 7 ? (dl + 1) * 10 : -1;
        float amps = bms.getFloat(CarBms.PACK_CRNT);
        float volts = bms.getFloat(CarBms.PACK_VOL);
        if (ok(amps) && ok(volts)) s.chargeKw = Math.abs(amps * volts) / 1000f;
        s.batteryVolts = ok(volts) ? volts : -1;   // 0.4.7: per l'opzione del consumo istantaneo
        if (s.rangeKm <= 0) {
            int r = bms.getInt(CarBms.ESTD_ELEC_RNG);
            if (r > 0 && r < 2000) s.rangeKm = r;
        }
        Diag.put("bms.soc", socDsp);
        Diag.put("veicolo.limiteRicarica", "codice " + code + " = " + s.chargeLimit + "%");
        Diag.put("ricarica.comandi", "corrente " + cur + " · avvia/ferma " + ctl + " · V2L " + v2x + " · limite V2L " + dl
                + " · unità " + distUnit);
        Diag.putQuiet("veicolo.correnteA/tensioneV", amps + " / " + volts);
        if (props != null) DoorLock.vehicle(props, props.ready());   // 0.7.5 (SWI68 1.4.4, PR #73): sola lettura, se la proprietà c'è
    }

    // ---- 0.6.5 (issue #10): luci e gomme sulla figura dell'auto ----------------------------------------------------------

    /** Impostazioni → Home «Luci e gomme sulla figura dell'auto» (spenta di serie): la imposta la home. */
    public static volatile boolean figureWanted;
    /** Abbaglianti (YFVehicleProperty.MAIN_BEAM_LGHT, booleana come DIPD_BEAM_LGHT degli anabbaglianti). */
    static final int MAIN_BEAM_LGHT = 555782943;
    /** Temperatura gomme (YFVehicleProperty.SENSOR_TIRE_TEMP_FL/FR/RL/RR, accanto alle pressioni 557847891-894). */
    static final int[] TIRE_TEMP = {557847899, 557847900, 557847901, 557847902};
    private long figureTempAt;
    private int figureHigh = -1;
    private final float[] figureTemp = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private String figureTempRaw = "", figureLast = "";
    /** 1.0.2 aggiunta I: ultimo valore valido di ogni gomma e quando (uptime, -1 = mai), stato per il log. */
    private final float[] tempLast = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private final long[] tempLastAt = {-1, -1, -1, -1};
    private boolean tempFreshNow;
    private int tempState = -1;
    /** 1.0.4 (punto 5): home davanti (la imposta la home), letture in marcia riuscite/fallite, giri falliti di fila, pausa. */
    public static volatile boolean homeShown = true;
    /** 1.0.4 (punto 5): interruttore «Temperatura delle gomme» (spento di serie: nessuna lettura delle temperature). */
    public static volatile boolean tyreTempWanted;
    private int tempMovingOk, tempMovingFail, tempFails, tempVerifiedAt = -1;
    private long tempPauseUntil;

    private void tempVerify(String line) {
        boolean broken = TyreTempRule.movingBroken(tempMovingOk, tempMovingFail);
        Diag.put("verifica.gomme", (broken ? "✗ in marcia nessuna lettura riuscita su " + tempMovingFail + " giri · " : "✓ ")
                + "temperature " + line + " · in marcia letture riuscite " + tempMovingOk + ", fallite " + tempMovingFail
                + " in questo avvio (ogni " + (TyreTempRule.MOVING_EVERY_MS / 1000) + " s con la home davanti, in P ogni "
                + (TyreTempRule.PARKED_EVERY_MS / 1000) + " s) · ultimo valido al più " + (TyreTempRule.MAX_AGE_MS / 60000)
                + " min · solo con l'interruttore acceso");
    }

    private static long newest(long[] a) {
        long m = -1;
        for (long x : a) m = Math.max(m, x);
        return m;
    }

    /**
     * Valori per la figura. Con l'opzione spenta non si legge niente. In P e ferma: abbaglianti e leva a ogni giro,
     * temperatura gomme ogni 5 s (solo proprietà che l'auto elenca: le altre non si chiamano). In marcia (o marcia non
     * ancora letta) nessuna chiamata nuova per abbaglianti e leva: la leva arriva dall'avviso dell'auto o dall'AVM
     * (1.0.5, FigureLever) oppure, come prima, dalla telecamera delle frecce se è già accesa.
     */
    private void readFigure(State s) {
        if (!figureWanted) {
            figureHigh = -1;
            java.util.Arrays.fill(figureTemp, Float.NaN);
            java.util.Arrays.fill(tempLast, Float.NaN);
            java.util.Arrays.fill(tempLastAt, -1);
            java.util.Arrays.fill(s.tireTemp, Float.NaN);
            figureLast = "";
            return;
        }
        boolean stopped = SafetyPause.parked() == 1;
        long now = android.os.SystemClock.uptimeMillis();
        boolean ready = props != null && props.ready();
        if (stopped && ready) {
            figureHigh = props.getBoolQuiet(MAIN_BEAM_LGHT);
            s.leverAt = android.os.SystemClock.elapsedRealtime();   // 1.0.5: vale il più recente tra lettura e avviso
            int lv = TurnSignal.read();
            s.lever = TurnSignal.readable() ? lv : -1;
        } else {
            figureHigh = -1;
            s.lever = com.mg4.launcher.ui.IndicatorCam.lastLever();
            s.leverAt = com.mg4.launcher.ui.IndicatorCam.lastLeverAt();
        }
        s.leverParked = stopped && ready;
        // 1.0.4 (punto 5): temperature lette anche in marcia (ogni 10 s, home davanti), in P ogni 5 s come prima; mai in R
        // o con una telecamera davanti. Stesso filo delle pressioni (questo), mai quello della schermata
        boolean revCam = !stopped && (RetroNet.reverseNow() || RetroNet.cameraAnnouncedNow());
        if (ready && TyreTempRule.plan(tyreTempWanted, stopped, homeShown, revCam, now, figureTempAt, tempPauseUntil) == TyreTempRule.READ) {
            figureTempAt = now;
            StringBuilder raw = new StringBuilder();
            boolean allZero = true, anyAnswer = false;
            int[] v = new int[4];
            long t0 = android.os.SystemClock.uptimeMillis();
            for (int i = 0; i < 4; i++) {
                v[i] = props.getIntQuiet(TIRE_TEMP[i]);
                if (v[i] != Integer.MIN_VALUE) anyAnswer = true;
                if (v[i] != 0 && v[i] != Integer.MIN_VALUE) allZero = false;
                raw.append(i == 0 ? "" : " / ").append(v[i] == Integer.MIN_VALUE ? "?" : String.valueOf(v[i]));
            }
            boolean slow = android.os.SystemClock.uptimeMillis() - t0 > TyreTempRule.SLOW_MS;
            // valore in °C come le altre temperature del CarService; fuori da -30..110 o tutti 0 (sensore che
            // non risponde, come il CarAdapter R45 che restituisce sempre 0) = non mostrata
            float[] fresh = new float[4];
            for (int i = 0; i < 4; i++) fresh[i] = slow || allZero || v[i] == Integer.MIN_VALUE || v[i] < -30 || v[i] > 110 ? Float.NaN : v[i];
            figureTempRaw = raw.toString() + (slow ? " (lenta: giro saltato)" : "");
            boolean anyFresh = false;
            for (int i = 0; i < 4; i++) {
                figureTemp[i] = fresh[i];
                if (!Float.isNaN(fresh[i])) {
                    tempLast[i] = fresh[i];
                    tempLastAt[i] = now;
                    anyFresh = true;
                }
            }
            tempFreshNow = anyFresh;
            if (!stopped) {
                boolean ok = anyFresh && anyAnswer;
                if (ok) tempMovingOk++;
                else tempMovingFail++;
                tempFails = TyreTempRule.fails(ok, tempFails);
                long pu = TyreTempRule.pauseAfter(tempFails, now, tempPauseUntil);
                if (pu != tempPauseUntil) {
                    tempPauseUntil = pu;
                    tempFails = 0;
                    Diag.put("gomme.temp", "in marcia: " + TyreTempRule.MAX_FAILS + " letture fallite di fila, pausa di "
                            + (TyreTempRule.PAUSE_MS / 1000) + " s");
                }
            }
        } else if (!stopped && now - figureTempAt >= TyreTempRule.MOVING_EVERY_MS) {
            // nessuna lettura in questo giro (R, telecamera, home non davanti, pausa): resta l'ultimo valido (max 10 min)
            java.util.Arrays.fill(figureTemp, Float.NaN);
            tempFreshNow = false;
        }
        s.highBeam = figureHigh;
        long tnow = android.os.SystemClock.uptimeMillis();
        boolean anyShown = false;
        for (int i = 0; i < 4; i++) {
            s.tireTemp[i] = TyreTempRule.show(figureTemp[i], tempLast[i], tempLastAt[i], tnow);
            if (!Float.isNaN(s.tireTemp[i])) anyShown = true;
        }
        int tst = TyreTempRule.state(tempFreshNow, anyShown);
        int key = tst * 2 + (stopped ? 0 : 1);
        if (key != tempState) {
            tempState = key;
            long age = Math.round((tnow - newest(tempLastAt)) / 1000f);
            String line = stopped ? TyreTempRule.stateText(tst) + " (in P)"
                    + (tst == TyreTempRule.LAST_VALID ? " · ultimo valido di " + age + " s fa" : "")
                    : TyreTempRule.movingText(tst, age);
            Diag.put("gomme.temp", line);
            tempVerify(line);
        } else if (!stopped && (tempMovingOk + tempMovingFail) % 10 == 0 && tempMovingOk + tempMovingFail != tempVerifiedAt) {
            tempVerifiedAt = tempMovingOk + tempMovingFail;   // ogni 10 giri in marcia si aggiornano i conteggi
            tempVerify(TyreTempRule.stateText(tst));
        }
        String desc = (stopped ? "in P" : "in marcia") + " · anabbaglianti " + s.lowBeam + " · posizione " + s.sideLight
                + " · abbaglianti " + s.highBeam + " · leva " + s.lever + (stopped ? " (" + TurnSignal.source() + ")" : " (telecamera frecce)")
                + " · frecce sulla figura da " + FigureLever.sourceName()
                + " · gomme °C grezzo " + (figureTempRaw.isEmpty() ? "—" : figureTempRaw);
        Diag.putQuiet("home.figura", desc);
        // riga nel log solo quando cambia qualcosa (non a ogni giro)
        if (!desc.equals(figureLast)) {
            figureLast = desc;
            Diag.put("home.figura", desc);
        }
    }

    // ---- TPMS e validità della temperatura esterna dal CarService (0.9.5: la temperatura interna non c'è) ----------------------------------------------

    private CarProps props;
    private static volatile CarProps shared;

    /** Lettore del CarService condiviso (null finché il servizio veicolo non l'ha creato). */
    public static CarProps carProps() {
        return shared;
    }

    private long propsAt;
    private final float[] tireCache = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private volatile int outValid = Integer.MIN_VALUE;
    private volatile float lastOutside = Float.NaN;

    private void readCarProps(State s) {
        if (props == null) {
            props = new CarProps(ctx);
            props.connect();
            shared = props;
        }
        long now = android.os.SystemClock.uptimeMillis();
        if (props.ready() && now - propsAt > 5000) {
            propsAt = now;
            int[] ids = {CarProps.TIRE_FL, CarProps.TIRE_FR, CarProps.TIRE_RL, CarProps.TIRE_RR};
            StringBuilder raw = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                int v = props.getInt(ids[i]);
                tireCache[i] = CarProps.toBar(v);
                raw.append(i == 0 ? "" : " / ").append(v == Integer.MIN_VALUE ? "?" : String.valueOf(v));
            }
            Diag.put("pneumatici (grezzo AS/AD/PS/PD)", raw);
            // 0.9.3: temperatura esterna, validità (0 valida, 1 non valida)
            outValid = props.getIntQuiet(CarProps.HVAC_TEMPERATURE_OUTCARV);
        }
        System.arraycopy(tireCache, 0, s.tireBar, 0, 4);
    }

    // ---- 0.4.2 (punto 3): temperatura interna, solo con l'opzione accesa; mai l'esterna al suo posto -----------

    private long insideAt;
    private float insideCache = Float.NaN;
    private String insideSrc = "";

    private void readInside(State s) {
        android.content.SharedPreferences sp = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        long now = android.os.SystemClock.uptimeMillis();
        if (props == null || !props.ready()) {
            Diag.putQuiet("clima.tempInterna", "CarService non pronto → \"--\"");
            return;
        }
        // 0.4.3 (punto 3): proprietà assente su questa auto (elenco già letto) → l'opzione "Automatico" si nasconde da sola
        boolean missing = !props.has(CarProps.HVAC_TEMPERATURE_CURRENT);
        if (sp.getBoolean("tempInternaAssente", false) != missing) sp.edit().putBoolean("tempInternaAssente", missing).apply();
        String mode = sp.getString("tempInternaModo", null);
        if (mode == null) mode = sp.getBoolean("showInsideTemp", false) ? "auto" : "hide";
        if ("hide".equals(mode)) {
            Diag.putQuiet("clima.tempInterna", "non letta (opzione Nascondi)" + (missing ? " · proprietà assente su questa auto" : ""));
            return;
        }
        if (now - insideAt > 5000) {
            insideAt = now;
            // unica fonte dell'abitacolo: HVAC_TEMPERATURE_CURRENT (tutte le aree). HVAC_AMBIENT_TEMPERATURE è l'ESTERNA: non si usa.
            float best = Float.NaN;
            String src = "nessuna";
            StringBuilder all = new StringBuilder();
            for (int a : props.areasOf(CarProps.HVAC_TEMPERATURE_CURRENT)) {
                float v = props.getFloatQuiet(CarProps.HVAC_TEMPERATURE_CURRENT, a);
                all.append(all.length() == 0 ? "" : ", ").append(a).append('=').append(v);
                if (Float.isNaN(best) && valid(v)) {
                    best = v;
                    src = "HVAC_TEMPERATURE_CURRENT area " + a;
                }
            }
            float out = lastOutside;
            boolean same = !Float.isNaN(best) && !Float.isNaN(out) && Math.abs(best - out) < 0.05f;
            insideCache = best;
            insideSrc = Float.isNaN(best) ? "" : src;
            Diag.putQuiet("clima.tempInterna", (Float.isNaN(best) ? "--" : String.valueOf(best)) + " · fonte " + src
                    + " · valida " + (Float.isNaN(best) ? "no" : "sì") + " · esterna " + (Float.isNaN(out) ? "?" : String.valueOf(out))
                    + (same ? " (uguale all'esterna)" : "") + " · aree [" + all + "]");
        }
        s.insideTemp = insideCache;
        s.insideSource = insideSrc;
    }

    /**
     * Segnali per l'animazione di ricarica (SWI69 R45, famiglia EH32: vale anche per SWI131/SWI132):
     * <ul>
     *   <li>presa: proprietà BMS della SWI68 (YFVehicleProperty BMS_CHRG_PLUG_CNCTNIO 557904904: 0 inserito, 1 no);</li>
     *   <li>0.4.5: READY vero da SENSOR_EPTRDY. Servizio stato auto SAIC: CarAdapterService, codice 11
     *       (BIND_CODE_CAR_STATE), interfaccia com.saicmotor.carapi.carstate.ICarStateService, 8 = getSensorEptrdyState
     *       (CarState: 1 READY, 0 non READY), 3 = isServiceReady, 5 = getGearState. Con il servizio non pronto o un
     *       errore READY resta sconosciuto. L'accensione (2 = quadro acceso) non si usa più come READY;</li>
     *   <li>velocità PERF_VEHICLE_SPEED.</li>
     * </ul>
     */
    private static final int BIND_STATE = 11, ST_SERVICE_READY = 3, ST_ECALL = 4, ST_GEAR = 5, ST_EPTRDY = 8;
    private long ecallAt;
    private static final String STATE_DESC = "com.saicmotor.carapi.carstate.ICarStateService";
    private volatile int plugCache = -1;

    private void readChargeSignals(State s) {
        if (props != null && props.ready()) {
            String[] why = new String[1];
            Integer plug = props.readLight(CarProps.BMS_CHRG_PLUG_CNCTNIO, false, why);
            plugCache = plug == null ? -1 : plug;
            Diag.putQuiet("ricarica.presa.segnale", plug == null ? "non letta (" + why[0] + ")" : (plug == 0 ? "cavo inserito" : "cavo non inserito") + " (" + plug + ")");
        }
        s.plugProp = plugCache;
        s.speedKmh = speedKmh();
        try {
            IBinder st = sub(BIND_STATE);
            if (st == null) {
                s.readySource = "servizio stato auto non disponibile";
            } else {
                Boolean ok = Rpc.call(st, STATE_DESC, ST_SERVICE_READY, Rpc.NONE, p -> p.readInt() != 0);
                int r = Rpc.callInt(st, STATE_DESC, ST_EPTRDY);
                int g = Rpc.callInt(st, STATE_DESC, ST_GEAR);
                if (ok == null || !ok) s.readySource = "SENSOR_EPTRDY, servizio non pronto";
                else if (r == 0 || r == 1) {
                    s.ready = r;
                    s.readySource = "SENSOR_EPTRDY";
                } else s.readySource = "SENSOR_EPTRDY valore " + (r == Integer.MIN_VALUE ? "non letto" : String.valueOf(r));
                if (ok != null && ok && g != Integer.MIN_VALUE && g >= 0 && g <= 11) s.gear = g;
                // 1.0.2 (punto 9): SOLO STUDIO dello stato eCall (tasto SOS della TBox), ogni 5 s, riga solo se cambia
                long nowE = android.os.SystemClock.uptimeMillis();
                if (ecallAt == 0 || nowE - ecallAt >= 5000) {
                    ecallAt = nowE;
                    try {
                        WheelKeyStudy.ecall(Rpc.callInt(st, STATE_DESC, ST_ECALL), null);
                    } catch (Exception e) {
                        WheelKeyStudy.ecall(Integer.MIN_VALUE, e.getClass().getSimpleName());
                    }
                }
            }
        } catch (Exception e) {
            s.readySource = "SENSOR_EPTRDY errore " + e.getClass().getSimpleName();
        }
        Diag.putQuiet("auto.ready", "ready " + s.ready + " (" + s.readySource + ") · marcia " + gearName(s.gear));
        // 0.5.4 (porting della SWI68 1.2.3): scatola nera, solo i cambi di marcia, velocità a 10 km/h, READY, accensione
        int ign = readIgnition();
        SafetyPause.vehicle(s.gear, s.speedKmh, s.ready, ign == Integer.MIN_VALUE ? -1 : ign);
        CameraGuard.ignition(ign == Integer.MIN_VALUE ? -1 : ign, s.ready);   // 0.7.5 (SWI68 1.4.4): accensioni vere dell'auto
        if (s.gear >= 0) VehicleEvents.setGear(s.gear);   // 0.6.9: stessa marcia per la rete di sicurezza della retromarcia
    }

    /** Nome della marcia del servizio stato auto, per i log. */
    public static String gearName(int g) {
        switch (g) {
            case -1: return "non letta";
            case 0: return "tra due marce";
            case 1: return "P";
            case 2: return "R";
            case 3: return "N";
            default: return "D (" + g + ")";
        }
    }

    /** Temperatura interna leggibile? true / false, null finché non si sa (CarService non ancora pronto). */
    public static Boolean insideAvailable() {
        CarProps p = shared;
        if (p == null) return null;
        Boolean a = p.available(CarProps.HVAC_TEMPERATURE_CURRENT), b = p.available(CarProps.HVAC_AMBIENT_TEMPERATURE);
        if (Boolean.TRUE.equals(a) || Boolean.TRUE.equals(b)) return true;
        if (Boolean.FALSE.equals(a) && Boolean.FALSE.equals(b)) return false;
        return null;
    }

    private static boolean valid(float t) {
        return !Float.isNaN(t) && t > -40 && t < 80 && t != 0f;
    }

    private int rvcAvmConfig = Integer.MIN_VALUE;

    /**
     * Telecamere presenti secondo la configurazione dell'auto: true / false, null se non si sa ancora
     * (in quel caso il pulsante 360° resta come prima). Stessi valori della home originale SWI69.
     */
    public static Boolean cameraPresent(int cfg) {
        if (cfg < 0) return null;
        return cfg >= 1 && cfg <= 5;
    }

    /** 0.4.4: rilettura immediata dei fari (prova del Controllo funzioni, fuori dal thread principale). */
    public void refreshLightsNow() {
        Handler h = bg;
        if (h == null) return;
        final Object done = new Object();
        final boolean[] ok = {false};
        h.post(() -> {
            try {
                State s = new State();
                s.connected = last.connected;
                readLamps(s);
            } catch (Throwable ignored) {
            }
            synchronized (done) {
                ok[0] = true;
                done.notifyAll();
            }
        });
        synchronized (done) {   // la prova del Controllo funzioni aspetta la lettura (al massimo 1,5 s)
            long until = android.os.SystemClock.uptimeMillis() + 1500;
            while (!ok[0] && android.os.SystemClock.uptimeMillis() < until) {
                try {
                    done.wait(200);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private void readLamps(State s) {
        if (!s.connected) return;
        try {
            if (rvcAvmConfig < 0) {
                IBinder cfg = sub(BIND_CONFIG);
                if (cfg != null) {
                    rvcAvmConfig = Rpc.callInt(cfg, CONFIG, CONFIG_RVC_AVM);
                    Diag.put("telecamere.config", rvcAvmConfig + " (" + (rvcAvmConfig == 0 ? "nessuna telecamera"
                            : rvcAvmConfig == 3 ? "360° AVM" : rvcAvmConfig == 5 ? "360° AVM quadro"
                            : rvcAvmConfig >= 1 && rvcAvmConfig <= 5 ? "retrocamera / 360° EVS" : rvcAvmConfig < 0 ? "non ancora nota" : "sconosciuta: nessuna telecamera") + ")");
                }
            }
        } catch (Exception e) {
            Diag.error("telecamere.config", e.toString());
        }
        s.cameraConfig = rvcAvmConfig;
        try {
            if (frontFogConfig == Integer.MIN_VALUE) {
                IBinder cfg = sub(BIND_CONFIG);
                if (cfg != null) {
                    frontFogConfig = Rpc.callInt(cfg, CONFIG, CONFIG_FRONT_FOG);
                    Diag.put("luci.fendinebbiaAnterioriConfig", frontFogConfig);
                }
            }
        } catch (Exception e) {
            Diag.error("luci.config", e.toString());
            forget(BIND_CONFIG);
        }
        try {
            IBinder l = sub(BIND_LAMP);
            if (l != null) {
                long now = android.os.SystemClock.uptimeMillis();
                s.rearFog = held(BIND_LAMP, LAMP_GET_REAR_FOG, Rpc.callInt(l, LAMP, LAMP_GET_REAR_FOG) == 1 ? 1 : 0, now);
                s.hasFrontFog = frontFogConfig == 0;
                if (s.hasFrontFog) s.frontFog = held(BIND_LAMP, LAMP_GET_FRONT_FOG, Rpc.callInt(l, LAMP, LAMP_GET_FRONT_FOG) == 1 ? 1 : 0, now);
                Diag.put("luci.fendinebbia ant/post", s.frontFog + " / " + s.rearFog);
                // 0.4.2 (punti 1 e 7b): fari, come li legge la home originale (ModeManager.initCarLampData)
                if (lampStateOk) {
                    try {
                        s.lowBeam = Rpc.callInt(l, LAMP, LAMP_GET_DIPD_BEAM);
                        s.sideLight = Rpc.callInt(l, LAMP, LAMP_GET_SIDE_LIGHT);
                        s.lightSwitch = Rpc.callInt(l, LAMP, LAMP_GET_SWITCH_POS);
                    } catch (Exception ex) {
                        lampStateOk = false;   // servizio senza questi comandi: si passa alle proprietà del veicolo
                        Diag.put("luci.fari", "servizio luci senza stato fari (" + ex.getClass().getSimpleName() + "): uso il CarService");
                    }
                }
            }
        } catch (Exception e) {
            Diag.error("luci", e.toString());
            forget(BIND_LAMP);
        }
        if (s.lowBeam < 0 && props != null && props.ready()) {
            // riserva: proprietà del veicolo usate dalla SystemUI originale (CarLampController)
            s.lowBeam = props.getBoolQuiet(DIPD_BEAM_LGHT);
            int side = props.getIntQuiet(VEH_SIDE_LGHT), sw = props.getIntQuiet(LIGHT_SWITCH_POS_STS);
            s.sideLight = side == Integer.MIN_VALUE ? -1 : side;
            s.lightSwitch = sw == Integer.MIN_VALUE ? -1 : sw;
        }
        // 0.4.3: stato dei fari per il tema automatico (DayNight, uguale alla SWI68): 1 accesi, 0 spenti, -1 non letti
        int before = lightsState;
        lightsState = s.lowBeam == 1 || s.sideLight == 3 || s.lightSwitch == 1 ? 1 : s.lowBeam == 0 || s.sideLight >= 0 ? 0 : -1;
        // 0.4.6 (punto 0c): fari prima non leggibili (servizio non pronto all'avvio) e ora sì: il tema si ridecide subito
        if (before < 0 && lightsState >= 0) DayNight.redecideNow("fari leggibili (" + (lightsState == 1 ? "accesi" : "spenti") + ")");
        else if (before >= 0 && lightsState >= 0 && before != lightsState) DayNight.lightsChanged(lightsState);   // 0.7.2 (punto 9a): il tema segue in ~5 s
        lightsDesc = "anabbaglianti " + s.lowBeam + " · posizione " + s.sideLight + " · interruttore " + s.lightSwitch
                + (lampStateOk ? " (servizio luci)" : " (CarService)");
        Diag.putQuiet("luci.fari", "anabbaglianti " + s.lowBeam + " · posizione " + s.sideLight + " · interruttore " + s.lightSwitch
                + (lampStateOk ? " (servizio luci)" : " (CarService)"));
        readFigure(s);
        readLightsSigns(s);   // 1.0.2 (punto 6): abbaglianti automatici e cartelli (dalla 1.0.1 solo studio)
        try {
            readAssist(s, android.os.SystemClock.uptimeMillis());
        } catch (Exception e) {
            Diag.error("assistenza", e.toString());
            forget(BIND_VS);
        }
    }

    private int lkaConfig = Integer.MIN_VALUE, onePedalConfig = Integer.MIN_VALUE;
    private Boolean vsValid;

    /** Servizio impostazioni veicolo, solo se il collegamento 8 risponde con l'interfaccia giusta. */
    private IBinder vs() throws RemoteException {
        IBinder b = sub(BIND_VS);
        if (b == null) return null;
        if (vsValid == null) {
            String d = b.getInterfaceDescriptor();
            vsValid = VS.equals(d);
            Diag.put("assistenza.servizio", String.valueOf(d));
        }
        return vsValid ? b : null;
    }

    /** LKA e OPD: configurazione letta una volta, stato a ogni giro. Senza configurazione valida il pulsante non c'è. */
    private void readAssist(State s, long now) throws Exception {
        if (lkaConfig == Integer.MIN_VALUE || onePedalConfig == Integer.MIN_VALUE) {
            IBinder cfg = sub(BIND_CONFIG);
            if (cfg == null) return;
            lkaConfig = Rpc.callInt(cfg, CONFIG, CONFIG_LKA);
            onePedalConfig = Rpc.callInt(cfg, CONFIG, CONFIG_ONE_PEDAL);
            Diag.put("assistenza.config", "LKA " + lkaConfig + ", One Pedal " + onePedalConfig);
        }
        IBinder v = vs();
        if (v == null) return;
        try {
            int at = Rpc.callInt(v, VS, VS_GET_ACC_TJA);
            s.accTja = held(S_KEY, K_ACC_TJA, at == 1 || at == 2 || at == 4 ? at : -1, now);
            int bp = Rpc.callInt(v, VS, VS_GET_PEDAL);
            s.pedal = held(S_KEY, K_PEDAL, bp >= 0 && bp <= 2 ? bp : -1, now);
            // 0.5.0 (porting SWI68 1.2.0 punto 10): modalità, recupero e voci Custom (valori fuori scala = non disponibile)
            int dm = Rpc.callInt(v, VS, VS_GET_DRIVE_MODE);
            s.driveMode = held(S_KEY, K_DRIVE, driveValid(DRV_MODE, dm) ? dm : -1, now);
            int rg = Rpc.callInt(v, VS, VS_GET_REGEN);
            s.regen = held(S_KEY, K_REGEN, driveValid(DRV_REGEN, rg) ? rg : -1, now);
            int rd = Rpc.callInt(v, VS, VS_GET_REGEN_ENABLE);
            s.regenLocked = false;   // EH32: il valore di getRegenerativeLevelEnable si scrive solo nel log
            s.regenSwitch = -1;      // EH32: getRegenerativeBrakeSwitch non c'è
            int pw = Rpc.callInt(v, VS, VS_GET_POWERTRAIN), sg = Rpc.callInt(v, VS, VS_GET_STEERING);
            s.powertrain = held(S_KEY, K_POWER, driveValid(DRV_POWER, pw) ? pw : -1, now);
            s.steering = held(S_KEY, K_STEER, driveValid(DRV_STEER, sg) ? sg : -1, now);
            Diag.put("assistenza.guida", "ACC/TJA " + at + ", pedale " + bp);
            Diag.putQuiet("guida.stato", "modalità " + dm + " · recupero " + rg + " (getRegenerativeLevelEnable " + rd + ")"
                    + " · potenza " + pw + " · sterzo " + sg + " · pedale " + bp);
        } catch (Exception e) {
            Diag.put("assistenza.guida", "non leggibile: " + e);
        }
        if (lkaConfig == 0) {
            int mode = Rpc.callInt(v, VS, VS_GET_LAS);
            s.lkaMode = mode;
            int on = mode == 1 ? 0 : mode >= 2 && mode <= 5 ? 1 : -1;
            s.lka = held(S_KEY, K_LKA, on, now);
        }
        if (onePedalConfig == 0) {
            int o = Rpc.callInt(v, VS, VS_GET_OPD);
            s.opd = held(S_KEY, K_OPD, o == 1 ? 1 : o == 0 ? 0 : -1, now);
            s.opdInhibit = Rpc.callInt(v, VS, VS_GET_OPD_INHIBIT);
        }
        Diag.put("assistenza.stato", "LKA " + s.lka + " (modo " + s.lkaMode + "), OPD " + s.opd + " (blocco " + s.opdInhibit + ")");
    }

    // LKA acceso/spento: come l'interruttore dell'app Impostazioni veicolo SWI69, accende con 2 (LDW) e spegne con 1.
    // 0.4.8 (punto 10, dalla SWI68 1.0.8): LKA e One Pedal si cambiano anche in marcia, come nell'app originale (UNICA
    // eccezione alla regola "niente comandi in marcia"). Un tocco = un comando: finché non arriva la rilettura i tocchi si
    // ignorano. Valore riletto subito prima del comando (mai con -1/non disponibile) e di nuovo dopo 1 s: se non è cambiato
    // il pulsante torna com'era. Log assistenza.comando: quale, prima, comando, dopo, velocità, esito.
    private static final long ASSIST_REREAD_MS = 1000;
    private volatile boolean lkaBusy, opdBusy;

    private static int lkaOn(int mode) {
        return mode == 1 ? 0 : mode >= 2 && mode <= 5 ? 1 : -1;
    }

    private static String speedTxt() {
        float v = speedKmh();
        return Float.isNaN(v) ? "velocità non letta" : String.format(java.util.Locale.US, "%.0f km/h", Math.abs(v));
    }

    private void unhold(int svc, int key) {
        synchronized (holds) {
            holds.remove(hk(svc, key));
        }
    }

    public void toggleLka() {
        if (bg == null || lkaBusy) return;
        int cur = predicted(S_KEY, K_LKA, last.lka);
        if (cur < 0) return;
        lkaBusy = true;
        hold(S_KEY, K_LKA, cur == 0 ? 1 : 0);
        bg.post(() -> {
            try {
                IBinder st = vs();
                if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
                int modeBefore = Rpc.callInt(st, VS, VS_GET_LAS);
                int before = lkaOn(modeBefore);
                if (before < 0) {
                    unhold(S_KEY, K_LKA);
                    lkaBusy = false;
                    Diag.put("assistenza.comando", "LKA · prima " + modeBefore + " (non disponibile) · nessun comando · " + speedTxt());
                    poll();
                    return;
                }
                boolean turnOn = before == 0;
                final int v = turnOn ? 2 : 1;
                Rpc.call(st, VS, VS_SET_LAS, p -> p.writeInt(v));
                final String head = "LKA · prima " + (before == 1 ? "acceso" : "spento") + " (modo " + modeBefore + ") · comando setLasMode " + v
                        + " · " + speedTxt();
                bg.postDelayed(() -> {
                    String after;
                    try {
                        int modeAfter = Rpc.callInt(st, VS, VS_GET_LAS);
                        boolean ok = lkaOn(modeAfter) == (turnOn ? 1 : 0);
                        if (!ok) unhold(S_KEY, K_LKA);
                        after = "dopo " + (lkaOn(modeAfter) == 1 ? "acceso" : lkaOn(modeAfter) == 0 ? "spento" : "non disponibile")
                                + " (modo " + modeAfter + ")" + (ok ? " · ok" : " · NON cambiato: pulsante rimesso com'era");
                    } catch (Exception e) {
                        unhold(S_KEY, K_LKA);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.comando", head + " · " + after);
                    lkaBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
            } catch (Exception e) {
                unhold(S_KEY, K_LKA);
                lkaBusy = false;
                Diag.error("assistenza.lka", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
    }

    // ---- assistente di guida e pedale (0.9.5 / 0.3.8 / 0.2.5) -------------------------------------

    /** Velocità in km/h dal CarService (NaN se non leggibile). */
    public static float speedKmh() {
        CarProps p = shared;
        if (p == null) return Float.NaN;
        float v = p.getFloat(CarProps.PERF_VEHICLE_SPEED);   // m/s; NaN se l'auto non concede CAR_SPEED (letta una volta sola)
        return Float.isNaN(v) ? Float.NaN : Math.abs(v) * 3.6f;
    }

    /** Si cambiano solo ad auto ferma (sopra 3 km/h no): sono impostazioni della guida. */
    public static boolean stopped() {
        float v = speedKmh();
        return Float.isNaN(v) || v < 3f;
    }

    /** VehicleProperty GEAR_SELECTION / CURRENT_GEAR (VehicleGear: 2 retromarcia, 4 parcheggio). */
    public static final int GEAR_SELECTION = 289408000, CURRENT_GEAR = 289408001, GEAR_REVERSE = 2, GEAR_PARK = 4;

    /** Marcia attuale, Integer.MIN_VALUE se non leggibile. */
    public static int gear() {
        CarProps p = shared;
        if (p == null || !p.ready()) return Integer.MIN_VALUE;
        int g = p.getIntQuiet(CURRENT_GEAR);
        if (g == Integer.MIN_VALUE) g = p.getIntQuiet(GEAR_SELECTION);
        return g;
    }

    /**
     * 0.4.2 (punti 5 e 12): auto sicuramente ferma: velocità letta sotto 1 km/h oppure marcia P. False se né velocità né
     * marcia si leggono (in quel caso un aggiornamento non si forza mai).
     */
    public static boolean surelyStopped() {
        float v = speedKmh();
        int g = gear();
        boolean ok = (!Float.isNaN(v) && v < 1f) || g == GEAR_PARK;
        Diag.putQuiet("auto.fermaPerAggiornamento", "velocità " + (Float.isNaN(v) ? "non letta" : String.format(java.util.Locale.US, "%.1f km/h", v))
                + " · marcia " + (g == Integer.MIN_VALUE ? "non letta" : String.valueOf(g)) + " → " + (ok ? "ferma" : "non sicura"));
        return ok;
    }

    /** 0.7.4 (porting SWI68 1.4.3) (punto 6): esiti del cambio ACC/TJA. */
    public static final int ACC_OK = 0, ACC_REVERSE = 1, ACC_UNAVAILABLE = 2, ACC_BUSY = 3;
    public static final int GEAR_R = 2;
    private volatile boolean accBusy;
    /** Per le prove: marcia finta (null = vera). */
    static volatile java.util.function.IntSupplier testGear;

    static String accText(int v) {
        return v == 1 ? "ACC" : v == 2 ? "TJA" : v == 4 ? "spento" : "non disponibile (" + v + ")";
    }

    /** 0.7.4 (porting SWI68 1.4.3): la leva è in R (avviso della marcia o lettura); nel dubbio no. */
    boolean inReverse() {
        java.util.function.IntSupplier t = testGear;
        if (t != null) return t.getAsInt() == GEAR_R;
        return Front.reverse();   // 0.7.4 (revisione): last.gear può essere vecchio; la marcia vera la rilegge accBlocked
    }

    /**
     * Assistente di guida: Spento → ACC → TJA → Spento, come le impostazioni dell'auto.
     * 0.7.4 (porting SWI68 1.4.3) (punto 6, issue #70, decisione di Ernesto): anche in marcia, come LKA, One Pedal, modalità e recupero. Si
     * cambia solo la modalità (niente velocità né distanza del cruise). Mai in R: la marcia si ricontrolla subito prima
     * del comando. Valore riletto dopo: se l'auto non lo accetta il pulsante mostra il valore vero e si scrive una riga.
     */
    public int cycleAccTja() {
        if (inReverse()) {
            Diag.put("assistenza.accTja", "rifiutato: leva in R · " + speedTxt());
            return ACC_REVERSE;
        }
        if (bg == null || accBusy) return ACC_BUSY;
        int cur = predicted(S_KEY, K_ACC_TJA, last.accTja);
        if (cur < 0) return ACC_UNAVAILABLE;
        int guess = cur == 4 ? 1 : cur == 1 ? 2 : 4;
        accBusy = true;
        hold(S_KEY, K_ACC_TJA, guess);
        boolean posted = bg.post(() -> {
            try {
                IBinder b = vs();
                if (b == null) throw new RemoteException("servizio vehiclesetting (VS) assente");
                int before = Rpc.callInt(b, VS, VS_GET_ACC_TJA);
                if (before != 1 && before != 2 && before != 4) {
                    unhold(S_KEY, K_ACC_TJA);
                    Diag.put("assistenza.accTja", accText(before) + " · nessun comando · " + speedTxt());
                    accBusy = false;
                    poll();
                    return;
                }
                // condizioni ricontrollate subito prima del comando, con la marcia letta adesso: nel dubbio no
                String no = accBlocked();
                if (no != null) {
                    unhold(S_KEY, K_ACC_TJA);
                    Diag.put("assistenza.accTja", "rifiutato: " + no + " · " + speedTxt());
                    accBusy = false;
                    poll();
                    return;
                }
                int next = before == 4 ? 1 : before == 1 ? 2 : 4;
                hold(S_KEY, K_ACC_TJA, next);
                String where = stopped() ? "da fermo" : "in marcia " + speedTxt();
                Rpc.call(b, VS, VS_SET_ACC_TJA, p -> p.writeInt(next));
                boolean later = bg.postDelayed(() -> {
                    String after;
                    try {
                        int a = Rpc.callInt(b, VS, VS_GET_ACC_TJA);
                        boolean ok = a == next;
                        if (!ok) unhold(S_KEY, K_ACC_TJA);   // il pulsante mostra il valore vero
                        after = accText(a) + (ok ? "" : " (NON accettato dall'auto: pulsante rimesso al valore vero)");
                    } catch (Exception e) {
                        unhold(S_KEY, K_ACC_TJA);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.accTja", accText(before) + " → " + after + " · " + where);
                    accBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
                if (!later) {   // 0.7.4 (revisione): thread chiuso tra comando e rilettura: il pulsante non resta occupato
                    unhold(S_KEY, K_ACC_TJA);
                    accBusy = false;
                }
            } catch (Exception e) {
                unhold(S_KEY, K_ACC_TJA);
                accBusy = false;
                Diag.error("assistenza.accTja", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
        if (!posted) {   // thread di lavoro chiuso: il pulsante non resta bloccato
            accBusy = false;
            unhold(S_KEY, K_ACC_TJA);
            return ACC_BUSY;
        }
        return ACC_OK;
    }

    /**
     * 1.4.3 (punto 6): motivo per cui ACC/TJA non si cambia adesso (null = si può). Marcia letta dal servizio adesso:
     * in R mai; marcia non leggibile solo da fermi (nel dubbio no).
     */
    String accBlocked() {
        java.util.function.IntSupplier t = testGear;
        int g = t != null ? t.getAsInt() : gearNow();
        if (g == GEAR_R || Front.reverse()) return "leva in R";
        float v = speedKmh();
        boolean still = !Float.isNaN(v) && v < 3f;   // velocità non letta: non si sa se è ferma (nel dubbio no)
        // 1.4.4 (dalla SWI133 0.6.3): marcia valida solo 1 P, 2 R, 3 N, 4..MAX_GEAR D (SWI69: 4–11); fuori conta come non leggibile
        if (!RetroLogic.validGear(g) && !still) return "marcia non leggibile e auto non ferma";
        return null;
    }

    // ---- 0.5.0 (porting SWI68 1.2.0 punto 10): modalità di guida, recupero, voci Custom ---------------------------

    public static final int DRV_MODE = 0, DRV_REGEN = 1, DRV_POWER = 2, DRV_STEER = 3, DRV_PEDAL = 4;
    private static final int[] DRV_GET = {VS_GET_DRIVE_MODE, VS_GET_REGEN, VS_GET_POWERTRAIN, VS_GET_STEERING, VS_GET_PEDAL};
    private static final int[] DRV_SET = {VS_SET_DRIVE_MODE, VS_SET_REGEN, VS_SET_POWERTRAIN, VS_SET_STEERING, VS_SET_PEDAL};
    private static final int[] DRV_KEY = {K_DRIVE, K_REGEN, K_POWER, K_STEER, K_PEDAL};
    private static final String[] DRV_LOG = {"guida.modalita", "guida.recupero", "guida.custom", "guida.custom", "guida.custom"};
    private static final String[] DRV_NAME = {"modalità", "recupero", "potenza (Custom)", "sterzo (Custom)", "pedale del freno (Custom)"};
    private static final String[] DRV_METHOD = {"setDrivingMode", "setRegenerativeLevel", "setPowerTrainCustomMode", "setSteeringMode",
            "setBrakePedalMode"};
    /**
     * Valori validi per ogni voce, nell'ordine in cui si mostrano. SWI69 (A9/EH32): la potenza Custom vale 2/3/4 (non
     * 1/2/3 come sulla SWI68); sterzo e pedale come la SWI68.
     */
    public static final int[][] DRV_VALUES = {{2, 3, 4, 6, 7}, {0, 1, 2, 3}, {2, 3, 4}, {1, 2, 3}, {1, 0, 2}};
    /** Esiti di setDrive. */
    public static final int DRV_OK = 0, DRV_REFUSED = 1, DRV_NOT_STOPPED = 2, DRV_LOCKED = 3, DRV_UNAVAILABLE = 4, DRV_SAME = 5,
            DRV_NOT_CUSTOM = 6;
    private static final long DRIVE_REREAD_MS = 1000;
    private final java.util.concurrent.ExecutorService driveExec = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mg4-guida");
        t.setDaemon(true);
        return t;
    });

    public static boolean driveValid(int kind, int v) {
        for (int x : DRV_VALUES[kind]) if (x == v) return true;
        return false;
    }

    /** Esito di un comando di guida (sul thread principale): valore riletto e DRV_*. */
    public interface DriveDone {
        void done(int value, int result);
    }

    /** Un comando di guida dal pulsante (esito sul thread principale). Vedi setDriveSync. */
    public void setDrive(int kind, int value, String why, DriveDone done) {
        hold(S_KEY, DRV_KEY[kind], value);
        driveExec.execute(() -> {
            int[] r = setDriveSync(kind, value, why);
            if (r[1] != DRV_OK) unhold(S_KEY, DRV_KEY[kind]);
            pollSoon();
            if (done != null) main.post(() -> done.done(r[0], r[1]));
        });
    }

    /**
     * Comando di guida con le regole del launcher, da un thread di lavoro (aspetta la rilettura):
     * <ul>
     * <li>valore attuale riletto subito prima: se non è valido non si manda niente; se è già quello, niente comando;</li>
     * <li>modalità e recupero anche in marcia, come l'app originale e la tendina di sistema R45 (le tessere Modalità e
     * Recupero sono attive con il quadro acceso, anche in marcia) e come la SWI68 1.2.0 (decisione di Ernesto del 04/12);
     * le voci Custom solo ad auto ferma e solo con la modalità Custom;</li>
     * <li>rilettura dopo 1 s: se non è cambiato, l'esito è "non accettato".</li>
     * </ul>
     * Ritorna {valore riletto, DRV_*}. Log guida.modalita / guida.recupero / guida.custom: prima, comando, dopo.
     */
    public int[] setDriveSync(int kind, int value, String why) {
        String head = DRV_NAME[kind] + " · " + why;
        int before = Integer.MIN_VALUE, after = Integer.MIN_VALUE, res;
        String note;
        try {
            IBinder st = vs();
            if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
            before = Rpc.callInt(st, VS, DRV_GET[kind]);
            float sp = kind >= DRV_POWER ? speedNow() : Float.NaN;   // voci Custom: velocità riletta subito prima
            if (!driveValid(kind, before) || !driveValid(kind, value)) {
                res = DRV_UNAVAILABLE;
                note = "valore non valido: nessun comando";
            } else if (before == value) {
                res = DRV_SAME;
                after = before;
                note = "già così: nessun comando";
            } else if (kind >= DRV_POWER && Rpc.callInt(st, VS, VS_GET_DRIVE_MODE) != 7) {
                res = DRV_NOT_CUSTOM;
                note = "modalità non Custom: nessun comando";
            } else if (kind >= DRV_POWER && (Float.isNaN(sp) || sp >= 3f)) {
                res = DRV_NOT_STOPPED;
                note = Float.isNaN(sp) ? "velocità non leggibile: nessun comando" : "auto non ferma: nessun comando";
            } else {
                String extra = kind == DRV_REGEN ? " · getRegenerativeLevelEnable " + Rpc.callInt(st, VS, VS_GET_REGEN_ENABLE) : "";
                Rpc.call(st, VS, DRV_SET[kind], p -> p.writeInt(value));
                try {
                    Thread.sleep(DRIVE_REREAD_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                after = Rpc.callInt(st, VS, DRV_GET[kind]);
                res = after == value ? DRV_OK : DRV_REFUSED;
                note = "comando " + DRV_METHOD[kind] + "(" + value + ") · " + (kind >= DRV_POWER
                        ? String.format(java.util.Locale.US, "%.0f km/h", sp) : speedTxt()) + extra + " · "
                        + (res == DRV_OK ? "ok" : "NON accettato dall'auto");
            }
        } catch (Exception e) {
            res = DRV_UNAVAILABLE;
            note = "errore " + e.getClass().getSimpleName();
            forget(BIND_VS);
        }
        Diag.put(DRV_LOG[kind], head + " · prima " + (before == Integer.MIN_VALUE ? "non letto" : before) + " · voluto " + value
                + " · " + note + " · dopo " + (after == Integer.MIN_VALUE ? "—" : after));
        return new int[]{after == Integer.MIN_VALUE ? before : after, res};
    }

    // ---- 0.5.0 (porting SWI68 1.2.0 punto 11): comandi sincroni per i profili di guida -------------------------------

    /** Voci dei profili oltre a DRV_*: assistenza e comfort. */
    public static final int PRF_LKA = 10, PRF_OPD = 11, PRF_ACC = 12, PRF_HEAT = 13, PRF_TEMP = 14;
    /** 1.0.2 (punto 6): abbaglianti automatici e riconoscimento cartelli (1 acceso, 0 spento). */
    public static final int PRF_IHC = 15, PRF_SIGNS = 16;

    /** Nuova lettura sul thread del servizio (poll non va chiamato da altri thread). */
    private void pollSoon() {
        Handler h = bg;
        if (h != null) h.post(this::poll);
    }

    /** Velocità in km/h (NaN se non leggibile). SWI69: dal CarService, come il resto del launcher. */
    public float speedNow() {
        return speedKmh();
    }

    /** Marcia letta dal servizio stato auto (1 P, 2 R, 3 N, 4 D; MIN_VALUE non leggibile). Da un thread di lavoro. */
    public int gearNow() {
        return readGearNow();
    }

    /**
     * Un comando di assistenza o comfort per i profili, da un thread di lavoro: valore riletto prima (se non valido o già
     * quello, niente comando), comando, rilettura dopo 1 s (2 s per batteria e temperatura). Ritorna {prima, dopo, esito
     * DRV_*}. Valori: LKA/OPD 1 acceso, 0 spento; ACC 1 ACC, 2 TJA, 4 spento; riscaldamento 1 acceso, 0 spento;
     * temperatura TEMP_MIN..TEMP_MAX. Il controllo di velocità e marcia lo fa chi chiama (DriveProfiles), subito prima.
     * SWI69: LKA con setLasMode (2 accende LDW, 1 spegne, come l'app originale), One Pedal setSignalPedalState,
     * riscaldamento dal BMS (lettura 0 acceso / 1 spento, comando 1 / 2), temperatura in gradi (float).
     */
    public int[] setProfileItemSync(int item, int want) {
        int before = Integer.MIN_VALUE, after = Integer.MIN_VALUE, res = DRV_UNAVAILABLE;
        try {
            switch (item) {
                case PRF_LKA: {
                    IBinder st = vs();
                    if (st == null || lkaConfig != 0) break;
                    before = lkaOn(Rpc.callInt(st, VS, VS_GET_LAS));
                    if (before < 0 || (want != 0 && want != 1)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    final int v = want == 1 ? 2 : 1;
                    Rpc.call(st, VS, VS_SET_LAS, p -> p.writeInt(v));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = lkaOn(Rpc.callInt(st, VS, VS_GET_LAS));
                    break;
                }
                case PRF_OPD: {
                    IBinder st = vs();
                    if (st == null || onePedalConfig != 0) break;
                    before = Rpc.callInt(st, VS, VS_GET_OPD);
                    if ((before != 0 && before != 1) || (want != 0 && want != 1)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    Rpc.call(st, VS, VS_SET_OPD, p -> p.writeInt(want));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = Rpc.callInt(st, VS, VS_GET_OPD);
                    break;
                }
                case PRF_ACC: {
                    IBinder st = vs();
                    if (st == null) break;
                    if (accBlocked() != null) break;   // 0.7.4 (come SWI68 1.4.3): mai in R, ricontrollato subito prima del comando
                    before = Rpc.callInt(st, VS, VS_GET_ACC_TJA);
                    if ((before != 1 && before != 2 && before != 4) || (want != 1 && want != 2 && want != 4)) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    if (accBlocked() != null) break;   // 0.7.4 (sicurezza): di nuovo subito prima del comando
                    Rpc.call(st, VS, VS_SET_ACC_TJA, p -> p.writeInt(want));
                    Thread.sleep(ASSIST_REREAD_MS);
                    after = Rpc.callInt(st, VS, VS_GET_ACC_TJA);
                    break;
                }
                case PRF_HEAT: {
                    if (!bms.isReady() || !bms.supported(BMS_DRVNG_PTC_HEAT)) break;
                    int raw = bms.getInt(BMS_DRVNG_PTC_HEAT);
                    if (!heatValid(raw) || (want != 0 && want != 1)) break;
                    before = heatOn(raw) ? 1 : 0;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    if (!bms.setInt(BMS_DRVNG_PTC_HEAT, want == 1 ? 1 : 2)) break;
                    Thread.sleep(2000);
                    int a = bms.getInt(BMS_DRVNG_PTC_HEAT);
                    after = heatValid(a) ? (heatOn(a) ? 1 : 0) : Integer.MIN_VALUE;
                    Diag.put("ricarica.riscaldamento", "profilo · prima " + raw + " · comando " + (want == 1 ? 1 : 2) + " · dopo " + a);
                    break;
                }
                case PRF_TEMP: {
                    IBinder a = sub(BIND_HVAC);
                    if (a == null) break;
                    before = tempFromCar(Rpc.callFloat(a, AC, AC_GET_DRV_TEMP));
                    if (before < TEMP_MIN || before > TEMP_MAX || want < TEMP_MIN || want > TEMP_MAX) break;
                    if (before == want) { after = before; res = DRV_SAME; break; }
                    final float f = tempToCar(want);
                    Rpc.call(a, AC, AC_SET_DRV_TEMP, p -> p.writeFloat(f));
                    Thread.sleep(2000);
                    after = tempFromCar(Rpc.callFloat(a, AC, AC_GET_DRV_TEMP));
                    break;
                }
                case PRF_IHC:
                case PRF_SIGNS:
                    return setLightSign(item, want);
                default:
                    break;
            }
            if (res == DRV_UNAVAILABLE && after != Integer.MIN_VALUE) res = after == want ? DRV_OK : DRV_REFUSED;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            res = DRV_UNAVAILABLE;
        }
        pollSoon();
        return new int[]{before, after, res};
    }

    /** One Pedal Drive acceso/spento. Se l'auto lo blocca (in carica, condizioni…) lo stato letto resta com'era. */
    public void toggleOpd() {
        if (bg == null || opdBusy) return;
        int cur = predicted(S_KEY, K_OPD, last.opd);
        if (cur < 0) return;
        opdBusy = true;
        hold(S_KEY, K_OPD, cur == 1 ? 0 : 1);
        bg.post(() -> {
            try {
                IBinder st = vs();
                if (st == null) throw new RemoteException("servizio impostazioni veicolo assente");
                int before = Rpc.callInt(st, VS, VS_GET_OPD);
                if (before != 0 && before != 1) {
                    unhold(S_KEY, K_OPD);
                    opdBusy = false;
                    Diag.put("assistenza.comando", "OPD · prima " + before + " (non disponibile) · nessun comando · " + speedTxt());
                    poll();
                    return;
                }
                int next = before == 1 ? 0 : 1;
                Rpc.call(st, VS, VS_SET_OPD, p -> p.writeInt(next));
                final String head = "OPD · prima " + (before == 1 ? "acceso" : "spento") + " · comando setSignalPedalState " + next + " · " + speedTxt();
                bg.postDelayed(() -> {
                    String after;
                    try {
                        int a2 = Rpc.callInt(st, VS, VS_GET_OPD);
                        boolean ok = a2 == next;
                        if (!ok) unhold(S_KEY, K_OPD);
                        after = "dopo " + (a2 == 1 ? "acceso" : a2 == 0 ? "spento" : String.valueOf(a2)) + " · blocco "
                                + Rpc.callInt(st, VS, VS_GET_OPD_INHIBIT) + (ok ? " · ok" : " · NON cambiato: pulsante rimesso com'era");
                    } catch (Exception e) {
                        unhold(S_KEY, K_OPD);
                        after = "rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("assistenza.comando", head + " · " + after);
                    opdBusy = false;
                    poll();
                }, ASSIST_REREAD_MS);
            } catch (Exception e) {
                unhold(S_KEY, K_OPD);
                opdBusy = false;
                Diag.error("assistenza.opd", e.toString());
                forget(BIND_VS);
                poll();
            }
        });
    }

    // ---- stati di ricarica ----------------------------------------------------------------------

    private int frontFogConfig = Integer.MIN_VALUE;
    private boolean lampStateOk = true;

    // ---- 1.0.1 (punto 4b, SWI68 #76): SOLO STUDIO, nessun comando -----------------------------------------------------
    /**
     * Fonti trovate nel firmware R45 (VehicleSettings_eh32_ll, pagine eh32euuk EhLightFragment ed EhMgPilotFragment):
     * abbaglianti automatici = servizio luci ICarLampService getHighBeamState (5; setHighBeamState 4, avviso
     * onHighBeamStateChanged), 1 = acceso; riconoscimento dei cartelli = ICarVehicleSettingService getSLIFWarningState
     * (53; set 52, avviso onSLIFWarningState), senso che dipende dal modello dell'auto (modello 83: 1 acceso; gli altri:
     * 0 acceso); in più getTsrStatus (141), che sull'EH32 l'app originale non mostra. Nessun limite di marcia
     * nell'app originale (l'interruttore si tocca sempre). Si legge all'avvio e ogni 10 s; log solo quando cambia.
     */
    private static final int LAMP_GET_IHC = 5, LAMP_SET_IHC = 4, VS_GET_SLIF = 53, VS_SET_SLIF = 52, VS_GET_TSR = 141;
    /** 1.0.2 (punto 6): chiavi del «mostra subito» dopo un tocco (non sono proprietà vere). */
    private static final int K_IHC = 90501, K_SIGNS = 90502;
    private long studyAt;
    private int ihcRaw = Integer.MIN_VALUE, slifRaw = Integer.MIN_VALUE;
    private String studyBeamLog = "", studySignLog = "";
    private volatile boolean ihcBusy, signsBusy;

    /** 1.0.2 (punto 6): letture ogni 3 s (prima ogni 10 s, solo studio); lo stato va nei riquadri Guida. */
    private void readLightsSigns(State s) {
        long now0 = android.os.SystemClock.uptimeMillis();
        if (studyAt == 0 || now0 - studyAt >= 3_000) readStudy();
        s.ihc = held(S_KEY, K_IHC, LightSignRule.ihcOn(ihcRaw), now0);
        s.signs = held(S_KEY, K_SIGNS, LightSignRule.signsOn(carModel, slifRaw), now0);
    }

    private void readStudy() {
        long now = android.os.SystemClock.uptimeMillis();
        studyAt = now;
        int beam = Integer.MIN_VALUE, slif = Integer.MIN_VALUE, tsr = Integer.MIN_VALUE;
        String beamErr = null, signErr = null;
        try {
            IBinder l = sub(BIND_LAMP);
            if (l != null) ihcRaw = beam = Rpc.callInt(l, LAMP, LAMP_GET_IHC);
            else beamErr = "servizio luci non collegato";
        } catch (Exception e) {
            beamErr = e.getClass().getSimpleName();
        }
        try {
            IBinder v = sub(BIND_VS);
            if (v != null) {
                slif = Rpc.callInt(v, VS, VS_GET_SLIF);
                slifRaw = slif;
                try {
                    tsr = Rpc.callInt(v, VS, VS_GET_TSR);
                } catch (Exception ignored) {
                    // codice non presente su questa versione: resta «non letto»
                }
            } else signErr = "servizio impostazioni non collegato";
        } catch (Exception e) {
            signErr = e.getClass().getSimpleName();
        }
        String b = "fonte ICarLampService.getHighBeamState (servizio 13, codice 5; app originale: EhLightFragment) · "
                + (beamErr != null ? "non letto: " + beamErr : "valore " + beam + (beam == 1 ? " = acceso" : beam >= 0 ? " = spento" : ""))
                + " · in marcia: l'app originale non pone limiti (anche il tasto del launcher)";
        String g = "fonte ICarVehicleSettingService.getSLIFWarningState (servizio 8, codice 53; app originale: EhMgPilotFragment) · "
                + (signErr != null ? "non letto: " + signErr : "valore " + slif + " · modello auto " + q(carModel)
                + (carModel == 83 ? (slif == 1 ? " = acceso" : " = spento") : carModel != Integer.MIN_VALUE ? (slif == 0 ? " = acceso (0 acceso su questo modello)" : " = spento") : " (senso da confermare col modello)"))
                + " · getTsrStatus (141) " + (tsr == Integer.MIN_VALUE ? "non letto" : tsr) + " · in marcia: l'app originale non pone limiti (anche il tasto del launcher)";
        if (!b.equals(studyBeamLog)) {
            studyBeamLog = b;
            Diag.put("studio.abbaglianti", b);
        }
        if (!g.equals(studySignLog)) {
            studySignLog = g;
            Diag.put("studio.cartelli", g);
        }
    }

    /**
     * 1.0.2 (punto 6): tasto «Abbaglianti automatici». Come LKA: un tocco = un comando, stato riletto subito prima
     * (mai con un valore non valido), comando setHighBeamState, rilettura dopo 1 s; se non cambia il riquadro torna
     * com'era. Anche in marcia, come l'app originale. Log guida.abbaglianti.
     */
    public void toggleIhc() {
        if (bg == null || ihcBusy) return;
        int cur = predicted(S_KEY, K_IHC, last.ihc);
        if (cur < 0) return;
        ihcBusy = true;
        hold(S_KEY, K_IHC, cur == 0 ? 1 : 0);
        bg.post(() -> {
            int[] r = setLightSign(PRF_IHC, cur == 0 ? 1 : 0);
            if (r[2] != DRV_OK && r[2] != DRV_SAME) unhold(S_KEY, K_IHC);
            Diag.put("guida.abbaglianti", "prima " + onOff(r[0]) + " · comando setHighBeamState " + LightSignRule.ihcCommand(cur == 0)
                    + " · dopo " + onOff(r[1]) + " · " + speedTxt() + " · " + resText(r[2]));
            ihcBusy = false;
            studyAt = 0;
            poll();
        });
    }

    /** 1.0.2 (punto 6): tasto «Riconoscimento cartelli» (setSLIFWarningState, valore secondo il modello). Log guida.cartelli. */
    public void toggleSigns() {
        if (bg == null || signsBusy) return;
        int cur = predicted(S_KEY, K_SIGNS, last.signs);
        if (cur < 0) return;
        signsBusy = true;
        hold(S_KEY, K_SIGNS, cur == 0 ? 1 : 0);
        bg.post(() -> {
            int[] r = setLightSign(PRF_SIGNS, cur == 0 ? 1 : 0);
            if (r[2] != DRV_OK && r[2] != DRV_SAME) unhold(S_KEY, K_SIGNS);
            Diag.put("guida.cartelli", "prima " + onOff(r[0]) + " · comando setSLIFWarningState " + LightSignRule.signsCommand(carModel, cur == 0)
                    + " (modello " + q(carModel) + ") · dopo " + onOff(r[1]) + " · " + speedTxt() + " · " + resText(r[2]));
            signsBusy = false;
            studyAt = 0;
            poll();
        });
    }

    private static String onOff(int v) {
        return v == 1 ? "acceso" : v == 0 ? "spento" : "non valido";
    }

    private static String resText(int res) {
        return res == DRV_OK ? "ok" : res == DRV_SAME ? "già così" : res == DRV_REFUSED ? "NON cambiato: riquadro rimesso com'era" : "non disponibile";
    }

    /**
     * Comando sincrono (thread del servizio o dei profili): {prima, dopo, esito DRV_*} con prima/dopo 1 acceso, 0 spento.
     * Ricontrollo dello stato subito prima, rilettura dopo 1 s.
     */
    private int[] setLightSign(int item, int want) {
        int before = Integer.MIN_VALUE, after = Integer.MIN_VALUE, res = DRV_UNAVAILABLE;
        try {
            if (item == PRF_IHC) {
                IBinder l = sub(BIND_LAMP);
                if (l == null) return new int[]{before, after, res};
                before = LightSignRule.ihcOn(Rpc.callInt(l, LAMP, LAMP_GET_IHC));
                if (before < 0 || (want != 0 && want != 1)) return new int[]{before, after, res};
                if (before == want) return new int[]{before, before, DRV_SAME};
                final int v = LightSignRule.ihcCommand(want == 1);
                Rpc.call(l, LAMP, LAMP_SET_IHC, p -> p.writeInt(v));
                Thread.sleep(ASSIST_REREAD_MS);
                after = LightSignRule.ihcOn(Rpc.callInt(l, LAMP, LAMP_GET_IHC));
            } else {
                IBinder v = vs();
                if (v == null || carModel == Integer.MIN_VALUE) return new int[]{before, after, res};
                before = LightSignRule.signsOn(carModel, Rpc.callInt(v, VS, VS_GET_SLIF));
                if (before < 0 || (want != 0 && want != 1)) return new int[]{before, after, res};
                if (before == want) return new int[]{before, before, DRV_SAME};
                final int c = LightSignRule.signsCommand(carModel, want == 1);
                Rpc.call(v, VS, VS_SET_SLIF, p -> p.writeInt(c));
                Thread.sleep(ASSIST_REREAD_MS);
                after = LightSignRule.signsOn(carModel, Rpc.callInt(v, VS, VS_GET_SLIF));
            }
            res = after == want ? DRV_OK : after < 0 ? DRV_UNAVAILABLE : DRV_REFUSED;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            res = DRV_UNAVAILABLE;
        }
        return new int[]{before, after, res};
    }

    /** Proprietà dei fari usate dalla SystemUI originale R45 (CarLampController). */
    static final int DIPD_BEAM_LGHT = 555782944, VEH_SIDE_LGHT = 557880099, LIGHT_SWITCH_POS_STS = 557880119;
    private static volatile int lightsState = -1;
    private static volatile String lightsDesc = "non letti";

    /** 0.4.3: fari per il tema automatico: 1 accesi, 0 spenti, -1 non leggibili. */
    public static int lights() {
        return lightsState;
    }

    public static String lightsDescription() {
        return lightsDesc;
    }

    /** Stati di ricarica (stessi codici della SWI68): in carica / bilanciamento / rapida / wireless. */
    public static boolean isCharging(int st) {
        return st == 1 || st == 3 || st == 10 || st == 16 || st == 11;
    }

    /** V2L: in scarica (13). */
    public static boolean isDischarging(int st) {
        return st == 13;
    }

    /**
     * Modalità del pulsante avvia/ferma, come le due schede della Gestione ricarica originale:
     * 2 = presa V2L collegata (11 collegato, 13 in scarica, 14 sospeso, 15 finito), 1 = cavo di ricarica collegato,
     * 0 = niente di collegato.
     */
    /**
     * 1.0.4 (punto F): cavo di ricarica inserito, anche prima che la colonnina cominci. Segnale della presa
     * (BMS_CHRG_PLUG_CNCTNIO = 0) oppure uno stato di ricarica con il cavo attaccato (1-5, 7-10, 12; 11 solo con potenza).
     * Escluso il V2L (13, 14, 15).
     */
    private static volatile State lastShared;

    /** 0.4.4: cavo inserito adesso (ultima lettura); false se non si sa. */
    public static boolean cablePluggedNow() {
        State s = lastShared;
        return s != null && s.connected && cablePlugged(s);
    }

    /**
     * 0.4.5: cavo inserito. La presa che dice "attaccato" basta da sola; la presa che dice "staccato" NON vince su uno
     * stato di ricarica che dice cavo attaccato (1-5, 7-10, 12; 11 solo con potenza). Se non sono d'accordo si scrive
     * "ricarica.presa = contrasto: presa <p> · stato <s>".
     */
    public static boolean cablePlugged(State s) {
        int st = s.chargingStatus;
        if (st == 13 || st == 14 || st == 15) return false;   // V2L: niente cavo di ricarica
        boolean byState = st == 11 ? s.chargeKw > 0.3f : st >= 1 && st <= 5 || st >= 7 && st <= 10 || st == 12;
        boolean plugged = s.plugProp == 0 || byState;
        String txt;
        if (s.plugProp == 1 && byState || s.plugProp == 0 && !byState && st >= 0) {
            txt = "contrasto: presa " + s.plugProp + " · stato " + st + " → " + (plugged ? "cavo inserito" : "cavo non inserito");
        } else {
            txt = (plugged ? "cavo inserito" : "cavo non inserito") + " · presa " + s.plugProp + " · stato " + st;
        }
        Diag.putQuiet("ricarica.presa", txt);
        return plugged;
    }

    /** 1.0.4: carica finita (2) o ferma al limite (7/8 con la batteria al limite scelto). */
    public static boolean chargeDone(State s) {
        int st = s.chargingStatus;
        if (st == 2) return true;
        return (st == 7 || st == 8) && s.chargeLimit > 0 && s.soc >= s.chargeLimit - 1;
    }

    public static int plugMode(State s) {
        int st = s.chargingStatus;
        if (st == 13 || st == 14 || st == 15) return 2;
        if (st == 11) return s.chargeKw > 0.3f ? 1 : 2;
        if (st == 1 || st == 2 || st == 3 || st == 4 || (st >= 6 && st <= 10)) return 1;
        return 0;
    }

    // ---- pulsanti a commutazione ----------------------------------------------------------------

    /**
     * Letture «tenute» dopo un comando: (servizio, codice) -> {valore, scadenza}. 1.0.2 (allineamento, punto comune 1):
     * la chiave è SERVIZIO + CODICE, mai il solo codice: codici uguali di servizi diversi (per esempio 53 = cartelli nel
     * servizio impostazioni e potenza del clima nel servizio clima) non si mescolano più.
     */
    private final Map<Long, long[]> holds = new HashMap<>();
    /** Servizi delle chiavi: i binder dell'auto (BIND_*), la batteria (CarBms) e le chiavi interne del launcher (K_*). */
    static final int S_BMS = -2, S_KEY = -1;

    static long hk(int svc, int code) {
        return HoldKey.of(svc, code);
    }

    /** Dopo un tocco mostra subito il nuovo stato per qualche secondo, finché l'auto non lo conferma. */
    private int held(int svc, int getCode, int read, long now) {
        synchronized (holds) {
            long[] h = holds.get(hk(svc, getCode));
            if (h == null) return read;
            if (now < h[1] && read != h[0]) return (int) h[0];
            holds.remove(hk(svc, getCode));
            return read;
        }
    }

    private int predicted(int svc, int getCode, int fallback) {
        synchronized (holds) {
            long[] h = holds.get(hk(svc, getCode));
            return h != null && android.os.SystemClock.uptimeMillis() < h[1] ? (int) h[0] : fallback;
        }
    }

    private void hold(int svc, int getCode, int value) {
        synchronized (holds) {
            holds.put(hk(svc, getCode), new long[]{value, android.os.SystemClock.uptimeMillis() + HOLD_MS});
        }
    }

    /** Commuta: il servizio SWI69 ha solo "cambia stato" (senza argomenti) per il clima, set(1) per le luci. */
    private void press(int bind, String desc, int setCode, boolean withOne, int getCode, int current, String what) {
        if (bg == null) return;
        if (current == 0 || current == 1) hold(bind, getCode, 1 - current);
        bg.post(() -> {
            try {
                IBinder b = sub(bind);
                if (b != null) {
                    if (withOne) Rpc.call(b, desc, setCode, p -> p.writeInt(1));
                    else Rpc.call(b, desc, setCode, Rpc.NONE);
                }
            } catch (Exception e) {
                Diag.error(what, e.toString());
                forget(bind);
            }
            poll();
        });
    }

    public void toggleAc() {
        press(BIND_HVAC, AC, AC_SWITCH_AC, false, AC_GET_AC, last.acOn, "clima.ac");
    }

    public void toggleAuto() {
        press(BIND_HVAC, AC, AC_SWITCH_AUTO, false, AC_GET_AUTO, last.autoOn, "clima.auto");
    }

    public void toggleFrontDefrost() {
        press(BIND_HVAC, AC, AC_SWITCH_DEFROST, false, AC_GET_DEFROST, last.defrostOn, "clima.sbrinamento");
    }

    private volatile boolean dirSupported = true, rearSupported = true;

    /**
     * 0.6.0 (porting della SWI68 1.3.0, punto 6): direzione dell'aria scelta direttamente (uno dei sette modi SAIC, 0..6,
     * gli stessi della SWI68), con rilettura. Usata dal tasto "Direzione dell'aria" del menu Clima (viso → viso+piedi →
     * piedi → parabrezza+piedi) e dallo sbrinamento rapido. SWI69: setFanDirection di ICarHvacService (BIND_HVAC).
     */
    public void setAirMode(int mode) {
        if (bg == null || !last.connected || mode < 0 || mode > 6) return;
        bg.post(() -> {
            int current = last.blowerMode;
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) return;
                Rpc.call(a, AC, AC_SET_FAN_DIR, p -> p.writeInt(mode));
                hold(BIND_HVAC, AC_GET_FAN_DIR, mode);
                Diag.put("comando.ultimo", "clima.direzione " + current + " → " + mode);
            } catch (Exception e) {
                synchronized (holds) {
                    holds.remove(hk(BIND_HVAC, AC_GET_FAN_DIR));
                }
                Diag.error("clima.direzione", e.toString());
            }
            poll();
        });
    }

    /**
     * 1.0.2 aggiunta (punto C): tasto «Direzione dell'aria» del menu Clima con il giro di AirCycle (ora anche «solo
     * parabrezza», codice 4, lo stesso valore e lo stesso comando di MG4 Clima e dello sbrinamento rapido). Regole dei
     * comandi: stato riletto subito prima (il giro parte dalla direzione vera, non da quella vecchia), rilettura dopo 1 s,
     * riga nel log. Se l'auto non accetta il 4, il 4 esce dal giro (ricordato nelle preferenze, «ariaSoloParabrezzaNo»).
     */
    private volatile boolean airBusy;

    public boolean glassOnlyOk() {
        return !ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getBoolean("ariaSoloParabrezzaNo", false);
    }

    public void cycleAirMode() {
        if (bg == null || !last.connected || last.blowerMode < 0 || airBusy) return;
        airBusy = true;
        bg.post(() -> {
            boolean scheduled = false;
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) return;
                int before = Rpc.callInt(a, AC, AC_GET_FAN_DIR);           // ricontrollo prima
                if (before < 0 || before > 6) {
                    Diag.put("verifica.direzioneAria", "— direzione non letta (" + before + "): nessun comando · giro " + AirCycle.cycleText(glassOnlyOk()));
                    return;
                }
                boolean ok4 = glassOnlyOk();
                int want = AirCycle.next(before, ok4);
                Rpc.call(a, AC, AC_SET_FAN_DIR, p -> p.writeInt(want));
                hold(BIND_HVAC, AC_GET_FAN_DIR, want);
                Diag.put("comando.ultimo", "clima.direzione " + before + " → " + want);
                bg.postDelayed(() -> {
                    String esito;
                    try {
                        IBinder b = sub(BIND_HVAC);
                        int after = b == null ? -1 : Rpc.callInt(b, AC, AC_GET_FAN_DIR);   // rilettura dopo
                        boolean good = after == want;
                        if (!good) synchronized (holds) { holds.remove(hk(BIND_HVAC, AC_GET_FAN_DIR)); }
                        if (!good && want == AirCycle.GLASS_ONLY && after >= 0) {
                            ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).edit().putBoolean("ariaSoloParabrezzaNo", true).apply();
                            Diag.put("clima.soloParabrezza", "l'auto non ha accettato il 4 (riletto " + after + "): tolto dal giro");
                        }
                        esito = (good ? "✓ rilettura " : "✗ rilettura ") + after + " (" + AirCycle.name(after) + ")";
                    } catch (Exception e) {
                        esito = "— rilettura non riuscita: " + e.getClass().getSimpleName();
                    }
                    Diag.put("verifica.direzioneAria", esito.charAt(0) + " giro " + AirCycle.cycleText(glassOnlyOk()) + " · ultima scelta "
                            + AirCycle.name(before) + " → " + AirCycle.name(want) + " · " + esito.substring(2));
                    airBusy = false;
                    poll();
                }, 1000);
                scheduled = true;
            } catch (Exception e) {
                synchronized (holds) { holds.remove(hk(BIND_HVAC, AC_GET_FAN_DIR)); }
                Diag.error("clima.direzione", e.toString());
            } finally {
                if (!scheduled) {   // nessuna rilettura in coda: il tasto torna libero subito
                    airBusy = false;
                    poll();
                }
            }
        });
    }

    /** 0.4.6 (punto 10): lunotto termico, separato dal parabrezza (switchRearDefrostStatus commuta). */
    public void toggleRearDefrost() {
        if (bg == null || !last.connected || last.rearDefrostOn < 0) return;
        press(BIND_HVAC, AC, AC_SWITCH_REAR_DEFROST, false, AC_GET_REAR_DEFROST, last.rearDefrostOn, "clima.lunotto");
    }

    // ---- riscaldamento intelligente della batteria (0.4.6 studio, 0.4.8 interruttore) ---------------------------
    /**
     * Come l'app di ricarica originale EH32 (ChargeSettingFragment, "batteria in salute"): proprietà BMS
     * DRVNG_PTC_HEAT 557904937. 0.4.9 (issue SWI68 #51): LETTURA 0 = acceso, 1 = spento, altri valori = non
     * disponibile (vedi heatOn/heatValid); COMANDO 1 accende, 2 spegne. Fino alla 0.4.8 la lettura era scritta al
     * contrario. ICarEvService getDrivingBatteryHeatStatus (codice 14, set 13) non si usa. Lettura qui; comando in
     * setBatteryHeat. MIN_VALUE = non leggibile.
     */
    public static final int BMS_DRVNG_PTC_HEAT = 557904937;
    private static final int EV_GET_BATT_HEAT = 14;

    public int batteryHeat() {
        int v = bms.isReady() && bms.supported(BMS_DRVNG_PTC_HEAT) ? bms.getInt(BMS_DRVNG_PTC_HEAT) : Integer.MIN_VALUE;
        return v == 1 || v == 2 || v == 0 ? v : Integer.MIN_VALUE;
    }

    /** 1.1.0: valore letto valido: 0 acceso, 1 spento; ogni altro valore (anche 2, valore iniziale del servizio) = non disponibile. */
    public static boolean heatValid(int v) {
        return v == 0 || v == 1;
    }

    /** 1.1.0: acceso solo con il valore letto 0 (vedi batteryHeat()). */
    public static boolean heatOn(int v) {
        return v == 0;
    }

    /** Esito: comando inviato ma il valore riletto non è cambiato (l'auto non l'ha accettato). */
    public static final int HEAT_REFUSED = 2;
    /** Esito: altro (servizio assente, valore non valido, già così, errore). */
    public static final int HEAT_OTHER = 3;

    /** Esito del comando del riscaldamento: valore riletto (0 acceso, 1/2 spento, MIN_VALUE non letto), se è cambiato e perché no. */
    public interface HeatDone {
        void done(int value, boolean changed, int why);
    }

    private volatile boolean heatBusy;

    /**
     * 0.4.8 (punto 11, issue SWI68 #37): "Riscaldamento intelligente della batteria", come la Gestione ricarica SWI69
     * (EvCharge: ChargeSettingFragment → CarBMSManager.setGlobalProperty(ID_DRVNG_PTC_HEAT 557904937, 1 accende, 2 spegne)).
     * 0.4.9 (issue SWI68 #51): il valore LETTO vale 0 = acceso, 1 = spento (vedi heatOn), come MG4 Energia (CarBackend,
     * stessa proprietà) la cui prova dei comandi riesce sulla SWI69. Fino alla 0.4.8 il launcher leggeva al contrario.
     * 0.5.3 (come la SWI68 1.2.2, decisione di Ernesto, issue SWI68 #37): si cambia ANCHE IN MARCIA, come nell'app
     * originale. Stato riletto qui subito prima del comando (la velocità si legge solo per il log). Rilettura dopo 2 s:
     * se non è cambiato l'interruttore torna com'era e il messaggio lo dice. done sul thread principale. Il launcher non
     * lo accende mai da solo: solo quando lo chiede l'utente. Log ricarica.riscaldamento.
     */
    public void setBatteryHeat(boolean on, HeatDone done) {
        Handler main = new Handler(Looper.getMainLooper());
        if (bg == null || heatBusy) {
            main.post(() -> done.done(last.batteryHeat, false, HEAT_OTHER));
            return;
        }
        heatBusy = true;
        bg.post(() -> {
            int before = Integer.MIN_VALUE;
            float speed = Float.NaN;
            String res;
            int why = HEAT_OTHER;
            try {
                before = batteryHeat();
                try {   // 0.5.3: velocità solo per il log (il comando vale anche in marcia)
                    speed = speedKmh();
                } catch (Throwable ignored) {
                }
                if (!heatValid(before)) res = "valore non valido: nessun comando";
                else if (heatOn(before) == on) res = "già così: nessun comando";
                else {
                    final int cmd = on ? 1 : 2;
                    boolean sent = bms.setInt(BMS_DRVNG_PTC_HEAT, cmd);
                    final int b = before;
                    final float sp = speed;
                    bg.postDelayed(() -> {
                        int after = batteryHeat();
                        boolean ok = heatValid(after) && heatOn(after) == on;
                        Diag.put("ricarica.riscaldamento", "prima " + b + " (" + (heatOn(b) ? "acceso" : "spento") + ") · metodo "
                                + "BMS DRVNG_PTC_HEAT 557904937 valore " + cmd + " (" + (on ? "accendi" : "spegni") + ")" + (sent ? "" : " (invio non riuscito)")
                                + " · dopo " + (after == Integer.MIN_VALUE ? "non letto" : after + " (" + (!heatValid(after) ? "non disponibile" : heatOn(after) ? "acceso" : "spento") + ")")
                                + " · velocità " + (Float.isNaN(sp) ? "non letta" : String.format(java.util.Locale.US, "%.0f", Math.abs(sp)) + " km/h") + " · "
                                + (ok ? "ok" : "NON accettato dall'auto: interruttore rimesso"));
                        last.batteryHeat = after == Integer.MIN_VALUE ? b : after;
                        final int a = last.batteryHeat;
                        heatBusy = false;
                        main.post(() -> done.done(a, ok, ok ? HEAT_OTHER : HEAT_REFUSED));
                    }, 2000);
                    return;
                }
            } catch (Throwable e) {
                res = "errore " + e.getClass().getSimpleName();
            }
            Diag.put("ricarica.riscaldamento", "prima " + (before == Integer.MIN_VALUE ? "non letto" : before + " ("
                    + (!heatValid(before) ? "non disponibile" : heatOn(before) ? "acceso" : "spento") + ")")
                    + " · richiesto " + (on ? "acceso" : "spento") + " · " + res);
            final int v = before;
            final int w = why;
            heatBusy = false;
            main.post(() -> done.done(v, false, w));
        });
    }

    /** Studio per il Controllo funzioni: le due fonti, sola lettura. */
    public String batteryHeatStudy() {
        int b = bms.isReady() ? bms.getInt(BMS_DRVNG_PTC_HEAT) : Integer.MIN_VALUE;
        String ev;
        try {
            IBinder e = sub(BIND_EV);
            ev = e == null ? "servizio assente" : String.valueOf(Rpc.callInt(e, EV, EV_GET_BATT_HEAT));
        } catch (Exception ex) {
            ev = "errore " + ex.getClass().getSimpleName();
        }
        return "BMS DRVNG_PTC_HEAT " + (b == Integer.MIN_VALUE ? "non leggibile" : b + " (" + (!heatValid(b) ? "non disponibile" : heatOn(b) ? "acceso" : "spento") + ")")
                + " · ICarEvService.getDrivingBatteryHeatStatus " + ev + " (solo studio, non usato)";
    }

    // ---- 0.4.6 (punto 1a e 3): Spegni la vettura --------------------------------------------------------------
    /**
     * EH32: come il riquadro "Spegni" della tendina di sistema (SystemUI PowerTile → CarComfortableController
     * .setPowerModeSwitch(2)): servizio comfort di CarAdapterService (bind 15, ICarComfortabletService), codice 8
     * setPowerModeSwitch(int) → proprietà 557897487. Su EH32 non esiste getPowerModeSwitch. ATTENZIONE: il firmware
     * NON blocca lo spegnimento in marcia: marcia P e velocità sotto 1 km/h si ricontrollano qui, subito prima.
     */
    private static final int BIND_COMFORT = 15, COMF_READY = 3, COMF_SET_POWER = 8, POWER_OFF = 2;
    private static final String COMFORT = "com.saicmotor.carapi.comfortablet.ICarComfortabletService";
    /** Accensione SAIC (solo per il log dello spegnimento): 0 spenta, 1 accessori, 2 quadro acceso, 3 avviamento. */
    private static final int IGNITION_STS = 289412477;
    public static final int GEAR_P = 1;

    /** Controllo funzioni (sola lettura): servizio comfort presente e pronto? null = non disponibile, con il motivo in why. */
    public String powerOffAvailable() {
        try {
            IBinder c = sub(BIND_COMFORT);
            if (c == null) return null;
            String d = c.getInterfaceDescriptor();
            if (!COMFORT.equals(d)) return null;
            Boolean ok = Rpc.call(c, COMFORT, COMF_READY, Rpc.NONE, p -> p.readInt() != 0);
            return "servizio comfort (bind 15) presente, pronto " + (ok != null && ok ? "sì" : "no") + " · setPowerModeSwitch (codice 8) presente: sì";
        } catch (Exception e) {
            return null;
        }
    }

    private int readIgnition() {
        try {
            return props != null && props.ready() ? props.getIntSafe(IGNITION_STS) : Integer.MIN_VALUE;
        } catch (Throwable e) {
            return Integer.MIN_VALUE;
        }
    }

    /** Marcia letta adesso dal servizio stato auto (1 P); MIN_VALUE se non si legge. */
    private int readGearNow() {
        try {
            IBinder st = sub(BIND_STATE);
            if (st == null) return Integer.MIN_VALUE;
            Boolean ok = Rpc.call(st, STATE_DESC, ST_SERVICE_READY, Rpc.NONE, p -> p.readInt() != 0);
            if (ok == null || !ok) return Integer.MIN_VALUE;
            return Rpc.callInt(st, STATE_DESC, ST_GEAR);
        } catch (Exception e) {
            return Integer.MIN_VALUE;
        }
    }

    private int readReadyNow() {
        try {
            IBinder st = sub(BIND_STATE);
            return st == null ? Integer.MIN_VALUE : Rpc.callInt(st, STATE_DESC, ST_EPTRDY);
        } catch (Exception e) {
            return Integer.MIN_VALUE;
        }
    }

    /** Esito dello spegnimento: "inviato", "non in P", "errore". */
    public interface PowerOffDone {
        void done(String result);
    }

    /**
     * Spegne la vettura. Solo in P e ferma: marcia e velocità si RILEGGONO qui, subito prima del comando (oltre al
     * controllo fatto prima della conferma); se una delle due non si legge non si invia niente. Dopo 5 s si rileggono
     * accensione e READY: log auto.spegnimento "esito confermato" o "nessun effetto".
     */
    public void powerOff(PowerOffDone done) {
        Handler main = new Handler(Looper.getMainLooper());
        if (bg == null) {
            Diag.put("auto.spegnimento", "richiesto · servizio non collegato · non inviato");
            main.post(() -> done.done("errore"));
            return;
        }
        bg.post(() -> {
            String res;
            int gear = readGearNow(), ign0 = readIgnition(), rdy0 = readReadyNow();
            float speed = speedKmh();
            try {
                IBinder c = sub(BIND_COMFORT);
                if (c == null) res = "non disponibile";
                else if (gear != GEAR_P || Float.isNaN(speed) || Math.abs(speed) >= 1f) res = "non in P";
                else {
                    Rpc.call(c, COMFORT, COMF_SET_POWER, p -> p.writeInt(POWER_OFF));
                    res = "inviato";
                }
            } catch (Exception e) {
                res = "errore";
                Diag.error("auto.spegnimento", e.toString());
            }
            Diag.put("auto.spegnimento", "richiesto · marcia " + (gear == Integer.MIN_VALUE ? "non letta" : gearName(gear))
                    + " · velocità " + (Float.isNaN(speed) ? "non letta" : String.valueOf(speed))
                    + " · metodo ICarComfortabletService.setPowerModeSwitch(2) (bind 15, codice 8) · getPowerModeSwitch assente su EH32"
                    + " · accensione " + ign0 + " · ready " + rdy0 + " · esito " + res);
            if ("inviato".equals(res)) bg.postDelayed(() -> checkPowerOff(ign0, rdy0), 5000);
            String r = res;
            main.post(() -> done.done(r));
        });
    }

    /** 0.5.0 (porting SWI68 1.2.0, issue SWI68 #55): ultimo stato letto da carOnNow(), per i log. */
    private static volatile int powerIgn = Integer.MIN_VALUE, powerRdy = Integer.MIN_VALUE;

    /**
     * 0.5.0 (issue SWI68 #55): auto davvero accesa? Letto adesso (da un thread di lavoro): 1 = accesa (accensione SAIC
     * 2 quadro acceso o 3 avviamento, oppure READY 1), 0 = spenta (accensione 0 o 1 e non READY), -1 = non si sa
     * (servizi non pronti). Di notte l'infotainment può svegliarsi da solo (ricarica, aggiornamenti) ad auto spenta.
     * SWI69: accensione dal CarService (IGNITION_STS 289412477), READY dal servizio stato auto.
     */
    public int carOnNow() {
        int ign = readIgnition(), rdy = readReadyNow();
        powerIgn = ign;
        powerRdy = rdy;
        if (rdy == 1 || ign == 2 || ign == 3) return 1;
        if ((ign == 0 || ign == 1) && rdy != 1) return 0;
        return -1;
    }

    /** "accensione 2 · ready 1" dell'ultima lettura di carOnNow() (per i log). */
    public static String powerText() {
        int i = powerIgn, r = powerRdy;
        return "accensione " + (i == Integer.MIN_VALUE ? "non letta" : String.valueOf(i)) + " · ready " + (r == Integer.MIN_VALUE ? "non letto" : String.valueOf(r));
    }

    private void checkPowerOff(int ignBefore, int rdyBefore) {
        int ign = readIgnition(), rdy = readReadyNow();
        boolean off = ign != Integer.MIN_VALUE && ign < 2 && (ignBefore == Integer.MIN_VALUE || ign < ignBefore)
                || rdyBefore == 1 && rdy == 0;
        Diag.put("auto.spegnimento", "dopo 5 s · accensione " + ignBefore + " → " + ign + " · ready " + rdyBefore + " → " + rdy
                + " · " + (off ? "esito confermato" : "nessun effetto"));
    }

    public void toggleRearFog() {
        press(BIND_LAMP, LAMP, LAMP_SET_REAR_FOG, true, LAMP_GET_REAR_FOG, last.rearFog, "luci.retronebbia");
    }

    public void toggleFrontFog() {
        press(BIND_LAMP, LAMP, LAMP_SET_FRONT_FOG, true, LAMP_GET_FRONT_FOG, last.frontFog, "luci.fendinebbia");
    }

    // ---- 0.4.2 (punto 9): sedili e volante riscaldati, come l'app clima originale EH32 ------------------------

    private int seatCfg = Integer.MIN_VALUE, wheelCfg = Integer.MIN_VALUE, carModel = Integer.MIN_VALUE;
    private String heatCmd = "nessuno";

    private String heatMode() {
        String v = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE).getString("riscaldamentoModo", "auto");
        return "show".equals(v) || "hide".equals(v) ? v : "auto";
    }

    private static boolean wheelModel(int m) {
        for (int x : WHEEL_HEAT_MODELS) if (x == m) return true;
        return false;
    }

    /**
     * Presenza come l'app clima originale (configurazione dell'auto, NON la risposta delle letture: la SWI69 risponde
     * anche sulle auto che non ce l'hanno). Sedili: configurazione 4 = sedili a 3 livelli (2 = assenti; gli altri valori
     * non sono sicuri e in Automatico restano nascosti). Volante: configurazione 0 e modello tra quelli dell'app originale.
     */
    private void readHeat(VehicleClient.State s, long now) {
        String mode = heatMode();
        try {
            if (seatCfg == Integer.MIN_VALUE || wheelCfg == Integer.MIN_VALUE || carModel == Integer.MIN_VALUE) {
                IBinder cfg = sub(BIND_CONFIG);
                if (cfg != null) {
                    if (seatCfg == Integer.MIN_VALUE) seatCfg = Rpc.callInt(cfg, CONFIG, CONFIG_SEAT_HEAT);
                    if (wheelCfg == Integer.MIN_VALUE) wheelCfg = Rpc.callInt(cfg, CONFIG, CONFIG_WHEEL_HEAT);
                    if (carModel == Integer.MIN_VALUE) carModel = Rpc.callInt(cfg, CONFIG, CONFIG_CAR_MODEL);
                }
            }
        } catch (Exception e) {
            forget(BIND_CONFIG);
        }
        boolean seatAuto = seatCfg == 4;
        boolean wheelAuto = wheelCfg == 0 && wheelModel(carModel);
        boolean seatOn = "show".equals(mode) || ("auto".equals(mode) && seatAuto);
        boolean wheelOn = "show".equals(mode) || ("auto".equals(mode) && wheelAuto);
        int rl = -1, rr = -1, rw = -1;
        if (seatOn || wheelOn || "auto".equals(mode)) {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) {
                    rl = Rpc.call(a, AC, AC_GET_SEAT_HEAT, p -> p.writeInt(1), android.os.Parcel::readInt);
                    rr = Rpc.call(a, AC, AC_GET_SEAT_HEAT, p -> p.writeInt(2), android.os.Parcel::readInt);
                    rw = Rpc.callInt(a, AC, AC_GET_WHEEL_HEAT);
                }
            } catch (Exception e) {
                Diag.putQuiet("comfort.lettura", "non riuscita: " + e.getClass().getSimpleName());
            }
        }
        if (seatOn) {
            s.seatLeft = held(S_KEY, K_SEAT_L, rl >= 0 && rl <= 3 ? rl : 0, now);
            s.seatRight = held(S_KEY, K_SEAT_R, rr >= 0 && rr <= 3 ? rr : 0, now);
        }
        if (wheelOn) s.wheelHeat = held(BIND_HVAC, AC_GET_WHEEL_HEAT, rw == 3 ? 1 : 0, now);
        Diag.putQuiet("comfort.riscaldamento", "presenza: sedili config " + q(seatCfg) + (seatAuto ? " (sì)" : " (no)")
                + ", volante config " + q(wheelCfg) + " modello " + q(carModel) + (wheelAuto ? " (sì)" : " (no)")
                + " · fonte configurazione dell'auto (app clima EH32) · scelta " + mode
                + " · letti sedile sx " + rl + " dx " + rr + " volante " + rw + " (3 = acceso)"
                + " · mostrati sedili " + (seatOn ? "sì" : "no") + " volante " + (wheelOn ? "sì" : "no")
                + " · ultimo comando " + heatCmd);
    }

    private static String q(int v) {
        return v == Integer.MIN_VALUE ? "?" : String.valueOf(v);
    }

    private static final int K_SEAT_L = 90031, K_SEAT_R = 90032;

    /** Sedile sinistro (lato 1 dell'auto): un tocco = livello successivo (0 → 1 → 2 → 3 → 0), come l'app originale. */
    public void pressSeatLeft() {
        seatCommand(1);
    }

    public void pressSeatRight() {
        seatCommand(2);
    }

    /** Gruppo Comfort: sedile del guidatore o del passeggero (con la guida a destra il guidatore è il lato 2). */
    public void stepSeat(boolean driver) {
        boolean rhd = CarFeatures.isRightHandDrive(ctx);
        seatCommand(driver == !rhd ? 1 : 2);
    }

    private void seatCommand(int side) {
        if (bg == null) return;
        int key = side == 1 ? K_SEAT_L : K_SEAT_R;
        int cur = predicted(S_KEY, key, side == 1 ? last.seatLeft : last.seatRight);
        if (cur < 0) return;
        int next = (cur + 1) % 4;
        hold(S_KEY, key, next);
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) throw new RemoteException("servizio clima non collegato");
                Rpc.call(a, AC, AC_SWITCH_SEAT_HEAT, p -> p.writeInt(side));
                heatCmd = "sedile " + (side == 1 ? "sx" : "dx") + " " + cur + " → " + next + " inviato";
            } catch (Exception e) {
                heatCmd = "sedile " + (side == 1 ? "sx" : "dx") + " non inviato: " + e.getClass().getSimpleName();
                forget(BIND_HVAC);
            }
            // rilettura dopo ~1 s: se l'auto non è cambiata il pulsante torna allo stato reale
            bg.postDelayed(() -> verifyHeat(key, side, cur), 1100);
        });
    }

    public void toggleWheelHeat() {
        if (bg == null) return;
        int cur = predicted(BIND_HVAC, AC_GET_WHEEL_HEAT, last.wheelHeat);
        if (cur < 0) return;
        hold(BIND_HVAC, AC_GET_WHEEL_HEAT, 1 - cur);
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a == null) throw new RemoteException("servizio clima non collegato");
                Rpc.call(a, AC, AC_SET_WHEEL_HEAT, p -> p.writeInt(1));
                heatCmd = "volante " + (cur == 1 ? "spegni" : "accendi") + " inviato";
            } catch (Exception e) {
                heatCmd = "volante non inviato: " + e.getClass().getSimpleName();
                forget(BIND_HVAC);
            }
            bg.postDelayed(() -> verifyHeat(AC_GET_WHEEL_HEAT, 0, cur), 1100);
        });
    }

    /** side 1/2 = sedile, 0 = volante; before = valore prima del comando. */
    private void verifyHeat(int key, int side, int before) {
        int now = -1;
        try {
            IBinder a = sub(BIND_HVAC);
            if (a != null) {
                if (side == 0) now = Rpc.callInt(a, AC, AC_GET_WHEEL_HEAT) == 3 ? 1 : 0;
                else now = Rpc.call(a, AC, AC_GET_SEAT_HEAT, p -> p.writeInt(side), android.os.Parcel::readInt);
            }
        } catch (Exception ignored) {
        }
        boolean changed = now >= 0 && now != before;
        if (!changed) {
            synchronized (holds) {
                holds.remove(hk(S_KEY, key));   // il pulsante torna subito allo stato reale
            }
        }
        heatCmd += " · riletto " + now + (changed ? " (confermato)" : " (NON cambiato: torno allo stato reale)");
        Diag.put("comfort.ultimoComando", heatCmd);
        poll();
    }

    /**
     * Ricircolo: il servizio ha solo "cambia" (passa allo stato successivo, come il pulsante della home originale);
     * si mostra subito lo stato previsto (interno ↔ esterno) e poi quello letto dall'auto.
     */
    public void toggleRecirc() {
        if (bg == null) return;
        int cur = predicted(BIND_HVAC, AC_GET_LOOP, last.loopMode);
        if (cur < 0) return;
        hold(BIND_HVAC, AC_GET_LOOP, cur == 0 ? 1 : cur == 1 ? 2 : 0);   // giro Interno → Esterno → Auto
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) Rpc.call(a, AC, AC_SWITCH_LOOP, Rpc.NONE);
                Diag.put("clima.ricircoloComando", "cambia (era " + cur + ")");
            } catch (Exception e) {
                Diag.error("clima.ricircolo", e.toString());
                forget(BIND_HVAC);
            }
            poll();
        });
    }

    // ---- temperatura e ventola --------------------------------------------------------------------

    /** Imposta la temperatura lato guida (15 = LO … 31 = HI). Il valore richiesto resta visibile per qualche secondo. */
    public void setDriverTemp(int celsius) {
        int t = Math.max(TEMP_MIN, Math.min(TEMP_MAX, celsius));
        heldTemp = t;
        tempHoldUntil = android.os.SystemClock.uptimeMillis() + HOLD_MS;
        pendingTemp = t;
        sendSoon();
    }

    /** Livello ventola: 0 = spegne il clima, 1..11, 15 = automatico. */
    public void setFanLevel(int level) {
        int l = level == FAN_AUTO || level == FAN_OFF ? level : Math.max(FAN_MIN, Math.min(FAN_MAX, level));
        heldFan = l;
        fanHoldUntil = android.os.SystemClock.uptimeMillis() + HOLD_MS;
        // OFF: l'auto non accetta la ventola a 0 (la rimette a 1 dopo un attimo). Come l'app originale, la ventola resta
        // da 1 in su e "OFF" vuol dire spegnere il clima.
        if (l == FAN_OFF) {
            Diag.put("clima.ventolaOff", "ventola OFF → spengo il clima");
            setHvacPower(false);
            return;
        }
        pendingFan = l;
        sendSoon();
    }

    private void sendPending(IBinder a) throws RemoteException {
        int t = pendingTemp;
        if (t > 0) {
            pendingTemp = -1;
            float f = tempToCar(t);
            Rpc.call(a, AC, AC_SET_DRV_TEMP, p -> p.writeFloat(f));
        }
        int fan = pendingFan;
        if (fan >= 0) {
            pendingFan = -1;
            boolean power = Rpc.callBool(a, AC, AC_GET_POWER);
            if (fan == FAN_OFF) {
                if (power) Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
            } else if (fan == FAN_AUTO) {
                if (!Rpc.callBool(a, AC, AC_GET_AUTO)) Rpc.call(a, AC, AC_SWITCH_AUTO, Rpc.NONE);
            } else {
                if (!power) Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
                Rpc.call(a, AC, AC_SET_FAN, p -> p.writeInt(fan));
            }
        }
    }

    /** Invia il comando subito, senza riscrivere la UI con una lettura immediata. */
    private void sendSoon() {
        if (bg == null) return;
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null) sendPending(a);
            } catch (Exception e) {
                Diag.error("clima.comando", e.toString());
                forget(BIND_HVAC);
            }
        });
    }

    /** Accende o spegne il clima (il servizio SWI69 ha solo il comando "cambia stato"). */
    public void setHvacPower(boolean on) {
        if (bg == null) return;
        bg.post(() -> {
            try {
                IBinder a = sub(BIND_HVAC);
                if (a != null && Rpc.callBool(a, AC, AC_GET_POWER) != on) {
                    Rpc.call(a, AC, AC_SWITCH_POWER, Rpc.NONE);
                }
            } catch (Exception e) {
                Diag.error("clima.accensione", e.toString());
            }
            poll();
        });
    }

    // ---- ricarica: comandi del gestore batteria, come la Gestione ricarica dell'app Energia --------

    /** Limite di ricarica: codice 1..7 (40..100 %). */
    public void setChargeLimitCode(int code) {
        if (code < 1 || code > 7) return;
        chargeCommand(CarBms.CHRG_TRGT_SOC, code, code, "ricarica.limite → " + limitPercent(code) + "%");
    }

    /** Corrente di ricarica AC: codice 1..4 (6 A, 8 A, 16 A, Max). */
    public void setCurrentLimit(int code) {
        if (code < 1 || code > 4) return;
        chargeCommand(CarBms.ALTNG_CHRG_CRNT, code, code, "ricarica.corrente → " + CURRENT_LABELS[code - 1]);
    }

    /** Avvia o ferma la ricarica (cavo collegato). */
    public void setCharging(boolean start) {
        chargeCommand(CarBms.CHRG_CTRL, CTRL_PREPARING, start ? CTRL_START : CTRL_STOP, "ricarica." + (start ? "avvia" : "ferma"));
    }

    /** Avvia o ferma la scarica V2L. */
    public void setDischarging(boolean start) {
        chargeCommand(CarBms.V2X, CTRL_PREPARING, start ? CTRL_START : CTRL_STOP, "v2l." + (start ? "avvia" : "ferma"));
    }

    private void chargeCommand(int prop, int shown, int value, String what) {
        if (bg == null) return;
        hold(S_BMS, prop, shown);
        bg.post(() -> {
            boolean sent = bms.setInt(prop, value);
            Diag.put("ricarica.ultimoComando", what + (sent ? " · inviato" : " · non inviato (gestore batteria non pronto)"));
            poll();
        });
    }

    // ---- 0.4.2 (punto 7d): ricarica programmata, solo se l'auto la supporta -------------------------------------

    private void readSchedule(State s, long now) {
        int mode = bms.getInt(CarBms.RESER_CTRL);
        int sh = bms.getInt(CarBms.RESER_ST_HOUR), sm = bms.getInt(CarBms.RESER_ST_MIN);
        int eh = bms.getInt(CarBms.RESER_SP_HOUR), em = bms.getInt(CarBms.RESER_SP_MIN);
        boolean ok = mode >= 1 && mode <= 3 && sh >= 0 && sh <= 23 && sm >= 0 && sm <= 59 && eh >= 0 && eh <= 23 && em >= 0 && em <= 59;
        if (ok) {
            s.schedMode = held(S_BMS, CarBms.RESER_CTRL, mode, now);
            s.schedStartH = held(S_BMS, CarBms.RESER_ST_HOUR, sh, now);
            s.schedStartM = held(S_BMS, CarBms.RESER_ST_MIN, sm, now);
            s.schedEndH = held(S_BMS, CarBms.RESER_SP_HOUR, eh, now);
            s.schedEndM = held(S_BMS, CarBms.RESER_SP_MIN, em, now);
        }
        Diag.putQuiet("ricarica.programmata", "supportata " + (ok ? "sì" : "no") + " · modo " + mode + " (1 orario, 2 spenta, 3 fino al limite)"
                + " · inizio " + sh + ":" + sm + " · fine " + eh + ":" + em);
    }

    /** Modo della ricarica programmata: 1 orario, 2 spenta, 3 fino al limite (come l'app Energia). */
    public void setScheduleMode(int mode) {
        if (mode < 1 || mode > 3) return;
        chargeCommand(CarBms.RESER_CTRL, mode, mode, "ricarica.programmata → modo " + mode);
    }

    /** Orari della ricarica programmata (l'app Energia EH32 imposta ora e minuti insieme). */
    public void setScheduleTimes(int sh, int sm, int eh, int em) {
        if (bg == null) return;
        hold(S_BMS, CarBms.RESER_ST_HOUR, sh);
        hold(S_BMS, CarBms.RESER_ST_MIN, sm);
        hold(S_BMS, CarBms.RESER_SP_HOUR, eh);
        hold(S_BMS, CarBms.RESER_SP_MIN, em);
        bg.post(() -> {
            boolean ok = bms.setInt(CarBms.RESER_ST_HOUR, sh) & bms.setInt(CarBms.RESER_ST_MIN, sm)
                    & bms.setInt(CarBms.RESER_SP_HOUR, eh) & bms.setInt(CarBms.RESER_SP_MIN, em);
            Diag.put("ricarica.ultimoComando", String.format(java.util.Locale.US, "ricarica.programmata → %02d:%02d - %02d:%02d", sh, sm, eh, em)
                    + (ok ? " · inviato" : " · non inviato (gestore batteria non pronto)"));
            poll();
        });
    }

    /** 0.4.0 (punto 6): sblocca la presa di ricarica (stesso comando della Gestione ricarica: blocco presa = 2). */
    public void unlockChargingSocket() {
        if (bg == null) return;
        hold(S_BMS, CarBms.CHRG_LOCK, 2);
        bg.post(() -> {
            boolean sent = bms.setInt(CarBms.CHRG_LOCK, 2);
            String ora = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date());
            Diag.put("ricarica.sbloccaPresa", (sent ? "inviato alle " : "NON inviato (gestore batteria non pronto) alle ") + ora);
            poll();
        });
    }
}
