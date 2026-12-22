// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;

import org.ponydroidos.clock.Clock;
import org.ponydroidos.clock.R;
import org.ponydroidos.clock.Ring;

import java.util.ArrayList;
import java.util.List;

/** Timers. While one runs, an exact alarm of the system waits for its end and a notification counts down by itself: nothing of
 *  ours runs. Only a timer that has gone off starts TimerService, which rings until it is stopped. */
public final class Timers {
    public static final int RESET = 0, RUNNING = 1, PAUSED = 2, EXPIRED = 3;
    public static final long MAX = (99 * 3600 + 59 * 60 + 59) * 1000L;
    static final int NOTIFICATION_ID = Integer.MAX_VALUE - 2, FIRING_ID = Integer.MAX_VALUE - 3;
    public static final String ACTION_EXPIRED = "org.ponydroidos.clock.TIMER_EXPIRED", ACTION_TOGGLE = "org.ponydroidos.clock.TIMER_TOGGLE",
            ACTION_RESET = "org.ponydroidos.clock.TIMER_RESET", ACTION_MINUTE = "org.ponydroidos.clock.TIMER_ADD_MINUTE",
            ACTION_STOP_ALL = "org.ponydroidos.clock.TIMER_STOP_ALL", EXTRA_ID = "timer_id";

    /** One timer. remaining counts for reset and paused ones, end (uptime) and endWall for running and expired ones. */
    public static final class Timer {
        public int id, state;
        public long length, remaining, end, endWall;
        public String label = "";

        /** What is left now, negative once it went off. */
        public long left() { return state == RUNNING || state == EXPIRED ? end - SystemClock.elapsedRealtime() : remaining; }

        /** A timer as one line of text. */
        String save() { return id + "|" + state + "|" + length + "|" + remaining + "|" + end + "|" + endWall + "|" + Uri.encode(label); }
        /** A timer back from such a line. */
        static Timer load(String s) {
            String[] p = s.split("\\|", -1);
            Timer t = new Timer();
            t.id = Integer.parseInt(p[0]); t.state = Integer.parseInt(p[1]); t.length = Long.parseLong(p[2]); t.remaining = Long.parseLong(p[3]);
            t.end = Long.parseLong(p[4]); t.endWall = Long.parseLong(p[5]); t.label = Uri.decode(p[6]);
            return t;
        }
    }

    /** Only functions, nothing to make. */
    private Timers() {}

    /** All timers. */
    public static synchronized List<Timer> all() {
        List<Timer> l = new ArrayList<>();
        for (String s : Prefs.sp().getString("timers", "").split(";")) {
            s = s.trim(); if (s.isEmpty()) continue;
            try { l.add(Timer.load(s)); } catch (RuntimeException e) { LogUtils.e("Bad timer [" + s + "]", e); }
        }
        return l;
    }
    /** Stores them. */
    private static synchronized void save(List<Timer> l) {
        StringBuilder b = new StringBuilder();
        for (Timer t : l) b.append(t.save()).append(';');
        Prefs.sp().edit().putString("timers", b.toString()).commit();
    }
    /** A timer by its number, or null. */
    public static Timer get(int id) {
        for (Timer t : all()) if (t.id == id) return t;
        return null;
    }
    /** Stores one timer and tells everybody. */
    private static void put(Context c, Timer t) {
        List<Timer> l = all();
        boolean found = false;
        for (int i = 0; i < l.size(); i++) if (l.get(i).id == t.id) { l.set(i, t); found = true; }
        if (!found) l.add(t);
        save(l);
        changed(c);
    }

    /** Makes a timer. */
    public static Timer add(Context c, long length, String label) {
        Timer t = new Timer();
        int id = Prefs.sp().getInt("timer_next", 1);
        Prefs.sp().edit().putInt("timer_next", id + 1).apply();
        t.id = id; t.length = Math.min(MAX, length); t.remaining = t.length; t.label = label == null ? "" : label;
        put(c, t);
        return t;
    }
    /** Deletes a timer. */
    public static void delete(Context c, int id) {
        List<Timer> l = all();
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id == id) l.remove(i);
        cancel(c, id);
        save(l);
        changed(c);
    }
    /** Names a timer. */
    public static void setLabel(Context c, int id, String label) {
        Timer t = get(id);
        if (t != null) { t.label = label; put(c, t); }
    }

    /** Starts a timer. Android wakes us at its end, nothing has to run meanwhile. */
    public static void start(Context c, int id) {
        Timer t = get(id);
        if (t == null || t.state == RUNNING) return;
        if (t.state == EXPIRED || t.remaining <= 0) t.remaining = t.length;
        t.state = RUNNING; t.end = SystemClock.elapsedRealtime() + t.remaining; t.endWall = System.currentTimeMillis() + t.remaining;
        put(c, t);
    }
    /** Pauses a timer. */
    public static void pause(Context c, int id) {
        Timer t = get(id);
        if (t == null || t.state != RUNNING) return;
        t.remaining = Math.max(0, t.left()); t.state = PAUSED;
        put(c, t);
    }
    /** Starts, pauses or resets a timer, whichever fits. */
    public static void toggle(Context c, int id) {
        Timer t = get(id);
        if (t == null) return;
        if (t.state == RUNNING) pause(c, id); else if (t.state == EXPIRED) reset(c, id); else start(c, id);
    }
    /** Back to its full length. */
    public static void reset(Context c, int id) {
        Timer t = get(id);
        if (t == null) return;
        t.state = RESET; t.remaining = t.length;
        put(c, t);
    }
    /** One more minute: also brings a timer that went off back to life. */
    public static void addMinute(Context c, int id) {
        Timer t = get(id);
        if (t == null) return;
        if (t.state == EXPIRED) { t.state = RUNNING; t.end = SystemClock.elapsedRealtime() + 60000; t.endWall = System.currentTimeMillis() + 60000; }
        else if (t.state == RUNNING) { t.end = Math.min(t.end + 60000, SystemClock.elapsedRealtime() + MAX); t.endWall = t.endWall + 60000; }
        else t.remaining = Math.min(MAX, t.remaining + 60000);
        put(c, t);
    }
    /** Stops all that ring. */
    public static void stopAllExpired(Context c) {
        for (Timer t : all()) if (t.state == EXPIRED) { t.state = RESET; t.remaining = t.length; putQuiet(t); }
        changed(c);
    }
    /** Stores one timer without telling anybody. */
    private static void putQuiet(Timer t) {
        List<Timer> l = all();
        for (int i = 0; i < l.size(); i++) if (l.get(i).id == t.id) l.set(i, t);
        save(l);
    }

    /** The system alarm for a running timer went off (or one is late after a reboot). */
    public static void expire(Context c, int id) {
        Timer t = get(id);
        if (t == null || t.state != RUNNING) return;
        if (t.left() > 1000) { changed(c); return; }   // moved on meanwhile: just schedule again
        t.state = EXPIRED;
        putQuiet(t);
        changed(c);
    }

    /** The timers that ended. */
    public static List<Timer> expired() {
        List<Timer> l = new ArrayList<>();
        for (Timer t : all()) if (t.state == EXPIRED) l.add(t);
        return l;
    }

    /** After a restart the time left is worked out from the date and time. */
    static void afterReboot(Context c) {
        for (Timer t : all()) {
            if (t.state != RUNNING && t.state != EXPIRED) continue;
            long left = t.endWall - System.currentTimeMillis();
            t.end = SystemClock.elapsedRealtime() + left;
            if (t.state == RUNNING && left <= 0) t.state = EXPIRED;
            putQuiet(t);
        }
        changed(c);
    }

    /** After every change: system alarms, the ringing service, the notification and the screens. */
    static void changed(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        boolean ringing = false;
        for (Timer t : all()) {
            if (t.state == RUNNING) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.end, expiry(c, t.id, 0));
            } else cancel(c, t.id);
            if (t.state == EXPIRED) ringing = true;
        }
        if (ringing) c.startForegroundService(new Intent(c, TimerService.class));
        else if (TimerService.sRunning) c.startService(new Intent(c, TimerService.class).setAction(TimerService.ACTION_QUIT));
        refresh(c);
        c.sendBroadcast(new Intent(Clock.ACTION_CHANGED).setPackage(c.getPackageName()));
    }
    /** Cancels the plan for its end. */
    private static void cancel(Context c, int id) {
        PendingIntent p = expiry(c, id, PendingIntent.FLAG_NO_CREATE);
        if (p != null) { c.getSystemService(AlarmManager.class).cancel(p); p.cancel(); }
    }
    /** The plan for its end. */
    private static PendingIntent expiry(Context c, int id, int flags) {
        return PendingIntent.getBroadcast(c, id, new Intent(ACTION_EXPIRED, Uri.parse("timer:" + id)).setClass(c, ClockReceiver.class)
                .putExtra(EXTRA_ID, id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), flags | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** A button in the notification. */
    static PendingIntent action(Context c, String action, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(action, Uri.parse("timer:" + id)).setClass(c, ClockReceiver.class).putExtra(EXTRA_ID, id),
                PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** The countdown notification for the running or paused timer that ends first. */
    public static void refresh(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Timer first = null; int running = 0, active = 0;
        for (Timer t : all()) {
            if (t.state != RUNNING && t.state != PAUSED) continue;
            active++;
            if (t.state == RUNNING) running++;
            if (first == null || t.state == RUNNING && (first.state != RUNNING || t.end < first.end)) first = t;
        }
        if (first == null) { nm.cancel(NOTIFICATION_ID); return; }
        NotificationUtils.createChannel(c, NotificationUtils.TIMER_MODEL_NOTIFICATION_CHANNEL_ID);
        Notification.Builder b = new Notification.Builder(c, NotificationUtils.TIMER_MODEL_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_timer).setColor(Prefs.accent(c)).setOngoing(true).setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setLocalOnly(true)
                .setContentTitle(first.label.isEmpty() ? tr(R.string.timer) : first.label)
                .setContentIntent(PendingIntent.getActivity(c, 2, new Intent(c, Clock.class).putExtra(Clock.EXTRA_TAB, Clock.TAB_TIMER)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT));
        if (first.state == RUNNING) b.setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true).setWhen(first.endWall);
        else b.setShowWhen(false).setContentText(tr(R.string.paused_at, format(first.remaining)));
        if (active > 1) b.setSubText(tr(R.string.n_timers, active));
        b.addAction(new Notification.Action.Builder(null, tr(first.state == RUNNING ? R.string.pause : R.string.resume), action(c, ACTION_TOGGLE, first.id)).build());
        if (first.state == RUNNING) b.addAction(new Notification.Action.Builder(null, tr(R.string.plus_minute), action(c, ACTION_MINUTE, first.id)).build());
        b.addAction(new Notification.Action.Builder(null, tr(R.string.reset), action(c, ACTION_RESET, first.id)).build());
        nm.notify(NOTIFICATION_ID, b.build());
    }

    /** The notification of TimerService while timers ring, with the ringing screen as its full screen part. */
    static Notification firing(Context c) {
        List<Timer> l = expired();
        NotificationUtils.createChannel(c, NotificationUtils.FIRING_NOTIFICATION_CHANNEL_ID);
        String title = l.size() == 1 ? (l.get(0).label.isEmpty() ? tr(R.string.times_up) : l.get(0).label) : tr(R.string.n_timers_up, l.size());
        Intent ring = new Intent(c, Ring.class).putExtra(Ring.EXTRA_TIMER, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent full = PendingIntent.getActivity(c, 3, ring, PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(c, NotificationUtils.FIRING_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_timer).setColor(Prefs.accent(c)).setOngoing(true).setAutoCancel(false)
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setLocalOnly(true)
                .setPriority(Notification.PRIORITY_HIGH).setOnlyAlertOnce(true).setContentTitle(title).setContentText(tr(R.string.timer_done))
                .setContentIntent(full).setFullScreenIntent(full, true)
                .addAction(new Notification.Action.Builder(null, tr(R.string.stop), action(c, ACTION_STOP_ALL, 0)).build());
        if (l.size() == 1) b.addAction(new Notification.Action.Builder(null, tr(R.string.plus_minute), action(c, ACTION_MINUTE, l.get(0).id)).build());
        return b.build();
    }

    /** 1:02:03 or 02:03. */
    public static String format(long ms) {
        boolean neg = ms < 0;
        long s = (Math.abs(ms) + (neg ? 0 : 999)) / 1000;
        long h = s / 3600, m = s / 60 % 60; s %= 60;
        String r = h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s) : String.format(java.util.Locale.US, "%02d:%02d", m, s);
        return neg ? "−" + r : r;
    }
}
