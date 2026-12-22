/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** K8x: the camera's viewfinder on the outer screen: a 128x36 greyscale frame from the camera, dithered (4x4 Bayer,
 *  so greys survive the 1-bit panel), mirrored when the lid is open (the screen faces the subject then). */
final class Viewfinder extends Scenes.Scene {
    static final int W = Scenes.W, H = Scenes.H;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private final Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final int[] px = new int[W * H];
    private volatile byte[] frame; private volatile int fw, fh; volatile boolean mirror;

    /** A new picture from the camera. */
    void setFrame(byte[] g, int w, int h) { frame = g; fw = w; fh = h; }

    @Override int fps() { return 30; }   // the camera sends up to 30 a second
    @Override boolean ownsTap() { return true; }
    @Override void onTap() { }
    @Override boolean ownsDoubleTap() { return true; }
    @Override void onDoubleTap() { }

    /** Turns the greys of the picture into dots and draws them. */
    @Override void draw(Canvas c, Paint p, long ms) {
        byte[] g = frame; int w = fw, h = fh;
        if (g == null || w <= 0 || h <= 0) { c.drawColor(0xFF000000); return; }
        for (int y = 0; y < H; y++) {
            int sy = Math.min(h - 1, y * h / H);
            for (int x = 0; x < W; x++) {
                int sx = Math.min(w - 1, x * w / W);
                if (mirror) sx = w - 1 - sx;
                int v = g[sy * w + sx] & 0xFF;
                int t = BAYER[(y & 3) * 4 + (x & 3)] * 16 + 8;   // threshold 8..248
                px[y * W + x] = v > t ? 0xFFFFFFFF : 0xFF000000;
            }
        }
        bmp.setPixels(px, 0, W, 0, 0, W, H);
        c.drawBitmap(bmp, 0, 0, null);
    }
}
