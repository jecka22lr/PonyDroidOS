// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.menu;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import org.ponydroidos.look.PonyLook;

/**
 * One cell: picture, name and key. Every picture has a motion of its own; the cells take turns, the one the d-pad is on moves more often.
 * The theme's mark comes in behind it, picture by picture, as on the phones these themes are from.
 */
final class Cell extends View {
    static final int SIZE = 96;
    private static final int LAST = 800, TURN = 4200, OFTEN = 1500, STEP = 40, MARK = 45; static final int TILE = 160;
    private final TextPaint mText = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG); private final Rect mFrom = new Rect(), mTo = new Rect();
    private final PonyLook mLook; private final Drawable mPlate; private final float mDp; private final String mKey; private final int mAt, mInk, mInkOn, mNum, mTile, mEdge, mLabel, mLabelOn;
    private Bitmap mRest, mOn, mMark; private String mName = "", mArt = ""; private long mStart, mLit; private boolean mDim, mPale, mPlay;

    Cell(Context c, PonyLook look, String key, int at) {
        super(c); mLook = look; mKey = key; mAt = at; mDp = getResources().getDisplayMetrics().density; mPlate = look.plate(PonyLook.TILE, false, true);
        mInk = look.colour("ink", look.text); mInkOn = look.colour("inkOn", look.onPlate(PonyLook.TILE, false, true)); mNum = look.colour("num", look.dim);
        mTile = look.colour("tile", 0); mEdge = look.colour("edge", 0); mLabel = look.colour("label", 0); mLabelOn = look.colour("labelOn", 0);
        setFocusable(true); setDefaultFocusHighlightEnabled(false); setAccessibilityDelegate(null);
    }

    /** What it opens; paler when that isn't there. */
    void show(Apps.Item i, boolean tools) { mDim = i.open == null && !tools; mName = i.name; mArt = i.art; setContentDescription(getContext().getString(R.string.cell_key, i.name, mKey)); invalidate(); }
    void picture(Bitmap rest, Bitmap on) { mRest = rest; mOn = on; invalidate(); }
    /** The theme's mark: square pictures below each other, the last one stays. */
    void mark(Bitmap b) { mMark = b; invalidate(); }
    void pale(boolean on) { if (mPale != on) { mPale = on; invalidate(); } }
    void play() { if (!mPlay) { mPlay = true; mStart = SystemClock.uptimeMillis(); invalidate(); } }
    void stop() { mPlay = false; }

    @Override protected void onFocusChanged(boolean on, int way, Rect from) { super.onFocusChanged(on, way, from); mLit = mStart = SystemClock.uptimeMillis(); if (!on) mStart -= LAST; invalidate(); }

    /** Turns, swings or squeezes the canvas around the middle of the picture; t runs from 0 to 1. */
    private static void move(Canvas c, String art, float t, float u) {
        float wave = (float) Math.sin(2 * Math.PI * t), fade = 1 - t, bump = (float) Math.sin(Math.PI * t), half = SIZE / 2f;
        switch (art) {
            case "phone": c.rotate(14 * fade * (float) Math.sin(10 * Math.PI * t)); break;                       // rings
            case "book": c.scale(1 - .75f * Math.abs(wave), 1); break;                                           // leafs through
            case "mail": c.translate(0, -9 * u * Math.abs(wave) * fade); break;                                  // hops
            case "globe": c.scale(Math.max(.08f, Math.abs((float) Math.cos(2 * Math.PI * t))), 1); break;        // goes round
            case "cam": c.scale(1 + .2f * bump, 1 + .2f * bump); break;                                          // zooms
            case "prints": c.rotate(-12 * bump, -half * .6f, half * .6f); break;                                 // opens
            case "music": c.translate(0, -4 * u * Math.abs(wave)); c.rotate(12 * wave); break;                   // sways
            case "cal": c.scale(1, 1 - .7f * bump, 0, -half * .6f); break;                                       // turns a page
            case "clock": c.rotate(30 * Math.round(12 * t)); break;                                              // ticks
            case "folder": c.scale(1 + .1f * wave * fade, 1 - .2f * wave * fade, 0, half * .6f); break;          // is pressed
            case "gears": c.rotate(360 * t * t * (3 - 2 * t)); break;                                            // turns
            default: c.scale(1 - .35f * (float) Math.cos(1.5 * Math.PI * t) * fade, 1 - .35f * (float) Math.cos(1.5 * Math.PI * t) * fade);   // pops up
        }
    }

    /** With an edge in the opposite shade, so it reads on any background. */
    private void word(Canvas c, String s, float x, float y, int ink) {
        if (mLabel == 0) { mText.setStyle(Paint.Style.STROKE); mText.setStrokeWidth(2 * mDp); mText.setStrokeJoin(Paint.Join.ROUND); mText.setColor(PonyLook.on(ink) & 0x00FFFFFF | 0xB0000000); c.drawText(s, x, y, mText); mText.setStyle(Paint.Style.FILL); }
        mText.setColor(ink); c.drawText(s, x, y, mText);
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(), x = (w - TILE) / 2, y = (h - TILE) / 2; boolean on = isFocused() && !mPale; long now = SystemClock.uptimeMillis(), next = -1;
        if (mTile != 0) { mPaint.setAlpha(255); mPaint.setColor(mTile); c.drawRect(x + 4, y + 3, x + 156, y + 157, mPaint); mPaint.setStyle(Paint.Style.STROKE); mPaint.setColor(mEdge); c.drawRect(x + 4.5f, y + 3.5f, x + 155.5f, y + 156.5f, mPaint); mPaint.setStyle(Paint.Style.FILL); }
        if (on && mMark != null) {
            int all = mMark.getHeight() / TILE, f = (int) Math.min(all - 1, (now - mLit) / MARK); mFrom.set(0, f * TILE, TILE, f * TILE + TILE); mTo.set(x, y, x + TILE, y + TILE); mPaint.setAlpha(255); c.drawBitmap(mMark, mFrom, mTo, mPaint);
            if (f < all - 1) next = MARK;
        } else if (on && mLabel == 0) { mPlate.setBounds(x + 2, y + 2, x + TILE - 2, y + TILE - 2); mPlate.draw(c); }

        Bitmap b = on ? mOn : mRest;
        if (b != null) {
            int turn = on ? OFTEN : TURN; long at = mPlay ? (now - mStart + (on ? 0 : TURN - mAt * TURN / 12)) % turn : LAST;
            if (mPlay) next = next > 0 ? next : at < LAST ? STEP : turn - at;
            c.save(); c.translate(w / 2f, y + 57); if (at < LAST && !mDim) move(c, mArt, at / (float) LAST, mDp);
            mPaint.setAlpha(mDim ? 90 : 255); c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, mPaint); c.restore();
        }

        mText.setTextSize(17.5f * mDp); mText.setTypeface(Typeface.DEFAULT_BOLD); mText.setTextAlign(Paint.Align.CENTER); int ink = on ? mInkOn : mInk;
        if (mLabel != 0) { mPaint.setAntiAlias(true); mPaint.setColor(on ? mLabelOn : mLabel); c.drawRoundRect(x + 5, y + 107, x + 155, y + 139, 8, 8, mPaint); }
        word(c, TextUtils.ellipsize(mName, mText, TILE - 14, TextUtils.TruncateAt.END).toString(), w / 2f, y + 131, ink);
        { mText.setTextSize(12 * mDp); mText.setTextAlign(Paint.Align.LEFT); word(c, mKey, x + 10, y + 23, on ? mInkOn : mNum); }
        if (next > 0) postInvalidateDelayed(next);
    }
}
