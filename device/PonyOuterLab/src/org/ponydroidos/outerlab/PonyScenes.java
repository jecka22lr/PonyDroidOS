package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.Collections;
import java.util.Locale;

/** PonyDroidOS K5e-K5g: charging, unplug and call-ended screens, plus screen-change transitions. */
final class PonyScenes {
    static final int W = Scenes.W, H = Scenes.H;
    private static final int[] BAYER4 = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** Live battery numbers, kept up to date by OuterService from ACTION_BATTERY_CHANGED. */
    static volatile int level = -1, voltageMv, currentMa;
    static volatile boolean charging;

    // ------------------------------------------------------------------ the fluid battery

    /**
     * The battery as a wavy liquid. mode: 0 = live charging screen (never ends), 1 = plug-in animation
     * (fills up to the level, then holds), 2 = unplug animation (drains away). The percentage inverts
     * exactly where the liquid covers it.
     */
    static final class Fluid extends Scenes.Scene {
        final int mode; final long holdMs; final boolean ltr, outline, fadeEdge; final Typeface tf;
        final Bitmap buf = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        final Bitmap mask = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        final Canvas mc = new Canvas(mask);
        final int[] px = new int[W * H], mp = new int[W * H];
        long start = -1;
        /** K5g: where an interrupted plug / unplug animation was, so the next one carries on from there. */
        volatile float fromK = -1, shownK = -1;
        /** The older water for charging: mode says whether it stays, comes or goes. */
        Fluid(int mode, long holdMs, boolean leftToRight, boolean outline, boolean fadeEdge, Typeface tf) {
            this.mode = mode; this.holdMs = holdMs; this.ltr = leftToRight; this.outline = outline;
            this.fadeEdge = fadeEdge; this.tf = tf;
        }
        @Override String name() { return mode == 2 ? "Unplugged" : "Charging"; }
        @Override void onDoubleTap() { if (mode != 0) finished = true; }
        /** Draws the water as high as the battery is full. */
        @Override void draw(Canvas c, Paint p, long ms) {
            if (start < 0) start = ms;
            long t = ms - start;
            int lvl = Math.max(0, Math.min(100, level < 0 ? 50 : level));
            float k;   // how full, 0..1
            if (mode == 1) { float f = fromK >= 0 ? fromK : 0f; k = f + (lvl / 100f - f) * Math.min(1f, t / 1200f); }
            else if (mode == 2) { float f = fromK >= 0 ? fromK : lvl / 100f; k = f * Math.max(0f, 1f - t / 1500f); }
            else k = lvl / 100f;
            shownK = k;
            if (mode != 0 && t > (mode == 2 ? 1500 : 1200) + holdMs) finished = true;

            // body of the battery: x0..x1, y0..y1, a tip on the far side
            final int x0 = 3, x1 = W - 8, y0 = 3, y1 = H - 4;
            int inner = x1 - x0 - 3;
            float base = inner * k;
            float wave = 1.3f + (charging || mode == 1 ? 0.4f : 0f);
            float ph = ms / 1000f * 1.4f;   // K5f: shared clock, so the plug-in fill flows straight into the live screen; K7a: a bit livelier
            // K7a: the accelerometer tips the liquid toward the low side and a shake makes it slosh
            PonyFaces.fluidAt = System.currentTimeMillis();
            float sl = PonyFaces.slosh;
            PonyFaces.slosh = sl * 0.95f;
            float shift = k > 0 ? PonyFaces.lean * (ltr ? 10f : -10f) : 0f;
            float sw = wave * (1f + sl * 5f);

            // text mask
            Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 16);
            mask.eraseColor(Color.BLACK);
            String s = mode == 2 ? "Unplugged" : lvl + "%";
            if (mode == 2) p.setTextSize(13);
            float tw = p.measureText(s);
            mc.drawText(s, (W - tw) / 2f, Scenes.baseline(p, y0, y1), p);
            mask.getPixels(mp, 0, W, 0, 0, W, H);

            for (int y = 0; y < H; y++) {
                // K5f: long, slow swells instead of a spiky edge
                float e = base + shift + (float) Math.sin(y * 0.16 + ph * 2.2) * sw + (float) Math.sin(y * 0.07 - ph * 1.3) * sw * 0.5f
                        + (float) Math.sin(y * 0.31 + ph * 3.7) * sw * 0.2f;
                for (int x = 0; x < W; x++) {
                    boolean on = false;
                    boolean inside = x > x0 + 1 && x < x1 - 1 && y > y0 + 1 && y < y1 - 1;
                    if (inside && k > 0) {
                        float d = ltr ? (x - x0 - 2) : (x1 - 2 - x);   // distance from the side it fills from
                        if (d < e) on = true;
                        if (fadeEdge && on && e - d < 4) on = (e - d) * 4 > BAYER4[(y & 3) * 4 + (x & 3)];
                    }
                    if (outline) {
                        boolean frame = ((x == x0 || x == x1) && y >= y0 && y <= y1) || ((y == y0 || y == y1) && x >= x0 && x <= x1);
                        boolean tip = (ltr ? (x > x1 && x <= x1 + 3) : (x < x0 && x >= x0 - 3)) && y >= H / 2 - 5 && y <= H / 2 + 4;
                        if (frame || tip) on = true;
                    }
                    boolean txt = (mp[y * W + x] & 0xff) > 128;
                    px[y * W + x] = (on ^ txt) ? 0xffffffff : 0xff000000;
                }
            }
            buf.setPixels(px, 0, W, 0, 0, W, H);
            c.drawBitmap(buf, 0, 0, null);
        }
    }

    // ------------------------------------------------------------------ call ended

    /** "Call ended" + time (or "Missed call" / "Declined" + who): blinks twice, then closes like an iris. */
    static final class CallEnded extends Scenes.Scene {
        final String top, bottom; final Typeface tf; final long holdMs; long start = -1;
        /** A card for a moment after a call. */
        CallEnded(String top, String bottom, Typeface tf, long holdMs) {
            this.top = top; this.bottom = bottom; this.tf = tf; this.holdMs = holdMs;
        }
        @Override String name() { return top; }
        /** Draws the card, then fades it. */
        @Override void draw(Canvas c, Paint p, long ms) {
            if (start < 0) start = ms;
            long t = ms - start;
            if (t > holdMs + 500) { finished = true; return; }
            if (t < 800 && ((t / 200) & 1) == 1) return;   // two blinks
            Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 13);
            float w = p.measureText(top);
            c.drawText(top, (W - w) / 2f, 14, p);
            Scenes.text(p, tf, 11);
            w = p.measureText(bottom);
            c.drawText(bottom, Math.max(0, (W - w) / 2f), 30, p);
            if (t > holdMs) {   // iris close
                float r = (float) Math.hypot(W / 2.0, H / 2.0) * (1f - (t - holdMs) / 500f);
                Paint b = new Paint();
                b.setColor(Color.BLACK);
                b.setStyle(Paint.Style.STROKE);
                b.setStrokeWidth(W);
                c.drawCircle(W / 2f, H / 2f, Math.max(0, r) + W / 2f, b);
            }
        }
    }

    /** Any scene for a fixed time (custom text, image or GIF for plug / call-ended events). */
    static final class Timed extends Scenes.Scene {
        final Scenes.Scene in; final long ms; long start = -1;
        String tag = "";   // K5g: "plug" for plug-in / unplug content
        /** Shows another scene, but only for a while. */
        Timed(Scenes.Scene in, long ms) { this.in = in; this.ms = ms; style = in.style; }
        @Override String name() { return in.name(); }
        /** Draws that scene until the time is up. */
        @Override void draw(Canvas c, Paint p, long now) {
            if (start < 0) start = now;
            if (now - start > ms) { finished = true; return; }
            in.render(c, p, now);
        }
    }

    /** Custom content for an event: text, or an image / GIF file. Null when the file can't be used. */
    static Scenes.Scene custom(String textOrPath, Typeface tf, float size, long ms) {
        String v = textOrPath == null ? "" : textOrPath.trim();
        Scenes.Scene s;
        String low = v.toLowerCase(Locale.ROOT);
        if (low.equals("androin") || low.equals("androin fast")) s = new Androin(low.endsWith("fast") ? 400 : 3000, true);
        else if (low.startsWith("/") && low.endsWith(".gif")) s = new Scenes.Blinker(Collections.singletonList(v), 1, false, 0);
        else if (low.startsWith("/")) s = new Scenes.ImageCard(v);
        else s = new Scenes.Text(v.isEmpty() ? "Hi!" : v, tf, size);
        return new Timed(s, ms);
    }

    /** "androin": the spinning glowing Android robot. periodMs = one full turn (3000 normal, 400 = spiiiin). */
    static final class Androin extends Scenes.Scene {
        final long periodMs; final boolean rays;
        final AndroinArt art = new AndroinArt(W, H);
        final Bitmap buf = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        final int[] out = new int[W * H];
        float turn; long last = -1;
        /** The turning androin. */
        Androin(long periodMs, boolean rays) { this.periodMs = periodMs; this.rays = rays; }
        @Override String name() { return "androin"; }
        @Override boolean orientationFree() { return false; }
        /** Turns it and draws it. */
        @Override void draw(Canvas c, Paint p, long ms) {
            if (last >= 0) turn += (ms - last) * speedMul / (float) periodMs;   // side-key speed-up works here too
            last = ms;
            art.draw(turn % 1f * Math.PI * 2, ms, rays);
            for (int i = 0; i < out.length; i++) out[i] = art.px[i] != 0 ? 0xffffffff : 0xff000000;
            buf.setPixels(out, 0, W, 0, 0, W, H);
            c.drawBitmap(buf, 0, 0, null);
        }
    }

    /** K5g: a plug-in or unplug animation (these interrupt each other). */
    static boolean isPlug(Scenes.Scene s) {
        return (s instanceof PonyWater.Water && ((PonyWater.Water) s).mode != 0) /* K7b */ || (s instanceof Fluid && ((Fluid) s).mode != 0) || (s instanceof Timed && "plug".equals(((Timed) s).tag));
    }

    // ------------------------------------------------------------------ screen-change transitions

    static final String[] TRANSITIONS = {"None", "Slide left", "Slide right", "Slide up", "Slide down", "Fade",
            "Flash", "Wipe", "Split", "Zoom", "Dissolve", "Checkerboard"};

    /** Draws the change from prev to cur at progress k (0..1) into c. */
    static void transition(int mode, Bitmap prev, Bitmap cur, float k, Canvas c, int[] a, int[] b) {
        c.drawColor(Color.BLACK);
        Paint p = new Paint();
        switch (mode) {
            case 1: c.drawBitmap(prev, -k * W, 0, null); c.drawBitmap(cur, W - k * W, 0, null); return;
            case 2: c.drawBitmap(prev, k * W, 0, null); c.drawBitmap(cur, -W + k * W, 0, null); return;
            case 3: c.drawBitmap(prev, 0, -k * H, null); c.drawBitmap(cur, 0, H - k * H, null); return;
            case 4: c.drawBitmap(prev, 0, k * H, null); c.drawBitmap(cur, 0, -H + k * H, null); return;
            case 5: p.setAlpha(Math.round((1 - k) * 255)); c.drawBitmap(prev, 0, 0, p);
                    p.setAlpha(Math.round(k * 255)); c.drawBitmap(cur, 0, 0, p); return;
            case 6: c.drawBitmap(cur, 0, 0, null);
                    if (k < 0.6f) { p.setColor(Color.WHITE); p.setAlpha(Math.round((1 - k / 0.6f) * 255)); c.drawRect(0, 0, W, H, p); }
                    return;
            case 7: c.drawBitmap(prev, 0, 0, null); c.save(); c.clipRect(0, 0, k * W, H); c.drawColor(Color.BLACK);
                    c.drawBitmap(cur, 0, 0, null); c.restore(); return;
            case 8: c.drawBitmap(prev, 0, 0, null); c.save(); c.clipRect(W / 2f - k * W / 2f, 0, W / 2f + k * W / 2f, H);
                    c.drawColor(Color.BLACK); c.drawBitmap(cur, 0, 0, null); c.restore(); return;
            case 9: c.drawBitmap(prev, 0, 0, null); c.save(); c.scale(Math.max(0.01f, k), Math.max(0.01f, k), W / 2f, H / 2f);
                    c.drawColor(Color.BLACK); c.drawBitmap(cur, 0, 0, null); c.restore(); return;
            case 10: case 11: {
                prev.getPixels(a, 0, W, 0, 0, W, H);
                cur.getPixels(b, 0, W, 0, 0, W, H);
                for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                    float th = mode == 10 ? (((x * 7 + y * 13) * 2654435761L >>> 8) & 255) / 255f
                            : ((((x >> 3) + (y >> 3)) & 1) == 0 ? 0.25f : 0.75f) + (BAYER4[(y & 3) * 4 + (x & 3)] - 8) / 64f;
                    if (k > th) a[y * W + x] = b[y * W + x];
                }
                Bitmap out = Bitmap.createBitmap(a, W, H, Bitmap.Config.ARGB_8888);
                c.drawBitmap(out, 0, 0, null);
                return;
            }
            default: c.drawBitmap(cur, 0, 0, null);
        }
    }
}
