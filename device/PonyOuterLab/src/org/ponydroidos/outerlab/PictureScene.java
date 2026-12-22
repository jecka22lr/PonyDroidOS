/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.graphics.Canvas;
import android.graphics.Paint;

/** K9a: "Picture": a photo from the gallery, framed to 128:36 in the camera app and saved here as greyscale
 *  (files/picture.gray); dithered like the viewfinder. */
final class PictureScene extends Scenes.Scene {
    private final Viewfinder vf = new Viewfinder();
    /** Reads the picture the user picked. */
    PictureScene(android.content.Context c) {
        try {
            byte[] g = java.nio.file.Files.readAllBytes(new java.io.File(c.getFilesDir(), "picture.gray").toPath());
            if (g.length == Scenes.W * Scenes.H) vf.setFrame(g, Scenes.W, Scenes.H);
        } catch (Throwable ignored) { }
    }
    @Override boolean still() { return true; }
    @Override void draw(Canvas c, Paint p, long ms) { vf.render(c, p, ms); }
}
