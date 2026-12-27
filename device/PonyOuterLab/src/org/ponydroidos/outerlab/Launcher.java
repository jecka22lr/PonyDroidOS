/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PonyDroidOS K8l: the outer screen applet launcher. Side key: tap = next (wraps), hold = open; inside an applet
 * hold = back. No double tap anywhere (SideKey.noDouble while it's up). A menu with no key for a few seconds goes
 * back to the normal screen; every menu ends with Back.
 */
final class Launcher {
    static final int W = Scenes.W, H = Scenes.H;

    // ================================================================ items
    /** One entry in a menu: an applet, a folder (another menu) or Back. */
    abstract static class Item {
        final String id, label, jp;
        /** One entry, with its name and its Japanese name. */
        Item(String id, String label, String jp) { this.id = id; this.label = label; this.jp = jp; }
        /** One line of extra info for the Maximalist style. */
        String info() { return ""; }
    }

    /** The entry that goes back. */
    static final class Back extends Item { Back() { super("back", "Back", "戻る"); } }

    /** An applet: a full-screen scene. Hold always goes back; tap is the applet's own. */
    abstract static class Applet extends Item {
        OuterService svc;
        /** An applet with its names. */
        Applet(String id, String label, String jp) { super(id, label, jp); }
        abstract Scenes.Scene open(OuterService svc);
        /** Called when the applet leaves the screen (hold or the launcher closing). */
        void close() { }
    }

    /** A folder of entries. */
    static final class Folder extends Item {
        final List<Item> items = new ArrayList<>();
        /** Makes a folder with an entry to go back, where that is wanted. */
        Folder(String id, String label, String jp, Item... kids) {
            super(id, label, jp);
            for (Item k : kids) items.add(k);
            if (items.isEmpty()) items.add(new Back());
        }
        @Override String info() { int n = 0; for (Item i : items) if (!(i instanceof Back)) n++; return n + " inside"; }
    }

    // ================================================================ the menu scene
    static final class Menu extends Scenes.Scene {
        final Folder folder; final Typeface font;
        int idx; long movedAt = -1; int dir = 1;
        boolean moveStarts;
        long firstMs = -1;   // when this menu was (last) put on screen
        /** Back on the screen: slide in again from the start. */
        void reshow() { firstMs = -1; }   // the slide starts on the next frame drawn, not at the last (maybe 1 s old) one
        long lastMs;

        Menu(Folder f, Typeface font) { folder = f; this.font = font; }

        /** The entry in the middle. */
        Item cur() { return folder.items.get(idx); }
        /** How many entries there are. */
        int count() { return folder.items.size(); }

        @Override void onTap() { step(1); }
        /** One entry on, or back. */
        void step(int by) { idx = ((idx + by) % count() + count()) % count(); dir = by; moveStarts = true; }
        @Override boolean ownsTap() { return true; }
        @Override boolean ownsDoubleTap() { return true; }
        @Override void onDoubleTap() { }
        @Override boolean orientationFree() { return false; }
        @Override String name() { return "Launcher " + folder.label + " > " + cur().label; }

        /** 0..1 slide progress after a tap (230 ms: about 7 frames at 30 fps), 1 when settled. */
        float slide() { return moveStarts ? 0f : movedAt < 0 ? 1f : Math.min(1f, (lastMs - movedAt) / 230f); }
        /** The same, eased out: fast start, soft landing. */
        float eased() { float x = 1 - slide(); return 1 - x * x * x; }
        @Override boolean still() { return slide() >= 1f; }
        @Override int fps() { return 0; }   // the engine's full rate; still() drops it to 1 fps once settled
        /** Draws the menu in the chosen style. */
        @Override void draw(Canvas c, Paint p, long ms) {
            lastMs = ms;
            if (firstMs < 0) firstMs = ms;
            if (moveStarts) { movedAt = ms; moveStarts = false; }
            c.drawColor(Color.BLACK);
            s1(c, p);
            line(c, p);
        }

        /** K10v: how far along the menu this is. */
        void line(Canvas c, Paint p) {
            float w = W / (float) count(), from = idx - dir; if (from < 0) from = count() - 1; if (from >= count()) from = 0;
            float x = (from + (idx - from) * eased()) * w;
            p.reset(); p.setColor(Color.BLACK); c.drawRect(0, H - 1, W, H, p); p.setColor(Color.WHITE); c.drawRect(Math.round(x), H - 1, Math.round(x + w), H, p);
        }

        // ---------------------------------------------------------------- styles
        Item at(int d) { return folder.items.get(((idx + d) % count() + count()) % count()); }
        /** The name in capitals. */
        String upper(Item i) { return i.label.toUpperCase(Locale.ROOT); }
        /** Carousel: every icon glides one slot along; pos 0 is the centre, +-1 the dotted neighbours. */
        void carousel(Canvas c, Paint p, float[] xs, float[] ys, float[] sizes, boolean dimSides) {
            float t = eased();
            for (int d = -2; d <= 2; d++) {
                float pos = d + (1 - t) * dir;   // where this item is right now (it was one slot further along)
                if (pos < -2 || pos > 2) continue;
                int a = (int) Math.floor(pos + 2), b = Math.min(4, a + 1);
                float f = pos + 2 - a;
                float x = xs[a] + (xs[b] - xs[a]) * f, y = ys[a] + (ys[b] - ys[a]) * f, s = sizes[a] + (sizes[b] - sizes[a]) * f;
                Icons.draw(c, p, at(d).id, x - s / 2, y, s, dimSides && Math.abs(pos) > 0.5f);
            }
        }

        /** The label switches the moment you scroll, like the S1 players: the old one never hangs around
         *  while the icons glide (Jecka, Dec 18). */
        void slidingLabel(Canvas c, Paint p, float size, float base, boolean spaced) {
            label(c, p, upper(cur()), font, size, W / 2f, base, spaced);
        }

        /** Style: a row of icons sliding by. */
        void s1(Canvas c, Paint p) {
            carousel(c, p, new float[]{-20, 21, W / 2f, W - 21, W + 20}, new float[]{5, 5, 0, 5, 5},
                    new float[]{14, 14, 24, 14, 14}, true);
            p.setColor(Color.BLACK);   // arrows sit on a clean edge
            c.drawRect(0, 0, 9, H, p);
            c.drawRect(W - 9, 0, W, H, p);
            arrow(c, p, 2, H / 2f - 6, true);
            arrow(c, p, W - 8, H / 2f - 6, false);
            p.setColor(Color.BLACK);
            c.drawRect(9, 25, W - 9, H, p);   // the label's strip
            slidingLabel(c, p, 12, H - 2, false);
        }

        // ---------------------------------------------------------------- bits
        void arrow(Canvas c, Paint p, float x, float y, boolean left) {
            Path a = new Path();
            if (left) { a.moveTo(x + 6, y); a.lineTo(x, y + 6); a.lineTo(x + 6, y + 12); }
            else { a.moveTo(x, y); a.lineTo(x + 6, y + 6); a.lineTo(x, y + 12); }
            a.close();
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.FILL);
            c.drawPath(a, p);
        }

        /** A name in the middle, a little wider set if asked. */
        void label(Canvas c, Paint p, String t, Typeface tf, float size, float cx, float base, boolean spaced) {
            Scenes.text(p, tf, size);
            if (spaced) p.setLetterSpacing(0.15f);
            t = fit(p, t, W - 4);
            c.drawText(t, cx - p.measureText(t) / 2f, base, p);
            p.setLetterSpacing(0);
        }

        /** Cuts a text to fit. */
        static String fit(Paint p, String t, float w) {
            if (p.measureText(t) <= w) return t;
            while (t.length() > 1 && p.measureText(t + "…") > w) t = t.substring(0, t.length() - 1);
            return t + "…";
        }
    }

    // ================================================================ icons
    /** Built-in pixel icons, drawn from shapes so they work at any size; a PNG or GIF in ICON_DIR replaces one. */
    static final class Icons {
        static void draw(Canvas c, Paint p, String id, float x, float y, float s, boolean dim) { draw(c, p, id, x, y, s, dim, false); }

        /** dim: drawn as a dotted ghost (S1 neighbours); inverse: black on a white row. */
        static void draw(Canvas c, Paint p, String id, float x, float y, float s, boolean dim, boolean inverse) {
            String key = id + (dim ? ":dim" : "");
            Bitmap b;
            synchronized (Icons.class) {   // drawn once per id, then reused every frame
                b = sShapes.get(key);
                if (b == null) {
                    b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
                    Canvas bc = new Canvas(b);
                    Paint q = new Paint();
                    q.setColor(Color.WHITE);
                    shape(bc, q, id);
                    if (dim) for (int yy = 0; yy < 24; yy++) for (int xx = 0; xx < 24; xx++) if (((xx + yy) & 1) == 1) b.setPixel(xx, yy, 0);
                    sShapes.put(key, b);
                }
            }
            Paint bp = new Paint();
            if (inverse) bp.setColorFilter(new android.graphics.PorterDuffColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN));
            c.drawBitmap(b, null, new RectF(x, y, x + s, y + s), bp);
        }
        private static final java.util.HashMap<String, Bitmap> sShapes = new java.util.HashMap<>();

        /** The shapes, on a 24x24 grid. */
        static void shape(Canvas c, Paint p, String id) {
            Paint.Style fill = Paint.Style.FILL, stroke = Paint.Style.STROKE;
            p.setStrokeWidth(2);
            switch (id) {
                case "faces":   // a wristwatch
                    p.setStyle(fill); c.drawRect(8, 0, 16, 5, p); c.drawRect(8, 19, 16, 24, p);
                    p.setStyle(stroke); c.drawCircle(12, 12, 8, p);
                    p.setStyle(fill); c.drawRect(11, 7, 13, 13, p); c.drawRect(11, 11, 16, 13, p);
                    break;
                case "music":
                    p.setStyle(fill); c.drawRect(9, 2, 11, 18, p); c.drawRect(9, 2, 21, 5, p); c.drawRect(19, 2, 21, 15, p);
                    c.drawOval(new RectF(3, 15, 11, 21), p); c.drawOval(new RectF(13, 12, 21, 18), p);
                    break;
                case "timer":   // a stopwatch
                    p.setStyle(fill); c.drawRect(10, 0, 14, 3, p); c.drawRect(18, 4, 21, 6, p);
                    p.setStyle(stroke); c.drawCircle(12, 13, 9, p);
                    p.setStyle(fill); c.drawRect(11, 7, 13, 14, p);
                    break;
                case "all":   // K10v: nine dots
                    p.setStyle(fill);
                    for (int i = 0; i < 9; i++) c.drawRect(3 + i % 3 * 7, 3 + i / 3 * 7, 7 + i % 3 * 7, 7 + i / 3 * 7, p);
                    break;
                case "glance":   // four tiles
                    p.setStyle(fill); c.drawRect(2, 2, 11, 11, p); c.drawRect(13, 2, 22, 11, p);
                    c.drawRect(2, 13, 11, 22, p); p.setStyle(stroke); c.drawRect(14, 14, 21, 21, p);
                    break;
                case "event":   // a calendar page
                    p.setStyle(stroke); c.drawRect(3, 5, 21, 22, p);
                    p.setStyle(fill); c.drawRect(3, 5, 21, 10, p); c.drawRect(7, 2, 9, 7, p); c.drawRect(15, 2, 17, 7, p);
                    c.drawRect(7, 13, 10, 16, p); c.drawRect(14, 13, 17, 16, p); c.drawRect(7, 17, 10, 20, p);
                    break;
                case "nightstand":   // a moon over a bedside clock
                    p.setStyle(fill); c.drawCircle(8, 7, 6, p); p.setColor(Color.BLACK); c.drawCircle(11, 5, 5, p);
                    p.setColor(Color.WHITE); p.setStyle(stroke); c.drawRect(3, 14, 21, 22, p);
                    p.setStyle(fill); c.drawRect(7, 17, 9, 19, p); c.drawRect(15, 17, 17, 19, p);
                    break;
                case "camera":
                    p.setStyle(stroke); c.drawRoundRect(new RectF(2, 6, 22, 21), 3, 3, p); c.drawCircle(12, 13, 4, p);
                    p.setStyle(fill); c.drawRect(8, 3, 16, 6, p);
                    break;
                case "torch":   // a flashlight with a beam (K9i)
                    p.setStyle(fill); c.drawRect(2, 9, 12, 15, p);
                    Path tb = new Path(); tb.moveTo(12, 7); tb.lineTo(16, 7); tb.lineTo(16, 17); tb.lineTo(12, 17); tb.close(); c.drawPath(tb, p);
                    p.setStyle(stroke); c.drawLine(18, 12, 23, 12, p); c.drawLine(18, 8, 22, 5, p); c.drawLine(18, 16, 22, 19, p);
                    break;
                case "video":
                    p.setStyle(stroke); c.drawRect(2, 6, 16, 19, p);
                    p.setStyle(fill); Path v = new Path(); v.moveTo(17, 10); v.lineTo(23, 6); v.lineTo(23, 19); v.lineTo(17, 15); v.close(); c.drawPath(v, p);
                    break;
                case "recorder":   // a microphone
                    p.setStyle(fill); c.drawRoundRect(new RectF(8, 1, 16, 15), 4, 4, p); c.drawRect(11, 18, 13, 22, p); c.drawRect(7, 21, 17, 23, p);
                    p.setStyle(stroke); c.drawArc(new RectF(5, 6, 19, 19), 0, 180, false, p);
                    break;
                case "games":   // a gamepad
                    p.setStyle(fill); c.drawRoundRect(new RectF(1, 7, 23, 19), 5, 5, p);
                    p.setColor(Color.BLACK); c.drawRect(5, 12, 10, 14, p); c.drawRect(6.5f, 10, 8.5f, 16, p);
                    c.drawCircle(16, 11, 1.5f, p); c.drawCircle(19, 14, 1.5f, p); p.setColor(Color.WHITE);
                    break;
                case "weather":   // a sun peeking over a cloud
                    p.setStyle(fill); c.drawCircle(15, 8, 6, p);
                    p.setColor(Color.BLACK); c.drawRoundRect(new RectF(1, 10, 21, 22), 5, 5, p); p.setColor(Color.WHITE);
                    c.drawRoundRect(new RectF(2, 11, 20, 21), 5, 5, p); c.drawCircle(8, 12, 5, p);
                    break;
                case "findphone":   // a phone with a tag
                    p.setStyle(stroke); c.drawRoundRect(new RectF(5, 2, 15, 22), 2, 2, p);
                    p.setStyle(fill); c.drawRect(8, 18, 12, 20, p); c.drawCircle(19, 7, 3, p); c.drawLine(15, 10, 18, 8, p);
                    break;
                case "back":
                    p.setStyle(fill); Path a = new Path(); a.moveTo(2, 12); a.lineTo(11, 4); a.lineTo(11, 20); a.close(); c.drawPath(a, p);
                    c.drawRect(10, 10, 21, 14, p);
                    break;
                default:   // an empty tile for anything unknown
                    p.setStyle(stroke); c.drawRect(3, 3, 21, 21, p);
            }
            p.setStyle(fill);
        }
    }
}
