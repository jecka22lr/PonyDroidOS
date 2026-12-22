// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.CalendarContract;
import android.provider.CalendarContract.CalendarAlerts;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;

/** Reminders. Android's calendar storage wakes us with EVENT_REMINDER when an alarm is due; we post a notification for each
 *  alert that came due and mark it fired. Snooze adds a new alert row and an alarm of our own; dismiss marks it done.
 *  No service: everything happens in this receiver (goAsync for the database work). */
public class Alerts extends BroadcastReceiver {
    static final String TAG = "PonyCalendar";
    static final String CHANNEL = "reminders";
    static final String SNOOZE = "org.ponydroidos.calendar.SNOOZE", DISMISS = "org.ponydroidos.calendar.DISMISS", WAKE = "org.ponydroidos.calendar.SNOOZED";

    /** A reminder is due, or was snoozed or swept away. Works on a thread of its own. */
    @Override public void onReceive(Context c, Intent i) {
        final String a = i.getAction();
        if (a == null) return;
        final PendingResult r = goAsync();
        new Thread(() -> {
            try {
                if (CalendarContract.ACTION_EVENT_REMINDER.equals(a) || WAKE.equals(a)) fire(c);
                else if (SNOOZE.equals(a)) snooze(c, i.getLongExtra("alert", -1), i.getLongExtra("event", -1), i.getLongExtra("begin", 0), i.getLongExtra("end", 0));
                else if (DISMISS.equals(a)) dismiss(c, i.getLongExtra("alert", -1));
            } catch (RuntimeException e) { Log.w(TAG, "alert " + a, e); }
            finally { r.finish(); }
        }, "PonyCalendarAlert").start();
    }

    private static final String[] P = {CalendarAlerts._ID, CalendarAlerts.EVENT_ID, CalendarAlerts.BEGIN, CalendarAlerts.END, CalendarAlerts.ALARM_TIME,
            CalendarAlerts.STATE, CalendarAlerts.TITLE, CalendarAlerts.EVENT_LOCATION, CalendarAlerts.ALL_DAY};

    /** Every alert that is due and not dismissed. New ones ring; ones we already showed stay as they are. */
    static void fire(Context c) {
        long now = System.currentTimeMillis();
        SharedPreferences sp = Cal.prefs(c);
        ArrayList<String> posted = new ArrayList<>(Arrays.asList(sp.getString("posted", "").split(",")));
        posted.remove("");
        NotificationManager nm = channel(c);
        String sel = "(" + CalendarAlerts.STATE + "=" + CalendarAlerts.STATE_SCHEDULED + " OR " + CalendarAlerts.STATE + "=" + CalendarAlerts.STATE_FIRED + ") AND "
                + CalendarAlerts.ALARM_TIME + "<=? AND " + CalendarAlerts.ALARM_TIME + ">? AND " + CalendarAlerts.END + ">?";
        try (Cursor q = c.getContentResolver().query(CalendarAlerts.CONTENT_URI, P, sel,
                new String[]{String.valueOf(now + 1000), String.valueOf(now - 86400_000L), String.valueOf(now - 3600_000L)}, CalendarAlerts.ALARM_TIME)) {
            while (q != null && q.moveToNext()) {
                long id = q.getLong(0), ev = q.getLong(1), begin = q.getLong(2), end = q.getLong(3);
                if (q.getInt(5) == CalendarAlerts.STATE_SCHEDULED) setState(c, id, CalendarAlerts.STATE_FIRED);
                if (posted.contains(String.valueOf(id))) continue;
                post(c, nm, id, ev, begin, end, q.getString(6), q.getString(7), q.getInt(8) != 0);
                posted.add(String.valueOf(id));
            }
        } catch (SecurityException e) { Log.w(TAG, "no calendar permission"); return; }
        while (posted.size() > 60) posted.remove(0);
        sp.edit().putString("posted", String.join(",", posted)).apply();
    }

    /** The kind of notification for reminders. */
    static NotificationManager channel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, tr(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true); ch.enableLights(true);
            nm.createNotificationChannel(ch);
        }
        return nm;
    }

    /** Shows one reminder. */
    private static void post(Context c, NotificationManager nm, long alert, long ev, long begin, long end, String title, String where, boolean allDay) {
        int nid = (int) (alert & 0x7fffffff);
        String when = Cal.when(c, begin, end, allDay, !sameDay(begin, allDay));
        if (where != null && !where.trim().isEmpty()) when += "  ·  " + where.trim();
        Intent open = EventActivity.view(c, ev, begin, end).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent sn = new Intent(SNOOZE).setClass(c, Alerts.class).putExtra("alert", alert).putExtra("event", ev).putExtra("begin", begin).putExtra("end", end);
        Intent dm = new Intent(DISMISS).setClass(c, Alerts.class).putExtra("alert", alert);
        PendingIntent dismiss = PendingIntent.getBroadcast(c, nid * 2 + 1, dm, f);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify).setColor(Cal.accent(c))
                .setContentTitle(title == null || title.isEmpty() ? tr(R.string.no_title) : title).setContentText(when)
                .setCategory(Notification.CATEGORY_EVENT).setWhen(begin).setShowWhen(false)
                .setContentIntent(PendingIntent.getActivity(c, nid, open, f)).setDeleteIntent(dismiss).setAutoCancel(true)
                .addAction(new Notification.Action.Builder(null, tr(R.string.snooze), PendingIntent.getBroadcast(c, nid * 2, sn, f)).build())
                .addAction(new Notification.Action.Builder(null, tr(R.string.dismiss), dismiss).build())
                .build();
        nm.notify(nid, n);
    }
    /** Whether that is today. */
    private static boolean sameDay(long t, boolean allDay) {
        if (allDay) return false;
        return java.time.Instant.ofEpochMilli(t).atZone(Cal.zone()).toLocalDate().equals(java.time.LocalDate.now());
    }

    /** Tells Android's calendar that a reminder was shown or is done with. */
    private static void setState(Context c, long alert, int state) {
        ContentValues v = new ContentValues(); v.put(CalendarAlerts.STATE, state);
        c.getContentResolver().update(ContentUris.withAppendedId(CalendarAlerts.CONTENT_URI, alert), v, null, null);
    }

    /** Done with this reminder. */
    static void dismiss(Context c, long alert) {
        if (alert < 0) return;
        setState(c, alert, CalendarAlerts.STATE_DISMISSED);
        c.getSystemService(NotificationManager.class).cancel((int) (alert & 0x7fffffff));
    }

    /** A new alert row a few minutes on; Android's storage keeps it over a restart, our own alarm wakes us on time. */
    static void snooze(Context c, long alert, long ev, long begin, long end) {
        dismiss(c, alert);
        if (ev < 0) return;
        long now = System.currentTimeMillis(), at = now + Cal.num(c, "snooze", 5) * 60_000L;
        ContentValues v = new ContentValues();
        v.put(CalendarAlerts.EVENT_ID, ev); v.put(CalendarAlerts.BEGIN, begin); v.put(CalendarAlerts.END, end);
        v.put(CalendarAlerts.ALARM_TIME, at); v.put(CalendarAlerts.CREATION_TIME, now); v.put(CalendarAlerts.RECEIVED_TIME, 0);
        v.put(CalendarAlerts.NOTIFY_TIME, 0); v.put(CalendarAlerts.STATE, CalendarAlerts.STATE_SCHEDULED); v.put(CalendarAlerts.MINUTES, 0);
        c.getContentResolver().insert(CalendarAlerts.CONTENT_URI, v);
        Intent w = new Intent(WAKE).setClass(c, Alerts.class).setData(android.net.Uri.parse("ponycalendar://snooze/" + at));   // one alarm per snooze
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, w, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }
}
