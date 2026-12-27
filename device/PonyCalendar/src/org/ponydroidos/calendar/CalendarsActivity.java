// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Set;

/** Which calendars show (kept in this app, other apps' settings are left alone), and phone calendars: new, rename, delete. */
public class CalendarsActivity extends Activity {
    private ListView list;
    private ArrayList<Cal.CalInfo> cals = new ArrayList<>();
    private ArrayAdapter<Cal.CalInfo> ad;

    /** Shows the calendars with a tick for those that are on. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(tr(R.string.calendars));
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        list = new ListView(this); list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE); list.setSelector(Cal.focusBg(this));
        ad = new ArrayAdapter<Cal.CalInfo>(this, android.R.layout.simple_list_item_multiple_choice, cals) {
            /** Fills a row, with the colour of the calendar in front. */
            @Override public View getView(int p, View v, ViewGroup g) {
                CheckedTextView t = (CheckedTextView) super.getView(p, v, g); t.setTextSize(17.5f); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                Cal.CalInfo c = getItem(p);
                GradientDrawable d = new GradientDrawable(); d.setShape(GradientDrawable.OVAL); d.setColor(c.color); d.setSize(Cal.dp(getContext(), 14), Cal.dp(getContext(), 14));
                t.setCompoundDrawablesRelativeWithIntrinsicBounds(d, null, null, null);
                t.setCompoundDrawablePadding(Cal.dp(getContext(), 12));
                String acc = c.local() ? tr(R.string.on_phone) : c.account;
                t.setText(c.name + (acc == null || acc.equals(c.name) ? "" : "\n" + acc) + (c.id == Cal.prefs(getContext()).getLong("default_cal", -1) ? "  ★" : ""));
                return t;
            }
        };
        list.setAdapter(ad);
        list.setOnItemClickListener((p, v, i, id) -> {
            Set<String> h = Cal.hidden(this); String k = String.valueOf(cals.get(i).id);
            if (list.isItemChecked(i)) h.remove(k); else h.add(k);
            Cal.prefs(this).edit().putStringSet("hidden", h).apply();
        });
        TextView empty = new TextView(this); empty.setText(tr(R.string.no_calendars)); empty.setGravity(Gravity.CENTER); empty.setTextColor(Cal.secondary(this));
        empty.setPadding(Cal.dp(this, 24), 0, Cal.dp(this, 24), 0);
        FrameLayout f = new FrameLayout(this); f.addView(list); f.addView(empty); list.setEmptyView(empty);
        root.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        Cal.keys(root, "✱", tr(R.string.k_more), "OK", tr(R.string.k_show));
        setContentView(root);
    }

    /** Reads them again each time. */
    @Override protected void onResume() { super.onResume(); load(); }

    /** Reads the calendars. */
    private void load() {
        cals.clear(); cals.addAll(Cal.calendars(this, false)); ad.notifyDataSetChanged();
        for (int i = 0; i < cals.size(); i++) list.setItemChecked(i, cals.get(i).shown);
    }

    /** The star key. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_STAR) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) menu();
        return true;
    }

    /** The star menu: make, rename or delete a calendar. */
    private void menu() {
        int p = list.getSelectedItemPosition();
        Cal.CalInfo c = p >= 0 && p < cals.size() ? cals.get(p) : null;
        ArrayList<String> n = new ArrayList<>(); ArrayList<Runnable> r = new ArrayList<>();
        n.add(tr(R.string.new_phone_calendar)); r.add(() -> name(tr(R.string.new_phone_calendar), "", s -> { Cal.addLocal(this, s, Cal.accent(this)); load(); }));
        if (c != null && c.writable()) { n.add(tr(R.string.use_for_new)); r.add(() -> { Cal.prefs(this).edit().putLong("default_cal", c.id).apply(); ad.notifyDataSetChanged(); }); }
        if (c != null && c.local()) {
            n.add(tr(R.string.rename)); r.add(() -> name(tr(R.string.rename), c.name, s -> { Cal.renameLocal(this, c, s); load(); }));
            n.add(tr(R.string.delete)); r.add(() -> Cal.confirm(this, tr(R.string.delete_cal_q, c.name), tr(R.string.delete_cal_msg, Cal.eventCount(this, c.id)), tr(R.string.delete),
                    () -> { Cal.deleteLocal(this, c); load(); }));
        }
        Cal.menu(this, c == null ? tr(R.string.calendars) : c.name, n.toArray(new String[0]), i -> r.get(i).run());
    }

    /** Asks for a name. */
    private void name(String title, String cur, java.util.function.Consumer<String> done) {
        EditText t = new EditText(this); t.setText(cur); t.setSingleLine(); t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        t.setHint(tr(R.string.name)); t.setSelection(cur.length());
        FrameLayout f = new FrameLayout(this); f.setPadding(Cal.dp(this, 20), Cal.dp(this, 8), Cal.dp(this, 20), 0); f.addView(t);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(f).setPositiveButton(android.R.string.ok, (x, i) -> {
            String s = t.getText().toString().trim(); if (!s.isEmpty()) done.accept(s);
        }).setNegativeButton(android.R.string.cancel, null).show();
        t.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        t.setOnEditorActionListener((v, a, e) -> { d.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; });
        t.setOnKeyListener((v, k, e) -> {   // OK in the name field saves it
            if (k != KeyEvent.KEYCODE_DPAD_CENTER) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            return true;
        });
        t.requestFocus();
    }
}
