// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.svc;

/** 1.0.3 (punto 7, issue SWI69 #25): la barra in basso ripete la musica? Senza Android, provata (V103Check). */
public final class BarMusicRule {
    private BarMusicRule() {}

    /** true = la barra non mostra il mini-player (opzione «Solo se non è già nella home» e musica già nella home). */
    public static boolean hideBarMusic(boolean always, boolean miniInBar, boolean homeShowsMusic) {
        return !always && miniInBar && homeShowsMusic;
    }
}
