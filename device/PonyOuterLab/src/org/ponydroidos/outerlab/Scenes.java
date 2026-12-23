package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Everything drawn on the 128x36 panel. White = lit, black = off. */
final class Scenes {
    static final int W = OuterDisplay.W, H = OuterDisplay.H;
    static final float[] SPEEDS = {1f, 2f, 4f, 8f, 0.25f, 0.5f};
    /** How long text behaves; each place (general, notifications, now playing, lyrics) has its own. */
    static final class TextStyle {
        /** 0 = slide past the edges, 1 = fade in and out in place, 2 = slide with dithered edges, 3 = blink words. */
        int mode;
        /** Blink mode: ms each word stays up, ms of black between words (0 = none), also for text that fits. */
        int blinkMs = 400, gapMs = 150;
        boolean blinkAll = true;
    }
    /** Style of the scene being drawn right now (render thread only); set by Scene.render(). */
    static TextStyle st = new TextStyle();
    /** The general style: Text, Marquee, the resting screen, end cards. */
    static volatile TextStyle general = new TextStyle();
    /** Side-key speed of the scene being drawn (set by the render loop), for clocks that aren't px based. */
    static float curSpeed = 1f;
    static final int EDGE = 12;   // px of the edge fade
    private static final int[] BAYER4 = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** Everything that can be on the outer screen. Those below only say what is different about them. */
    abstract static class Scene {
        boolean finished;
        float speedMul = 1f;
        int speedIdx;
        TextStyle style;
        abstract void draw(Canvas c, Paint p, long ms);
        /** Draw with this scene's text style (if it has one). */
        final void render(Canvas c, Paint p, long ms) {
            TextStyle prev = st;
            if (style != null) st = style;
            try { draw(c, p, ms); } finally { st = prev; }
        }
        /** Tap cycles x2, x4, x8, x0.25, x0.5, then back to normal. */
        void onTap() { speedIdx = (speedIdx + 1) % SPEEDS.length; speedMul = SPEEDS[speedIdx]; }
        /** What a double tap does. */
        void onDoubleTap() { finished = true; }
        /** True when the picture only changes about once a second (clock, plain text): drawn at 1 fps then. */
        boolean still() { return false; }
        /** PonyDroidOS K7e: this scene's natural frame rate (0 = the engine's). */
        int fps() { return 0; }
        /** True for scenes whose tap means something else than speed (Blinker: next GIF, Notifications: next). */
        boolean ownsTap() { return false; }
        /** True for scenes with their own double-tap meaning (Blinker: random GIF, Notifications: dismiss). */
        boolean ownsDoubleTap() { return false; }
        /** The name for the log. */
        String name() { return getClass().getSimpleName(); }
        /** Looks fine either way up: lid flips are deferred until the next mode change. */
        boolean orientationFree() { return false; }
    }

    /** Gets the paint ready for text. */
    static Paint text(Paint p, Typeface tf, float size) {
        p.reset();
        p.setAntiAlias(false);
        p.setColor(Color.WHITE);
        float clean = Lib.cleanSize(tf, size);   // K10z: dot fonts lose dots at sizes they weren't drawn for
        p.setTypeface(clean == 0 ? Typeface.DEFAULT : tf);
        p.setTextSize(clean == 0 ? size : clean);
        if (clean != 0 && tf == Lib.font("VT323.ttf")) {
            p.setHinting(Paint.HINTING_OFF);
            if (clean == 16) p.setTextScaleX(1.25f);   // its dots are narrower than they are tall
        }
        return p;
    }

    /** Static, vertically centred lines. */
    static final class Text extends Scene {
        final String[] lines; final Typeface tf; final float size;
        /** A text of one or more lines. */
        Text(String s, Typeface tf, float size) { lines = s.split("\\\\n|\n"); this.tf = tf; this.size = size; }
        final Scroll blink = new Scroll();
        @Override boolean still() {
            TextStyle t = style != null ? style : general;
            return !(t.mode == 3 && t.blinkAll);
        }
        @Override void draw(Canvas c, Paint p, long ms) {
            text(p, tf, size);
            if (st.mode == 3 && st.blinkAll) {
                blink.draw(c, p, String.join(" ", lines), 0, W, baseline(p, 0, H), 0);
                return;
            }
            Paint.FontMetrics fm = p.getFontMetrics();
            float lh = fm.descent - fm.ascent;
            float y = (H - lh * lines.length) / 2f - fm.ascent;
            for (String l : lines) {
                float w = p.measureText(l);
                c.drawText(l, Math.max(0, (W - w) / 2f), y, p);
                y += lh;
            }
        }
    }

    /** Scrolling text; tap = faster, double tap = skip. */
    static final class Marquee extends Scene {
        final String s; final Typeface tf; final float size; final float pxPerSec;
        float x = W; long last = -1;
        long holdUntil;   // K8q: a moment on the beginning before it scrolls
        /** A text that runs by. */
        Marquee(String s, Typeface tf, float size, float pxPerSec) {
            this.s = s; this.tf = tf; this.size = size; this.pxPerSec = pxPerSec;
        }
        final Scroll fade = new Scroll();
        @Override void draw(Canvas c, Paint p, long ms) {
            text(p, tf, size);
            if (st.mode != 0) {
                float dx = last < 0 ? 0 : (ms - last) * pxPerSec * speedMul / 1000f;
                last = ms;
                Paint.FontMetrics fm = p.getFontMetrics();
                fade.draw(c, p, s, 0, W, (H - (fm.descent - fm.ascent)) / 2f - fm.ascent, dx);
                return;
            }
            if (last < 0 || ms - last > 1000) { x = 2; holdUntil = ms + 800; }   // K8q: (re)starts with the beginning showing
            else if (ms >= holdUntil) x -= (ms - last) * pxPerSec * speedMul / 1000f;
            last = ms;
            float w = p.measureText(s);
            if (x < -w) x = W;
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(s, x, (H - (fm.descent - fm.ascent)) / 2f - fm.ascent, p);
        }
    }

    /** How a notification comes in. */
    enum Intro { NONE, WIPE, SLIDE, SPARKLE, BLINK, IRIS }
    /** How a notification is laid out. */
    enum Layout { TWO_LINES, ONE_LINE, CARD }

    /** Horizontal scroller for one line of text inside [x0, x1). */
    static final class Scroll {
        float off; boolean passed;
        // fade mode: 0 fade in, 1 hold, 2 scroll to the end, 3 hold, 4 fade out
        int phase; long phaseStart = -1;
        Bitmap buf; Canvas bc; int[] px;

        /** Draws s; returns true once the text has scrolled fully past at least once (or fits). */
        boolean draw(Canvas c, Paint p, String s, float x0, float x1, float baseline, float dx) {
            float w = p.measureText(s);
            if (st.mode == 3 && st.blinkAll) return drawBlink(c, p, s, x0, x1, baseline);
            if (w <= x1 - x0) { c.drawText(s, x0, baseline, p); return true; }
            if (st.mode == 1) return drawFade(c, p, s, x0, x1, baseline, dx, w);
            if (st.mode == 3) return drawBlink(c, p, s, x0, x1, baseline);
            if (dx > 30) { off = 0; dx = 0; }   // K8q: back after a pause: from the beginning, not mid-sentence
            off -= dx;
            if (off < -w - 24) { off = x1 - x0; passed = true; }
            if (st.mode == 2) {
                int bw = Math.max(1, (int) (x1 - x0));
                ensure(bw);
                buf.eraseColor(Color.TRANSPARENT);
                bc.drawText(s, off, baseline, p);
                edgeFade(buf, px, off < 0, off + w > bw);
                c.drawBitmap(buf, x0, 0, null);
                return passed;
            }
            c.save();
            c.clipRect(x0, 0, x1, H);
            c.drawText(s, x0 + off, baseline, p);
            c.restore();
            return passed;
        }

        // blink mode: black, word 1, (black), word 2, ... then start over
        String[] words; String wordsOf; int word = -1; boolean gap;
        float wordStart = -1, clock; long lastNow = -1;

        /** Shows a long text word by word instead of moving it. */
        private boolean drawBlink(Canvas c, Paint p, String s, float x0, float x1, float baseline) {
            if (!s.equals(wordsOf)) { wordsOf = s; words = s.trim().split("\\s+"); word = -1; wordStart = -1; gap = true; }
            long real = android.os.SystemClock.uptimeMillis();
            clock += lastNow < 0 ? 0 : (real - lastNow) * curSpeed;   // side-key taps speed the blinking up
            lastNow = real;
            float now = clock;
            if (wordStart < 0) wordStart = now;
            float t = now - wordStart;
            int hold = Math.max(50, st.blinkMs), gapMs = Math.max(0, st.gapMs);
            if (gap) {
                if (t >= (word < 0 ? Math.max(gapMs, 200) : gapMs)) {
                    gap = false; word++; wordStart = now;
                    if (word >= words.length) { word = -1; gap = true; passed = true; }
                }
            } else if (t >= hold) {
                wordStart = now;
                if (gapMs > 0) gap = true;
                else { word++; if (word >= words.length) { word = -1; gap = true; passed = true; } }
            }
            if (gap || word < 0) return passed;
            String wd = words[word];
            float ww = p.measureText(wd);
            c.save();
            c.clipRect(x0, 0, x1, H);
            c.drawText(wd, ww <= x1 - x0 ? x0 + (x1 - x0 - ww) / 2f : x0, baseline, p);
            c.restore();
            return passed;
        }

        /** Room to draw in before it goes on the screen. */
        private void ensure(int bw) {
            if (buf == null || buf.getWidth() != bw) {
                buf = Bitmap.createBitmap(bw, H, Bitmap.Config.ARGB_8888);
                bc = new Canvas(buf);
                px = new int[bw * H];
            }
        }

        /** Moves a text with soft edges. */
        private boolean drawFade(Canvas c, Paint p, String s, float x0, float x1, float baseline, float dx, float w) {
            long now = android.os.SystemClock.uptimeMillis();
            if (phaseStart < 0) { phaseStart = now; phase = 0; off = 0; }
            long t = now - phaseStart;
            float end = (x1 - x0) - w;          // offset that shows the end of the text
            float vis = 1f;
            switch (phase) {
                case 0: vis = Math.min(1f, t / 400f); if (t >= 400) { phase = 1; phaseStart = now; } break;
                case 1: if (t >= 700) { phase = 2; phaseStart = now; } break;
                case 2: off -= dx; if (off <= end) { off = end; phase = 3; phaseStart = now; } break;
                case 3: if (t >= 700) { phase = 4; phaseStart = now; } break;
                default:
                    vis = Math.max(0f, 1f - t / 400f);
                    if (t >= 400) { passed = true; phase = 0; phaseStart = now; off = 0; vis = 0f; }
            }
            if (vis >= 1f) {
                c.save();
                c.clipRect(x0, 0, x1, H);
                c.drawText(s, x0 + off, baseline, p);
                c.restore();
                return passed;
            }
            ensure(Math.max(1, (int) (x1 - x0)));
            buf.eraseColor(Color.TRANSPARENT);
            bc.drawText(s, off, baseline, p);
            dissolve(buf, px, vis);
            c.drawBitmap(buf, x0, 0, null);
            return passed;
        }
    }

    /** Dithered ramp over the first/last EDGE px: text dissolves into the panel edges instead of being cut. */
    static void edgeFade(Bitmap b, int[] px, boolean left, boolean right) {
        int w = b.getWidth(), h = b.getHeight();
        if (w < EDGE * 3 || !(left || right)) return;
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int x = 0; x < EDGE; x++) {
            int lim = (x + 1) * 16 / (EDGE + 1);
            for (int y = 0; y < h; y++) {
                int t = BAYER4[(y & 3) * 4 + (x & 3)];
                if (left && t >= lim) px[y * w + x] = 0;
                if (right && BAYER4[(y & 3) * 4 + ((w - 1 - x) & 3)] >= lim) px[y * w + (w - 1 - x)] = 0;
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    /** Keeps roughly `amount` (0..1) of the lit pixels, in an ordered-dither pattern: a fade for a 1-bit panel. */
    static void dissolve(Bitmap b, int[] px, float amount) {
        int w = b.getWidth(), h = b.getHeight();
        b.getPixels(px, 0, w, 0, 0, w, h);
        int lim = (int) (amount * 16f + 0.5f);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if (BAYER4[(y & 3) * 4 + (x & 3)] >= lim) px[y * w + x] = 0;
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    /** An icon as a picture of this size. */
    static Bitmap iconBitmap(Drawable d, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        if (d != null) {
            Canvas ic = new Canvas(b);
            d.setBounds(0, 0, size, size);
            d.draw(ic);
        }
        return b;
    }

    /** Notification: intro animation, then icon + app + title + scrolling body in one of three layouts. */
    static final class Notification extends Scene {
        final Drawable iconDr; final String app, title, body; final Typeface tf; final Intro intro;
        final Layout layout; final boolean showApp; final float pxPerSec;
        final Scroll s1 = new Scroll(), s2 = new Scroll();
        Bitmap icon;
        long last = -1, start = -1;
        float shown;   // ms of card time, scaled by the side-key speed
        static final int INTRO_MS = 700, MIN_MS = 3000;
        final Random rnd = new Random(42);

        Notification(Drawable iconDr, String app, String title, String body, Typeface tf, Intro intro,
                     Layout layout, boolean showApp, float pxPerSec) {
            this.iconDr = iconDr; this.app = app; this.title = title; this.body = body; this.tf = tf;
            this.intro = intro; this.layout = layout; this.showApp = showApp; this.pxPerSec = pxPerSec;
        }

        /** The first line: app and title. */
        String head() {
            if (!showApp || app.isEmpty()) return title.isEmpty() ? app : title;
            return title.isEmpty() ? app : app + " · " + title;
        }

        @Override void draw(Canvas c, Paint p, long ms) {
            if (start < 0) start = ms;
            long t = ms - start;
            float dt = last < 0 ? 0 : (ms - last) * speedMul;
            last = ms;
            boolean introDone = t >= INTRO_MS || intro == Intro.NONE;
            if (introDone) shown += dt;
            drawContent(c, p, introDone ? dt * pxPerSec / 1000f : 0);
            if (!introDone) drawIntro(c, p, t / (float) INTRO_MS);
        }

        /** Draws the notification in its layout. */
        private void drawContent(Canvas c, Paint p, float dx) {
            boolean done;
            switch (layout) {
                case ONE_LINE: {
                    if (icon == null) icon = iconBitmap(iconDr, 32);
                    c.drawBitmap(icon, 0, 2, null);
                    text(p, Lib.bold(tf), 26);
                    String line = head() + (body.isEmpty() ? "" : ":  " + body);
                    done = s1.draw(c, p, line, 35, W, baseline(p, 0, H), dx);
                    break;
                }
                case CARD: {
                    if (icon == null) icon = iconBitmap(iconDr, 28);
                    c.drawBitmap(icon, 2, 4, null);
                    text(p, tf, 9);
                    c.drawText(app, 34, 8, p);
                    text(p, Lib.bold(tf), 11);
                    boolean a = s1.draw(c, p, title, 34, W, 20, dx);
                    text(p, tf, 10);
                    done = s2.draw(c, p, body, 34, W, 33, dx) && a;
                    break;
                }
                case TWO_LINES:
                default: {
                    if (icon == null) icon = iconBitmap(iconDr, 16);
                    c.drawBitmap(icon, 0, 1, null);
                    text(p, Lib.bold(tf), 16);
                    boolean a = s1.draw(c, p, head(), 18, W, baseline(p, 0, 18), dx);
                    text(p, tf, 16);
                    done = s2.draw(c, p, body.isEmpty() ? " " : body, 0, W, baseline(p, 18, 36), dx) && a;
                }
            }
            if (done && shown > MIN_MS) finished = true;
        }

        /** Draws how it comes in; k goes from 0 to 1. */
        private void drawIntro(Canvas c, Paint p, float k) {
            Paint m = new Paint();
            m.setColor(Color.BLACK);
            switch (intro) {
                case WIPE: c.drawRect(W * k, 0, W, H, m); break;
                case SLIDE:
                    c.drawColor(Color.BLACK);
                    c.save(); c.translate(W * (1 - k), 0); drawContent(c, p, 0); c.restore();
                    break;
                case SPARKLE:
                    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++)
                        if (rnd.nextFloat() > k) c.drawPoint(x, y, m);
                    break;
                case BLINK: if (((int) (k * 6) & 1) == 0) c.drawColor(Color.BLACK); break;
                case IRIS: {
                    android.graphics.Path path = new android.graphics.Path();
                    path.addRect(0, 0, W, H, android.graphics.Path.Direction.CW);
                    path.addCircle(W / 2f, H / 2f, k * 70, android.graphics.Path.Direction.CCW);
                    c.drawPath(path, m);
                    break;
                }
                default:
            }
        }
    }

    /** Baseline that vertically centres the current paint's text in [top, bottom). */
    static float baseline(Paint p, float top, float bottom) {
        Paint.FontMetrics fm = p.getFontMetrics();
        return top + (bottom - top - (fm.descent - fm.ascent)) / 2f - fm.ascent;
    }

    /**
     * Blinker: plays GIFs (stock Kyocera stickers etc.) in 1-3 tiles.
     * Tap = next, double tap = random. Tiles with bright corners (white or
     * transparent backgrounds) are inverted so the drawing lights up, not the box.
     */
    static final class Blinker extends Scene {
        final List<String> files; final int tiles; final boolean random; final int holdMs;
        final Movie[] movies; final String[] names;
        final Bitmap tile = Bitmap.createBitmap(H, H, Bitmap.Config.ARGB_8888);
        final Canvas tc = new Canvas(tile);
        final int[] px = new int[H * H];
        final Paint inv = new Paint();
        final Random r = new Random();
        int idx; long since = -1, last = -1; float clock;

        /** Shows GIFs, up to three beside each other. */
        Blinker(List<String> files, int tiles, boolean random, int holdMs) {
            this.files = files; this.tiles = Math.max(1, Math.min(3, tiles));
            this.random = random; this.holdMs = holdMs;
            movies = new Movie[this.tiles];
            names = new String[this.tiles];
            inv.setColorFilter(new ColorMatrixColorFilter(new float[] {
                    -1, 0, 0, 0, 255,  0, -1, 0, 0, 255,  0, 0, -1, 0, 255,  0, 0, 0, 1, 0}));
            idx = random ? r.nextInt(Math.max(1, files.size())) : 0;
            load();
        }

        /** Loads the present ones. */
        private void load() {
            for (int i = 0; i < tiles; i++) {
                movies[i] = null;
                if (files.isEmpty()) continue;
                String f = files.get((idx + i) % files.size());
                names[i] = f.substring(f.lastIndexOf('/') + 1);
                movies[i] = Movie.decodeFile(f);
            }
        }

        /** Goes so many further. */
        void step(int n) {
            if (files.isEmpty()) return;
            if (random) idx = r.nextInt(files.size());
            else idx = ((idx + n * tiles) % files.size() + files.size()) % files.size();
            load();
            since = -1;
        }

        @Override void onTap() { step(1); }
        @Override boolean ownsTap() { return true; }
        @Override void onDoubleTap() { idx = r.nextInt(Math.max(1, files.size())); load(); since = -1; }
        @Override boolean ownsDoubleTap() { return true; }
        @Override String name() { return "Blinker " + (names[0] == null ? "-" : names[0]); }

        @Override void draw(Canvas c, Paint p, long ms) {
            if (since < 0) since = ms;
            if (holdMs > 0 && ms - since > holdMs) step(1);
            clock += last < 0 ? 0 : (ms - last) * speedMul;
            last = ms;
            if (files.isEmpty()) {
                text(p, Typeface.DEFAULT, 10);
                c.drawText("no GIFs found", 4, 22, p);
                return;
            }
            float cell = W / (float) tiles;
            for (int i = 0; i < tiles; i++) {
                Movie m = movies[i];
                if (m == null || m.width() <= 0 || m.height() <= 0) continue;
                int dur = m.duration() > 0 ? m.duration() : 1000;
                m.setTime((int) (clock % dur));
                tc.drawColor(Color.WHITE, android.graphics.PorterDuff.Mode.SRC);
                float k = Math.min(H / (float) m.width(), H / (float) m.height());
                tc.save();
                tc.translate((H - m.width() * k) / 2f, (H - m.height() * k) / 2f);
                tc.scale(k, k);
                m.draw(tc, 0, 0);
                tc.restore();
                tile.getPixels(px, 0, H, 0, 0, H, H);
                int bright = 0;
                for (int q : new int[] {px[0], px[H - 1], px[H * (H - 1)], px[H * H - 1]})
                    if (((q >> 16 & 0xff) + (q >> 8 & 0xff) + (q & 0xff)) > 3 * 128) bright++;
                c.drawBitmap(tile, cell * i + (cell - H) / 2f, 0, bright >= 3 ? inv : null);
            }
        }
    }

    /** Now playing: 1-3 templated lines, each scrolling on its own. */
    static final class NowPlayingScene extends Scene {
        final String[] tpl; final Typeface tf; final float pxPerSec;
        final Scroll[] sc;
        long last = -1;
        /** What is playing, with lines the user can write. */
        NowPlayingScene(String[] tpl, Typeface tf, float pxPerSec) {
            this.tpl = tpl; this.tf = tf; this.pxPerSec = pxPerSec;
            sc = new Scroll[tpl.length];
            for (int i = 0; i < sc.length; i++) sc[i] = new Scroll();
        }
        @Override String name() { return "Now playing"; }
        @Override void onDoubleTap() { finished = true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            float dx = last < 0 ? 0 : (ms - last) * speedMul * pxPerSec / 1000f;
            last = ms;
            int n = tpl.length;
            float size = n == 1 ? 26 : n == 2 ? 16 : 11;
            float rowH = H / (float) n;
            if (org.ponydroidos.outerlab.NowPlaying.title.isEmpty()) {
                text(p, tf, 12);
                c.drawText("nothing played yet", 2, baseline(p, 0, H), p);
                return;
            }
            for (int i = 0; i < n; i++) {
                text(p, i == n - 1 ? Lib.bold(tf) : tf, size);
                String line = org.ponydroidos.outerlab.NowPlaying.expand(tpl[i]);
                sc[i].draw(c, p, line.isEmpty() ? " " : line, 0, W, baseline(p, rowH * i, rowH * (i + 1)), dx);
            }
            if (!org.ponydroidos.outerlab.NowPlaying.playing) {   // paused marker: two bars, top right
                p.reset(); p.setColor(Color.WHITE);
                c.drawRect(W - 6, 1, W - 5, 5, p);
                c.drawRect(W - 3, 1, W - 2, 5, p);
            }
        }
    }

    /** The clock. */
    static final class Clock extends Scene {
        final Typeface tf;
        final SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.getDefault());
        final SimpleDateFormat date = new SimpleDateFormat("EEE d MMM", Locale.getDefault());
        Clock(Typeface tf) { this.tf = tf; }
        @Override boolean still() { return true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            Date now = new Date();
            text(p, Lib.bold(tf), 24);
            String t = time.format(now);
            c.drawText(t, (W - p.measureText(t)) / 2f, 22, p);
            text(p, tf, 10);
            String d = date.format(now);
            c.drawText(d, (W - p.measureText(d)) / 2f, 34, p);
        }
    }

    // ------------------------------------------------------------ shapes for stars / ball

    static final String[] SHAPES = {"Dot / circle", "Ring", "Square", "Plus", "Star", "Heart", "Sparkle", "Image file"};
    static final int SH_IMAGE = 7;

    /** Loads a still image (or a GIF's first frame) scaled to size x size; bright backgrounds are inverted. */
    static Bitmap loadShapeImage(String path, int size) {
        if (path == null || path.isEmpty() || size < 1) return null;
        Bitmap b = android.graphics.BitmapFactory.decodeFile(path);
        if (b == null) {
            Movie m = Movie.decodeFile(path);
            if (m == null || m.width() <= 0) return null;
            b = Bitmap.createBitmap(m.width(), m.height(), Bitmap.Config.ARGB_8888);
            Canvas mc = new Canvas(b);
            mc.drawColor(Color.TRANSPARENT);
            m.setTime(0);
            m.draw(mc, 0, 0);
        }
        float k = Math.min(size / (float) b.getWidth(), size / (float) b.getHeight());
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.translate((size - b.getWidth() * k) / 2f, (size - b.getHeight() * k) / 2f);
        oc.scale(k, k);
        Paint fp = new Paint(Paint.FILTER_BITMAP_FLAG);
        int q = b.getPixel(0, 0);
        boolean bright = (q >>> 24) > 128 && ((q >> 16 & 0xff) + (q >> 8 & 0xff) + (q & 0xff)) > 3 * 128;
        if (bright) fp.setColorFilter(new ColorMatrixColorFilter(new float[] {
                -1, 0, 0, 0, 255,  0, -1, 0, 0, 255,  0, 0, -1, 0, 255,  0, 0, 0, 1, 0}));
        oc.drawBitmap(b, 0, 0, fp);
        return out;
    }

    private static final android.graphics.Path sPath = new android.graphics.Path();

    /** Draws one shape of radius r centred on (x, y). */
    static void drawShape(Canvas c, Paint p, int shape, float x, float y, float r, Bitmap img) {
        p.reset();
        p.setColor(Color.WHITE);
        if (r < 1.01f && shape != SH_IMAGE) { c.drawPoint(x, y, p); return; }
        switch (shape) {
            case 1: p.setStyle(Paint.Style.STROKE); c.drawCircle(x, y, r - 0.5f, p); break;
            case 2: c.drawRect(x - r, y - r, x + r, y + r, p); break;
            case 3: {
                float t = Math.max(1f, r / 3f);
                c.drawRect(x - r, y - t / 2f, x + r, y + t / 2f, p);
                c.drawRect(x - t / 2f, y - r, x + t / 2f, y + r, p);
                break;
            }
            case 4: {   // five-pointed star
                sPath.reset();
                for (int i = 0; i < 10; i++) {
                    double ang = -Math.PI / 2 + i * Math.PI / 5;
                    float rr = (i & 1) == 0 ? r : r * 0.45f;
                    float px = x + (float) (Math.cos(ang) * rr), py = y + (float) (Math.sin(ang) * rr);
                    if (i == 0) sPath.moveTo(px, py); else sPath.lineTo(px, py);
                }
                sPath.close();
                c.drawPath(sPath, p);
                break;
            }
            case 5: {   // heart
                sPath.reset();
                sPath.moveTo(x, y + r);
                sPath.cubicTo(x - r * 1.6f, y - r * 0.2f, x - r * 0.6f, y - r * 1.4f, x, y - r * 0.4f);
                sPath.cubicTo(x + r * 0.6f, y - r * 1.4f, x + r * 1.6f, y - r * 0.2f, x, y + r);
                sPath.close();
                c.drawPath(sPath, p);
                break;
            }
            case 6: {   // four-point sparkle
                sPath.reset();
                float k = r * 0.25f;
                sPath.moveTo(x, y - r); sPath.lineTo(x + k, y - k); sPath.lineTo(x + r, y); sPath.lineTo(x + k, y + k);
                sPath.lineTo(x, y + r); sPath.lineTo(x - k, y + k); sPath.lineTo(x - r, y); sPath.lineTo(x - k, y - k);
                sPath.close();
                c.drawPath(sPath, p);
                break;
            }
            case SH_IMAGE:
                if (img != null) { c.drawBitmap(img, x - img.getWidth() / 2f, y - img.getHeight() / 2f, null); break; }
                // no image: fall through to a dot
            default: c.drawCircle(x, y, r, p);
        }
    }

    /** Bouncing ball: any shape or image, radius 1..16 px (the panel is only 36 px tall). */
    static final class Ball extends Scene {
        static final int MAX_R = 16;
        @Override boolean orientationFree() { return true; }
        final int shape; final float r; final boolean box; final Bitmap img;
        float x = 10, y = 10, vx = 60, vy = 40; long last = -1;
        /** A ball as it was at first. */
        Ball() { this(0, 3, true, null); }
        /** A ball with a shape, a size and maybe a picture. */
        Ball(int shape, int radius, boolean box, String imgPath) {
            this.shape = shape; this.r = Math.max(1, Math.min(MAX_R, radius)); this.box = box;
            img = shape == SH_IMAGE ? loadShapeImage(imgPath, (int) (this.r * 2)) : null;
            x = this.r + 2; y = this.r + 2;
        }
        @Override void draw(Canvas c, Paint p, long ms) {
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f) * speedMul; last = ms;   // K8o: a pause just resumes
            float m = r + (box ? 1 : 0);
            x += vx * dt; y += vy * dt;
            if (x < m || x > W - 1 - m) { vx = -vx; x = Math.max(m, Math.min(W - 1 - m, x)); }
            if (y < m || y > H - 1 - m) { vy = -vy; y = Math.max(m, Math.min(H - 1 - m, y)); }
            drawShape(c, p, shape, x, y, r, img);
            if (box) {
                p.reset(); p.setColor(Color.WHITE);
                p.setStyle(Paint.Style.STROKE);
                c.drawRect(0, 0, W - 1, H - 1, p);
            }
        }
    }

    /** Starfield: any shape or image, count and max size adjustable (size capped at 12 px). */
    static final class Stars extends Scene {
        static final int MAX_SIZE = 12;
        @Override boolean orientationFree() { return true; }
        final int n, shape, maxSize; final float speed;
        final float[] sx, sy, sz;
        final Bitmap[] imgs = new Bitmap[MAX_SIZE + 1];
        final Random r = new Random(); long last = -1;
        /** Stars as they were at first. */
        Stars() { this(60, 0, 2, 60, null); }
        /** Stars with a number, shape, size and speed. */
        Stars(int count, int shape, int maxSize, int speed, String imgPath) {
            n = Math.max(1, Math.min(200, count)); this.shape = shape;
            this.maxSize = Math.max(1, Math.min(MAX_SIZE, maxSize)); this.speed = speed;
            sx = new float[n]; sy = new float[n]; sz = new float[n];
            for (int i = 0; i < n; i++) { sx[i] = r.nextFloat() * W; sy[i] = r.nextFloat() * H; sz[i] = 0.3f + r.nextFloat(); }
            if (shape == SH_IMAGE) for (int s = 1; s <= this.maxSize; s++) imgs[s] = loadShapeImage(imgPath, s);
        }
        @Override void draw(Canvas c, Paint p, long ms) {
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f) * speedMul; last = ms;   // K8o: a pause just resumes
            p.reset(); p.setColor(Color.WHITE);
            for (int i = 0; i < n; i++) {
                sx[i] -= sz[i] * speed * dt;   // nearer (bigger) stars move faster
                if (sx[i] < -maxSize) { sx[i] = W + maxSize; sy[i] = r.nextFloat() * H; }
                int size = Math.max(1, Math.round(sz[i] / 1.3f * maxSize));
                if (maxSize <= 2 && shape == 0) {   // the classic look
                    if (sz[i] > 1f) c.drawRect(sx[i], sy[i], sx[i] + 2, sy[i] + 1, p);
                    else c.drawPoint(sx[i], sy[i], p);
                    continue;
                }
                drawShape(c, p, shape, sx[i], sy[i], size / 2f, imgs[Math.min(MAX_SIZE, size)]);
            }
        }
    }

    /** Full-panel checkerboard flip: worst case for the SPI link, shows the real fps. */
    static final class FpsTest extends Scene {
        @Override boolean orientationFree() { return true; }
        int n;
        @Override void draw(Canvas c, Paint p, long ms) {
            p.reset(); p.setColor(Color.WHITE);
            int ph = n++ & 1;
            for (int y = 0; y < H; y += 4) for (int x = 0; x < W; x += 4)
                if ((((x + y) >> 2) & 1) == ph) c.drawRect(x, y, x + 4, y + 4, p);
        }
    }

    // ------------------------------------------------------------ lyrics

    /** One parsed LRC file: sorted times (ms) and lines. */
    static final class Lrc {
        final long[] t; final String[] l;
        /** Lyrics with their times. */
        Lrc(long[] t, String[] l) { this.t = t; this.l = l; }
        private static final java.util.regex.Pattern TAG =
                java.util.regex.Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");
        private static final java.util.regex.Pattern OFFSET =
                java.util.regex.Pattern.compile("\\[offset:\\s*([+-]?\\d+)\\s*\\]", java.util.regex.Pattern.CASE_INSENSITIVE);

        /** null if the text has no timestamps. Handles [mm:ss.xx], repeated tags, <word> tags and [offset:]. */
        static Lrc parse(String src) {
            if (src == null || src.isEmpty()) return null;
            long fileOff = 0;
            java.util.regex.Matcher om = OFFSET.matcher(src);
            if (om.find()) try { fileOff = Long.parseLong(om.group(1)); } catch (NumberFormatException ignored) { }
            java.util.List<long[]> idx = new java.util.ArrayList<>();
            java.util.List<String> lines = new java.util.ArrayList<>();
            for (String raw : src.split("\r?\n")) {
                java.util.regex.Matcher m = TAG.matcher(raw);
                java.util.List<Long> times = new java.util.ArrayList<>();
                int end = 0;
                while (m.find() && m.start() == end) {
                    long ms = Long.parseLong(m.group(1)) * 60000L + Long.parseLong(m.group(2)) * 1000L;
                    String f = m.group(3);
                    if (f != null) ms += f.length() == 1 ? Long.parseLong(f) * 100 : f.length() == 2 ? Long.parseLong(f) * 10 : Long.parseLong(f);
                    times.add(ms);
                    end = m.end();
                }
                if (times.isEmpty()) continue;
                String text = raw.substring(end).replaceAll("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>", "").trim();
                for (long ms : times) { idx.add(new long[] {ms - fileOff, lines.size()}); lines.add(text); }
            }
            if (idx.isEmpty()) return null;
            idx.sort((a, b) -> Long.compare(a[0], b[0]));
            long[] t = new long[idx.size()]; String[] l = new String[idx.size()];
            for (int i = 0; i < t.length; i++) { t[i] = idx.get(i)[0]; l[i] = lines.get((int) idx.get(i)[1]); }
            return new Lrc(t, l);
        }

        /** Which line belongs to this moment. */
        int at(long pos) {
            int lo = 0, hi = t.length - 1, r = -1;
            while (lo <= hi) { int mid = (lo + hi) >>> 1; if (t[mid] <= pos) { r = mid; lo = mid + 1; } else hi = mid - 1; }
            return r;
        }
    }

    /**
     * Lyrics from the player's session extras (Sonarium: lyrics.lrc / lyrics.plain / lyrics.offset_ms).
     * Synced LRC follows the playback position; plain text is spread over the track length;
     * no lyrics at all falls back to Now playing.
     */
    static final class Lyrics extends Scene {
        final Typeface tf; final float pxPerSec; final boolean showNext; final long userOffset;
        final NowPlayingScene fallback;
        /** Text sizes: current line and next line (two-line view), or the single line. */
        float size1 = 16, size2 = 12, sizeOne = 22;
        Scroll cur = new Scroll(), nxt = new Scroll();
        String src; Lrc lrc; String[] plain; int lastIdx = -2; long last = -1;

        /** Lyrics; without them it shows what is playing. */
        Lyrics(Typeface tf, float pxPerSec, boolean showNext, long userOffset, String[] npTpl) {
            this.tf = tf; this.pxPerSec = pxPerSec; this.showNext = showNext; this.userOffset = userOffset;
            fallback = new NowPlayingScene(npTpl, tf, pxPerSec);
        }
        @Override String name() { return lrc != null ? "Lyrics (synced)" : plain != null ? "Lyrics (plain)" : "Lyrics -> Now playing"; }

        /** Reads the lyrics when the song changed. */
        private void load() {
            String l = NowPlaying.lyricsLrc, p = NowPlaying.lyricsPlain;
            String key = l + "\u0000" + p;
            if (key.equals(src)) return;
            src = key;
            lrc = Lrc.parse(l);
            if (lrc == null && !l.isEmpty() && p.isEmpty()) p = l;   // "lrc" without tags = plain
            plain = null;
            if (lrc == null && !p.isEmpty()) {
                java.util.List<String> ls = new java.util.ArrayList<>();
                for (String x : p.split("\r?\n")) if (!x.trim().isEmpty()) ls.add(x.trim());
                if (!ls.isEmpty()) plain = ls.toArray(new String[0]);
            }
            lastIdx = -2;
        }

        @Override void draw(Canvas c, Paint p, long ms) {
            load();
            if (lrc == null && plain == null) { fallback.speedMul = speedMul; fallback.render(c, p, ms); return; }
            float dx = last < 0 ? 0 : (ms - last) * speedMul * pxPerSec / 1000f;
            last = ms;
            long pos = NowPlaying.position() + NowPlaying.lyricsOffset + userOffset;
            String a, b;
            int i;
            if (lrc != null) {
                i = lrc.at(pos);
                a = i < 0 ? "♪" : lrc.l[i];
                b = i + 1 < lrc.l.length ? lrc.l[i + 1] : "";
                if (a.isEmpty()) a = "♪";
            } else {
                long dur = NowPlaying.duration;
                i = dur > 0 ? (int) Math.min(plain.length - 1, Math.max(0, pos * plain.length / dur)) : 0;
                a = plain[i];
                b = i + 1 < plain.length ? plain[i + 1] : "";
            }
            if (i != lastIdx) { lastIdx = i; cur = new Scroll(); nxt = new Scroll(); }
            if (showNext) {
                // rows share the panel in proportion to their text sizes, with a dotted divider between
                int split = Math.round(H * size1 / (size1 + size2));
                split = Math.max(8, Math.min(H - 8, split));
                text(p, Lib.bold(tf), size1);
                cur.draw(c, p, a, 0, W, baseline(p, 0, split), dx);
                text(p, tf, size2);
                nxt.draw(c, p, b.isEmpty() ? " " : b, 0, W, baseline(p, split + 1, H), dx);
                p.reset(); p.setColor(Color.WHITE);
                for (int x = 0; x < W; x += 2) c.drawPoint(x, split, p);
            } else {
                text(p, Lib.bold(tf), sizeOne);
                cur.draw(c, p, a, 0, W, baseline(p, 0, H), dx);
            }
        }
    }

    // ------------------------------------------------------------ notifications mode

    /** What we show of a notification. */
    static final class NotifItem {
        final android.graphics.drawable.Drawable icon; final String app, title, body, key;
        /** A notification with its texts. */
        NotifItem(android.graphics.drawable.Drawable icon, String app, String title, String body, String key) {
            this.icon = icon; this.app = app; this.title = title; this.body = body; this.key = key;
        }
    }

    /** Where the notifications come from. */
    interface NotifSource {
        List<NotifItem> snapshot();
        void dismiss(String key);
    }

    /**
     * Notifications as a mode: walks the active notifications one by one, then an optional end card,
     * then starts over or hands over to the next mode. Tap = next, double tap = dismiss.
     */
    static final class NotifList extends Scene {
        final NotifSource srcs; final Typeface tf; final Intro intro; final Layout layout;
        final boolean showApp; final float pxPerSec;
        final Scene endCard; final long endMs; final boolean thenNext; final String emptyText;
        List<NotifItem> items; int idx; Scene card; long endStart = -1;
        volatile boolean dismissReq, skipReq;
        Runnable onDone;

        NotifList(NotifSource src, Typeface tf, Intro intro, Layout layout, boolean showApp, float pxPerSec,
                  Scene endCard, long endMs, boolean thenNext, String emptyText) {
            this.srcs = src; this.tf = tf; this.intro = intro; this.layout = layout; this.showApp = showApp;
            this.pxPerSec = pxPerSec; this.endCard = endCard; this.endMs = endMs; this.thenNext = thenNext;
            this.emptyText = emptyText;
        }
        @Override String name() {
            if (items == null) return "Notifications";
            return card == null ? "Notifications end" : "Notifications " + (idx + 1) + "/" + items.size();
        }
        @Override void onTap() { skipReq = true; }
        // K8q: the side key is ours only while a notification is up; an empty list or the end card lets it go
        @Override boolean ownsTap() { return card != null; }
        @Override void onDoubleTap() { dismissReq = true; }
        @Override boolean ownsDoubleTap() { return card != null; }

        /** Starts again with the first. */
        private void restart() {
            items = srcs.snapshot();
            idx = -1;
            next();
        }

        /** The next one. */
        private void next() {
            idx++;
            endStart = -1;
            card = idx < items.size() ? item(items.get(idx)) : null;
        }

        /** One notification as a scene. */
        private Scene item(NotifItem n) {
            Scene sc = new Notification(n.icon, n.app, n.title, n.body, tf, intro, layout, showApp, pxPerSec);
            sc.style = style;
            return sc;
        }

        @Override void draw(Canvas c, Paint p, long ms) {
            if (items == null) restart();
            if (dismissReq) {
                dismissReq = false;
                if (card != null) { srcs.dismiss(items.get(idx).key); next(); }
            }
            if (skipReq) {
                skipReq = false;
                if (card != null) next(); else { endStart = 0; }
            }
            if (card != null) {
                card.speedMul = speedMul;
                card.render(c, p, ms);
                if (card.finished) next();
                return;
            }
            // past the last one (or none at all)
            if (items.isEmpty()) {
                text(p, tf, 12);
                String e = emptyText.isEmpty() ? " " : emptyText;
                c.drawText(e, Math.max(0, (W - p.measureText(e)) / 2f), baseline(p, 0, H), p);
                if (endStart < 0) endStart = ms;
                if (ms - endStart > Math.max(2000, endMs)) { endStart = -1; done(); }
                return;
            }
            if (endCard != null) {
                if (endStart < 0) endStart = ms;
                if (endStart > 0) endCard.render(c, p, ms);
                if (endStart > 0 && ms - endStart < endMs) return;
            }
            done();
        }

        /** After the last one. */
        private void done() {
            if (thenNext && onDone != null) { Runnable r = onDone; r.run(); }
            restart();
        }
    }

    /** Still image card for the end of the notification walk (GIFs use Blinker). Bright backgrounds are inverted. */
    static final class ImageCard extends Scene {
        @Override boolean still() { return true; }
        Bitmap img; final Paint inv = new Paint(); boolean invert; String error = "";
        /** A picture from a file. */
        ImageCard(String path) {
            Bitmap b = android.graphics.BitmapFactory.decodeFile(path);
            if (b == null) { error = "can't decode " + path; return; }
            float k = Math.min(W / (float) b.getWidth(), H / (float) b.getHeight());
            int w = Math.max(1, Math.round(b.getWidth() * k)), h = Math.max(1, Math.round(b.getHeight() * k));
            img = Bitmap.createScaledBitmap(b, w, h, true);
            int bright = 0;
            for (int q : new int[] {img.getPixel(0, 0), img.getPixel(w - 1, 0), img.getPixel(0, h - 1), img.getPixel(w - 1, h - 1)})
                if ((q >>> 24) > 128 && ((q >> 16 & 0xff) + (q >> 8 & 0xff) + (q & 0xff)) > 3 * 128) bright++;
            invert = bright >= 3;
            inv.setColorFilter(new ColorMatrixColorFilter(new float[] {
                    -1, 0, 0, 0, 255,  0, -1, 0, 0, 255,  0, 0, -1, 0, 255,  0, 0, 0, 1, 0}));
        }
        @Override void draw(Canvas c, Paint p, long ms) {
            if (img == null) { text(p, Typeface.DEFAULT, 9); c.drawText(error, 0, 20, p); return; }
            c.drawBitmap(img, (W - img.getWidth()) / 2f, (H - img.getHeight()) / 2f, invert ? inv : null);
        }
    }

    /** Incoming / ongoing call: who it is, and a timer once answered. */
    static final class CallCard extends Scene {
        final Typeface tf; final float pxPerSec;
        volatile String who = "", number = "";
        volatile boolean ringing = true, silenced;
        volatile long answeredAt = -1;
        final Scroll name = new Scroll();
        long last = -1;
        /** The card for a call. */
        CallCard(Typeface tf, float pxPerSec) { this.tf = tf; this.pxPerSec = pxPerSec; }
        @Override String name() { return ringing ? "Incoming call" : "In call"; }
        @Override void onDoubleTap() { }
        /** Draws who calls, or how long it has been. */
        @Override void draw(Canvas c, Paint p, long ms) {
            float dx = last < 0 ? 0 : (ms - last) * pxPerSec / 1000f;
            last = ms;
            text(p, tf, 10);
            String top;
            if (ringing) top = silenced ? "Incoming call (silent)" : "Incoming call";
            else {
                long s = answeredAt < 0 ? 0 : (android.os.SystemClock.elapsedRealtime() - answeredAt) / 1000;
                top = String.format(Locale.ROOT, "In call  %d:%02d", s / 60, s % 60);
            }
            // ringing: the header blinks so it reads as a call from across the room
            if (!ringing || ((ms / 500) & 1) == 0) c.drawText(top, 0, 9, p);
            text(p, Lib.bold(tf), 16);
            String w = who.isEmpty() ? (number.isEmpty() ? "Unknown" : number) : who;
            name.draw(c, p, w, 0, W, baseline(p, 11, 29), dx);
            if (!who.isEmpty() && !number.isEmpty()) {
                text(p, tf, 9);
                c.drawText(number, 0, 35, p);
            }
        }
    }
}
