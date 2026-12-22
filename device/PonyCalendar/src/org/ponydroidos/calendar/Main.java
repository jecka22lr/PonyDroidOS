// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The month: d-pad moves the day, OK opens it, # is today, * the menu. The picked day's events are listed under the grid. */
public class Main extends Activity {
    static final int PICK_ICS = 1;
    private MonthView grid;
    private LinearLayout preview;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SparseArray<ArrayList<Cal.Inst>> byDay = new SparseArray<>();
    private int loadedFrom = -1, turn;
    private boolean resumed, stale;
    private final ContentObserver watch = new ContentObserver(main) {
        /** Something in the calendar changed: read again, at once or when we are back on the screen. */
        @Override public void onChange(boolean self) { if (resumed) reload(); else stale = true; }
    };

    /** Builds the month with a preview of the picked day below it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setFocusable(true); root.setFocusableInTouchMode(true); root.setDefaultFocusHighlightEnabled(false);
        grid = new MonthView(this); grid.setPadding(0, 0, 0, 0);
        root.addView(grid, new LinearLayout.LayoutParams(-1, Cal.dp(this, 292)));
        View line = new View(this); line.setBackgroundColor(Cal.alpha(Cal.secondary(this), 0x30));
        root.addView(line, new LinearLayout.LayoutParams(-1, 1));
        preview = new LinearLayout(this); preview.setOrientation(LinearLayout.VERTICAL); preview.setPadding(Cal.dp(this, 16), Cal.dp(this, 6), Cal.dp(this, 12), 0);
        root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1));
        Cal.keys(root, "✱", tr(R.string.k_menu), "OK", tr(R.string.k_open), "0", tr(R.string.k_new));
        root.setOnClickListener(v -> openDay());
        setContentView(root); root.requestFocus();
        savedFromIntent(getIntent());
        if (b == null && "agenda".equals(Cal.prefs(this).getString("start", "month")) && getIntent().getData() == null)
            startActivity(new Intent(this, AgendaActivity.class).putExtra("day", grid.sel.toEpochDay()));
        if (!granted()) requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 1);
        getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI, true, watch);
    }

    /** Whether we may use the calendar. */
    private boolean granted() {
        return checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }
    /** Allowed or not: show what we can. */
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { reload(); }

    /** Opened again while running, for another day. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (savedFromIntent(i)) changed(); }
    /** content://com.android.calendar/time/<millis> opens that day (widgets and other apps use it). */
    private boolean savedFromIntent(Intent i) {
        Uri u = i.getData();
        if (u == null || u.getPathSegments().size() < 2 || !"time".equals(u.getPathSegments().get(0))) return false;
        try {
            long t = Long.parseLong(u.getLastPathSegment());
            grid.sel = java.time.Instant.ofEpochMilli(t).atZone(Cal.zone()).toLocalDate(); grid.setYearMonth(grid.sel); return true;
        } catch (NumberFormatException e) { return false; }
    }

    /** Back on the screen: the settings may be different now. */
    @Override protected void onResume() {
        super.onResume(); resumed = true;
        grid.first = Cal.firstDay(this); grid.weekNumbers = Cal.prefs(this).getBoolean("week_numbers", false);
        stale = false; loadedFrom = -1; changed();
    }
    /** Off the screen. */
    @Override protected void onPause() { super.onPause(); resumed = false; }
    /** Stops watching. */
    @Override protected void onDestroy() { super.onDestroy(); getContentResolver().unregisterContentObserver(watch); worker.shutdownNow(); }

    // ---- showing

    /** The picked day moved: new title, new preview, and new data if the grid now shows other weeks. */
    private void changed() {
        String m = grid.sel.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault());
        setTitle(TextUtils.isEmpty(m) ? "" : Character.toUpperCase(m.charAt(0)) + m.substring(1) + " " + grid.year);
        if (Cal.julian(grid.gridStart()) != loadedFrom) reload();
        grid.invalidate(); showPreview();
    }

    /** Reads six weeks at once, away from the screen. */
    private void reload() {
        if (!granted()) { showPreview(); return; }
        final int from = Cal.julian(grid.gridStart()), to = from + 41, t = ++turn;
        worker.execute(() -> {
            ArrayList<Cal.Inst> l = Cal.load(this, from, to);
            SparseArray<ArrayList<Cal.Inst>> days = new SparseArray<>(); SparseArray<int[]> marks = new SparseArray<>();
            for (Cal.Inst i : l) {
                for (int d = Math.max(from, i.startDay); d <= Math.min(to, i.endDay); d++) {
                    ArrayList<Cal.Inst> x = days.get(d); if (x == null) days.put(d, x = new ArrayList<>()); x.add(i);
                }
            }
            for (int k = 0; k < days.size(); k++) {
                ArrayList<Cal.Inst> x = days.valueAt(k); int[] m = new int[Math.min(3, x.size()) + 1];
                for (int j = 0; j < m.length - 1; j++) m[j] = x.get(j).color;
                m[m.length - 1] = x.size(); marks.put(days.keyAt(k), m);
            }
            main.post(() -> {
                if (t != turn || isDestroyed()) return;
                loadedFrom = from; byDay = days; grid.marks = marks; grid.invalidate(); showPreview();
            });
        });
    }

    /** The first few appointments of the picked day. */
    private void showPreview() {
        preview.removeAllViews();
        TextView head = line(Cal.dayTitle(this, grid.sel), 14, Cal.secondary(this)); head.setTypeface(Typeface.DEFAULT_BOLD);
        if (grid.sel.equals(LocalDate.now())) { head.setText(tr(R.string.today_is, head.getText())); head.setTextColor(Cal.accent(this)); }
        if (!granted()) { line(tr(R.string.need_permission), 15, Cal.primary(this)); return; }
        ArrayList<Cal.Inst> l = byDay.get(Cal.julian(grid.sel));
        if (l == null || l.isEmpty()) { line(tr(R.string.no_events_hint), 15, Cal.secondary(this)); return; }
        int max = 5, day = Cal.julian(grid.sel);
        for (int i = 0; i < l.size() && i < max; i++) {
            Cal.Inst e = l.get(i);
            if (i == max - 1 && l.size() > max) { line(tr(R.string.more_events, l.size() - max + 1), 14, Cal.secondary(this)); break; }
            String when = e.allDay || (e.startDay < day && e.endDay > day) ? tr(R.string.all_day) : e.startDay < day ? tr(R.string.until, Cal.time(this, e.end)) : Cal.time(this, e.begin);
            TextView t = line(when + "   " + e.title(), 16, Cal.primary(this));
            android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
            dot.setColor(e.color); dot.setSize(Cal.dp(this, 5), Cal.dp(this, 18));
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null); t.setCompoundDrawablePadding(Cal.dp(this, 8));
        }
    }
    /** A line of text. */
    private TextView line(CharSequence s, int sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, Cal.dp(this, 3), 0, Cal.dp(this, 3)); preview.addView(t); return t;
    }

    // ---- keys

    /** Goes to a day. */
    private void move(LocalDate d) { grid.sel = d; grid.setYearMonth(d); changed(); }

    /** All keys: the d-pad goes through the days, numbers have their own meaning, star opens the menu. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) {
            return k == KeyEvent.KEYCODE_BACK ? super.dispatchKeyEvent(e) : isOurs(k) || super.dispatchKeyEvent(e);
        }
        LocalDate s = grid.sel;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: move(s.minusDays(1)); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: move(s.plusDays(1)); return true;
            case KeyEvent.KEYCODE_DPAD_UP: move(s.minusWeeks(1)); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: move(s.plusWeeks(1)); return true;
        }
        if (e.getRepeatCount() > 0) return isOurs(k) || super.dispatchKeyEvent(e);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: openDay(); return true;
            case KeyEvent.KEYCODE_POUND: move(LocalDate.now()); return true;
            case KeyEvent.KEYCODE_STAR: menu(); return true;
            case KeyEvent.KEYCODE_0: newEvent(); return true;
            case KeyEvent.KEYCODE_1: move(s.minusMonths(1)); return true;
            case KeyEvent.KEYCODE_3: move(s.plusMonths(1)); return true;
            case KeyEvent.KEYCODE_7: move(s.minusYears(1)); return true;
            case KeyEvent.KEYCODE_9: move(s.plusYears(1)); return true;
            case KeyEvent.KEYCODE_5: agenda(); return true;
        }
        return super.dispatchKeyEvent(e);
    }
    /** The keys we handle ourselves. */
    private static boolean isOurs(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_POUND || k == KeyEvent.KEYCODE_STAR
                || (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) || (k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    /** Opens the picked day. */
    private void openDay() { startActivity(new Intent(this, DayActivity.class).putExtra("day", grid.sel.toEpochDay())); }
    /** Opens the list of what is coming. */
    private void agenda() { startActivity(new Intent(this, AgendaActivity.class).putExtra("day", grid.sel.toEpochDay())); }
    /** A new appointment on the picked day. */
    private void newEvent() { startActivity(new Intent(this, EditActivity.class).putExtra("day", grid.sel.toEpochDay())); }

    /** The star menu. */
    private void menu() {
        Cal.menu(this, tr(R.string.app_name), new String[]{tr(R.string.new_event), tr(R.string.agenda), tr(R.string.go_to_date), tr(R.string.import_ics),
                tr(R.string.calendars), tr(R.string.settings), tr(R.string.keys)}, i -> {
            switch (i) {
                case 0: newEvent(); break;
                case 1: agenda(); break;
                case 2: goTo(); break;
                case 3: pickIcs(this); break;
                case 4: startActivity(new Intent(this, CalendarsActivity.class)); break;
                case 5: startActivity(new Intent(this, SettingsActivity.class)); break;
                case 6: new AlertDialog.Builder(this).setTitle(tr(R.string.keys)).setMessage(tr(R.string.keys_month)).setPositiveButton(android.R.string.ok, null).show(); break;
            }
        });
    }

    /** Asks for a calendar file. */
    static void pickIcs(Activity a) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/calendar", "text/x-vcalendar", "application/ics", "application/octet-stream", "text/plain"});
        try { a.startActivityForResult(i, PICK_ICS); } catch (android.content.ActivityNotFoundException e) { Cal.toast(a, tr(R.string.no_file_picker)); }
    }
    /** The file that was picked. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == PICK_ICS && res == RESULT_OK && data != null && data.getData() != null)
            startActivity(new Intent(this, ImportActivity.class).setData(data.getData()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }

    /** Go to a date typed with the number keys. */
    private void goTo() {
        Digits dg = new Digits(this, false);
        TextView t = new TextView(this); t.setTextSize(30); t.setGravity(Gravity.CENTER); t.setTextColor(Cal.accent(this)); t.setText(dg.shown());
        t.setPadding(0, Cal.dp(this, 16), 0, Cal.dp(this, 8));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(tr(R.string.go_to_date)).setMessage(tr(R.string.type_date)).setView(t)
                .setPositiveButton(tr(R.string.go), null).setNegativeButton(android.R.string.cancel, null).create();
        Runnable go = () -> {
            LocalDate x = dg.date(grid.sel);
            if (x == null || dg.empty()) { Cal.toast(this, tr(R.string.not_a_date)); return; }
            d.dismiss(); move(x);
        };
        d.setOnKeyListener((x, k, e) -> {
            if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
                if (e.getAction() == KeyEvent.ACTION_DOWN) { boolean full = dg.add(k - KeyEvent.KEYCODE_0); t.setText(dg.shown()); if (full) go.run(); }
                return true;
            }
            if (k == KeyEvent.KEYCODE_BACK && !dg.empty()) { if (e.getAction() == KeyEvent.ACTION_UP) { dg.back(); t.setText(dg.shown()); } return true; }
            return false;
        });
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> go.run());
    }

    /** The number of an appointment in its address, -1 when there is none. */
    static long eventIdFrom(Uri u) {
        try { return ContentUris.parseId(u); } catch (Exception e) { return -1; }
    }
}
