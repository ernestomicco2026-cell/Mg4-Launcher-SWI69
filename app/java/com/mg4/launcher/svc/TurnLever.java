// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Leva delle frecce ascoltata come avviso del CarService (1.0.1, punto 5: scritta da capo con codice nostro; l'idea
 * di ascoltare l'avviso invece di interrogare la proprietà a giro è di lukeet332, PR #61).
 *
 * <p>Come funziona: ci si collega a {@code android.car.Car}, si prende il gestore «lamp» e gli si dà un ascoltatore
 * costruito al volo (le classi dell'auto non sono nel nostro android.jar, quindi tutto passa per riflessione).
 * Dell'avviso interessa una sola proprietà, la posizione della leva ({@link #LEVER_PROPERTY}); il valore va al
 * destinatario sul thread principale. Se qualcosa manca, {@link #live()} resta falso e l'IndicatorCam continua col
 * controllo a giro della proprietà di sistema.</p>
 *
 * <p>Una sola sessione alla volta: {@link #listen} ne apre una nuova (chiudendo la vecchia), {@link #quit} la chiude.
 * Ogni sessione ha il suo numero: un collegamento che arriva tardi, a sessione già chiusa, si scarta da solo.</p>
 */
public final class TurnLever {

    /** Proprietà del CarLampManager con la posizione della leva (0 spenta, 1 sinistra, 2 destra, 3 emergenza). */
    public static final int LEVER_PROPERTY = 0x21409326;

    /** Chi riceve la posizione della leva, sempre sul thread principale. */
    public interface Receiver {
        void lever(int position);
    }

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Object GUARD = new Object();
    private static Handler worker;

    /** Stato di una sessione: tutto quello che serve per chiuderla. */
    private static final class Session {
        final int id;
        final Context ctx;
        volatile Receiver receiver;
        Object carConn, lampMgr, listener;
        Class<?> listenerType;
        volatile boolean hooked;

        Session(int id, Context ctx, Receiver receiver) {
            this.id = id;
            this.ctx = ctx;
            this.receiver = receiver;
        }
    }

    private static Session current;
    private static int lastId;

    private TurnLever() {
    }

    /** Apre la sessione (o aggiorna il destinatario se è già aperta). Il collegamento avviene su un thread a parte. */
    public static void listen(Context context, Receiver receiver) {
        Session s;
        synchronized (GUARD) {
            if (current != null) {
                current.receiver = receiver;
                return;
            }
            s = new Session(++lastId, context.getApplicationContext(), receiver);
            current = s;
        }
        background().post(() -> open(s));
    }

    /** Chiude la sessione: toglie l'ascoltatore e scollega il CarService. Il destinatario non riceve più nulla. */
    public static void quit() {
        Session s;
        synchronized (GUARD) {
            s = current;
            current = null;
        }
        if (s == null) return;
        s.receiver = null;
        s.hooked = false;
        background().post(() -> close(s));
    }

    /** Vero quando l'avviso della leva è agganciato e arrivano gli eventi. */
    public static boolean live() {
        synchronized (GUARD) {
            return current != null && current.hooked;
        }
    }

    // ---- collegamento -----------------------------------------------------------------------------------------------

    private static Handler background() {
        synchronized (GUARD) {
            if (worker == null) {
                HandlerThread t = new HandlerThread("leva-frecce");
                t.setDaemon(true);
                t.start();
                worker = new Handler(t.getLooper());
            }
            return worker;
        }
    }

    private static boolean stillCurrent(Session s) {
        synchronized (GUARD) {
            return current == s;
        }
    }

    private static void open(Session s) {
        if (!stillCurrent(s)) return;
        try {
            Class<?> car = Class.forName("android.car.Car");
            ServiceConnection link = new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName name, IBinder service) {
                    background().post(() -> hook(s));
                }

                @Override
                public void onServiceDisconnected(ComponentName name) {
                    s.hooked = false;
                    if (stillCurrent(s)) Diag.put("indicatore.eventi", "CarService scollegato · si torna al controllo a giro");
                }
            };
            Object conn = car.getMethod("createCar", Context.class, ServiceConnection.class).invoke(null, s.ctx, link);
            if (conn == null) throw new IllegalStateException("createCar ha dato null");
            s.carConn = conn;
            if (!stillCurrent(s)) {
                close(s);
                return;
            }
            car.getMethod("connect").invoke(conn);
        } catch (Throwable t) {
            Diag.put("indicatore.eventi", "non disponibile · " + reason(t) + " · si resta sul controllo a giro");
        }
    }

    private static void hook(Session s) {
        if (!stillCurrent(s) || s.hooked || s.carConn == null) return;
        try {
            Object mgr = s.carConn.getClass().getMethod("getCarManager", String.class).invoke(s.carConn, "lamp");
            if (mgr == null) throw new IllegalStateException("gestore lamp assente");
            Class<?> type = Class.forName("android.car.hardware.CarLampManager$CarLampEventCallback");
            Object listener = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                    (self, m, args) -> onCall(s, self, m, args));
            mgr.getClass().getMethod("registerCallback", type).invoke(mgr, listener);
            s.lampMgr = mgr;
            s.listener = listener;
            s.listenerType = type;
            if (!stillCurrent(s)) {
                close(s);
                return;
            }
            s.hooked = true;
            Diag.put("indicatore.eventi", "agganciato · CarLampManager 0x" + Integer.toHexString(LEVER_PROPERTY));
        } catch (Throwable t) {
            Diag.put("indicatore.eventi", "non disponibile · " + reason(t) + " · si resta sul controllo a giro");
        }
    }

    /** Tutte le chiamate all'ascoltatore passano di qui: si risponde ai metodi di Object e si legge solo la leva. */
    private static Object onCall(Session s, Object self, Method m, Object[] args) throws Exception {
        String name = m.getName();
        if (m.getDeclaringClass() == Object.class) {
            switch (name) {
                case "hashCode":
                    return System.identityHashCode(self);
                case "equals":
                    return args != null && args.length == 1 && args[0] == self;
                default:
                    return "TurnLever#" + s.id;
            }
        }
        if (!"onChangeEvent".equals(name) || args == null || args.length == 0 || args[0] == null) return null;
        Object event = args[0];
        Object prop = event.getClass().getMethod("getPropertyId").invoke(event);
        if (!(prop instanceof Integer) || (Integer) prop != LEVER_PROPERTY) return null;
        Object value = event.getClass().getMethod("getValue").invoke(event);
        if (value instanceof Integer) hand(s, (Integer) value);
        return null;
    }

    /** Porta la posizione sul thread principale, solo se la sessione è ancora quella aperta. */
    private static void hand(Session s, int position) {
        if (s.receiver == null) return;
        UI.post(() -> {
            Receiver r = s.receiver;
            if (r != null && stillCurrent(s)) r.lever(position);
        });
    }

    private static void close(Session s) {
        Object mgr = s.lampMgr, listener = s.listener, conn = s.carConn;
        Class<?> type = s.listenerType;
        s.lampMgr = null;
        s.listener = null;
        s.listenerType = null;
        s.carConn = null;
        if (mgr != null && listener != null && type != null) {
            try {
                mgr.getClass().getMethod("unregisterCallback", type).invoke(mgr, listener);
            } catch (Throwable ignored) {
                // il servizio può essere già andato: nulla da togliere
            }
        }
        if (conn != null) {
            try {
                conn.getClass().getMethod("disconnect").invoke(conn);
            } catch (Throwable ignored) {
                // già scollegato
            }
        }
    }

    private static String reason(Throwable t) {
        Throwable c = t;
        while (c instanceof InvocationTargetException && c.getCause() != null) c = c.getCause();
        String msg = c.getMessage();
        if (msg != null && msg.length() > 80) msg = msg.substring(0, 80);
        return c.getClass().getSimpleName() + (msg == null || msg.isEmpty() ? "" : " (" + msg + ")");
    }
}
