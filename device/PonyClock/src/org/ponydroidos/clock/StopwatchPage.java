// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.ponydroidos.clock.engine.Stopwatch;

import java.util.ArrayList;
import java.util.List;

/** The stopwatch: OK starts and stops, # takes a lap while it runs and resets it when stopped. */
final class StopwatchPage extends Page {
    private TextView big, sub;
    private ListView lv;
    private final List<Long> laps = new ArrayList<>();
    private final Adapter adapter = new Adapter();

    /** The page with the stopwatch. */
    StopwatchPage(Clock a) { super(a); }

    /** Builds the page. */
    @Override View build() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        big = ui.text(48, ui.text);
        big.setGravity(Gravity.CENTER); big.setSingleLine(); big.setPadding(0, ui.dp(14), 0, 0); big.setFontFeatureSettings("tnum");
        l.addView(big, new LinearLayout.LayoutParams(-1, -2));
        sub = ui.text(14, ui.dim);
        sub.setGravity(Gravity.CENTER); sub.setPadding(0, 0, 0, ui.dp(10));
        l.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        lv = new ListView(a);
        lv.setSelector(ui.focus()); lv.setDivider(null); lv.setAdapter(adapter); lv.setDefaultFocusHighlightEnabled(false);
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        return l;
    }
    /** Puts the d-pad in the list. */
    @Override void focus() { lv.requestFocus(); }

    /** Reads the laps again. */
    @Override void reload() {
        laps.clear();
        laps.addAll(Stopwatch.laps());
        adapter.notifyDataSetChanged();
        show();
    }
    /** Shows the time. */
    private void show() {
        int st = Stopwatch.state();
        big.setText(Stopwatch.format(Stopwatch.total(), true));
        big.setTextColor(st == Stopwatch.RUNNING ? ui.text : st == Stopwatch.PAUSED ? ui.accent : ui.dim);
        sub.setText(st == Stopwatch.RUNNING ? (laps.isEmpty() ? tr(R.string.running) : tr(R.string.lap_n, laps.size() + 1) + "  ·  "
                + Stopwatch.format(Stopwatch.total() - laps.get(laps.size() - 1), true)) : st == Stopwatch.PAUSED ? tr(R.string.paused) : "");
    }
    /** Often while it runs, seldom when it doesn't. */
    @Override long tick() { show(); return Stopwatch.state() == Stopwatch.RUNNING ? 40 : 1000; }

    /** OK starts and pauses, the others are at the bottom of the screen. */
    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            Stopwatch.toggle(a);
            a.reloadAll();
            a.retick();   // the fast ticks start or stop
            return true;
        }
        if (code == KeyEvent.KEYCODE_POUND) {
            if (Stopwatch.state() == Stopwatch.RUNNING) Stopwatch.lap(a); else Stopwatch.reset(a);
            reload(); keys();
            return true;
        }
        return digit(code);
    }

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        int st = Stopwatch.state();
        ui.keys(a.keyBar, ui.key("✱", tr(R.string.menu)), ui.key("OK", tr(st == Stopwatch.RUNNING ? R.string.pause : st == Stopwatch.PAUSED ? R.string.resume : R.string.start)),
                st == Stopwatch.RESET ? null : ui.key("#", tr(st == Stopwatch.RUNNING ? R.string.lap : R.string.reset)));
    }

    /** The text with all keys. */
    @Override String help() { return tr(R.string.help_stopwatch); }

    /** Turns the laps into rows, the last one first. */
    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return laps.size(); }
        @Override public Object getItem(int p) { return null; }
        @Override public long getItemId(int p) { return p; }
        /** Fills a row. */
        @Override public View getView(int p, View v, ViewGroup parent) {
            LinearLayout r = v instanceof LinearLayout ? (LinearLayout) v : row();
            int i = laps.size() - 1 - p;   // newest first
            long at = laps.get(i), prev = i == 0 ? 0 : laps.get(i - 1);
            ((TextView) r.getChildAt(0)).setText(tr(R.string.lap_n, i + 1));
            ((TextView) r.getChildAt(1)).setText(Stopwatch.format(at - prev, true));
            ((TextView) r.getChildAt(2)).setText(Stopwatch.format(at, true));
            return r;
        }
        /** Builds a row. */
        private LinearLayout row() {
            LinearLayout r = new LinearLayout(a);
            r.setPadding(ui.dp(16), ui.dp(6), ui.dp(16), ui.dp(6));
            for (int i = 0; i < 3; i++) {
                TextView t = ui.text(15, i == 1 ? ui.text : ui.dim);
                t.setGravity(i == 0 ? Gravity.START : Gravity.END); t.setFontFeatureSettings("tnum");
                r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            }
            return r;
        }
    }
}
