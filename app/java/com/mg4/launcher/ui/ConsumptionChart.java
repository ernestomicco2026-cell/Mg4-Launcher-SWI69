// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import com.mg4.launcher.L;
import com.mg4.launcher.R;
import com.mg4.launcher.svc.ConsumptionLog;
import com.mg4.launcher.svc.ConsumptionMath;
import com.mg4.launcher.svc.Diag;

/**
 * 1.0.3 (punto 5B): grafico dei consumi, dall'idea e dal codice della PR #86 di rocchellid, adattato alle decisioni di
 * Ernesto: scala fissa da −10 a 30 kWh/100 km, linea dello zero in evidenza, la parte sotto lo zero (recupero in
 * frenata) col verde della batteria semitrasparente, sotto «dall'accensione · media X kWh/100 km». Colori della palette
 * giorno/notte, ridisegno al più 2 volte al secondo (solo se visibile).
 */
final class ConsumptionChart extends View {
    /** Dove sta: al posto della figura dell'auto, striscia nel pannello Media, scheda «Consumi» intera. */
    static final int CAR = 0, MEDIA = 1, TAB = 2;
    private final Theme t;
    private final int style;
    private final boolean compact;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path(), up = new Path(), down = new Path();
    private boolean logged;

    ConsumptionChart(Context c, Theme t, int style) {
        super(c);
        this.t = t;
        this.style = style;
        this.compact = style == MEDIA;
        setContentDescription(L.s(R.string.chart_title));
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas cv) {
        ConsumptionMath m = ConsumptionLog.DATA;
        float w = getWidth(), h = getHeight();
        boolean tab = style == TAB;
        float headH = tab ? dp(96) : 0;
        float textH = tab ? 0 : dp(compact ? 22 : 30), axisW = dp(compact ? 30 : tab ? 48 : 40);
        float left = dp(4), right = w - axisW, top = headH + dp(compact ? 6 : 10), bottom = h - textH - dp(compact ? 4 : 8);
        if (tab) header(cv, m.average(), left);
        if (right <= left || bottom <= top) return;

        // linee della griglia (−10, 10, 20, 30) e valori sull'asse
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor((t.sub & 0x00FFFFFF) | 0x55000000);
        p.setPathEffect(new DashPathEffect(new float[]{dp(3), dp(6)}, 0));
        for (float g = ConsumptionMath.MIN; g <= ConsumptionMath.MAX; g += 10) {
            if (g == 0) continue;
            float y = top + ConsumptionMath.y01(g) * (bottom - top);
            cv.drawLine(left, y, right, y, p);
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.sub);
        p.setTextSize(dp(compact ? 12 : tab ? 17 : 14));
        p.setTextAlign(Paint.Align.LEFT);
        for (float g = ConsumptionMath.MIN; g <= ConsumptionMath.MAX; g += 10) {
            float y = top + ConsumptionMath.y01(g) * (bottom - top);
            cv.drawText(String.valueOf((int) g), right + dp(6), y + dp(4), p);
        }

        // curva: punti degli ultimi 10 minuti, da destra (adesso) verso sinistra
        float zero = top + ConsumptionMath.y01(0) * (bottom - top);
        line.reset();
        up.reset();
        down.reset();
        int n = m.count();
        float step = (right - left) / (ConsumptionMath.POINTS - 1);
        boolean drawing = false;
        float px = 0, py = 0, sx = 0;
        for (int i = 0; i < n; i++) {
            float v = m.value(i);
            if (Float.isNaN(v)) {
                if (drawing) close(px, sx, zero);
                drawing = false;
                continue;
            }
            float x = right - (n - 1 - i) * step, y = top + ConsumptionMath.y01(v) * (bottom - top);
            if (drawing) {
                line.cubicTo(px + step / 2, py, x - step / 2, y, x, y);
                up.cubicTo(px + step / 2, py, x - step / 2, y, x, y);
            } else {
                line.moveTo(x, y);
                up.moveTo(x, zero);
                up.lineTo(x, y);
                sx = x;
            }
            drawing = true;
            px = x;
            py = y;
        }
        if (drawing) close(px, sx, zero);
        // sopra lo zero (consumo): grigio leggero; sotto lo zero (recupero): verde della batteria semitrasparente
        cv.save();
        cv.clipRect(left, top, right, zero);
        p.setStyle(Paint.Style.FILL);
        p.setColor((t.sub & 0x00FFFFFF) | 0x33000000);
        cv.drawPath(up, p);
        cv.restore();
        cv.save();
        cv.clipRect(left, zero, right, bottom);
        p.setColor((t.battery & 0x00FFFFFF) | 0x80000000);
        cv.drawPath(up, p);
        cv.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.5f));
        p.setColor(t.text);
        cv.drawPath(line, p);

        // linea dello zero in evidenza
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.text);
        cv.drawRect(left, zero - dp(1.2f), right, zero + dp(1.2f), p);

        // sotto: dall'accensione · media
        float avg = m.average();
        String avgTxt = Float.isNaN(avg) ? "—" : String.format(L.locale(), "%.1f", avg);
        if (!tab) {
            p.setColor(t.sub);
            p.setTextSize(dp(compact ? 14 : 17));
            p.setTextAlign(Paint.Align.LEFT);
            cv.drawText(L.f(R.string.chart_since_on, avgTxt), left, h - dp(compact ? 6 : 8), p);
        }
        if (!logged) {
            logged = true;
            ConsumptionLog.drawn = "grafico disegnato " + (tab ? "nella scheda Consumi" : compact ? "nel pannello Media" : "nel riquadro dell'auto")
                    + " · scala fissa −10…30 kWh/100 km · punti " + n + " · media " + avgTxt;
            ConsumptionLog.verify();   // 1.0.4: con i punti vuoti in marcia
        }
        if (isShown()) postInvalidateDelayed(500);   // al più 2 volte al secondo
    }

    /** Scheda «Consumi»: in alto il consumo di adesso (da fermo la potenza) e sotto la media dall'accensione. */
    private void header(Canvas cv, float avg, float x) {
        float kw = ConsumptionLog.nowKw, kmh = ConsumptionLog.nowKmh;
        String now;
        if (!Float.isNaN(kw) && !Float.isNaN(kmh) && kmh >= 3) now = String.format(L.locale(), "%.1f kWh/100 km", kw / kmh * 100f);
        else if (!Float.isNaN(kw)) now = String.format(L.locale(), "%.1f kW", Math.abs(kw) < 0.05f ? 0f : kw);
        else now = "—";
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(t.sub);
        p.setTextSize(dp(17));
        cv.drawText(L.s(R.string.chart_now), x, dp(20), p);
        p.setColor(t.text);
        p.setTextSize(dp(40));
        p.setFakeBoldText(true);
        cv.drawText(now, x, dp(62), p);
        p.setFakeBoldText(false);
        p.setColor(t.sub);
        p.setTextSize(dp(19));
        cv.drawText(L.f(R.string.chart_since_on, Float.isNaN(avg) ? "—" : String.format(L.locale(), "%.1f", avg)), x, dp(90), p);
    }

    private void close(float px, float sx, float zero) {
        up.lineTo(px, zero);
        up.lineTo(sx, zero);
        up.close();
    }
}
