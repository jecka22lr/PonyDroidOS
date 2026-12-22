// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** One event: when, how it repeats, where, notes, reminders. OK edits, * has delete and share. */
public class EventActivity extends Activity {
    private long id, begin, end;
    private Ev ev;
    private LinearLayout box;

    /** Shows one appointment, also when another app asks for it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        id = i.getLongExtra("id", -1);
        if (id < 0 && i.getData() != null) id = Main.eventIdFrom(i.getData());
        begin = i.getLongExtra("begin", i.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1));
        end = i.getLongExtra("end", i.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1));
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this); sv.setFocusable(true); sv.setDefaultFocusHighlightEnabled(false);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(Cal.dp(this, 16), Cal.dp(this, 8), Cal.dp(this, 16), Cal.dp(this, 16));
        sv.addView(box); root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        Cal.keys(root, "✱", tr(R.string.k_menu), "OK", tr(R.string.edit));
        setContentView(root); sv.requestFocus();
    }

    /** Reads it again each time, as it may have been changed or deleted. */
    @Override protected void onResume() {
        super.onResume();
        ev = Ev.load(this, id);
        if (ev == null) { Cal.toast(this, tr(R.string.event_gone)); finish(); return; }
        if (begin < 0 || ev.rrule == null) { begin = ev.startMillis(); end = ev.endMillis(); }
        show();
    }

    /** Writes everything there is to know about it. */
    private void show() {
        box.removeAllViews();
        setTitle(ev.calName == null ? tr(R.string.event) : ev.calName);
        TextView t = add(ev.title.isEmpty() ? tr(R.string.no_title) : ev.title, 24, Cal.primary(this));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
        dot.setColor(ev.color); dot.setSize(Cal.dp(this, 6), Cal.dp(this, 26));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null); t.setCompoundDrawablePadding(Cal.dp(this, 10));
        add(Cal.when(this, begin, end, ev.allDay, true), 17, Cal.accent(this));
        if (ev.rrule != null) field(tr(R.string.repeat), Ev.describe(this, ev.rrule));
        if (!ev.where.isEmpty()) field(tr(R.string.location), ev.where);
        if (!ev.notes.isEmpty()) field(tr(R.string.notes), ev.notes);
        if (!ev.reminders.isEmpty()) {
            ArrayList<String> r = new ArrayList<>();
            for (int m : ev.reminders) r.add(Ev.reminder(m, ev.allDay));
            field(tr(R.string.reminder), TextUtils.join("\n", r));
        }
        field(tr(R.string.calendar), ev.calName + (ev.account != null && !ev.account.equals(ev.calName) && !ev.local() ? "\n" + ev.account : ""));
        if (!ev.writable) add(tr(R.string.read_only), 14, Cal.secondary(this));
    }
    /** A line of text. */
    private TextView add(String s, int sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setPadding(0, Cal.dp(this, 6), 0, Cal.dp(this, 6));
        t.setTextIsSelectable(false); box.addView(t); return t;
    }
    /** A small label with its value below. */
    private void field(String label, String value) {
        TextView l = add(label, 13, Cal.secondary(this)); l.setPadding(0, Cal.dp(this, 10), 0, 0);
        add(value, 17, Cal.primary(this)).setPadding(0, Cal.dp(this, 2), 0, Cal.dp(this, 4));
    }

    /** OK changes the appointment, star opens the menu. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (!(ok || k == KeyEvent.KEYCODE_STAR)) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled() && ev != null) { if (ok) edit(); else menu(); }
        return true;
    }

    /** Whether it comes back. */
    private boolean repeating() { return ev.rrule != null && !ev.rrule.isEmpty(); }

    /** Opens the form; for one that repeats it asks first: this day or all of them. */
    private void edit() {
        if (!ev.writable) { Cal.toast(this, tr(R.string.read_only)); return; }
        Intent i = new Intent(this, EditActivity.class).putExtra("id", id);
        if (!repeating()) { startActivityForResult(i, 2); return; }
        Cal.menu(this, tr(R.string.change_which), new String[]{tr(R.string.only_this), tr(R.string.all_events)}, w -> {
            if (w == 0) i.putExtra("one", true).putExtra("begin", begin).putExtra("end", end);
            startActivityForResult(i, 2);
        });
    }

    /** The star menu. */
    private void menu() {
        ArrayList<String> n = new ArrayList<>(); ArrayList<Runnable> r = new ArrayList<>();
        if (ev.writable) {
            n.add(tr(R.string.edit)); r.add(this::edit);
            n.add(tr(R.string.delete)); r.add(this::delete);
        }
        n.add(tr(R.string.share)); r.add(this::share);
        Cal.menu(this, ev.title.isEmpty() ? tr(R.string.event) : ev.title, n.toArray(new String[0]), i -> r.get(i).run());
    }

    /** Asks, then deletes; for one that repeats also which days. */
    private void delete() {
        if (!repeating()) {
            Cal.confirm(this, tr(R.string.delete_q), ev.title, tr(R.string.delete), () -> { Ev.delete(this, id, ev.local(), ev.account); done(); });
            return;
        }
        Cal.menu(this, tr(R.string.delete_which), new String[]{tr(R.string.only_this), tr(R.string.all_events)}, w -> {
            if (w == 0) Ev.cancelOne(this, id, begin); else Ev.delete(this, id, ev.local(), ev.account);
            done();
        });
    }
    /** Says that it is gone and closes. */
    private void done() { Cal.toast(this, tr(R.string.deleted)); finish(); }

    /** Shares it as text. */
    private void share() {
        StringBuilder s = new StringBuilder(ev.title).append('\n').append(Cal.when(this, begin, end, ev.allDay, true));
        if (!ev.where.isEmpty()) s.append('\n').append(ev.where);
        if (!ev.notes.isEmpty()) s.append("\n\n").append(ev.notes);
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.toString()).putExtra(Intent.EXTRA_SUBJECT, ev.title);
        startActivity(Intent.createChooser(i, tr(R.string.share)));
    }

    /** How other screens open an appointment. */
    static Intent view(android.content.Context c, long id, long begin, long end) {
        return new Intent(c, EventActivity.class).setData(Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, String.valueOf(id)))
                .putExtra("id", id).putExtra("begin", begin).putExtra("end", end);
    }

    /** Back from the form. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 2 && res == RESULT_OK && data != null && data.getLongExtra("id", id) != id) finish();   // only this day changed: it is another event now
    }
}
