// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import com.mg4.launcher.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Sorgenti audio dell'auto, versione SWI69 (EH32 Color Radio), come la home originale SWI69:
 *  - USB e musica online: MediaBrowserService dell'app com.saicmotor.media
 *  - Bluetooth: A2dpMediaBrowserService di com.android.bluetooth
 *  - Radio FM/DAB: RadioMBService (sessione: titolo, testo, logo, play/pausa, ricerca) +
 *    IRadioManager di com.saicmotor.radio (frequenza, sintonia diretta, stazioni DAB)
 *  - CarPlay / Android Auto (allgo): com.allgo.rui + MediaBrowser per i metadati, come sulla SWI68
 * I preferiti radio li tiene il launcher (l'app Radio li salva in un database privato).
 */
public final class MediaClient {
    // --- sorgenti del launcher -------------------------------------------------------------
    public static final int SRC_RADIO = 1, SRC_USB = 2, SRC_ONLINE = 3, SRC_BT = 4, SRC_CARPLAY = 5, SRC_AAUTO = 6;
    /** 0.4.3 (punto 5): seconda porta USB (tipo C), servizio Usb2MediaBrowserService dell'app Media. */
    public static final int SRC_USB2 = 7;
    /** 0.4.8 (punto 14, dalla SWI68 1.0.8): app installata che suona (Spotify, YouTube Music, Metrolist…), dalle sessioni media attive. */
    public static final int SRC_APP = 8;

    private static volatile int lastActiveSrc;

    /** Sorgente che suona adesso (per il log dei tasti al volante). */
    public static String currentSourceName() {
        return lastActiveSrc == 0 ? "nessuna" : sourceName(lastActiveSrc);
    }

    public static String sourceName(Context c, int s) {
        return sourceName(s);
    }

    public static String sourceName(int s) {
        switch (s) {
            case SRC_RADIO: return "RADIO";
            case SRC_USB: return "MUSICA USB";
            case SRC_USB2: return "MUSICA USB 2";
            case SRC_ONLINE: return "MUSICA ONLINE";
            case SRC_BT: return "BLUETOOTH";
            case SRC_CARPLAY: return "CARPLAY";
            case SRC_AAUTO: return "ANDROID AUTO";
            case SRC_APP: return "APP";
            default: return "MEDIA";
        }
    }

    // --- MediaBrowserService (SWI69) ----------------------------------------------------------
    private static final String MEDIA_PKG = "com.saicmotor.media";
    private static final String RADIO_PKG = "com.saicmotor.radio";

    // --- radio: IRadioManager (com.android.car.radio.service) ----------------------------------
    private static final String RADIO_ACTION = "com.saicmotor.IRadioService";
    private static final String RAD = "com.android.car.radio.service.IRadioManager";
    private static final int RAD_TUNE = 1, RAD_SEEK_FWD = 2, RAD_SEEK_BACK = 3, RAD_SCAN = 8, RAD_ADD_CB = 14, RAD_CURRENT = 16, RAD_ADD_DAB_CB = 37,
            RAD_DAB_TUNE = 41, RAD_DAB_QUERY_LIST = 46;
    private static final String RAD_CB = "com.android.car.radio.service.IRadioCallback";
    private static final String DAB_CB = "com.android.car.radio.service.IDabCallback";
    private static final String ACTION_NEXT_BAND = "__ACTION_NEXT_SOURCE__";
    private static final String ACTION_PREV_BAND = "__ACTION_PREV_SOURCE__";
    /** Bande dell'app Radio SWI69 (ordine di FeatureUtil.getRadioBands: DAB, FM, AM). */
    public static final int BAND_AM = 0, BAND_FM = 1, BAND_DAB = 4;

    // --- CarPlay / Android Auto ---------------------------------------------------------------
    private static final String RUI = "com.allgo.rui.IRemoteUIService";
    private static final int RUI_LAUNCH_APP = 8, RUI_ACTIVE_DEVICE = 15, RUI_GET_STATUS = 17, RUI_MEDIA_KEY = 18;
    public static final int DEV_CARPLAY = 1, DEV_AAUTO = 2;

    /** Stazione radio (preferiti FM / DAB). Per il DAB servono tutti i campi di RadioDabStation. */
    /** 1.0.3 (punto 6): un brano della chiavetta (dalla coda della sessione media). */
    public static final class Track {
        public long id;
        public String title = "", artist = "";
    }

    public static final int USB_QUEUE_MAX = 500;

    public static final class Station {
        public int band, khz, eid, index, pty, type, channel;
        public long sid;
        public String name = "", ensemble = "";
        public String key = "";
        public Bitmap logo;

        /** Nome breve da mostrare: nome RDS/DAB o frequenza. */
        public String label() {
            if (!name.isEmpty()) return name;
            if (band == BAND_AM) return khz + " kHz";
            return String.format(com.mg4.launcher.L.locale(), "%.1f", khz / 1000f);
        }

        /** Seconda riga nell'elenco: frequenza (FM) o multiplex (DAB). */
        public String detail() {
            if (band == BAND_DAB) return ensemble.isEmpty() ? "DAB+" : "DAB+ · " + ensemble;
            if (band == BAND_AM) return khz + " kHz";
            return String.format(com.mg4.launcher.L.locale(), "%.1f MHz", khz / 1000f);
        }

        JSONObject toJson() throws Exception {
            return new JSONObject().put("band", band).put("khz", khz).put("sid", sid).put("eid", eid)
                    .put("index", index).put("pty", pty).put("type", type).put("channel", channel)
                    .put("name", name).put("ensemble", ensemble);
        }

        static Station fromJson(JSONObject o) {
            Station s = new Station();
            s.band = o.optInt("band", BAND_FM);
            s.khz = o.optInt("khz");
            s.sid = o.optLong("sid");
            s.eid = o.optInt("eid");
            s.index = o.optInt("index");
            s.pty = o.optInt("pty");
            s.type = o.optInt("type");
            s.channel = o.optInt("channel");
            s.name = o.optString("name", "");
            s.ensemble = o.optString("ensemble", "");
            return s;
        }
    }

    /** Stato media mostrato dal launcher. */
    public static final class State {
        public int source;                 // sorgente attiva o scelta
        public boolean playing;
        public String title = "";
        public String subtitle = "";
        public long positionMs = -1, durationMs = -1;
        public int radioBand = BAND_FM;
        public String radioFreq = "";      // es. "101,5"
        public String radioUnit = "MHz";
        public String stationKey = "";     // stazione in onda (per evidenziarla tra i preferiti)
        public boolean stationIsFavorite;
        public Bitmap logo;                // logo della stazione in onda, se disponibile
        public Bitmap art;                 // 0.4.2: copertina dalla sessione (Bluetooth/USB/online), se il telefono la manda
        public List<Station> favorites = new ArrayList<>();
        public List<Station> stations = new ArrayList<>();   // elenco della banda in onda (FM o DAB)
        public boolean scanning;                              // ricerca stazioni in corso
        /** 0.6.7: ricerche non riuscite da quando il launcher è partito (la home mostra un avviso quando cresce). */
        public int scanFailures;
        public long radioSid;                                 // 1.0.1 (punto 7b): SId DAB in onda (0 = non noto)
        /** 1.0.3 (punto 6): brani della chiavetta in onda (coda della sessione USB), al massimo 500; vuoto = niente elenco. */
        public List<Track> usbQueue = new ArrayList<>();
        public long usbQueueActive = -1;
        public int radioKhz;                                  // frequenza FM in onda (per evidenziarla)
        public int deviceType;             // 0 nessuno, 1 CarPlay, 2 Android Auto
        /** 0.4.8: app che suona (sorgente "App in riproduzione"): pacchetto e nome dell'app, vuoti se nessuna. */
        public String appPkg = "", appLabel = "";
        public String deviceName = "";
        public final List<Integer> sources = new ArrayList<>();
        // indicazioni di navigazione da CarPlay/AA
        public boolean tbtActive;
        public String tbtDistance = "", tbtRoad = "";
    }

    public interface Listener {
        void onMediaState(State s);
    }

    /** Un MediaBrowserService con il suo controller e riconnessione automatica. */
    private final class Browser {
        final String name;
        final ComponentName cn;
        volatile MediaBrowser browser;
        volatile MediaController controller;
        final MediaController.Callback callback;

        Browser(String name, String pkg, String cls, MediaController.Callback cb) {
            this.name = name;
            this.cn = new ComponentName(pkg, cls);
            this.callback = cb;
        }

        void connect() {
            main.post(() -> {
                if (browser != null) return;
                browser = new MediaBrowser(ctx, cn, new MediaBrowser.ConnectionCallback() {
                    @Override
                    public void onConnected() {
                        try {
                            MediaController c = new MediaController(ctx, browser.getSessionToken());
                            c.registerCallback(callback != null ? callback : refresh, main);
                            controller = c;
                            Diag.put("media." + name, "collegato");
                            post(MediaClient.this::poll);
                        } catch (Exception e) {
                            Diag.error("media." + name, e.toString());
                        }
                    }

                    @Override
                    public void onConnectionSuspended() {
                        controller = null;
                        Diag.put("media." + name, "sospeso");
                        retry(5000);
                    }

                    @Override
                    public void onConnectionFailed() {
                        controller = null;
                        Diag.put("media." + name, "non disponibile");
                        retry(15000);
                    }
                }, null);
                try {
                    browser.connect();
                } catch (Exception e) {
                    Diag.error("media." + name, e.toString());
                    retry(15000);
                }
            });
        }

        void retry(long ms) {
            main.post(() -> {
                MediaBrowser b = browser;
                browser = null;
                if (b != null) {
                    try {
                        b.disconnect();
                    } catch (Exception ignored) {
                    }
                }
                if (started) main.postDelayed(this::connect, ms);
            });
        }

        void disconnect() {
            main.post(() -> {
                MediaBrowser b = browser;
                browser = null;
                controller = null;
                if (b != null) {
                    try {
                        b.disconnect();
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        boolean ready() {
            return controller != null;
        }

        boolean isPlaying() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        }

        /** Stato della sessione per i log: "in riproduzione", "in pausa", "fermo"… */
        String stateName() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            if (c == null) return "sessione non collegata";
            if (ps == null) return "nessuno stato";
            switch (ps.getState()) {
                case PlaybackState.STATE_PLAYING: return "in riproduzione";
                case PlaybackState.STATE_PAUSED: return "in pausa";
                case PlaybackState.STATE_STOPPED: return "fermo";
                case PlaybackState.STATE_BUFFERING: return "in caricamento";
                case PlaybackState.STATE_NONE: return "nessuno";
                default: return "stato " + ps.getState();
            }
        }

        boolean isPaused() {
            MediaController c = controller;
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PAUSED;
        }

        MediaController.TransportControls controls() {
            MediaController c = controller;
            return c == null ? null : c.getTransportControls();
        }
    }

    private final Context ctx;
    private final ServiceLink radio, rui;
    private final Browser usb, usb2, online, bt, radioMbs, remote;
    private final HandlerThread thread = new HandlerThread("mg4-media");
    private Handler bg;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences sp;
    private Listener listener;
    private volatile State last = new State();
    private volatile int chosen;               // sorgente scelta dall'utente
    private volatile Bundle tbt;
    private final StationLogos logos;
    private volatile List<Station> favorites = new ArrayList<>();
    // radio: dati dai callback di IRadioManager
    private volatile Station fmCurrent, dabCurrent;
    private volatile int bandFromCallback = -1;
    private volatile List<Station> dabList = new ArrayList<>();
    private volatile List<Station> fmList = new ArrayList<>();
    private volatile boolean scanning;
    private volatile long scanUntil;
    private volatile String dabText = "";
    private boolean started, running;

    public MediaClient(Context c) {
        ctx = c.getApplicationContext();
        instanceNow = this;
        sp = ctx.getSharedPreferences("mg4launcher", Context.MODE_PRIVATE);
        radio = new ServiceLink(ctx, "radio", ServiceLink.byAction(RADIO_PKG, RADIO_ACTION));
        radio.setOnConnected(() -> post(this::registerRadioCallbacks));
        rui = new ServiceLink(ctx, "carplay", ServiceLink.byComponent("com.allgo.rui", "com.allgo.rui.RemoteUIService", null));
        usb = new Browser("usb", MEDIA_PKG, "com.saicmotor.media.mbs.Usb1MediaBrowserService", null);
        usb2 = new Browser("usb2", MEDIA_PKG, "com.saicmotor.media.mbs.Usb2MediaBrowserService", null);
        online = new Browser("online", MEDIA_PKG, "com.saicmotor.media.mbs.OnlineMediaBrowserService", null);
        bt = new Browser("bt", "com.android.bluetooth", "com.android.bluetooth.a2dpsink.mbs.A2dpMediaBrowserService", null);
        radioMbs = new Browser("radio.sessione", RADIO_PKG, "com.saicmotor.radio.service.RadioMBService", null);
        remote = new Browser("carplay.media", "com.allgo.remoteui.mediabrowserservice",
                "com.allgo.remoteui.mediabrowserservice.RemoteUIMediaBrowserService", remoteCallback);
        logos = new StationLogos(ctx);
        logos.setOnUpdate(this::refreshLogosSoon);
        loadFavorites();
        fmList = loadList("radio_fm_elenco");
        dabList = loadList("radio_dab_elenco");
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /** Chiamata in corso su CarPlay/Android Auto (stato di Allgo: com.allgo.extra.CallStatus diverso da 0). */
    public boolean remoteCallActive() {
        IBinder r = rui.binder();
        if (r == null) return false;
        try {
            android.os.Bundle b = Rpc.call(r, RUI, RUI_GET_STATUS, Rpc.NONE,
                    p -> Rpc.readNullable(p, q -> android.os.Bundle.CREATOR.createFromParcel(q)));
            return b != null && b.getInt("com.allgo.extra.CallStatus", 0) != 0;
        } catch (Exception e) {
            return false;
        }
    }

    public State last() {
        return last;
    }

    public void start() {
        if (started) return;
        started = true;
        running = true;
        setResuming(false);   // 0.6.3: nessuna ripresa in corso all'avvio del launcher (prima di un'eventuale ripresa qui sotto)
        if (bg == null) {
            thread.start();
            bg = new Handler(thread.getLooper());
        }
        radio.start();
        rui.start();
        usb.connect();
        usb2.connect();
        online.connect();
        bt.connect();
        radioMbs.connect();
        remote.connect();
        bg.post(this::setupSharedLists);     // 0.6.3: preferiti ed elenco DAB nella cartella comune MG4
        bg.post(loop);
        WheelKeys.start(ctx);
        WheelKeys.setMedia(wheel);
        RadioLink.start(ctx, bg, this::poll);   // 1.0.3 (punto 3): MG4 Radio come fonte, se c'è col contratto 1
        registerRadioEsito();
        // 0.4.6 (punto 0b): accensione arrivata prima dei servizi media (dal sistema o dal launcher): si riprende adesso
        String sys = takeSystemPowerOn();
        String pw = pendingPowerOn != null ? pendingPowerOn : sys;
        pendingPowerOn = null;
        if (pw != null) resumeLastSource(pw);
        else {   // 0.5.0: controllo del viaggio anche senza accensione segnata (fine viaggio, auto riaccesa)
            bg.removeCallbacks(powerWatch);
            bg.postDelayed(powerWatch, 1000);
        }
    }

    /** Sospende le letture (launcher non visibile) senza scollegarsi dai servizi. */
    public void pause() {
        running = false;
        if (bg != null) bg.removeCallbacks(loop);
    }

    public void resume() {
        if (bg == null || running) return;
        running = true;
        bg.post(loop);
    }

    public void stop() {
        running = false;
        if (instanceNow == this) instanceNow = null;   // 0.4.7 (dalla SWI68 1.0.7): un'accensione dopo lo stop aspetta il prossimo client
        started = false;
        if (bg != null) bg.removeCallbacks(loop);
        if (bg != null) bg.removeCallbacks(powerWatch);   // 0.5.0
        radio.stop();
        rui.stop();
        usb.disconnect();
        usb2.disconnect();
        online.disconnect();
        bt.disconnect();
        radioMbs.disconnect();
        remote.disconnect();
    }

    private void post(Runnable r) {
        if (bg != null) bg.post(r);
    }

    private boolean radioMarked;
    private String tbtKeysLog = "";

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            poll();
            if (!radioMarked && radio.binder() != null) {
                radioMarked = true;
                BootLog.mark(ctx, "radio", null);
            }
            bg.postDelayed(this, 1000);
        }
    };

    /** Callback generico: ogni cambio di stato/metadati aggiorna subito la UI. */
    private final MediaController.Callback refresh = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            post(MediaClient.this::poll);
        }
    };

    // ------------------------------------------------------------------------------------------
    // Lettura stato
    // ------------------------------------------------------------------------------------------

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    private static String join(String a, String b) {
        a = nz(a);
        b = nz(b);
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + " · " + b;
    }

    private Browser browserFor(int src) {
        switch (src) {
            case SRC_USB: return usb;
            case SRC_USB2: return usb2;
            case SRC_ONLINE: return online;
            case SRC_BT: return bt;
            case SRC_RADIO: return radioMbs;
            case SRC_CARPLAY:
            case SRC_AAUTO: return remote;
            default: return null;
        }
    }

    /**
     * 0.4.6 (dalla SWI68 1.0.6, issue #28): sessione media dell'app AllGo (com.allgo.app.androidauto o
     * com.allgo.carplay.service), null se non c'è. Dà titolo e artista anche quando la sessione RemoteUI è vuota.
     */
    /**
     * 0.4.8 (dalla SWI68 1.0.8, issue #46): posizione attuale dallo stato della sessione: quella inviata più il tempo passato da allora (se
     * suona), come fa Android. Mai oltre la durata. -1 se non c'è.
     */
    private static long position(PlaybackState ps, long durationMs) {
        long pos = ps.getPosition();
        if (pos < 0) return -1;
        long at = ps.getLastPositionUpdateTime();
        if (ps.getState() == PlaybackState.STATE_PLAYING && at > 0) {
            long el = android.os.SystemClock.elapsedRealtime() - at;
            if (el > 0) pos += (long) (el * (ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f));
        }
        return durationMs > 0 ? Math.min(pos, durationMs) : pos;
    }

    private boolean appWasPlaying;

    static final PosGuard POS = new PosGuard();

    /**
     * 0.7.1 (come SWI68 1.4.0, punto 5, SWI68 #59 W4DDA): posizione del brano di CarPlay / Android Auto. La barra avanza da sola
     * dall'ultima posizione valida; torna indietro solo se cambia il brano, oppure se la posizione nuova è aggiornata
     * davvero (lastPositionUpdateTime più recente) e diversa di oltre 3 s. Una posizione rimandata a 0 con lo stesso brano
     * in riproduzione non conta (è il ritorno a zero segnalato). Log media.posizione: una riga per brano e una a ogni
     * posizione che torna indietro (sorgente, posizione, durata, velocità, età dell'aggiornamento, stato; nessun titolo).
     */
    static final class PosGuard {
        /** 1.4.3 (punto 4): le regole stanno in {@link TrackClock} (senza Android, provate in tests/). */
        private final TrackClock clock = new TrackClock();
        /** Per le prove: ora finta (elapsedRealtime). */
        java.util.function.LongSupplier testNow;

        private long now() {
            java.util.function.LongSupplier t = testNow;
            return t != null ? t.getAsLong() : android.os.SystemClock.elapsedRealtime();
        }

        synchronized long next(String src, String title, long dur, PlaybackState ps, long raw) {
            float sp = ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f;
            boolean play = ps.getState() == PlaybackState.STATE_PLAYING;
            long r = clock.next(src, title, dur, ps.getPosition(), raw, ps.getLastPositionUpdateTime(), sp, play, now(), ps.getState());
            if (clock.log != null) Diag.put("media.posizione", clock.log);
            return r;
        }
    }


    // ---- 0.4.8 (punto 14): sorgente "App in riproduzione" ------------------------------------------------------
    private volatile MediaController appController;
    private String appLog = "";
    private final java.util.Map<String, String> appLabels = new java.util.HashMap<>();

    private static boolean isPlaying(MediaController c) {
        try {
            PlaybackState ps = c.getPlaybackState();
            return ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Sessione media attiva di un'app installata dall'utente (non di sistema, non AllGo/SAIC, non nostra): prima quella che suona. */
    private MediaController appSession() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            MediaController paused = null;
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if (p == null || p.startsWith("com.allgo.") || p.startsWith("com.saicmotor.") || p.startsWith("com.mg4.")) continue;
                android.content.pm.ApplicationInfo ai;
                try {
                    ai = pm.getApplicationInfo(p, 0);
                } catch (Exception e) {
                    continue;
                }
                if ((ai.flags & (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) continue;
                PlaybackState ps = mc.getPlaybackState();
                int st = ps == null ? PlaybackState.STATE_NONE : ps.getState();
                if (st == PlaybackState.STATE_PLAYING) return mc;
                if (paused == null && (st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING) && mc.getMetadata() != null) paused = mc;
            }
            return paused;
        } catch (Throwable e) {
            return null;
        }
    }

    private String appLabel(String pkg) {
        String l = appLabels.get(pkg);
        if (l != null) return l;
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            l = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            l = pkg;
        }
        appLabels.put(pkg, l);
        return l;
    }

    /** Log media.app: pacchetto e stato della sessione quando cambiano (mai i titoli). */
    private void noteApp(MediaController app) {
        String txt;
        if (app == null) txt = "nessuna app in riproduzione";
        else {
            PlaybackState ps = app.getPlaybackState();
            txt = app.getPackageName() + " · stato " + (ps == null ? "?" : String.valueOf(ps.getState()));
        }
        if (txt.equals(appLog)) return;
        appLog = txt;
        Diag.put("media.app", txt);
    }

    /** Apre l'app che suona (tocco sulla copertina). */
    public boolean openApp() {
        String pkg = last.appPkg;
        if (pkg.isEmpty()) return false;
        if (!Front.canTakeFront(ctx, "app che suona (tocco)", true)) return false;   // 0.7.1: in R o subito dopo no
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Diag.error("media.app", "apertura: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private MediaController.TransportControls appControls() throws RemoteException {
        MediaController c = appController;
        if (c == null) throw new RemoteException("nessuna app in riproduzione");
        return c.getTransportControls();
    }

    private MediaController allgoSession() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if ("com.allgo.app.androidauto".equals(p) || "com.allgo.carplay.service".equals(p)) return mc;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // ---- 0.4.7 (punto 8, dalla SWI68 1.0.7, issue #30): copertina con CarPlay -----------------------------------------------------------------
    private static final String[][] ART_KEYS = {
            {MediaMetadata.METADATA_KEY_ALBUM_ART, "ALBUM_ART"}, {MediaMetadata.METADATA_KEY_ART, "ART"},
            {MediaMetadata.METADATA_KEY_DISPLAY_ICON, "DISPLAY_ICON"}};
    private static final String[][] ART_URI_KEYS = {
            {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, "ALBUM_ART_URI"}, {MediaMetadata.METADATA_KEY_ART_URI, "ART_URI"},
            {MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI, "DISPLAY_ICON_URI"}};
    private String artLog = "";

    /**
     * Copertina di CarPlay / Android Auto, solo in lettura. Si provano, in ordine: la sessione di RemoteUI (quella di
     * sempre), poi le sessioni delle app AllGo (CarPlay e Android Auto). In ognuna: le immagini ALBUM_ART, ART e
     * DISPLAY_ICON, l'icona della descrizione, poi gli indirizzi (…_URI, icona della descrizione) se sono locali
     * (content://, file://, android.resource://): mai internet. L'immagine da un indirizzo si legge una volta e si
     * ricorda finché l'indirizzo non cambia. Log media.copertina quando cambia l'esito (nomi delle chiavi e dimensioni,
     * mai titoli).
     */
    private Bitmap projectionArt(MediaController main, int src) {
        java.util.List<MediaController> list = new ArrayList<>();
        if (main != null) list.add(main);
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if (p.startsWith("com.allgo.") && (main == null || !mc.getSessionToken().equals(main.getSessionToken()))) list.add(mc);
            }
        } catch (Throwable ignored) {
        }
        StringBuilder seen = new StringBuilder();
        Bitmap found = null;
        String how = "nessuna";
        for (MediaController mc : list) {
            MediaMetadata m;
            try {
                m = mc.getMetadata();
            } catch (Throwable e) {
                continue;
            }
            if (m == null) continue;
            String pk = mc.getPackageName().replace("com.allgo.", "");
            for (String[] k : ART_KEYS) {
                Bitmap b = m.getBitmap(k[0]);
                if (b == null) continue;
                seen.append(' ').append(pk).append(':').append(k[1]).append(' ').append(b.getWidth()).append('×').append(b.getHeight());
                if (found == null) {
                    found = b;
                    how = pk + " " + k[1];
                }
            }
            android.media.MediaDescription d = m.getDescription();
            if (d != null && d.getIconBitmap() != null) {
                Bitmap b = d.getIconBitmap();
                seen.append(' ').append(pk).append(":icona ").append(b.getWidth()).append('×').append(b.getHeight());
                if (found == null) {
                    found = b;
                    how = pk + " icona della descrizione";
                }
            }
            java.util.List<String> uris = new ArrayList<>();
            for (String[] k : ART_URI_KEYS) {
                String u = m.getString(k[0]);
                if (u == null || u.isEmpty()) continue;
                seen.append(' ').append(pk).append(':').append(k[1]).append('(').append(scheme(u)).append(')');
                uris.add(u);
            }
            if (d != null && d.getIconUri() != null) {
                seen.append(' ').append(pk).append(":iconaUri(").append(scheme(d.getIconUri().toString())).append(')');
                uris.add(d.getIconUri().toString());
            }
            if (found == null) {
                for (String u : uris) {
                    Bitmap b = loadLocalArt(u);
                    if (b != null) {
                        found = b;
                        how = pk + " indirizzo " + scheme(u);
                        break;
                    }
                }
            }
            if (found == null) {
                // come nella 0.4.6: icona dell'elemento in riproduzione nella coda (MediaDescription)
                try {
                    java.util.List<android.media.session.MediaSession.QueueItem> q = mc.getQueue();
                    long active = mc.getPlaybackState() == null ? -1 : mc.getPlaybackState().getActiveQueueItemId();
                    if (q != null) for (android.media.session.MediaSession.QueueItem it : q) {
                        if (active >= 0 && it.getQueueId() != active) continue;
                        android.media.MediaDescription qd = it.getDescription();
                        Bitmap b = qd.getIconBitmap();
                        if (b == null && qd.getIconUri() != null) b = loadLocalArt(qd.getIconUri().toString());
                        if (b != null) {
                            seen.append(' ').append(pk).append(":coda");
                            found = b;
                            how = pk + " coda";
                        }
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        String log = (src == SRC_CARPLAY ? "CarPlay" : "Android Auto") + " · sessioni " + list.size() + " · chiavi:"
                + (seen.length() == 0 ? " nessuna" : seen.toString()) + " · esito " + (found != null ? "copertina da " + how : "nessuna copertina");
        if (!log.equals(artLog)) {
            artLog = log;
            Diag.put("media.copertina", log);
        }
        projArtFrom = found != null ? how : "";
        return found;
    }

    // ---- 1.0.4 (punto 7, issue SWI132 #7): copertina della musica USB ------------------------------------------------------
    private String usbArtKey = "", usbArtLog = "", usbArtFrom = "";
    private Bitmap usbArtBmp;
    private static final UsbArtRule.Tally USB_ART = new UsbArtRule.Tally();

    /**
     * Copertina della USB (UsbArtRule): immagini della sessione, icona della descrizione, indirizzi locali, poi la voce in
     * onda della coda. Sul filo del servizio media (mai quello della schermata). Si rifà solo quando cambia il brano o
     * quello che la sessione manda; si tiene solo l'immagine del brano in onda, ridotta. I file della chiavetta non si
     * aprono. Log media.copertina (solo quando cambia l'esito) e verifica.copertinaUsb; mai titoli, file o percorsi.
     */
    private Bitmap usbArt(MediaController c, MediaMetadata m, PlaybackState ps, int src, String title, long dur) {
        long active = ps == null ? -1 : ps.getActiveQueueItemId();
        StringBuilder seen = new StringBuilder();
        java.util.List<Object[]> cands = new ArrayList<>();   // {fonte, Bitmap o String(indirizzo)}
        try {
            if (m != null) {
                for (String[] k : ART_KEYS) {
                    Bitmap b = m.getBitmap(k[0]);
                    if (b == null) continue;
                    seen.append(' ').append(k[1]).append(' ').append(b.getWidth()).append('×').append(b.getHeight());
                    cands.add(new Object[]{k[1], b});
                }
                android.media.MediaDescription d = m.getDescription();
                if (d != null && d.getIconBitmap() != null) {
                    Bitmap b = d.getIconBitmap();
                    seen.append(" icona ").append(b.getWidth()).append('×').append(b.getHeight());
                    cands.add(new Object[]{"icona della descrizione", b});
                }
                for (String[] k : ART_URI_KEYS) {
                    String u = m.getString(k[0]);
                    if (u == null || u.isEmpty()) continue;
                    seen.append(' ').append(k[1]).append('(').append(UsbArtRule.kind(u)).append(')');
                    cands.add(new Object[]{k[1], u});
                }
                if (d != null && d.getIconUri() != null) {
                    String u = d.getIconUri().toString();
                    seen.append(" iconaUri(").append(UsbArtRule.kind(u)).append(')');
                    cands.add(new Object[]{"indirizzo dell'icona", u});
                }
            }
            java.util.List<android.media.session.MediaSession.QueueItem> q = c == null ? null : c.getQueue();
            if (q != null) for (android.media.session.MediaSession.QueueItem it : q) {
                if (it.getQueueId() != active) continue;
                android.media.MediaDescription qd = it.getDescription();
                if (qd.getIconBitmap() != null) {
                    seen.append(" coda ").append(qd.getIconBitmap().getWidth()).append('×').append(qd.getIconBitmap().getHeight());
                    cands.add(new Object[]{"coda", qd.getIconBitmap()});
                } else if (qd.getIconUri() != null) {
                    seen.append(" codaUri(").append(UsbArtRule.kind(qd.getIconUri().toString())).append(')');
                    cands.add(new Object[]{"coda", qd.getIconUri().toString()});
                }
                break;
            }
        } catch (Throwable e) {
            seen.append(" errore ").append(e.getClass().getSimpleName());
        }
        String key = src + "|" + title + "|" + dur + "|" + active + "|" + seen;
        if (key.equals(usbArtKey)) return usbArtBmp;
        // brano (o dati) nuovi: la copertina vecchia non si mostra più, si cerca quella del brano in onda
        usbArtKey = key;
        usbArtBmp = null;
        usbArtFrom = "";
        for (Object[] cand : cands) {
            Bitmap b;
            if (cand[1] instanceof Bitmap) b = (Bitmap) cand[1];
            else {
                String u = (String) cand[1];
                if (!UsbArtRule.local(u)) continue;   // internet: ignorato
                b = loadLocalArt(u);
            }
            Bitmap small = shrink(b);
            if (small != null) {
                usbArtBmp = small;
                usbArtFrom = (String) cand[0];
                break;
            }
        }
        String name = src == SRC_USB2 ? "USB 2" : "USB";
        if (!title.isEmpty() || usbArtBmp != null) USB_ART.note((src + "|" + title + "|" + dur).hashCode(), usbArtFrom);   // niente brano: non si conta
        String log = name + " · chiavi:" + (seen.length() == 0 ? " nessuna" : seen.toString()) + " · esito "
                + (usbArtBmp != null ? "copertina da " + usbArtFrom + " " + usbArtBmp.getWidth() + "×" + usbArtBmp.getHeight()
                : "nessuna copertina (icona di serie; i file della chiavetta non si aprono)");
        String sig = log.replaceAll(" \\d+×\\d+", "");   // solo quando cambia l'esito, non a ogni misura diversa
        if (!sig.equals(usbArtLog)) {
            usbArtLog = sig;
            Diag.put("media.copertina", log);
        }
        Diag.put("verifica.copertinaUsb", "✓ brani con copertina " + USB_ART.with() + ", senza " + USB_ART.without()
                + " in questo avvio · fonti: " + USB_ART.sources());
        return usbArtBmp;
    }

    /** Immagine ridotta a UsbArtRule.MAX_PX; null se rotta, vuota o enorme. */
    private static Bitmap shrink(Bitmap b) {
        try {
            if (b == null || b.isRecycled() || !UsbArtRule.usable(b.getWidth(), b.getHeight())) return null;
            int[] sz = UsbArtRule.scaled(b.getWidth(), b.getHeight());
            return sz[0] == b.getWidth() && sz[1] == b.getHeight() ? b : Bitmap.createScaledBitmap(b, sz[0], sz[1], true);
        } catch (Throwable e) {
            return null;
        }
    }

    private static String scheme(String u) {
        int i = u.indexOf(':');
        return i > 0 && i < 20 ? u.substring(0, i) : "?";
    }

    /**
     * Immagine da un indirizzo locale (content, file, android.resource), ridotta a 512 px; null altrimenti.
     * 0.4.7: ricordata per indirizzo (anche quando non si legge), le ultime 4: con due indirizzi nella stessa sessione
     * (uno che non si apre e uno buono) non si rilegge a ogni aggiornamento.
     */
    private final java.util.LinkedHashMap<String, Bitmap> artCache = new java.util.LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> e) {
            return size() > 4;
        }
    };

    private Bitmap loadLocalArt(String u) {
        if (artCache.containsKey(u)) return artCache.get(u);
        Bitmap out = null;
        String sc = scheme(u);
        if ("content".equals(sc) || "file".equals(sc) || "android.resource".equals(sc)) {
            try {
                android.net.Uri uri = android.net.Uri.parse(u);
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                    android.graphics.BitmapFactory.decodeStream(in, null, o);
                }
                int sample = 1;
                while (o.outWidth / (sample * 2) >= 512 && o.outHeight / (sample * 2) >= 512) sample *= 2;
                o = new android.graphics.BitmapFactory.Options();
                o.inSampleSize = sample;
                try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                    out = android.graphics.BitmapFactory.decodeStream(in, null, o);
                }
            } catch (Throwable e) {
                Diag.putQuiet("media.copertinaUri", sc + ": " + e.getClass().getSimpleName());
                out = null;
            }
        }
        artCache.put(u, out);
        return out;
    }

    /** 1.0.6: tocco sul pulsante CarPlay/AA tra le sorgenti: play alla sessione AllGo, altrimenti il tasto del servizio. */
    /**
     * 1.2.0 (issue #28): chip AA/CarPlay tra le sorgenti = solo l'audio. Play alla sessione AllGo (o comando remoto); dopo
     * 3 s, se non suona, un secondo tentativo con il comando remoto. Log media.sorgente con chip ed esito.
     */
    public void projectionAudio(int src) {
        chosen = src;
        phoneWaitGen++;   // l'utente ha scelto: l'attesa del telefono all'accensione si ferma
        String name = sourceName(src);
        post(() -> {
            String how;
            try {
                MediaController a = allgoSession();
                if (a != null) {
                    a.getTransportControls().play();
                    how = "play alla sessione " + a.getPackageName();
                } else {
                    remotePlay(true);
                    how = "comando remoto play";
                }
            } catch (Exception e) {
                how = "errore " + e.getClass().getSimpleName();
            }
            final String h = how;
            if (bg != null) bg.postDelayed(() -> {
                poll();
                State s = last;
                boolean ok = s.playing && s.source == src;
                String extra = "";
                if (!ok) {
                    try {
                        remotePlay(true);
                        extra = " · secondo tentativo con il comando remoto";
                    } catch (Exception e) {
                        extra = " · secondo tentativo non riuscito: " + e.getClass().getSimpleName();
                    }
                }
                Diag.put("media.sorgente", "chip " + name + " toccato · solo audio (nessuna schermata aperta) · " + h + " · "
                        + (ok ? "suona dopo 3 s" : "non suona dopo 3 s") + extra);
            }, 3000);
        });
    }

    /** Fonte della copertina CarPlay/AA, solo per il log media.proiezione. */
    private String projArtFrom = "";

    private String lastProjStudy;

    /**
     * 0.4.6 (dalla SWI68 1.0.5/1.0.6, punto 1e e 6): con CarPlay/Android Auto attivo, quali fonti di metadati e di
     * copertina esistono. Nel log solo pacchetti, sì/no e dimensioni, MAI i testi né le immagini. Scritto quando cambia.
     */
    private void projectionStudy(State s) {
        StringBuilder sb = new StringBuilder(s.deviceType == DEV_AAUTO ? "AA" : "CarPlay");
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            java.util.List<MediaController> list = msm.getActiveSessions(null);
            sb.append(" · sessioni ").append(list.size());
            for (MediaController mc : list) {
                MediaMetadata md = mc.getMetadata();
                PlaybackState ps = mc.getPlaybackState();
                boolean ti = md != null && md.getString(MediaMetadata.METADATA_KEY_TITLE) != null;
                boolean ar = md != null && md.getString(MediaMetadata.METADATA_KEY_ARTIST) != null;
                sb.append(" | ").append(mc.getPackageName()).append(" stato ").append(ps == null ? "?" : String.valueOf(ps.getState()))
                        .append(" titolo ").append(ti ? "sì" : "no").append(" artista ").append(ar ? "sì" : "no");
                for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) {
                    Bitmap b = md == null ? null : md.getBitmap(k);
                    sb.append(' ').append(k.replace("android.media.metadata.", "")).append(' ').append(b == null ? "no" : b.getWidth() + "×" + b.getHeight());
                }
                for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI}) {
                    String u = md == null ? null : md.getString(k);
                    // dell'URI solo lo schema (content/file/http), mai il percorso
                    sb.append(' ').append(k.replace("android.media.metadata.", "")).append(' ')
                            .append(u == null || u.isEmpty() ? "no" : "sì (" + android.net.Uri.parse(u).getScheme() + ")");
                }
                try {
                    java.util.List<android.media.session.MediaSession.QueueItem> q = mc.getQueue();
                    int icons = 0;
                    if (q != null) for (android.media.session.MediaSession.QueueItem it : q) {
                        if (it.getDescription().getIconBitmap() != null || it.getDescription().getIconUri() != null) icons++;
                    }
                    sb.append(" coda ").append(q == null ? "no" : q.size() + " (icone " + icons + ")");
                } catch (Throwable ignored) {
                    sb.append(" coda ?");
                }
            }
        } catch (Exception e) {
            sb.append(" · sessioni non leggibili (").append(e.getClass().getSimpleName()).append(")");
        }
        boolean remoteShown = s.source == SRC_CARPLAY || s.source == SRC_AAUTO;
        sb.append(" · riquadro media del launcher: ").append(remoteShown ? "titolo " + (s.title.isEmpty() ? "no" : "sì")
                + " artista " + (s.subtitle.isEmpty() ? "no" : "sì") + " copertina "
                + (s.art != null ? s.art.getWidth() + "×" + s.art.getHeight() + " da " + projArtFrom : "no") : "sorgente mostrata non CarPlay/AA");
        String txt = sb.toString();
        if (!txt.equals(lastProjStudy)) {
            lastProjStudy = txt;
            Diag.put("media.proiezione", txt);
        }
    }

    /** Riserva: CarPlay / Android Auto dalla sessione media attiva delle app AllGo (0 se nessuna). */
    private int projectionFromSessions() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            for (MediaController mc : msm.getActiveSessions(null)) {
                String p = mc.getPackageName();
                if ("com.allgo.app.androidauto".equals(p)) return DEV_AAUTO;
                if ("com.allgo.carplay.service".equals(p)) return DEV_CARPLAY;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private void poll() {
        if (sharedLists && SystemClock.uptimeMillis() - sharedCheckAt > 5000) reloadShared(false);   // 0.6.3: cambi di MG4 Radio
        State s = new State();

        // CarPlay / Android Auto collegato?
        // 1.0.4 (punto E5): fonte principale il servizio AllGo (getActiveRemoteDevice, codice 15: null = nessuna
        // sessione; tipo 1 CarPlay, 2 Android Auto). Se non risponde, le sessioni media delle app AllGo.
        IBinder r = rui.binder();
        String projSrc = "AllGo (codice 15)";
        boolean ruiOk = false;
        if (r != null) {
            try {
                int[] dev = Rpc.call(r, RUI, RUI_ACTIVE_DEVICE, Rpc.NONE, p -> Rpc.readNullable(p, q -> {
                    int session = q.readInt();
                    String name = q.readString();
                    q.readString();
                    q.readString();
                    int type = q.readInt();
                    s.deviceName = nz(name);
                    return new int[]{type, session};
                }));
                s.deviceType = dev == null ? 0 : dev[0];
                ruiOk = true;
                // nel log niente nome del telefono (dato personale)
                Diag.put("carplay.dispositivo", dev == null ? "nessuno" : ("tipo " + dev[0] + ", sessione " + dev[1]));
            } catch (Exception e) {
                Diag.error("carplay", e.toString());
            }
        }
        if (!ruiOk) {
            projSrc = "sessioni media AllGo (servizio AllGo non risponde)";
            s.deviceType = projectionFromSessions();
        }
        Diag.putQuiet("proiezione", "fonte " + projSrc + " · " + (s.deviceType == DEV_AAUTO ? "AA" : s.deviceType == DEV_CARPLAY ? "CarPlay" : "nessuna"));
        if (radioInsteadOfPhoneAt != 0 && s.deviceType != 0) phoneArrivedLate(s);
        AaConnect.onDevice(ctx, s.deviceType);   // 0.6.8 (come SWI68 1.3.7, punto 8C): collegamento del telefono

        // sorgenti disponibili
        s.sources.add(SRC_RADIO);
        s.sources.add(SRC_USB);
        // 0.4.3 (punto 5): USB 2 solo se c'è musica sulla seconda porta (stato scritto dall'app Media) o se suona/è in pausa
        boolean usb2Shown = usb2Available() || usb2.isPlaying() || usb2.isPaused();
        if (usb2Shown) s.sources.add(SRC_USB2);
        usbBoth = usb2Shown;
        s.sources.add(SRC_BT);
        if (online.ready() && onlineAvailable()) s.sources.add(SRC_ONLINE);
        onlinePossible = s.sources.contains(SRC_ONLINE);
        if (s.deviceType == DEV_CARPLAY) s.sources.add(SRC_CARPLAY);
        if (s.deviceType == DEV_AAUTO) s.sources.add(SRC_AAUTO);
        // 0.4.8 (punto 14): "App in riproduzione", solo con una sessione attiva di un'app non di sistema
        MediaController app = appSession();
        appController = app;
        if (app != null) {
            s.appPkg = app.getPackageName();
            s.appLabel = appLabel(s.appPkg);
            s.sources.add(SRC_APP);
        }
        noteApp(app);

        // sorgente in riproduzione (quella con la sessione in PLAYING)
        int active = 0;
        if (radioMbs.isPlaying()) active = SRC_RADIO;
        else if (usb.isPlaying()) active = SRC_USB;
        else if (usb2.isPlaying()) active = SRC_USB2;
        else if (bt.isPlaying()) active = SRC_BT;
        else if (online.isPlaying()) active = SRC_ONLINE;
        else if (remote.isPlaying() && s.deviceType != 0) active = s.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY;
        boolean appPlaying = active == 0 && app != null && isPlaying(app);
        if (appPlaying) {
            if (!appWasPlaying && chosen != SRC_APP) chosen = 0;   // l'app ha appena iniziato a suonare: si mostra lei
            active = SRC_APP;
        }
        appWasPlaying = appPlaying;
        Diag.put("media.attiva", sourceName(ctx, active));
        lastActiveSrc = active;
        String u2 = "USB 1 " + usb.stateName() + " · USB 2 " + usb2.stateName() + " (musica sulla porta: " + (usb2Available() ? "sì" : "no") + ")";
        if (!u2.equals(usbLog)) {
            usbLog = u2;
            Diag.put("media.usb2", u2);
        }
        rememberSource(active, s.deviceType);
        if (s.deviceType != 0) Diag.put("carplay.riproduzione", remote.stateName());
        // quando il telefono (CarPlay / Android Auto) inizia a suonare diventa la sorgente attiva: i tasti comandano lui
        if ((active == SRC_CARPLAY || active == SRC_AAUTO) && prevActive != active && chosen != active) {
            chosen = active;
            Diag.put("carplay.sorgente", sourceName(ctx, active) + " in riproduzione: diventa la sorgente attiva");
        }
        checkHijack(active);

        // di default si vede la sorgente in riproduzione, altrimenti la radio
        int shown = chosen != 0 ? chosen : (active != 0 ? active : SRC_RADIO);
        if (!s.sources.contains(shown)) shown = active != 0 && s.sources.contains(active) ? active : SRC_RADIO;
        s.source = shown;

        try {
            if (shown == SRC_RADIO) fillRadio(s);
            else if (shown == SRC_APP) fillApp(s);
            else fillSession(s, shown);
        } catch (Exception e) {
            Diag.error("media." + sourceName(ctx, shown), e.toString());
        }
        if (s.deviceType != 0) projectionStudy(s);

        Bundle t = tbt;
        if (t != null && s.deviceType != 0) {
            s.tbtActive = t.getBoolean("IS_TBT_ACTIVE", false);
            s.tbtDistance = (nz(String.valueOf(t.get("DIST_TO_NEXT_JUNCTION"))) + " "
                    + nz(String.valueOf(t.get("DIST_TO_NEXT_JUNCTION_UNIT")))).replace("null", "").trim();
            s.tbtRoad = nz(t.getString("ROAD_AFTER_JUNCTION"));
            // 0.4.6 (punto 1d, solo studio): cosa manda CarPlay/AA per la guida (solo i NOMI delle chiavi, mai vie o valori)
            String keys = android.text.TextUtils.join(",", new java.util.TreeSet<>(t.keySet()));
            if (!keys.equals(tbtKeysLog)) {
                tbtKeysLog = keys;
                Diag.put("nav.proiezioneChiavi", (s.deviceType == DEV_AAUTO ? "AA" : "CarPlay") + " · chiavi " + keys);
            }
        }

        if (s.source == SRC_RADIO) applyRadioLink(s);   // 1.0.3 (punto 3)
        if (s.source != linkSource) {   // 1.0.3 (punto 3): al cambio di sorgente si riprova il collegamento con MG4 Radio
            linkSource = s.source;
            RadioLink.check("cambio di sorgente");
        }
        Studio.audioSource(sourceName(s.source));   // 0.6.8: studio della SystemUI (sorgente audio cambiata, nessuna lettura in più)
        MenuRapido.audioSource(sourceName(s.source));   // 0.6.9 (punto 4C): per dire cosa ha chiuso il pannello rapido
        last = s;
        if (firstListPending && s.source != 0 && s.source != SRC_RADIO) firstDabList("sorgente diversa dalla radio");   // 0.6.5
        main.post(() -> {
            if (listener != null) listener.onMediaState(s);
        });
    }

    private int linkSource = -1;

    /**
     * 1.0.3 (punto 3): con MG4 Radio collegata, stazione, nome già pulito, testo, stato, logo e preferite sono i suoi,
     * così home e app mostrano la stessa cosa. Frequenza e banda restano quelle lette dal servizio radio se MG4 Radio non
     * ne dà una.
     */
    private void applyRadioLink(State s) {
        RadioLink.Stato rs = RadioLink.stato();
        if (rs == null) return;
        int band = RadioLinkRule.band(rs.banda, BAND_FM, BAND_DAB);
        if (band >= 0) {
            s.radioBand = band;
            if (band == BAND_FM && rs.frequenza > 0) {
                s.radioKhz = rs.frequenza;
                s.radioFreq = String.format(java.util.Locale.ITALY, "%.1f", rs.frequenza / 1000f);
            }
            if (band == BAND_DAB && rs.sid != 0) s.radioSid = rs.sid;
        }
        if (!rs.nome.isEmpty()) s.title = rs.nome;
        s.subtitle = rs.testo;
        s.playing = rs.playing;
        s.stationIsFavorite = rs.preferita;
        Bitmap lg = RadioLink.logo(rs.logo);
        if (lg != null) s.logo = lg;
        List<RadioLink.Preferita> pf = RadioLink.preferite();
        List<Station> fav = new ArrayList<>();
        for (RadioLink.Preferita f : pf) {
            Station st = new Station();
            st.band = RadioLinkRule.band(f.banda, BAND_FM, BAND_DAB) < 0 ? BAND_FM : RadioLinkRule.band(f.banda, BAND_FM, BAND_DAB);
            st.khz = f.frequenza;
            st.sid = f.sid;
            st.eid = (int) f.eid;
            st.index = (int) f.indice;
            st.channel = (int) f.canale;
            st.name = f.nome;
            st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
            st.logo = RadioLink.logo(f.logo);
            fav.add(st);
        }
        if (!fav.isEmpty() || rs.pronta) s.favorites = fav;
    }

    private void registerRadioEsito() {
        try {
            ctx.getApplicationContext().registerReceiver(new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(Context c, android.content.Intent i) {
                    RadioLink.onEsito(i);
                }
            }, new android.content.IntentFilter(RadioLink.ACTION_ESITO), RadioLinkRule.PERMISSION, null);
        } catch (Throwable e) {
            Diag.error("radio.collegamento.esito", e.toString());
        }
    }

    private String usbQueueLog = "";
    private List<Track> usbQueueCache = new ArrayList<>();
    private long usbQueueSig = Long.MIN_VALUE;

    private static long queueSig(List<android.media.session.MediaSession.QueueItem> q) {
        if (q == null) return -1;
        long h = q.size();
        int n = Math.min(q.size(), USB_QUEUE_MAX);
        for (int i = 0; i < n; i++) {
            android.media.session.MediaSession.QueueItem it = q.get(i);
            CharSequence t = it.getDescription() == null ? null : it.getDescription().getTitle();
            h = h * 31 + it.getQueueId();
            h = h * 31 + (t == null ? 0 : t.toString().hashCode());
        }
        return h;
    }

    /**
     * 1.0.3 (punto 6, suggerimento di un utente SWI132): elenco dei brani della chiavetta in onda, dalla coda della
     * sessione media USB (la stessa fonte del brano in onda): titolo e artista se ci sono, altrimenti il nome del file. Al
     * massimo 500 voci; nessuna lettura del file system della chiavetta. Se la sessione non dà la coda: niente elenco.
     */
    private void fillUsbQueue(State s, MediaController c, String from) {
        List<android.media.session.MediaSession.QueueItem> q;
        try {
            q = c.getQueue();
        } catch (Throwable e) {
            q = null;
        }
        long sig = queueSig(q);
        if (sig != usbQueueSig) {   // la coda si ricostruisce solo quando cambia davvero (la sessione ne manda sempre una copia)
            usbQueueSig = sig;
            List<Track> out = new ArrayList<>();
            if (q != null) for (android.media.session.MediaSession.QueueItem it : q) {
                if (out.size() >= USB_QUEUE_MAX) break;
                android.media.MediaDescription d = it.getDescription();
                Track tr = new Track();
                tr.id = it.getQueueId();
                tr.title = nz(d == null || d.getTitle() == null ? null : d.getTitle().toString());
                tr.artist = nz(d == null || d.getSubtitle() == null ? null : d.getSubtitle().toString());
                if (tr.title.isEmpty() && d != null && d.getMediaUri() != null) tr.title = nz(d.getMediaUri().getLastPathSegment());
                if (tr.title.isEmpty() && d != null && d.getMediaId() != null) {
                    String id = d.getMediaId();
                    tr.title = id.substring(id.lastIndexOf('/') + 1);
                }
                out.add(tr);
            }
            usbQueueCache = out;
        }
        s.usbQueue = usbQueueCache;
        PlaybackState ps = c.getPlaybackState();
        s.usbQueueActive = ps == null ? -1 : ps.getActiveQueueItemId();
        String line = s.usbQueue.size() + " voci" + (q != null && q.size() > USB_QUEUE_MAX ? " (prime " + USB_QUEUE_MAX + " di " + q.size() + ")" : "")
                + " · fonte coda della sessione " + from + (q == null ? " (la sessione non manda la coda: niente elenco)" : "");
        if (!line.equals(usbQueueLog)) {
            usbQueueLog = line;
            Diag.put("media.usbElenco", line);
        }
    }

    /** 1.0.3 (punto 6): tocco su un brano dell'elenco = suona quel brano. */
    public void playUsbTrack(long id) {
        post(() -> {
            State s = last;
            Browser b = browserFor(s.source == SRC_USB2 || usb2.isPlaying() ? SRC_USB2 : SRC_USB);
            MediaController.TransportControls tc = b == null ? null : b.controls();
            if (tc == null) return;
            tc.skipToQueueItem(id);
            Diag.put("media.usbElenco.tocco", "brano " + id + " chiesto alla sessione " + b.name);
            poll();
        });
    }

    /** 0.4.8 (punto 14): titolo, artista, copertina e stato dalla sessione dell'app che suona. */
    private void fillApp(State s) {
        MediaController c = appController;
        if (c == null) return;
        MediaMetadata m = c.getMetadata();
        PlaybackState ps = c.getPlaybackState();
        if (m != null) {
            s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
            s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
            s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
            Bitmap a = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (a == null) a = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
            s.art = a;
        }
        if (ps != null) {
            s.playing = ps.getState() == PlaybackState.STATE_PLAYING;
            s.positionMs = position(ps, s.durationMs);
        }
        if (s.title.isEmpty()) s.title = s.appLabel;
    }

    /** USB, Bluetooth, online, CarPlay/AA: tutto dalla sessione media. */
    private void fillSession(State s, int src) {
        Browser b = browserFor(src);
        MediaController c = b == null ? null : b.controller;
        if (c != null) {
            MediaMetadata m = c.getMetadata();
            PlaybackState ps = c.getPlaybackState();
            if (m != null) {
                s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
                s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
                s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                s.art = art;
            }
            // 1.0.4 (punto 7): USB e USB 2, stessa ricerca di CarPlay/AA sulla sola sessione della USB (anche la coda)
            if (src == SRC_USB || src == SRC_USB2) s.art = usbArt(c, m, ps, src, s.title, s.durationMs);
            if (src == SRC_BT) {
                // 0.4.2 (punto 11e): cosa manda il telefono via AVRCP
                btMetaSource = m == null ? "nessun dato dal telefono" : "sessione A2DP del Bluetooth (AVRCP)";
                Diag.putQuiet("media.bt.info", "fonte " + btMetaSource + " · titolo " + (s.title.isEmpty() ? "no" : "sì") + " · artista "
                        + (m != null && !nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST)).isEmpty() ? "sì" : "no")
                        + " · copertina " + (s.art != null ? "sì" : "no"));
            }
            if (ps != null) {
                s.playing = ps.getState() == PlaybackState.STATE_PLAYING;
                long pos = ps.getPosition();
                if (s.playing && ps.getLastPositionUpdateTime() > 0) {
                    pos += (long) ((SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime()) * ps.getPlaybackSpeed());
                }
                s.positionMs = pos >= 0 ? Math.min(pos, s.durationMs > 0 ? s.durationMs : pos) : -1;
                // 0.7.1 (punto 5): con CarPlay / Android Auto la barra non torna indietro per sbaglio (Spotify su CarPlay)
                if (src == SRC_CARPLAY || src == SRC_AAUTO)
                    s.positionMs = POS.next(src == SRC_CARPLAY ? "CarPlay" : "Android Auto", s.title, s.durationMs, ps, s.positionMs);
                Diag.put("media." + b.name + ".stato", ps.getState());
            }
        } else if (b != null) {
            Diag.put("media." + b.name + ".stato", "non collegato");
        }
        if ((src == SRC_USB || src == SRC_USB2) && c != null) fillUsbQueue(s, c, b.name);   // 1.0.3 (punto 6)
        switch (src) {
            case SRC_USB:
            case SRC_USB2:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.no_track);
                if (s.subtitle.isEmpty()) s.subtitle = com.mg4.launcher.L.s(R.string.plug_usb);
                break;
            case SRC_BT:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.bt_music);
                if (s.subtitle.isEmpty()) s.subtitle = com.mg4.launcher.L.s(R.string.bt_start);
                break;
            case SRC_ONLINE:
                if (s.title.isEmpty()) s.title = com.mg4.launcher.L.s(R.string.online_music);
                break;
            case SRC_CARPLAY:
            case SRC_AAUTO: {
                // 0.4.6 (dalla SWI68 1.0.6): se la sessione RemoteUI è vuota, titolo e artista dalla sessione dell'app AllGo
                MediaController a = allgoSession();
                if (s.title.isEmpty()) {
                    MediaMetadata m = a == null ? null : a.getMetadata();
                    if (m != null) {
                        s.title = nz(m.getString(MediaMetadata.METADATA_KEY_TITLE));
                        s.subtitle = join(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM));
                        if (s.durationMs <= 0) s.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                    }
                }
                if (s.art == null) s.art = projectionArt(c, src);
                else projArtFrom = "RemoteUI immagine della sessione";
                if (s.title.isEmpty()) s.title = src == SRC_CARPLAY ? "CarPlay" : "Android Auto";
                if (s.subtitle.isEmpty()) s.subtitle = s.deviceName.isEmpty() ? com.mg4.launcher.L.s(R.string.from_phone) : s.deviceName;
                break;
            }
            default:
                break;
        }
    }

    /** 0.6.4: ultima lettura della stazione corrente (RAD_CURRENT). */
    private long radioReadAt;
    private long screenCheckedAt;
    private boolean screenOnCached = true;

    /**
     * 0.6.4: schermo acceso? Spento = sistema non interattivo, oppure schermo spento dalla tendina SAIC/del launcher
     * (Settings.System "screen_off_state" = 1, R45). Letto al massimo ogni 2 s; in dubbio (errore) acceso, come prima.
     */
    private boolean screenOn() {
        long now = SystemClock.uptimeMillis();
        if (now - screenCheckedAt < 2000) return screenOnCached;
        screenCheckedAt = now;
        boolean on = true;
        try {
            android.os.PowerManager pm = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) on = false;
            if (on && android.provider.Settings.System.getInt(ctx.getContentResolver(), "screen_off_state", 0) == 1) on = false;
        } catch (Throwable e) {
            on = true;
        }
        screenOnCached = on;
        return on;
    }

    /** Radio: sessione RadioMBService (nome, testo, logo DAB, stato) + frequenza da IRadioManager. */
    private void fillRadio(State s) {
        MediaController c = radioMbs.controller;
        MediaMetadata m = c == null ? null : c.getMetadata();
        PlaybackState ps = c == null ? null : c.getPlaybackState();
        String author = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_AUTHOR));
        String title = m == null ? "" : rdsName(nz(m.getString(MediaMetadata.METADATA_KEY_TITLE)));   // 0.4.8: nome RDS illeggibile → vuoto (si mostra la frequenza)
        String artist = m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_ARTIST));
        Bitmap art = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        s.playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;

        // stazione FM/AM corrente (frequenza) dal servizio radio
        IBinder b = radio.binder();
        // 0.6.4 (come la SWI68 1.3.4, meno chiamate alla radio): la stazione si legge al massimo una volta al secondo e
        // solo con il launcher davanti e lo schermo acceso (o durante la ripresa della sorgente, che deve vedere quando la
        // radio è pronta). Launcher dietro o schermo spento: nessuna lettura a ripetizione, restano gli eventi del
        // servizio. Gli aggiornamenti chiesti dagli eventi usano l'ultima stazione letta.
        long nowRead = SystemClock.uptimeMillis();
        if (b != null && !resuming && (!running || nowRead - radioReadAt < 900 || !screenOn())) b = null;
        if (b != null) {
            radioReadAt = nowRead;
            try {
                Station cur = Rpc.call(b, RAD, RAD_CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, MediaClient::readRadioStation));
                if (cur != null) {
                    fmCurrent = cur;
                    radioCurrentAt = SystemClock.uptimeMillis();   // 0.4.8: il sintonizzatore risponde (radio pronta)
                }
            } catch (Exception e) {
                if (retryable(e)) Diag.putQuiet("radio.corrente.stato", "non ancora pronta (" + e.getClass().getSimpleName() + "): riprovo al prossimo giro");
                else Diag.error("radio.corrente", e.toString());
            }
        }

        // la sessione radio mette "DAB" come autore per il DAB; per FM/AM nessun autore
        int band;
        if ("DAB".equalsIgnoreCase(author)) band = BAND_DAB;
        else if (m != null) band = fmCurrent != null && fmCurrent.band == BAND_AM ? BAND_AM : BAND_FM;
        else band = bandFromCallback >= 0 ? bandFromCallback : BAND_FM;
        s.radioBand = band;

        if (band == BAND_DAB) {
            Station d = currentDab(title);
            String name = !title.isEmpty() ? title : d != null ? d.name : "";
            s.title = name;
            s.radioFreq = "DAB";
            s.radioUnit = d != null ? d.ensemble : "";
            s.subtitle = !artist.isEmpty() ? artist : nz(dabText);
            s.stationKey = StationLogos.key(BAND_DAB, d != null ? d.sid : 0, 0, name);
            s.radioSid = d != null ? d.sid : 0;
            if (art != null) dabLogo(s.stationKey, name, s.radioSid, art);   // 1.0.3 (punto 2): salvato solo se sicuro
            s.logo = art != null ? art : logos.get(s.stationKey, name);
        } else {
            Station f = fmCurrent;
            int khz = f != null ? f.khz : 0;
            String name = !title.isEmpty() ? title : f != null ? f.name : "";
            if (band == BAND_AM) {
                s.radioFreq = khz > 0 ? String.valueOf(khz) : "";
                s.radioUnit = "kHz";
            } else {
                s.radioFreq = khz > 0 ? String.format(com.mg4.launcher.L.locale(), "%.1f", khz / 1000f) : "";
                s.radioUnit = "MHz";
            }
            // per l'FM la sessione usa il nome RDS come titolo; se è solo la frequenza non è un nome
            s.title = name.matches("[0-9.,\\s]*(MHz|kHz)?") ? "" : name;
            s.subtitle = artist;
            s.stationKey = StationLogos.key(band, 0, khz, s.title);
            s.logo = logos.get(s.stationKey, s.title);
            s.radioKhz = khz;
            if (band == BAND_FM && khz > 0) rememberFm(khz, s.title);
        }
        // elenco delle stazioni della banda in onda. 0.4.3 (punto 6): se è vuoto si mostrano i preferiti della banda
        List<Station> list = band == BAND_DAB ? dabList : fmList;
        String listSrc = band == BAND_DAB ? sp.getString("radio_dab_fonte", "stazioni DAB ascoltate")
                : sp.getString("radio_fm_fonte", "stazioni ascoltate");
        if (list.isEmpty()) {
            List<Station> favBand = new ArrayList<>();
            for (Station st : favorites) if ((st.band == BAND_DAB) == (band == BAND_DAB)) favBand.add(st);
            if (!favBand.isEmpty()) {
                list = favBand;
                listSrc = "preferiti (elenco del servizio vuoto)";
            }
        }
        String el = "fonte " + listSrc + " · " + (band == BAND_DAB ? "DAB " : "FM ") + list.size() + " stazioni";
        if (!el.equals(radioListLog)) {
            radioListLog = el;
            Diag.put("radio.elenco", el + " · aggiornato: " + radioListWhy);
        }
        for (Station st : list) {
            if (st.key.isEmpty()) st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
            if (st.logo == null) st.logo = logos.get(st.key, st.name);
        }
        s.stations = list;
        scanTimeouts();
        s.scanning = scanning;
        s.scanFailures = scanFailures;
        Diag.put("radio.corrente", "banda " + band + ", " + s.radioFreq + " " + s.radioUnit + ", " + s.title
                + (ps != null ? " (stato " + ps.getState() + ")" : ""));

        List<Station> fav = favorites;
        for (Station st : fav) {
            if (st.logo == null) st.logo = logos.get(st.key, st.name);
            if (st.key.equals(s.stationKey)) s.stationIsFavorite = true;
        }
        s.favorites = fav;
        if (!favLine.startsWith("✓")) {   // 1.0.2 aggiunta F: stato prima del primo passaggio, solo quando cambia
            // 1.0.3 (punto 1): sempre disponibile, la levetta la esegue il launcher quando l'auto non lo fa entro 500 ms
            String fl = "— opzione disponibile (levetta eseguita dal launcher se l'auto non cambia stazione entro 500 ms)"
                    + " · " + (favoritesOnly() ? "accesa" : "spenta") + " · preferite " + favorites.size() + " · nessun passaggio ancora";
            if (!fl.equals(favLine)) {
                favLine = fl;
                Diag.put("verifica.levettaPreferite", fl);
            }
        }
        if (s.title.isEmpty()) s.title = s.radioFreq.isEmpty() ? com.mg4.launcher.L.s(R.string.src_radio) : s.radioFreq + " " + s.radioUnit;
    }

    private String dabPrevKey;
    private long dabPrevHash, dabPrevAt = -1;
    private String dabLogoLine = "";

    /**
     * 1.0.3 (punto 2, DabLogoRule): un logo trasmesso in DAB si salva (cache e cartella comune MG4/loghi/_stazioni)
     * solo con SId noto, stazione non appena cambiata e la stessa immagine letta due volte di fila; altrimenti si mostra
     * soltanto.
     */
    private void dabLogo(String key, String name, long sid, Bitmap art) {
        long now = SystemClock.uptimeMillis();
        long h = imageHash(art);
        int d = DabLogoRule.decide(sid, tuneAt > 0 ? now - tuneAt : -1, key, h, dabPrevKey, dabPrevHash, dabPrevAt < 0 ? -1 : now - dabPrevAt);
        if (d != DabLogoRule.FIRST_READ || !key.equals(dabPrevKey)) {
            dabPrevKey = key;
            dabPrevHash = h;
            dabPrevAt = now;
        }
        if (d == DabLogoRule.SAVE) logos.put(key, name, art);
        String line = (name.isEmpty() ? key : name) + ": " + DabLogoRule.text(d);
        if (!line.equals(dabLogoLine) && d != DabLogoRule.FIRST_READ) {
            dabLogoLine = line;
            Diag.put("radio.logoDab", line);
        }
    }

    /** Impronta leggera di un'immagine: misure e una griglia di 8×8 punti. */
    static long imageHash(Bitmap b) {
        long h = 1125899906842597L;
        int w = b.getWidth(), ht = b.getHeight();
        h = 31 * h + w;
        h = 31 * h + ht;
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) h = 31 * h + b.getPixel(Math.min(w - 1, x * w / 8 + w / 16), Math.min(ht - 1, y * ht / 8 + ht / 16));
        return h;
    }

    /** Stazione DAB in onda: dal callback, oppure cercata per nome nell'elenco DAB. */
    private Station currentDab(String name) {
        Station d = dabCurrent;
        if (d != null && (name.isEmpty() || d.name.equalsIgnoreCase(name))) return d;
        for (Station x : dabList) if (x.name.equalsIgnoreCase(name)) return x;
        return d;
    }

    /** RadioStation: canale (kHz), sottocanale, banda, RadioRds (Parcelable o null). */
    private static Station readRadioStation(Parcel p) {
        Station st = new Station();
        st.khz = p.readInt();
        p.readInt();                               // sottocanale
        st.band = p.readInt();
        String cls = p.readString();               // writeParcelable: nome della classe, null se assente
        if (cls != null) {
            st.name = rdsName(nz(p.readString()));   // programService (nome RDS); 0.4.8: byte RDS letti come UTF-16 ricostruiti
            p.readString();                        // artista
            p.readString();                        // titolo
        }
        return st;
    }

    /** RadioDabStation (ordine di writeToParcel). */
    private static Station readDabStation(Parcel p) {
        Station st = new Station();
        st.band = BAND_DAB;
        st.pty = p.readInt();
        st.name = rdsName(nz(p.readString()));
        st.sid = p.readLong();
        st.ensemble = nz(p.readString());
        st.eid = p.readInt();
        st.index = p.readInt();
        st.type = p.readInt();
        st.channel = p.readInt();
        return st;
    }

    private static void writeDabStation(Parcel p, Station st) {
        p.writeInt(1);                             // non null
        p.writeInt(st.pty);
        p.writeString(st.name);
        p.writeLong(st.sid);
        p.writeString(st.ensemble);
        p.writeInt(st.eid);
        p.writeInt(st.index);
        p.writeInt(st.type);
        p.writeInt(st.channel);
    }

    // ---- callback dal servizio radio (stazione, banda, DAB) ---------------------------------

    private final Binder radioCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(RAD_CB);
                return true;
            }
            try {
                data.enforceInterface(RAD_CB);
                if (code == 1) {                   // onRadioStationChanged(RadioStation)
                    if (data.readInt() != 0) fmCurrent = readRadioStation(data);
                } else if (code == 4) {            // onScanStarted(int banda)
                    // 0.6.7: la risposta arriva; la scadenza resta 60 s dalla richiesta (prima 120 s da qui)
                    int band = data.readInt();
                    scanStartedSeen = true;
                    if (!scanning) {               // ricerca avviata da altri (app Radio): si mostra lo stesso
                        scanning = true;
                        scanRequestedAt = SystemClock.uptimeMillis();
                        scanUntil = scanRequestedAt + SCAN_TIMEOUT_MS;
                    }
                    Diag.put("radio.ricerca", "avviata (callback del servizio), banda " + band);
                } else if (code == 5) {            // onScanFinished(int banda, List<RadioStation>)
                    int band = data.readInt();
                    int n = data.readInt();
                    List<Station> found = new ArrayList<>();
                    for (int i = 0; i < n && i < 200; i++) if (data.readInt() != 0) found.add(readRadioStation(data));
                    boolean wasOurs = scanning;
                    scanning = false;
                    if (!found.isEmpty() && band != BAND_DAB) {
                        mergeFm(found, true);
                        sp.edit().putString("radio_fm_fonte", "servizio radio (ricerca)").apply();
                    }
                    // 0.6.7: sulla R45 il servizio manda l'elenco solo a ricerca completa (mScannedStations); se la ricerca
                    // si interrompe (una sintonia, un'altra sorgente) manda null (n = -1) e l'elenco non cambia.
                    if (n < 0) {
                        boolean byTune = SystemClock.uptimeMillis() - tuneAt < 3000;
                        scanEnd(!byTune && wasOurs ? 0 : -1, "interrotta: il servizio non ha mandato l'elenco"
                                + (byTune ? " (una stazione sintonizzata durante la ricerca)" : ""), wasOurs && !byTune);
                    } else {
                        scanEnd(found.isEmpty() ? 0 : 1, "finita con " + found.size() + " stazioni, banda " + band, wasOurs && found.isEmpty());
                    }
                    radioListWhy = "evento del servizio: ricerca finita" + askedBy();
                    if (band != BAND_DAB) LogoPacks.noteStations(BAND_FM, found);
                } else if (code == 3) {            // onRadioBandChanged(int)
                    bandFromCallback = data.readInt();
                    Diag.put("radio.banda", bandFromCallback);
                }
            } catch (Exception e) {
                Diag.error("radio.callback", e.toString());
            }
            if (reply != null) reply.writeNoException();
            if (code == 1 || code == 3 || code == 4 || code == 5) post(MediaClient.this::poll);   // non per segnale, RDS…
            return true;
        }
    };

    private final Binder dabCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(DAB_CB);
                return true;
            }
            try {
                data.enforceInterface(DAB_CB);
                if (code == 2) {                   // notifyDabStationListInfoChanged(List<RadioDabStation>)
                    int n = data.readInt();
                    List<Station> out = new ArrayList<>();
                    for (int i = 0; i < n && i < 300; i++) if (data.readInt() != 0) out.add(readDabStation(data));
                    if (!out.isEmpty()) {
                        java.util.Collections.sort(out, (x, y) -> x.name.compareToIgnoreCase(y.name));
                        dabList = out;
                        saveList("radio_dab_elenco", out);
                        sp.edit().putString("radio_dab_fonte", "servizio radio (elenco DAB)").apply();
                    }
                    Diag.put("radio.dab.elenco", out.size() + " stazioni");
                    radioListWhy = "evento del servizio: elenco DAB" + askedBy();
                    if (scanning && scanBand == BAND_DAB) scanEnd(out.isEmpty() ? 0 : 1, "finita con " + out.size() + " stazioni DAB (elenco del servizio)", out.isEmpty());
                    // paese RDS dalle stazioni DAB (conferma o corregge il paese automatico dei loghi)
                    LogoPacks.noteStations(BAND_DAB, out);
                } else if (code == 3) {            // notifyDabMainInfoChanged(RadioDabStation)
                    if (data.readInt() != 0) {
                        dabCurrent = readDabStation(data);
                        bandFromCallback = BAND_DAB;
                        rememberDab(dabCurrent);
                    }
                } else if (code == 4) {            // notifyDabDLSChanged(char[])
                    char[] t = data.createCharArray();
                    dabText = t == null ? "" : new String(t).trim();
                }
            } catch (Exception e) {
                Diag.error("radio.dab.callback", e.toString());
            }
            if (reply != null) reply.writeNoException();
            if (code == 2 || code == 3) {
                dabEventAt = SystemClock.uptimeMillis();   // 0.4.9: il servizio radio ha dati DAB veri (sintonizzatore attivo)
                post(MediaClient.this::poll);
            }
            return true;
        }
    };

    private void registerRadioCallbacks() {
        IBinder b = radio.binder();
        if (b == null) return;
        radioLinkedAt = SystemClock.uptimeMillis();   // 0.4.9: da qui contano le risposte del sintonizzatore
        try {
            Rpc.call(b, RAD, RAD_ADD_CB, p -> p.writeStrongBinder(radioCallback));
            Diag.put("radio.callback", "registrato");
        } catch (Exception e) {
            Diag.error("radio.callback.registra", e.toString());
        }
        try {
            Rpc.call(b, RAD, RAD_ADD_DAB_CB, p -> p.writeStrongBinder(dabCallback));
        } catch (Exception e) {
            Diag.error("radio.dab.registra", e.toString());
        }
        // 0.6.5: niente più richiesta dell'elenco DAB a ogni collegamento. Sulla R45 queryDabStationList è la "ricerca"
        // del sintonizzatore (nell'app Radio di serie la chiama solo il tasto di ricerca, btn_dab_scan) e con la radio in
        // onda passa per le altre stazioni dell'ensemble. Si chiede solo se il launcher non ha nessun elenco e la radio
        // non è in onda (firstDabList).
        firstDabList("collegamento al servizio radio");
    }

    /** 0.6.5: chi ha chiesto l'ultimo elenco/ricerca al servizio ("" = nessuno: evento arrivato da solo, es. app Radio). */
    private volatile String lastAsk = "";

    private String askedBy() {
        String a = lastAsk;
        lastAsk = "";
        return a.isEmpty() ? " (non chiesto dal launcher)" : " (chiesto da: " + a + ")";
    }

    /** 0.6.5: in attesa del primo elenco DAB finché la radio non è sorgente in onda. */
    private volatile boolean firstListPending;

    /**
     * 0.6.5: primo elenco DAB (launcher senza elenco DAB e senza file comune). Si chiede al servizio solo con una sorgente
     * diversa dalla radio in onda; con la radio in onda (o sorgente non ancora letta) si aspetta, e lo si chiede da poll
     * appena la sorgente non è la radio. Sempre senza comandi in più.
     */
    private void firstDabList(String why) {
        if (!dabList.isEmpty()) {
            firstListPending = false;
            Diag.put("radio.elenco.primo", "non serve: " + dabList.size() + " stazioni DAB già note (" + (sharedLists ? "cartella comune" : "launcher") + ")");
            return;
        }
        State st = last;
        if (st.source == 0 || st.source == SRC_RADIO) {
            firstListPending = true;
            Diag.put("radio.elenco.primo", "rimandato: " + (st.source == 0 ? "sorgente non ancora letta" : "radio in onda") + " (" + why + ")");
            return;
        }
        firstListPending = false;
        IBinder b = radio.binder();
        if (b == null) return;
        try {
            radioListWhy = "primo elenco (radio non in onda)";
            lastAsk = "primo elenco, radio non in onda";
            Rpc.call(b, RAD, RAD_DAB_QUERY_LIST, Rpc.NONE);
            Diag.put("radio.elenco.primo", "chiesto al servizio: nessun elenco DAB e radio non in onda (" + why + ")");
        } catch (Exception e) {
            Diag.error("radio.elenco.primo", e.getClass().getSimpleName());
        }
    }

    // ------------------------------------------------------------------------------------------
    // Comandi
    // ------------------------------------------------------------------------------------------

    /** Passa alla sorgente precedente/successiva e la avvia. */
    public void cycleSource(int dir) {
        State s = last;
        List<Integer> list = s.sources;
        if (list.isEmpty()) return;
        int i = list.indexOf(s.source);
        int next = list.get(((i < 0 ? 0 : i) + dir + list.size()) % list.size());
        selectSource(next);
    }

    /** Mostra la sorgente e la avvia (play sulla sua sessione, come fa la home originale). */
    // --- musica online: funziona solo se l'auto ha la funzione attiva (come l'app Media originale) ---
    private static final String FEATURE_URI = "content://com.saicmotor.caradapter.featureprovider/feature/key/";
    private static final String FEATURE_ONLINE = "media_Onlinemusic___";
    private volatile String onlineFeature;      // valore della configurazione, null = non ancora letto / non leggibile
    private volatile boolean onlineFeatureRead;
    private volatile boolean onlineFailed;      // toccata ma non è partita: nascosta fino al riavvio del launcher

    /** "0" = funzione assente sull'auto: il servizio esiste ma non riproduce nulla, quindi il pulsante non si mostra. */
    /** 0.4.4: sulla SWI69 la musica Online di solito non c'è: l'opzione si mostra solo se la sorgente è comparsa. */
    public static volatile boolean onlinePossible;

    private boolean onlineAvailable() {
        if (!onlineFeatureRead) {
            onlineFeatureRead = true;
            try (android.database.Cursor q = ctx.getContentResolver().query(
                    android.net.Uri.parse(FEATURE_URI + FEATURE_ONLINE), null, null, null, null)) {
                if (q != null && q.moveToNext()) onlineFeature = q.getString(0);
            } catch (Throwable e) {
                Diag.error("media.online.funzione", e.toString());
            }
            Diag.put("media.online.funzione", onlineFeature == null ? "non leggibile" : onlineFeature + (("0".equals(onlineFeature)) ? " (assente)" : ""));
        }
        if (onlineFailed) return false;
        return !"0".equals(onlineFeature);
    }

    public void selectSource(int src) {
        if (src != SRC_BT && btWaitSince != 0) post(() -> {
            btWaitGen++;
            btWaitDone();
            Diag.put("media.bt.attesa", "interrotta: l'utente ha scelto " + sourceName(src));
        });
        chosen = src;
        phoneWaitGen++;   // 0.4.8: scelta dell'utente → l'attesa del telefono all'accensione si ferma
        radioInsteadOfPhoneAt = 0;
        if (src == SRC_RADIO) markRadioByUser();
        post(() -> {
            try {
                if (src == SRC_CARPLAY || src == SRC_AAUTO) {
                    remotePlay(true);
                } else if (src == SRC_APP) {
                    appControls().play();
                } else {
                    Browser b = browserFor(src);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    if (src == SRC_BT) {
                        // Bluetooth: come la home originale SWI69 R45 si chiede il cambio sorgente all'app Media, che
                        // prende il fuoco audio, avvia l'audio A2DP e dà play. Il launcher non prende il fuoco da solo
                        // (toglierlo all'app Media la faceva mettere in pausa: play/pausa a ripetizione).
                        startBt("scelta dall'utente");
                    } else if (src == SRC_RADIO) {
                        // 0.4.2 (punto 11b): la radio si avvia davvero (sorgente, fuoco audio, ultima stazione)
                        startRadio("scelta dall'utente");
                    } else if (tc != null) {
                        tc.play();
                    } else {
                        Diag.put("media.avvio", sourceName(ctx, src) + ": sessione non collegata");
                    }
                    if (src == SRC_ONLINE) {
                        // se dopo qualche secondo non è partita, la funzione non c'è: si torna alla radio e si nasconde
                        bg.postDelayed(() -> {
                            if (!online.isPlaying()) {
                                onlineFailed = true;
                                Diag.put("media.online", "non parte: nascosta");
                                if (chosen == SRC_ONLINE) chosen = SRC_RADIO;
                                poll();
                            }
                        }, 6000);
                    }
                }
            } catch (Exception e) {
                Diag.error("media.avvio " + sourceName(ctx, src), e.toString());
            }
            poll();
        });
    }

    // --- Bluetooth: sorgente audio dell'auto, come l'app Media originale (com.saicmotor.media) ------------

    /**
     * Cambio sorgente alla musica Bluetooth come la home originale SWI69 R45 (ModeManager.sendCommand):
     * startService a com.saicmotor.media/.service.MediaService con extra "command" = CommandParcelable
     * (evento 32769 = cambia sorgente, 32773 = cambia e riproduci; tipo 2 = musica Bluetooth).
     */
    private boolean btSwitchCommand(int event) {
        try {
            Intent i = new Intent().setComponent(new android.content.ComponentName("com.saicmotor.media",
                    "com.saicmotor.media.service.MediaService")).setPackage("com.saicmotor.media");
            i.putExtra("command", new com.saicmotor.common.CommandParcelable(event,
                    com.saicmotor.common.CommandParcelable.TYPE_BT_MUSIC, "com.saicmotor.launcher"));
            boolean ok = ctx.startService(i) != null;
            Diag.put("media.bt.sorgente", "comando all'app Media (evento " + event + "): " + (ok ? "inviato" : "servizio non trovato"));
            return ok;
        } catch (Exception e) {
            Diag.put("media.bt.sorgente", "comando all'app Media non riuscito: " + e.getClass().getSimpleName());
            return false;
        }
    }

    // ---- 0.4.2 (punto 11c): avvio del Bluetooth affidabile ----------------------------------------------------
    // Perché a volte non partiva: l'app Media (MediaService.k) avvia il Bluetooth solo se ottiene subito il fuoco audio
    // e se ha già il suo controller della sessione A2DP; appena avviata (processo freddo) o con la radio che tiene il
    // fuoco, il comando 32769 non fa nulla. Ora: comando, poi dopo 1,5 s "cambia e riproduci" (32773), dopo altri 2 s
    // play diretto sulla sessione A2DP, e solo alla fine la pagina Bluetooth dell'app Media.
    private int btAttempt;

    private void startBt(String why) {
        btAttempt++;
        final int attempt = btAttempt;
        boolean sent = btSwitchCommand(com.saicmotor.common.CommandParcelable.SWITCH_SOURCE);
        Diag.put("media.bt.esito", "avvio (" + why + "): comando 32769 " + (sent ? "inviato" : "non inviato"));
        bg.postDelayed(() -> {
            if (attempt != btAttempt || bt.isPlaying()) {
                if (bt.isPlaying()) Diag.put("media.bt.esito", "partito al 1° tentativo (" + why + ")");
                return;
            }
            boolean s2 = btSwitchCommand(com.saicmotor.common.CommandParcelable.SWITCH_SOURCE_PLAY);
            Diag.put("media.bt.esito", "non partito: 2° tentativo (32773) " + (s2 ? "inviato" : "non inviato"));
            bg.postDelayed(() -> {
                if (attempt != btAttempt) return;
                if (bt.isPlaying()) {
                    Diag.put("media.bt.esito", "partito al 2° tentativo (" + why + ")");
                    return;
                }
                MediaController.TransportControls tc = bt.controls();
                if (tc != null) tc.play();
                Diag.put("media.bt.esito", "non partito: 3° tentativo (play sulla sessione A2DP" + (tc == null ? ": non collegata" : "") + ")");
                checkBtStarted(attempt, sent || s2 || tc != null);
            }, 2000);
        }, 1500);
    }

    private void btCommandResult(String what, boolean wantPlaying) {
        bg.postDelayed(() -> Diag.put("media.bt.comandi", what + ": inviato · " + (bt.isPlaying() == wantPlaying ? "riuscito"
                : "nessun effetto dopo 2 s (" + bt.stateName() + ")")), 2000);
    }

    /**
     * Esito finale (dopo i tre tentativi): se il Bluetooth non è partito si ripiega sull'app Media originale (pagina Bluetooth),
     * che fa partire la musica come quando si sceglie la sorgente lì.
     */
    private void checkBtStarted(int attempt, boolean sent) {
        bg.postDelayed(() -> {
            if (attempt != btAttempt) return;
            boolean playing = bt.isPlaying();
            if (playing) {
                Diag.put("media.bt.esito", "partito al 3° tentativo");
                return;
            }
            if (resuming) {
                Diag.put("media.bt.esito", "non partito dopo 3 tentativi all'accensione: passo alla radio");
                startRadio("Bluetooth non partito all'accensione");
                return;
            }
            Diag.put("media.bt.esito", "non partito dopo 3 tentativi" + (sent ? "" : " (sessione non collegata)") + ": apro la pagina Bluetooth dell'app Media");
            if (!Front.canTakeFront(ctx, "app Media (Bluetooth non partito)", false)) {   // 0.7.1 (punto 1)
                poll();
                return;
            }
            try {
                Intent i = new Intent(Intent.ACTION_MAIN)
                        .setComponent(new android.content.ComponentName(com.mg4.launcher.apps.MgApps.MEDIA_PKG, com.mg4.launcher.apps.MgApps.MEDIA_CLS))
                        .putExtra("type", 2)   // MainActivity dell'app Media: type 2 = pagina Bluetooth
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Exception e) {
                Diag.error("media.bt.app", e.toString());
            }
            poll();
        }, 2000);
    }

    // ---- 0.4.2 (punti 4 e 11b): radio avviata davvero, con nuovi tentativi --------------------------------------

    /** Errori della radio che passano da soli dopo poco (servizio appena avviato). */
    static boolean retryable(Throwable e) {
        String m = String.valueOf(e) + " " + (e.getCause() == null ? "" : e.getCause().toString());
        return m.contains("NOT_INITIALIZED") || m.contains("non collegato") || e instanceof android.os.DeadObjectException;
    }

    private static final long[] RETRY_MS = {1000, 2000, 4000};

    /** Esegue un comando della radio; se risponde "non inizializzata"/"non collegato" riprova dopo 1, 2, 4 s. */
    private void radioRetry(String what, int attempt, RadioOp op) {
        try {
            op.run();
            if (attempt > 0) Diag.put("radio.tentativi", what + ": riuscito al tentativo " + (attempt + 1));
        } catch (Exception e) {
            if (retryable(e) && attempt < RETRY_MS.length) {
                Diag.put("radio.tentativi", what + ": " + e.getClass().getSimpleName() + " (" + e.getMessage() + ") → nuovo tentativo tra "
                        + (RETRY_MS[attempt] / 1000) + " s");
                bg.postDelayed(() -> radioRetry(what, attempt + 1, op), RETRY_MS[attempt]);
            } else {
                Diag.error("radio." + what, e.toString() + (attempt > 0 ? " (dopo " + (attempt + 1) + " tentativi)" : ""));
            }
        }
        poll();
    }

    private interface RadioOp {
        void run() throws Exception;
    }

    private int radioAttempt;

    /**
     * Avvia la sessione radio come la home originale (ModeManager.launchSourceLastMode): comando "cambia sorgente e
     * riproduci" (32773) al RadioService dell'app Radio, che riapre la banda salvata, prende il fuoco audio e risintonizza
     * l'ultima stazione. Se dopo 2,5 s non suona: play sulla sessione, poi nuovi tentativi (1, 2, 4 s).
     */
    /**
     * 0.4.4 (dalla SWI68 1.0.4, punto C1): all'accensione il sintonizzatore può non essere ancora pronto. Prima si
     * aspetta che il servizio radio sia collegato e la sua sessione pronta (fino a 20 s, controllo ogni secondo), poi si
     * avvia con nuovi controlli per circa 49 s (1+2+3+5+8+10+10+10). All'accensione l'app Radio non si apre mai.
     * Se nel frattempo l'utente sceglie un'altra sorgente la ripresa si ferma.
     */
    // 0.4.8 (punto 12, dalla SWI68 1.0.8): invece di 8 tentativi a tempo fisso, 2 tentativi vicini e poi si aspetta che
    // la radio sia pronta (sessione collegata con una stazione corrente), fino a 4 giri. Attesa iniziale fino a 60 s.
    private static final long[] RESUME_WAIT_MS = {2000, 3000};
    private static final long RADIO_READY_MAX_MS = 60_000;

    /**
     * 0.4.8: radio pronta = servizio collegato, sessione pronta e una stazione corrente.
     * 0.4.9 (porting SWI68 1.1.0 punto 8, radio NOT_INITIALIZED): conta solo una risposta del sintonizzatore arrivata DOPO
     * l'ultimo collegamento al servizio radio (stazione corrente da IRadioManager, oppure elenco / stazione DAB dal
     * callback). I metadati della sessione non bastano più: la sessione tiene l'ultima stazione anche con il
     * sintonizzatore non ancora aperto, e nei log "pronta dopo 0 s" era seguito da NOT_INITIALIZED.
     */
    private boolean radioReady() {
        return radio.binder() != null && radioMbs.ready() && radioReadyWhy() != null;
    }

    /** Da dove viene la prontezza (per il log), null se il sintonizzatore non ha ancora risposto dopo il collegamento. */
    private String radioReadyWhy() {
        if (radioCurrentAt > radioLinkedAt) return "stazione corrente dal sintonizzatore";
        if (dabEventAt > radioLinkedAt) return "stazione DAB dal servizio radio";
        // ripiego: se il sintonizzatore non risponde ma la sessione ha una stazione da 10 s dopo il collegamento, si prova
        // lo stesso (come fino alla 0.4.8), invece di aspettare i 60 s pieni
        MediaController c = radioMbs.controller;
        if (c != null && c.getMetadata() != null && SystemClock.uptimeMillis() - radioLinkedAt > 10_000)
            return "stazione nella sessione, sintonizzatore muto da 10 s";
        return null;
    }

    /** Ultima volta che il servizio radio ha dato la stazione corrente (0 = mai da questo avvio). */
    private volatile long radioCurrentAt = -100_000;
    /** 0.4.9: ultimo collegamento al servizio radio (callback registrati) e ultimo callback DAB con dati. */
    private volatile long radioLinkedAt = -50_000, dabEventAt = -100_000;
    private long radioStartAt, radioReadyWaited;
    private int radioTries;

    private void startRadio(String why) {
        markRadioByUser();
        chosen = SRC_RADIO;
        radioAttempt++;
        final int attempt = radioAttempt;
        radioStartAt = SystemClock.uptimeMillis();
        radioTries = 1;
        boolean power = why.contains("accensione");
        if (power) {
            radioRound = 0;
            waitRadioReady(why, attempt);
            return;
        }
        boolean sent = radioSourceCommand();
        Diag.put("media.radio.avvio", why + ": comando 32773 al servizio radio " + (sent ? "inviato" : "NON inviato"));
        radioStartCheck(why, attempt, 0, RETRY_MS);
    }

    private void waitRadioReady(String why, int attempt) {
        if (attempt != radioAttempt || chosen != SRC_RADIO) return;
        long waited = SystemClock.uptimeMillis() - radioStartAt;
        boolean ready = radioReady();
        if (bg == null) return;
        if (ready || waited >= RADIO_READY_MAX_MS) {
            radioReadyWaited = waited;
            Diag.put("radio.pronta", (ready ? "pronta (" + radioReadyWhy() + ")" : "non ancora pronta, provo lo stesso") + " dopo " + Math.round(waited / 1000.0)
                    + " s (servizio " + (radio.binder() != null ? "collegato" : "non collegato") + ", sessione " + radioMbs.stateName() + ")");
            // 0.7.1 (come SWI68 1.4.0, punto 6): radio GIÀ in onda (anche su un'altra stazione): nessun comando, niente cambio
            if (resuming && last.source == SRC_RADIO && radioMbs.isPlaying() && !stationId(last).isEmpty()) {
                Diag.put("media.ripresa", "radio già in onda su " + stationId(last) + ": nessun comando, nessun cambio di stazione");
                poll();
                return;
            }
            boolean sent = radioSourceCommand();
            Diag.put("media.radio.avvio", why + ": comando 32773 al servizio radio " + (sent ? "inviato" : "NON inviato"));
            radioStartCheck(why, attempt, 0, RESUME_WAIT_MS);
            return;
        }
        bg.postDelayed(() -> waitRadioReady(why, attempt), 1000);
    }

    private void radioStartCheck(String why, int attempt, int n, long[] waits) {
        bg.postDelayed(() -> {
            if (attempt != radioAttempt) return;
            boolean power = waits == RESUME_WAIT_MS;
            if (power && chosen != SRC_RADIO) {
                Diag.put("radio.tentativi", "avvio RADIO: annullato, l'utente ha scelto un'altra sorgente · tentativi " + radioTries);
                return;
            }
            long total = SystemClock.uptimeMillis() - radioStartAt;
            if (radioMbs.isPlaying()) {
                Diag.put("media.radio.avvio", why + ": radio in onda" + (n > 0 ? " (tentativo " + (n + 1) + ")" : ""));
                if (power) Diag.put("radio.tentativi", "avvio RADIO: riuscito · giro " + (radioRound + 1) + " · attesa servizio " + Math.round(radioReadyWaited / 1000.0)
                        + " s · tentativi " + radioTries + " · totale " + Math.round(total / 1000.0) + " s");
                poll();
                return;
            }
            long hold = MenuRapido.holdMs("nuovo tentativo di avvio della radio");   // 0.6.9 (punto 4C)
            if (hold > 0) {
                bg.postDelayed(() -> radioStartCheck(why, attempt, n, waits), hold);
                return;
            }
            MediaController.TransportControls tc = radioMbs.controls();
            if (tc != null) tc.play();
            else radioMbs.connect();
            radioTries++;
            if (n >= waits.length) {
                Diag.put("media.radio.avvio", why + ": la radio non è partita dopo " + (n + 1) + " tentativi (" + radioMbs.stateName() + ")");
                if (power) Diag.put("radio.tentativi", "avvio RADIO: non riuscito · giro " + (radioRound + 1) + " · attesa servizio "
                        + Math.round(radioReadyWaited / 1000.0) + " s · tentativi " + radioTries + " · totale " + Math.round(total / 1000.0) + " s");
                if (power && radioRound < RADIO_EXTRA_ROUNDS) {
                    // 0.4.6 (punto 5): un altro giro quando il servizio radio è pronto, o comunque dopo 60 s (al massimo 2)
                    radioRound++;
                    Diag.put("radio.tentativi", "avvio RADIO: nuovo giro " + (radioRound + 1) + " quando la radio è pronta (al massimo 60 s)");
                    waitRadioRound(why, attempt, SystemClock.uptimeMillis());
                    return;
                }
                poll();
                return;
            }
            if (n == 1 || power && n % 3 == 2) radioSourceCommand();   // ogni tanto si ripete anche il comando di sorgente
            Diag.put("media.radio.avvio", why + ": non ancora in onda (" + radioMbs.stateName() + ") → play e nuovo controllo tra "
                    + (waits[n] / 1000) + " s");
            radioStartCheck(why, attempt, n + 1, waits);
        }, n == 0 ? 2500 : waits[n - 1]);
    }

    private static final int RADIO_EXTRA_ROUNDS = 4;   // 0.4.8: fino a 4 giri, ognuno quando la radio è pronta
    private static final long RADIO_ROUND_MIN_MS = 5000, RADIO_ROUND_MAX_MS = 60_000;
    private int radioRound;

    /** 0.4.6 (punto 5): attesa tra due giri: si riparte appena la radio è pronta (dopo almeno 5 s), al massimo dopo 60 s. */
    private void waitRadioRound(String why, int attempt, long since) {
        if (bg == null || attempt != radioAttempt) return;
        if (chosen != SRC_RADIO) {
            Diag.put("radio.tentativi", "avvio RADIO: giro " + (radioRound + 1) + " annullato, l'utente ha scelto un'altra sorgente");
            return;
        }
        long waited = SystemClock.uptimeMillis() - since;
        boolean ready = radioReady();
        if (ready && waited >= RADIO_ROUND_MIN_MS || waited >= RADIO_ROUND_MAX_MS) {
            radioStartAt = SystemClock.uptimeMillis();
            radioReadyWaited = waited;
            radioTries = 1;
            boolean sent = radioSourceCommand();
            Diag.put("media.radio.avvio", why + ": giro " + (radioRound + 1) + ", comando 32773 " + (sent ? "inviato" : "NON inviato")
                    + " (radio " + (ready ? "pronta" : "non pronta") + " dopo " + Math.round(waited / 1000.0) + " s)");
            radioStartCheck(why, attempt, 0, RESUME_WAIT_MS);
            return;
        }
        bg.postDelayed(() -> waitRadioRound(why, attempt, since), 2000);
    }

    private boolean radioSourceCommand() {
        try {
            Intent i = new Intent().setComponent(new ComponentName(RADIO_PKG, "com.saicmotor.radio.service.RadioService")).setPackage(RADIO_PKG);
            i.putExtra("command", new com.saicmotor.common.CommandParcelable(com.saicmotor.common.CommandParcelable.SWITCH_SOURCE_PLAY,
                    0, "com.saicmotor.launcher"));
            return ctx.startService(i) != null;
        } catch (Exception e) {
            Diag.put("media.radio.avvio", "comando al servizio radio non riuscito: " + e.getClass().getSimpleName());
            return false;
        }
    }

    // ---- 0.4.2 (punto 11a): all'accensione si riprende l'ultima sorgente usata davvero -----------------------------

    private volatile boolean resuming;
    private int savedSrcLogged = -1;

    /**
     * 0.6.3 (come la SWI68 1.3.3, blocco 4): ripresa della sorgente all'accensione in corso. Si scrive anche in
     * Settings.Global "mg4_ripresa_sorgente" ("1" durante la ripresa, "0" alla fine e a ogni avvio del launcher), così
     * MG4 Radio e MG4 Voice non fanno verifiche o comandi automatici sulla radio mentre il launcher riprende la sorgente.
     */
    public static final String KEY_RESUMING = "mg4_ripresa_sorgente";

    /** 0.7.1 (punto 6): fine dell'ultima ripresa (uptime), per non contare come «ritorno nella home» i 10 s dopo. */
    private volatile long resumeEndAt = -1;

    private void setResuming(boolean on) {
        if (resuming && !on) resumeEndAt = SystemClock.uptimeMillis();
        resuming = on;
        try {
            String v = on ? "1" : "0";
            if (!v.equals(android.provider.Settings.Global.getString(ctx.getContentResolver(), KEY_RESUMING)))
                android.provider.Settings.Global.putString(ctx.getContentResolver(), KEY_RESUMING, v);
        } catch (Throwable ignored) {
        }
    }

    private void rememberSource(int active, int deviceType) {
        if (active == 0 || active == SRC_APP) return;   // 0.4.8: l'app che suona non si riprende all'accensione (la apre l'utente)
        int saved = sp.getInt("media.ultimaSorgente", 0);
        if (saved != active) sp.edit().putInt("media.ultimaSorgente", active).apply();
        if (savedSrcLogged != active) {
            savedSrcLogged = active;
            Diag.putQuiet("media.sorgenteSalvata", sourceName(active));
        }
    }

    // ---- 0.4.6 (punto 0b, dalla SWI68 1.0.6 issue #43): ripresa a OGNI accensione, qualunque strada prenda l'avvio --
    private static volatile MediaClient instanceNow;
    private static volatile String systemPowerOn;
    private static final Handler MAIN = new Handler(android.os.Looper.getMainLooper());
    private static final long SYSTEM_WAIT_MS = 4 * 60_000L;
    private volatile String pendingPowerOn;
    /** Prima valeva 0: con Android partito da meno di 30 s la prima accensione sembrava "doppia" e veniva scartata. */
    private volatile long lastPowerOn = Long.MIN_VALUE / 2;
    private volatile String lastPowerOnWhy = "";

    /**
     * Accensione vista dal sistema (servizio di accessibilità o avvio di Android), anche se la schermata del launcher
     * non è ancora stata creata: la ripresa parte appena i servizi media sono avviati. Se in 4 minuti non partono,
     * media.avvio lo scrive comunque ("non eseguita").
     */
    public static void powerOnFromSystem(String why) {
        MediaClient m = instanceNow;
        if (m != null && m.bg != null && m.started) {
            m.resumeLastSource(why);
            return;
        }
        if (systemPowerOn != null) return;
        systemPowerOn = why;
        MAIN.postDelayed(() -> {
            String w = systemPowerOn;
            if (w == null) return;
            systemPowerOn = null;
            Diag.put("media.avvio", "ripresa non eseguita: servizi media del launcher non partiti entro 4 min (" + w + ") · " + clock());
        }, SYSTEM_WAIT_MS);
    }

    private static String takeSystemPowerOn() {
        String w = systemPowerOn;
        systemPowerOn = null;
        return w;
    }

    /** Accensione in cui la ripresa non si fa: media.avvio lo dice lo stesso, con il motivo. */
    public static void powerOnSkipped(String why) {
        if (systemPowerOn != null) return;   // c'è un'accensione del sistema in attesa: la ripresa partirà da lì
        MediaClient m = instanceNow;
        if (m != null && SystemClock.uptimeMillis() - m.lastPowerOn < 5 * 60_000L) return;
        Diag.put("media.avvio", "ripresa non eseguita: " + why + " · " + clock());
    }

    private static String clock() {
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date());
    }

    /**
     * Da chiamare all'avvio del launcher e al risveglio dell'auto: dopo qualche secondo, se non suona già niente
     * (il sistema non ha ripreso da solo una sorgente), riprende l'ultima usata; se non è disponibile, la radio.
     */
    public void resumeLastSource(String why) {
        long now = SystemClock.uptimeMillis();
        if (now - lastPowerOn < 30_000) {
            Diag.putQuiet("media.avvioDoppio", "\"" + why + "\" ignorata: ripresa già avviata " + (now - lastPowerOn) / 1000 + " s fa (" + lastPowerOnWhy + ")");
            return;
        }
        lastPowerOn = now;
        lastPowerOnWhy = why;
        if (bg == null || !started) {
            pendingPowerOn = why;   // i servizi partono dopo il primo disegno: la ripresa riparte da start()
            lastPowerOn = Long.MIN_VALUE / 2;
            return;
        }
        // 0.5.0 (porting SWI68 1.2.0, issue SWI68 #55 e SWI69 #7/#8): si segna l'accensione; la ripresa parte solo se
        // l'auto è davvero accesa, una volta per viaggio (powerWatch)
        bg.post(() -> wakeWhy = why);
        bg.removeCallbacks(powerWatch);
        bg.postDelayed(powerWatch, 8000);
    }

    // ---- 0.5.0 (issue SWI68 #55, SWI69 #7/#8, SWI68 #43): ripresa solo ad auto accesa, una volta per viaggio ----------

    private volatile VehicleClient vehicle;
    /** Accensione vista (avvio di Android, del launcher, risveglio dello schermo) in attesa dell'auto accesa. Solo su bg. */
    private String wakeWhy;
    /**
     * Stato del viaggio: -1 non ancora letto, 0 auto spenta, 1 auto accesa. 0.5.0 (SWI69 #7/#8): statico, cioè del
     * processo e non della schermata: se la home si ricrea (tasto Home, tema, aggiornamento della home) il nuovo
     * MediaClient sa che il viaggio è già in corso e non riprende la sorgente una seconda volta.
     */
    private static volatile int tripState = -1;
    private static volatile int tripNo, tripResumes;
    private static volatile boolean offLogged;
    /** Sorgente avviata dal launcher in questo viaggio (0 = nessuna): allo spegnimento dell'auto si ferma. */
    private volatile int launcherStartedSrc;
    /** Per il Controllo funzioni: riprese nel viaggio in corso (più di 1 = errore) e ultima riga. */
    private static volatile int tripResumesNow;
    private static volatile String tripLast = "";
    private static final String K_TRIP = "viaggioNumero", K_RESUME_AUDIO = "riprendiAudio";
    private static final long POWER_EVERY_MS = 10_000;

    public void setVehicle(VehicleClient v) {
        vehicle = v;
    }

    /** Per il Controllo funzioni: riprese nel viaggio in corso. */
    public static int tripResumes() {
        return tripResumesNow;
    }

    public static String tripLast() {
        return tripLast;
    }

    private void tripLog(String key, String line) {
        tripLast = line;
        Diag.put(key, line + " · " + clock());
    }

    /**
     * Ogni 10 s, sul thread bg (anche con il launcher dietro): legge se l'auto è accesa e segue il viaggio.
     * spenta → accesa = nuovo viaggio (la ripresa può partire una volta); accesa → spenta = fine del viaggio (quello che
     * ha avviato il launcher si ferma). Alla prima lettura dopo l'avvio del processo, "accesa" conta come inizio del
     * viaggio solo se c'è un'accensione segnata (wakeWhy): un riavvio del launcher a metà viaggio non riprende niente.
     */
    private final Runnable powerWatch = new Runnable() {
        @Override
        public void run() {
            try {
                watchPower();
            } catch (Throwable e) {
                Diag.error("media.ripresa", e.getClass().getSimpleName());
            }
            if (bg != null && started && instanceNow == MediaClient.this) bg.postDelayed(this, POWER_EVERY_MS);
        }
    };

    /**
     * 1.0.2 aggiunta K (issue MG4 Radio #1): la sorgente era IN PAUSA allo spegnimento? Si salva solo uno stato stabile
     * (due controlli uguali a 10 s, auto accesa e nessuna ripresa in corso): lo spegnimento ferma l'audio da sé e non
     * deve sembrare una pausa dell'utente. All'accensione, se era in pausa, la sorgente si prepara senza suono.
     */
    private static final String K_PAUSED = "media.inPausaSpegnimento";
    private int pauseSample = -1;

    private void samplePause() {
        if (resuming) return;
        int playing = radioMbs.isPlaying() || bt.isPlaying() || usb.isPlaying() || usb2.isPlaying() || online.isPlaying()
                || remote.isPlaying() ? 1 : 0;
        if (playing == pauseSample) {
            boolean paused = playing == 0;
            if (sp.getBoolean(K_PAUSED, false) != paused) sp.edit().putBoolean(K_PAUSED, paused).apply();
        }
        pauseSample = playing;
    }

    private void watchPower() {
        VehicleClient v = vehicle;
        int on = v == null ? -1 : v.carOnNow();
        if (on < 0) return;   // servizi non pronti: si riprova al giro dopo
        if (on == 1 && tripState == 1) samplePause();   // 1.0.2 aggiunta K
        if (on == 1 && tripState == 1 && wakeWhy != null) {
            // 0.5.0 (issue SWI69 #7/#8): "accensione" vista a viaggio già in corso (home ricreata, schermo riacceso):
            // niente ripresa, solo una riga
            tripLog("media.ripresa", "viaggio " + tripNo + " in corso · " + wakeWhy + " · saltata: ripresa già fatta in questo viaggio");
            wakeWhy = null;
            return;
        }
        if (on == 1 && tripState != 1) {
            boolean fresh = tripState == 0 || wakeWhy != null;
            tripState = 1;
            offLogged = false;
            if (fresh) {
                tripNo = sp.getInt(K_TRIP, 0) + 1;
                sp.edit().putInt(K_TRIP, tripNo).apply();
                notifyTrip(tripNo, true);
                tripResumes = 0;
                tripResumesNow = 0;
                String why = wakeWhy != null ? wakeWhy : "auto riaccesa";
                wakeWhy = null;
                if (!sp.getBoolean(K_RESUME_AUDIO, true)) {
                    tripLog("media.ripresa", "viaggio " + tripNo + " · auto accesa (" + VehicleClient.powerText() + ") · " + why
                            + " · saltata: \"Riprendi l'audio all'accensione\" spento");
                    Diag.put("media.avvio", "auto accesa (" + VehicleClient.powerText() + ") · niente avviato: opzione spenta · " + clock());
                    return;
                }
                tripLog("media.ripresa", "viaggio " + tripNo + " · auto accesa (" + VehicleClient.powerText() + ") · " + why + " · ripresa");
                tripResumes++;
                tripResumesNow = tripResumes;
                resumeAfterPowerOn(why);
            } else {
                // primo controllo dopo un riavvio del launcher a metà viaggio: niente ripresa
                tripNo = sp.getInt(K_TRIP, 0);
                notifyTrip(tripNo, false);
                tripLog("media.ripresa", "viaggio " + tripNo + " in corso (launcher riavviato) · saltata: ripresa già fatta all'accensione");
            }
        } else if (on == 0 && tripState != 0) {
            boolean wasOn = tripState == 1;
            tripState = 0;
            if (wakeWhy != null && !offLogged) {
                // accensione dell'infotainment con l'auto spenta (risveglio notturno, ricarica): non si avvia niente
                offLogged = true;
                Diag.put("media.avvio", "auto spenta (" + VehicleClient.powerText() + ") · niente avviato · " + wakeWhy + " · " + clock());
                BootLog.mark(ctx, "ripresa", "auto spenta: niente avviato");
            }
            if (wasOn) stopLauncherAudio();
        }
    }

    /** Chi vuole sapere dell'accensione (profili di guida). fresh = viaggio nuovo, false = già in corso. */
    public interface TripHook {
        void trip(int tripNo, boolean fresh);
    }

    private static volatile TripHook tripHook;

    public static void setTripHook(TripHook h) {
        tripHook = h;
    }

    private static void notifyTrip(int no, boolean fresh) {
        TripHook h = tripHook;
        if (h == null) return;
        try {
            h.trip(no, fresh);
        } catch (Throwable e) {
            Diag.error("profilo.viaggio", e.getClass().getSimpleName());
        }
    }

    /** Fine del viaggio: se suona ancora la sorgente avviata dal launcher, la si ferma (pausa sulla sua sessione). */
    private void stopLauncherAudio() {
        int src = launcherStartedSrc;
        launcherStartedSrc = 0;
        if (src == 0) {
            tripLog("media.ripresa", "viaggio " + tripNo + " finito (auto spenta) · niente da fermare");
            return;
        }
        Browser b = src == SRC_RADIO ? radioMbs : musicBrowser(src);
        boolean playing = src == SRC_CARPLAY || src == SRC_AAUTO ? remote.isPlaying() : b != null && b.isPlaying();
        if (!playing) {
            tripLog("media.ripresa", "viaggio " + tripNo + " finito (auto spenta) · " + sourceName(src) + " già ferma");
            return;
        }
        String res = "fermata";
        try {
            if (src == SRC_CARPLAY || src == SRC_AAUTO) remotePlay(false);
            else {
                MediaController.TransportControls tc = b.controls();
                if (tc == null) res = "non fermata (sessione non collegata)";
                else tc.pause();
            }
        } catch (Exception e) {
            res = "non fermata: " + e.getClass().getSimpleName();
        }
        tripLog("media.ripresa", "viaggio " + tripNo + " finito (auto spenta) · " + sourceName(src) + " avviata dal launcher " + res);
    }

    /** Ripresa della sorgente salvata, una volta per viaggio (da watchPower, sul thread bg). */
    private void resumeAfterPowerOn(String why) {
        // 0.6.9 (punto 4C): con il pannello rapido della SystemUI appena aperto il cambio di audio lo richiuderebbe: si aspetta
        long hold = MenuRapido.holdMs("ripresa dell'audio all'accensione");
        if (hold > 0) {
            bg.postDelayed(() -> resumeAfterPowerOn(why), hold);
            return;
        }
        {
            int saved = sp.getInt("media.ultimaSorgente", SRC_RADIO);
            State st = last;
            boolean anyPlaying = radioMbs.isPlaying() || bt.isPlaying() || usb.isPlaying() || usb2.isPlaying() || online.isPlaying()
                    || (remote.isPlaying() && st.deviceType != 0);
            boolean wasPaused = sp.getBoolean(K_PAUSED, false);   // 1.0.2 aggiunta K
            String avvio = "auto accesa (" + VehicleClient.powerText() + ") · viaggio " + tripNo + " · salvata " + sourceName(saved)
                    + " · " + why + " · " + clock() + " · in pausa allo spegnimento: " + (wasPaused ? "sì" : "no");
            if (anyPlaying) {
                Diag.put("media.avvio", avvio + " · non serve: suona già " + sourceName(prevActive) + " · tentativi 0");
                BootLog.mark(ctx, "ripresa", "già in riproduzione");
                return;
            }
            // 0.5.0 (issue SWI69 #7/#8): con CarPlay/Android Auto già collegato non si accende mai la radio (o USB, online)
            // sopra il telefono: la sorgente la decide il telefono
            if (st.deviceType != 0 && saved != SRC_CARPLAY && saved != SRC_AAUTO && saved != SRC_BT) {
                Diag.put("media.avvio", avvio + " · ripresa saltata: " + (st.deviceType == DEV_AAUTO ? "Android Auto" : "CarPlay")
                        + " già collegato");
                BootLog.mark(ctx, "ripresa", "saltata: telefono già collegato");
                return;
            }
            // 1.0.2 aggiunta K: in pausa allo spegnimento = sorgente pronta (scelta nel launcher), nessun suono
            if (wasPaused) {
                chosen = saved;
                Diag.put("media.avvio", avvio + " · " + sourceName(saved) + " pronta, nessun suono");
                Diag.put("verifica.media", "✓ ripresa all'accensione · in pausa allo spegnimento: sì · " + sourceName(saved) + " preparata senza audio");
                BootLog.mark(ctx, "ripresa", "in pausa allo spegnimento: niente audio");
                pauseSample = 0;
                return;
            }
            Diag.put("verifica.media", "✓ ripresa all'accensione · in pausa allo spegnimento: no · ripresa " + sourceName(saved));
            BootLog.mark(ctx, "ripresa", sourceName(saved));
            setResuming(true);
            bg.postDelayed(() -> setResuming(false), 20_000);
            int target = saved;
            String note = "";
            if (target == SRC_BT) {
                // 0.4.3 (punto 4): all'accensione il telefono si ricollega dopo qualche secondo: si aspetta A2DP/AVRCP
                // (avviso del Bluetooth + controllo ogni secondo, al massimo 30 s), poi si dà il play
                Diag.put("media.avvio", avvio + " · ripresa BLUETOOTH: aspetto il collegamento del telefono");
                chosen = SRC_BT;
                launcherStartedSrc = SRC_BT;
                btWaitConnected(avvio);
                return;
            } else if ((target == SRC_CARPLAY || target == SRC_AAUTO) && st.deviceType == 0) {
                // 0.4.8 (punto 12, issue SWI68 #43): all'accensione il telefono non è ancora collegato. Si aspetta fino a
                // 90 s SENZA accendere la radio; la radio parte solo se il telefono non arriva.
                Diag.put("media.avvio", avvio + " · aspetto " + sourceName(target) + " (telefono non ancora collegato), radio spenta");
                chosen = target;
                waitPhone(avvio, target, SystemClock.uptimeMillis(), ++phoneWaitGen);
                return;
            } else if (target == SRC_ONLINE && !(online.ready() && onlineAvailable())) {
                target = SRC_RADIO;
                note = " (musica online non disponibile)";
            }
            Diag.put("media.avvio", avvio + " · ripresa " + sourceName(target) + note);
            chosen = target;
            launcherStartedSrc = target;
            try {
                switch (target) {
                    case SRC_BT:
                        startBt("accensione");
                        break;
                    case SRC_USB: {
                        Intent i = new Intent().setComponent(new ComponentName(MEDIA_PKG, "com.saicmotor.media.service.MediaService")).setPackage(MEDIA_PKG);
                        i.putExtra("command", new com.saicmotor.common.CommandParcelable(com.saicmotor.common.CommandParcelable.SWITCH_SOURCE_PLAY, 0, "com.saicmotor.launcher"));
                        boolean ok = ctx.startService(i) != null;
                        bg.postDelayed(() -> {
                            if (!usb.isPlaying()) {
                                MediaController.TransportControls tc = usb.controls();
                                if (tc != null) tc.play();
                            }
                            Diag.put("media.avvio", avvio + " · ripresa USB · " + (usb.isPlaying() ? "riuscita" : "in attesa (" + usb.stateName() + ")"));
                        }, 2500);
                        if (!ok) Diag.put("media.avvio", avvio + " · USB: servizio Media non trovato");
                        break;
                    }
                    case SRC_ONLINE: {
                        MediaController.TransportControls tc = online.controls();
                        if (tc != null) tc.play();
                        break;
                    }
                    case SRC_USB2: {
                        MediaController.TransportControls tc = usb2.controls();
                        if (tc != null) tc.play();
                        Diag.put("media.avvio", avvio + " · ripresa USB 2 · " + (tc == null ? "sessione non collegata" : "play inviato"));
                        break;
                    }
                    case SRC_CARPLAY:
                    case SRC_AAUTO:
                        remotePlay(true);
                        break;
                    default:
                        startRadio("accensione");
                        break;
                }
            } catch (Exception e) {
                Diag.error("media.avvio", e.toString());
            }
            poll();
        }
    }

    // ---- 0.4.8 (punto 12): CarPlay/Android Auto all'accensione, si aspetta il telefono fino a 90 s ---------------
    private static final long PHONE_WAIT_MS = 90_000, PHONE_LATE_MS = 5 * 60_000L;
    /** Cambia quando l'utente sceglie una sorgente: l'attesa del telefono si ferma. */
    private volatile int phoneWaitGen;
    /** Radio partita perché il telefono (AA/CarPlay) non era arrivato: se arriva dopo, la radio si ferma (0 = no). */
    private volatile long radioInsteadOfPhoneAt;

    private void waitPhone(String head, int saved, long since, int gen) {
        if (bg == null || !started) return;
        long waited = SystemClock.uptimeMillis() - since;
        if (gen != phoneWaitGen) {
            Diag.put("media.avvio", head + " · attesa di " + sourceName(saved) + " annullata: l'utente ha scelto un'altra sorgente · attesa "
                    + waited / 1000 + " s");
            return;
        }
        if (last.deviceType != 0) {
            try {
                remotePlay(true);
                launcherStartedSrc = saved;   // 0.5.0: avviata dal launcher in questo viaggio
                Diag.put("media.avvio", head + " · ripresa " + sourceName(saved) + " · telefono arrivato dopo " + waited / 1000 + " s");
            } catch (Exception e) {
                Diag.put("media.avvio", head + " · telefono arrivato ma comando non riuscito (" + e.getClass().getSimpleName() + "): radio");
                chosen = SRC_RADIO;
                startRadio("telefono arrivato, comando non riuscito");
            }
            return;
        }
        if (waited >= PHONE_WAIT_MS) {
            radioInsteadOfPhoneAt = SystemClock.uptimeMillis();
            Diag.put("media.avvio", head + " · ripresa RADIO: scaduti i 90 s senza telefono");
            chosen = SRC_RADIO;
            launcherStartedSrc = SRC_RADIO;   // 0.5.0: si ferma se l'auto si spegne mentre suona
            setResuming(true);
            bg.postDelayed(() -> setResuming(false), 20_000);
            startRadio("telefono non arrivato in 90 s");
            return;
        }
        bg.postDelayed(() -> waitPhone(head, saved, since, gen), 2000);
    }

    /** 0.4.8 (punto 12): AA/CarPlay arrivato dopo che la radio è partita al suo posto → la radio si ferma. */
    private void phoneArrivedLate(State s) {
        long at = radioInsteadOfPhoneAt;
        if (at == 0 || s.deviceType == 0) return;
        radioInsteadOfPhoneAt = 0;
        long late = SystemClock.uptimeMillis() - at;
        if (late > PHONE_LATE_MS || chosen != SRC_RADIO) return;   // troppo tardi o l'utente ha già scelto altro
        try {
            MediaController.TransportControls tc = radioMbs.controls();
            if (tc != null && radioMbs.isPlaying()) tc.pause();
            remotePlay(true);
            chosen = s.deviceType == DEV_AAUTO ? SRC_AAUTO : SRC_CARPLAY;
            Diag.put("media.avvio", "radio fermata perché " + (s.deviceType == DEV_AAUTO ? "Android Auto" : "CarPlay")
                    + " è arrivato dopo (" + late / 1000 + " s dopo la radio) · " + clock());
        } catch (Exception e) {
            Diag.error("media.avvio", "radio da fermare: " + e.getClass().getSimpleName());
        }
    }

    // ---- 0.4.3 (punto 4): Bluetooth all'accensione, si aspetta il collegamento prima del play ------------------
    private static final long BT_WAIT_MAX_MS = 30_000, BT_WAIT_STEP_MS = 1000, BT_AVRCP_GRACE_MS = 3000;
    /** Profili Bluetooth lato auto (costanti nascoste di BluetoothProfile): A2DP sink 11, AVRCP controller 12. */
    private static final int PROFILE_A2DP_SINK = 11, PROFILE_AVRCP_CTRL = 12;
    private int btWaitGen;
    private volatile long btWaitSince;
    private long btWaitA2dpAt;
    private String btWaitWhy = "";
    private android.content.BroadcastReceiver btWaitReceiver;

    private void btWaitConnected(String why) {
        btWaitGen++;
        btWaitSince = SystemClock.uptimeMillis();
        btWaitA2dpAt = -1;
        btWaitWhy = why;
        final int gen = btWaitGen;
        try {
            if (btWaitReceiver == null) {
                btWaitReceiver = new android.content.BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent i) {
                        post(() -> btWaitStep(btWaitGen, "avviso " + i.getAction().replaceAll(".*\\.(a2dp-sink|avrcp-controller).*", "$1")));
                    }
                };
                android.content.IntentFilter f = new android.content.IntentFilter("android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED");
                f.addAction("android.bluetooth.avrcp-controller.profile.action.CONNECTION_STATE_CHANGED");
                ctx.registerReceiver(btWaitReceiver, f);
            }
        } catch (Throwable e) {
            btWaitReceiver = null;
        }
        btWaitStep(gen, "controllo");
    }

    private void btWaitStep(int gen, String trigger) {
        if (gen != btWaitGen || btWaitSince == 0) return;
        long now = SystemClock.uptimeMillis();
        int a2dp = profileState(PROFILE_A2DP_SINK), avrcp = profileState(PROFILE_AVRCP_CTRL);
        boolean a2dpOk = a2dp == 2;
        if (a2dpOk && btWaitA2dpAt < 0) btWaitA2dpAt = now;
        boolean avrcpOk = avrcp == 2 || avrcp < 0 || btWaitA2dpAt >= 0 && now - btWaitA2dpAt >= BT_AVRCP_GRACE_MS;
        long waited = now - btWaitSince;
        String states = "A2DP " + profileTxt(a2dp) + " · AVRCP " + profileTxt(avrcp);
        if (a2dpOk && avrcpOk) {
            btWaitDone();
            Diag.put("media.bt.attesa", "aspettato " + Math.round(waited / 1000.0) + " s · collegato (" + trigger + ") · " + states);
            setResuming(true);
            bg.postDelayed(() -> setResuming(false), 20_000);
            startBt("accensione, dopo " + Math.round(waited / 1000.0) + " s di attesa");
            return;
        }
        if (waited >= BT_WAIT_MAX_MS) {
            btWaitDone();
            Diag.put("media.bt.attesa", "aspettato " + (BT_WAIT_MAX_MS / 1000) + " s · telefono non collegato: passo alla radio · " + states);
            Diag.put("media.avvio", btWaitWhy + " · ripresa RADIO (telefono Bluetooth non collegato dopo 30 s)");
            chosen = SRC_RADIO;
            startRadio("Bluetooth non collegato all'accensione");
            return;
        }
        bg.removeCallbacks(btWaitTick);
        bg.postDelayed(btWaitTick, BT_WAIT_STEP_MS);
    }

    private final Runnable btWaitTick = () -> btWaitStep(btWaitGen, "controllo");

    private void btWaitDone() {
        btWaitSince = 0;
        bg.removeCallbacks(btWaitTick);
        if (btWaitReceiver != null) {
            try {
                ctx.unregisterReceiver(btWaitReceiver);
            } catch (Throwable ignored) {
            }
            btWaitReceiver = null;
        }
    }

    /** Stato di un profilo Bluetooth: 2 collegato, 0 scollegato, -1 non leggibile. */
    private static int profileState(int profile) {
        try {
            android.bluetooth.BluetoothAdapter ad = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (ad == null) return -1;
            if (!ad.isEnabled()) return 0;
            return ad.getProfileConnectionState(profile);
        } catch (Throwable e) {
            return -1;
        }
    }

    private static String profileTxt(int st) {
        switch (st) {
            case 2: return "collegato";
            case 1: return "in collegamento";
            case 0: return "scollegato";
            case 3: return "in scollegamento";
            default: return "non leggibile";
        }
    }

    // ---- 0.4.3 (punto 5): seconda porta USB e tasti al volante -------------------------------------------------

    /** true quando sono collegate tutte e due le porte (le etichette diventano "USB 1" e "USB 2"). */
    public static volatile boolean usbBoth;
    private String usbLog = "";

    /** L'app Media scrive in Settings.System "usb2AvailableStatus" = 1 quando sulla seconda porta c'è musica. */
    private boolean usb2Available() {
        try {
            return android.provider.Settings.System.getInt(ctx.getContentResolver(), "usb2AvailableStatus", 0) == 1;
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * 1.0.2 aggiunta F: «Levetta: solo stazioni preferite» (spenta di serie). Con la radio e almeno una preferita, la
     * levetta passa alla preferita successiva/precedente (FavCycle), FM e DAB. La stazione di partenza è quella in onda
     * al momento della pressione; si sintonizza dopo 0,6 s, così se il servizio radio ha già cambiato stazione da solo
     * (codici 87/88) si finisce comunque sulla preferita giusta. Spenta o senza preferite: come prima.
     */
    private String favLine = "";
    /** 1.0.5 (punto 1): ultimo passaggio tra le preferite, solo numeri («2 → 3 di 5»), per verifica.levetta. */
    private String favHop = "";

    public boolean favoritesOnly() {
        return sp.getBoolean("levettaPreferite", false);
    }

    private boolean wheelFavorite(int code, boolean fwd) {
        State st0 = last;
        List<Station> fav = favorites;
        // chiamata solo quando il salto lo fa il launcher (LeverRoute: l'auto non ha cambiato stazione entro 500 ms):
        // mai una «correzione» dopo un salto già fatto dall'auto
        if (!favoritesOnly() || st0.source != SRC_RADIO || fav.isEmpty()) return false;
        boolean dab0 = st0.radioBand == BAND_DAB;
        int cur = -1;
        for (int i = 0; i < fav.size(); i++) {
            Station f = fav.get(i);
            if (FavCycle.same(dab0, st0.radioKhz, st0.radioSid, st0.title, f.band == BAND_DAB, f.khz, f.sid, f.name)) { cur = i; break; }
        }
        int to = FavCycle.next(fav.size(), cur, fwd);
        Station target = fav.get(to);
        tune(target);
        favLine = "✓";
        favHop = (cur < 0 ? "fuori elenco" : String.valueOf(cur + 1)) + " → " + (to + 1) + " di " + fav.size();
        Diag.put("verifica.levettaPreferite", "✓ opzione accesa · preferite " + fav.size() + " · ultimo passaggio "
                + (fwd ? "avanti" : "indietro") + " (codice " + code + "): " + (cur < 0 ? "stazione non tra le preferite" : "preferita " + (cur + 1))
                + " → preferita " + (to + 1) + " (" + (target.name.isEmpty() ? target.label() : target.name) + ")");
        Diag.put("tasti.volante", (fwd ? "avanti" : "indietro") + " (codice " + code + "): eseguito dal launcher, preferita " + (to + 1));
        return true;
    }

    /**
     * 1.0.2 (regia, punti E ed F): chi esegue i tasti della levetta su questa auto. Sulla SWI69 arrivano al launcher come
     * broadcast; avanti/indietro (299/300) e play/pausa (301) li esegue la home MG quando è in vita (SwcManager), 87/88 il
     * sistema. Il launcher li esegue solo se la home MG non c'è e il codice non è di Android: solo allora «tasti al launcher».
     */
    public static boolean wheelToLauncher(Context c) {
        // 1.0.3 (punto 1): la levetta la esegue il launcher ogni volta che l'auto non lo fa entro 500 ms (LeverRoute):
        // l'opzione delle preferite vale sempre con la radio, anche con la home MG in vita
        return true;
    }

    /**
     * 1.0.3 (punto 1, regola comune LeverRoute): levetta destra. Al rilascio del tasto si ricorda sorgente e stato, si
     * guarda ogni 100 ms per {@link LeverRoute#WAIT_MS}: se l'auto (home MG, servizio radio, sistema) ha già cambiato
     * stazione/brano o stato, il launcher non fa niente; altrimenti esegue il comando sulla sorgente in onda (radio:
     * come i tasti della home, oppure MG4 Radio col collegamento attivo; USB, USB 2, Bluetooth, app: la sessione media).
     * Mai durante una chiamata, in R, con Android Auto / CarPlay. La pressione lunga fa un solo salto (si agisce solo al
     * rilascio). Prima (1.0.2) avanti/indietro li lasciava alla home MG quando era in vita, ma non sempre li eseguiva.
     */
    private volatile int leverLastKind = LeverRoute.NONE;
    private volatile long leverLastAt = -1;
    private volatile String leverLine = "";
    private volatile int leverMissed;
    /** 1.0.4 (punto 1): 297/298 (rotella del volume) visti e ignorati in questo avvio. */
    private volatile int leverVolume;

    public static volatile String leverRouteText = "";

    private final WheelKeys.Listener wheel = (code, down, lp) -> {
        if (down || lp) return;   // solo al rilascio: una pressione lunga è un solo salto
        if (!StartGuard.unlocked(MediaClient.this.ctx)) return;   // 1.0.3: le scelte della levetta sono nelle preferenze
        if (LeverRoute.isVolume(code)) {   // 1.0.4 (punto 1): rotella del volume, il launcher non fa niente
            leverVolume++;
            return;
        }
        int[] learned = WheelKeys.learnedCodes();
        int kind = LeverRoute.kind(code, learned[0], learned[1]);
        if (kind == LeverRoute.NONE) return;
        Handler h = bg;
        if (h == null) return;
        long at = SystemClock.uptimeMillis();
        String what = LeverRoute.name(kind) + " (codice " + code + ")";
        if (LeverRoute.samePress(kind, at, leverLastKind, leverLastAt)) {
            leverRoute(code, what, "stessa pressione di un altro codice dello stesso tasto: niente doppio comando");
            return;
        }
        leverLastKind = kind;
        leverLastAt = at;
        State st0 = last;
        boolean usb2Now = MediaClient.this.usb2.isPlaying();
        int src0 = usb2Now ? SRC_USB2 : st0.source;
        boolean linked = src0 == SRC_RADIO && RadioLink.active();
        int target = LeverRoute.target(AaConnect.inCall(MediaClient.this.ctx), RetroNet.reverseNow(), src0, linked, src0 != 0);
        if (LeverRoute.ignored(target)) {
            leverRoute(code, what, LeverRoute.text(target, null, -1));
            return;
        }
        String key0 = leverKey(src0);
        boolean play0 = leverPlaying(src0);
        leverWatch(h, code, kind, what, target, src0, key0, play0, at, 100);
    };

    private void leverWatch(Handler h, int code, int kind, String what, int target, int src0, String key0, boolean play0, long at, long step) {
        h.postDelayed(() -> {
            long ms = SystemClock.uptimeMillis() - at;
            int srcNow = usb2.isPlaying() ? SRC_USB2 : last.source;
            // sorgente cambiata durante l'attesa = l'ha fatto l'auto: il launcher non tocca niente
            if (srcNow != src0 || LeverRoute.carDid(key0, play0, leverKey(src0), leverPlaying(src0))) {
                leverRoute(code, what, LeverRoute.text(target, null, ms));
                return;
            }
            if (ms + 1 < LeverRoute.WAIT_MS) {
                leverWatch(h, code, kind, what, target, src0, key0, play0, at, step);
                return;
            }
            leverRun(code, kind, what, target, src0);
        }, step);
    }

    /** Esegue il tasto sulla sorgente in onda e poi controlla che qualcosa sia cambiato (verifica.levetta). */
    private void leverRun(int code, int kind, String what, int target, int src) {
        String key0 = leverKey(src);
        boolean play0 = leverPlaying(src);
        String session = "";
        favHop = "";
        if (target == LeverRoute.T_MG4RADIO) {
            String cmd = LeverRoute.mg4RadioCmd(kind, last.playing);
            if (kind != LeverRoute.PLAY && favoritesOnly()) cmd = kind == LeverRoute.NEXT ? "preferita_succ" : "preferita_prec";
            if (!RadioLink.command(ctx, cmd)) target = LeverRoute.T_RADIO;   // contratto non risponde: fa il launcher
        }
        if (target == LeverRoute.T_RADIO) {
            if (kind == LeverRoute.PLAY) playPause();
            else if (!wheelFavorite(code, kind == LeverRoute.NEXT)) skip(kind == LeverRoute.NEXT);
        } else if (target == LeverRoute.T_SESSION) {
            if (src == SRC_USB2) {
                MediaController.TransportControls tc = usb2.controls();
                session = "USB 2";
                if (tc != null) {
                    if (kind == LeverRoute.NEXT) tc.skipToNext();
                    else if (kind == LeverRoute.PREV) tc.skipToPrevious();
                    else if (usb2.isPlaying()) tc.pause();
                    else tc.play();
                }
            } else {
                session = src == SRC_APP ? last.appPkg : sourceName(src);
                if (kind == LeverRoute.PLAY) playPause();
                else skip(kind == LeverRoute.NEXT);
            }
        }
        String route = LeverRoute.text(target, session, -1)
                + (target == LeverRoute.T_RADIO && !favHop.isEmpty() ? " (preferite) " + favHop : "");
        leverRoute(code, what, route);
        Handler h = bg;
        if (h == null) return;
        leverVerify(h, code, what, route, target, src, key0, play0, SystemClock.uptimeMillis());
    }

    /** verifica.levetta: ✓ appena si vede il cambio; ✗ dopo LeverRoute.verifyMs (1.0.5: radio 4 s, il DAB può essere lento). */
    private void leverVerify(Handler h, int code, String what, String route, int tg, int src, String key0, boolean play0, long from) {
        h.postDelayed(() -> {
            boolean ok = LeverRoute.carDid(key0, play0, leverKey(src), leverPlaying(src));
            long ms = SystemClock.uptimeMillis() - from;
            if (!ok && ms + 1 < LeverRoute.verifyMs(tg)) {
                leverVerify(h, code, what, route, tg, src, key0, play0, from);
                return;
            }
            boolean fromVolume = LeverRoute.isVolume(code);   // 1.0.4: non deve succedere mai
            if (!ok) leverMissed++;
            // 1.0.4 (punto 4): qui il launcher ESEGUE il tasto, quindi ✗ solo se il suo comando non ha avuto effetto
            Diag.put("verifica.levetta", (fromVolume ? "✗ comando partito da un codice del volume (" + code + ") · "
                    : ok ? "✓ " : "✗ comando del launcher senza effetto · ") + what + " → " + route
                    + (ok ? " · sorgente " + sourceName(src) + " cambiata" : " · " + sourceName(src) + " invariata dopo " + ms + " ms")
                    + " · tasti senza risposta oggi " + leverMissed + " · volume ignorati " + leverVolume
                    + " · codici in uso: " + LeverRoute.CODES
                    + (tg == LeverRoute.T_RADIO && favoritesOnly() ? " · levetta sulle preferite" : ""));
        }, LeverRoute.VERIFY_STEP_MS);
    }

    private void leverRoute(int code, String what, String route) {
        leverRouteText = route;
        leverLine = what + " → " + route;
        WheelKeys.route(code, route);
        Diag.put("tasti.volante", what + ": " + route);
    }

    private String leverKey(int src) {
        if (src == SRC_USB2) return "usb2|" + trackKey(usb2);
        State s = last;
        return s.source + "|" + s.title + "|" + s.radioKhz + "|" + s.radioSid + "|" + s.subtitle;
    }

    private boolean leverPlaying(int src) {
        return src == SRC_USB2 ? usb2.isPlaying() : last.playing;
    }

    private static String trackKey(Browser b) {
        MediaController c = b.controller;
        MediaMetadata m = c == null ? null : c.getMetadata();
        PlaybackState ps = c == null ? null : c.getPlaybackState();
        return (m == null ? "" : nz(m.getString(MediaMetadata.METADATA_KEY_TITLE)) + "|" + m.getLong(MediaMetadata.METADATA_KEY_DURATION))
                + "|" + (ps == null ? -1 : ps.getActiveQueueItemId());
    }

    // ---- 0.4.3 (punto 10): letture per il Controllo funzioni (solo lettura, nessun comando) ----------------

    /**
     * 0.6.0 (dalla SWI68 1.3.0): profilo radio "vecchio" (R40–R59) della SWI68. Sulla SWI69 quel servizio radio non c'è:
     * sempre false (nessun avviso di MG4 Diagnostica, nessuna eccezione nei controlli della radio).
     */
    public boolean oldRadio() {
        return false;
    }

    public boolean radioLinked() {
        return radio.binder() != null;
    }

    public boolean mediaLinked() {
        return usb.ready();
    }

    /** Da dove arrivano titolo e artista Bluetooth (ultima lettura). */
    public static volatile String btMetaSource = "";

    public boolean btLinked() {
        return bt.ready();
    }

    /** null = CarPlay/Android Auto (Allgo) non installato su questa auto. */
    public Boolean projectionLinked() {
        try {
            ctx.getPackageManager().getPackageInfo("com.allgo.rui", 0);
        } catch (Exception e) {
            return null;
        }
        return rui.binder() != null;
    }

    /** Stato del telefono Bluetooth audio: 2 = collegato (A2DP), 0 = no, -1 se non si legge. */
    public int btState() {
        int a = profileState(PROFILE_A2DP_SINK);
        return a == 2 ? 2 : a < 0 ? -1 : 0;
    }

    /** Porte USB con la sessione collegata e lo stato (per il Controllo funzioni). */
    public List<String> usbPortsSeen() {
        List<String> out = new ArrayList<>();
        out.add("USB 1 " + (usb.ready() ? usb.stateName() : "sessione non collegata"));
        out.add("USB 2 " + (usb2.ready() ? usb2.stateName() : "sessione non collegata") + (usb2Available() ? " · musica presente" : ""));
        return out;
    }

    public boolean usb2Linked() {
        return usb2.ready();
    }

    /** Telefono collegato in Bluetooth audio (A2DP sink, profilo 11)? */
    private boolean btConnected() {
        try {
            android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) return false;
            return a.getProfileConnectionState(11) == android.bluetooth.BluetoothProfile.STATE_CONNECTED
                    || bt.ready() && bt.controller != null && bt.controller.getMetadata() != null;
        } catch (Throwable e) {
            return bt.ready();
        }
    }

    /**
     * Cambia banda (FM / DAB) come l'app Radio: azione "sorgente successiva/precedente" della sessione,
     * che riprende l'ultima stazione ascoltata su quella banda. Ordine delle bande: DAB, FM, AM.
     */
    // --- ripresa automatica: dopo una notifica il sistema a volte rimette la radio al posto della musica ---
    private static final long HIJACK_WINDOW_MS = 2500, RESUME_DELAY_MS = 2500, RADIO_USER_MS = 6000;
    private int prevActive;                    // sorgente in riproduzione al giro precedente
    private int lastMedia;                     // ultima sorgente musicale in riproduzione (BT, USB, Online)
    private long lastMediaAt;                  // quando era ancora in riproduzione
    private volatile long radioUserAt;         // ultimo comando radio dato dall'utente dal launcher
    private boolean resumePending;
    private final java.util.ArrayDeque<Long> resumes = new java.util.ArrayDeque<>();

    private Browser musicBrowser(int src) {
        return src == SRC_BT ? bt : src == SRC_USB ? usb : src == SRC_USB2 ? usb2 : src == SRC_ONLINE ? online : null;
    }

    /** L'utente ha scelto o comandato la radio dal launcher: in quel caso la radio non va mai "corretta". */
    private void markRadioByUser() {
        radioUserAt = android.os.SystemClock.uptimeMillis();
    }

    /** Chiamata a ogni giro di poll(), sul thread di lavoro. */
    private void checkHijack(int active) {
        long now = android.os.SystemClock.uptimeMillis();
        if (active == SRC_BT || active == SRC_USB || active == SRC_USB2 || active == SRC_ONLINE) {
            lastMedia = active;          // vale anche se la musica è partita dall'app di sistema
            lastMediaAt = now;
        }
        boolean radioJustStarted = active == SRC_RADIO && prevActive != SRC_RADIO;
        prevActive = active;
        if (!radioJustStarted || resumePending || lastMedia == 0) return;
        Browser b = musicBrowser(lastMedia);
        if (b == null) return;
        // la musica suonava fino a un attimo fa, ora è in pausa e la radio è partita senza un comando dal launcher
        if (now - lastMediaAt > HIJACK_WINDOW_MS) return;
        if (now - radioUserAt < RADIO_USER_MS) return;
        if (chosen == SRC_RADIO && now - radioUserAt < 60_000) return;
        final int src = lastMedia;
        resumePending = true;
        bg.postDelayed(() -> resumeIfStillHijacked(src), RESUME_DELAY_MS);
    }

    private void resumeIfStillHijacked(int src) {
        long hold = MenuRapido.holdMs("ripresa automatica di " + sourceName(ctx, src));   // 0.6.9 (punto 4C)
        if (hold > 0) {
            bg.postDelayed(() -> resumeIfStillHijacked(src), hold);
            return;
        }
        resumePending = false;
        Browser b = musicBrowser(src);
        String what = sourceName(ctx, src) + " dopo cambio a RADIO";
        if (b == null || !radioMbs.isPlaying() || !b.isPaused()) return;   // risolto da solo o cambiato dall'utente
        if (android.os.SystemClock.uptimeMillis() - radioUserAt < RADIO_USER_MS) return;
        long now = android.os.SystemClock.uptimeMillis();
        while (!resumes.isEmpty() && now - resumes.peekFirst() > 60_000) resumes.pollFirst();
        if (resumes.size() >= 2) {
            Diag.put("media.ripresaAuto", what + " (saltata: già 2 riprese nell'ultimo minuto)");
            return;
        }
        resumes.addLast(now);
        MediaController.TransportControls tc = b.controls();
        if (tc == null) {
            Diag.put("media.ripresaAuto", what + " (fallita: sessione non collegata)");
            return;
        }
        // Bluetooth: comando all'app Media come in selectSource(); le altre sorgenti: play sulla sessione
        if (src != SRC_BT || !btSwitchCommand(com.saicmotor.common.CommandParcelable.SWITCH_SOURCE_PLAY)) tc.play();
        chosen = src;
        Diag.put("media.ripresaAuto", what + " (inviata)");
        bg.postDelayed(() -> {
            Diag.put("media.ripresaAuto", what + (b.isPlaying() ? " (riuscita)" : " (fallita)"));
            poll();
        }, 3000);
    }

    public void switchBand(int band) {
        chosen = SRC_RADIO;
        markRadioByUser();
        post(() -> radioRetry("banda", 0, () -> {
            {
                int cur = last.radioBand;
                MediaController.TransportControls tc = radioMbs.controls();
                if (tc == null) throw new RemoteException("sessione radio non collegata");
                if (cur == band) {
                    tc.play();
                } else {
                    String action;
                    if (band == BAND_FM) action = cur == BAND_DAB ? ACTION_NEXT_BAND : ACTION_PREV_BAND;
                    else action = cur == BAND_FM ? ACTION_PREV_BAND : ACTION_NEXT_BAND;
                    tc.sendCustomAction(action, null);
                    bandFromCallback = band;
                }
                Diag.put("radio.banda.scelta", cur + " → " + band);
            }
        }));
    }

    /** Sintonizza una stazione dei preferiti e passa alla radio. */
    public void tune(Station st) {
        tuneAt = SystemClock.uptimeMillis();
        chosen = SRC_RADIO;
        markRadioByUser();
        // 1.0.3 (punto 3): con MG4 Radio collegata la sintonia la fa lei (FM per frequenza, DAB per sid nei suoi elenchi)
        if (RadioLink.command(ctx, "sintonizza", st.band == BAND_DAB ? "DAB" : "FM", st.khz, st.sid)) {
            post(this::poll);
            return;
        }
        post(() -> radioRetry("sintonia", 0, () -> {
            {
                IBinder b = radio.binder();
                if (b == null) throw new RemoteException("servizio radio non collegato");
                if (st.band == BAND_DAB) {
                    Station d = st;
                    if (d.sid == 0) for (Station x : dabList) if (x.name.equalsIgnoreCase(st.name)) { d = x; break; }
                    Station dd = d;
                    Rpc.call(b, RAD, RAD_DAB_TUNE, p -> writeDabStation(p, dd));
                    bandFromCallback = BAND_DAB;
                } else {
                    Rpc.call(b, RAD, RAD_TUNE, p -> {
                        p.writeInt(1);             // non null
                        p.writeInt(st.khz);
                        p.writeInt(0);
                        p.writeInt(st.band);
                        p.writeString(null);       // RadioRds assente
                    });
                    bandFromCallback = st.band;
                }
                Diag.put("radio.sintonia", st.label());
            }
        }));
    }

    // ---- elenco stazioni ---------------------------------------------------------------------

    /**
     * 0.4.8 (punto 18, dalla SWI68 1.0.8): nomi RDS illeggibili come "〱‶䵋䱅": il servizio radio ha letto i byte RDS come UTF-16. Si
     * ricostruiscono i byte (prima il byte basso, poi l'alto: "〱‶䵋䱅" → "106 KMEL") e si leggono come Latin-1. Se il
     * risultato non è testo leggibile, il nome si lascia vuoto: si mostra la frequenza e non si cerca il logo con quel nome.
     */
    static String rdsName(String name) {
        if (name == null || name.isEmpty()) return "";
        boolean wide = false;
        for (int i = 0; i < name.length(); i++) if (name.charAt(i) >= 0x2000) wide = true;
        if (!wide) return name;
        StringBuilder sb = new StringBuilder(name.length() * 2);
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch < 0x2000 && ch >= 0x20) {   // carattere già normale in mezzo al nome
                sb.append(ch);
                continue;
            }
            int lo = ch & 0xFF, hi = (ch >> 8) & 0xFF;
            if (lo != 0) sb.append((char) lo);
            if (hi != 0) sb.append((char) hi);
        }
        String out = sb.toString().replaceAll("^ +| +$", "");   // solo gli spazi: un byte di controllo resta e rende illeggibile
        if (out.isEmpty()) return "";
        for (int i = 0; i < out.length(); i++) {
            char ch = out.charAt(i);
            boolean ok = ch >= 0x20 && ch <= 0x7E || ch >= 0xC0 && ch <= 0xFF;
            if (!ok) return "";
        }
        return out;
    }

    private List<Station> loadList(String key) {
        List<Station> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) {
                Station st = Station.fromJson(a.getJSONObject(i));
                st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
                out.add(st);
            }
        } catch (Exception e) {
            Diag.error("radio.elenco", e.toString());
        }
        return out;
    }

    private void saveList(String key, List<Station> list) {
        JSONArray a = new JSONArray();
        try {
            for (Station st : list) a.put(st.toJson());
        } catch (Exception e) {
            Diag.error("radio.elenco.salva", e.toString());
        }
        sp.edit().putString(key, a.toString()).apply();
        // 0.6.3: l'elenco DAB va anche nella cartella comune, unito a quello di MG4 Radio (si aggiunge, non si toglie)
        if ("radio_dab_elenco".equals(key) && sharedLists) {
            List<JSONObject> add = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) add.add(a.optJSONObject(i));
            post(() -> {
                try {
                    SharedMg4.updateStations(sharedDabFile(), add, null, MediaClient::stationId);
                    reloadShared(true);
                } catch (Exception e) {
                    Diag.error("radio.condivisa.dab", e.getClass().getSimpleName());
                }
            });
        }
    }

    // ---- 0.6.3 (blocco 1): preferiti ed elenco DAB nella cartella comune MG4/radio, condivisi con MG4 Radio ----------

    private volatile boolean sharedLists;
    private long sharedFavMtime = -1, sharedDabMtime = -1, sharedCheckAt;

    static java.io.File sharedFavFile() {
        return new java.io.File(SharedMg4.radio(), "preferiti.json");
    }

    static java.io.File sharedDabFile() {
        return new java.io.File(SharedMg4.radio(), "dab-elenco.json");
    }

    /**
     * Stessa stazione per launcher e MG4 Radio: DAB per sid (o nome se manca), FM/AM per frequenza. Campi del file comune
     * = quelli del launcher SWI69 (band 1 FM, 2 AM, 4 DAB; khz; sid, eid, index, pty, type, channel, name, ensemble).
     */
    static String stationId(JSONObject o) {
        int band = o.optInt("band", BAND_FM);
        if (band == BAND_DAB) {
            long sid = o.optLong("sid");
            return sid != 0 ? "dab:" + Long.toHexString(sid) : "dab:" + o.optString("name", "").trim().toLowerCase(java.util.Locale.ROOT);
        }
        return (band == BAND_AM ? "am:" : "fm:") + o.optInt("khz");
    }

    private static List<JSONObject> jsonList(List<Station> l) {
        List<JSONObject> out = new ArrayList<>();
        for (Station st : l) {
            try {
                out.add(st.toJson());
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private static List<Station> stations(JSONArray a) {
        List<Station> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Station st = Station.fromJson(o);
            st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
            out.add(st);
        }
        return out;
    }

    /**
     * All'avvio (thread bg): se la cartella comune si può usare, spostamento una tantum delle liste "radio_preferiti" e
     * "radio_dab_elenco" (unite a quelle che MG4 Radio ha già scritto), poi si legge solo da lì. Se non si può, tutto
     * resta nelle preferenze del launcher come prima.
     */
    void setupSharedLists() {
        if (!SharedMg4.usable(ctx)) {
            sharedLists = false;
            Diag.put("radio.condivisa.elenchi", "preferiti ed elenco DAB nella memoria del launcher (cartella comune non usabile)");
            return;
        }
        if (!sp.getBoolean("spostamentoRadio063", false)) {
            int nf = favorites.size(), nd = dabList.size();
            try {
                JSONArray f = SharedMg4.updateStations(sharedFavFile(), jsonList(favorites), null, MediaClient::stationId);
                JSONArray d = SharedMg4.updateStations(sharedDabFile(), jsonList(dabList), null, MediaClient::stationId);
                sp.edit().putBoolean("spostamentoRadio063", true).apply();
                SharedMg4.noteMove("radio", "preferiti " + nf + " dal launcher → " + f.length() + " nella cartella comune · elenco DAB "
                        + nd + " → " + d.length());
            } catch (Exception e) {
                SharedMg4.noteMove("radio", "preferiti ed elenco DAB non spostati: " + e.getClass().getSimpleName()
                        + " (restano nel launcher, si riprova al prossimo avvio)");
                return;
            }
        }
        sharedLists = true;
        reloadShared(true);
        Diag.put("radio.condivisa.elenchi", "cartella comune " + SharedMg4.radio().getPath() + " · preferiti " + favorites.size()
                + " · elenco DAB " + dabList.size());
    }

    /** Rilegge i file comuni se sono cambiati (MG4 Radio può aggiungere o togliere). Le preferenze restano una copia. */
    private synchronized void reloadShared(boolean force) {
        sharedCheckAt = SystemClock.uptimeMillis();
        java.io.File ff = sharedFavFile(), fd = sharedDabFile();
        long mf = ff.lastModified(), md = fd.lastModified();
        boolean changed = false;
        if (force || mf != sharedFavMtime) {
            sharedFavMtime = mf;
            if (ff.isFile()) {
                JSONArray a = SharedMg4.readStations(ff);
                favorites = stations(a);
                sp.edit().putString("radio_preferiti", a.toString()).apply();
                changed = true;
            }
        }
        if (force || md != sharedDabMtime) {
            sharedDabMtime = md;
            if (fd.isFile()) {
                JSONArray a = SharedMg4.readStations(fd);
                List<Station> l = stations(a);
                java.util.Collections.sort(l, (x, y) -> x.name.compareToIgnoreCase(y.name));
                dabList = l;
                sp.edit().putString("radio_dab_elenco", a.toString()).apply();
                changed = true;
            }
        }
        if (changed && !force) radioListWhy = "cartella comune (MG4 Radio)";   // 0.6.5: motivo nella riga radio.elenco
        if (changed && !force) Diag.put("radio.condivisa.elenchi", "aggiornati dalla cartella comune · preferiti " + favorites.size()
                + " · elenco DAB " + dabList.size());
    }

    /** Unisce stazioni FM all'elenco (stessa frequenza = stessa stazione); replace = risultato di una ricerca completa. */
    private void mergeFm(List<Station> found, boolean replace) {
        java.util.Map<Integer, Station> byKhz = new java.util.TreeMap<>();
        if (!replace) for (Station st : fmList) byKhz.put(st.khz, st);
        for (Station st : found) {
            if (st.khz <= 0 || st.band == BAND_DAB) continue;
            Station old = byKhz.get(st.khz);
            if (old != null && st.name.isEmpty()) st.name = old.name;
            if (replace && old == null) {
                for (Station prev : fmList) if (prev.khz == st.khz && st.name.isEmpty()) st.name = prev.name;
            }
            st.band = BAND_FM;
            st.key = StationLogos.key(BAND_FM, 0, st.khz, st.name);
            byKhz.put(st.khz, st);
        }
        List<Station> out = new ArrayList<>(byKhz.values());
        fmList = out;
        saveList("radio_fm_elenco", out);
        Diag.put("radio.fm.elenco", out.size() + " stazioni");
    }

    /** Ogni stazione FM ascoltata con il suo nome RDS entra nell'elenco (anche senza ricerca). */
    private void rememberFm(int khz, String name) {
        for (Station st : fmList) {
            if (st.khz == khz) {
                if (st.name.isEmpty() && !name.isEmpty()) {
                    st.name = name;
                    st.key = StationLogos.key(BAND_FM, 0, khz, name);
                    saveList("radio_fm_elenco", fmList);
                }
                return;
            }
        }
        if (name.isEmpty()) return;
        Station st = new Station();
        st.band = BAND_FM;
        st.khz = khz;
        st.name = name;
        List<Station> one = new ArrayList<>();
        one.add(st);
        mergeFm(one, false);
    }

    /**
     * 0.4.4 (EH32: SWI69, SWI131, SWI132): il servizio radio R45 non manda mai l'elenco DAB ai client esterni
     * (DabTunerCallback.onDabStationListInfoChanged lo salva solo nel suo RadioStorage, senza
     * notifyDabStationListInfoChanged) e l'elenco FM pre-scansionato resta nel database privato dell'app Radio. Per questo
     * il launcher si costruisce l'elenco da solo: ogni stazione DAB sintonizzata (notifyDabMainInfoChanged) entra
     * nell'elenco e viene ricordata, come già succede per l'FM (stazioni con nome RDS + risultati delle ricerche).
     */
    private void rememberDab(Station d) {
        if (d == null || d.name.trim().isEmpty() || d.sid == 0) return;
        List<Station> cur = dabList;
        for (Station st : cur) if (st.sid == d.sid && st.name.equalsIgnoreCase(d.name)) return;
        List<Station> out = new ArrayList<>(cur);
        out.add(d);
        java.util.Collections.sort(out, (x, y) -> x.name.compareToIgnoreCase(y.name));
        if (out.size() > 300) return;
        dabList = out;
        saveList("radio_dab_elenco", out);
        if (!sp.contains("radio_dab_fonte")) sp.edit().putString("radio_dab_fonte", "stazioni DAB ascoltate").apply();
        radioListWhy = "nuova stazione DAB ascoltata";
    }

    private volatile String radioListWhy = "avvio", radioListLog = "";
    /** 0.6.5: motivo dell'ultima rilettura (radioListWhy può cambiare nel frattempo, es. cartella comune). */
    private volatile String refreshWhy = "";

    /**
     * 0.4.3 (punto 6): rilegge l'elenco delle stazioni (ritorno nel launcher, ad esempio dall'app Radio). Sulla SWI69 R45
     * il servizio radio dà l'elenco DAB completo (queryDabStationList → callback) e l'elenco FM solo con la callback di
     * fine ricerca (anche quando la ricerca la fa l'app Radio): l'elenco FM pre-scansionato resta interno all'app Radio.
     */
    public void refreshRadioLists(String why) {
        radioListWhy = why;   // 0.6.5: solo rilettura di quello che c'è già (vedi radioRefresh)
        refreshWhy = why;
        Handler h = bg;
        if (h == null) return;
        h.removeCallbacks(radioRefresh);
        h.postDelayed(radioRefresh, 500);
    }

    /**
     * 0.6.5 (segnalazione SWI69 del 07/12): al ritorno nella home NON si chiede più al servizio di rifare l'elenco DAB
     * (RAD_DAB_QUERY_LIST): con la radio in onda il sintonizzatore passava per le altre stazioni dell'ensemble e la
     * stazione cambiava a ogni tasto Home. Si usa quello che il launcher ha già: eventi del servizio, file comune
     * MG4/radio/dab-elenco.json, stazione corrente (codice 16). In più il controllo "Home senza cambio stazione".
     */
    private final Runnable radioRefresh = () -> {
        if (sharedLists) reloadShared(false);
        radioListLog = "";
        if (running) poll();
        homeReturnCheck(this.refreshWhy);
    };

    // ---- 0.6.5: controllo "Home senza cambio stazione" (solo letture già fatte, nessuna chiamata in più) ------------

    private String homeStationBefore = "";
    private int homeReturns, homeChanges;
    private String homeChangeLast = "";

    /** 1.0.1 (punto 7b): banda, frequenza, SId e nome; il confronto lo fa StationSame (un nome nuovo non è un cambio). */
    private static String stationId(State st) {
        if (st == null || st.source != SRC_RADIO) return "";
        if (st.radioBand != BAND_DAB && st.radioKhz <= 0 && st.title.isEmpty()) return "";
        if (st.radioBand == BAND_DAB && st.radioSid == 0 && st.title.isEmpty()) return "";
        return StationSame.id(st.radioBand, st.radioKhz, st.radioSid, st.title);
    }

    /** 1.0.1 (punto 7b): chi può aver chiesto un cambio vero di stazione al ritorno nella home. */
    private String changeAskedBy() {
        long t = tuneAt;
        String who = t > 0 && SystemClock.uptimeMillis() - t < 8000 ? "sintonia chiesta dal launcher " + (SystemClock.uptimeMillis() - t) / 1000 + " s prima"
                : "nessun comando del launcher";
        String a = lastAsk;
        String top;
        try {
            top = Front.top(ctx);
        } catch (Throwable e) {
            top = "";
        }
        return who + (a.isEmpty() ? "" : " · ultima richiesta: " + a) + " · app davanti " + (top == null || top.isEmpty() ? "?" : top);
    }

    /** Al ritorno nella home: stazione di prima, poi la stessa dopo 3 s (quando il cambio, prima, arrivava a ~1,5 s). */
    private void homeReturnCheck(String why) {
        Handler h = bg;
        String before = stationId(last);
        if (h == null || before.isEmpty() || !"ritorno nel launcher".equals(why)) return;
        // 0.7.1 (come SWI68 1.4.0, punto 6): la ripresa dell'accensione (e i 10 s dopo) non è un «ritorno nella home»
        if (resuming || resumeEndAt > 0 && SystemClock.uptimeMillis() - resumeEndAt < 10_000) {
            Diag.put("radio.ritornoHome", "non contato: ripresa della sorgente all'accensione in corso o appena finita");
            return;
        }
        homeStationBefore = before;
        h.postDelayed(() -> {
            String after = stationId(last);
            if (after.isEmpty() || homeStationBefore.isEmpty()) return;
            homeReturns++;
            int cmp = StationSame.compare(homeStationBefore, after);
            if (cmp == 2) {
                homeChanges++;
                homeChangeLast = homeStationBefore + " → " + after + " (" + changeAskedBy() + ")";
            } else if (cmp == 1) {
                Diag.put("radio.ritornoHome.aggiornamento", homeStationBefore + " → " + after + ": stessa stazione, nome o identificativo aggiornato");
            }
            Diag.put("radio.ritornoHome", homeReturns + " ritorni con la radio in onda · stazione cambiata " + homeChanges
                    + (homeChanges > 0 ? " (ultima: " + homeChangeLast + ")" : ""));
        }, 3000);
    }

    /** 0.6.5: per il Controllo funzioni: {ritorni con la radio in onda, volte in cui la stazione è cambiata, ultimo cambio}. */
    public Object[] homeReturnStats() {
        return new Object[]{homeReturns, homeChanges, homeChangeLast};
    }

    // ---- 0.6.7: tocco sull'elenco e ricerca (issue #11) ---------------------------------------------------------------

    /** 0.6.7: la ricerca dura al massimo 60 s (prima 120 s); senza risposta del servizio in 10 s non è partita. */
    static final long SCAN_TIMEOUT_MS = 60_000, SCAN_START_MS = 10_000, TAP_CHECK_MS = 2000;
    private volatile long tuneAt, scanRequestedAt;
    private volatile boolean scanStartedSeen;
    private volatile int scanBand = -1, scanFailures, scanResult = -1, tapResult = -1, tapSeq;
    private volatile String scanLast = "", tapLast = "";
    private volatile long dabEventsAtScan;

    /**
     * 0.6.7: tocco su una riga dell'elenco stazioni. Si sintonizza esattamente quella stazione (stessa frequenza FM,
     * stesso servizio DAB); 2 s dopo si rilegge la stazione in onda: se non è quella, si riprova UNA volta con la stessa
     * sintonia diretta (RAD_TUNE / RAD_DAB_TUNE) e poi si lascia stare. Log radio.tocco.
     */
    public void tuneFromList(Station st, int row, int rows) {
        final int seq = ++tapSeq;
        final String asked = st.band == BAND_DAB ? "DAB " + st.label() + " (servizio " + st.sid + ")"
                : String.format(java.util.Locale.ROOT, "FM %s %.2f MHz (%d)", st.label(), st.khz / 1000f, st.khz);
        tapLast = asked + " · riga " + (row + 1) + " di " + rows;
        Diag.put("radio.tocco", "toccata " + tapLast + " · sintonia inviata");
        tune(st);
        Handler h = bg;
        if (h != null) h.postDelayed(() -> tapCheck(st, seq, asked, false), TAP_CHECK_MS);
    }

    /** Stazione in onda letta dal servizio (FM: frequenza; DAB: servizio) e uguale/diversa da quella toccata. */
    private void tapCheck(Station st, int seq, String asked, boolean retried) {
        if (seq != tapSeq) return;   // un altro tocco nel frattempo: vale l'ultimo
        String now;
        boolean same;
        if (st.band == BAND_DAB) {
            Station d = dabCurrent;
            same = d != null && (st.sid != 0 ? d.sid == st.sid : d.name.equalsIgnoreCase(st.name));
            now = d == null ? "nessuna stazione DAB" : "DAB " + d.name + " (servizio " + d.sid + ")";
        } else {
            Station cur = null;
            IBinder b = radio.binder();
            try {
                if (b != null) cur = Rpc.call(b, RAD, RAD_CURRENT, Rpc.NONE, p -> Rpc.readNullable(p, MediaClient::readRadioStation));
            } catch (Exception e) {
                Diag.putQuiet("radio.tocco.lettura", e.getClass().getSimpleName());
            }
            if (cur != null) fmCurrent = cur;
            Station f = fmCurrent;
            same = f != null && f.khz == st.khz;
            now = f == null ? "non letta" : String.format(java.util.Locale.ROOT, "FM %.2f MHz (%d)", f.khz / 1000f, f.khz);
        }
        String line = "toccata " + tapLast + " · in onda dopo 2 s: " + now + " · uguale " + (same ? "sì" : "no") + " · riprovato "
                + (retried ? "sì" : "no");
        if (!same && !retried) {
            Diag.put("radio.tocco", line + " → riprovo una volta con la sintonia diretta");
            tune(st);
            Handler h = bg;
            if (h != null) h.postDelayed(() -> tapCheck(st, seq, asked, true), TAP_CHECK_MS);
            return;
        }
        tapResult = same ? 1 : 0;
        Diag.put("radio.tocco", line);
        Diag.put("verifica.radio.tocco", (same ? "✓ uguale: " : "✗ diverso: ") + line);
        post(this::poll);
    }

    /**
     * 1.0.2 (punto 4, issue SWI69 #16 e #11): FM: ricerca della stazione successiva con seekForward del servizio radio
     * originale (IRadioManager, codice 2), la stessa strada del seek della radio di serie. Prima si mandava la ricerca
     * completa (scan, codice 8), che il servizio R45 ignora in silenzio se segna una ricerca già in corso o se non apre il
     * sintonizzatore: nei log «non partita» ogni volta. DAB: come prima (aggiorna l'elenco). verifica.radioRicerca.
     */
    public void searchStations() {
        seekLong(true);
    }

    /**
     * 1.0.2 (allineamento dei 4 launcher, punto comune 4, regola della SWI68): pressione lunga (0,5 s) su ‹/› = ricerca
     * della radio originale: FM seekForward/seekBackward del servizio radio (IRadioManager, codici 2/3), che si ferma da
     * sola sulla prima stazione valida; DAB: elenco riletto dal servizio (codice 46). Ripiego (della SWI133), solo per la
     * pressione lunga: se dopo 4 s la frequenza non è cambiata, stazione successiva/precedente. Il tocco breve resta
     * stazione precedente/successiva come prima. Il tasto «Cerca» separato non c'è più (grafica uguale alla SWI68).
     */
    public void seekLong(boolean fwd) {
        markRadioByUser();
        if (last.radioBand != BAND_DAB) {
            seekFm(fwd);
            return;
        }
        searchList();
    }

    private volatile long seekAskedAt;

    private void seekFm(boolean fwd) {
        final int before = last.radioKhz;
        final long at = SystemClock.uptimeMillis();
        final int code = fwd ? RAD_SEEK_FWD : RAD_SEEK_BACK;
        final String name = fwd ? "seekForward" : "seekBackward";
        seekAskedAt = at;
        post(() -> radioRetry("ricerca FM", 0, () -> {
            IBinder b = radio.binder();
            if (b == null) {
                Diag.put("verifica.radioRicerca", "✗ tasto premuto · servizio radio non collegato: nessun comando");
                throw new RemoteException("servizio radio non collegato");
            }
            lastAsk = "utente: ricerca FM";
            Rpc.call(b, RAD, code, Rpc.NONE);
            Diag.put("verifica.radioRicerca", "… pressione lunga · " + name + " inviato al servizio (codice " + code + ") da " + khzText(before) + " · attendo la stazione");
            bg.postDelayed(() -> {
                if (seekAskedAt != at) return;   // un'altra pressione nel frattempo: vale l'ultima
                int now = last.radioKhz;
                boolean ok = now > 0 && now != before;
                if (!ok) skip(fwd);   // ripiego: stazione successiva/precedente
                Diag.put("verifica.radioRicerca", (ok ? "✓ " : "— ") + "pressione lunga · " + name + " (codice " + code + ") · " + khzText(before) + " → "
                        + khzText(now) + (ok ? " (stazione trovata)" : " (nessun cambio in 4 s: ripiego su stazione " + (fwd ? "successiva" : "precedente") + ")"));
                post(this::poll);
            }, 4000);
        }));
    }

    private static String khzText(int khz) {
        return khz > 0 ? String.format(java.util.Locale.US, "FM %.2f", khz / 1000f) : "frequenza non letta";
    }

    /** DAB: aggiorna l'elenco dal servizio (prima anche la ricerca completa FM, ora sostituita dal seek). */
    private void searchList() {
        int band = last.radioBand;
        // 0.6.7: è un tocco dell'utente: la ricerca si manda sempre al servizio, anche con la radio in onda (la regola
        // della 0.6.5 vale per le richieste automatiche). La scritta "ricerca in corso" dura al massimo 60 s.
        scanBand = band;
        scanRequestedAt = SystemClock.uptimeMillis();
        scanUntil = scanRequestedAt + SCAN_TIMEOUT_MS;
        scanStartedSeen = false;
        dabEventsAtScan = dabEventAt;
        scanning = true;
        post(() -> radioRetry("ricerca", 0, () -> {
            try {
                IBinder b = radio.binder();
                if (b == null) throw new RemoteException("servizio radio non collegato");
                radioListWhy = "utente: ricerca / Aggiorna elenco";   // 0.6.5: unica strada che chiede l'elenco con la radio in onda
                lastAsk = "utente";
                // la riga prima della chiamata: la risposta del servizio (onScanStarted) può arrivare già durante la chiamata
                if (band == BAND_DAB) {
                    Diag.put("radio.ricerca", "richiesta DAB (utente) · inviata al servizio (codice 46)");
                    Rpc.call(b, RAD, RAD_DAB_QUERY_LIST, Rpc.NONE);
                } else {
                    Diag.put("radio.ricerca", "richiesta FM (utente) · inviata al servizio (codice 8)");
                    Rpc.call(b, RAD, RAD_SCAN, Rpc.NONE);
                }
            } catch (Exception e) {
                if (!retryable(e)) scanEnd(0, "non inviata: " + e.getClass().getSimpleName(), true);
                throw e;
            }
        }));
    }

    /**
     * 0.6.7: scadenze della ricerca, a ogni giro. FM senza risposta del servizio (onScanStarted) in 10 s: non è partita
     * (sulla R45 scan() non fa niente se il sintonizzatore è già in ricerca o se non ha il fuoco audio). Nessun risultato
     * in 60 s: scaduta. DAB: la R45 non manda l'elenco ai client esterni; si chiude a 30 s, riuscita se nel frattempo il
     * sintonizzatore DAB ha dato segni di vita (stazioni sintonizzate e ricordate).
     */
    private void scanTimeouts() {
        if (!scanning) return;
        long now = SystemClock.uptimeMillis();
        if (scanBand == BAND_DAB) {
            if (now - scanRequestedAt > 30_000) {
                boolean alive = dabEventAt > dabEventsAtScan;
                scanEnd(alive ? 1 : 0, alive ? "finita: elenco non mandato dal servizio (R45), " + dabList.size()
                        + " stazioni DAB note (sintonizzate e ricordate)" : "scaduta: nessuna risposta del sintonizzatore DAB in 30 s", !alive);
            }
        } else if (!scanStartedSeen && now - scanRequestedAt > SCAN_START_MS && scanRequestedAt > 0) {
            scanEnd(0, "non partita: nessuna risposta del servizio in 10 s (ricerca già in corso o radio senza fuoco audio)", true);
        } else if (now > scanUntil) {
            scanEnd(0, "scaduta: nessun risultato in 60 s", true);
        }
    }

    /** 0.6.7: fine della ricerca (1 = finita, 0 = non riuscita, -1 = interrotta da una sintonia: non conta). */
    private void scanEnd(int result, String why, boolean warn) {
        scanning = false;
        scanUntil = 0;
        List<Station> list = scanBand == BAND_DAB ? dabList : fmList;
        String src = scanBand == BAND_DAB ? sp.getString("radio_dab_fonte", "stazioni DAB ascoltate") : sp.getString("radio_fm_fonte", "stazioni ascoltate");
        String line = why + " · elenco riletto: " + list.size() + " stazioni (fonte " + src + ")";
        if (warn) scanFailures++;
        if (result >= 0) {
            scanResult = result;
            scanLast = line;
            Diag.put("verifica.radio.ricerca", (result == 1 ? "✓ " : "✗ ") + line);
        }
        Diag.put("radio.ricerca", line + (warn ? " · avviso «Ricerca non riuscita»" : ""));
        radioListLog = "";   // la riga radio.elenco si riscrive al prossimo giro
        post(this::poll);
    }

    /** 0.6.7: per il Controllo funzioni: {esito ultimo tocco (-1/0/1), riga, esito ultima ricerca (-1/0/1), riga}. */
    public Object[] radioChecks() {
        return new Object[]{tapResult, Diag.value("radio.tocco"), scanResult, scanLast};
    }

    /** Aggiunge o toglie dai preferiti una stazione dell'elenco. @return true se ora è tra i preferiti */
    public boolean toggleFavorite(Station st) {
        List<Station> list = new ArrayList<>(favorites);
        for (int i = 0; i < list.size(); i++) {
            Station f = list.get(i);
            boolean same = st.band == BAND_DAB ? f.band == BAND_DAB && (f.sid == st.sid || f.key.equals(st.key))
                    : f.band != BAND_DAB && f.khz == st.khz;
            if (same) {
                list.remove(i);
                saveFavorites(list);
                post(this::poll);
                return false;
            }
        }
        Station c = new Station();
        c.band = st.band;
        c.khz = st.khz;
        c.sid = st.sid;
        c.eid = st.eid;
        c.index = st.index;
        c.pty = st.pty;
        c.type = st.type;
        c.channel = st.channel;
        c.name = st.name;
        c.ensemble = st.ensemble;
        c.key = st.key;
        c.logo = st.logo;
        list.add(c);
        saveFavorites(list);
        post(this::poll);
        return true;
    }

    /** true se la stazione dell'elenco è già tra i preferiti. */
    public boolean isFavorite(Station st) {
        for (Station f : favorites) {
            if (st.band == BAND_DAB ? f.band == BAND_DAB && (f.sid == st.sid || f.key.equals(st.key))
                    : f.band != BAND_DAB && f.khz == st.khz) return true;
        }
        return false;
    }

    // ---- preferiti radio del launcher ------------------------------------------------------

    private void loadFavorites() {
        List<Station> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("radio_preferiti", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Station st = Station.fromJson(a.getJSONObject(i));
                st.key = StationLogos.key(st.band, st.sid, st.khz, st.name);
                out.add(st);
            }
        } catch (Exception e) {
            Diag.error("radio.preferiti", e.toString());
        }
        favorites = out;
    }

    private void saveFavorites(List<Station> list) {
        // 0.6.3: nella cartella comune si scrive solo la modifica (aggiunte e tolte), unita a quello che c'è nel file:
        // una stazione tolta qui sparisce anche in MG4 Radio, e viceversa
        if (sharedLists) {
            java.util.Map<String, JSONObject> before = new java.util.LinkedHashMap<>(), after = new java.util.LinkedHashMap<>();
            for (JSONObject o : jsonList(favorites)) before.put(stationId(o), o);
            for (JSONObject o : jsonList(list)) after.put(stationId(o), o);
            List<JSONObject> add = new ArrayList<>();
            List<String> remove = new ArrayList<>();
            for (java.util.Map.Entry<String, JSONObject> e : after.entrySet()) if (!before.containsKey(e.getKey())) add.add(e.getValue());
            for (String k : before.keySet()) if (!after.containsKey(k)) remove.add(k);
            post(() -> {
                try {
                    SharedMg4.updateStations(sharedFavFile(), add, remove, MediaClient::stationId);
                    reloadShared(true);
                    Diag.put("radio.preferiti", favorites.size() + " stazioni (cartella comune)");
                } catch (Exception e) {
                    Diag.error("radio.condivisa.preferiti", e.getClass().getSimpleName());
                }
            });
        }
        JSONArray a = new JSONArray();
        try {
            for (Station st : list) a.put(st.toJson());
        } catch (Exception e) {
            Diag.error("radio.preferiti.salva", e.toString());
        }
        sp.edit().putString("radio_preferiti", a.toString()).apply();
        favorites = list;
        Diag.put("radio.preferiti", list.size() + " stazioni");
    }

    /**
     * Aggiunge ai preferiti la stazione in onda, o la toglie se c'è già.
     * @return true se ora è tra i preferiti, false se è stata tolta, null se non c'è una stazione valida
     */
    public Boolean toggleCurrentFavorite() {
        State s = last;
        if (s.source != SRC_RADIO || s.stationKey.isEmpty()) return null;
        List<Station> list = new ArrayList<>(favorites);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key.equals(s.stationKey)) {
                list.remove(i);
                saveFavorites(list);
                post(this::poll);
                return false;
            }
        }
        Station st;
        if (s.radioBand == BAND_DAB) {
            Station d = currentDab(s.title);
            if (d == null || d.sid == 0) return null;
            st = new Station();
            st.band = BAND_DAB;
            st.pty = d.pty;
            st.name = d.name.isEmpty() ? s.title : d.name;
            st.sid = d.sid;
            st.ensemble = d.ensemble;
            st.eid = d.eid;
            st.index = d.index;
            st.type = d.type;
            st.channel = d.channel;
        } else {
            Station f = fmCurrent;
            if (f == null || f.khz <= 0) return null;
            st = new Station();
            st.band = f.band;
            st.khz = f.khz;
            st.name = s.title.equals(s.radioFreq + " " + s.radioUnit) ? "" : s.title;
        }
        st.key = s.stationKey;
        st.logo = s.logo;
        list.add(st);
        saveFavorites(list);
        post(this::poll);
        return true;
    }

    public void removeFavorite(Station st) {
        List<Station> list = new ArrayList<>(favorites);
        list.remove(st);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).key.equals(st.key)) list.remove(i);
        saveFavorites(list);
        post(this::poll);
    }

    private void refreshLogosSoon() {
        post(this::poll);
    }

    // ---- play / pausa / salto ------------------------------------------------------------------

    public void playPause() {
        if (last.source == SRC_RADIO) markRadioByUser();
        if (last.source == SRC_RADIO && RadioLink.command(ctx, last.playing ? "pausa" : "play")) {   // 1.0.3 (punto 3)
            post(this::poll);
            return;
        }
        post(() -> {
            State s = last;
            try {
                if (s.source == SRC_CARPLAY || s.source == SRC_AAUTO) {
                    remotePlay(!remote.isPlaying());
                } else if (s.source == SRC_APP) {
                    if (s.playing) appControls().pause();
                    else appControls().play();
                } else {
                    Browser b = browserFor(s.source);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    if (s.source == SRC_RADIO && !s.playing) {
                        // 0.4.2 (punto 11b): Play sulla radio = stesso avvio vero della sorgente (non solo play)
                        startRadio("tasto Play");
                    } else if (s.source == SRC_BT && !s.playing) {
                        // ripresa del Bluetooth come la home originale: fuoco audio e A2DP li gestisce l'app Media
                        startBt("tasto Play");
                        btCommandResult("play", true);
                    } else if (tc != null) {
                        if (s.playing) tc.pause();
                        else tc.play();
                        if (s.source == SRC_BT) btCommandResult(s.playing ? "pausa" : "play", !s.playing);
                    } else if (s.source == SRC_BT) {
                        Diag.put("media.bt.comandi", (s.playing ? "pausa" : "play") + ": sessione Bluetooth non collegata");
                    }
                }
            } catch (Exception e) {
                Diag.error("media.play", e.toString());
            }
            poll();
        });
    }

    public void skip(boolean forward) {
        if (last.source == SRC_RADIO) markRadioByUser();
        if (last.source == SRC_RADIO && RadioLink.command(ctx, forward ? "avanti" : "indietro")) {   // 1.0.3 (punto 3)
            post(this::poll);
            return;
        }
        post(() -> {
            State s = last;
            try {
                if (s.source == SRC_APP) {
                    if (forward) appControls().skipToNext();
                    else appControls().skipToPrevious();
                } else if (s.source == SRC_CARPLAY || s.source == SRC_AAUTO) {
                    // CarPlay / Android Auto: sempre i tasti del servizio RemoteUI, come la home originale
                    if (!remoteKey(forward ? "avanti" : "indietro", forward ? 7 : 8, forward ? 11 : 12)) {
                        MediaController.TransportControls tc = remote.controls();
                        if (tc != null) {
                            if (forward) tc.skipToNext();
                            else tc.skipToPrevious();
                            Diag.put("carplay.tasto", (forward ? "avanti" : "indietro") + " · RemoteUI non collegato: MediaController");
                        }
                    }
                } else {
                    Browser b = browserFor(s.source);
                    MediaController.TransportControls tc = b == null ? null : b.controls();
                    if (tc != null) {
                        String before = s.title;
                        if (forward) tc.skipToNext();
                        else tc.skipToPrevious();
                        if (s.source == SRC_BT) {
                            String what = forward ? "avanti" : "indietro";
                            bg.postDelayed(() -> Diag.put("media.bt.comandi", what + ": inviato · "
                                    + (last.title.equals(before) ? "titolo invariato dopo 2 s (il telefono potrebbe non mandare i dati)" : "riuscito")), 2000);
                        }
                    } else if (s.source == SRC_BT) {
                        Diag.put("media.bt.comandi", (forward ? "avanti" : "indietro") + ": sessione Bluetooth non collegata");
                    }
                }
            } catch (Exception e) {
                Diag.error("media.salto", e.toString());
            }
            poll();
        });
    }

    /**
     * Play o pausa per CarPlay / Android Auto. Come la home originale (CPAAModel.mediaControlCPAA) si manda sempre il
     * tasto del servizio RemoteUI: 20 premuto / 21 rilasciato, un tasto unico che commuta. Per questo si preme solo se
     * lo stato attuale della sessione è diverso da quello voluto (altrimenti scegliendo la sorgente CarPlay la musica
     * andrebbe in pausa). Il MediaController di Android si usa solo se il servizio RemoteUI non è collegato: molti
     * adattatori wireless (es. AutoKit) lo ignorano.
     */
    private void remotePlay(boolean play) throws RemoteException {
        boolean playingNow = remote.isPlaying();
        if (playingNow == play) {
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · già " + remote.stateName() + ": nessun tasto");
            return;
        }
        if (remoteKey(play ? "play" : "pausa", 20, 21)) return;
        MediaController.TransportControls tc = remote.controls();
        if (tc != null) {
            if (play) tc.play();
            else tc.pause();
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · RemoteUI non collegato: MediaController");
        } else {
            Diag.put("carplay.tasto", (play ? "play" : "pausa") + " · né RemoteUI né sessione collegati");
        }
    }

    /** Tasto media del servizio RemoteUI (sendMediaPlayControlKey, transazione 18): premuto e poi rilasciato. */
    private boolean remoteKey(String what, int down, int up) {
        IBinder r = rui.binder();
        if (r == null) return false;
        try {
            Integer a = Rpc.call(r, RUI, RUI_MEDIA_KEY, p -> p.writeInt(down), Parcel::readInt);
            Integer b = Rpc.call(r, RUI, RUI_MEDIA_KEY, p -> p.writeInt(up), Parcel::readInt);
            Diag.put("carplay.tasto", what + " · sendMediaPlayControlKey " + down + "/" + up + " → " + a + "/" + b);
            return true;
        } catch (Exception e) {
            Diag.error("carplay.tasto", what + ": " + e);
            return false;
        }
    }

    /** 0.4.8: schermata di AllGo per CarPlay o Android Auto (stessa dell'apertura a schermo intero). */
    public static ComponentName projectionComponent(int deviceType) {
        return deviceType == DEV_AAUTO ? new ComponentName("com.allgo.app.androidauto", "com.allgo.app.androidauto.ProjectionActivity")
                : new ComponentName("com.allgo.carplay.service", "com.allgo.carplay.service.CarPlayActivity");
    }

    /** Apre CarPlay o Android Auto a schermo intero. */
    public boolean openProjection() {
        if (!Front.canTakeFront(ctx, "CarPlay/Android Auto a tutto schermo", true)) return false;   // 0.7.1 (punto 1)
        AaConnect.userOpened();   // 0.6.8 (come SWI68 1.3.7): aperta dall'utente: niente riquadro automatico
        // 1.1.0: se AA/CarPlay è nel riquadro mappe (schermo virtuale) lo si chiude prima, così si apre davvero a tutto
        // schermo e non resta "agganciato" allo schermo del riquadro
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
            com.mg4.launcher.ui.NavWindow.releaseActive("AA/CarPlay aperto a tutto schermo");
        int type = last.deviceType;
        Intent i = new Intent(Intent.ACTION_MAIN);
        if (type == DEV_AAUTO) {
            i.setComponent(new ComponentName("com.allgo.app.androidauto", "com.allgo.app.androidauto.ProjectionActivity"));
        } else {
            i.setComponent(new ComponentName("com.allgo.carplay.service", "com.allgo.carplay.service.CarPlayActivity"));
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
            return true;
        } catch (Exception e) {
            Diag.error("carplay.apri", e.toString());
            return false;
        }
    }

    /** Apre l'app di navigazione di CarPlay/AA (launchApp 2, tipo dispositivo). */
    public void openRemoteNavigation() {
        int type = last.deviceType;
        post(() -> {
            try {
                Rpc.call(rui.binder(), RUI, RUI_LAUNCH_APP, p -> {
                    p.writeInt(2);
                    p.writeInt(type);
                }, Parcel::readInt);
            } catch (Exception e) {
                Diag.error("carplay.navigazione", e.toString());
            }
        });
    }

    // ------------------------------------------------------------------------------------------
    // CarPlay / Android Auto: indicazioni di navigazione dalla sessione remota
    // ------------------------------------------------------------------------------------------

    private final MediaController.Callback remoteCallback = new MediaController.Callback() {
        @Override
        public void onSessionEvent(String event, Bundle extras) {
            if ("ACTION_CARPLAY_NAVI_METADATA".equals(event) && extras != null) {
                tbt = extras;
                Diag.put("carplay.navigazione", extras.toString());
            }
        }

        @Override
        public void onExtrasChanged(Bundle extras) {
            if (extras != null && extras.containsKey("IS_TBT_ACTIVE")) tbt = extras;
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            post(MediaClient.this::poll);
        }

        @Override
        public void onSessionDestroyed() {
            remote.retry(5000);
        }
    };
}
