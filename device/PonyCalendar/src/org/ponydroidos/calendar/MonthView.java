// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.SparseArray;
import android.view.View;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.Locale;

/** The month grid, drawn in one go: weekday letters, 6 weeks, the picked day in the accent, today ringed, up to 3 dots per day. */
public class MonthView extends View {
    LocalDate sel = LocalDate.now();
    int year, month;                 // the month on show
    DayOfWeek first = DayOfWeek.MONDAY;
    boolean weekNumbers;
    /** Julian day to calendar colours of its events (at most 3) and how many there are (last slot). */
    SparseArray<int[]> marks = new SparseArray<>();

    private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent, onAccent, text, dim, line;
    private final RectF r = new RectF();

    /** The month, drawn by hand: 42 text fields would be slow and heavy. */
    public MonthView(Context c) {
        super(c);
        accent = Cal.accent(c); onAccent = Cal.on(accent); text = Cal.primary(c); dim = Cal.secondary(c); line = Cal.alpha(dim, 0x30);
        num.setTextAlign(Paint.Align.CENTER); num.setTextSize(Cal.dp(c, 17));
        small.setTextAlign(Paint.Align.CENTER); small.setTextSize(Cal.dp(c, 11));
        setYearMonth(sel);
    }

    /** Which month to show. */
    void setYearMonth(LocalDate d) { year = d.getYear(); month = d.getMonthValue(); }
    /** The first day in the grid, often still in the month before. */
    LocalDate gridStart() {
        LocalDate f = LocalDate.of(year, month, 1);
        int back = (f.getDayOfWeek().getValue() - first.getValue() + 7) % 7;
        return f.minusDays(back);
    }

    /** Draws the names of the days, the days and the dots of their appointments. */
    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight(), left = weekNumbers ? Cal.dp(getContext(), 22) : 0;
        float head = Cal.dp(getContext(), 22), cw = (w - left) / 7f, ch = (h - head) / 6f;
        small.setColor(dim); small.setTypeface(Typeface.DEFAULT);
        for (int i = 0; i < 7; i++) {
            DayOfWeek d = first.plus(i);
            c.drawText(d.getDisplayName(TextStyle.SHORT, Locale.getDefault()), left + cw * i + cw / 2, head - Cal.dp(getContext(), 6), small);
        }
        fill.setColor(line); c.drawRect(0, head - 1, w, head, fill);
        LocalDate day = gridStart(), today = LocalDate.now();
        Paint.FontMetrics fm = num.getFontMetrics();
        float rad = Math.min(cw, ch) / 2 - Cal.dp(getContext(), 2), dot = Cal.dp(getContext(), 2.5f);
        for (int row = 0; row < 6; row++) {
            float top = head + ch * row;
            if (weekNumbers) { small.setColor(dim); c.drawText(String.valueOf(day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)), left / 2f, top + ch / 2 + Cal.dp(getContext(), 4), small); }
            for (int col = 0; col < 7; col++, day = day.plusDays(1)) {
                float cx = left + cw * col + cw / 2, cy = top + ch / 2 - Cal.dp(getContext(), 3);
                boolean in = day.getMonthValue() == month, picked = day.equals(sel), now = day.equals(today);
                int color = in ? text : Cal.alpha(dim, 0x80);
                if (picked) {
                    fill.setColor(accent); r.set(cx - cw / 2 + 3, top + 3, cx + cw / 2 - 3, top + ch - 3);
                    c.drawRoundRect(r, Cal.dp(getContext(), 8), Cal.dp(getContext(), 8), fill); color = onAccent;
                } else if (now) {
                    fill.setColor(accent); fill.setStyle(Paint.Style.STROKE); fill.setStrokeWidth(Cal.dp(getContext(), 2));
                    c.drawCircle(cx, cy + (fm.ascent + fm.descent) / 2, rad * 0.8f, fill); fill.setStyle(Paint.Style.FILL);
                    color = accent;
                }
                num.setColor(color); num.setTypeface(now || picked ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                c.drawText(String.valueOf(day.getDayOfMonth()), cx, cy, num);
                int[] m = marks.get(Cal.julian(day));
                if (m != null) {
                    int n = Math.min(3, m.length - 1); float y = cy + Cal.dp(getContext(), 11), x0 = cx - (n - 1) * dot * 1.5f;
                    for (int i = 0; i < n; i++) { fill.setColor(picked ? onAccent : m[i]); c.drawCircle(x0 + i * dot * 3, y, dot, fill); }
                }
            }
        }
    }
}
