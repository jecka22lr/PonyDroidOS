// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlertDialog;
import android.content.Intent;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.clock.engine.Alarm;
import org.ponydroidos.clock.engine.AlarmInstance;
import org.ponydroidos.clock.engine.AlarmStateManager;
import org.ponydroidos.clock.engine.AlarmUtils;
import org.ponydroidos.clock.engine.Alarms;
import org.ponydroidos.clock.engine.Weekdays;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** The alarm list. OK edits, # turns the alarm on or off, a digit starts a new alarm with that time. */
final class AlarmsPage extends Page {
    private final List<Alarm> list = new ArrayList<>();
    private final List<AlarmInstance> next = new ArrayList<>();
    private ListView lv;
    private TextView head;
    private final Adapter adapter = new Adapter();

    /** The page with the alarms. */
    AlarmsPage(Clock a) { super(a); }

    /** Builds the page. */
    @Override View build() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        head = ui.text(14, ui.dim);
        head.setPadding(ui.dp(16), ui.dp(6), ui.dp(16), ui.dp(6));
        l.addView(head);
        lv = new ListView(a);
        lv.setSelector(ui.focus()); lv.setDrawSelectorOnTop(false); lv.setItemsCanFocus(false);
        lv.setDivider(null); lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, pos, id) -> open(pos));
        lv.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { keys(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { keys(); }
        });
        lv.setDefaultFocusHighlightEnabled(false);
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        return l;
    }
    /** Puts the d-pad in the list. */
    @Override void focus() { lv.requestFocus(); }

    /** Reads the alarms again and stays on the same one. */
    @Override void reload() {
        Alarm keep = selected();
        list.clear(); next.clear();
        list.addAll(Alarms.all(a));
        list.sort((x, y) -> x.hour * 60 + x.minutes - (y.hour * 60 + y.minutes));
        for (Alarm al : list) next.add(AlarmInstance.getNextUpcomingInstanceByAlarmId(a.getContentResolver(), al.id));
        adapter.notifyDataSetChanged();
        if (keep != null) select(keep.id);
        AlarmInstance n = AlarmStateManager.getNextFiringAlarm(a);
        if (n == null) head.setText(tr(list.isEmpty() ? R.string.no_alarms : R.string.no_alarm_on));
        else head.setText(tr(R.string.next_alarm, AlarmUtils.getFormattedTime(a, n.getAlarmTime()),
                AlarmUtils.formatElapsedTimeUntilAlarm(a, n.getAlarmTime().getTimeInMillis() - System.currentTimeMillis())));
    }
    /** Counts down to the next alarm; a look at each new minute is enough. */
    @Override long tick() {
        if (System.currentTimeMillis() / 1000 % 60 == 0) reload();
        return 1000;
    }

    /** Goes to an alarm. */
    void select(long id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).id == id) { lv.setSelection(i); return; }
    }
    /** The highlighted alarm, or null. */
    private Alarm selected() {
        int p = lv == null ? -1 : lv.getSelectedItemPosition();
        return p >= 0 && p < list.size() ? list.get(p) : null;
    }

    /** Opens an alarm, or a new one from the last row. */
    private void open(int pos) { edit(pos < list.size() ? list.get(pos) : null, null); }
    /** Opens the editor. */
    void edit(Alarm al, String typed) {
        Intent i = new Intent(a, AlarmEditor.class);
        if (al != null) i.putExtra(AlarmEditor.EXTRA_ID, al.id);
        if (typed != null) i.putExtra(AlarmEditor.EXTRA_TYPED, typed);
        a.startActivity(i);
    }

    /** What the keys do here. */
    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            int p = lv.getSelectedItemPosition();
            open(p < 0 ? list.size() : p);
            return true;
        }
        if (code == KeyEvent.KEYCODE_POUND) { Alarm al = selected(); if (al != null) toggle(al); return true; }
        if (digit(code)) { edit(null, String.valueOf(code - KeyEvent.KEYCODE_0)); return true; }
        return false;
    }

    /** Switches an alarm on or off. */
    private void toggle(Alarm al) {
        al.enabled = !al.enabled;
        AlarmInstance i = Alarms.update(a, al, false);
        if (i != null) AlarmUtils.popAlarmSetToast(a, i.getAlarmTime().getTimeInMillis());
        else Toast.makeText(a, tr(R.string.alarm_off), Toast.LENGTH_SHORT).show();
        reload();
    }

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        boolean on = selected() != null;
        ui.keys(a.keyBar, ui.key("✱", tr(R.string.menu)), ui.key("OK", tr(on ? R.string.edit : R.string.add)),
                on ? ui.key("#", tr(selected().enabled ? R.string.turn_off : R.string.turn_on)) : null);
    }

    /** The star menu. */
    @Override void menu(List<String> names, List<Runnable> acts) {
        names.add(tr(R.string.new_alarm)); acts.add(() -> edit(null, null));
        Alarm al = selected();
        if (al == null) return;
        AlarmInstance n = next.get(list.indexOf(al));
        if (n != null && n.mAlarmState < AlarmInstance.FIRED_STATE && al.daysOfWeek.isRepeating()
                && n.getAlarmTime().getTimeInMillis() - System.currentTimeMillis() < 24 * 3600000L) {
            names.add(tr(R.string.skip_next)); acts.add(() -> { AlarmStateManager.setPreDismissState(a, n); reload(); });
        }
        names.add(tr(R.string.delete_alarm)); acts.add(() -> new AlertDialog.Builder(a).setMessage(tr(R.string.delete_alarm_q, time(al)))
                .setPositiveButton(tr(R.string.delete), (d, w) -> { Alarms.delete(a, al); reload(); keys(); })
                .setNegativeButton(android.R.string.cancel, null).show());
    }

    /** The text with all keys. */
    @Override String help() { return tr(R.string.help_alarms); }

    /** A time, with 12 or 24 hours as set in Android. */
    String time(Alarm al) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, al.hour); c.set(Calendar.MINUTE, al.minutes);
        return DateFormat.getTimeFormat(a).format(c.getTime());
    }

    /** Turns the alarms into rows, with one for adding below them. */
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
                t.setText("+  " + tr(R.string.new_alarm));
                t.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
                return t;
            }
            Row r = v instanceof LinearLayout ? (Row) v.getTag() : new Row();
            Alarm al = list.get(p);
            boolean h24 = DateFormat.is24HourFormat(a);
            int hh = h24 ? al.hour : (al.hour % 12 == 0 ? 12 : al.hour % 12);
            r.time.setText(h24 ? String.format(java.util.Locale.US, "%02d:%02d", hh, al.minutes) : String.format(java.util.Locale.US, "%d:%02d", hh, al.minutes));
            r.ampm.setText(h24 ? "" : al.hour < 12 ? "AM" : "PM");
            int c = al.enabled ? ui.text : ui.dim;
            r.time.setTextColor(c); r.ampm.setTextColor(c);
            r.on.setChecked(al.enabled);
            StringBuilder s = new StringBuilder();
            if (!al.label.isEmpty()) s.append(al.label);
            String days = al.daysOfWeek.isRepeating() ? al.daysOfWeek.toString(a, order()) : tr(R.string.once);
            if (s.length() > 0) s.append("  ·  ");
            s.append(days);
            AlarmInstance n = next.get(p);
            if (al.enabled && n != null) {
                if (n.mAlarmState == AlarmInstance.SNOOZE_STATE) s.append("  ·  ").append(tr(R.string.snoozed_until_short, DateFormat.getTimeFormat(a).format(n.getAlarmTime().getTime())));
                else if (n.mAlarmState == AlarmInstance.PREDISMISSED_STATE) s.append("  ·  ").append(tr(R.string.skipped_once));
            }
            r.info.setText(s);
            return r.root;
        }
    }

    /** The first day of the week here. */
    static Weekdays.Order order() {
        int f = Calendar.getInstance().getFirstDayOfWeek();
        return f == Calendar.SUNDAY ? Weekdays.Order.SUN_TO_SAT : f == Calendar.SATURDAY ? Weekdays.Order.SAT_TO_FRI : Weekdays.Order.MON_TO_SUN;
    }

    /** The parts of one row. */
    private final class Row {
        final LinearLayout root = new LinearLayout(a);
        final TextView time = ui.text(34, ui.text), ampm = ui.text(14, ui.text), info = ui.text(14, ui.dim);
        final Switch on = new Switch(a);
        /** Builds a row. */
        Row() {
            root.setTag(this);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(ui.dp(16), ui.dp(6), ui.dp(12), ui.dp(8));
            LinearLayout left = new LinearLayout(a);
            left.setOrientation(LinearLayout.VERTICAL);
            LinearLayout t = new LinearLayout(a);
            t.addView(time); ampm.setPadding(ui.dp(4), 0, 0, 0); t.addView(ampm);
            left.addView(t);
            info.setSingleLine(); info.setEllipsize(android.text.TextUtils.TruncateAt.END);
            left.addView(info);
            root.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
            on.setFocusable(false); on.setClickable(false);
            root.addView(on);
        }
    }
}
