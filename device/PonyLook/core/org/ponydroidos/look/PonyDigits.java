// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.TextView;

/** Large figures as on the displays of the time: seven strokes each, the dark ones faintly there. Drawn, so they take the colours of any theme. */
public final class PonyDigits extends TextView {
    /** Strokes from the top: across, left, right, across, left, right, across. */
    private static final int[] LIT = {0x77, 0x24, 0x5D, 0x6D, 0x2E, 0x6B, 0x7B, 0x25, 0x7F, 0x6F};
    private static final Path[] STROKE = new Path[7];
    static {   // in a figure 56 wide and 100 high
        float[][] s = {{7, 6, 49}, {6, 7, 49}, {50, 7, 49}, {7, 50, 49}, {6, 51, 93}, {50, 51, 93}, {7, 94, 49}};
        for (int i = 0; i < 7; i++) {
            Path p = STROKE[i] = new Path(); float a = s[i][0], b = s[i][1], e = s[i][2], t = 6;
            if (i % 3 == 0) { p.moveTo(a, b); p.lineTo(a + t, b - t); p.lineTo(e - t, b - t); p.lineTo(e, b); p.lineTo(e - t, b + t); p.lineTo(a + t, b + t); }
            else { p.moveTo(a, b); p.lineTo(a + t, b + t); p.lineTo(a + t, e - t); p.lineTo(a, e); p.lineTo(a - t, e - t); p.lineTo(a - t, b + t); }
            p.close();
        }
    }
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PonyDigits(Context c) { super(c); setSingleLine(); }
    /** TextView itself only draws again once it has a layout, which this one never makes. */
    @Override protected void onTextChanged(CharSequence s, int from, int was, int now) { requestLayout(); invalidate(); }
    private float high() { return getTextSize() * .8f; }
    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(resolveSize((int) Math.ceil(width(getText().toString(), high())) + getPaddingLeft() + getPaddingRight(), w), resolveSize((int) Math.ceil(high() * 1.2f) + getPaddingTop() + getPaddingBottom(), h));
    }
    @Override protected void onDraw(Canvas c) {
        String s = getText().toString(); float h = high(), room = getWidth() - getPaddingLeft() - getPaddingRight(), w = width(s, h); if (w > room) { h *= room / w; w = room; }
        int g = Gravity.getAbsoluteGravity(getGravity(), getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK; float x = getPaddingLeft() + (g == Gravity.CENTER_HORIZONTAL ? (room - w) / 2 : g == Gravity.RIGHT ? room - w : 0);
        draw(c, pen, s, x, getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - h) / 2, h, getCurrentTextColor());
    }

    private static boolean narrow(char k) { return k == ':' || k == '.' || k == ','; }
    private static boolean figure(char k) { return k >= '0' && k <= '9' || k == '-'; }
    /** Letters stand small beside the figures. */
    private static float letter(Paint p, char k) { p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(Character.isLetter(k) ? 45 : 90); return p.measureText(String.valueOf(k)) + 3; }
    public static float width(String s, float h) { Paint p = new Paint(); float w = 0; for (char k : s.toCharArray()) w += narrow(k) ? 24 : figure(k) ? 68 : letter(p, k); return (w + 4) * h / 100; }
    public static void draw(Canvas c, Paint p, String s, float x, float y, float h, int ink) {
        p.setStyle(Paint.Style.FILL); c.save(); c.translate(x + 10 * h / 100, y); c.scale(h / 100, h / 100); c.skew(-.07f, 0);
        for (char k : s.toCharArray()) {
            p.setColor(ink); p.setTextAlign(Paint.Align.LEFT);
            if (narrow(k)) { if (k == ':') { c.drawRect(3, 27, 14, 38, p); c.drawRect(3, 62, 14, 73, p); } else c.drawRect(1, 89, 12, 100, p); c.translate(24, 0); continue; }
            if (!figure(k)) { float w = letter(p, k); c.drawText(String.valueOf(k), 0, Character.isLetter(k) ? 100 : 82, p); c.translate(w, 0); continue; }
            int lit = k == '-' ? 8 : LIT[k - '0'];
            for (int n = 0; n < 7; n++) { p.setColor((lit >> n & 1) != 0 ? ink : ink & 0xFFFFFF | 0x12000000); c.drawPath(STROKE[n], p); }
            c.translate(68, 0);
        }
        c.restore();
    }
}
