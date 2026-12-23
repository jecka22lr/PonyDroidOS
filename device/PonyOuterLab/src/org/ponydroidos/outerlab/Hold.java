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
    static final int CALM = 250, CALM_MORE = 1400;   // K10y: inside an applet a hold takes a little longer, and there is more time to let go before Close
    static final int ELASTIC = 0, SMOOTH = 1, BLOCKS = 2, PLAIN = 3;
    final long since; final int first, more, style; final String one, two; final Typeface font; final float size;

    /** The bar that fills while the key is held. */
    Hold(long since, int first, int more, int style, String one, String two, Typeface font, float size) {
        this.since = since; this.first = Math.max(SHOW + 1, first); this.more = more; this.style = style; this.one = one; this.two = two; this.font = font; this.size = size;
    }

    /** 0: still a tap, 1: the first field, 2: the second. */
    int stage(long held) { return held < first ? 0 : held < first + more ? 1 : 2; }

    /** Shoots past 1 and swings back, settled after a quarter of a second. */
    static float spring(float ms) { if (ms <= 0) return 0; double x = ms / 1000; return (float) (1 - Math.exp(-14 * x) * Math.cos(28 * x)); }

    /** K10y: a short free stretch, then the two fields. Where the bar has got to is what letting go does; in the free stretch that is nothing more than a tap. */
    static final int FREE = 22;

    /** Draws the bar for how long it has been held. */
    void draw(Canvas c, Paint p, long now) {
        long held = now - since; if (held < SHOW) return;
        final int W = Scenes.W, H = Scenes.H; int st = stage(held);
        float up = style == ELASTIC ? spring(held - SHOW) : style == SMOOTH ? Math.min(1, (held - SHOW) / 120f) : 1;
        float y = H - 14 * up; int mid = (FREE + W) / 2;
        p.reset(); p.setAntiAlias(false); p.setStyle(Paint.Style.FILL); p.setColor(Color.BLACK); c.drawRect(0, y - 2, W, H, p);
        // the free stretch: a thin line on its way to the first field
        float free = steps((held - SHOW) / (float) (first - SHOW), 4), m = Math.round(y + 7);
        p.setColor(Color.WHITE); for (int x = 1; x < FREE - 2; x += 4) c.drawRect(x, m, x + 1, m + 1, p);
        c.drawRect(1, m - 1, 1 + (FREE - 3) * free, m + 2, p);
        field(c, p, one, FREE, mid - 1, y, st == 1, held - first, steps((held - first) / (float) more, 6));
        field(c, p, two, mid, W, y, st == 2, held - first - more, 0);
    }

    /** 0 to 1, in jumps when the bar is set to blocks. */
    private float steps(float f, int n) { f = Math.max(0, Math.min(1, f)); return style == BLOCKS ? (float) Math.floor(f * n) / n : f; }

    /** One field with its text. Lit: letting go now does this. The dark line along its bottom runs towards the next one. */
    private void field(Canvas c, Paint p, String t, float l, float r, float y, boolean lit, long since, float on) {
        final int H = Scenes.H; float pop = lit && style == ELASTIC ? 4 * (float) (Math.exp(-since / 90.0) * Math.cos(since / 32.0)) : 0; y = Math.round(y - pop);
        p.setColor(Color.WHITE); c.drawRect(l, y, r, H, p);
        if (!lit) { p.setColor(Color.BLACK); c.drawRect(l + 1, y + 1, r - 1, H - 1, p); }
        else if (on > 0) { p.setColor(Color.BLACK); c.drawRect(l + 1, H - 2, l + 1 + Math.round((r - l - 2) * on), H - 1, p); }
        Scenes.text(p, font, size); p.setColor(lit ? Color.BLACK : Color.WHITE);
        c.drawText(t, Math.round((l + r - p.measureText(t)) / 2), Math.round((y + H) / 2 + size * .36f) - (lit ? 1 : 0), p);
    }
}
