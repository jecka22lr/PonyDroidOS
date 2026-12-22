// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.clock.engine.Alarm;
import org.ponydroidos.clock.engine.AlarmInstance;
import org.ponydroidos.clock.engine.AlarmUtils;
import org.ponydroidos.clock.engine.Alarms;
import org.ponydroidos.clock.engine.Prefs;
import org.ponydroidos.clock.engine.Weekdays;

import java.text.DateFormatSymbols;
import java.util.List;
import java.util.Locale;

/** One alarm. Digits type the time wherever the focus is; CLR saves and goes back. */
public class AlarmEditor extends Activity {
    static final String EXTRA_ID = "id", EXTRA_TYPED = "typed";
    private static final int SOUND = 1;

    private Ui ui;
    private Alarm alarm;
    private boolean fresh, majorChange, minorChange, discarded;
    private String typed = "";   // digits typed so far, empty when the time is complete
    private TextView time, ampm;
    private LinearLayout timeRow, repeat, label, sound, vibrate, delete;
    private org.ponydroidos.look.KeyBar keyBar;
    private Switch vibrateSwitch;

    /** Opens an alarm, or a new one, maybe with a digit that was typed in the list already. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        ui = new Ui(this);
        long id = getIntent().getLongExtra(EXTRA_ID, Alarm.INVALID_ID);
        if (b != null && b.getParcelable("alarm") != null) { alarm = b.getParcelable("alarm"); fresh = b.getBoolean("fresh"); typed = b.getString("typed", ""); }
        else if (id != Alarm.INVALID_ID) alarm = Alarm.getAlarm(getContentResolver(), id);
        if (alarm == null) {
            fresh = true;
            java.util.Calendar c = java.util.Calendar.getInstance();
            alarm = new Alarm(c.get(java.util.Calendar.HOUR_OF_DAY), 0);
            alarm.enabled = true;
            alarm.alert = Prefs.getDefaultAlarmRingtoneUri();
            alarm.vibrate = true;
            String t = getIntent().getStringExtra(EXTRA_TYPED);
            if (t != null && b == null) typed = "";   // typed below, so the same checks run
            if (t != null && b == null) for (char ch : t.toCharArray()) type(ch - '0', false);
        }
        setTitle(tr(fresh ? R.string.new_alarm : R.string.edit_alarm));

        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        sv.addView(rows);
        l.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        keyBar = ui.keyBar();
        l.addView(keyBar, new LinearLayout.LayoutParams(-1, -2));

        timeRow = new LinearLayout(this);
        timeRow.setGravity(Gravity.CENTER);
        timeRow.setPadding(0, ui.dp(10), 0, ui.dp(10));
        timeRow.setFocusable(true); timeRow.setClickable(true); timeRow.setBackground(ui.focus()); timeRow.setDefaultFocusHighlightEnabled(false);
        time = ui.text(56, ui.text); timeRow.addView(time);
        ampm = ui.text(20, ui.text); ampm.setPadding(ui.dp(6), 0, 0, 0); timeRow.addView(ampm);
        timeRow.setOnClickListener(v -> { typed = ""; time(); Toast.makeText(this, tr(R.string.type_time), Toast.LENGTH_SHORT).show(); });
        rows.addView(timeRow, new LinearLayout.LayoutParams(-1, -2));

        repeat = ui.row(tr(R.string.repeat)); repeat.setOnClickListener(v -> days()); rows.addView(repeat);
        label = ui.row(tr(R.string.label)); label.setOnClickListener(v -> label()); rows.addView(label);
        sound = ui.row(tr(R.string.sound)); sound.setOnClickListener(v -> sound()); rows.addView(sound);
        vibrate = new LinearLayout(this);
        vibrate.setGravity(Gravity.CENTER_VERTICAL);
        vibrate.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
        vibrate.setFocusable(true); vibrate.setClickable(true); vibrate.setBackground(ui.focus()); vibrate.setDefaultFocusHighlightEnabled(false);
        TextView vt = ui.text(16, ui.text); vt.setText(tr(R.string.vibrate));
        vibrate.addView(vt, new LinearLayout.LayoutParams(0, -2, 1));
        vibrateSwitch = new Switch(this); vibrateSwitch.setFocusable(false); vibrateSwitch.setClickable(false);
        vibrate.addView(vibrateSwitch);
        vibrate.setOnClickListener(v -> { alarm.vibrate = !alarm.vibrate; minorChange = true; fill(); });
        rows.addView(vibrate);
        if (!fresh) { delete = ui.row(tr(R.string.delete_alarm)); delete.setOnClickListener(v -> delete()); rows.addView(delete); Ui.summary(delete, ""); ((LinearLayout) delete).getChildAt(1).setVisibility(View.GONE); }
        View.OnFocusChangeListener f = (v, has) -> keys();
        timeRow.setOnFocusChangeListener(f); repeat.setOnFocusChangeListener(f); label.setOnFocusChangeListener(f);
        sound.setOnFocusChangeListener(f); vibrate.setOnFocusChangeListener(f);
        setContentView(l);
        fill();
        timeRow.requestFocus();
    }

    /** Keeps what was changed in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putParcelable("alarm", alarm); b.putBoolean("fresh", fresh); b.putString("typed", typed);
    }

    /** Shows how the alarm is set now. */
    private void fill() {
        time();
        Ui.summary(repeat, alarm.daysOfWeek.isRepeating() ? alarm.daysOfWeek.toString(this, AlarmsPage.order()) : tr(R.string.once));
        Ui.summary(label, alarm.label.isEmpty() ? tr(R.string.no_label) : alarm.label);
        Ui.summary(sound, soundName(alarm.alert));
        vibrateSwitch.setChecked(alarm.vibrate);
        keys();
    }

    /** Whether the clock runs to 24. */
    private boolean h24() { return DateFormat.is24HourFormat(this); }

    /** Shows the time, also while it is being typed. */
    private void time() {
        boolean h24 = h24();
        if (typed.isEmpty()) {
            int hh = h24 ? alarm.hour : (alarm.hour % 12 == 0 ? 12 : alarm.hour % 12);
            time.setText(String.format(Locale.US, h24 ? "%02d:%02d" : "%d:%02d", hh, alarm.minutes));
            time.setTextColor(ui.text);
        } else {
            String h = hourPart(), m = typed.substring(h.length());
            String hs = h.length() == 2 ? h : typed.length() > 1 || single(h) ? (h24 ? "0" + h : h) : h + "_";
            time.setText(hs + ":" + (m + "__").substring(0, 2));
            time.setTextColor(ui.text);
        }
        ampm.setText(h24 ? "" : alarm.hour < 12 ? "AM" : "PM");
    }

    /** A first digit that can't start a two digit hour is the hour on its own. */
    private boolean single(String h) { return h.charAt(0) - '0' > (h24() ? 2 : 1); }
    /** Whether there is such an hour. */
    private boolean hourOk(String h) { int v = Integer.parseInt(h); return h24() ? v <= 23 : v >= 1 && v <= 12; }
    /** Whether these can be the minutes, or the start of them. */
    private static boolean minuteOk(String m) { return m.length() <= 2 && (m.isEmpty() || m.charAt(0) <= '5'); }
    /** How many of the typed digits are the hour (1 or 2), or -1 when they can't be a time. */
    private int split(String t) {
        if (t.length() == 1) return single(t) || !h24() && t.charAt(0) == '0' ? (hourOk(t) ? 1 : -1) : 1;
        if (!single(t) && hourOk(t.substring(0, 2)) && minuteOk(t.substring(2))) return 2;
        if (hourOk(t.substring(0, 1)) && minuteOk(t.substring(1))) return 1;
        return -1;
    }
    /** The typed digits that are the hour. */
    private String hourPart() { int n = split(typed); return typed.substring(0, Math.max(1, n)); }

    /** Takes one typed digit if it can still make a time. */
    private void type(int d, boolean show) {
        String t = typed + d;
        int n = split(t);
        if (n < 0) { if (show) Toast.makeText(this, tr(R.string.not_a_time), Toast.LENGTH_SHORT).show(); return; }
        typed = t;
        String h = t.substring(0, n), m = t.substring(n);
        if (m.length() == 2) {
            int hv = Integer.parseInt(h), mv = Integer.parseInt(m);
            if (!h24()) { boolean pm = alarm.hour >= 12; hv = hv % 12 + (pm ? 12 : 0); }
            alarm.hour = hv; alarm.minutes = mv; typed = ""; majorChange = true;
        }
        if (show) time();
    }

    /** Makes the alarm so many minutes later or earlier. */
    private void step(int minutes) {
        int t = ((alarm.hour * 60 + alarm.minutes + minutes) % 1440 + 1440) % 1440;
        alarm.hour = t / 60; alarm.minutes = t % 60; typed = ""; majorChange = true;
        time();
    }

    /** Says at the bottom what the keys do on this row. */
    private void keys() {
        View f = getCurrentFocus();
        String[] mid = f == timeRow ? ui.key("0-9", tr(R.string.type_time_short)) : ui.key("OK", tr(R.string.change));
        String[] right = f == timeRow ? (h24() ? ui.key("◀▶", tr(R.string.minute_steps)) : ui.key("#", "AM/PM")) : null;
        ui.keys(keyBar, ui.key("CLR", tr(R.string.save)), mid, right);
    }

    /** Digits type the time; the other keys count when they are let go. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            if (down && e.getRepeatCount() == 0) {
                if (getCurrentFocus() != timeRow) timeRow.requestFocus();
                type(k - KeyEvent.KEYCODE_0, true);
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_POUND) {
            if (down && e.getRepeatCount() == 0 && !h24()) { alarm.hour = (alarm.hour + 12) % 24; majorChange = true; time(); }
            return true;
        }
        if (k == KeyEvent.KEYCODE_STAR) { if (!down) menu(); return true; }
        if ((k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) && getCurrentFocus() == timeRow) {
            if (down) step(k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK) {
            if (!down && !e.isCanceled()) {
                if (!typed.isEmpty()) { typed = typed.substring(0, typed.length() - 1); time(); }
                else finish();   // onPause saves
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** The star menu. */
    private void menu() {
        String[] items = fresh ? new String[]{tr(R.string.discard)} : new String[]{tr(R.string.discard), tr(R.string.delete_alarm)};
        new AlertDialog.Builder(this).setItems(items, (d, w) -> { if (w == 0) { discarded = true; finish(); } else delete(); }).show();
    }

    /** Leaving the editor in any way (CLR, Home, End, another app on top) keeps the changes. */
    @Override protected void onPause() {
        super.onPause();
        if (!discarded) save();
    }

    /** Stores the alarm and says how long it is until then. */
    private void save() {
        if (fresh) {
            fresh = false; majorChange = minorChange = false;
            AlarmInstance i = Alarms.add(this, alarm);
            if (i != null) AlarmUtils.popAlarmSetToast(this, i.getAlarmTime().getTimeInMillis());
        } else if (majorChange) {
            majorChange = minorChange = false;
            alarm.enabled = true;   // a changed time or repeat means it should ring
            AlarmInstance i = Alarms.update(this, alarm, false);
            if (i != null) AlarmUtils.popAlarmSetToast(this, i.getAlarmTime().getTimeInMillis());
        } else if (minorChange) { minorChange = false; Alarms.update(this, alarm, true); }
    }

    /** Asks, then deletes. */
    private void delete() {
        new AlertDialog.Builder(this).setMessage(tr(R.string.delete_alarm_q, time.getText() + " " + ampm.getText()))
                .setPositiveButton(tr(R.string.delete), (d, w) -> { discarded = true; if (!fresh) Alarms.delete(this, alarm); finish(); })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    // ---- the rows

    /** Asks for the days, in the order of the week here. */
    private void days() {
        List<Integer> order = AlarmsPage.order().getCalendarDays();
        String[] names = new DateFormatSymbols().getWeekdays();
        String[] items = new String[7];
        boolean[] on = new boolean[7];
        for (int i = 0; i < 7; i++) { int d = order.get(i); items[i] = names[d]; on[i] = alarm.daysOfWeek.isBitOn(d); }
        new AlertDialog.Builder(this).setTitle(tr(R.string.repeat)).setMultiChoiceItems(items, on, (d, w, c) -> on[w] = c)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    Weekdays wd = Weekdays.NONE;
                    for (int i = 0; i < 7; i++) wd = wd.setBit(order.get(i), on[i]);
                    if (!wd.equals(alarm.daysOfWeek)) { alarm.daysOfWeek = wd; majorChange = true; }
                    fill();
                })
                .setNeutralButton(tr(R.string.every_day), (d, w) -> { if (!Weekdays.ALL.equals(alarm.daysOfWeek)) { alarm.daysOfWeek = Weekdays.ALL; majorChange = true; } fill(); })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Asks for a name. */
    private void label() {
        EditText t = new EditText(this);
        t.setSingleLine(); t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        t.setText(alarm.label); t.setSelection(t.length());
        LinearLayout box = new LinearLayout(this);
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(tr(R.string.label)).setView(box)
                .setPositiveButton(android.R.string.ok, (x, w) -> { alarm.label = t.getText().toString().trim(); minorChange = true; fill(); })
                .setNegativeButton(android.R.string.cancel, null).create();
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }

    /** Asks Android for a sound. */
    private void sound() {
        Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, tr(R.string.sound))
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Alarm.NO_RINGTONE_URI.equals(alarm.alert) ? null : alarm.alert);
        try { startActivityForResult(i, SOUND); } catch (android.content.ActivityNotFoundException e) { Toast.makeText(this, tr(R.string.no_sound_picker), Toast.LENGTH_SHORT).show(); }
    }
    /** The sound that was picked. */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != SOUND || res != RESULT_OK || data == null) return;
        Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        alarm.alert = u == null ? Alarm.NO_RINGTONE_URI : u;
        minorChange = true;
        fill();
    }

    /** The name of a sound. */
    static String soundName(Uri u) {
        if (u == null || Alarm.NO_RINGTONE_URI.equals(u)) return tr(R.string.silent);
        if (android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI.equals(u)) return tr(R.string.default_sound);
        try {
            Ringtone r = RingtoneManager.getRingtone(Prefs.app(), u);
            String t = r == null ? null : r.getTitle(Prefs.app());
            return t == null ? tr(R.string.unknown_sound) : t;
        } catch (RuntimeException e) { return tr(R.string.unknown_sound); }
    }
}
