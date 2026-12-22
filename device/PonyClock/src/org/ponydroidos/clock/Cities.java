// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Intent;
import android.icu.text.TimeZoneNames;
import android.icu.util.ULocale;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Picks a city for the world clock. The number keys spell its name the old way (2 = ABC, 3 = DEF...), no keyboard needed. */
public class Cities extends Activity {
    static final String EXTRA_ZONE = "zone";
    private static final String T9 = "22233344455566677778889999";

    /** A city with its time zone, and the digits that spell its name. */
    private static final class City { String zone, name, country, keys; }
    private final List<City> all = new ArrayList<>(), shown = new ArrayList<>();
    private String typed = "";
    private Ui ui;
    private TextView search;
    private ListView lv;
    private final Adapter adapter = new Adapter();

    /** Shows all cities; typing on the number keys narrows them down. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        setTitle(tr(R.string.add_city));
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        search = ui.text(16, ui.dim);
        search.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
        l.addView(search);
        lv = new ListView(this);
        lv.setSelector(ui.focus()); lv.setDivider(null); lv.setAdapter(adapter); lv.setDefaultFocusHighlightEnabled(false);
        lv.setOnItemClickListener((p, v, pos, id) -> pick(pos));
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        org.ponydroidos.look.KeyBar bar = ui.keyBar();
        ui.keys(bar, ui.key("CLR", tr(R.string.back)), ui.key("OK", tr(R.string.add)), ui.key("2-9", tr(R.string.spell)));
        l.addView(bar);
        setContentView(l);
        long now = System.currentTimeMillis();
        TimeZoneNames names = TimeZoneNames.getInstance(ULocale.getDefault());
        for (String z : android.icu.util.TimeZone.getAvailableIDs(android.icu.util.TimeZone.SystemTimeZoneType.CANONICAL_LOCATION, null, null)) {
            City c = new City();
            c.zone = z;
            c.name = names.getExemplarLocationName(z);
            if (c.name == null) c.name = z.substring(z.lastIndexOf('/') + 1).replace('_', ' ');
            String r = android.icu.util.TimeZone.getRegion(z);
            c.country = r == null || r.equals("001") ? "" : new Locale("", r).getDisplayCountry();
            c.keys = keys(c.name) + " " + keys(c.country);
            all.add(c);
        }
        all.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        filter();
        lv.requestFocus();
    }

    /** Each word as number keys, words split by blanks. */
    private static String keys(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(" ");
        for (char ch : n.toCharArray()) {
            if (ch >= 'a' && ch <= 'z') b.append(T9.charAt(ch - 'a'));
            else if (ch == ' ' || ch == '-' || ch == '\'' || ch == '.') b.append(' ');
        }
        return b.toString();
    }

    /** Shows the cities whose words begin with the typed digits. */
    private void filter() {
        shown.clear();
        for (City c : all) if (typed.isEmpty() || c.keys.contains(" " + typed)) shown.add(c);
        adapter.notifyDataSetChanged();
        lv.setSelection(0);
        search.setText(typed.isEmpty() ? tr(R.string.spell_hint) : tr(R.string.spelled, typed, shown.size()));
        search.setTextColor(typed.isEmpty() ? ui.dim : ui.accent);
    }

    /** Gives the city back to the clock. */
    private void pick(int pos) {
        if (pos < 0 || pos >= shown.size()) return;
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_ZONE, shown.get(pos).zone));
        finish();
    }

    /** Digits search, CLR takes one off. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (k >= KeyEvent.KEYCODE_2 && k <= KeyEvent.KEYCODE_9) {
            if (down && typed.length() < 12) { typed += (char) ('0' + k - KeyEvent.KEYCODE_0); filter(); }
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK && !typed.isEmpty()) {
            if (down) { typed = e.getRepeatCount() > 0 ? "" : typed.substring(0, typed.length() - 1); filter(); }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
            if (!down) pick(lv.getSelectedItemPosition() < 0 ? 0 : lv.getSelectedItemPosition());
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** The name of a city in the language of the phone. */
    static String name(String zone) {
        String n = TimeZoneNames.getInstance(ULocale.getDefault()).getExemplarLocationName(zone);
        return n != null ? n : zone.substring(zone.lastIndexOf('/') + 1).replace('_', ' ');
    }

    /** "+8 h, tomorrow" against the time here. */
    static String offset(TimeZone tz, long now) {
        TimeZone here = TimeZone.getDefault();
        int d = tz.getOffset(now) - here.getOffset(now);
        String o;
        if (d == 0) o = tr(R.string.same_time);
        else {
            int m = Math.abs(d) / 60000;
            o = (d > 0 ? "+" : "−") + (m % 60 == 0 ? tr(R.string.n_hours, m / 60) : tr(R.string.n_hours_minutes, m / 60, m % 60));
        }
        Calendar a = Calendar.getInstance(here), b = Calendar.getInstance(tz);
        a.setTimeInMillis(now); b.setTimeInMillis(now);
        int day = b.get(Calendar.YEAR) * 400 + b.get(Calendar.DAY_OF_YEAR) - (a.get(Calendar.YEAR) * 400 + a.get(Calendar.DAY_OF_YEAR));
        if (day > 0) o += ", " + tr(R.string.tomorrow);
        else if (day < 0) o += ", " + tr(R.string.yesterday);
        return o;
    }

    /** Turns the cities into rows. */
    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }
        /** Fills a row: name, country and difference in time. */
        @Override public View getView(int p, View v, ViewGroup parent) {
            LinearLayout r;
            if (v instanceof LinearLayout) r = (LinearLayout) v;
            else {
                r = new LinearLayout(Cities.this);
                r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(ui.dp(16), ui.dp(7), ui.dp(16), ui.dp(7));
                TextView n = ui.text(16, ui.text); n.setSingleLine(); r.addView(n);
                TextView s = ui.text(13, ui.dim); s.setSingleLine(); r.addView(s);
            }
            City c = shown.get(p);
            ((TextView) r.getChildAt(0)).setText(c.name);
            String off = offset(TimeZone.getTimeZone(c.zone), System.currentTimeMillis());
            ((TextView) r.getChildAt(1)).setText(c.country.isEmpty() ? off : c.country + "  ·  " + off);
            return r;
        }
    }
}
