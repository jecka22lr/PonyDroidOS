// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Events from a day on, grouped by day. Reaching the end loads the next weeks. Left and right jump a day. */
public class AgendaActivity extends Activity {
    private static final int SPAN = 60, MAX = 730;
    private Rows rows;
    private ListView list;
    private TextView empty;
    private LocalDate from;
    private int to;                 // last Julian day loaded
    private boolean loading, resumed, stale;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ContentObserver watch = new ContentObserver(main) {
        /** Something in the calendar changed: read again, at once or when we are back on the screen. */
        @Override public void onChange(boolean self) { if (resumed) reloadKeep(); else stale = true; }
    };

    /** Shows what is coming, from a given day on. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(tr(R.string.agenda));
        from = LocalDate.ofEpochDay(getIntent().getLongExtra("day", LocalDate.now().toEpochDay()));
        rows = new Rows(this); list = Rows.list(this, rows);
        empty = new TextView(this); empty.setGravity(Gravity.CENTER); empty.setTextSize(16); empty.setTextColor(Cal.secondary(this));
        empty.setPadding(Cal.dp(this, 24), 0, Cal.dp(this, 24), 0);
        FrameLayout f = new FrameLayout(this); f.addView(list); f.addView(empty); list.setEmptyView(empty);
        android.widget.LinearLayout root = new android.widget.LinearLayout(this); root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.addView(f, new android.widget.LinearLayout.LayoutParams(-1, 0, 1));
        Cal.keys(root, "✱", tr(R.string.k_menu), "OK", tr(R.string.k_open), "0", tr(R.string.k_new));
        setContentView(root);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            /** Not needed. */
            @Override public void onScrollStateChanged(AbsListView v, int s) {}
            /** Reads the next weeks when the end comes near. */
            @Override public void onScroll(AbsListView v, int first, int count, int total) { if (total > 0 && first + count >= total - 2) more(); }
        });
        load(true, -1);
        getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI, true, watch);
    }
    /** Back on the screen: read again if something changed. */
    @Override protected void onResume() { super.onResume(); resumed = true; if (stale) { stale = false; reloadKeep(); } }
    /** Off the screen. */
    @Override protected void onPause() { super.onPause(); resumed = false; }
    /** Stops watching. */
    @Override protected void onDestroy() { super.onDestroy(); getContentResolver().unregisterContentObserver(watch); worker.shutdownNow(); }

    /** Reads everything again and keeps the highlight where it was. */
    private void reloadKeep() { load(true, list.getSelectedItemPosition()); }

    /** fresh: start over from the first day (keeping the row at keep), else add the next weeks. */
    private void load(boolean fresh, int keep) {
        if (loading && !fresh) return;
        loading = true;
        final int a = fresh ? Cal.julian(from) : to + 1, z = fresh ? Math.max(to, a + SPAN - 1) : a + SPAN - 1;
        worker.execute(() -> {
            ArrayList<Cal.Inst> l = Cal.load(this, a, z);
            ArrayList<Object> out = new ArrayList<>();
            int day = -1;
            // An event shows on its first day in range (and on later days only if it spans them, once per day).
            java.util.TreeMap<Integer, ArrayList<Cal.Inst>> days = new java.util.TreeMap<>();
            for (Cal.Inst i : l) for (int d = Math.max(a, i.startDay); d <= Math.min(z, i.endDay); d++) days.computeIfAbsent(d, x -> new ArrayList<>()).add(i);
            for (java.util.Map.Entry<Integer, ArrayList<Cal.Inst>> en : days.entrySet()) {
                if (en.getKey() != day) { day = en.getKey(); out.add(Cal.date(day)); }
                out.addAll(en.getValue());
            }
            main.post(() -> {
                if (isDestroyed()) return;
                loading = false; to = z;
                if (fresh) rows.items.clear();
                rows.items.addAll(out); rows.notifyDataSetChanged();
                empty.setText(tr(R.string.agenda_empty));
                if (fresh) {
                    int p = keep >= 0 && keep < rows.items.size() ? keep : firstEvent(0);
                    if (p >= 0) { list.requestFocus(); list.setSelection(p); }
                }
                if (fresh && rows.items.isEmpty() && to - Cal.julian(from) < MAX) more();
            });
        });
    }
    /** Reads the next weeks, up to a limit. */
    private void more() { if (!loading && to - Cal.julian(from) < MAX) load(false, -1); }

    /** The first appointment from this row on, or -1. */
    private int firstEvent(int start) {
        for (int i = Math.max(0, start); i < rows.items.size(); i++) if (rows.items.get(i) instanceof Cal.Inst) return i;
        return -1;
    }

    /** Next or previous day's first event. */
    private void jump(int dir) {
        int p = list.getSelectedItemPosition(); if (p < 0) p = 0;
        int i = p;
        if (dir > 0) { do i++; while (i < rows.items.size() && !(rows.items.get(i) instanceof LocalDate)); }
        else {
            while (i > 0 && !(rows.items.get(i) instanceof LocalDate)) i--;       // this day's header
            i--; while (i > 0 && !(rows.items.get(i) instanceof LocalDate)) i--;  // the one before
        }
        int e = firstEvent(Math.max(0, i));
        if (e >= 0) list.setSelection(e);
    }

    /** Left and right go a day back and on, star opens the menu, hash makes an appointment. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ours = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_STAR || k == KeyEvent.KEYCODE_POUND || k == KeyEvent.KEYCODE_0;
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: jump(-1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: jump(1); break;
            case KeyEvent.KEYCODE_POUND: if (e.getRepeatCount() == 0) { from = LocalDate.now(); to = 0; load(true, -1); } break;
            case KeyEvent.KEYCODE_0: if (e.getRepeatCount() == 0) newEvent(); break;
            case KeyEvent.KEYCODE_STAR: if (e.getRepeatCount() == 0) menu(); break;
        }
        return true;
    }
    /** A new appointment on the day of the highlighted row. */
    private void newEvent() {
        Object o = list.getSelectedItem();
        long day = o instanceof Cal.Inst ? Cal.date(((Cal.Inst) o).startDay).toEpochDay() : from.toEpochDay();
        startActivity(new Intent(this, EditActivity.class).putExtra("day", Math.max(day, LocalDate.now().toEpochDay())));
    }
    /** The star menu. */
    private void menu() {
        Cal.menu(this, tr(R.string.agenda), new String[]{tr(R.string.new_event), tr(R.string.month), tr(R.string.import_ics), tr(R.string.settings), tr(R.string.keys)}, i -> {
            switch (i) {
                case 0: newEvent(); break;
                case 1: Object o = list.getSelectedItem();
                    Intent m = new Intent(this, Main.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    if (o instanceof Cal.Inst) m.setData(android.net.Uri.parse("content://com.android.calendar/time/" + ((Cal.Inst) o).begin));
                    startActivity(m); finish(); break;
                case 2: Main.pickIcs(this); break;
                case 3: startActivity(new Intent(this, SettingsActivity.class)); break;
                case 4: new AlertDialog.Builder(this).setTitle(tr(R.string.keys)).setMessage(tr(R.string.keys_agenda)).setPositiveButton(android.R.string.ok, null).show(); break;
            }
        });
    }
    /** The calendar file that was picked. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == Main.PICK_ICS && res == RESULT_OK && data != null && data.getData() != null)
            startActivity(new Intent(this, ImportActivity.class).setData(data.getData()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }
}
