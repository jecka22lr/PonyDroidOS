package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * PonyDroidOS K7d: the second batch of clock faces (ids 14 and up in PonyFaces.FACES), plus the Binary and
 * Fourteen segment fixes. One instance per Face scene, so animation state never leaks between previews.
 * Everything is placed by its ink box (not the font's advance), so glyphs sit where the mockups put them.
 */
final class Faces2 {
    static final int W = Scenes.W, H = Scenes.H;
    static final int FIRST = 14;
    /** Faces that move between seconds: drawn at the engine's frame rate, the rest at 1 fps. */
    static boolean animated(int f) {
        switch (f) {
            case 14: case 17: case 24: case 25: case 26: case 27: case 31: case 37: case 38:
            case 39: case 40: case 41: case 43: case 44: case 45: return true;   // K8r: 45 tilt cube
            default: return false;
        }
    }

    /** K7e: natural frame rates; stepped styles look right slower (and cost less). 0 = engine rate. */
    static int fps(int f) {
        switch (f) {
            case 39: return 4;    // invaders march in steps
            case 37: return 6;    // pocket pet
            case 27: return 10;   // typewriter
            case 31: return 12;   // matrix
            case 25: case 38: return 15;   // code rain, boot screen
            case 26: case 41: return 20;   // walker, radar
            case 40: case 43: return 25;   // heartbeat, equalizer
            case 45: return 20;            // K8r: tilt cube
            default: return 0;
        }
    }

    static final String SILK = "Silkscreen.ttf", VT = "VT323.ttf", GOTH = "PonyGothic16.ttf",
            SEG7 = "DSEG7-Classic.ttf";

    private final Rect r = new Rect(), rc = new Rect();
    private final Random rnd = new Random();

    // ------------------------------------------------------------------ helpers

    /** Gets the paint ready for text in this font. */
    private static Paint font(Paint p, Typeface tf, float size) { return Scenes.text(p, tf, size); }
    /** Gets the paint ready for text in this font. */
    private static Paint font(Paint p, String name, float size) { return Scenes.text(p, Lib.font(name), size); }
    /** Gets the paint ready for shapes. */
    private static void white(Paint p) { p.reset(); p.setColor(0xffffffff); p.setAntiAlias(false); }

    static final int L = 0, C = 1, R = 2;       // horizontal: ink left / centre / right at x
    static final int TOP = 0, MID = 1, BOT = 2;  // vertical: cap top / middle / baseline-ish bottom at y

    /** Draw s with the current paint, placed by its ink box. Returns the ink right edge. */
    private float tx(Canvas c, Paint p, String s, float x, int ha, float y, int va) {
        if (s.isEmpty()) return x;
        p.getTextBounds(s, 0, s.length(), r);
        p.getTextBounds("H0", 0, 2, rc);
        float ox = ha == L ? x - r.left : ha == C ? Math.round(x - (r.left + r.right) / 2f) : x - r.right;
        float oy = va == TOP ? y - rc.top : va == BOT ? y - rc.bottom : Math.round(y - (rc.top + rc.bottom) / 2f);
        c.drawText(s, ox, oy, p);
        return ox + r.right;
    }
    /** How wide the letters themselves are, without the room around them. */
    private float inkW(Paint p, String s) { p.getTextBounds(s, 0, s.length(), r); return r.width(); }

    /** Draws a small picture made of letters, where x is a dot. */
    private static void spr(Canvas c, Paint p, String[] rows, float x, float y, int s) {
        for (int i = 0; i < rows.length; i++)
            for (int j = 0; j < rows[i].length(); j++)
                if (rows[i].charAt(j) != ' ') c.drawRect(x + j * s, y + i * s, x + j * s + s, y + i * s + s, p);
    }
    /** A frame. */
    private static void box(Canvas c, Paint p, float l, float t, float rr, float b) {
        p.setStyle(Paint.Style.STROKE); c.drawRect(l + .5f, t + .5f, rr - .5f, b - .5f, p); p.setStyle(Paint.Style.FILL);
    }
    /** A number with two digits. */
    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    static final String[] CAT = {"x    x ", "xx  xx ", "xxxxxx ", "x xx xx", "xxxxxxx", "xxxxxx ", "x x  x "};
    static final String[] CAT2 = {"x    x ", "xx  xx ", "xxxxxx ", "x xx xx", "xxxxxxx", "xxxxxx ", " x  x  "};
    static final String[] HEART = {" xx xx ", "xxxxxxx", "xxxxxxx", " xxxxx ", "  xxx  ", "   x   "};
    static final String[] BLOB = {"  xxxxx  ", " xxxxxxx ", "xx xxx xx", "xxxxxxxxx", " x x x x ", "x x   x x"};
    static final String[] BLOB2 = {"  xxxxx  ", " xxxxxxx ", "xx xxx xx", "xxxxxxxxx", " x x x x ", " x x x x "};
    static final String[] PET = {"   xxxxxx   ", "  xxxxxxxx  ", " xx  xx  xx ", " xx  xx  xx ", " xxxxxxxxxx ",
            " xxx    xxx ", "  xxxxxxxx  ", "  x  xx  x  "};
    static final String[] PET_SLEEP = {"            ", "   xxxxxx   ", "  xxxxxxxx  ", " xxxxxxxxxx ", " x  xxxx  x ",
            " xxxxxxxxxx ", "  xxxxxxxx  ", "  x  xx  x  "};
    static final String[] PET_EAT = {"   xxxxxx   ", "  xxxxxxxx  ", " xx  xx  xx ", " xx  xx  xx ", " xxxxxxxxxx ",
            " xxx    xxx ", " xxx    xxx ", "  xxxxxxxx  "};
    static final String[] SHIP = {"   x   ", "  xxx  ", "xxxxxxx"};

    // ------------------------------------------------------------------ live data (shared, cheap)

    private static volatile long sCountsAt;
    private static volatile int sUnread, sMissed, sSignal = -1;
    private static volatile String sLatest = "";
    /** Unread notifications, missed calls, latest message, signal bars; refreshed at most every 5 s. */
    static void refresh() {
        long now = System.currentTimeMillis();
        if (now - sCountsAt < 5000) return;
        sCountsAt = now;
        int[] k = OuterNotifListener.counts();
        sUnread = k[0]; sMissed = k[1];
        java.util.List<Scenes.NotifItem> l = OuterNotifListener.snapshot();
        if (l.isEmpty()) sLatest = "";
        else {
            Scenes.NotifItem it = l.get(0);
            String t = it.title == null ? "" : it.title, b = it.body == null ? "" : it.body;
            sLatest = (t.isEmpty() ? b : b.isEmpty() ? t : t + ": " + b).replace('\n', ' ');
        }
        try {
            OuterService s = OuterService.instance;
            if (s != null) {
                android.telephony.TelephonyManager tm = s.getSystemService(android.telephony.TelephonyManager.class);
                android.telephony.SignalStrength ss = tm == null ? null : tm.getSignalStrength();
                sSignal = ss == null ? -1 : ss.getLevel();
            }
        } catch (RuntimeException e) { sSignal = -1; }
    }

    /** Bars for the signal. */
    private static void bars(Canvas c, Paint p, float x, float bottom, int level) {
        for (int i = 0; i < 4; i++) {
            float h = 2 + i * 2;
            if (level < 0 || i < level) c.drawRect(x + i * 4, bottom - h, x + i * 4 + 3, bottom, p);
            else c.drawRect(x + i * 4, bottom - 1, x + i * 4 + 3, bottom, p);
        }
    }
    /** A battery as full as ours. */
    private static void battery(Canvas c, Paint p, float x, float y, float w, float h) {
        int lvl = PonyScenes.level < 0 ? 50 : PonyScenes.level;
        box(c, p, x, y, x + w, y + h);
        c.drawRect(x + w, y + h / 3f, x + w + 2, y + h * 2 / 3f, p);
        c.drawRect(x + 2, y + 2, x + 2 + (w - 4) * lvl / 100f, y + h - 2, p);
    }

    // ------------------------------------------------------------------ per-face state

    private String lastHM = "";
    private long changeAt;
    private String prevHM = "";
    private long shownAt = -1;
    private Bitmap ghost; private int[] ghostPx; private String ghostKey = "";
    private float[] stars;

    /** Fix for face 8: BCD pairs per unit, labelled H M S. */
    void binary(Canvas c, Paint p, Calendar cal) {
        white(p);
        int[] d = {cal.get(Calendar.HOUR_OF_DAY) / 10, cal.get(Calendar.HOUR_OF_DAY) % 10,
                cal.get(Calendar.MINUTE) / 10, cal.get(Calendar.MINUTE) % 10,
                cal.get(Calendar.SECOND) / 10, cal.get(Calendar.SECOND) % 10};
        int[] x = {10, 22, 52, 64, 94, 106};
        for (int i = 0; i < 6; i++)
            for (int b = 0; b < 4; b++) {
                float y = 25 - b * 7;
                if ((d[i] >> b & 1) != 0) c.drawCircle(x[i], y, 3, p);
                else c.drawRect(x[i] - 1, y - 1, x[i] + 2, y + 2, p);
            }
        font(p, SILK, 8);
        tx(c, p, "H", 16, C, 35, BOT); tx(c, p, "M", 58, C, 35, BOT); tx(c, p, "S", 100, C, 35, BOT);
    }

    /** Fix for face 2: big fourteen segment time, the day under it in the same display. */
    void fourteen(Canvas c, Paint p, Calendar cal, Typeface tf) {
        boolean colon = cal.get(Calendar.SECOND) % 2 == 0;
        String t = two(cal.get(Calendar.HOUR_OF_DAY)) + (colon ? ":" : " ") + two(cal.get(Calendar.MINUTE));
        font(p, tf, 24); tx(c, p, t, W / 2f, C, 1, TOP);
        String day = new java.text.SimpleDateFormat("EEE d", Locale.ENGLISH).format(cal.getTime()).toUpperCase(Locale.ENGLISH);
        font(p, tf, 8); tx(c, p, day, W / 2f, C, 35, BOT);
    }

    // ------------------------------------------------------------------ the new faces

    /** Draws one of the faces. */
    void draw(int f, Canvas c, Paint p, Calendar cal, long ms, Typeface tf, SharedPreferences prefs) {
        long now = System.currentTimeMillis();
        if (shownAt < 0) shownAt = now;
        int hh = cal.get(Calendar.HOUR_OF_DAY), mm = cal.get(Calendar.MINUTE), ss = cal.get(Calendar.SECOND);
        String hm = two(hh) + ":" + two(mm);
        if (!hm.equals(lastHM)) { prevHM = lastHM.isEmpty() ? hm : lastHM; lastHM = hm; changeAt = lastHM == prevHM ? 0 : now; }
        long since = now - changeAt;
        final long hourMs = now % 3_600_000L;   // K7g: float maths on epoch ms only moved every few minutes
        white(p);
        switch (f) {
            case 14: {   // split-flap
                for (int i = 0; i < 4; i++) {
                    int x = new int[]{2, 30, 72, 100}[i];
                    char nc = hm.charAt(i < 2 ? i : i + 1), oc = prevHM.length() == 5 ? prevHM.charAt(i < 2 ? i : i + 1) : nc;
                    white(p); c.drawRoundRect(new RectF(x, 2, x + 26, 34), 3, 3, p);
                    font(p, tf, 24); p.setColor(0xff000000);
                    boolean flipping = since < 300 && oc != nc;
                    if (!flipping) tx(c, p, String.valueOf(nc), x + 13, C, 18, MID);
                    else {
                        c.save(); c.clipRect(x, 2, x + 26, 17); tx(c, p, String.valueOf(nc), x + 13, C, 18, MID); c.restore();
                        c.save(); c.clipRect(x, 18, x + 26, 34); tx(c, p, String.valueOf(oc), x + 13, C, 18, MID); c.restore();
                    }
                    c.drawLine(x, 17.5f, x + 26, 17.5f, p);
                }
                white(p); c.drawRect(62, 11, 66, 15, p); c.drawRect(62, 21, 66, 25, p);
                return;
            }
            case 15: {   // half and half
                c.drawRect(0, 0, 64, H, p);
                font(p, tf, 24); p.setColor(0xff000000); tx(c, p, two(hh), 32, C, 18, MID);
                p.setColor(0xffffffff); tx(c, p, two(mm), 96, C, 18, MID);
                return;
            }
            case 16: {   // big seconds
                font(p, VT, 20); tx(c, p, hm, 3, L, 3, TOP);
                font(p, SILK, 8); tx(c, p, new java.text.SimpleDateFormat("EEE d", Locale.ENGLISH).format(cal.getTime()).toUpperCase(Locale.ENGLISH), 3, L, 31, BOT);
                font(p, tf, 32); tx(c, p, two(ss), 124, R, 18, MID);
                return;
            }
            case 17: {   // odometer
                int[] xs = {4, 30, 70, 96};
                for (int i = 0; i < 4; i++) {
                    int x = xs[i];
                    char nc = hm.charAt(i < 2 ? i : i + 1), oc = prevHM.length() == 5 ? prevHM.charAt(i < 2 ? i : i + 1) : nc;
                    white(p); box(c, p, x, 2, x + 25, 34);
                    font(p, tf, 16);
                    c.save(); c.clipRect(x + 1, 3, x + 24, 33);
                    if (since < 500 && oc != nc) {
                        float k = since / 500f, off = 30 * k;
                        tx(c, p, String.valueOf(oc), x + 13, C, 18 - off, MID);
                        tx(c, p, String.valueOf(nc), x + 13, C, 48 - off, MID);
                    } else tx(c, p, String.valueOf(nc), x + 13, C, 18, MID);
                    c.restore();
                }
                white(p); c.drawRect(62, 12, 66, 16, p); c.drawRect(62, 21, 66, 25, p);
                return;
            }
            case 18: {   // words, rounded to five minutes
                String[] n = {"TWELVE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE", "TEN", "ELEVEN", "TWELVE"};
                int m5 = Math.round(mm / 5f) * 5, h12 = hh % 12;
                if (m5 == 60) { m5 = 0; h12 = (h12 + 1) % 12; }
                String[] mw = {"", "FIVE", "TEN", "QUARTER", "TWENTY", "TWENTY FIVE", "HALF"};
                String phrase;
                if (m5 == 0) phrase = n[h12] + " O'CLOCK";
                else if (m5 <= 30) phrase = mw[m5 / 5] + " PAST " + n[h12];
                else phrase = mw[(60 - m5) / 5] + " TO " + n[(h12 + 1) % 12];
                font(p, tf, 16);
                String[] words = phrase.split(" ");
                String l1 = "", l2 = "";
                for (String w : words) {
                    if (l2.isEmpty() && inkW(p, (l1 + " " + w).trim()) <= 124) l1 = (l1 + " " + w).trim();
                    else l2 = (l2 + " " + w).trim();
                }
                if (inkW(p, l2) > 124) { font(p, SILK, 8); tx(c, p, l1, W / 2f, C, 8, MID); tx(c, p, l2, W / 2f, C, 24, MID); return; }
                if (l2.isEmpty()) tx(c, p, l1, W / 2f, C, 18, MID);
                else { tx(c, p, l1, W / 2f, C, 3, TOP); tx(c, p, l2, W / 2f, C, 33, BOT); }
                return;
            }
            case 19: {   // roman
                String s = roman(hh) + ":" + roman(mm);
                float[] sizes = {40, 30, 20};
                for (float sz : sizes) { font(p, tf, sz); if (inkW(p, s) <= 124) break; }
                tx(c, p, s, W / 2f, C, 18, MID);
                return;
            }
            case 20: {   // tally: a stick per hour (12 h), squares for tens of minutes, dots for ones
                int h12 = hh % 12 == 0 ? 12 : hh % 12;
                for (int i = 0; i < h12; i++) {
                    int x = 4 + i * 6;
                    if (i % 5 == 4) { p.setStrokeWidth(1); c.drawLine(x - 26, 14, x + 2, 4, p); }
                    else c.drawRect(x, 3, x + 2, 16, p);
                }
                for (int i = 0; i < mm / 10; i++) c.drawRect(4 + i * 6, 21, 8 + i * 6, 25, p);
                for (int i = 0; i < mm % 10; i++) c.drawRect(4 + i * 4, 30, 6 + i * 4, 32, p);
                font(p, SILK, 8); tx(c, p, "HOURS", 80, L, 9, MID); tx(c, p, "MINUTES", 80, L, 26, MID);
                return;
            }
            case 21: {   // day progress
                float k = (hh * 3600 + mm * 60 + ss) / 86400f;
                font(p, tf, 20); tx(c, p, hm, 3, L, 2, TOP);
                font(p, SILK, 8); tx(c, p, Math.round(k * 100) + "% OF TODAY", 124, R, 10, MID);
                white(p); box(c, p, 3, 22, 125, 32); c.drawRect(5, 24, 5 + 118 * k, 30, p);
                for (int q = 1; q < 4; q++) { float x = 3 + 121 * q / 4f; c.drawLine(x, 32, x, 35, p); }
                return;
            }
            case 22: {   // sun path
                int doy = cal.get(Calendar.DAY_OF_YEAR);
                float dayLen = 12f + 2.9f * (float) Math.sin(2 * Math.PI * (doy - 80) / 365.0);
                float rise = 12.5f - dayLen / 2f, set = 12.5f + dayLen / 2f, t = hh + mm / 60f;
                c.drawLine(0, 32, W, 32, p);
                for (int i = 0; i <= 96; i += 3) c.drawPoint(16 + i, 32 - 26 * (float) Math.sin(Math.PI * i / 96), p);
                if (t >= rise && t <= set) {
                    float k = (t - rise) / (set - rise), sx = 16 + 96 * k, sy = 32 - 26 * (float) Math.sin(Math.PI * k);
                    c.drawCircle(sx, sy, 4, p);
                    for (int a = 0; a < 8; a++) c.drawPoint(Math.round(sx + 7 * Math.cos(a * Math.PI / 4)), Math.round(sy + 7 * Math.sin(a * Math.PI / 4)), p);
                } else {
                    rnd.setSeed(doy);
                    for (int i = 0; i < 14; i++) c.drawPoint(rnd.nextInt(W), 2 + rnd.nextInt(26), p);
                }
                font(p, tf, 8); tx(c, p, hm, 2, L, 2, TOP);
                return;
            }
            case 23: {   // moon phase
                double days = (System.currentTimeMillis() / 86400000.0) - 10962.76;   // since the new moon of 2000-01-06 18:14 UTC
                double age = ((days % 29.530588) + 29.530588) % 29.530588, th = 2 * Math.PI * age / 29.530588;
                float cx = 18, cy = 18, rad = 14.5f;
                for (int y = -14; y <= 14; y++) {
                    float w = (float) Math.sqrt(Math.max(0, rad * rad - y * y)), a, b;
                    if (th < Math.PI) { a = (float) (w * Math.cos(th)); b = w; } else { a = -w; b = (float) (-w * Math.cos(th)); }
                    c.drawRect(Math.round(cx + a), cy + y, Math.round(cx + b), cy + y + 1, p);
                }
                p.setStyle(Paint.Style.STROKE); c.drawCircle(cx, cy, rad, p); p.setStyle(Paint.Style.FILL);
                String[] names = {"NEW MOON", "CRESCENT", "1ST QUARTER", "GIBBOUS", "FULL MOON", "GIBBOUS", "LAST QUARTER", "CRESCENT"};
                String nm = names[(int) Math.floor(age / 29.530588 * 8 + 0.5) % 8];
                font(p, tf, 20); tx(c, p, hm, 82, C, 4, TOP);
                font(p, SILK, 8); tx(c, p, nm, 82, C, 32, BOT);
                return;
            }
            case 24: {   // pong
                for (int y = 0; y < H; y += 4) c.drawRect(63, y, 65, y + 2, p);
                font(p, tf, 16); tx(c, p, two(hh), 40, C, 3, TOP); tx(c, p, two(mm), 88, C, 3, TOP);
                white(p);
                float per = 2400f, k = (now % (long) (per * 2)) / per;        // there and back
                float bx = k < 1 ? 6 + 116 * k : 6 + 116 * (2 - k);
                float by = 18 + 14 * (float) Math.sin(now / 370.0) * (float) Math.cos(now / 1130.0);
                c.drawRect(bx - 1, by - 1, bx + 2, by + 2, p);
                float ly = Math.max(5, Math.min(30, by)), ry = Math.max(5, Math.min(30, by + 3 * (float) Math.sin(now / 500.0)));
                c.drawRect(2, ly - 5, 5, ly + 5, p); c.drawRect(123, ry - 5, 126, ry + 5, p);
                return;
            }
            case 25: {   // code rain
                font(p, SILK, 8);
                for (int col = 2, i = 0; col < 126; col += 7, i++) {
                    if (col > 38 && col < 92) continue;
                    rnd.setSeed(i * 7919L);
                    int len = 2 + rnd.nextInt(4), sp = 20 + rnd.nextInt(30);
                    float y0 = ((hourMs / (float) sp + rnd.nextInt(60)) % 60) - 18;
                    for (int k = 0; k < len; k++) {
                        rnd.setSeed(i * 31L + k + (now / 400) * 3);
                        tx(c, p, rnd.nextBoolean() ? "1" : "0", col, C, y0 + k * 7, TOP);
                    }
                }
                font(p, tf, 20); tx(c, p, hm, W / 2f, C, 18, MID);
                return;
            }
            case 26: {   // walker cat
                font(p, tf, 16); tx(c, p, hm, W / 2f, C, 2, TOP);
                white(p); c.drawLine(0, 34.5f, W, 34.5f, p);
                float x = ((hourMs / 60f) % (W + 30)) - 15;
                spr(c, p, (now / 200) % 2 == 0 ? CAT : CAT2, x, 20, 2);
                return;
            }
            case 27: {   // typewriter (K8r: widestDigits below)
                String s = "it's " + hm;
                long into = now % 60000;
                int n = (int) Math.min(s.length(), into / 140);
                String typed = s.substring(0, n);
                float sz = 30;   // K8q: the whole line plus the cursor has to fit
                font(p, tf, sz);
                String widest = widestDigits(p, s);   // K8r: sized for the widest digits, the same all day
                while (sz > 14 && p.measureText(widest) + 17 > W) { sz -= 1; font(p, tf, sz); }
                float rr = typed.isEmpty() ? 3 : tx(c, p, typed, 3, L, 18, MID);
                float ch = sz * 2 / 3f;
                if ((now / 500) % 2 == 0 || n < s.length()) { white(p); c.drawRect(rr + 3, 18 - ch / 2, rr + 3 + sz * 0.27f, 18 + ch / 2, p); }
                return;
            }
            case 28: {   // garakei status bar
                refresh();
                bars(c, p, 3, 10, sSignal);
                box(c, p, 26, 2, 37, 10); c.drawLine(26, 2, 31.5f, 6.5f, p); c.drawLine(37, 2, 31.5f, 6.5f, p);
                font(p, SILK, 8); tx(c, p, String.valueOf(sUnread), 40, L, 10, BOT);
                white(p); battery(c, p, 106, 2, 16, 8);
                font(p, tf, 20); tx(c, p, hm, W / 2f, C, 33, BOT);
                return;
            }
            case 29: {   // hacker
                font(p, tf, 30); tx(c, p, String.format(Locale.US, "0x%02X:%02X", hh, mm), W / 2f, C, 2, TOP);
                font(p, SILK, 8); tx(c, p, "UNIX " + (now / 1000), W / 2f, C, 33, BOT);
                return;
            }
            case 30: {   // week strip, Monday first
                int dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
                font(p, SILK, 8);
                for (int i = 0; i < 7; i++) {
                    float cx = 10 + i * 18;
                    String d = String.valueOf("MTWTFSS".charAt(i));
                    if (i == dow) { white(p); c.drawRect(cx - 7, 1, cx + 8, 12, p); font(p, SILK, 8); p.setColor(0xff000000); }
                    tx(c, p, d, cx, C, 6.5f, MID);
                    p.setColor(0xffffffff);
                }
                font(p, tf, 16); tx(c, p, hm, 3, L, 33, BOT);
                font(p, SILK, 8); tx(c, p, new java.text.SimpleDateFormat("MMM d", Locale.ENGLISH).format(cal.getTime()).toUpperCase(Locale.ENGLISH), 124, R, 33, BOT);
                return;
            }
            case 31: {   // matrix: rain, the time decodes at the start of each minute
                font(p, GOTH, 12);
                String kana = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿ01";
                for (int col = 1, i = 0; col < 128; col += 6, i++) {
                    rnd.setSeed(i * 104729L);
                    int len = 1 + rnd.nextInt(6), sp = 25 + rnd.nextInt(40);
                    float y0 = ((hourMs / (float) sp + rnd.nextInt(70)) % 70) - 30;
                    for (int k = 0; k < len; k++) {
                        rnd.setSeed(i * 53L + k + (now / 300));
                        tx(c, p, String.valueOf(kana.charAt(rnd.nextInt(kana.length()))), col + 2, C, y0 + k * 8, TOP);
                    }
                }
                white(p); p.setColor(0xff000000); c.drawRect(30, 8, 98, 29, p);
                p.setColor(0xffffffff); box(c, p, 30, 8, 98, 29);
                String t = hm;
                long into = now % 60000;
                if (into < 1500) {
                    StringBuilder b = new StringBuilder(hm); rnd.setSeed(now / 60);
                    for (int i = 0; i < 5; i++) if (i != 2 && rnd.nextInt(1500) > into) b.setCharAt(i, (char) ('0' + rnd.nextInt(10)));
                    t = b.toString();
                }
                font(p, tf, 20); tx(c, p, t, W / 2f, C, 18.5f, MID);
                return;
            }
            case 32: {   // garakei standby
                refresh();
                String jp = "日月火水木金土";
                font(p, GOTH, 12);
                tx(c, p, (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.DAY_OF_MONTH) + "(" + jp.charAt(cal.get(Calendar.DAY_OF_WEEK) - 1) + ")", 2, L, 1, TOP);
                white(p); bars(c, p, 96, 10, sSignal); battery(c, p, 113, 3, 11, 7);
                font(p, tf, 20); tx(c, p, hm, W / 2f, C, 34, BOT);
                return;
            }
            case 33: {   // garakei counters
                refresh();
                font(p, tf, 16); tx(c, p, hm, W / 2f, C, 2, TOP);
                white(p); c.drawLine(0, 20.5f, W, 20.5f, p); c.drawLine(64.5f, 21, 64.5f, H, p);
                font(p, GOTH, 12); tx(c, p, "メール " + sUnread, 32, C, 27.5f, MID); tx(c, p, "着信 " + sMissed, 96, C, 27.5f, MID);
                return;
            }
            case 34: {   // LCD with ghost segments (dithered 8s behind the real digits)
                String key = String.valueOf(tf);
                if (ghost == null || !key.equals(ghostKey)) {
                    ghost = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                    Canvas g = new Canvas(ghost); Paint gp = new Paint();
                    font(gp, tf, 28); tx(g, gp, "88:88", 58, C, 18, MID);
                    ghostPx = new int[W * H]; ghost.getPixels(ghostPx, 0, W, 0, 0, W, H); ghostKey = key;
                }
                for (int y = 0; y < H; y++) for (int x = (y & 1); x < W; x += 2) if ((ghostPx[y * W + x] & 0xff) > 127) c.drawPoint(x, y, p);
                font(p, tf, 28); tx(c, p, hm, 58, C, 18, MID);
                font(p, SILK, 8); tx(c, p, hh < 12 ? "AM" : "PM", 126, R, 4, TOP);
                return;
            }
            case 35: {   // pager: header, then the latest message (scrolls when long)
                refresh();
                c.drawRect(0, 0, W, 13, p);
                font(p, SILK, 8); p.setColor(0xff000000); tx(c, p, hm, 3, L, 6.5f, MID); tx(c, p, "P " + sUnread, 124, R, 6.5f, MID);
                String msg = sLatest.isEmpty() ? "NO PAGES" : sLatest.toUpperCase(Locale.getDefault());
                font(p, VT, 20);
                float w = p.measureText(msg);
                if (w <= 122) tx(c, p, msg, 3, L, 25, MID);
                else {
                    float x = 3 - ((now / 30f) % (w + 40));
                    tx(c, p, msg, x, L, 25, MID); if (x + w + 40 < W) tx(c, p, msg, x + w + 40, L, 25, MID);
                }
                return;
            }
            case 36: {   // kaomoji mood
                refresh();
                String mood = kaoMood(hh);
                String k = prefs == null ? null : prefs.getString("kao_" + mood, null);
                if (k == null || k.trim().isEmpty()) k = KAO_DEF[kaoIdx(mood)];
                font(p, GOTH, 16);
                if (inkW(p, k) > 126) font(p, GOTH, 12);
                tx(c, p, k, W / 2f, C, 1, TOP);
                font(p, tf, 20); tx(c, p, hm, W / 2f, C, 34, BOT);
                return;
            }
            case 37: {   // pocket pet
                int lvl = PonyScenes.level < 0 ? 50 : PonyScenes.level;
                boolean night = hh >= 23 || hh < 7, eat = PonyScenes.charging;
                String[] s = night ? PET_SLEEP : eat && (now / 400) % 2 == 0 ? PET_EAT : PET;
                float bob = night ? 0 : ((now / 600) % 2 == 0 ? 0 : 1);
                spr(c, p, s, 6, 6 + bob, 3);
                if (night) { font(p, SILK, 8); tx(c, p, (now / 800) % 2 == 0 ? "z" : "Z", 42, L, 5, TOP); }
                font(p, tf, 16); tx(c, p, hm, 52, L, 4, TOP);
                white(p);
                for (int i = 0; i < 4; i++) {
                    float x = 52 + i * 11;
                    if (lvl > i * 25) c.drawRect(x, 24, x + 8, 32, p); else box(c, p, x, 24, x + 8, 32);
                }
                spr(c, p, HEART, 100, 25, 1);
                return;
            }
            case 38: {   // boot screen: types out at the top of each hour and when first shown
                long t = Math.min(now - shownAt, now % 3600000);
                String l1 = "PONYDROID BIOS", l2 = "> " + hm + " READY";
                int n1 = (int) Math.min(l1.length(), t / 60), n2 = (int) Math.max(0, Math.min(l2.length(), (t - 1200) / 60));
                font(p, VT, 20);
                tx(c, p, l1.substring(0, n1), 4, L, 3, TOP);
                float rr = n2 == 0 ? 4 : tx(c, p, l2.substring(0, n2), 4, L, 32, BOT);
                if (n1 == l1.length() && (now / 500) % 2 == 0) { white(p); c.drawRect(rr + 3, 21, rr + 10, 33, p); }
                return;
            }
            case 39: {   // invaders: the rows march down as the hour goes
                float down = mm / 60f * 8, sway = (float) Math.sin(now / 900.0) * 4;
                String[] b = (now / 500) % 2 == 0 ? BLOB : BLOB2;
                for (int i = 0; i < 5; i++) spr(c, p, b, 4 + i * 14 + sway, 2 + down, 1);
                for (int i = 0; i < 4; i++) spr(c, p, b, 11 + i * 14 + sway, 11 + down, 1);
                float shipX = 30 + 30 * (float) Math.sin(now / 1500.0);
                spr(c, p, SHIP, shipX, 31, 1);
                float shot = 30 - ((now % 900) / 900f) * 26;
                c.drawRect(shipX + 3, shot - 3, shipX + 4, shot, p);
                font(p, tf, 16); tx(c, p, hm, 125, R, 18, MID);
                return;
            }
            case 40: {   // heartbeat line
                font(p, tf, 20); tx(c, p, hm, 3, L, 2, TOP);
                font(p, SILK, 8); tx(c, p, new java.text.SimpleDateFormat("EEE d", Locale.ENGLISH).format(cal.getTime()).toUpperCase(Locale.ENGLISH), 125, R, 4, TOP);
                white(p);
                int off = (int) ((now / 25) % 42);
                float px = 0, py = 26;
                for (int x = 0; x < W; x++) {
                    int q = (x + off) % 42; float y = 26;
                    if (q == 20) y = 20; else if (q == 21) y = 32; else if (q == 22) y = 14; else if (q == 23) y = 30;
                    if (x > 0) c.drawLine(px, py, x, y, p);
                    px = x; py = y;
                }
                return;
            }
            case 41: {   // radar: blips are unread notifications
                refresh();
                p.setStyle(Paint.Style.STROKE); c.drawCircle(20, 18, 17, p); c.drawCircle(20, 18, 8, p); p.setStyle(Paint.Style.FILL);
                double a = (now % 3000) / 3000.0 * 2 * Math.PI;
                c.drawLine(20, 18, 20 + 16 * (float) Math.cos(a), 18 + 16 * (float) Math.sin(a), p);
                for (int i = 0; i < Math.min(6, sUnread); i++) {
                    rnd.setSeed(i * 977L);
                    double ba = rnd.nextDouble() * 2 * Math.PI, br = 4 + rnd.nextDouble() * 11;
                    double lag = ((a - ba) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
                    if (lag < 4) c.drawRect((float) (20 + br * Math.cos(ba)) - 1, (float) (18 + br * Math.sin(ba)) - 1,
                            (float) (20 + br * Math.cos(ba)) + 1, (float) (18 + br * Math.sin(ba)) + 1, p);
                }
                font(p, tf, 20); tx(c, p, hm, 46, L, 3, TOP);
                font(p, SILK, 8); tx(c, p, sUnread == 0 ? "ALL CLEAR" : sUnread + " NEW", 46, L, 32, BOT);
                return;
            }
            case 42: {   // countdown to a date (pref countdown_date yyyy-MM-dd; default next 1 January)
                long target = 0;
                String ds = prefs == null ? "" : prefs.getString("countdown_date", "").trim();
                try { if (!ds.isEmpty()) target = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ds).getTime(); }
                catch (java.text.ParseException | RuntimeException e) { target = 0; }
                String label;
                if (target <= now) {
                    Calendar n = Calendar.getInstance(); n.set(cal.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0);
                    target = n.getTimeInMillis(); label = "DAYS TO " + (cal.get(Calendar.YEAR) + 1);
                } else label = prefs.getString("countdown_label", "DAYS TO GO").toUpperCase(Locale.getDefault());
                long days = (target - now + 86399999L) / 86400000L;
                font(p, SEG7, days > 99 ? 20 : 28); tx(c, p, String.valueOf(days), 3, L, 18, MID);
                font(p, SILK, 8); tx(c, p, label, 125, R, 5, TOP);
                font(p, tf, 20); tx(c, p, hm, 125, R, 31, BOT);
                return;
            }
            case 43: {   // equalizer: dances while music plays, idles slow otherwise
                boolean play = NowPlaying.playing;
                for (int i = 0; i < 16; i++) {
                    double v = play ? Math.abs(Math.sin(now / (90.0 + i * 13) + i) * Math.cos(now / 410.0 + i * 0.7))
                            : 0.15 + 0.1 * Math.sin(now / 1400.0 + i * 0.5);
                    float h = 3 + (float) v * 23;
                    c.drawRect(2 + i * 8, H - h, 8 + i * 8, H, p);
                }
                p.setColor(0xff000000); c.drawRect(46, 0, 82, 10, p);
                font(p, SILK, 8); tx(c, p, hm, W / 2f, C, 1, TOP);
                return;
            }
            case 44: {   // warp speed
                if (stars == null) { stars = new float[40 * 2]; for (int i = 0; i < 40; i++) { stars[i * 2] = (float) (rnd.nextDouble() * Math.PI * 2); stars[i * 2 + 1] = rnd.nextFloat(); } }
                for (int i = 0; i < 40; i++) {
                    float a = stars[i * 2], z = (stars[i * 2 + 1] + hourMs / 1800f) % 1f;
                    float r1 = 6 + z * z * 70, r2 = r1 + 2 + z * 12;
                    c.drawLine(64 + r1 * (float) Math.cos(a) * 1.6f, 18 + r1 * (float) Math.sin(a) * .5f,
                            64 + r2 * (float) Math.cos(a) * 1.6f, 18 + r2 * (float) Math.sin(a) * .5f, p);
                }
                p.setColor(0xff000000); c.drawRect(40, 10, 88, 27, p);
                font(p, tf, 20); tx(c, p, hm, W / 2f, C, 18.5f, MID);
                return;
            }
            case 45: {   // K8r: tilt cube, the wireframe cube follows the phone's tilt (lid closed)
                PonyFaces.fluidAt = now;   // keeps the tilt sensor on while this face shows
                if (Games.Tilt.off() && now - cubeAsk > 1000 && OuterService.instance != null) {
                    cubeAsk = now; Games.GamesScene.MAIN.post(OuterService.instance::tiltOn);
                }
                float dt = cubeLast < 0 ? 0 : Math.min(0.1f, (now - cubeLast) / 1000f); cubeLast = now;
                boolean live = !Games.Tilt.off();
                float ty = live ? PonyWater.gx * 1.6f : cubeYaw + dt * 0.6f;              // yaw: left / right tilt
                float tx = live ? (PonyWater.gy - 0.7f) * 2f : 0.45f;                     // pitch: towards / away
                cubeYaw += (ty - cubeYaw) * Math.min(1, dt * 6); cubePitch += (tx - cubePitch) * Math.min(1, dt * 6);
                float cy = (float) Math.cos(cubeYaw), sy = (float) Math.sin(cubeYaw), cp = (float) Math.cos(cubePitch), sp = (float) Math.sin(cubePitch);
                float[] px = new float[8], py = new float[8];
                for (int i = 0; i < 8; i++) {
                    float x = (i & 1) == 0 ? -1 : 1, y = (i & 2) == 0 ? -1 : 1, z = (i & 4) == 0 ? -1 : 1;
                    float x1 = x * cy + z * sy, z1 = -x * sy + z * cy;
                    float y1 = y * cp - z1 * sp, z2 = y * sp + z1 * cp;
                    float k = 21f / (z2 + 4.2f);   // K8s: a bigger cube
                    px[i] = 34 + x1 * k * 1.15f; py[i] = 18 + y1 * k;
                }
                white(p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
                int[] e = {0, 1, 2, 3, 4, 5, 6, 7, 0, 2, 1, 3, 4, 6, 5, 7, 0, 4, 1, 5, 2, 6, 3, 7};
                for (int i = 0; i < e.length; i += 2) c.drawLine(px[e[i]], py[e[i]], px[e[i + 1]], py[e[i + 1]], p);
                p.setStyle(Paint.Style.FILL);
                font(p, tf, 18); tx(c, p, hm, 94, C, 15, MID);
                font(p, SILK, 8); tx(c, p, live ? "TILT ME" : "CLOSE THE LID", 94, C, 33, BOT);
                return;
            }
            default:
        }
    }
    private long cubeAsk, cubeLast = -1; private float cubeYaw, cubePitch;   // K8r: tilt cube

    /** A number in Roman numerals. */
    private static String roman(int v) {
        if (v == 0) return "N";
        int[] n = {50, 40, 10, 9, 5, 4, 1}; String[] s = {"L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n.length; i++) while (v >= n[i]) { b.append(s[i]); v -= n[i]; }
        return b.toString();
    }

    // ------------------------------------------------------------------ kaomoji moods

    static final String[] KAO_MOODS = {"normal", "sleepy", "sad", "eating", "excited", "music"};
    static final String[] KAO_LABELS = {"Normal", "Sleepy (night)", "Sad (low battery)", "Eating (charging)",
            "Excited (new messages)", "Music playing"};
    static final String[] KAO_DEF = {"(=^･ω･^=)", "(-ω-)zzZ", "(´；ω；`)", "(*´ω｀*)ﾉ", "ヽ(=^･ω･^=)ﾉ", "♪(=^･ω･^=)♪"};
    /** The place of a mood in the list. */
    static int kaoIdx(String m) { for (int i = 0; i < KAO_MOODS.length; i++) if (KAO_MOODS[i].equals(m)) return i; return 0; }
    /** The mood that fits the battery and the time of day. */
    static String kaoMood(int hh) {
        int lvl = PonyScenes.level;
        if (PonyScenes.charging) return "eating";
        if (lvl >= 0 && lvl <= 15) return "sad";
        if (NowPlaying.playing) return "music";
        if (sUnread > 0) return "excited";
        if (hh >= 23 || hh < 7) return "sleepy";
        return "normal";
    }

    /** K8r: the text with every digit swapped for the font's widest one, to size a line that shows any time. */
    static String widestDigits(Paint p, String s) {
        char w = '0'; float best = -1;
        for (char d = '0'; d <= '9'; d++) { float m = p.measureText(String.valueOf(d)); if (m > best) { best = m; w = d; } }
        StringBuilder b = new StringBuilder(s);
        for (int i = 0; i < b.length(); i++) if (Character.isDigit(b.charAt(i))) b.setCharAt(i, w);
        return b.toString();
    }
}
