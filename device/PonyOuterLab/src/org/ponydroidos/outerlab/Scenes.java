package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Everything drawn on the 128x36 panel. White = lit, black = off. */
final class Scenes {
    static final int W = OuterDisplay.W, H = OuterDisplay.H;
    static final float[] SPEEDS = {1f, 2f, 4f, 8f, 0.25f, 0.5f};
    /** Side-key speed of the scene being drawn (set by the render loop), for clocks that aren't px based. */
    static float curSpeed = 1f;
    private static final int[] BAYER4 = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** Everything that can be on the outer screen. Those below only say what is different about them. */
    abstract static class Scene {
        boolean finished;
        float speedMul = 1f;
        int speedIdx;
        abstract void draw(Canvas c, Paint p, long ms);
        /** Draws one picture. */
        final void render(Canvas c, Paint p, long ms) { draw(c, p, ms); }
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
        p.setTypeface(tf == Lib.SMALL && size > 8 && size < 12 ? Typeface.DEFAULT : tf);   // it loses dots at these sizes
        p.setTextSize(size);
        return p;
    }

    /** Static, vertically centred lines. */
    static final class Text extends Scene {
        final String[] lines; final Typeface tf; final float size;
        /** A text of one or more lines. */
        Text(String s, Typeface tf, float size) { lines = s.split("\\\\n|\n"); this.tf = tf; this.size = size; }
        @Override boolean still() { return true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            text(p, tf, size);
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

    /** How a notification comes in. */
    enum Intro { NONE, WIPE, SLIDE, SPARKLE, BLINK, IRIS }
    /** How a notification is laid out. */
    enum Layout { TWO_LINES, ONE_LINE, CARD }

    /** Horizontal scroller for one line of text inside [x0, x1). */
    static final class Scroll {
        float off; boolean passed;

        /** Draws s; returns true once the text has scrolled fully past at least once (or fits). */
        boolean draw(Canvas c, Paint p, String s, float x0, float x1, float baseline, float dx) {
            float w = p.measureText(s);
            if (w <= x1 - x0) { c.drawText(s, x0, baseline, p); return true; }
            if (dx > 30) { off = 0; dx = 0; }   // K8q: back after a pause: from the beginning, not mid-sentence
            off -= dx;
            if (off < -w - 24) { off = x1 - x0; passed = true; }
            c.save();
            c.clipRect(x0, 0, x1, H);
            c.drawText(s, x0 + off, baseline, p);
            c.restore();
            return passed;
        }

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

    /** Bouncing ball. */
    static final class Ball extends Scene {
        private static final int R = 3, M = R + 1;
        float x = 5, y = 5, vx = 60, vy = 40; long last = -1;
        @Override boolean orientationFree() { return true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f) * speedMul; last = ms;   // K8o: a pause just resumes
            x += vx * dt; y += vy * dt;
            if (x < M || x > W - 1 - M) { vx = -vx; x = Math.max(M, Math.min(W - 1 - M, x)); }
            if (y < M || y > H - 1 - M) { vy = -vy; y = Math.max(M, Math.min(H - 1 - M, y)); }
            p.reset(); p.setColor(Color.WHITE);
            c.drawCircle(x, y, R, p);
            p.setStyle(Paint.Style.STROKE);
            c.drawRect(0, 0, W - 1, H - 1, p);
        }
    }

    /** Starfield. */
    static final class Stars extends Scene {
        private static final int N = 60, SPEED = 60;
        final float[] sx = new float[N], sy = new float[N], sz = new float[N];
        final Random r = new Random(); long last = -1;
        /** Stars in random places. */
        Stars() { for (int i = 0; i < N; i++) { sx[i] = r.nextFloat() * W; sy[i] = r.nextFloat() * H; sz[i] = 0.3f + r.nextFloat(); } }
        @Override boolean orientationFree() { return true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f) * speedMul; last = ms;   // K8o: a pause just resumes
            p.reset(); p.setColor(Color.WHITE);
            for (int i = 0; i < N; i++) {
                sx[i] -= sz[i] * SPEED * dt;   // nearer (bigger) stars move faster
                if (sx[i] < -2) { sx[i] = W + 2; sy[i] = r.nextFloat() * H; }
                if (sz[i] > 1f) c.drawRect(sx[i], sy[i], sx[i] + 2, sy[i] + 1, p); else c.drawPoint(sx[i], sy[i], p);
            }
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
