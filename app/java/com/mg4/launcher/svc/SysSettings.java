// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.Context;
import android.provider.Settings;

/**
 * 0.4.8 (punto 8, tendina dall'alto): luminosità dello schermo come la tendina di sistema SWI69 R45
 * (SystemUI, com.android.systemui.controller.DisplayController): Settings.System "screen_brightness" (0-255) e
 * "screen_brightness_mode" (1 automatica, 0 manuale). Spostando la luminosità a mano la SystemUI spegne la luminosità
 * automatica: qui si fa lo stesso. Sulla SWI68 la stessa cosa passa da un servizio SAIC (IGeneralService): sulla SWI69
 * quel servizio non c'è. Serve WRITE_SETTINGS (già nel manifest). Stessa interfaccia della SWI68.
 * Volume della voce del navigatore come la tendina SWI69 (QSPanelView → VolumeController.setVolume(2, …)):
 * CarAudioManager del CarService, gruppo di volume dell'uso 11, getGroupVolume / setGroupVolume. Il CarService si usa
 * per riflessione (la libreria android.car è nel classpath di sistema). Serve CAR_CONTROL_AUDIO_VOLUME (firma platform).
 */
public final class SysSettings {
    private static final String BRIGHTNESS = "screen_brightness", BRIGHTNESS_MODE = "screen_brightness_mode";
    private static volatile Context app;

    private SysSettings() {}

    /** Ricorda il contesto dell'app e collega il CarService per il volume della voce (una volta sola). */
    public static synchronized void start(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        try {
            Class<?> carCls = Class.forName("android.car.Car");
            java.lang.reflect.Method create = carCls.getMethod("createCar", Context.class, android.content.ServiceConnection.class);
            car = create.invoke(null, app, new android.content.ServiceConnection() {
                @Override
                public void onServiceConnected(android.content.ComponentName n, android.os.IBinder b) {
                    try {
                        audio = car.getClass().getMethod("getCarManager", String.class).invoke(car, "audio");
                    } catch (Throwable e) {
                        audio = null;
                    }
                    audioTried = true;
                }

                @Override
                public void onServiceDisconnected(android.content.ComponentName n) {
                    audio = null;
                }
            });
            carCls.getMethod("connect").invoke(car);
        } catch (Throwable e) {
            car = null;
            audioTried = true;
        }
    }

    // ---- volume della voce del navigatore (SWI69) ----------------------------------------------------------------
    private static final int USAGE_NAV_VOICE = 11;
    private static volatile Object car, audio;
    /** Collegamento al CarService già provato (riuscito o no): non si aspetta più. */
    private static volatile boolean audioTried;

    private static int navGroup() throws Exception {
        Object a = audio;
        if (a == null) throw new IllegalStateException("CarAudioManager non collegato");
        return (Integer) a.getClass().getMethod("getVolumeGroupIdForUsage", int.class).invoke(a, USAGE_NAV_VOICE);
    }

    /** Aspetta il collegamento del CarService (al massimo ms), solo da un thread di lavoro. */
    public static void waitAudio(long ms) {
        long end = android.os.SystemClock.uptimeMillis() + ms;
        while (!audioTried && android.os.SystemClock.uptimeMillis() < end) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /** Volume della voce del navigatore {attuale, minimo, massimo}, null se non leggibile. */
    public static int[] navVoice() {
        try {
            Object a = audio;
            if (a == null) return null;
            int g = navGroup();
            int v = (Integer) a.getClass().getMethod("getGroupVolume", int.class).invoke(a, g);
            int min = (Integer) a.getClass().getMethod("getGroupMinVolume", int.class).invoke(a, g);
            int max = (Integer) a.getClass().getMethod("getGroupMaxVolume", int.class).invoke(a, g);
            return max > min && v >= min && v <= max ? new int[]{v, min, max} : null;
        } catch (Throwable e) {
            return null;
        }
    }

    // ---- 0.6.0 (porting della SWI68 1.3.0, tendina nuova): stessa interfaccia della SWI68 ----------------------------

    /**
     * Volume della voce del navigatore da 0 a {@link #navVolumeMax()}, -1 se non leggibile. Sulla SWI69 passa dal
     * CarAudioManager (uso 11, come la tendina R45); la SWI68 usa il servizio audio SAIC. Aspetta il CarService al
     * massimo 1,5 s: solo da un thread di lavoro.
     */
    public static int navVolume() {
        waitAudio(1500);
        int[] v = navVoice();
        return v == null ? -1 : v[0] - v[1];
    }

    public static int navVolumeMax() {
        waitAudio(1500);
        int[] v = navVoice();
        return v == null ? -1 : v[2] - v[1];
    }

    public static void setNavVolume(int v) throws Exception {
        int[] now = navVoice();
        if (now == null) throw new IllegalStateException("CarAudioManager non collegato");
        setNavVoice(Math.max(now[1], Math.min(now[2], now[1] + v)));
    }

    /**
     * "Spegni schermo" come la tendina di sistema R45 (QSPanelView → DisplayController.setScreenLockState): si scrive
     * Settings.System "screen_off_state" = 1 e il sistema spegne lo schermo; toccandolo si riaccende. Sulla SWI68 la
     * stessa cosa passa dal broadcast com.saicmotor.screen.off. Serve la firma platform (impostazione non pubblica).
     */
    public static final String SCREEN_OFF_STATE = "screen_off_state";

    public static void screenOff(Context c) {
        try {
            Settings.System.putInt(c.getContentResolver(), SCREEN_OFF_STATE, 1);
        } catch (Throwable e) {
            Diag.error("tendina.schermo", e.getClass().getSimpleName());
        }
    }

    /** true se il sistema ha lo spegnimento dello schermo della tendina R45 (la SystemUI scrive il valore all'avvio). */
    public static boolean saicSystem(Context c) {
        try {
            return Settings.System.getInt(c.getContentResolver(), SCREEN_OFF_STATE, -1) != -1;
        } catch (Throwable e) {
            return false;
        }
    }

    // ---- hotspot (0.4.9, porting SWI68 1.1.0 punto 7) --------------------------------------------------------------
    // Sulla SWI69 la tendina di sistema R45 (SystemUI ApController) non usa il servizio SAIC della SWI68: legge
    // WifiManager.isWifiApEnabled() e accende/spegne con startSoftAp(null) / stopSoftAp(). Sono metodi nascosti di
    // Android 9: si chiamano per riflessione, con il permesso NETWORK_STACK (firma platform).

    /** Hotspot: 1 acceso, 0 spento, -1 non leggibile. */
    public static int hotspot() {
        Context c = app;
        if (c == null) return -1;
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return -1;
            return (Boolean) wm.getClass().getMethod("isWifiApEnabled").invoke(wm) ? 1 : 0;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static void setHotspot(boolean on) throws Exception {
        Context c = app;
        if (c == null) throw new IllegalStateException("impostazioni non collegate");
        android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) c.getSystemService(Context.WIFI_SERVICE);
        if (wm == null) throw new IllegalStateException("WifiManager assente");
        Object r = on ? wm.getClass().getMethod("startSoftAp", android.net.wifi.WifiConfiguration.class).invoke(wm, (Object) null)
                : wm.getClass().getMethod("stopSoftAp").invoke(wm);
        if (Boolean.FALSE.equals(r)) throw new IllegalStateException("rifiutato");
    }

    public static void setNavVoice(int v) throws Exception {
        Object a = audio;
        if (a == null) throw new IllegalStateException("CarAudioManager non collegato");
        a.getClass().getMethod("setGroupVolume", int.class, int.class, int.class).invoke(a, navGroup(), v, 0);
    }

    /** Luminosità 0-255, -1 se non leggibile. */
    public static int brightness() {
        Context c = app;
        if (c == null) return -1;
        try {
            int v = Settings.System.getInt(c.getContentResolver(), BRIGHTNESS, -1);
            return v >= 0 && v <= 255 ? v : -1;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static void setBrightness(int v) throws Exception {
        Context c = app;
        if (c == null) throw new IllegalStateException("impostazioni non collegate");
        int x = Math.max(0, Math.min(255, v));
        if (autoBrightness() == 1) Settings.System.putInt(c.getContentResolver(), BRIGHTNESS_MODE, 0);   // come la SystemUI
        if (!Settings.System.putInt(c.getContentResolver(), BRIGHTNESS, x)) throw new IllegalStateException("scrittura rifiutata");
    }

    /** Luminosità automatica: 1 accesa, 0 spenta, -1 non leggibile. */
    public static int autoBrightness() {
        Context c = app;
        if (c == null) return -1;
        try {
            int v = Settings.System.getInt(c.getContentResolver(), BRIGHTNESS_MODE, -1);
            return v == 1 ? 1 : v == 0 ? 0 : -1;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static void setAutoBrightness(boolean on) throws Exception {
        Context c = app;
        if (c == null) throw new IllegalStateException("impostazioni non collegate");
        if (!Settings.System.putInt(c.getContentResolver(), BRIGHTNESS_MODE, on ? 1 : 0)) throw new IllegalStateException("scrittura rifiutata");
    }
}
