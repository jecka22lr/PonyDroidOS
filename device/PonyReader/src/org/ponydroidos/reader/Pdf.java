// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.pdf.PdfRenderer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.view.View;

import java.io.File;
import java.io.IOException;

/** One page at a time, by Android's own PDF renderer. Only one picture is kept, so long documents cost no more than short ones. */
final class Pdf extends View {
    /** Hears which page is showing. */
    interface Turned { void to(int page, int of); }
    private final PdfRenderer r; private final ParcelFileDescriptor fd; private final HandlerThread t = new HandlerThread("pdf"); private final Handler bg, main = new Handler(Looper.getMainLooper()); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); private final Turned turned;
    private Bitmap b; int page; private int job; private float zoom = 1, x, y; private float shown = 1; private boolean end, closed; final int pages;

    /** Opens the PDF. Pages are drawn on a thread of their own. */
    Pdf(Context c, File f, Turned turned) throws IOException {
        super(c); this.turned = turned; fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        try { r = new PdfRenderer(fd); } catch (SecurityException e) { fd.close(); throw new IOException("LOCKED"); } catch (IOException | RuntimeException e) { fd.close(); throw new IOException("BROKEN", e); }
        pages = r.getPageCount(); t.start(); bg = new Handler(t.getLooper()); setFocusable(true); setDefaultFocusHighlightEnabled(false);
    }
    /** Goes to a page; "bottom" when coming back from the next one. */
    void go(int n, boolean bottom) { page = Math.max(0, Math.min(pages - 1, n)); end = bottom; if (!bottom) y = 0; turned.to(page + 1, pages); render(); }
    /** Draws the page as big as needed. When another one is asked for meanwhile, this one is dropped. */
    private void render() {
        int w = getWidth(), n = ++job, q = page; float z = zoom; if (w == 0) return;
        bg.post(() -> {
            if (n != job || closed) return; Bitmap o = null;
            try (PdfRenderer.Page g = r.openPage(q)) {
                float s = w * z / Math.max(1, g.getWidth()); float most = 9e6f / (g.getWidth() * s * g.getHeight() * s); if (most < 1) s *= (float) Math.sqrt(most);       // 36 MB at the very most
                o = Bitmap.createBitmap(Math.max(1, Math.round(g.getWidth() * s)), Math.max(1, Math.round(g.getHeight() * s)), Bitmap.Config.ARGB_8888); o.eraseColor(0xFFFFFFFF); Matrix m = new Matrix(); m.setScale(s, s); g.render(o, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            } catch (RuntimeException | OutOfMemoryError e) { o = null; }
            Bitmap d = o; main.post(() -> { if (n != job || closed) { if (d != null) d.recycle(); return; } if (b != null) b.recycle(); b = d; if (z != shown) { x = x * z / shown; y = y * z / shown; shown = z; } if (end) { y = 1e9f; end = false; } clamp(); invalidate(); });
        });
    }
    /** How much the picture has to be stretched until the sharp one is ready. */
    private float f() { return b == null ? 1 : getWidth() * zoom / b.getWidth(); }
    /** Keeps the page from leaving the screen. */
    private void clamp() { if (b == null) return; x = Math.max(0, Math.min(x, b.getWidth() * f() - getWidth())); y = Math.max(0, Math.min(y, b.getHeight() * f() - getHeight())); }
    /** The size is known or changed: draw again. */
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { render(); }
    /** Shows the page, in the middle when it is small. */
    @Override protected void onDraw(Canvas c) {
        c.drawColor(0xFF606060); if (b == null) return;
        float f = f(), h = b.getHeight() * f; c.translate(-x, h < getHeight() ? (getHeight() - h) / 2 : -y); c.scale(f, f); c.drawBitmap(b, 0, 0, p);
    }
    /** Down reads on into the next page. */
    void scroll(int dir) {
        if (b == null) return; float o = y; y += dir * getHeight() * .3f; clamp();
        if (y == o) { if (dir > 0 && page < pages - 1) go(page + 1, false); else if (dir < 0 && page > 0) go(page - 1, true); } else invalidate();
    }
    /** Sideways: other page, or along the page when zoomed in. */
    void side(int dir) { if (zoom <= 1) { go(page + dir, false); return; } float o = x; x += dir * getWidth() * .35f; clamp(); if (x != o) invalidate(); }
    /** Bigger or smaller, from 1 to 4 times. */
    void zoom(int dir) { float z = Math.max(1, Math.min(4, zoom * (dir > 0 ? 1.4f : 1 / 1.4f))); if (z < 1.1f) z = 1; if (z != zoom) { zoom = z; render(); } }
    /** Closes the file on the thread that uses it, or the renderer would crash. */
    void close() { closed = true; job++; bg.post(() -> { try { r.close(); } catch (RuntimeException ignored) { } t.quitSafely(); }); if (b != null) b.recycle(); b = null; }
}
