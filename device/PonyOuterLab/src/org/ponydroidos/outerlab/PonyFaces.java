package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** PonyDroidOS K7a/K7b: clock faces, the Maximal / Minimal charging screens and the shared scene factories. */
final class PonyFaces {
    static final int W = Scenes.W, H = Scenes.H;

    // ------------------------------------------------------------------ live numbers

    /** Charge time left in ms (-1 unknown), kept up to date by OuterService. */
    static volatile long fullMs = -1;
    /** Accelerometer: lean -1..1 (sideways), slosh 0..1 (shake energy). Only fed while a fluid is on screen. */
    static volatile float lean, slosh;
    /** K7c: a seconds hand on every analog face (Outer Lab switch). */
    static volatile boolean secondsHand;
    /** When a fluid was last drawn (System.currentTimeMillis), so the sensor can stop when nothing shows it. */
    static volatile long fluidAt;

    // ------------------------------------------------------------------ clock faces

    static final String[] FACES = {"Classic", "Seven segment", "Fourteen segment", "Dot matrix", "Terminal",
            "Pixel", "Gothic", "Seconds bar", "Binary", "Full screen", "Analog", "Analog only", "Tape", "Rectangular",
            // K7d
            "Split-flap", "Half and half", "Big seconds", "Odometer", "Words", "Roman", "Tally", "Day progress",
            "Sun path", "Moon phase", "Pong", "Code rain", "Walker", "Typewriter", "Garakei status bar", "Hacker",
            "Week strip", "Matrix", "Garakei standby", "Garakei counters", "Ghost LCD", "Pager", "Kaomoji",
            "Pocket pet", "Boot screen", "Invaders", "Heartbeat", "Radar", "Countdown", "Equalizer", "Warp",
            "Tilt cube"};   // K8r: Tilt cube
    static final String[] FACE_FONTS = {null, "DSEG7-Classic.ttf", "DSEG14-Classic.ttf", "Doto.ttf", "VT323.ttf",
            "Silkscreen.ttf", "DotGothic16.ttf", null, null, null, null, null, null, null,
            "Silkscreen.ttf", "Silkscreen.ttf", "DSEG7-Classic.ttf", "Silkscreen.ttf", "Silkscreen.ttf", "VT323.ttf", null, "VT323.ttf", "Silkscreen.ttf", "VT323.ttf", "Silkscreen.ttf", "VT323.ttf", "Silkscreen.ttf", "VT323.ttf", "DSEG7-Classic.ttf", "VT323.ttf", "DSEG7-Classic.ttf", "VT323.ttf", "DSEG7-Classic.ttf", "DSEG7-Classic.ttf", "DSEG7-Classic.ttf", null, "VT323.ttf", "Silkscreen.ttf", null, "Silkscreen.ttf", "VT323.ttf", "VT323.ttf", "VT323.ttf", null, "VT323.ttf", "DSEG7-Classic.ttf"};   // K7d, K8r
    /** The fonts we ship, shown first in the font gallery. */
    static final String[] BUNDLED = {"DSEG7-Classic.ttf", "DSEG14-Classic.ttf", "Doto.ttf", "VT323.ttf",
            "Silkscreen.ttf", "DotGothic16.ttf", "PonyPixel.ttf"};   // K8a

    /** Face 0 is the classic clock in the user's font; the rest bring their own font unless ownFont is off. */
    static Scenes.Scene face(int f, Typeface userTf, boolean ownFont) {
        if (f <= 0 || f >= FACES.length) return new Scenes.Clock(userTf);
        return new Face(f, FACE_FONTS[f] == null || !ownFont ? userTf : Lib.font(FACE_FONTS[f]));
    }

    /** One watch face. The newer ones are in Faces2. */
    static final class Face extends Scenes.Scene {
        final int f; final Typeface tf;
        final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
        final SimpleDateFormat date = new SimpleDateFormat("EEE d MMM", Locale.getDefault());
        final SimpleDateFormat dayEn = new SimpleDateFormat("EEE", Locale.ENGLISH);
        static final String JP = "日月火水木金土";
        Face(int f, Typeface tf) { this.f = f; this.tf = tf; }
        final Faces2 k2 = new Faces2();   // K7d
        private SharedPreferences mPrefs;
        /** The settings, when the service runs. */
        private SharedPreferences prefs() {
            if (mPrefs == null) { OuterService s = OuterService.instance; if (s != null) mPrefs = Lib.prefs(s); }
            return mPrefs;
        }
        @Override boolean still() { return !Faces2.animated(f); }
        @Override int fps() { return Faces2.fps(f); }   // K7e
        @Override String name() { return FACES[f]; }

        /** Point at fraction f (0 = 12 o'clock, clockwise) round the inside of the case: evenly spaced indices. */
        private static void perim(float f, float l, float t, float r, float b, float[] out) {
            float w = r - l, h = b - t, s = ((f % 1f) + 1f) % 1f * 2 * (w + h), cx = (l + r) / 2f;
            if (s <= w / 2) { out[0] = cx + s; out[1] = t; return; } s -= w / 2;
            if (s <= h) { out[0] = r; out[1] = t + s; return; } s -= h;
            if (s <= w) { out[0] = r - s; out[1] = b; return; } s -= w;
            if (s <= h) { out[0] = l; out[1] = b - s; return; } s -= h;
            out[0] = l + s; out[1] = t;
        }

        private final float[] pt = new float[2];

        /** K7c: a rectangular watch filling the panel: indices round the case, long hands, a date window at 3. */
        private void rectWatch(Canvas c, Paint p, Calendar cal) {
            p.reset(); p.setColor(0xffffffff); p.setAntiAlias(false);
            final float cx = W / 2f, cy = H / 2f, l = 3, t = 3, r = W - 4, b = H - 4;
            p.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(0.5f, 0.5f, W - 1.5f, H - 1.5f, 6, 6, p);
            p.setStyle(Paint.Style.FILL);
            float wx0 = W - 22, wx1 = W - 7, wy0 = cy - 6, wy1 = cy + 6;   // date window at 3 o'clock
            for (int m = 0; m < 60; m++) {
                perim(m / 60f, l, t, r, b, pt);
                float x1 = pt[0], y1 = pt[1];
                if (x1 >= wx0 - 2 && y1 >= wy0 - 2 && y1 <= wy1 + 2) continue;
                if (m % 5 == 0) {
                    float len = m % 15 == 0 ? 6 : 4;
                    p.setStrokeWidth(m % 15 == 0 ? 2 : 1);
                    if (y1 <= t || y1 >= b) c.drawLine(x1, y1, x1, y1 + (y1 <= t ? len : -len), p);
                    else c.drawLine(x1, y1, x1 + (x1 >= r ? -len : len), y1, p);
                } else c.drawPoint(x1, y1, p);
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
            c.drawRect(wx0, wy0, wx1, wy1, p);
            p.setStyle(Paint.Style.FILL);
            Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 10);
            String d = String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
            c.drawText(d, (wx0 + wx1) / 2f - p.measureText(d) / 2f, Scenes.baseline(p, wy0, wy1 + 1), p);
            p.reset(); p.setColor(0xffffffff); p.setAntiAlias(false);
            float h = cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f, mi = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
            hand(c, p, h / 12f, 0.55f, 3, 0, cx, cy, l, t, r, b);
            hand(c, p, mi / 60f, 0.85f, 2, 0, cx, cy, l, t, r, b);
            if (secondsHand) hand(c, p, cal.get(Calendar.SECOND) / 60f, 0.95f, 1, 5, cx, cy, l, t, r, b);
            c.drawCircle(cx, cy, 2, p);
        }

        private void hand(Canvas c, Paint p, float f, float frac, int width, float back,
                          float cx, float cy, float l, float t, float r, float b) {
            perim(f, l, t, r, b, pt);
            float vx = pt[0] - cx, vy = pt[1] - cy, len = (float) Math.sqrt(vx * vx + vy * vy);
            p.setStrokeWidth(width);
            c.drawLine(cx - vx / len * back, cy - vy / len * back, cx + vx * frac, cy + vy * frac, p);
        }

        /** A round dial: 12 ticks, hour and minute hands, optional second hand. */
        private void dial(Canvas c, Paint p, Calendar cal, float cx, float cy, float r, boolean seconds) {
            p.reset(); p.setColor(0xffffffff); p.setAntiAlias(false);
            p.setStyle(Paint.Style.STROKE);
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                float in = i % 3 == 0 ? r - 4 : r - 2;
                c.drawLine(cx + (float) Math.sin(a) * in, cy - (float) Math.cos(a) * in,
                        cx + (float) Math.sin(a) * (r - 1), cy - (float) Math.cos(a) * (r - 1), p);
            }
            float h = cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f, m = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
            double ha = Math.PI * 2 * h / 12, ma = Math.PI * 2 * m / 60;
            p.setStrokeWidth(2);
            c.drawLine(cx, cy, cx + (float) Math.sin(ha) * r * 0.5f, cy - (float) Math.cos(ha) * r * 0.5f, p);
            p.setStrokeWidth(1);
            c.drawLine(cx, cy, cx + (float) Math.sin(ma) * r * 0.85f, cy - (float) Math.cos(ma) * r * 0.85f, p);
            if (seconds) {
                double sa = Math.PI * 2 * cal.get(Calendar.SECOND) / 60;
                c.drawLine(cx - (float) Math.sin(sa) * 3, cy + (float) Math.cos(sa) * 3,
                        cx + (float) Math.sin(sa) * (r - 2), cy - (float) Math.cos(sa) * (r - 2), p);
            }
            c.drawRect(cx - 1, cy - 1, cx + 1, cy + 1, p);
        }
        /** Draws the face. */
        @Override void draw(Canvas c, Paint p, long ms) {
            Date now = new Date();
            Calendar cal = Calendar.getInstance();
            boolean colon = cal.get(Calendar.SECOND) % 2 == 0;
            String t = hm.format(now);
            if (f == 2) { k2.fourteen(c, p, cal, tf); return; }   // K7d fixes
            if (f == 8) { k2.binary(c, p, cal); return; }
            if (f >= Faces2.FIRST) { k2.draw(f, c, p, cal, ms, tf, prefs()); return; }
            switch (f) {
                case 1: {   // seven segment: big digits, blinking colon, seconds small
                    Scenes.text(p, tf, 24);
                    String s = colon ? t : t.replace(':', ' ');
                    float w = p.measureText(s);
                    float x = (W - 22 - w) / 2f;
                    c.drawText(s, x, 30, p);
                    Scenes.text(p, tf, 11);
                    c.drawText(String.format(Locale.US, "%02d", cal.get(Calendar.SECOND)), x + w + 3, 30, p);
                    return;
                }
                case 2: {   // fourteen segment: time + day name in the same display font
                    Scenes.text(p, tf, 20);
                    String s = (colon ? t : t.replace(':', ' '));
                    c.drawText(s, 2, 26, p);
                    Scenes.text(p, tf, 11);
                    String d = dayEn.format(now).toUpperCase(Locale.ENGLISH);
                    c.drawText(d, W - p.measureText(d) - 2, 26, p);
                    return;
                }
                case 4: {   // terminal: prompt, time, blinking block cursor, date below
                    Scenes.text(p, tf, 22);
                    String s = "> " + t;
                    c.drawText(s, 1, 18, p);
                    if (colon) c.drawRect(3 + p.measureText(s), 5, 3 + p.measureText(s) + 7, 18, p);
                    Scenes.text(p, tf, 14);
                    c.drawText(date.format(now).toLowerCase(Locale.getDefault()), 1, 34, p);
                    return;
                }
                case 6: {   // gothic: time + Japanese weekday, garakei style
                    Scenes.text(p, tf, 22);
                    c.drawText(t, 2, 26, p);
                    Scenes.text(p, tf, 14);
                    String d = "(" + JP.charAt(cal.get(Calendar.DAY_OF_WEEK) - 1) + ")";
                    c.drawText(d, W - p.measureText(d) - 2, 26, p);
                    return;
                }
                case 7: {   // seconds bar: classic time, a bar filling over the minute
                    Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 22);
                    c.drawText(t, (W - p.measureText(t)) / 2f, 24, p);
                    float k = cal.get(Calendar.SECOND) / 59f;
                    p.setStyle(Paint.Style.STROKE);
                    c.drawRect(4, 29, W - 5, 34, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawRect(6, 31, 6 + (W - 12) * k, 33, p);
                    return;
                }
                case 8: {   // binary: hours, minutes, seconds as columns of dots (BCD), labelled
                    int[] v = {cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), cal.get(Calendar.SECOND)};
                    p.reset(); p.setColor(0xffffffff); p.setAntiAlias(false);
                    int col = 0;
                    for (int i = 0; i < 3; i++) {
                        int[] digits = {v[i] / 10, v[i] % 10};
                        for (int d : digits) {
                            float cx = 14 + col * 19 + i * 6;
                            for (int bit = 0; bit < 4; bit++) {
                                float cy = 29 - bit * 7;
                                if ((d >> bit & 1) != 0) c.drawCircle(cx, cy, 3, p);
                                else c.drawPoint(cx, cy, p);
                            }
                            col++;
                        }
                    }
                    return;
                }
                case 9: {   // full screen: just the time, as big as the panel allows
                    Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 40);
                    android.graphics.Rect b = new android.graphics.Rect();
                    p.getTextBounds(t, 0, t.length(), b);
                    float k = Math.min((W - 2) / (float) Math.max(1, b.width()), (H - 2) / (float) Math.max(1, b.height()));
                    p.setTextSize(40 * k);
                    p.getTextBounds(t, 0, t.length(), b);
                    c.drawText(t, (W - b.width()) / 2f - b.left, (H - b.height()) / 2f - b.top, p);
                    return;
                }
                case 10: {   // analog dial left, time and date right
                    dial(c, p, cal, 18, 18, 16.5f, secondsHand);
                    Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 18);
                    c.drawText(t, 40 + (W - 40 - p.measureText(t)) / 2f, 18, p);
                    Scenes.text(p, tf, 10);
                    String d = date.format(now);
                    c.drawText(d, 40 + (W - 40 - p.measureText(d)) / 2f, 32, p);
                    return;
                }
                case 11: {   // analog only: one dial in the middle, the day either side
                    dial(c, p, cal, W / 2f, 18, 16.5f, secondsHand);
                    Scenes.text(p, tf, 10);
                    String d = dayEn.format(now).toUpperCase(Locale.ENGLISH), n = String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
                    c.drawText(d, (W / 2f - 18 - p.measureText(d)) / 2f, 22, p);
                    c.drawText(n, W / 2f + 18 + (W / 2f - 18 - p.measureText(n)) / 2f, 22, p);
                    return;
                }
                case 13: rectWatch(c, p, cal); return;   // K7c
                case 12: {   // tape: a ruler of hours slides under a fixed marker in the middle
                    float now24 = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f + cal.get(Calendar.SECOND) / 3600f;
                    float pxPerHour = 64;
                    Scenes.text(p, tf, 11);
                    for (int hh = (int) now24 - 2; hh <= (int) now24 + 3; hh++) {
                        for (int q = 0; q < 4; q++) {
                            float x = W / 2f + (hh + q / 4f - now24) * pxPerHour;
                            if (x < 0 || x >= W) continue;
                            c.drawLine(x, q == 0 ? 20 : 25, x, 30, p);
                            if (q == 0) {
                                String lab = String.format(Locale.US, "%02d", ((hh % 24) + 24) % 24);
                                c.drawText(lab, x - p.measureText(lab) / 2f, 17, p);
                            }
                        }
                    }
                    c.drawLine(0, 30, W, 30, p);
                    android.graphics.Path tri = new android.graphics.Path();
                    tri.moveTo(W / 2f - 4, H); tri.lineTo(W / 2f + 4, H); tri.lineTo(W / 2f, 31); tri.close();
                    c.drawPath(tri, p);
                    c.drawLine(W / 2f, 0, W / 2f, 4, p);
                    return;
                }
                default: {   // 3 dot matrix, 5 pixel: big time, date under
                    Scenes.text(p, tf, f == 5 ? 18 : 24);
                    c.drawText(t, (W - p.measureText(t)) / 2f, f == 5 ? 20 : 22, p);
                    Scenes.text(p, tf, f == 5 ? 8 : 10);
                    String d = date.format(now);
                    if (f == 5) d = d.toUpperCase(Locale.getDefault());
                    c.drawText(d, (W - p.measureText(d)) / 2f, 34, p);
                }
            }
        }
    }

    // ------------------------------------------------------------------ charging info screens

    static final String[] CHG_ITEMS = {"Percentage", "Voltage", "Current", "Time to full", "Clock"};
    static final int I_PCT = 1, I_VOLT = 2, I_CUR = 4, I_TTF = 8, I_CLOCK = 16;

    /** Maximal: everything. Minimal: only the items in mask. */
    static final class ChargeInfo extends Scenes.Scene {
        final boolean max; final int mask; final Typeface tf;
        final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
        /** The numbers about charging: all of them, or the ones picked. */
        ChargeInfo(boolean max, int mask, Typeface tf) { this.max = max; this.mask = max ? 31 : (mask == 0 ? I_PCT : mask); this.tf = tf; }
        @Override boolean still() { return true; }
        @Override String name() { return max ? "Charging (maximal)" : "Charging (minimal)"; }
        /** Draws them. */
        @Override void draw(Canvas c, Paint p, long ms) {
            int lvl = PonyScenes.level < 0 ? 50 : PonyScenes.level;
            String pct = lvl + "%";
            String volt = String.format(Locale.US, "%.2fV", PonyScenes.voltageMv / 1000f);
            int ma = Math.abs(PonyScenes.currentMa);
            String cur = (PonyScenes.charging ? "+" : "-") + ma + "mA";
            long f = fullMs;
            String ttf = !PonyScenes.charging ? "on battery" : f < 0 ? "charging" : f < 60_000 ? "full soon"
                    : (f / 3_600_000 > 0 ? f / 3_600_000 + "h" : "") + String.format(Locale.US, "%02dm", (f / 60_000) % 60) + " to full";
            String clock = hm.format(new Date());
            if (max) {
                Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 22);
                c.drawText(pct, 2, 24, p);
                float left = p.measureText("100%") + 8;
                Scenes.text(p, tf, 9);
                c.drawText(volt + " " + cur, left, 10, p);
                c.drawText(ttf, left, 21, p);
                c.drawText(clock, left, 32, p);
                // battery bar along the bottom-left under the percentage
                p.setStyle(Paint.Style.STROKE);
                c.drawRect(2, 28, left - 6, 34, p);
                p.setStyle(Paint.Style.FILL);
                c.drawRect(4, 30, 4 + (left - 10 - 4) * lvl / 100f, 32, p);
                return;
            }
            StringBuilder small = new StringBuilder();
            if ((mask & I_VOLT) != 0) small.append(volt).append("  ");
            if ((mask & I_CUR) != 0) small.append(cur).append("  ");
            if ((mask & I_TTF) != 0) small.append(ttf).append("  ");
            if ((mask & I_CLOCK) != 0) small.append(clock);
            String sm = small.toString().trim();
            boolean big = (mask & I_PCT) != 0;
            if (big) {
                Scenes.text(p, Typeface.create(tf, Typeface.BOLD), sm.isEmpty() ? 26 : 20);
                c.drawText(pct, (W - p.measureText(pct)) / 2f, sm.isEmpty() ? 28 : 21, p);
            }
            if (!sm.isEmpty()) {
                Scenes.text(p, tf, big ? 10 : 14);
                while (p.measureText(sm) > W - 2 && p.getTextSize() > 6) p.setTextSize(p.getTextSize() - 1);
                c.drawText(sm, (W - p.measureText(sm)) / 2f, big ? 33 : Scenes.baseline(p, 0, H), p);
            }
        }
    }

    // ------------------------------------------------------------------ charging screen factory

    static final String[] LIVE = {"Water", "Maximal", "Minimal", "androin", "Custom", "androin fast", "Waves"};

    /** The screen shown while plugged in. m: 0 water, 1 maximal, 2 minimal, 3 androin, 4 custom, 5 androin fast, 6 waves. */
    static Scenes.Scene liveCharge(SharedPreferences p, int m, Typeface tf) {
        switch (m) {
            case 1: return new ChargeInfo(true, 0, tf);
            case 2: return new ChargeInfo(false, p.getInt("chg_min_items", I_PCT | I_CLOCK), tf);
            case 3: return new PonyScenes.Androin(3000, true);
            case 5: return new PonyScenes.Androin(400, true);
            case 4: {
                Scenes.Scene s = PonyScenes.custom(p.getString("chg_live_custom", "Charging!"), tf, p.getInt("size", 14),
                        Long.MAX_VALUE / 4);
                return s;
            }
            case 6:
                return new PonyScenes.Fluid(0, 0, p.getInt("chg_dir", 0) == 0, p.getBoolean("chg_outline", true),
                        p.getBoolean("chg_fade", false), tf);
            default:
                return new PonyWater.Water(0, 0, p.getInt("chg_dir", 0) == 0, p.getBoolean("chg_outline", true), tf);
        }
    }
}
