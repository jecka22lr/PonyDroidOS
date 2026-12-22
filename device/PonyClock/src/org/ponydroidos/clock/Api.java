// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.Toast;

import org.ponydroidos.clock.engine.Alarm;
import org.ponydroidos.clock.engine.AlarmInstance;
import org.ponydroidos.clock.engine.AlarmStateManager;
import org.ponydroidos.clock.engine.AlarmUtils;
import org.ponydroidos.clock.engine.Alarms;
import org.ponydroidos.clock.engine.Prefs;
import org.ponydroidos.clock.engine.Timers;
import org.ponydroidos.clock.engine.Weekdays;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Android's alarm clock requests from other apps (SET_ALARM, SHOW_ALARMS, SET_TIMER and the rest), the same rules as
 *  DeskClock's HandleApiCalls (AOSP, Apache 2.0), without voice answers. */
public class Api extends Activity {
    /** What other apps may ask a clock: set an alarm or timer, show or stop them. This is Android's own list. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        try {
            Intent i = getIntent();
            String a = i == null ? null : i.getAction();
            if (a != null) switch (a) {
                case AlarmClock.ACTION_SET_ALARM: setAlarm(i); break;
                case AlarmClock.ACTION_SHOW_ALARMS: open(Clock.TAB_ALARMS, null); break;
                case AlarmClock.ACTION_SET_TIMER: setTimer(i); break;
                case AlarmClock.ACTION_SHOW_TIMERS: open(Clock.TAB_TIMER, null); break;
                case AlarmClock.ACTION_DISMISS_ALARM: dismissAlarm(); break;
                case AlarmClock.ACTION_SNOOZE_ALARM: snoozeAlarm(); break;
                case AlarmClock.ACTION_DISMISS_TIMER: Timers.stopAllExpired(this); break;
            }
        } catch (RuntimeException e) {
            android.util.Log.e("PonyClock", "Request failed", e);
        } finally {
            finish();
        }
    }

    /** Opens a page of the clock. */
    private void open(int tab, Intent extra) {
        Intent i = extra != null ? extra : new Intent();
        startActivity(i.setClass(this, Clock.class).putExtra(Clock.EXTRA_TAB, tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Sets an alarm for another app, or opens the editor when the time is missing. */
    private void setAlarm(Intent i) {
        if (!i.hasExtra(AlarmClock.EXTRA_HOUR)) { open(Clock.TAB_ALARMS, new Intent().putExtra(Clock.EXTRA_NEW_ALARM, true)); return; }
        int hour = i.getIntExtra(AlarmClock.EXTRA_HOUR, -1), minutes = i.getIntExtra(AlarmClock.EXTRA_MINUTES, 0);
        if (hour < 0 || hour > 23 || minutes < 0 || minutes > 59) { Toast.makeText(this, tr(R.string.not_a_time), Toast.LENGTH_SHORT).show(); return; }
        boolean skipUi = i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false);
        ContentResolver cr = getContentResolver();
        String label = i.getExtras().getString(AlarmClock.EXTRA_MESSAGE, "");
        Weekdays days = days(i);
        Uri sound = sound(i, Prefs.getDefaultAlarmRingtoneUri());
        // the same alarm again just turns it on
        List<String> args = new ArrayList<>();
        StringBuilder sel = new StringBuilder(Alarm.HOUR + "=? AND " + Alarm.MINUTES + "=? AND " + Alarm.DAYS_OF_WEEK + "=?");
        args.add(String.valueOf(hour)); args.add(String.valueOf(minutes)); args.add(String.valueOf(days.getBits()));
        if (i.hasExtra(AlarmClock.EXTRA_MESSAGE)) { sel.append(" AND ").append(Alarm.LABEL).append("=?"); args.add(label == null ? "" : label); }
        List<Alarm> same = Alarm.getAlarms(cr, sel.toString(), args.toArray(new String[0]));
        AlarmInstance inst;
        Alarm alarm;
        if (!same.isEmpty()) {
            alarm = same.get(0);
            alarm.enabled = true;
            inst = Alarms.update(this, alarm, false);
        } else {
            alarm = new Alarm(hour, minutes);
            alarm.enabled = true;
            alarm.vibrate = i.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, true);
            alarm.alert = sound;
            alarm.label = label == null ? "" : label;
            alarm.daysOfWeek = days;
            alarm.deleteAfterUse = !days.isRepeating() && skipUi;
            inst = Alarms.add(this, alarm);
        }
        if (inst != null) AlarmUtils.popAlarmSetToast(this, inst.getAlarmTime().getTimeInMillis());
        if (!skipUi) open(Clock.TAB_ALARMS, new Intent().putExtra(Clock.EXTRA_ALARM_ID, alarm.id));
    }

    /** The days the other app wants. */
    private static Weekdays days(Intent i) {
        if (!i.hasExtra(AlarmClock.EXTRA_DAYS)) return Weekdays.NONE;
        ArrayList<Integer> l = i.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS);
        if (l != null) { int[] d = new int[l.size()]; for (int k = 0; k < d.length; k++) d[k] = l.get(k); return Weekdays.fromCalendarDays(d); }
        int[] d = i.getIntArrayExtra(AlarmClock.EXTRA_DAYS);
        return d == null ? Weekdays.NONE : Weekdays.fromCalendarDays(d);
    }
    /** The sound the other app wants. */
    private static Uri sound(Intent i, Uri def) {
        String s = i.getStringExtra(AlarmClock.EXTRA_RINGTONE);
        if (s == null) return def;
        if (AlarmClock.VALUE_RINGTONE_SILENT.equals(s) || s.isEmpty()) return Alarm.NO_RINGTONE_URI;
        return Uri.parse(s);
    }

    /** Sets a timer for another app, or opens the page when the length is missing. */
    private void setTimer(Intent i) {
        if (!i.hasExtra(AlarmClock.EXTRA_LENGTH)) { open(Clock.TAB_TIMER, new Intent().putExtra(Clock.EXTRA_NEW_TIMER, true)); return; }
        long ms = 1000L * i.getIntExtra(AlarmClock.EXTRA_LENGTH, 0);
        if (ms < 1000 || ms > Timers.MAX) { Toast.makeText(this, tr(R.string.bad_timer), Toast.LENGTH_SHORT).show(); return; }
        String label = i.getExtras().getString(AlarmClock.EXTRA_MESSAGE, "");
        Timers.Timer t = null;
        for (Timers.Timer x : Timers.all()) if (x.state == Timers.RESET && x.length == ms && x.label.equals(label == null ? "" : label)) { t = x; break; }
        if (t == null) t = Timers.add(this, ms, label);
        Timers.start(this, t.id);
        Toast.makeText(this, tr(R.string.timer_started, Timers.format(ms)), Toast.LENGTH_SHORT).show();
        if (!i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)) open(Clock.TAB_TIMER, null);
    }

    /** Stops a ringing or snoozed alarm, or skips the next one if it is within a day. */
    private void dismissAlarm() {
        List<AlarmInstance> l = AlarmInstance.getInstances(getContentResolver(), AlarmInstance.ALARM_STATE + "<" + AlarmInstance.MISSED_STATE);
        AlarmInstance first = null;
        for (AlarmInstance x : l) if (first == null || x.getAlarmTime().before(first.getAlarmTime())) first = x;
        if (first == null) { Toast.makeText(this, tr(R.string.no_alarm_on), Toast.LENGTH_SHORT).show(); return; }
        if (first.mAlarmState == AlarmInstance.FIRED_STATE || first.mAlarmState == AlarmInstance.SNOOZE_STATE)
            AlarmStateManager.deleteInstanceAndUpdateParent(this, first);
        else if (first.getAlarmTime().getTimeInMillis() - System.currentTimeMillis() < 24 * 3600000L) AlarmStateManager.setPreDismissState(this, first);
        else open(Clock.TAB_ALARMS, null);
    }
    /** Lets the ringing alarm sleep on. */
    private void snoozeAlarm() {
        for (AlarmInstance x : AlarmInstance.getInstancesByState(getContentResolver(), AlarmInstance.FIRED_STATE))
            AlarmStateManager.setSnoozeState(this, x, true);
    }
}
