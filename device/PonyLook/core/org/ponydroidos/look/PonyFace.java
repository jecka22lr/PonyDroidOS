// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.io.File;
import java.util.Calendar;
import java.util.Locale;

/**
 * A clock for the lock screen. Most are strips of equal cells: 0 to 9 and the colon or stroke, the days from Monday. HANDS and MONTH are drawn, OWN is text in a font people brought.
 * Size, place, colour, date and a line of words are people's own to choose, for every clock.
 */
public final class PonyFace {
    /** Which clock is on, where they are, and what people changed about it: size, place, colour, date, words. */
    public static final String KEY = "pony_clock", PLACE = "/product/media/ponythemes/standby/", FIRST = "sh06a", CHANGES = "pony_clock_own";
    public static final String HANDS = "hands", MONTH = "month", PLAIN = "plain", OWN = "own", FONT = "/data/ponythemes/clock.ttf";
    private static final float[] SIZES = {.8f, 1, 1.3f};
    private static final float LEFT = 18;
    private final String id, words; private final int size, place; private final Integer own; private final boolean dated;
    private final Bitmap time, date, day; private final Typeface font;
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG); private final Rect from = new Rect(); private final RectF to = new RectF();

    public PonyFace(Context c, String id) {
        String[] o = changes(c); size = number(o[0], 1); place = number(o[1], 0); own = o[2].isEmpty() ? null : (Integer) (number16(o[2]) | 0xFF000000); dated = !o[3].equals("0"); words = o[4];
        this.id = id; time = figures(id, "time"); date = figures(id, "date"); day = figures(id, "day"); if (own != null && !id.equals("glass") && !id.equals("flap")) pic.setColorFilter(new PorterDuffColorFilter(own, PorterDuff.Mode.MULTIPLY));
        Typeface f = Typeface.DEFAULT_BOLD; if (OWN.equals(id)) try { f = Typeface.createFromFile(FONT); } catch (RuntimeException e) { android.util.Log.w("PonyFace", "font", e); } font = f;
    }
    /** The one that is on; the first one when it is gone. */
    public static String chosen(Context c) {
        String s = Settings.System.getString(c.getContentResolver(), KEY);
        return s != null && (HANDS.equals(s) || MONTH.equals(s) || PLAIN.equals(s) || OWN.equals(s) || new File(PLACE + s + "_time.webp").exists()) ? s : FIRST;
    }
    /** Always five texts; an empty one is not changed. */
    public static String[] changes(Context c) { String s = Settings.System.getString(c.getContentResolver(), CHANGES); String[] p = (s == null ? "" : s).split(",", 5); return p.length == 5 ? p : new String[]{"", "", "", "", ""}; }
    private static int number(String s, int none) { return s.length() == 1 && s.charAt(0) >= '0' && s.charAt(0) <= '2' ? s.charAt(0) - '0' : none; }
    private static int number16(String s) { try { return Integer.parseInt(s, 16); } catch (NumberFormatException e) { return 0xFFFFFF; } }
    private static Bitmap figures(String id, String what) { return BitmapFactory.decodeFile(PLACE + id + "_" + what + ".webp"); }

    /** Where the time stands: below top with all that is above it, at low, or between. */
    public float base(float top, float low, float u) {
        float high = top + (high(u) + (words.isEmpty() ? 0 : 23 * u)) * SIZES[size];
        return place == 0 ? low : place == 1 ? (high + low) / 2 : high; }

    /** Date, day and time, the time standing on base. u is a 320th of the width. */
    public void draw(Context a, Canvas c, float u, float base, int colour) {
        if (own != null) colour = own;
        float z = SIZES[size]; if (z > 1) z = Math.min(z, (308 - LEFT) * u / (face(a, new Canvas(), u, base, colour) - LEFT * u));   // a canvas that shows nothing: only for the width
        c.save(); c.scale(z, z, LEFT * u, base); face(a, c, u, base, colour);
        if (!words.isEmpty()) { pen(16 * u, colour); c.drawText(android.text.TextUtils.ellipsize(words, new android.text.TextPaint(ink), 284 * u, android.text.TextUtils.TruncateAt.END).toString(), LEFT * u, base - high(u) - 5 * u, ink); }
        c.restore();
    }
    /** How high it is above base. */
    private float high(float u) {
        if (time != null) return time.getHeight() * u / 1.5f + (!dated ? 0 : date == null ? 22 * u : date.getHeight() == time.getHeight() ? 0 : date.getHeight() * u / 1.5f + 2 * u);
        return (HANDS.equals(id) ? 98 : MONTH.equals(id) ? 122 : 46) * u + (dated && OWN.equals(id) ? 22 * u : 0);
    }
    /** Gives where it ends on the right. */
    private float face(Context a, Canvas c, float u, float base, int colour) {
        boolean h24 = DateFormat.is24HourFormat(a); Calendar now = Calendar.getInstance(); float s = u / 1.5f, x = LEFT * u;
        String clock = DateFormat.format(h24 ? "kk:mm" : "h:mm", now).toString(), half = h24 ? "" : DateFormat.format("a", now).toString();
        String words = !dated ? "" : DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd"), now).toString();
        if (HANDS.equals(id)) { hands(c, u, x + 48 * u, base - 48 * u, colour, now); pen(20 * u, colour); c.drawText(words, x + 110 * u, base - 42 * u, ink); return x + 110 * u + ink.measureText(words); }
        if (MONTH.equals(id)) return month(c, u, base, colour, now, clock);
        if (time == null) {
            boolean mine = OWN.equals(id); pen((mine ? 60 : 50) * u, colour); ink.setTypeface(font); c.drawText(clock, x, base, ink); float end = x + ink.measureText(clock) + 6 * u;
            pen(18 * u, colour); if (mine) c.drawText(words, x, base - 50 * u, ink); else half += "  " + words; c.drawText(half, end, base, ink); return end + ink.measureText(half);
        }
        boolean line = date != null && date.getHeight() == time.getHeight(); float y = base - time.getHeight() * s;   // figures as tall as the time's stand beside it, as on the SH-06A
        if (dated) {
            if (date == null) { pen(18 * u, colour); c.drawText(words, x + 2 * u, y - 4 * u, ink); }
            else {
                float top = line ? y : y - date.getHeight() * s - 2 * u, end = figures(c, date, DateFormat.format("MM/dd", now).toString(), x, top, s) + 6 * s;
                if (day != null) { int w = day.getWidth() / 7; figure(c, day, w, (now.get(Calendar.DAY_OF_WEEK) + 5) % 7, end, top + (date.getHeight() - day.getHeight()) * s / 2, s); end += (w + 4) * s; }
                if (line) x = end;
            }
        }
        x = figures(c, time, clock, x, y, s); if (!h24) { pen(13 * u, colour); c.drawText(half, x + 2 * u, base, ink); x += 24 * u; } return x;
    }
    /** Figures beside each other; gives where they end. */
    private float figures(Canvas c, Bitmap b, String text, float x, float y, float s) {
        int w = b.getWidth() / 11; for (char k : text.toCharArray()) { boolean mark = k < '0' || k > '9'; figure(c, b, w, mark ? 10 : k - '0', x, y, s); x += w * (mark ? .48f : .92f) * s; } return x;
    }
    private void figure(Canvas c, Bitmap b, int w, int n, float x, float y, float s) {
        from.set(n * w, 0, n * w + w, b.getHeight()); to.set(x, y, x + w * s, y + b.getHeight() * s); c.drawBitmap(b, from, to, pic);
    }
    /** A round dial with two hands, as many phones of 2006 had on their standby screen. */
    private void hands(Canvas c, float u, float x, float y, int colour, Calendar now) {
        pen(10 * u, colour); ink.setStyle(Paint.Style.FILL); int back = PonyLook.on(colour); ink.clearShadowLayer(); ink.setColor(back & 0xFFFFFF | 0x70000000); c.drawCircle(x, y, 47 * u, ink);
        ink.setColor(colour); ink.setStyle(Paint.Style.STROKE); ink.setStrokeWidth(2.5f * u); c.drawCircle(x, y, 47 * u, ink); ink.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 12; i++) hand(c, x, y, i * 30, (i % 3 == 0 ? 35 : 39) * u, 41.5f * u, (i % 3 == 0 ? 3.2f : 1.6f) * u);
        int m = now.get(Calendar.MINUTE); hand(c, x, y, now.get(Calendar.HOUR) * 30 + m / 2f, -5 * u, 23 * u, 5 * u); hand(c, x, y, m * 6, -7 * u, 35 * u, 3 * u); ink.setStyle(Paint.Style.FILL); c.drawCircle(x, y, 4 * u, ink);
    }
    private void hand(Canvas c, float x, float y, float turn, float a, float b, float wide) { ink.setStrokeWidth(wide); double t = Math.toRadians(turn - 90); float p = (float) Math.cos(t), q = (float) Math.sin(t); c.drawLine(x + p * a, y + q * a, x + p * b, y + q * b, ink); }
    /** The month on a sheet beside the time, the calendar standby screen. */
    private float month(Canvas c, float u, float base, int colour, Calendar now, String clock) {
        float x = LEFT * u, h = 33 * u, left = 150 * u, cw = 21 * u, ch = 16 * u, top = base - 118 * u; ink.clearShadowLayer(); ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xD8FFFFFF); c.drawRoundRect(left - 4 * u, top, left + 7 * cw + 4 * u, base + 2 * u, 4 * u, 4 * u, ink);
        ink.setTypeface(Typeface.DEFAULT_BOLD); ink.setTextSize(11.5f * u); ink.setTextAlign(Paint.Align.CENTER); Calendar d = (Calendar) now.clone(); int today = now.get(Calendar.DAY_OF_MONTH), first = d.getFirstDayOfWeek(); d.set(Calendar.DAY_OF_MONTH, 1); int skip = (d.get(Calendar.DAY_OF_WEEK) - first + 7) % 7;
        String[] names = new java.text.DateFormatSymbols().getShortWeekdays();
        for (int i = 0; i < 7; i++) { int w = (first - 1 + i) % 7 + 1; ink.setColor(sheet(w)); c.drawText(names[w].substring(0, names[w].offsetByCodePoints(0, 1)), left + cw * (i + .5f), top + 13 * u, ink); }
        for (int n = 1; n <= d.getActualMaximum(Calendar.DAY_OF_MONTH); n++) {
            int at = skip + n - 1, w = (first - 1 + at) % 7 + 1; float cx = left + cw * (at % 7 + .5f), cy = top + 19 * u + ch * (at / 7);
            if (n == today) { ink.setColor(0xFF2F6FC0); c.drawRoundRect(cx - 9.5f * u, cy + .5f * u, cx + 9.5f * u, cy + 15.5f * u, 2 * u, 2 * u, ink); }
            ink.setColor(n == today ? 0xFFFFFFFF : sheet(w)); c.drawText(String.valueOf(n), cx, cy + 12.3f * u, ink);
        }
        ink.setTextAlign(Paint.Align.LEFT); pen(h, colour); PonyDigits.draw(c, ink, clock, x - 3 * u, base - h, h, colour);
        if (dated) { pen(17 * u, colour); c.drawText(DateFormat.format("yyyy", now).toString(), x, base - h - 30 * u, ink); c.drawText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd"), now).toString(), x, base - h - 10 * u, ink); }
        return left + 7 * cw + 4 * u;
    }
    private static int sheet(int w) { return w == Calendar.SUNDAY ? 0xFFC62828 : w == Calendar.SATURDAY ? 0xFF1557B0 : 0xFF263238; }
    /** Text on a photo needs a shadow. */
    private void pen(float size, int colour) { ink.setStyle(Paint.Style.FILL); ink.setTypeface(Typeface.DEFAULT_BOLD); ink.setTextSize(size); ink.setColor(colour); ink.setShadowLayer(size / 6, 0, 0, Color.luminance(colour) > .3f ? 0xC0000000 : 0xC0FFFFFF); }
}
