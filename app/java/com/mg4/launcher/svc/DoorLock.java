// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Blocco centralizzato dell'auto: proprietà {@code 0x11403800} area {@code 0x01000000} letta dal
 * CarPropertyManager (la stessa della SystemUI originale). L'ascolto è event-driven; se il
 * CarService non permette la sottoscrizione si rilegge nel ciclo veicolo già esistente (2 s).
 * Con gli eventi attivi una rilettura di sicurezza ogni 5 s recupera un eventuale evento perso.
 * La logica delle transizioni sta in {@link DoorLockLogic}. Nessun servizio; con gli eventi
 * attivi resta solo la rilettura di sicurezza ogni 5 s.
 */
public final class DoorLock {
    private static final Object LOCK = new Object();
    private static final DoorLockLogic LOGIC = new DoorLockLogic();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private static CarProps bound;
    private static boolean wasReady, poll, boundLogged;
    private static long nextRead;
    /** SWI69 0.7.5 (punto 7): -1 non ancora controllata, 0 non disponibile (impostazione nascosta), 1 disponibile. */
    private static volatile int avail = -1;
    private static int badReads;
    private static boolean absent;   // proprietà non esposta: non si riprova fino a un nuovo collegamento al CarService
    /** Letture senza un valore valido (0–4) prima di dire «non disponibile» (~10 s col ciclo da 2 s). */
    static final int BAD_READS_MAX = 5;

    public interface Listener {
        void onDoorLock(boolean locked);
    }

    private DoorLock() {}

    public static void add(Listener l) {
        if (l != null && !LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void remove(Listener l) {
        LISTENERS.remove(l);
    }

    /** SWI69 0.7.5: false solo quando si sa che l'auto non espone o non risponde a 0x11403800 (impostazione nascosta). */
    public static boolean available() {
        return avail != 0;
    }

    /** SWI69 0.7.5: testo per il controllo e i log («sì», «non disponibile», «non ancora controllata»). */
    public static String availability() {
        int a = avail;
        return a == 1 ? "disponibile" : a == 0 ? "non disponibile" : "non ancora controllata";
    }

    /**
     * SWI69 0.7.5 (punto 7): esito della prova in sola lettura. Un valore 0–4 → disponibile; proprietà assente o
     * {@link #BAD_READS_MAX} letture di fila senza valore → non disponibile. Mai comandi all'auto.
     */
    static void noteAvailability(boolean has, int raw) {
        int before, now;
        synchronized (LOCK) {
            before = avail;
            absent = !has;
            if (!has) now = 0;
            else if (raw >= 0 && raw <= 4) {
                now = 1;
                badReads = 0;
            } else now = ++badReads >= BAD_READS_MAX && avail != 1 ? 0 : avail;   // 0 → 1 con un valore valido
            avail = now;
        }
        if (now == before) return;
        if (now == 0) Diag.put("porte.stato", "non disponibile · 0x11403800 area 0x01000000 "
                + (has ? "non risponde (" + BAD_READS_MAX + " letture senza valore)" : "non esposta") + " · impostazione «Blocco e sblocco» nascosta");
        else if (now == 1) Diag.put("porte.stato", "disponibile · valore " + raw + " · 0x11403800 area 0x01000000 (sola lettura)");
    }

    public static int state() {
        synchronized (LOCK) {
            return LOGIC.state();
        }
    }

    /** Dal ciclo del VehicleClient: avvia l'ascolto una volta e, se serve, aggiorna a ogni giro. */
    public static void vehicle(CarProps props, boolean ready) {
        if (!ready || props == null) {
            synchronized (LOCK) {
                if (wasReady) {
                    wasReady = false;
                    poll = false;
                    bound = null;
                    boundLogged = false;
                    nextRead = 0;
                    LOGIC.reset();
                }
            }
            return;
        }
        boolean first;
        synchronized (LOCK) {
            if (bound != props) {
                bound = props;
                badReads = 0;   // nuovo CarService: la disponibilità si riprova (tranne nel ramo «assente» che la riscrive)
                if (avail == 0) avail = -1;
                wasReady = false;
                poll = false;
                boundLogged = false;
                nextRead = 0;
                LOGIC.reset();
            }
            first = !wasReady;
            if (first) wasReady = true;
        }
        if (first) {
            boolean live = props.listenVehicleLock(DoorLock::onValue);
            boolean has = props.has(CarProps.VEHICLE_LOCK);
            synchronized (LOCK) {
                poll = !live && has;
            }
            if (!boundLogged) {
                boundLogged = true;
                if (!has) Diag.put("auto.blocco", "proprietà 0x11403800 non esposta da questa auto: nessun jingle");
                else Diag.put("auto.blocco", live ? "ascolto eventi 0x11403800 attivo"
                        : "eventi non disponibili: lettura nel ciclo veicolo (2 s)");
            }
            int raw = props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK);
            if (!has) {
                noteAvailability(false, raw);
                return;
            }
            onValue(raw);   // conta anche la disponibilità (una volta sola)
            nextRead = SystemClock.elapsedRealtime() + 5_000;
        }
        if (avail == 0) {
            // SWI69 0.7.5: non disponibile. Proprietà assente: niente altre letture; senza risposta: si riprova ogni 30 s
            // (il CarService può essere lento all'avvio) e un valore valido la rimette disponibile
            boolean gone;
            synchronized (LOCK) {
                gone = absent;
            }
            long t = SystemClock.elapsedRealtime();
            if (gone || first || t < nextRead) return;
            nextRead = t + 30_000;
            onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
            return;
        }
        boolean fallback;
        long now = SystemClock.elapsedRealtime();
        synchronized (LOCK) {
            fallback = poll;
        }
        if (fallback) {
            if (!first) onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
        } else if (now >= nextRead) {
            nextRead = now + 5_000;
            onValue(props.getIntAreaQuiet(CarProps.VEHICLE_LOCK, CarProps.AREA_VEHICLE_LOCK));
        }
    }

    static void onValue(int raw) {
        if (avail != 1) noteAvailability(true, raw);
        DoorLockLogic.Event ev;
        synchronized (LOCK) {
            ev = LOGIC.update(raw);
        }
        if (ev == DoorLockLogic.Event.NONE) return;
        final boolean locked = ev == DoorLockLogic.Event.LOCKED;
        Diag.put("auto.blocco", (locked ? "bloccate" : "sbloccate") + " · valore " + raw + " · 0x11403800");
        MAIN.post(() -> {
            for (Listener l : LISTENERS) l.onDoorLock(locked);
        });
    }
}
