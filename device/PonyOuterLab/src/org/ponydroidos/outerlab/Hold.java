/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * K10v: the side key held in the launcher. Two fields at the bottom fill up one after the other, and letting go does
 * what the lit one says: the first after the usual hold time, the second MORE ms later. Let go earlier: a tap.
 */
final class Hold {
    static final int MORE = 800, SHOW = 130;   // a tap is over before the bar shows
    static final int ELASTIC = 0, SMOOTH = 1, BLOCKS = 2, PLAIN = 3;
    final long since; final int first, style; final String one, two; final Typeface font; final float size;

    /** The bar that fills while the key is held. */
    Hold(long since, int first, int style, String one, String two, Typeface font, float size) {
        this.since = since; this.first = Math.max(SHOW + 1, first); this.style = style; this.one = one; this.two = two; this.font = font; this.size = size;
    }

    /** 0: still a tap, 1: the first field, 2: the second. */
    int stage(long held) { return held < first ? 0 : held < first + MORE ? 1 : 2; }

    /** Shoots past 1 and swings back, settled after a quarter of a second. */
    static float spring(float ms) { if (ms <= 0) return 0; double x = ms / 1000; return (float) (1 - Math.exp(-14 * x) * Math.cos(28 * x)); }

    /** Draws the bar for how long it has been held. */
    void draw(Canvas c, Paint p, long now) {
        long held = now - since; if (held < SHOW) return;
        final int W = Scenes.W, H = Scenes.H; int st = stage(held);
        float up = style == ELASTIC ? spring(held - SHOW) : style == SMOOTH ? Math.min(1, (held - SHOW) / 120f) : 1;
        float y = H - 14 * up, a = (held - SHOW) / (float) (first - SHOW), b = (held - first) / (float) MORE, mid = Math.round(W * .56f);
        p.reset(); p.setAntiAlias(false); p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); c.drawRect(0, y - 2, W, H, p);
        field(c, p, one, 0, mid - 1, y, a, st == 1, held - first); field(c, p, two, mid + 1, W, y, b, st == 2, held - first - MORE);
    }

    /** One part of the bar with its text. */
    private void field(Canvas c, Paint p, String t, float l, float r, float y, float full, boolean lit, long since) {
        final int H = Scenes.H; float pop = lit && style == ELASTIC ? 4 * (float) (Math.exp(-since / 90.0) * Math.cos(since / 32.0)) : 0; y = Math.round(y - pop);
        boolean over = full >= 1 && !lit; float f = over ? 0 : Math.max(0, Math.min(1, full)); if (style == BLOCKS) f = (float) Math.floor(f * 6) / 6;
        float x = Math.round(l + (r - l) * f);
        p.setColor(Color.WHITE); c.drawRect(l, y, r, H, p); p.setColor(Color.BLACK); c.drawRect(l + 1, y + 1, r - 1, H - 1, p);
        Scenes.text(p, font, size); float tx = Math.round((l + r - p.measureText(t)) / 2), ty = Math.round((y + H) / 2 + size * .36f);
        c.drawText(t, tx, ty, p);
        if (x > l) {   // the full part: the same, the other way round
            c.save(); c.clipRect(l, y, x, H); p.setColor(Color.WHITE); c.drawRect(l, y, x, H, p); p.setColor(Color.BLACK); c.drawText(t, tx, ty, p); c.restore();
        }
    }
}
