// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.vibration;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A pattern as a picture: bars as long as they last and as high as they are strong. */
final class Strip extends View {
    private final Paint p = new Paint(); private int[] n = {}; private int whole = 1, line;
    /** Draws a vibration: long is wide, strong is high. */
    Strip(Context c) { super(c); }
    /** Another vibration to draw. */
    void set(String parts, int colour, int line) { n = parts == null ? new int[0] : Pattern.numbers(parts); whole = 0; for (int i = 0; i < n.length; i += 2) whole += n[i]; whole = Math.max(whole, 1); p.setColor(colour); this.line = line; invalidate(); }
    /** At least this long, so the picture doesn't jump while it is being made. */
    void atLeast(int ms) { whole = Math.max(whole, ms); invalidate(); }
    /** Draws it. */
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), x = 0; int col = p.getColor(); p.setColor(line); c.drawRect(0, h - 1, w, h, p); p.setColor(col);
        for (int i = 0; i < n.length; i += 2) { float y = x + w * n[i] / whole; if (n[i + 1] > 0) c.drawRect(x, h - h * (.25f + .75f * n[i + 1] / 255), Math.max(y, x + 2), h, p); x = y; }
    }
}
