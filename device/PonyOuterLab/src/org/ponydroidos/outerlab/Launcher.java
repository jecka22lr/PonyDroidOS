/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * PonyDroidOS K8l: the outer screen applet launcher. Side key: tap = next (wraps), hold = open; inside an applet
 * hold = back. No double tap anywhere (SideKey.noDouble while it's up). A menu with no key for a few seconds goes
 * back to the normal screen; every menu ends with Back.
 */
final class Launcher {
    static final int W = Scenes.W, H = Scenes.H;
    static final String[] STYLES = {"S1 player", "Garakei (Japanese)", "Garakei (English)", "Modern", "Retro (8-bit menu)",
            "iOS", "Holo Android", "Frutiger Aero", "Sleek", "Minimal", "Maximalist", "Big icon"};
    static final String ICON_DIR = "/sdcard/PonyDroidOS/outer/icons/";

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
        static boolean back;   // K10v: with an entry to go back. The hold bar does it anyway
        /** Makes a folder with an entry to go back, where that is wanted. */
        Folder(String id, String label, String jp, Item... kids) {
            super(id, label, jp);
            for (Item k : kids) items.add(k);
            if (back || items.isEmpty()) items.add(new Back());
        }
        @Override String info() { int n = 0; for (Item i : items) if (!(i instanceof Back)) n++; return n + " inside"; }
    }

    // ================================================================ the menu scene
    static final class Menu extends Scenes.Scene {
        final Folder folder; final int style; final Typeface font, bigFont, jpFont, prettyFont;
        int idx; long movedAt = -1; int dir = 1;
        boolean moveStarts;
        long firstMs = -1;   // when this menu was (last) put on screen
        /** Back on the screen: slide in again from the start. */
        void reshow() { firstMs = -1; }   // the slide starts on the next frame drawn, not at the last (maybe 1 s old) one
        long lastMs;

        /** font: labels and small text; bigFont: the big names. Both are the user's font if one is picked. */
        Menu(Folder f, int style, Typeface font, Typeface bigFont) {
            folder = f; this.style = style; this.font = font; this.bigFont = bigFont;
            jpFont = Lib.font("PonyGothic16.ttf");
            prettyFont = Typeface.create("sans-serif-light", Typeface.NORMAL);
        }

        /** The entry in the middle. */
        Item cur() { return folder.items.get(idx); }
        /** How many entries there are. */
        int count() { return folder.items.size(); }

        @Override void onTap() { step(1); }
        /** K10v: also the other way, by tilting. */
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
        @Override boolean still() { return slide() >= 1f && !hasGif(); }
        @Override int fps() { return 0; }   // the engine's full rate; still() drops it to 1 fps once settled
        boolean hasGif() { return Icons.custom(cur().id) instanceof Movie; }

        /** Draws the menu in the chosen style. */
        @Override void draw(Canvas c, Paint p, long ms) {
            lastMs = ms;
            if (firstMs < 0) firstMs = ms;
            if (moveStarts) { movedAt = ms; moveStarts = false; }
            c.drawColor(Color.BLACK);
            switch (style) {
                case 1: garakei(c, p, true); break;
                case 2: garakei(c, p, false); break;
                case 3: modern(c, p); break;
                case 4: retro(c, p); break;
                case 5: ios(c, p); break;
                case 6: holo(c, p); break;
                case 7: aero(c, p); break;
                case 8: sleek(c, p); break;
                case 9: minimal(c, p); break;
                case 10: maximal(c, p); break;
                case 11: bigIcon(c, p); break;
                default: s1(c, p);
            }
            if (style == 0 || style == 8) line(c, p);   // the others show it already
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
        /** Where we are, like 2/7. */
        String page() { return (idx + 1) + "/" + count(); }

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

        /** Style: like the menu of an old Japanese phone, also with Japanese names. */
        void garakei(Canvas c, Paint p, boolean jp) {
            Typeface tf = jp ? jpFont : font;
            p.setColor(Color.WHITE);
            c.drawRect(0, 0, W, 11, p);
            Scenes.text(p, tf, jp ? 12 : 10).setColor(Color.BLACK);
            c.drawText(jp ? folderJp() : folder.label.toUpperCase(Locale.ROOT), 2, 9, p);
            float pw = p.measureText(page());
            c.drawText(page(), W - pw - 2, 9, p);
            int first = Math.max(0, Math.min(idx, count() - 2));
            for (int r = 0; r < 2 && first + r < count(); r++) {
                int i = first + r;
                float y = 12 + r * 12;
                boolean sel = i == idx;
                p.setColor(Color.WHITE);
                if (sel) c.drawRect(0, y, W, y + 12, p);
                Item it = folder.items.get(i);
                Icons.draw(c, p, it.id, 2, y + 1, 10, false, sel);
                Scenes.text(p, tf, jp ? 13 : 12).setColor(sel ? Color.BLACK : Color.WHITE);
                c.drawText(jp ? it.jp : it.label, 15, y + 10, p);
            }
        }

        /** The Japanese name of the folder. */
        String folderJp() { return folder.id.equals("root") ? "メニュー" : folder.jp; }

        /** Style: a rounded frame with the name beside it. */
        void modern(Canvas c, Paint p) {
            outline(c, p, new RectF(1, 1, 34, 34), 7);
            Icons.draw(c, p, cur().id, 5, 5, 26, false);
            Scenes.text(p, bigFont, 16);
            c.drawText(fit(p, cur().label, W - 42), 40, 18, p);
            Scenes.text(p, font, 10);
            c.drawText((idx + 1) + " / " + count(), 40, 33, p);
        }

        /** Style: a double frame. */
        void retro(Canvas c, Paint p) {
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1);
            c.drawRect(0.5f, 0.5f, W - 0.5f, H - 0.5f, p);
            c.drawRect(2.5f, 2.5f, W - 2.5f, H - 2.5f, p);
            p.setStyle(Paint.Style.FILL);
            int first = Math.max(0, Math.min(idx - 1, count() - 3));
            for (int r = 0; r < 3 && first + r < count(); r++) {
                int i = first + r;
                Scenes.text(p, font, 10);
                if (i == idx) c.drawText(">", 6, 13 + r * 10, p);
                c.drawText(fit(p, folder.items.get(i).label.toUpperCase(Locale.ROOT), W - 40), 14, 13 + r * 10, p);
            }
            Icons.draw(c, p, cur().id, W - 23, 10, 16, false);
        }

        /** Style: rounded tiles. */
        void ios(Canvas c, Paint p) {
            float t = eased();
            for (int d = -2; d <= 2; d++) {   // rounded tiles on a strip, the centre one big
                float pos = d + (1 - t) * dir;
                if (pos < -2 || pos > 2) continue;
                float x = W / 2f + pos * 52, s = 26 - Math.min(1, Math.abs(pos)) * 6, y = (26 - s) / 2f;
                outline(c, p, new RectF(x - s / 2 - 3, y - 1, x + s / 2 + 3, y + s + 1), 6);
                Icons.draw(c, p, at(d).id, x - (s - 6) / 2, y + 3, s - 6, false);
            }
            p.setColor(Color.BLACK);
            c.drawRect(0, 27, W, H, p);
            slidingLabel(c, p, 10, H, false);
            dots(c, W - 6 - count() * 4, H - 4, p);
        }

        /** Style: thin corners. */
        void holo(Canvas c, Paint p) {
            p.setColor(Color.WHITE);
            p.setStrokeWidth(1);
            float[] L = {2, 2, 8, 2, 2, 2, 2, 8, 33, 2, 27, 2, 33, 2, 33, 8, 2, 33, 8, 33, 2, 33, 2, 27, 33, 33, 27, 33, 33, 33, 33, 27};
            c.drawLines(L, p);
            Icons.draw(c, p, cur().id, 6, 6, 24, false);
            Scenes.text(p, bigFont, 16);
            c.drawText(fit(p, cur().label, W - 44), 41, 15, p);
            c.drawRect(41, 21, W - 4, 22, p);
            p.setColor(Color.WHITE);
            c.drawRect(41, 20, 41 + (W - 45) * (idx + 1f) / count(), 23, p);
            Scenes.text(p, font, 10);
            c.drawText(page(), 41, 34, p);
        }

        /** Style: a shaded icon with pretty text. */
        void aero(Canvas c, Paint p) {
            Icons.drawShaded(c, cur().id, 1, 1, 34);
            Scenes.text(p, prettyFont, 17);
            c.drawText(fit(p, cur().label, W - 44), 40, 18, p);
            Scenes.text(p, prettyFont, 12);
            c.drawText((idx + 1) + " of " + count(), 40, 33, p);
        }

        /** Style: big letters. */
        void sleek(Canvas c, Paint p) {
            Scenes.text(p, bigFont, 16);
            String t = upper(cur());
            float tw = Math.min(p.measureText(t), W - 44);
            float x0 = (W - tw - 18) / 2f + 18;
            Icons.draw(c, p, cur().id, x0 - 18, 10, 14, false);
            c.drawText(fit(p, t, W - 44), x0, 24, p);
            p.setColor(Color.WHITE);
            c.drawRect(x0, 28, x0 + tw, 29, p);
            Scenes.text(p, font, 13);
            c.drawText("<", 1, 23, p);
            c.drawText(">", W - 8, 23, p);
        }

        /** Style: only the name. */
        void minimal(Canvas c, Paint p) {
            label(c, p, cur().label.toLowerCase(Locale.ROOT), bigFont, 16, W / 2f, 24, false);
            dots(c, W / 2f - count() * 2, H - 4, p);
        }

        /** Style: as much as fits. */
        void maximal(Canvas c, Paint p) {
            Scenes.text(p, font, 8);
            c.drawText(new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date()), 1, 8, p);
            for (int b = 0; b < 4; b++) c.drawRect(34 + b * 3, 7 - b * 1.5f, 36 + b * 3, 8, p);
            float pw = p.measureText(page());
            c.drawText(page(), 78 - pw / 2, 8, p);
            p.setStyle(Paint.Style.STROKE);
            c.drawRect(W - 18.5f, 1.5f, W - 3.5f, 7.5f, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(W - 3, 3, W - 1, 6, p);
            c.drawRect(W - 17, 3, W - 17 + 12 * Math.max(0, Math.min(100, PonyScenes.level)) / 100f, 6, p);
            c.drawRect(0, 10, W, 11, p);
            Icons.draw(c, p, cur().id, 1, 12, 14, false);
            Scenes.text(p, font, 10);
            c.drawText(fit(p, upper(cur()) + "  " + cur().info().toUpperCase(Locale.ROOT), W - 20), 18, 23, p);
            p.setColor(Color.WHITE);
            c.drawRect(0, 26, W, H, p);
            Scenes.text(p, font, 10).setColor(Color.BLACK);
            c.drawText(cur() instanceof Back ? "HOLD TO GO BACK" : "HOLD TO OPEN", 2, H - 2, p);
        }

        /** Big icon: the icon fills the panel (made for your own PNG/GIF icons); the name shows for a second after
         *  each tap as an inverted tag, then gets out of the way. A small page count sits in the corner. */
        void bigIcon(Canvas c, Paint p) {
            Icons.draw(c, p, cur().id, W / 2f - 17, 1, 34, false);
            Scenes.text(p, font, 8);
            String pg = page();
            c.drawText(pg, W - p.measureText(pg) - 1, 7, p);
            boolean fresh = lastMs - Math.max(firstMs, movedAt) < 1200;
            if (fresh) {
                Scenes.text(p, font, 10);
                String t = fit(p, upper(cur()), W - 10);
                float w = p.measureText(t) + 6;
                p.setColor(Color.WHITE);
                c.drawRect((W - w) / 2f, H - 11, (W + w) / 2f, H, p);
                p.setColor(Color.BLACK);
                c.drawText(t, (W - w) / 2f + 3, H - 2, p);
            }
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

        /** A round frame. */
        void outline(Canvas c, Paint p, RectF r, float rad) {
            p.reset();
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
        }

        /** Dots that show where we are. */
        void dots(Canvas c, float x, float y, Paint p) {
            p.setColor(Color.WHITE);
            for (int i = 0; i < count(); i++) {
                if (i == idx) c.drawRect(x + i * 4, y - 1, x + i * 4 + 3, y + 2, p);
                else c.drawRect(x + i * 4 + 1, y, x + i * 4 + 2, y + 1, p);
            }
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
        private static final java.util.HashMap<String, Object> sCustom = new java.util.HashMap<>();
        private static long sLoaded;

        /** A custom icon (Bitmap or Movie) for this id, reloaded at most once a minute; null = built-in. */
        static synchronized Object custom(String id) {
            long now = System.currentTimeMillis();
            if (now - sLoaded > 60_000) { sCustom.clear(); sLoaded = now; }
            if (!sCustom.containsKey(id)) {
                Object o = null;
                File png = new File(ICON_DIR + id + ".png"), gif = new File(ICON_DIR + id + ".gif");
                if (gif.isFile()) { Movie m = Movie.decodeFile(gif.getPath()); if (m != null && m.width() > 0) o = m; }
                if (o == null && png.isFile()) o = Scenes.loadShapeImage(png.getPath(), 48);
                sCustom.put(id, o);
            }
            return sCustom.get(id);
        }

        static void draw(Canvas c, Paint p, String id, float x, float y, float s, boolean dim) { draw(c, p, id, x, y, s, dim, false); }

        /** dim: drawn as a dotted ghost (S1 neighbours); inverse: black on a white row. */
        static void draw(Canvas c, Paint p, String id, float x, float y, float s, boolean dim, boolean inverse) {
            Object cu = custom(id);
            if (cu != null) { drawCustom(c, cu, x, y, s); return; }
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

        /** Draws the user's own icon. */
        static void drawCustom(Canvas c, Object o, float x, float y, float s) {
            if (o instanceof Bitmap) { c.drawBitmap((Bitmap) o, null, new RectF(x, y, x + s, y + s), null); return; }
            Movie m = (Movie) o;
            int dur = m.duration() > 0 ? m.duration() : 1000;
            m.setTime((int) (System.currentTimeMillis() % dur));
            c.save();
            float k = s / Math.max(m.width(), m.height());
            c.translate(x, y);
            c.scale(k, k);
            m.draw(c, 0, 0);
            c.restore();
        }

        /** Frutiger Aero: the same shapes, shaded like a glossy object, then dithered to dots. */
        static void drawShaded(Canvas c, String id, float x, float y, int s) {
            Object cu = custom(id);
            if (cu != null) { drawCustom(c, cu, x, y, s); return; }
            Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas bc = new Canvas(b);
            bc.scale(s / 24f, s / 24f);
            Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            q.setShader(new LinearGradient(0, 0, 0, 24, 0xFFFFFFFF, 0xFF404040, Shader.TileMode.CLAMP));
            shape(bc, q, id);
            q.setShader(new RadialGradient(8, 6, 9, 0xC0FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));   // the shine
            q.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP));
            bc.drawRect(0, 0, 24, 24, q);
            int[] px = new int[s * s];
            b.getPixels(px, 0, s, 0, 0, s, s);
            for (int i = 0; i < px.length; i++) {
                int v = px[i], a = v >>> 24, lum = ((v >> 16 & 0xff) * 77 + (v >> 8 & 0xff) * 150 + (v & 0xff) * 29) >> 8;
                lum = lum * a / 255;
                px[i] = lum * 16 > BAYER[((i / s) & 3) * 4 + ((i % s) & 3)] * 255 + 128 ? 0xFFFFFFFF : 0xFF000000;
            }
            b.setPixels(px, 0, s, 0, 0, s, s);
            c.drawBitmap(b, x, y, null);
            b.recycle();
        }

        static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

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
                case "steps":   // two footprints
                    p.setStyle(fill); c.drawOval(new RectF(3, 9, 10, 20), p); c.drawOval(new RectF(4, 21, 9, 24), p);
                    c.drawOval(new RectF(13, 1, 20, 12), p); c.drawOval(new RectF(14, 13, 19, 16), p);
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
                case "beer":
                    p.setStyle(stroke); c.drawRect(4, 6, 16, 23, p); c.drawRect(16, 10, 21, 18, p);
                    p.setStyle(fill); c.drawRect(5, 12, 16, 23, p);
                    c.drawCircle(6, 5, 3, p); c.drawCircle(10, 4, 3, p); c.drawCircle(14, 5, 3, p);
                    break;
                case "led":   // a light bulb with rays
                    p.setStyle(fill); c.drawCircle(12, 10, 6, p); c.drawRect(9, 16, 15, 21, p);
                    c.drawRect(11, 0, 13, 2, p); c.drawRect(2, 9, 4, 11, p); c.drawRect(20, 9, 22, 11, p);
                    c.drawRect(4, 2, 6, 4, p); c.drawRect(18, 2, 20, 4, p);
                    break;
                case "blinkies":   // a sparkle
                    p.setStyle(fill); Path s = new Path();
                    s.moveTo(12, 0); s.lineTo(15, 9); s.lineTo(24, 12); s.lineTo(15, 15); s.lineTo(12, 24);
                    s.lineTo(9, 15); s.lineTo(0, 12); s.lineTo(9, 9); s.close(); c.drawPath(s, p);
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
