// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.clock.engine.Alarm;
import org.ponydroidos.clock.engine.Prefs;

import java.util.ArrayList;
import java.util.List;

/** The clock: four pages under one title. Left and right turn the page, holding 1 to 4 jumps to one, * opens the menu. */
public class Clock extends Activity {
    public static final String EXTRA_TAB = "tab", EXTRA_ALARM_ID = "alarm_id", ACTION_CHANGED = "org.ponydroidos.clock.CHANGED";
    public static final int TAB_ALARMS = 0, TAB_TIMER = 1, TAB_STOPWATCH = 2, TAB_WORLD = 3;
    /** Opens the timer tab with this many seconds typed in (SET_TIMER without a length). */
    static final String EXTRA_NEW_TIMER = "new_timer", EXTRA_NEW_ALARM = "new_alarm";

    Ui ui;
    private Page[] pages;
    private TextView title, count;
    private String[] names;
    private FrameLayout body;
    org.ponydroidos.look.KeyBar keyBar;
    private int tab = -1;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (tab < 0) return;
            long wait = pages[tab].tick();
            if (wait >= 1000) wait = 1000 - System.currentTimeMillis() % 1000 + 5;
            main.postDelayed(this, wait);
        }
    };
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        /** A timer, city or the time itself changed. */
        @Override public void onReceive(Context c, Intent i) { reloadAll(); }
    };
    private final ContentObserver alarms = new ContentObserver(main) {
        /** An alarm changed. */
        @Override public void onChange(boolean self) { pages[TAB_ALARMS].reload(); if (tab == TAB_ALARMS) pages[tab].keys(); }
    };

    /** Builds the four pages. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Prefs.init(this);
        ui = new Ui(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        names = new String[]{tr(R.string.tab_alarms), tr(R.string.tab_timer), tr(R.string.tab_stopwatch), tr(R.string.tab_world)};
        title = ui.text(19, ui.look.barText); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); title.setSingleLine(); ui.look.sign(title);
        count = ui.text(13, ui.look.barText); count.setAlpha(.75f);
        bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(ui.dp(11), ui.dp(3), ui.dp(11), ui.dp(4)); bar.setMinimumHeight(ui.dp(34));
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1)); bar.addView(count);
        bar.setBackground(ui.look.titleBar());
        l.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        body = new FrameLayout(this);
        l.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        keyBar = ui.keyBar();
        l.addView(keyBar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(l);
        pages = new Page[]{new AlarmsPage(this), new TimerPage(this), new StopwatchPage(this), new WorldPage(this)};
        for (Page p : pages) { p.root = p.build(); p.root.setVisibility(View.GONE); body.addView(p.root, new FrameLayout.LayoutParams(-1, -1)); }
        open(getIntent(), true);
    }

    /** Opened again while running, for another page. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); open(i, false); }

    /** Goes to the page and thing that were asked for. */
    private void open(Intent i, boolean first) {
        int t = i.getIntExtra(EXTRA_TAB, -1);
        long alarm = i.getLongExtra(EXTRA_ALARM_ID, Alarm.INVALID_ID);
        if (alarm != Alarm.INVALID_ID) t = TAB_ALARMS;
        if (t < 0) t = first ? Prefs.sp().getInt(Prefs.TAB, TAB_ALARMS) : tab;
        show(Math.max(0, Math.min(3, t)));
        if (alarm != Alarm.INVALID_ID) ((AlarmsPage) pages[TAB_ALARMS]).select(alarm);
        if (i.getBooleanExtra(EXTRA_NEW_TIMER, false)) ((TimerPage) pages[TAB_TIMER]).newTimer();
        if (i.getBooleanExtra(EXTRA_NEW_ALARM, false)) ((AlarmsPage) pages[TAB_ALARMS]).edit(null, null);
        i.removeExtra(EXTRA_NEW_TIMER); i.removeExtra(EXTRA_NEW_ALARM); i.removeExtra(EXTRA_ALARM_ID);
    }

    /** Shows a page. */
    void show(int t) {
        if (t == tab) { pages[t].focus(); return; }
        if (tab >= 0) pages[tab].root.setVisibility(View.GONE);
        tab = t;
        title.setText(names[t]); count.setText("\u25c0 " + (t + 1) + "/" + names.length + " \u25b6");
        Page p = pages[t];
        p.root.setVisibility(View.VISIBLE);
        p.reload(); p.shown(); p.focus(); p.keys();
        Prefs.sp().edit().putInt(Prefs.TAB, t).apply();
        main.removeCallbacks(ticker); main.post(ticker);
    }

    /** Shows the time again right away, for a page that needs it more often now. */
    void retick() { main.removeCallbacks(ticker); main.post(ticker); }

    /** Reads everything again. */
    void reloadAll() { for (Page p : pages) p.reload(); if (tab >= 0) pages[tab].keys(); }

    /** On the screen: listen for changes and let the time run. */
    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(ACTION_CHANGED);
        f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED); f.addAction(Intent.ACTION_DATE_CHANGED);
        registerReceiver(changes, f);
        getContentResolver().registerContentObserver(Alarm.CONTENT_URI, true, alarms);
        reloadAll();
        main.removeCallbacks(ticker); main.post(ticker);
    }
    /** Off the screen: stop both, so nothing runs that nobody sees. */
    @Override protected void onStop() {
        super.onStop();
        unregisterReceiver(changes);
        getContentResolver().unregisterContentObserver(alarms);
        main.removeCallbacks(ticker);
    }
    /** The city that was picked. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == WorldPage.PICK && res == RESULT_OK && data != null) ((WorldPage) pages[TAB_WORLD]).added(data.getStringExtra(Cities.EXTRA_ZONE));
    }

    // ---- keys

    private boolean held;
    /** All keys come by here first and then go to the page. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean ours = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_STAR || k == KeyEvent.KEYCODE_POUND
                || k == KeyEvent.KEYCODE_BACK || Page.digit(k);
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down) show((tab + (k == KeyEvent.KEYCODE_DPAD_LEFT ? 3 : 1)) % 4);
            return true;
        }
        if (!ours) return super.dispatchKeyEvent(e);
        if (down) {
            if (e.getRepeatCount() == 0) held = false;
            else if (e.getRepeatCount() == 1 && !held) {
                held = true;
                if (k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_4) show(k - KeyEvent.KEYCODE_1);
                else if (!pages[tab].hold(k)) held = false;
            }
            return true;
        }
        if (e.isCanceled()) return true;
        if (held) { held = false; return true; }
        if (k == KeyEvent.KEYCODE_STAR) { menu(); return true; }
        if (pages[tab].key(k)) return true;
        if (k == KeyEvent.KEYCODE_BACK) finish();
        return true;
    }

    /** The star menu: what the page has, then what is always there. */
    void menu() {
        List<String> names = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        pages[tab].menu(names, acts);
        names.add(tr(R.string.settings)); acts.add(() -> startActivity(new Intent(this, Settings.class)));
        names.add(tr(R.string.keys)); acts.add(() -> new AlertDialog.Builder(this).setTitle(tr(R.string.keys))
                .setMessage(pages[tab].help() + "\n\n" + tr(R.string.help_all)).setPositiveButton(android.R.string.ok, null).show());
        new AlertDialog.Builder(this).setItems(names.toArray(new String[0]), (d, w) -> acts.get(w).run()).show();
    }
}
