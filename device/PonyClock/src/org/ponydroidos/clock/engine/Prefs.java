// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.net.Uri;
import android.provider.Settings;
import android.view.ContextThemeWrapper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** The settings, in one small file. Stands in for DeskClock's DataModel and SettingsDAO, which pulled in androidx. Kept in the
 *  device protected storage like the alarms, so alarms ring right after a reboot, before the PIN. */
public final class Prefs {
    public static final String SNOOZE = "snooze_duration", SILENCE = "auto_silence", CRESCENDO = "alarm_crescendo_duration",
            ALARM_SOUND = "default_alarm_ringtone_uri", KEYS = "side_keys", FLIP = "flip_action",
            TIMER_SOUND = "timer_ringtone", TIMER_CRESCENDO = "timer_crescendo_duration", TIMER_VIBRATE = "timer_vibrate",
            CITIES = "cities", TAB = "tab";
    /** What the side, volume and # keys or turning the phone over do to a ringing alarm. */
    public static final int DO_NOTHING = 0, DO_SNOOZE = 1, DO_DISMISS = 2;

    private static Context sApp;
    private static SharedPreferences sSp;

    /** The settings, and what Android's alarm code wants to know from them. */
    private Prefs() {}

    /** Called by the provider, which Android creates before anything else of ours runs. */
    public static synchronized void init(Context c) {
        if (sApp != null) return;
        sApp = c.getApplicationContext();
        Context d = sApp.createDeviceProtectedStorageContext();
        d.moveSharedPreferencesFrom(sApp, "clock");
        sSp = d.getSharedPreferences("clock", 0);
    }

    /** The settings. */
    public static SharedPreferences sp() { return sSp; }
    /** The app. */
    public static Context app() { return sApp; }

    /** A number from the settings, which keep them as text. */
    private static int num(String key, String def) {
        try { return Integer.parseInt(sSp.getString(key, def)); } catch (RuntimeException e) { return Integer.parseInt(def); }
    }

    /** The time now. */
    public static Calendar getCalendar() { return Calendar.getInstance(); }

    /** Tells the AlarmManager callbacks that are still wanted from ones left over from before a reboot or time change. */
    public static int getGlobalIntentId() { return sSp.getInt("intent_id", -1); }
    /** A new mark, so older plans can be told apart. */
    public static void updateGlobalIntentId() { sSp.edit().putInt("intent_id", getGlobalIntentId() + 1).commit(); }

    /** Minutes an alarm rings before it counts as missed, -1 = until stopped. */
    public static int getAlarmTimeout() { return num(SILENCE, "10"); }
    /** How many minutes to sleep on. */
    public static int getSnoozeLength() { return num(SNOOZE, "10"); }
    /** How long an alarm gets louder. */
    public static long getAlarmCrescendoDuration() { return num(CRESCENDO, "0") * 1000L; }
    /** How long a timer gets louder. */
    public static long getTimerCrescendoDuration() { return num(TIMER_CRESCENDO, "0") * 1000L; }
    /** What the other keys do while it rings. */
    public static int getKeyAction() { return num(KEYS, "1"); }
    /** Off by default: it needs the accelerometer, which only runs while the alarm screen is up. */
    public static int getFlipAction() { return num(FLIP, "0"); }
    /** Whether timers vibrate. */
    public static boolean getTimerVibrate() { return sSp.getBoolean(TIMER_VIBRATE, false); }

    /** The sound for new alarms. */
    public static Uri getDefaultAlarmRingtoneUri() {
        String s = sSp.getString(ALARM_SOUND, null);
        return s == null ? Settings.System.DEFAULT_ALARM_ALERT_URI : s.isEmpty() ? Alarm.NO_RINGTONE_URI : Uri.parse(s);
    }
    /** Sets the sound for new alarms. */
    public static void setDefaultAlarmRingtoneUri(Uri u) {
        sSp.edit().putString(ALARM_SOUND, u == null || Alarm.NO_RINGTONE_URI.equals(u) ? "" : u.toString()).apply();
    }
    /** The timer's own sound unless one was picked. */
    public static Uri getTimerRingtoneUri() {
        String s = sSp.getString(TIMER_SOUND, null);
        return s == null ? Uri.parse("android.resource://" + sApp.getPackageName() + "/" + org.ponydroidos.clock.R.raw.timer_expire)
                : s.isEmpty() ? Alarm.NO_RINGTONE_URI : Uri.parse(s);
    }
    /** Sets the sound for timers. */
    public static void setTimerRingtoneUri(Uri u) {
        sSp.edit().putString(TIMER_SOUND, u == null || Alarm.NO_RINGTONE_URI.equals(u) ? "" : u.toString()).apply();
    }

    /** World clock: time zone ids, in the order they were added. */
    public static List<String> getCities() {
        List<String> l = new ArrayList<>();
        for (String s : sSp.getString(CITIES, "").split(",")) if (!s.isEmpty()) l.add(s);
        return l;
    }
    /** Stores the cities. */
    public static void setCities(List<String> l) { sSp.edit().putString(CITIES, String.join(",", l)).apply(); }

    /** After a reboot the running stopwatch and timers have lost their uptime base. */
    public static void updateAfterReboot() { Timers.afterReboot(sApp); Stopwatch.afterReboot(sApp); }
    /** Nothing to do: the timers don't go by the date and time. */
    public static void updateAfterTimeSet() { }
    /** Notifications are gone after an update of the app. */
    public static void updateAllNotifications() { Timers.changed(sApp); Stopwatch.refresh(sApp); }

    /** The theme's accent colour, also for notifications, so they follow Kisekae. */
    public static int accent(Context c) {
        TypedArray a = new ContextThemeWrapper(c, android.R.style.Theme_DeviceDefault_DayNight).obtainStyledAttributes(new int[]{android.R.attr.colorAccent});
        int r = a.getColor(0, 0xFF607D8B); a.recycle(); return r;
    }
}
