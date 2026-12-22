// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import android.content.ContentResolver;
import android.content.Context;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Adding, changing and removing alarms, the same steps as DeskClock's AlarmUpdateHandler (AOSP, Apache 2.0) without its
 *  snackbars. Runs on the caller's thread: the database is tiny. */
public final class Alarms {
    /** What our screens may do with alarms, on top of Android's own alarm code. */
    private Alarms() {}

    /** Every alarm, sorted by time of day. */
    public static List<Alarm> all(Context c) {
        List<Alarm> l = Alarm.getAlarms(c.getContentResolver(), null);
        return l == null ? new ArrayList<>() : l;
    }

    /** Saves a new alarm. Returns the instance that will ring, or null when it is off. */
    public static AlarmInstance add(Context c, Alarm alarm) {
        Alarm a = Alarm.addAlarm(c.getContentResolver(), alarm);
        alarm.id = a.id;
        return a.enabled ? setup(c, a) : null;
    }

    /** Saves a changed alarm. minor: only label, sound or vibration changed, so a snoozed alarm stays snoozed. */
    public static AlarmInstance update(Context c, Alarm alarm, boolean minor) {
        ContentResolver cr = c.getContentResolver();
        Alarm.updateAlarm(cr, alarm);
        if (minor) {
            for (AlarmInstance i : AlarmInstance.getInstancesByAlarmId(cr, alarm.id)) {
                AlarmInstance n = new AlarmInstance(i);
                n.mVibrate = alarm.vibrate; n.mRingtone = alarm.alert; n.mLabel = alarm.label;
                AlarmInstance.updateInstance(cr, n);
                AlarmNotifications.updateNotification(c, n);
            }
            return null;
        }
        AlarmStateManager.deleteAllInstances(c, alarm.id);
        return alarm.enabled ? setup(c, alarm) : null;
    }

    /** Deletes an alarm with everything that was planned for it. */
    public static void delete(Context c, Alarm alarm) {
        AlarmStateManager.deleteAllInstances(c, alarm.id);
        Alarm.deleteAlarm(c.getContentResolver(), alarm.id);
    }

    /** Plans the next time it rings. */
    private static AlarmInstance setup(Context c, Alarm alarm) {
        AlarmInstance i = alarm.createInstanceAfter(Calendar.getInstance());
        i = AlarmInstance.addInstance(c.getContentResolver(), i);
        AlarmStateManager.registerInstance(c, i, true);
        return i;
    }
}
