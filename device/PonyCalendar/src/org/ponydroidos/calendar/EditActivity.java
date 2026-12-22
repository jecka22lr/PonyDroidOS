// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;

/** New event or changes to one. Dates and times are typed with the number keys (or stepped with left and right). */
public class EditActivity extends Activity {
    private Ev ev;
    private boolean one, dirty, remChanged;
    private long seriesId = -1, instBegin;
    private int kind;                      // the repeat choice, Ev.R_*
    private String customRule;
    private EditText title, where, notes;
    private Row startDate, startTime, endDate, endTime, allDay, repeat, reminder, calendar, save;
    private TextView hint;
    private org.ponydroidos.look.KeyBar keys;
    /** The bar for the row the d-pad is on; the line above it only where the keys need explaining. */
    private void help(String h) {
        boolean date = h.equals(tr(R.string.help_date)), time = h.equals(tr(R.string.help_time)), text = h.equals(tr(R.string.help_text));
        hint.setText(h); hint.setVisibility(time || h.equals(tr(R.string.help_calendar_fixed)) ? View.VISIBLE : View.GONE);
        String star = text ? null : "✱", save = tr(R.string.k_menu);
        if (date || time) keys.set(star, save, "0-9", tr(R.string.k_type), "◀▶", tr(R.string.k_change));
        else if (text) keys.set(star, save);   // the keyboard has its own bar
        else if (h.equals(tr(R.string.help_calendar_fixed))) keys.set(star, save);
        else keys.set(star, save, "OK", tr(h.equals(tr(R.string.help_toggle)) ? R.string.k_switch : h.equals(tr(R.string.help_save)) ? R.string.save : R.string.k_choose));
    }
    private ArrayList<Cal.CalInfo> cals;

    /** Opens the form: for a new appointment, one to change, or what another app sent. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        long id = in.getLongExtra("id", -1);
        if (id < 0 && Intent.ACTION_EDIT.equals(in.getAction()) && in.getData() != null) id = Main.eventIdFrom(in.getData());
        cals = Cal.calendars(this, true);
        if (id >= 0) {
            ev = Ev.load(this, id);
            if (ev == null || !ev.writable) { Cal.toast(this, tr(ev == null ? R.string.event_gone : R.string.read_only)); finish(); return; }
            one = in.getBooleanExtra("one", false) && ev.rrule != null;
            if (one) {
                seriesId = id; instBegin = in.getLongExtra("begin", ev.startMillis());
                ev.setTimes(instBegin, in.getLongExtra("end", instBegin + ev.endMillis() - ev.startMillis()));
                ev.rrule = null;
            }
        } else fresh(in);
        kind = Ev.kind(ev.rrule, ev.start.toLocalDate());
        if (kind == Ev.R_CUSTOM) customRule = ev.rrule;
        setTitle(tr(ev.id < 0 ? R.string.new_event : one ? R.string.edit_one : R.string.edit_event));
        build();
        dirty = ev.id < 0 && !ev.title.isEmpty();
    }

    /** A new event: on the day asked for (or from another app's "add to calendar"). */
    private void fresh(Intent in) {
        ev = new Ev();
        LocalDate day = LocalDate.ofEpochDay(in.getLongExtra("day", LocalDate.now().toEpochDay()));
        int len = Cal.num(this, "length", 60);
        LocalDateTime s = day.atTime(9, 0);
        if (day.equals(LocalDate.now())) { LocalDateTime n = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0).plusHours(1); if (n.toLocalDate().equals(day)) s = n; }
        ev.start = s; ev.end = s.plusMinutes(len);
        long bt = in.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1), et = in.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1);
        ev.allDay = in.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false);
        if (bt > 0) ev.setTimes(bt, et > bt ? et : bt + (ev.allDay ? 86400_000L : len * 60_000L));
        if (ev.allDay) { ev.start = ev.start.toLocalDate().atStartOfDay(); ev.end = ev.lastDay().plusDays(1).atStartOfDay(); if (!ev.end.isAfter(ev.start)) ev.end = ev.start.plusDays(1); }
        ev.title = str(in, Events.TITLE); ev.where = str(in, Events.EVENT_LOCATION); ev.notes = str(in, Events.DESCRIPTION);
        String rr = in.getStringExtra(Events.RRULE); if (rr != null && !rr.isEmpty()) ev.rrule = rr;
        int rem = Cal.num(this, ev.allDay ? "rem_allday" : "rem_default", ev.allDay ? 900 : 10);
        if (rem >= 0) ev.reminders.add(rem);
        long want = Cal.prefs(this).getLong("default_cal", -1);
        for (Cal.CalInfo c : cals) if (c.id == want) ev.cal = want;
        if (ev.cal < 0) for (Cal.CalInfo c : cals) if (c.shown) { ev.cal = c.id; break; }
        if (ev.cal < 0 && !cals.isEmpty()) ev.cal = cals.get(0).id;
    }
    /** A text from the other app, "" when there is none. */
    private static String str(Intent i, String k) { String s = i.getStringExtra(k); return s == null ? "" : s; }

    // ---- the form

    /** A focusable row: small label, value under it. */
    private final class Row extends LinearLayout {
        final TextView label, value; Switch sw; String help;
        /** A row with a small label and its value. */
        Row(String l, String help) {
            super(EditActivity.this); this.help = help;
            setOrientation(VERTICAL); setFocusable(true); setClickable(true); setBackground(Cal.focusBg(getContext()));
            setPadding(Cal.dp(getContext(), 16), Cal.dp(getContext(), 8), Cal.dp(getContext(), 16), Cal.dp(getContext(), 8));
            label = new TextView(getContext()); label.setTextSize(13); label.setTextColor(Cal.secondary(getContext())); label.setText(l);
            value = new TextView(getContext()); value.setTextSize(18); value.setTextColor(Cal.primary(getContext()));
            addView(label); addView(value);
            setOnFocusChangeListener((v, f) -> { if (f) help(this.help); else leave(this); });
        }
    }

    private LinearLayout form;
    /** Builds the form. */
    private void build() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(0, Cal.dp(this, 4), 0, Cal.dp(this, 12));
        sv.addView(form); root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        hint = new TextView(this); hint.setTextSize(13); hint.setTextColor(Cal.secondary(this)); hint.setGravity(Gravity.CENTER);
        hint.setPadding(Cal.dp(this, 8), Cal.dp(this, 4), Cal.dp(this, 8), Cal.dp(this, 6));
        root.addView(hint);
        keys = Cal.keys(root);

        title = text(tr(R.string.title), ev.title, false);
        startDate = row(tr(R.string.starts), tr(R.string.help_date)); startTime = row(tr(R.string.start_time), tr(R.string.help_time));
        endDate = row(tr(R.string.ends), tr(R.string.help_date)); endTime = row(tr(R.string.end_time), tr(R.string.help_time));
        allDay = row(tr(R.string.all_day), tr(R.string.help_toggle));
        allDay.sw = new Switch(this); allDay.sw.setFocusable(false); allDay.sw.setClickable(false); allDay.sw.setChecked(ev.allDay);
        allDay.removeView(allDay.value); allDay.setOrientation(LinearLayout.HORIZONTAL); allDay.setGravity(Gravity.CENTER_VERTICAL);
        allDay.label.setTextSize(18); allDay.label.setTextColor(Cal.primary(this));
        allDay.label.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); allDay.addView(allDay.sw);
        allDay.setOnClickListener(v -> toggleAllDay());
        repeat = row(tr(R.string.repeat), tr(R.string.help_choose)); repeat.setOnClickListener(v -> pickRepeat());
        if (one) repeat.setVisibility(View.GONE);
        reminder = row(tr(R.string.reminder), tr(R.string.help_choose)); reminder.setOnClickListener(v -> pickReminder());
        where = text(tr(R.string.location), ev.where, false);
        notes = text(tr(R.string.notes), ev.notes, true);
        calendar = row(tr(R.string.calendar), ev.id < 0 ? tr(R.string.help_choose) : tr(R.string.help_calendar_fixed));
        calendar.setOnClickListener(v -> pickCalendar());
        save = row("", tr(R.string.help_save)); save.label.setVisibility(View.GONE); save.value.setText(tr(R.string.save));
        save.value.setTextColor(Cal.accent(this)); save.value.setGravity(Gravity.CENTER); save.setOnClickListener(v -> save());
        save.value.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

        for (Row r : new Row[]{startDate, startTime, endDate, endTime}) {
            final boolean isTime = r == startTime || r == endTime;
            final Digits d = new Digits(this, isTime);
            r.setTag(d);
            r.setOnKeyListener((v, k, e) -> dateKey(r, d, isTime, k, e));
            r.setOnClickListener(v -> { if (!d.empty()) commit(r); else Cal.toast(this, r.help); });
        }
        setContentView(root);
        refresh();
        title.requestFocus();
        if (ev.id < 0) getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    /** Adds a row. */
    private Row row(String label, String help) { Row r = new Row(label, help); form.addView(r, new LinearLayout.LayoutParams(-1, -2)); return r; }

    /** Adds a text field. */
    private EditText text(String label, String value, boolean multi) {
        TextView l = new TextView(this); l.setTextSize(13); l.setTextColor(Cal.secondary(this)); l.setText(label);
        l.setPadding(Cal.dp(this, 16), Cal.dp(this, 8), Cal.dp(this, 16), 0);
        form.addView(l);
        EditText t = new EditText(this); t.setText(value); t.setTextSize(18);
        t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | (multi ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (!multi) { t.setSingleLine(); t.setImeOptions(EditorInfo.IME_ACTION_NEXT); } else t.setMaxLines(6);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Cal.dp(this, 12), 0, Cal.dp(this, 12), 0);
        form.addView(t, p);
        t.setOnFocusChangeListener((v, f) -> { if (f) help(tr(R.string.help_text)); });
        t.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            /** Remember that something was changed. */
            public void afterTextChanged(Editable s) { dirty = true; }
        });
        return t;
    }

    /** Puts the event's values in the rows. */
    private void refresh() {
        for (Row r : new Row[]{startDate, startTime, endDate, endTime}) {
            Digits d = (Digits) r.getTag();
            if (!d.empty()) { r.value.setText(d.shown()); r.value.setTextColor(Cal.accent(this)); continue; }
            r.value.setTextColor(Cal.primary(this));
            if (r == startDate) r.value.setText(Cal.dayTitle(this, ev.start.toLocalDate()));
            else if (r == endDate) r.value.setText(Cal.dayTitle(this, ev.lastDay()));
            else r.value.setText(Cal.time(this, millis(r == startTime ? ev.start : ev.end)));
        }
        startTime.setVisibility(ev.allDay ? View.GONE : View.VISIBLE); endTime.setVisibility(ev.allDay ? View.GONE : View.VISIBLE);
        allDay.sw.setChecked(ev.allDay);
        String rep = kind == Ev.R_CUSTOM ? Ev.describe(this, customRule) : Ev.kinds(ev.start.toLocalDate())[kind];
        repeat.value.setText(rep);
        if (ev.reminders.size() > 1) reminder.value.setText(tr(R.string.n_reminders, ev.reminders.size()));
        else reminder.value.setText(Ev.reminder(ev.reminders.isEmpty() ? -1 : ev.reminders.get(0), ev.allDay));
        String cn = null;
        for (Cal.CalInfo c : cals) if (c.id == ev.cal) cn = c.name;
        if (cn == null) cn = ev.calName != null ? ev.calName : tr(R.string.phone_calendar_new);
        calendar.value.setText(cn);
        boolean canMove = ev.id < 0 && cals.size() > 1;
        calendar.setFocusable(canMove); calendar.setAlpha(canMove || ev.id < 0 ? 1f : 0.6f);
    }
    /** Wall clock to millis in the event's zone, for formatting in the phone's zone (all-day times never show). */
    private static long millis(LocalDateTime t) { return t.atZone(Cal.zone()).toInstant().toEpochMilli(); }

    // ---- dates and times

    /** Keys on a date or time: digits type it, left and right step by a day or a quarter of an hour, hash swaps morning and afternoon. */
    private boolean dateKey(Row r, Digits d, boolean isTime, int k, KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            if (down && e.getRepeatCount() == 0) { boolean full = d.add(k - KeyEvent.KEYCODE_0); if (full) commit(r); else refresh(); }
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK && !d.empty()) { if (!down) { d.back(); refresh(); } return true; }
        if ((k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) && down) {
            if (!d.empty()) { d.clear(); refresh(); return true; }
            int dir = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            if (isTime) {
                LocalDateTime t = r == startTime ? ev.start : ev.end;
                int m = t.getHour() * 60 + t.getMinute(), step = 15, nm = dir > 0 ? (m / step + 1) * step : ((m + step - 1) / step - 1) * step;
                set(r, t.plusMinutes(nm - m));
            } else set(r, (r == startDate ? ev.start : ev.lastDay().atTime(ev.end.toLocalTime())).plusDays(dir));
            return true;
        }
        if (k == KeyEvent.KEYCODE_POUND && isTime) { if (down && e.getRepeatCount() == 0) { LocalDateTime t = r == startTime ? ev.start : ev.end; set(r, t.getHour() < 12 ? t.plusHours(12) : t.minusHours(12)); } return true; }
        return false;
    }

    /** Typed digits become the value (or are dropped with a word if they make no date). */
    private void commit(Row r) {
        Digits d = (Digits) r.getTag();
        if (d.empty()) return;
        if (r == startTime || r == endTime) {
            LocalTime t = d.time(); d.clear();
            if (t == null) { Cal.toast(this, tr(R.string.not_a_time)); refresh(); return; }
            LocalDateTime cur = r == startTime ? ev.start : ev.end;
            set(r, cur.toLocalDate().atTime(t));
        } else {
            LocalDate cur = r == startDate ? ev.start.toLocalDate() : ev.lastDay();
            LocalDate x = d.date(cur); d.clear();
            if (x == null) { Cal.toast(this, tr(R.string.not_a_date)); refresh(); return; }
            set(r, x.atTime((r == startDate ? ev.start : ev.end).toLocalTime()));
        }
    }
    /** Leaving a half typed date or time: use what is there. */
    private void leave(Row r) { if (r.getTag() instanceof Digits && !((Digits) r.getTag()).empty()) commit(r); }

    /** A new start moves the end along; a new end before the start is allowed until saving. */
    private void set(Row r, LocalDateTime t) {
        dirty = true;
        Duration len = Duration.between(ev.start, ev.end);
        if (r == startDate || r == startTime) { ev.start = ev.allDay ? t.toLocalDate().atStartOfDay() : t; ev.end = ev.start.plus(len); }
        else if (ev.allDay) ev.end = t.toLocalDate().plusDays(1).atStartOfDay();
        else if (r == endDate) ev.end = t;
        else { ev.end = t; if (ev.end.isBefore(ev.start) && Duration.between(ev.end, ev.start).toHours() < 24 && ev.end.toLocalDate().equals(ev.start.toLocalDate())) ev.end = ev.end.plusDays(1); }
        refresh();
    }

    /** Whole day or with times. */
    private void toggleAllDay() {
        dirty = true;
        boolean was = ev.allDay; ev.allDay = !was;
        if (ev.allDay) { LocalDate last = ev.lastDay(); ev.start = ev.start.toLocalDate().atStartOfDay(); ev.end = (last.isBefore(ev.start.toLocalDate()) ? ev.start.toLocalDate() : last).plusDays(1).atStartOfDay(); }
        else { ev.start = ev.start.toLocalDate().atTime(9, 0); ev.end = ev.start.plusMinutes(Cal.num(this, "length", 60)); }
        if (ev.reminders.size() <= 1) {
            ev.reminders.clear(); remChanged = true;
            int rem = Cal.num(this, ev.allDay ? "rem_allday" : "rem_default", ev.allDay ? 900 : 10);
            if (rem >= 0) ev.reminders.add(rem);
        }
        refresh();
    }

    // ---- choices

    /** A list to choose from. */
    private void choose(String title, String[] items, int checked, java.util.function.IntConsumer pick) {
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items, checked, (x, i) -> { x.dismiss(); pick.accept(i); })
                .setNegativeButton(android.R.string.cancel, null).create();
        d.show();
    }

    /** Asks how it repeats. */
    private void pickRepeat() {
        String[] k = Ev.kinds(ev.start.toLocalDate());
        if (customRule != null) { String[] k2 = java.util.Arrays.copyOf(k, k.length + 1); k2[k.length] = Ev.describe(this, customRule); k = k2; }
        choose(tr(R.string.repeat), k, kind, i -> { kind = i; dirty = true; refresh(); });
    }

    /** Asks for the reminder. */
    private void pickReminder() {
        int[] base = ev.allDay ? Ev.ALLDAY : Ev.TIMED;
        int cur = ev.reminders.isEmpty() ? -1 : ev.reminders.get(0);
        ArrayList<Integer> v = new ArrayList<>(); for (int m : base) v.add(m);
        if (ev.reminders.size() <= 1 && !v.contains(cur)) v.add(cur);
        String[] n = new String[v.size()]; int checked = -1;
        for (int i = 0; i < n.length; i++) { n[i] = Ev.reminder(v.get(i), ev.allDay); if (ev.reminders.size() <= 1 && v.get(i) == cur) checked = i; }
        choose(tr(R.string.reminder), n, checked, i -> {
            ev.reminders.clear(); if (v.get(i) >= 0) ev.reminders.add(v.get(i));
            remChanged = true; dirty = true; refresh();
        });
    }

    /** Asks which calendar; only for new ones, as Android can't move them. */
    private void pickCalendar() {
        if (ev.id >= 0) { Cal.toast(this, tr(R.string.help_calendar_fixed)); return; }
        if (cals.isEmpty()) return;
        String[] n = new String[cals.size()]; int checked = -1;
        for (int i = 0; i < n.length; i++) { n[i] = cals.get(i).name; if (cals.get(i).id == ev.cal) checked = i; }
        choose(tr(R.string.calendar), n, checked, i -> { ev.cal = cals.get(i).id; dirty = true; refresh(); });
    }

    // ---- saving

    /** Checks and stores. */
    private void save() {
        View f = getCurrentFocus(); if (f instanceof Row) leave((Row) f);
        ev.title = title.getText().toString().trim(); ev.where = where.getText().toString().trim(); ev.notes = notes.getText().toString().trim();
        if (!ev.end.isAfter(ev.start) && !(ev.end.equals(ev.start) && !ev.allDay)) { Cal.toast(this, tr(R.string.ends_before)); endDate.requestFocus(); return; }
        if (!one) ev.rrule = kind == Ev.R_CUSTOM ? customRule : Ev.rule(kind, ev.start.toLocalDate());
        try {
            if (ev.cal < 0) { ev.cal = Cal.addLocal(this, tr(R.string.phone_calendar), Cal.accent(this)); }
            if (ev.id < 0) Cal.prefs(this).edit().putLong("default_cal", ev.cal).apply();
            long id = one ? ev.saveOne(this, seriesId, instBegin, true) : ev.save(this, remChanged);
            if (id < 0) { Cal.toast(this, tr(R.string.save_failed)); return; }
            Cal.toast(this, tr(R.string.saved));
            setResult(RESULT_OK, new Intent().putExtra("id", id));
            finish();
        } catch (RuntimeException e) {
            android.util.Log.w("PonyCalendar", "save", e);
            Cal.toast(this, tr(R.string.save_failed));
        }
    }

    /** The star key opens the menu, but inside a text field it belongs to the keyboard. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean inText = getCurrentFocus() instanceof EditText;
        if (k == KeyEvent.KEYCODE_STAR && !inText) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled())
                Cal.menu(this, getTitle().toString(), new String[]{tr(R.string.save), tr(R.string.discard)}, i -> { if (i == 0) save(); else finish(); });
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** Back asks first when something was changed. */
    @Override public void onBackPressed() {
        if (!dirty) { super.onBackPressed(); return; }
        new AlertDialog.Builder(this).setTitle(tr(R.string.save_q)).setPositiveButton(tr(R.string.save), (d, i) -> save())
                .setNegativeButton(tr(R.string.discard), (d, i) -> finish()).setNeutralButton(tr(R.string.keep_editing), null).show();
    }
}
