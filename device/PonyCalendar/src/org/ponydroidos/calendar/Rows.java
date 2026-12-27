// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;

/** A list of day headers (LocalDate) and events (Cal.Inst), for the agenda and the day screen. Only events can be picked. */
final class Rows extends BaseAdapter {
    final ArrayList<Object> items = new ArrayList<>();
    private final Context c;
    private final int accent, dim;
    /** The day the list is for, so an event that started earlier reads "Until 10:00" instead of its start. */
    Rows(Context c) { this.c = c; accent = Cal.accent(c); dim = Cal.secondary(c); }

    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int i) { return items.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int i) { return items.get(i) instanceof LocalDate ? 0 : 1; }
    /** Days are headings and can't be picked. */
    @Override public boolean areAllItemsEnabled() { return false; }
    /** Only appointments can be picked. */
    @Override public boolean isEnabled(int i) { return items.get(i) instanceof Cal.Inst; }

    /** Fills a row: a day, or an appointment with the colour of its calendar. */
    @Override public View getView(int pos, View v, ViewGroup parent) {
        Object o = items.get(pos);
        if (o instanceof LocalDate) {
            TextView t = (TextView) v;
            if (t == null) {
                t = new TextView(c); t.setTextSize(13); t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setPadding(Cal.dp(c, 16), Cal.dp(c, 12), Cal.dp(c, 16), Cal.dp(c, 4));
            }
            LocalDate d = (LocalDate) o;
            String s = Cal.dayTitle(c, d);
            if (d.equals(LocalDate.now())) s = tr(R.string.today_is, s);
            else if (d.equals(LocalDate.now().plusDays(1))) s = tr(R.string.tomorrow_is, s);
            t.setText(s); t.setTextColor(d.equals(LocalDate.now()) ? accent : dim);
            return t;
        }
        Holder h;
        if (v == null) {
            LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(Cal.dp(c, 16), Cal.dp(c, 8), Cal.dp(c, 12), Cal.dp(c, 8));
            l.setMinimumHeight(Cal.dp(c, 52));
            h = new Holder(); h.bar = new View(c); l.addView(h.bar, new LinearLayout.LayoutParams(Cal.dp(c, 5), Cal.dp(c, 36)));
            h.time = new TextView(c); h.time.setTextSize(13); h.time.setTextColor(dim); h.time.setPadding(Cal.dp(c, 10), 0, Cal.dp(c, 6), 0);
            l.addView(h.time, new LinearLayout.LayoutParams(Cal.dp(c, 78), -2));
            LinearLayout col = new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL);
            h.title = new TextView(c); h.title.setTextSize(17.5f); h.title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); h.title.setSingleLine(); h.title.setEllipsize(TextUtils.TruncateAt.END);
            h.title.setTextColor(Cal.primary(c));
            h.sub = new TextView(c); h.sub.setTextSize(13); h.sub.setTextColor(dim); h.sub.setSingleLine(); h.sub.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(h.title); col.addView(h.sub);
            l.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            l.setTag(h); v = l;
        }
        h = (Holder) v.getTag();
        Cal.Inst i = (Cal.Inst) o;
        h.bar.setBackgroundColor(i.color);
        int day = dayOf(pos);
        String time;
        if (i.allDay) time = tr(R.string.all_day);
        else if (i.startDay < day && i.endDay > day) time = tr(R.string.all_day);
        else if (i.startDay < day) time = tr(R.string.until, Cal.time(c, i.end));
        else time = Cal.time(c, i.begin) + "\n" + (i.endDay > day ? "…" : Cal.time(c, i.end));
        h.time.setText(time);
        h.title.setText(i.title());
        String sub = i.where == null ? "" : i.where.trim();
        if (i.repeats) sub = sub.isEmpty() ? tr(R.string.repeats) : "↻ " + sub;
        h.sub.setText(sub); h.sub.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
        return v;
    }
    /** Which day a row belongs to. */
    private int dayOf(int pos) {
        for (int p = pos; p >= 0; p--) if (items.get(p) instanceof LocalDate) return Cal.julian((LocalDate) items.get(p));
        return forDay;
    }
    int forDay;

    /** The parts of one row. */
    private static final class Holder { View bar; TextView time, title, sub; }

    /** A list the d-pad can use, with our focus look. */
    static ListView list(Activity a, Rows r) {
        ListView l = new ListView(a); l.setAdapter(r); l.setSelector(Cal.focusBg(a)); l.setDrawSelectorOnTop(false);
        l.setItemsCanFocus(false); l.setDivider(new android.graphics.drawable.ColorDrawable(new org.ponydroidos.look.PonyLook(a).line())); l.setDividerHeight(1);
        l.setOnItemClickListener((p, v, i, id) -> open(a, (Cal.Inst) r.getItem(i)));
        return l;
    }

    /** Opens an appointment, on the right day when it repeats. */
    static void open(Activity a, Cal.Inst i) {
        a.startActivity(new Intent(a, EventActivity.class).putExtra("id", i.id).putExtra("begin", i.begin).putExtra("end", i.end));
    }
}
