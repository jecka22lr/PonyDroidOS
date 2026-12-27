package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** PonyDroidOS K7a/K7b: clock faces, the Maximal / Minimal charging screens and the shared scene factories. */
final class PonyFaces {
    static final int W = Scenes.W, H = Scenes.H;

    // ------------------------------------------------------------------ live numbers

    /** Charge time left in ms (-1 unknown), kept up to date by OuterService. */
    static volatile long fullMs = -1;

    // ------------------------------------------------------------------ clock faces

    /** The five outer clocks of the Sharp SH-06A (docs/SH-06A-REFERENCES.md): sideways with marks, sideways time only, small with the date,
     *  and the two upright ones. */
    static final String[] FACES = {"Large", "Extra large", "With date", "Upright", "Upright, large", "Your own"};

    /** The clock with this number. */
    static Scenes.Scene face(SharedPreferences p, int f) { return f == 5 ? new Own(p.getString("own_words", "")) : new Face(f < 0 || f >= FACES.length ? 0 : f); }

    /** The clock that was chosen. The old key "clock_face" counted other faces, so it is not read any more. */
    static Scenes.Scene face(SharedPreferences p) { return face(p, p.getInt("clock", 0)); }

    /** People's own: their words over the time, in their font when they brought one (Settings > Advanced customisation). */
    private static final class Own extends Scenes.Scene {
        final String words; final Typeface font; final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.US), md = new SimpleDateFormat("EEE M/d", Locale.getDefault());
        Own(String words) {
            this.words = words; Typeface f = Lib.DIGITS;
            java.io.File mine = new java.io.File("/data/ponythemes/clock.ttf"); if (mine.exists()) try { f = Typeface.createFromFile(mine); } catch (RuntimeException e) { android.util.Log.w("PonyFaces", "own font", e); } font = f;
        }
        @Override boolean still() { return true; }
        @Override String name() { return FACES[5]; }
        @Override void draw(Canvas c, Paint p, long ms) {
            Date now = new Date(); String t = hm.format(now), s = words.isEmpty() ? md.format(now) : words;
            Scenes.text(p, Typeface.DEFAULT_BOLD, 10); c.drawText(android.text.TextUtils.ellipsize(s, new android.text.TextPaint(p), W - 2, android.text.TextUtils.TruncateAt.END).toString(), 1, 10, p);
            Scenes.text(p, font, 23); float w = p.measureText(t); if (w > W - 2) p.setTextSize(23 * (W - 2) / w); c.drawText(t, (W - p.measureText(t)) / 2, H - 1, p);
        }
    }

    /** One of the five. */
    private static final class Face extends Scenes.Scene {
        final int f;
        final SimpleDateFormat hm = new SimpleDateFormat("HHmm", Locale.US), md = new SimpleDateFormat("M/d", Locale.US), day = new SimpleDateFormat("EEE", Locale.US);
        Face(int f) { this.f = f; }
        @Override boolean still() { return true; }
        @Override String name() { return FACES[f]; }
        @Override void draw(Canvas c, Paint p, long ms) {
            Date now = new Date();
            String t = hm.format(now);
            p.reset(); p.setColor(Color.WHITE); p.setAntiAlias(false);
            switch (f) {
                case 0: Marks.row(c, p, W, true); line(c, p, t, 3, 14, 26, 20, 6, 3, 3); return;
                case 1: line(c, p, t, 1, 7, 28, 22, 6, 3, 2); return;
                case 2:
                    Marks.row(c, p, W, true); line(c, p, t, 42, 17, 18, 14, 4, 2, 2);
                    Scenes.text(p, Lib.SMALL, 8);
                    c.drawText(md.format(now), 2, 23, p); c.drawText(day.format(now).toUpperCase(Locale.US), 2, 32, p);
                    return;
                default:
                    c.save(); c.translate(W, 0); c.rotate(90);
                    if (f == 3) Marks.row(c, p, H, false);
                    int h = f == 3 ? 40 : 52, y = f == 3 ? 22 : 8;
                    for (int i = 0; i < 4; i++) digit(c, p, t.charAt(i) - '0', 1 + i % 2 * 18, y + i / 2 * (h + 8), 16, h, 5, 4);
                    c.restore();
            }
        }
    }

    /** Hours, colon, minutes; gap is the space between them. */
    static void line(Canvas c, Paint p, String hhmm, int x, int y, int w, int h, int v, int b, int gap) {
        for (int i = 0; i < 4; i++) {
            digit(c, p, hhmm.charAt(i) - '0', x, y, w, h, v, b);
            x += w + gap;
            if (i != 1) continue;
            c.drawRect(x, y + 1, x + v, y + 1 + 2 * b, p); c.drawRect(x, y + h - 1 - 2 * b, x + v, y + h - 1, p);
            x += v + gap;
        }
    }

    /** Which strokes a digit has (a top, b c right, d bottom, e f left, g middle), and which of its corners lack a dot: T U V W outer
     *  ones (top left, top right, bottom left, bottom right), p q the right end of the middle stroke (above, below), r s the left end.
     *  0, 1, 2, 3 and 5 are as on the phone; the others follow the same rules. */
    private static final String[] STROKES = {"abcdefTUVW", "", "abgedUqr", "abgcdUW", "fgbc", "afgcdpW", "afgedcTVWp", "abcU", "abcdefgTUVW", "abcdfgTUWs"};

    /** One digit of the SH-06A's outer clock, w x h dots, uprights v thick and bars b thick. The phone's own size is 18 x 14, 4 and 2. */
    static void digit(Canvas c, Paint p, int d, int x, int y, int w, int h, int v, int b) {
        int r = x + w, u = y + h, m = y + (h - b) / 2 - 1, n = m + b;
        if (d == 1) { x += w / 9; c.drawRect(x, y, x + 2 * v, y + b, p); c.drawRect(x + v, y, x + 2 * v, u, p); return; }
        for (char s : STROKES[d].toCharArray()) {
            p.setColor(s >= 'a' && s <= 'g' ? Color.WHITE : Color.BLACK);
            switch (s) {
                case 'a': c.drawRect(x, y, r, y + b, p); break;
                case 'b': c.drawRect(r - v, y, r, n, p); break;
                case 'c': c.drawRect(r - v, m, r, u, p); break;
                case 'd': c.drawRect(x, u - b, r, u, p); break;
                case 'e': c.drawRect(x, m, x + v, u, p); break;
                case 'f': c.drawRect(x, y, x + v, n, p); break;
                case 'g': c.drawRect(x, m, r, n, p); break;
                case 'T': c.drawRect(x, y, x + 1, y + 1, p); break;
                case 'U': c.drawRect(r - 1, y, r, y + 1, p); break;
                case 'V': c.drawRect(x, u - 1, x + 1, u, p); break;
                case 'W': c.drawRect(r - 1, u - 1, r, u, p); break;
                case 'p': c.drawRect(r - 1, m, r, m + 1, p); break;
                case 'q': c.drawRect(r - 1, n - 1, r, n, p); break;
                case 'r': c.drawRect(x, m, x + 1, m + 1, p); break;
                default: c.drawRect(x, n - 1, x + 1, n, p);
            }
        }
        p.setColor(Color.WHITE);
    }

    /** The row of marks over the clock. */
    static final class Marks {
        private static final String[] ANTENNA = {"xxxxxxx", "x..x..x", ".x.x.x.", "..xxx..", "...x...", "...x...", "...x...", "...x...", "...x..."},
                MAIL = {"xxxxxxxxxxx", "xx.......xx", "x.xx...xx.x", "x...xxx...x", "x.........x", "x.........x", "xxxxxxxxxxx"},
                MISSED = {"x...x......", ".x.x..x....", "..x..xx....", "...xxxxxxxx", "..xx.....xx", "..xx.....xx"},
                SILENT = {"....x....x.", "...xx...x..", "xxxxx..x...", "xxxxx.x....", "xxxxxx.....", "...xx......", "..x.x......", ".x........."};
        private static long readAt = -1;
        private static int signal, unread, missed;
        private static boolean silent;

        /** Reads what the marks show, at most every 5 s. */
        private static void read() {
            long now = android.os.SystemClock.elapsedRealtime();
            OuterService s = OuterService.instance;
            if (s == null || readAt >= 0 && now - readAt < 5000) return;
            readAt = now;
            int[] k = OuterNotifListener.counts(); unread = k[0]; missed = k[1];
            try {
                android.telephony.SignalStrength ss = s.getSystemService(android.telephony.TelephonyManager.class).getSignalStrength();
                signal = ss == null ? 0 : ss.getLevel();
                silent = s.getSystemService(android.media.AudioManager.class).getRingerMode() != android.media.AudioManager.RINGER_MODE_NORMAL;
            } catch (RuntimeException e) { signal = 0; }
        }

        /** Signal at the left, battery at the right and, where there is room, mail, missed calls and silent between them. */
        static void row(Canvas c, Paint p, int width, boolean all) {
            read();
            dots(c, p, ANTENNA, 1, 1);
            for (int i = 0; i < 3; i++) if (signal > i) c.drawRect(9 + i * 3, 7 - i * 3, 11 + i * 3, 10, p);   // three bars, as on the phone; Android has four levels
            int x = width - 17, cells = PonyScenes.level < 0 ? 3 : (PonyScenes.level + 19) / 20;
            c.drawRect(x, 3, x + 2, 7, p); c.drawRect(x + 2, 1, x + 16, 2, p); c.drawRect(x + 2, 8, x + 16, 9, p); c.drawRect(x + 2, 1, x + 3, 9, p); c.drawRect(x + 15, 1, x + 16, 9, p);
            for (int i = 0; i < cells; i++) c.drawRect(x + 13 - i * 2, 3, x + 14 - i * 2, 7, p);
            if (!all) return;
            x = 28;
            if (unread > 0) { dots(c, p, MAIL, x, 2); x += 16; }
            if (missed > 0) { dots(c, p, MISSED, x, 2); x += 16; }
            if (silent) dots(c, p, SILENT, x, 1);
        }

        private static void dots(Canvas c, Paint p, String[] rows, int x, int y) {
            for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) if (rows[j].charAt(i) == 'x') c.drawRect(x + i, y + j, x + i + 1, y + j + 1, p);
        }
    }

    // ------------------------------------------------------------------ charging info screens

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
                Scenes.text(p, Lib.bold(tf), 22);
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
                Scenes.text(p, Lib.bold(tf), sm.isEmpty() ? 26 : 20);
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
            case 2: return new ChargeInfo(false, I_PCT | I_CLOCK, tf);
            case 3: return new PonyScenes.Androin(3000, true);
            case 5: return new PonyScenes.Androin(400, true);
            case 6:
                return new PonyScenes.Fluid(0, 0, true, true,
                        false, tf);
            default:
                return new PonyWater.Water(0, 0, true, true, tf);
        }
    }
}
