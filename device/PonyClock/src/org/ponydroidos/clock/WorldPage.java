// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.clock.engine.Prefs;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/** The time here and in the cities that were added. */
final class WorldPage extends Page {
    static final int PICK = 7;
    private final List<String> zones = new ArrayList<>();
    private TextView here, date;
    private ListView lv;
    private final Adapter adapter = new Adapter();

    /** The page with the cities. */
    WorldPage(Clock a) { super(a); }

    /** Builds the page. */
    @Override View build() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        here = ui.text(48, ui.text);
        here.setGravity(Gravity.CENTER); here.setPadding(0, ui.dp(10), 0, 0); here.setFontFeatureSettings("tnum");
        l.addView(here, new LinearLayout.LayoutParams(-1, -2));
        date = ui.text(14, ui.dim);
        date.setGravity(Gravity.CENTER); date.setPadding(0, 0, 0, ui.dp(8));
        l.addView(date, new LinearLayout.LayoutParams(-1, -2));
        lv = new ListView(a);
        lv.setSelector(ui.focus()); lv.setDivider(null); lv.setAdapter(adapter); lv.setDefaultFocusHighlightEnabled(false);
        lv.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { keys(); }
            @Override public void onNothingSelected(AdapterView<?> p) { keys(); }
        });
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        return l;
    }
    /** Puts the d-pad in the list. */
    @Override void focus() { lv.requestFocus(); }

    /** Reads the cities again. */
    @Override void reload() {
        zones.clear();
        zones.addAll(Prefs.getCities());
        adapter.notifyDataSetChanged();
        tick();
    }
    /** Shows the time here and there. */
    @Override long tick() {
        Date now = new Date();
        here.setText(DateFormat.getTimeFormat(a).format(now));
        String day = DateFormat.format(DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), "EEEEMMMMd"), now).toString();
        date.setText(day + "\n" + TimeZone.getDefault().getDisplayName(TimeZone.getDefault().inDaylightTime(now), TimeZone.LONG));
        if (System.currentTimeMillis() / 1000 % 60 == 0) adapter.notifyDataSetChanged();
        return 1000;
    }

    /** The highlighted city, or null. */
    private String selected() {
        int p = lv.getSelectedItemPosition();
        return p >= 0 && p < zones.size() ? zones.get(p) : null;
    }

    /** Asks for a city. */
    private void add() { a.startActivityForResult(new Intent(a, Cities.class), PICK); }
    /** Adds the picked city. */
    void added(String zone) {
        if (zone == null) return;
        List<String> l = Prefs.getCities();
        if (!l.contains(zone)) l.add(zone);
        Prefs.setCities(l);
        reload();
        lv.setSelection(l.indexOf(zone));
    }
    /** Takes a city out. */
    private void remove(String zone) {
        List<String> l = Prefs.getCities();
        l.remove(zone);
        Prefs.setCities(l);
        Toast.makeText(a, tr(R.string.city_removed, Cities.name(zone)), Toast.LENGTH_SHORT).show();
        reload(); keys();
    }
    /** Moves a city up or down. */
    private void move(String zone, int by) {
        List<String> l = Prefs.getCities();
        int i = l.indexOf(zone), j = i + by;
        if (i < 0 || j < 0 || j >= l.size()) return;
        l.remove(i); l.add(j, zone);
        Prefs.setCities(l);
        reload(); lv.setSelection(j);
    }

    /** What the keys do here. */
    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            if (selected() == null) add();
            return true;
        }
        if (code == KeyEvent.KEYCODE_POUND) { String z = selected(); if (z != null) remove(z); return true; }
        return digit(code);
    }

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        ui.keys(a.keyBar, ui.key("✱", tr(R.string.menu)), selected() == null ? ui.key("OK", tr(R.string.add_city)) : null,
                selected() == null ? null : ui.key("#", tr(R.string.remove)));
    }

    /** The star menu. */
    @Override void menu(List<String> names, List<Runnable> acts) {
        names.add(tr(R.string.add_city)); acts.add(this::add);
        String z = selected();
        if (z == null) return;
        int i = zones.indexOf(z);
        if (i > 0) { names.add(tr(R.string.move_up)); acts.add(() -> move(z, -1)); }
        if (i < zones.size() - 1) { names.add(tr(R.string.move_down)); acts.add(() -> move(z, 1)); }
        names.add(tr(R.string.remove)); acts.add(() -> remove(z));
    }

    /** The text with all keys. */
    @Override String help() { return tr(R.string.help_world); }

    /** Turns the cities into rows, with one for adding below them. */
    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return zones.size() + 1; }
        @Override public Object getItem(int p) { return null; }
        @Override public long getItemId(int p) { return p; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int p) { return p < zones.size() ? 0 : 1; }
        /** Fills a row. */
        @Override public View getView(int p, View v, ViewGroup parent) {
            if (p == zones.size()) {
                TextView t = v instanceof TextView ? (TextView) v : ui.text(16, ui.text);
                t.setText("+  " + tr(R.string.add_city));
                t.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
                return t;
            }
            LinearLayout r = v instanceof LinearLayout ? (LinearLayout) v : row();
            String z = zones.get(p);
            TimeZone tz = TimeZone.getTimeZone(z);
            long now = System.currentTimeMillis();
            java.text.DateFormat f = DateFormat.getTimeFormat(a);
            f.setTimeZone(tz);
            ((TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(0)).setText(Cities.name(z));
            ((TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1)).setText(Cities.offset(tz, now));
            ((TextView) r.getChildAt(1)).setText(f.format(new Date(now)));
            return r;
        }
        /** Builds a row. */
        private LinearLayout row() {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
            LinearLayout left = new LinearLayout(a);
            left.setOrientation(LinearLayout.VERTICAL);
            TextView name = ui.text(17, ui.text); name.setSingleLine(); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            left.addView(name);
            left.addView(ui.text(13, ui.dim));
            r.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            TextView t = ui.text(26, ui.text); t.setFontFeatureSettings("tnum");
            r.addView(t);
            return r;
        }
    }
}
