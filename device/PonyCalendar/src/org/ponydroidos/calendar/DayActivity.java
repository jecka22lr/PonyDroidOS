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
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One day's events. Left and right go to the day before and after. */
public class DayActivity extends Activity {
    private Rows rows;
    private ListView list;
    private TextView empty;
    private LocalDate day;
    private int turn;
    private boolean resumed, stale;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ContentObserver watch = new ContentObserver(main) {
        /** Something in the calendar changed: read again, at once or when we are back on the screen. */
        @Override public void onChange(boolean self) { if (resumed) load(); else stale = true; }
    };

    /** Shows one day. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        day = LocalDate.ofEpochDay(getIntent().getLongExtra("day", LocalDate.now().toEpochDay()));
        rows = new Rows(this); list = Rows.list(this, rows);
        empty = new TextView(this); empty.setGravity(Gravity.CENTER); empty.setTextSize(16); empty.setTextColor(Cal.secondary(this));
        empty.setPadding(Cal.dp(this, 24), 0, Cal.dp(this, 24), 0);
        FrameLayout f = new FrameLayout(this); f.addView(list); f.addView(empty); list.setEmptyView(empty);
        android.widget.LinearLayout root = new android.widget.LinearLayout(this); root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.addView(f, new android.widget.LinearLayout.LayoutParams(-1, 0, 1));
        Cal.keys(root, "✱", tr(R.string.k_menu), "OK", tr(R.string.k_open), "0", tr(R.string.k_new));
        setContentView(root);
        load();
        getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI, true, watch);
    }
    /** Back on the screen: read again if something changed. */
    @Override protected void onResume() { super.onResume(); resumed = true; if (stale) { stale = false; load(); } }
    /** Off the screen. */
    @Override protected void onPause() { super.onPause(); resumed = false; }
    /** Stops watching. */
    @Override protected void onDestroy() { super.onDestroy(); getContentResolver().unregisterContentObserver(watch); worker.shutdownNow(); }

    /** Reads the day away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        String t = Cal.dayTitle(this, day);
        setTitle(day.equals(LocalDate.now()) ? tr(R.string.today_is, t) : t);
        final int j = Cal.julian(day), n = ++turn;
        final int keep = list.getSelectedItemPosition();
        worker.execute(() -> {
            ArrayList<Cal.Inst> l = Cal.load(this, j, j);
            main.post(() -> {
                if (n != turn || isDestroyed()) return;
                rows.forDay = j; rows.items.clear(); rows.items.addAll(l); rows.notifyDataSetChanged();
                empty.setText(tr(R.string.no_events_hint));
                if (!l.isEmpty()) { list.requestFocus(); list.setSelection(keep >= 0 && keep < l.size() ? keep : 0); }
            });
        });
    }

    /** Goes to another day. */
    private void go(LocalDate d) { day = d; list.setSelection(0); load(); }

    /** Left and right go a day back and on, star opens the menu, hash makes an appointment. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ours = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_STAR || k == KeyEvent.KEYCODE_POUND || k == KeyEvent.KEYCODE_0;
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: go(day.minusDays(1)); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: go(day.plusDays(1)); break;
            case KeyEvent.KEYCODE_POUND: go(LocalDate.now()); break;
            case KeyEvent.KEYCODE_0: if (e.getRepeatCount() == 0) newEvent(); break;
            case KeyEvent.KEYCODE_STAR: if (e.getRepeatCount() == 0) menu(); break;
        }
        return true;
    }
    /** A new appointment on this day. */
    private void newEvent() { startActivity(new Intent(this, EditActivity.class).putExtra("day", day.toEpochDay())); }
    /** The star menu. */
    private void menu() {
        Cal.menu(this, Cal.dayTitle(this, day), new String[]{tr(R.string.new_event), tr(R.string.agenda), tr(R.string.keys)}, i -> {
            if (i == 0) newEvent();
            else if (i == 1) startActivity(new Intent(this, AgendaActivity.class).putExtra("day", day.toEpochDay()));
            else new AlertDialog.Builder(this).setTitle(tr(R.string.keys)).setMessage(tr(R.string.keys_day)).setPositiveButton(android.R.string.ok, null).show();
        });
    }
}
