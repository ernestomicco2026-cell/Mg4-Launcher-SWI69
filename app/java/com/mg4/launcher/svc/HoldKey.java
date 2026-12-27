// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 (allineamento dei 4 launcher, punto comune 1): chiave delle letture «tenute» di VehicleClient = servizio +
 * codice. Prima era il solo codice: codici uguali di servizi diversi si mescolavano (nella SWI68 77 = cartelli e sedile
 * del guidatore, 53 = abbaglianti automatici e potenza del clima). Senza Android, provata in tests.
 */
public final class HoldKey {
    private HoldKey() {}

    public static long of(int service, int code) {
        return ((long) service << 32) ^ (code & 0xFFFFFFFFL);
    }
}
