// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/** A person in lists: the picture, else the theme's figure, else the first letter, else a drawn figure. */
public final class Face {
    public static Bitmap draw(PonyLook k, Bitmap pic, String letter, int size) {
        Bitmap own = pic == null ? k.picture("l_person.webp") : null; if (own != null) return Bitmap.createScaledBitmap(own, size, size, true);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(k.accent); float r = size * k.round * .5f; c.drawRoundRect(0, 0, size, size, r, r, p);
        if (pic != null) { p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)); c.drawBitmap(pic, null, new Rect(0, 0, size, size), p); return b; }
        p.setColor(PonyLook.on(k.accent)); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size * .55f); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if (letter.isEmpty() || !Character.isLetter(letter.codePointAt(0))) { c.drawCircle(size / 2f, size * .38f, size * .17f, p); c.drawRoundRect(size * .22f, size * .62f, size * .78f, size * 1.1f, size * .25f, size * .25f, p); }
        else c.drawText(letter.toUpperCase(), size / 2f, size / 2f - (p.ascent() + p.descent()) / 2, p);
        return b;
    }
}
