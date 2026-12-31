// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.3 (punto 4, ALLEGATO 2): valore di Settings.Global mg4_tema scritto dal launcher. Senza Android, provata (V103Check). */
public final class TemaRule {
    private TemaRule() {}

    /** «giorno» / «notte» se il launcher decide (tema noto, home nostra, niente officina), altrimenti «». */
    public static String value(boolean known, boolean day, boolean homeOurs, boolean officina) {
        if (!known || !homeOurs || officina) return "";
        return day ? "giorno" : "notte";
    }
}
