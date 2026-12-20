// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Chiamate binder "a mano" verso i servizi SAIC: stesso protocollo dei proxy AIDL generati
 * (interface token + argomenti, poi readException + risultato), senza dipendere dalle loro classi.
 */
public final class Rpc {
    private Rpc() {}

    /** Scrive gli argomenti della chiamata nel parcel. */
    public interface Args {
        void write(Parcel p);
    }

    /** Legge il risultato dal parcel di risposta. */
    public interface Reader<T> {
        T read(Parcel p);
    }

    public static final Args NONE = p -> {};

    public static <T> T call(IBinder b, String descriptor, int code, Args args, Reader<T> reader)
            throws RemoteException {
        if (b == null) throw new RemoteException("binder non disponibile");
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        // 0.5.4 (porting della SWI68 1.2.3): nella scatola nera vanno le chiamate al servizio radio e, sulla SWI69, i
        // comandi ai servizi dell'auto (chiamate senza risultato da leggere): servizio, codice, esito, millisecondi
        String box = boxName(descriptor, reader == null);
        long t0 = box != null ? android.os.SystemClock.uptimeMillis() : 0;
        boolean ok = false;
        try {
            data.writeInterfaceToken(descriptor);
            if (args != null) args.write(data);
            b.transact(code, data, reply, 0);
            reply.readException();
            T out = reader == null ? null : reader.read(reply);
            ok = true;
            return out;
        } finally {
            reply.recycle();
            data.recycle();
            if (box != null) BlackBox.call(box, code, ok, android.os.SystemClock.uptimeMillis() - t0);
        }
    }

    private static final String RADIO = "com.android.car.radio.service.IRadioManager";

    /** Nome breve per la scatola nera, null se la chiamata non va scritta (letture dei servizi dell'auto). */
    static String boxName(String descriptor, boolean command) {
        if (RADIO.equals(descriptor)) return "radio";
        if (!command || descriptor == null || !descriptor.startsWith("com.saicmotor.carapi.")) return null;
        return "auto " + descriptor.substring(descriptor.lastIndexOf('.') + 1);
    }

    public static void call(IBinder b, String descriptor, int code, Args args) throws RemoteException {
        call(b, descriptor, code, args, null);
    }

    public static int callInt(IBinder b, String descriptor, int code) throws RemoteException {
        Integer v = call(b, descriptor, code, NONE, Parcel::readInt);
        return v == null ? 0 : v;
    }

    public static float callFloat(IBinder b, String descriptor, int code) throws RemoteException {
        Float v = call(b, descriptor, code, NONE, Parcel::readFloat);
        return v == null ? 0f : v;
    }

    public static boolean callBool(IBinder b, String descriptor, int code) throws RemoteException {
        Integer v = call(b, descriptor, code, NONE, Parcel::readInt);
        return v != null && v != 0;
    }

    public static String callString(IBinder b, String descriptor, int code) throws RemoteException {
        return call(b, descriptor, code, NONE, Parcel::readString);
    }

    public static IBinder callBinder(IBinder b, String descriptor, int code, Args args) throws RemoteException {
        return call(b, descriptor, code, args, Parcel::readStrongBinder);
    }

    /** Legge un Parcelable restituito con la convenzione AIDL (int 0 = null). */
    public static <T> T readNullable(Parcel p, Reader<T> body) {
        return p.readInt() != 0 ? body.read(p) : null;
    }
}
