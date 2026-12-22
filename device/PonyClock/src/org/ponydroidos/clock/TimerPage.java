// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.ponydroidos.clock.engine.Timers;

import java.util.ArrayList;
import java.util.List;

/** Timers. The big number shows the timer picked in the list below, or the one being typed on the "New timer" line. */
final class TimerPage extends Page {
    private final List<Timers.Timer> list = new ArrayList<>();
    private String entry = "";   // up to six digits, filled from the right like a microwave: 130 = 1 min 30 s
    private TextView big, sub;
    private ListView lv;
    private final Adapter adapter = new Adapter();

    /** The page with the timers. */
    TimerPage(Clock a) { super(a); }

    /** Builds the page. */
    @Override View build() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        big = ui.text(52, ui.text);
        big.setGravity(Gravity.CENTER); big.setSingleLine(); big.setPadding(0, ui.dp(8), 0, 0);
        big.setFontFeatureSettings("tnum");
        l.addView(big, new LinearLayout.LayoutParams(-1, -2));
        sub = ui.text(14, ui.dim);
        sub.setGravity(Gravity.CENTER); sub.setSingleLine(); sub.setPadding(0, 0, 0, ui.dp(8));
        l.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        lv = new ListView(a);
        lv.setSelector(ui.focus()); lv.setDrawSelectorOnTop(false); lv.setDivider(null); lv.setAdapter(adapter);
        lv.setDefaultFocusHighlightEnabled(false);
        lv.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { show(); keys(); }
            @Override public void onNothingSelected(AdapterView<?> p) { show(); keys(); }
        });
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        return l;
    }
    /** Puts the d-pad in the list. */
    @Override void focus() { lv.requestFocus(); }

    /** Reads the timers again and stays on the same one. */
    @Override void reload() {
        Timers.Timer keep = selected();
        boolean onNew = keep == null && lv.getSelectedItemPosition() == list.size();
        list.clear();
        list.addAll(Timers.all());
        adapter.notifyDataSetChanged();
        if (keep != null) select(keep.id);
        else if (onNew || list.isEmpty()) lv.setSelection(list.size());
        show();
    }
    /** Begins at the first timer, or at the row for a new one. */
    @Override void shown() { if (lv.getSelectedItemPosition() < 0) lv.setSelection(list.isEmpty() ? 0 : list.size()); }

    /** Begins a new timer. */
    void newTimer() { entry = ""; lv.setSelection(list.size()); show(); keys(); }
    /** Goes to a timer. */
    private void select(int id) { for (int i = 0; i < list.size(); i++) if (list.get(i).id == id) { lv.setSelection(i); return; } }
    /** The highlighted timer, or null on the row for a new one. */
    private Timers.Timer selected() {
        int p = lv == null ? -1 : lv.getSelectedItemPosition();
        return p >= 0 && p < list.size() ? list.get(p) : null;
    }

    /** The typed digits as a time; the last two are the seconds. */
    private long entryMs() {
        String e = ("000000" + entry).substring(entry.length());
        int h = Integer.parseInt(e.substring(0, 2)), m = Integer.parseInt(e.substring(2, 4)), s = Integer.parseInt(e.substring(4));
        return (h * 3600L + m * 60L + s) * 1000L;
    }
    /** The typed digits as text. */
    private String entryText() {
        String e = ("000000" + entry).substring(entry.length());
        return e.substring(0, 2) + "h " + e.substring(2, 4) + "m " + e.substring(4) + "s";
    }

    /** Shows the highlighted timer big, or what is being typed. */
    private void show() {
        Timers.Timer t = selected();
        if (t == null) {
            big.setText(entryText());
            big.setTextColor(entry.isEmpty() ? ui.dim : ui.accent);
            sub.setText(tr(R.string.type_timer));
        } else {
            big.setText(Timers.format(t.left()));
            big.setTextColor(t.state == Timers.EXPIRED ? ui.accent : t.state == Timers.RUNNING ? ui.text : ui.dim);
            String st = t.state == Timers.RUNNING ? tr(R.string.running) : t.state == Timers.PAUSED ? tr(R.string.paused)
                    : t.state == Timers.EXPIRED ? tr(R.string.times_up) : tr(R.string.ready);
            sub.setText((t.label.isEmpty() ? "" : t.label + "  ·  ") + st + "  ·  " + Timers.format(t.length));
        }
    }

    /** Lets the timers run on the screen. */
    @Override long tick() {
        show();
        for (int i = 0; i < lv.getChildCount(); i++) {
            int p = lv.getFirstVisiblePosition() + i;
            if (p < list.size() && lv.getChildAt(i) instanceof LinearLayout) adapter.bind((LinearLayout) lv.getChildAt(i), list.get(p));
        }
        Timers.Timer t = selected();
        return t != null && t.state == Timers.RUNNING ? 250 : 1000;
    }

    /** Digits type a new timer; OK starts or pauses. */
    @Override boolean key(int code) {
        Timers.Timer t = selected();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER;
        if (digit(code)) {
            if (t != null) { entry = ""; lv.setSelection(list.size()); }
            if (entry.length() < 6 && !(entry.isEmpty() && code == KeyEvent.KEYCODE_0)) entry += (char) ('0' + code - KeyEvent.KEYCODE_0);
            show(); keys();
            return true;
        }
        if (t == null) {
            if (ok) {
                long ms = entryMs();
                if (ms < 1000) return true;
                Timers.Timer n = Timers.add(a, ms, "");
                Timers.start(a, n.id);
                entry = "";
                reload(); select(n.id); show(); keys();
                return true;
            }
            if (code == KeyEvent.KEYCODE_BACK && !entry.isEmpty()) { entry = entry.substring(0, entry.length() - 1); show(); keys(); return true; }
            if (code == KeyEvent.KEYCODE_POUND) { entry = ""; show(); keys(); return true; }
            return false;
        }
        if (ok) { Timers.toggle(a, t.id); reload(); keys(); return true; }
        if (code == KeyEvent.KEYCODE_POUND) {
            if (t.state == Timers.RESET) delete(t); else Timers.reset(a, t.id);
            reload(); keys();
            return true;
        }
        return false;
    }
    /** Holding CLR throws away what was typed. */
    @Override boolean hold(int code) {
        if (code == KeyEvent.KEYCODE_BACK && selected() == null && !entry.isEmpty()) { entry = ""; show(); keys(); return true; }
        return false;
    }

    /** Deletes a timer. */
    private void delete(Timers.Timer t) {
        Timers.delete(a, t.id);
        reload();
    }

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        Timers.Timer t = selected();
        if (t == null) {
            ui.keys(a.keyBar, ui.key("✱", tr(R.string.menu)), entry.isEmpty() ? ui.key("0-9", tr(R.string.type_time_short)) : ui.key("OK", tr(R.string.start)),
                    entry.isEmpty() ? null : ui.key("CLR", tr(R.string.delete_digit)));
            return;
        }
        int mid = t.state == Timers.RUNNING ? R.string.pause : t.state == Timers.EXPIRED ? R.string.stop : t.state == Timers.PAUSED ? R.string.resume : R.string.start;
        ui.keys(a.keyBar, ui.key("✱", tr(R.string.menu)), ui.key("OK", tr(mid)), ui.key("#", tr(t.state == Timers.RESET ? R.string.delete : R.string.reset)));
    }

    /** The star menu. */
    @Override void menu(List<String> names, List<Runnable> acts) {
        names.add(tr(R.string.new_timer)); acts.add(this::newTimer);
        Timers.Timer t = selected();
        if (t == null) return;
        if (t.state != Timers.RESET) { names.add(tr(R.string.plus_minute)); acts.add(() -> { Timers.addMinute(a, t.id); reload(); }); }
        names.add(tr(R.string.label)); acts.add(() -> label(t));
        names.add(tr(R.string.delete_timer)); acts.add(() -> delete(t));
    }

    /** Asks for a name. */
    private void label(Timers.Timer t) {
        EditText e = new EditText(a);
        e.setSingleLine(); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(t.label); e.setSelection(e.length());
        LinearLayout box = new LinearLayout(a);
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(a).setTitle(tr(R.string.label)).setView(box)
                .setPositiveButton(android.R.string.ok, (x, w) -> { Timers.setLabel(a, t.id, e.getText().toString().trim()); reload(); })
                .setNegativeButton(android.R.string.cancel, null).create();
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }

    /** The text with all keys. */
    @Override String help() { return tr(R.string.help_timer); }

    /** Turns the timers into rows, with one for a new timer below them. */
    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return list.size() + 1; }
        @Override public Object getItem(int p) { return p < list.size() ? list.get(p) : null; }
        @Override public long getItemId(int p) { return p < list.size() ? list.get(p).id : -1; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int p) { return p < list.size() ? 0 : 1; }
        /** Fills a row. */
        @Override public View getView(int p, View v, ViewGroup parent) {
            if (p == list.size()) {
                TextView t = v instanceof TextView ? (TextView) v : ui.text(16, ui.text);
                t.setText("+  " + tr(R.string.new_timer));
                t.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
                return t;
            }
            LinearLayout r = v instanceof LinearLayout ? (LinearLayout) v : row();
            bind(r, list.get(p));
            return r;
        }
        /** Builds a row. */
        private LinearLayout row() {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
            TextView time = ui.text(22, ui.text); time.setFontFeatureSettings("tnum");
            r.addView(time, new LinearLayout.LayoutParams(-2, -2));
            TextView info = ui.text(14, ui.dim); info.setSingleLine(); info.setEllipsize(android.text.TextUtils.TruncateAt.END);
            info.setGravity(Gravity.END);
            r.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            return r;
        }
        /** Puts a timer in a row. */
        void bind(LinearLayout r, Timers.Timer t) {
            TextView time = (TextView) r.getChildAt(0), info = (TextView) r.getChildAt(1);
            time.setText(Timers.format(t.left()));
            time.setTextColor(t.state == Timers.EXPIRED ? ui.accent : t.state == Timers.RUNNING ? ui.text : ui.dim);
            String st = t.state == Timers.RUNNING ? "▶" : t.state == Timers.PAUSED ? "❚❚" : t.state == Timers.EXPIRED ? tr(R.string.times_up) : "";
            info.setText((t.label.isEmpty() ? Timers.format(t.length) : t.label) + (st.isEmpty() ? "" : "  " + st));
        }
    }
}
