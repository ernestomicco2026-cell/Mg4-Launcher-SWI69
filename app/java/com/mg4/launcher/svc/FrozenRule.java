// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/**
 * 1.0.2 aggiunta (punto M): quando rianimare l'app nel riquadro. Immagine ferma da più di 20 s, auto in marcia (oltre
 * 5 km/h: da ferma una mappa può restare immobile davvero) e almeno 30 s dall'ultima rianimazione. Senza Android.
 */
public final class FrozenRule {
    private FrozenRule() {}

    public static final long FROZEN_MS = 20_000, GAP_MS = 30_000;
    public static final float MOVING_KMH = 5f;

    public static boolean revive(long now, long lastFrameAt, long lastRevive, float kmh) {
        if (lastFrameAt < 0 || Float.isNaN(kmh) || kmh < MOVING_KMH) return false;
        if (now - lastFrameAt <= FROZEN_MS) return false;
        return lastRevive < 0 || now - lastRevive >= GAP_MS;
    }
}
