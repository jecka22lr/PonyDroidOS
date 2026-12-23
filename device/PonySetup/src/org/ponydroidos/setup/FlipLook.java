// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.setup;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.util.Log;
import android.view.Display;

import org.ponydroidos.look.Flip;

import java.io.File;
import java.io.FileOutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/** K11a: the parts of the Flipped theme that are drawn instead of shipped: its app icons and its wallpaper. Both take
 *  the accent colour, so they are drawn when the theme is applied and again when the accent changes. */
final class FlipLook {
    /** Its name as an app icon pack; the pictures live in /data/ponyicons/x_flipped, where PonyIcons looks first ("Load my icons" leaves x_ folders alone). */
    static final String ID = "x_flipped";
    private static final String TAG = "PonyFlip", WALL = "pony_flip_wall";
    private static final int PX = 144;   // 48 dp at xxhdpi, like all other packs

    /** Package or activity -> outline on 24 x 24. A * in front puts it on an accent key, the rest is on steel.
     *  Most outlines are Material icons (Google, Apache License 2.0), the outer screen, calculator and SIM are ours. */
    private static final Map<String, String> GLYPHS = new LinkedHashMap<>();
    /** The same picture for a few apps. */
    private static void put(String glyph, String... apps) { for (String a : apps) GLYPHS.put(a, glyph); }
    static {
        put("*M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1C10.61 21 3 13.39 3 4c0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z", "org.ponydroidos.phone", "com.android.dialer");
        put("*M20 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zM20 8l-8 5-8-5V6l8 5 8-5v2z", "org.ponydroidos.messages");
        put("*M12 3v10.55A4 4 0 1 0 14 17V7h4V3h-6z", "org.ponydroidos.music");
        put("*M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM11 19.9A8 8 0 0 1 4.2 10.2L9 15v1c0 1.1.9 2 2 2v1.9zM17.9 17.4A2 2 0 0 0 16 16h-1v-3c0-.55-.45-1-1-1H8v-2h2c.55 0 1-.45 1-1V7h2c1.1 0 2-.9 2-2v-.4a8 8 0 0 1 2.9 12.8z", "org.lineageos.jelly");
        put("M12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4zM9 2L7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zM12 17a5 5 0 1 1 0-10 5 5 0 0 1 0 10z", "org.ponydroidos.camera", "org.lineageos.snap");
        put("M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z", "com.android.gallery3d", "net.sourceforge.opencamera.PonyGalleryHome");
        put("M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM12 20a8 8 0 1 1 0-16 8 8 0 0 1 0 16zM12.5 7H11v6l5.2 3.2.8-1.3-4.5-2.7V7z", "org.ponydroidos.clock");
        put("M10 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z", "org.ponydroidos.files", "com.android.documentsui.LauncherActivity");
        put("M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zM12 14c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z", "org.ponydroidos.contacts");
        put("M17 12h-5v5h5v-5zM16 1v2H8V1H6v2H5c-1.11 0-1.99.9-1.99 2L3 19c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2h-1V1h-2zM19 19H5V8h14v11z", "org.ponydroidos.calendar");
        put("M6 2h12c1.1 0 2 .9 2 2v16c0 1.1-.9 2-2 2H6c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2zM7 5v4h10V5zM7 11.500v2h2v-2zM11 11.500v2h2v-2zM15 11.500v2h2v-2zM7 16v2h2v-2zM11 16v2h2v-2zM15 16v2h2v-2z", "org.ponydroidos.calculator");
        put("M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z", "com.android.settings");
        put("M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zM17.3 11c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z", "org.ponydroidos.recorder");
        put("*M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zM6.5 12c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zM9.5 8C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zM14.5 8c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zM17.5 12c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z", "org.ponydroidos.setup");
        put("M3 17v2h6v-2H3zM3 5v2h10V5H3zM13 21v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zM21 13v-2H11v2h10zM15 9h2V7h4V5h-4V3h-2v6z", "org.ponydroidos.tweaks");
        put("M7.5 1.500h9c.6 0 1 .4 1 1V11h-11V2.500c0-.6.4-1 1-1zM8.500 4v3.500h7V4zM6.500 12.500h11V21.500c0 .6-.4 1-1 1h-9c-.6 0-1-.4-1-1zM10 14.200v2.200h4v-2.200zM8.500 18v1.200h1.800V18zM11.100 18v1.200h1.800V18zM13.700 18v1.200h1.800V18zM8.500 20.200v1.200h1.800v-1.200zM11.100 20.200v1.200h1.800v-1.200zM13.700 20.200v1.200h1.800v-1.200z", "org.ponydroidos.outerlab");
        put("*M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zM11 13H8v3H6v-3H3v-2h3V8h2v3h3v2zM15.5 15c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zM19.5 12c-.83 0-1.5-.67-1.5-1.5S18.67 9 19.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z", "org.ponydroidos.outerlab.LidGames");
        put("M6 2l13 11.500h-6.500l3.700 7-2.700 1.400-3.600-7L6 19z", "org.ponydroidos.c9");
        put("M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z", "org.ponydroidos.checkup");
        put("M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z", "org.ponydroidos.update");
        put("M20 5H4c-1.1 0-1.99.9-1.99 2L2 17c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zM11 8h2v2h-2V8zM11 11h2v2h-2v-2zM8 8h2v2H8V8zM8 11h2v2H8v-2zM7 13H5v-2h2v2zM7 10H5V8h2v2zM16 17H8v-2h8v2zM16 13h-2v-2h2v2zM16 10h-2V8h2v2zM19 13h-2v-2h2v2zM19 10h-2V8h2v2z", "org.ponydroidos.equestrian");
        put("M10 2h8c1.100 0 2 .9 2 2v16c0 1.100-.9 2-2 2H6c-1.100 0-2-.9-2-2V8zM8 12v3h3v-3zM13 12v3h3v-3zM8 16.500v3h3v-3zM13 16.500v3h3v-3z", "com.android.stk");
        put("M4 4h4v4h-4zM10 4h4v4h-4zM16 4h4v4h-4zM4 10h4v4h-4zM10 10h4v4h-4zM16 10h4v4h-4zM4 16h4v4h-4zM10 16h4v4h-4zM16 16h4v4h-4z", "ponydroid.allapps");   // K11b: the apps key of the home screen
        put("M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zM12 11.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z", "org.ponydroidos.gpstest");
    }

    /** Only functions, nothing to make. */
    private FlipLook() { }

    /** One app's key, or null when there is no picture for it. */
    static Bitmap icon(String app, int accent, int px) {
        String g = GLYPHS.get(app);
        if (g == null) return null;
        boolean cap = g.startsWith("*");
        Flip f = new Flip(accent);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float u = px / 92f;   // the design's keys are 84 x 74
        f.key(c, cap ? Flip.CAP : Flip.STEEL, 4 * u, 7 * u, 88 * u, 81 * u, 16 * u, u);
        Path p = Flip.path(cap ? g.substring(1) : g);
        p.setFillType(Path.FillType.EVEN_ODD);
        Matrix m = new Matrix();
        m.setScale(44 / 24f * u, 44 / 24f * u);
        m.postTranslate(24 * u, 21.5f * u);
        p.transform(m);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(cap ? f.on : Flip.INK);
        c.drawPath(p, q);
        return b;
    }

    /** Draws all icons into the pack's folder. False when it didn't work; the old ones stay then. */
    static boolean icons(int accent) {
        File out = new File(IconPacks.DIR + ID), tmp = new File(IconPacks.DIR + "." + ID + ".new");
        try {
            IconPacks.wipe(tmp);
            if (!tmp.mkdirs()) return false;
            for (String app : GLYPHS.keySet()) {
                File f = new File(tmp, app + ".png");
                try (FileOutputStream o = new FileOutputStream(f)) { if (!icon(app, accent, PX).compress(Bitmap.CompressFormat.PNG, 100, o)) throw new java.io.IOException(app); }
                f.setReadable(true, false);
            }
            tmp.setReadable(true, false); tmp.setExecutable(true, false);
            IconPacks.wipe(out);
            if (tmp.renameTo(out)) return true;
        } catch (Throwable e) { Log.w(TAG, "icons", e); }
        IconPacks.wipe(tmp);
        return false;
    }

    /** Everything in the accent colour, the pony and the grass black. The strip behind the status bar is black, as on the lock screen, so its icons stay readable. */
    static Bitmap wall(int accent, int w, int h) { return wall(accent, w, h, 0); }
    /** The same with the height of the status bar, 0 = in proportion. */
    private static Bitmap wall(int accent, int w, int h, int bar) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        new Flip.Meadow(w, h, accent | 0xFF000000, accent | 0xFF000000, Flip.INK, 9, 250, 560, 0, 470, 100).draw(c);
        Paint q = new Paint(); q.setColor(Flip.INK);
        c.drawRect(0, 0, w, bar > 0 ? bar : 39 * w / 480f, q);
        return b;
    }

    /** Makes it the wallpaper, and remembers which one it was, so a photo picked later is never replaced. */
    static void setWall(Context c, int accent) {
        try {
            Point s = new Point();
            c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(s);
            int d = c.getResources().getIdentifier("status_bar_height", "dimen", "android"), bar = d == 0 ? 0 : c.getResources().getDimensionPixelSize(d);
            int id = WallpaperManager.getInstance(c).setBitmap(wall(accent, Math.min(s.x, s.y), Math.max(s.x, s.y), bar), null, true, WallpaperManager.FLAG_SYSTEM);
            Sys.sysPut(c, WALL, id);
        } catch (Throwable e) { Log.e(TAG, "wallpaper", e); }
    }

    /** K11g: back to Android's own wallpaper, for a theme that brings none. */
    static void clearWall(Context c) {
        try { WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_SYSTEM); Sys.sysPut(c, WALL, 0); }
        catch (Throwable e) { Log.e(TAG, "wallpaper off", e); }
    }

    /** Whether our drawing is still the wallpaper. */
    static boolean wallOn(Context c) {
        int id = Sys.sys(c, WALL, 0);
        return id > 0 && id == WallpaperManager.getInstance(c).getWallpaperId(WallpaperManager.FLAG_SYSTEM);
    }
}
