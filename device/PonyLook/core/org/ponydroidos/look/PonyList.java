/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.look;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Every list of ours, as on the SH-06A: a full row lights up, each has a boxed number that opens it, a picture, its name and what is set now.
 * With numbers there are nine rows to a page. Rows draw themselves: one view each.
 */
public final class PonyList extends ListView {
    /** One row. Without go it is the name of a section. */
    public static final class Row {
        final CharSequence name, value; final Runnable go; Supplier<Bitmap> from; Bitmap pic; boolean on, wide;
        public Row(CharSequence name, CharSequence value, Supplier<Bitmap> picture, Runnable go) { this.name = name; this.value = value; from = picture; this.go = go; }
        /** The one that is chosen now. */
        public Row on(boolean on) { this.on = on; return this; }
        /** The picture shows something, so it goes to the end of the row and larger. */
        public Row wide() { wide = true; return this; }
    }

    public static final int PAGE = 9;
    private final PonyLook k; private final boolean numbers; private final float d; private List<Row> rows = new ArrayList<>(); private final Rows adapter = new Rows(); private Runnable turned; private int down, page = -1;

    public PonyList(Context c, PonyLook k, boolean numbers) {
        super(c); this.k = k; this.numbers = numbers; d = k.d; setSelector(k.selector()); setDefaultFocusHighlightEnabled(false); setDivider(null); setVerticalScrollBarEnabled(!numbers); setAdapter(adapter);
        setOnItemClickListener((p, v, at, id) -> rows.get(at).go.run());
        setOnItemSelectedListener(new OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int at, long id) { turn(at); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
    }

    public void set(List<Row> l) {
        if (numbers && l.size() > PAGE) { l = new ArrayList<>(l); while (l.size() % PAGE != 0) l.add(new Row(null, null, null, null)); }
        rows = l; page = -1; adapter.notifyDataSetChanged(); if (turned != null) turned.run(); }
    /** Called when another page is shown. */
    public void turned(Runnable r) { turned = r; }
    /** "1/2", or nothing when all fits on one page. */
    public String page() { int n = (rows.size() + PAGE - 1) / PAGE; return n < 2 ? "" : Math.max(0, getSelectedItemPosition()) / PAGE + 1 + "/" + n; }

    private void turn(int at) {
        if (numbers) { if (at / PAGE != page && getHeight() > 0) { page = at / PAGE; setSelectionFromTop(at, at % PAGE * high()); if (turned != null) turned.run(); } }
        else if (at == 1 && rows.get(0).go == null) setSelectionFromTop(1, dp(24));   // or the first section's name stays out of sight
    }
    /** A page fills the screen. */
    private int high() { return numbers && getHeight() > 0 ? Math.max(dp(40), getHeight() / PAGE) : dp(46); }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); page = -1; post(() -> { adapter.notifyDataSetChanged(); turn(Math.max(0, getSelectedItemPosition())); }); }
    private int dp(float x) { return Math.round(x * d); }

    /** A number opens its row, on release and only when it was also pressed here. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), n = c - KeyEvent.KEYCODE_1; if (!numbers || n < 0 || n >= PAGE) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) down = c; return true; }
        int at = Math.max(0, getSelectedItemPosition()) / PAGE * PAGE + n;
        if (down == c && at < rows.size() && rows.get(at).go != null) { setSelection(at); rows.get(at).go.run(); }
        down = 0; return true;
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return rows.get(i).go != null; }
        @Override public View getView(int at, View old, ViewGroup p) { Line l = old == null ? new Line(getContext()) : (Line) old; l.show(rows.get(at), at); return l; }
    }

    private final class Line extends View {
        private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF box = new RectF(); private final Rect from = new Rect(); private Row r; private int at;
        Line(Context c) { super(c); }
        void show(Row r, int at) { this.r = r; this.at = at; setContentDescription(TextUtils.isEmpty(r.value) ? r.name : r.name + ", " + r.value); requestLayout(); invalidate(); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), r.go == null && r.name != null ? dp(24) : high()); }
        @Override public void setSelected(boolean s) { super.setSelected(s); invalidate(); }

        private void pen(float size, int colour, Paint.Align a) { t.setStyle(Paint.Style.FILL); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextSize(size * d); t.setColor(colour); t.setTextAlign(a); }
        /** One line of text around the middle of the row; gives its width. */
        private float text(Canvas c, CharSequence s, float x, float room) {
            String o = TextUtils.ellipsize(s, t, Math.max(0, room), TextUtils.TruncateAt.END).toString(); c.drawText(o, x, (getHeight() - t.ascent() - t.descent()) / 2, t); return t.measureText(o);
        }

        @Override protected void onDraw(Canvas c) {
            if (r.name == null) return;
            int w = getWidth(), h = getHeight(); boolean lit = isSelected() && PonyList.this.isFocused(); float x = 8 * d, end = w - 10 * d;
            if (r.go == null) { t.setStyle(Paint.Style.FILL); t.setColor(k.section()); c.drawRect(0, 0, w, h, t); pen(13, k.sectionText(), Paint.Align.LEFT); text(c, r.name, 11 * d, w - 22 * d); return; }
            int ink = lit ? k.selectedText() : k.text;
            if (!lit) { t.setStyle(Paint.Style.FILL); t.setColor(k.line()); c.drawRect(0, h - 1, w, h, t); }
            if (numbers) {
                box.set(x + d, h / 2f - 9.5f * d, x + 20 * d, h / 2f + 9.5f * d);
                t.setStyle(r.on ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE); t.setStrokeWidth(1.4f * d); t.setColor(r.on ? k.accent : ink); c.drawRoundRect(box, 3 * d, 3 * d, t); t.setStrokeWidth(0);
                pen(14, r.on ? PonyLook.on(k.accent) : ink, Paint.Align.CENTER); text(c, String.valueOf(at % PAGE + 1), box.centerX(), w);
                x += 29 * d;
            }
            if (r.pic == null && r.from != null) { r.pic = r.from.get(); r.from = null; }
            if (r.pic != null) {
                float pw = r.wide ? Math.min(76 * d, (h - 8 * d) * r.pic.getWidth() / r.pic.getHeight()) : 32 * d, ph = r.wide ? pw * r.pic.getHeight() / r.pic.getWidth() : pw, l = r.wide ? end - pw : x;
                box.set(l, (h - ph) / 2, l + pw, (h + ph) / 2); from.set(0, 0, r.pic.getWidth(), r.pic.getHeight()); t.setAlpha(255); c.drawBitmap(r.pic, from, box, t);
                if (r.wide) end -= pw + 8 * d; else x += 40 * d;
            }
            if (r.on) {   // the tick beside what is chosen
                t.setStyle(Paint.Style.STROKE); t.setStrokeWidth(3 * d); t.setColor(lit ? ink : k.accent); float m = h / 2f; c.drawLine(end - 15 * d, m, end - 10 * d, m + 5 * d, t); c.drawLine(end - 10 * d, m + 5 * d, end - 1 * d, m - 6 * d, t); t.setStrokeWidth(0); end -= 21 * d;
            }
            pen(17.5f, ink, Paint.Align.LEFT); float need = t.measureText(r.name, 0, r.name.length());
            if (!TextUtils.isEmpty(r.value)) { pen(14, lit ? ink : k.valueText(), Paint.Align.RIGHT); end -= text(c, r.value, end, Math.max((end - x) * .5f, end - x - need - 8 * d)) + 8 * d; }
            pen(17.5f, ink, Paint.Align.LEFT); if (need > end - x) t.setTextSize(Math.max(13 * d, 17.5f * d * (end - x) / need)); text(c, r.name, x, end - x);
        }
    }
}
