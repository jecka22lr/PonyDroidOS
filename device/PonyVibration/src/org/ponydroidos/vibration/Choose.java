// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.vibration;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.os.Bundle;
import android.os.PonyVibes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Picks a pattern for another app: Contacts, for one person's calls. */
public class Choose extends Page {
    private List<Pattern> list = new ArrayList<>(); private String now = ""; private boolean placed; private final Rows rows = new Rows();

    /** Lets another app, like Contacts, ask for a vibration. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); String s = getIntent().getStringExtra("pattern"), t = getIntent().getStringExtra("title"); now = PonyVibes.parse(s, false) == null ? "" : s;
        title.setText(tr(R.string.app_name)); if (t != null) { sub.setText(t); sub.setVisibility(View.VISIBLE); }
    }
    /** Reads the list; the first time it goes to the one that is in use. */
    @Override protected void onResume() {
        super.onResume(); list = Pattern.all(this); rows.notifyDataSetChanged();
        if (!placed) { placed = true; for (int i = 0; i < list.size(); i++) if (list.get(i).parts.equals(now)) { lv.setSelection(i + 1); break; } } lv.requestFocus(); ui(this::keys);
    }
    /** Off the screen: the motor stops. */
    @Override protected void onPause() { super.onPause(); getSystemService(Vibrator.class).cancel(); }

    /** Turns the vibrations into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return 1 + list.size(); }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. */
        @Override public View getView(int i, View o, ViewGroup g) {
            LinearLayout l = (LinearLayout) o; if (l == null) { l = new LinearLayout(Choose.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(14), dp(6), dp(14), dp(6)); l.setMinimumHeight(dp(50)); TextView t = new TextView(Choose.this); t.setTextSize(17.5f); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END); l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(new Strip(Choose.this), new LinearLayout.LayoutParams(dp(84), dp(26))); }
            TextView t = (TextView) l.getChildAt(0); Strip s = (Strip) l.getChildAt(1); String x = parts(i); t.setTextColor(k.text); t.setText((x.equals(now) ? "✓ " : "") + (i == 0 ? tr(R.string.usual) : list.get(i - 1).name));
            s.setVisibility(i == 0 ? View.GONE : View.VISIBLE); if (i > 0) s.set(x, k.text, k.dim); return l;
        }
    }
    /** The vibration on a row, "" for the usual one. */
    private String parts(int i) { return i > 0 && i <= list.size() ? list.get(i - 1).parts : ""; }
    /** Says at the bottom what the keys do. */
    @Override void keys() { bar.set("✱", tr(R.string.new_short), "OK", tr(R.string.use), lv.getSelectedItemPosition() > 0 ? "#" : null, tr(R.string.play)); }
    /** OK gives this one to the asking app. */
    @Override void open(int i) { setResult(RESULT_OK, new Intent().putExtra("pattern", parts(i))); finish(); }
    /** Hash plays it. */
    @Override void hash() { Vibrator v = getSystemService(Vibrator.class); v.cancel(); VibrationEffect e = PonyVibes.parse(parts(lv.getSelectedItemPosition()), false); if (e != null) v.vibrate(e); }
    /** Star makes a new one. */
    @Override void menu() { go(new Intent(this, Make.class)); }
}
