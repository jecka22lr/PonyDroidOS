// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Reminders;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;

/** Adds the events of an .ics file to a calendar, after showing what is in it. Events already there (same UID) are skipped. */
public class ImportActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private ArrayList<Ics.Item> items;
    private ArrayList<Cal.CalInfo> cals;
    private long cal = -1;
    private TextView summary, calValue;
    private View calRow, goRow;
    private ArrayAdapter<String> preview;
    private boolean busy;

    /** Shows what is in the file before anything is added. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(tr(R.string.import_title));
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        summary = new TextView(this); summary.setTextSize(16); summary.setTextColor(Cal.primary(this));
        summary.setPadding(Cal.dp(this, 16), Cal.dp(this, 10), Cal.dp(this, 16), Cal.dp(this, 6)); summary.setText(tr(R.string.reading));
        root.addView(summary);
        calRow = row(root, tr(R.string.add_to)); calValue = (TextView) ((LinearLayout) calRow).getChildAt(1);
        calRow.setOnClickListener(v -> pickCalendar());
        goRow = row(root, null); TextView g = (TextView) ((LinearLayout) goRow).getChildAt(1);
        g.setText(tr(R.string.import_go)); g.setTextColor(Cal.accent(this)); g.setGravity(Gravity.CENTER); g.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        goRow.setOnClickListener(v -> run());
        calRow.setVisibility(View.GONE); goRow.setVisibility(View.GONE);
        ListView l = new ListView(this); l.setSelector(Cal.focusBg(this)); l.setDivider(null);
        preview = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        l.setAdapter(preview);
        root.addView(l, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        if (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 1);
        } else read();
    }
    /** Allowed: go on. */
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED) read();
        else { Cal.toast(this, tr(R.string.need_permission)); finish(); }
    }

    /** A row that can be highlighted. */
    private View row(LinearLayout root, String label) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL); r.setFocusable(true); r.setClickable(true);
        r.setBackground(Cal.focusBg(this)); r.setPadding(Cal.dp(this, 16), Cal.dp(this, 8), Cal.dp(this, 16), Cal.dp(this, 8));
        TextView l = new TextView(this); l.setTextSize(13); l.setTextColor(Cal.secondary(this)); l.setText(label); if (label == null) l.setVisibility(View.GONE);
        TextView v = new TextView(this); v.setTextSize(18); v.setTextColor(Cal.primary(this));
        r.addView(l); r.addView(v); root.addView(r, new LinearLayout.LayoutParams(-1, -2)); return r;
    }

    /** Reads the file away from the screen. */
    private void read() {
        Uri u = getIntent().getData();
        if (u == null) { finish(); return; }
        new Thread(() -> {
            ArrayList<Ics.Item> got = null; String name = u.getLastPathSegment();
            try (Cursor q = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0);
            } catch (Exception ignored) {}
            try (InputStreamReader r = new InputStreamReader(getContentResolver().openInputStream(u), StandardCharsets.UTF_8)) {
                got = Ics.read(r);
            } catch (Exception e) { android.util.Log.w(Alerts.TAG, "import", e); }
            ArrayList<Cal.CalInfo> cl = Cal.calendars(this, true);
            final ArrayList<Ics.Item> res = got; final String n = name;
            main.post(() -> shown(res, cl, n));
        }, "PonyCalendarImport").start();
    }

    /** Shows what was found. */
    private void shown(ArrayList<Ics.Item> got, ArrayList<Cal.CalInfo> cl, String name) {
        if (isDestroyed()) return;
        items = got; cals = cl;
        if (got == null) { summary.setText(tr(R.string.import_unreadable)); return; }
        if (got.isEmpty()) { summary.setText(tr(R.string.import_none, name)); return; }
        summary.setText(tr(R.string.import_found, got.size(), name));
        long want = Cal.prefs(this).getLong("default_cal", -1);
        for (Cal.CalInfo c : cl) if (c.id == want) cal = want;
        if (cal < 0 && !cl.isEmpty()) cal = cl.get(0).id;
        calValue.setText(calName());
        calRow.setVisibility(View.VISIBLE); goRow.setVisibility(View.VISIBLE); goRow.requestFocus();
        for (int i = 0; i < got.size() && i < 300; i++) {
            Ics.Item it = got.get(i);
            preview.add(Cal.when(this, it.start, it.end, it.allDay, true) + "\n" + (it.title.isEmpty() ? tr(R.string.no_title) : it.title)
                    + (it.rrule != null ? "  ↻" : ""));
        }
    }
    /** The name of the calendar they go to. */
    private String calName() {
        for (Cal.CalInfo c : cals) if (c.id == cal) return c.name;
        return tr(R.string.phone_calendar_new);
    }

    /** Asks which calendar they go to. */
    private void pickCalendar() {
        if (cals.isEmpty()) return;
        String[] n = new String[cals.size()]; int checked = -1;
        for (int i = 0; i < n.length; i++) { n[i] = cals.get(i).name; if (cals.get(i).id == cal) checked = i; }
        new AlertDialog.Builder(this).setTitle(tr(R.string.add_to)).setSingleChoiceItems(n, checked, (d, i) -> { d.dismiss(); cal = cals.get(i).id; calValue.setText(calName()); })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void run() {
        if (busy || items == null) return;
        busy = true; summary.setText(tr(R.string.importing));
        new Thread(() -> {
            int added = 0, skipped = 0;
            try {
                if (cal < 0) cal = Cal.addLocal(this, tr(R.string.phone_calendar), Cal.accent(this));
                HashSet<String> have = new HashSet<>();
                try (Cursor q = getContentResolver().query(Events.CONTENT_URI, new String[]{Events.UID_2445}, Events.CALENDAR_ID + "=? AND " + Events.DELETED + "=0",
                        new String[]{String.valueOf(cal)}, null)) {
                    while (q != null && q.moveToNext()) if (q.getString(0) != null) have.add(q.getString(0));
                }
                for (Ics.Item it : items) {
                    if (it.uid != null && have.contains(it.uid)) { skipped++; continue; }
                    ContentValues v = new ContentValues();
                    v.put(Events.CALENDAR_ID, cal); v.put(Events.TITLE, it.title); v.put(Events.EVENT_LOCATION, it.where); v.put(Events.DESCRIPTION, it.notes);
                    v.put(Events.DTSTART, it.start); v.put(Events.ALL_DAY, it.allDay ? 1 : 0); v.put(Events.EVENT_TIMEZONE, it.allDay ? "UTC" : it.tz);
                    if (!TextUtils.isEmpty(it.rrule)) {
                        long ms = it.end - it.start;
                        v.put(Events.RRULE, it.rrule); v.put(Events.DURATION, it.allDay ? "P" + Math.max(1, ms / 86400_000L) + "D" : "P" + ms / 1000 + "S");
                        if (it.exdate != null) v.put(Events.EXDATE, it.exdate);
                    } else v.put(Events.DTEND, it.end);
                    if (it.uid != null) v.put(Events.UID_2445, it.uid);
                    v.put(Events.HAS_ALARM, it.alarms.isEmpty() ? 0 : 1);
                    Uri u = getContentResolver().insert(Events.CONTENT_URI, v);
                    if (u == null) continue;
                    long id = ContentUris.parseId(u); added++;
                    if (it.uid != null) have.add(it.uid);
                    for (int m : it.alarms) {
                        ContentValues r = new ContentValues(); r.put(Reminders.EVENT_ID, id); r.put(Reminders.MINUTES, m); r.put(Reminders.METHOD, Reminders.METHOD_ALERT);
                        getContentResolver().insert(Reminders.CONTENT_URI, r);
                    }
                }
            } catch (RuntimeException e) { android.util.Log.w(Alerts.TAG, "import", e); }
            final int a = added, s = skipped;
            main.post(() -> {
                Cal.toast(this, s > 0 ? tr(R.string.imported_skipped, a, s) : tr(R.string.imported, a));
                finish();
            });
        }, "PonyCalendarImport").start();
    }
}
