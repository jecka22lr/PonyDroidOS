// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.ponydroidos.clock.Clock;
import org.ponydroidos.clock.R;

import java.util.ArrayList;
import java.util.List;

/** The stopwatch. No service: while it runs, a notification counts by itself (a chronometer) and nothing of ours wakes up. */
public final class Stopwatch {
    public static final int RESET = 0, RUNNING = 1, PAUSED = 2;
    static final int NOTIFICATION_ID = Integer.MAX_VALUE - 1;
    public static final String ACTION_TOGGLE = "org.ponydroidos.clock.STOPWATCH_TOGGLE", ACTION_LAP = "org.ponydroidos.clock.STOPWATCH_LAP",
            ACTION_RESET = "org.ponydroidos.clock.STOPWATCH_RESET";

    /** Only functions, nothing to make. */
    private Stopwatch() {}

    /** Where the stopwatch is kept. */
    private static SharedPreferences sp() { return Prefs.sp(); }
    /** Whether it is reset, runs or is paused. */
    public static int state() { return sp().getInt("sw_state", RESET); }

    /** Time on the stopwatch in ms. */
    public static long total() {
        long acc = sp().getLong("sw_acc", 0);
        return state() == RUNNING ? acc + SystemClock.elapsedRealtime() - sp().getLong("sw_start", 0) : acc;
    }

    /** Starts it. Only the start is stored, so nothing has to run meanwhile. */
    public static void start(Context c) {
        if (state() == RUNNING) return;
        sp().edit().putInt("sw_state", RUNNING).putLong("sw_start", SystemClock.elapsedRealtime())
                .putLong("sw_wall", System.currentTimeMillis()).commit();
        refresh(c);
    }
    /** Pauses it. */
    public static void pause(Context c) {
        if (state() != RUNNING) return;
        sp().edit().putLong("sw_acc", total()).putInt("sw_state", PAUSED).commit();
        refresh(c);
    }
    /** Starts or pauses it. */
    public static void toggle(Context c) { if (state() == RUNNING) pause(c); else start(c); }
    /** Back to zero. */
    public static void reset(Context c) {
        sp().edit().putInt("sw_state", RESET).putLong("sw_acc", 0).putString("sw_laps", "").commit();
        refresh(c);
    }

    /** Laps as the total time at each press, oldest first. */
    public static List<Long> laps() {
        List<Long> l = new ArrayList<>();
        for (String s : sp().getString("sw_laps", "").split(",")) if (!s.isEmpty()) l.add(Long.parseLong(s));
        return l;
    }
    /** Notes a lap, up to 99. */
    public static void lap(Context c) {
        if (state() != RUNNING) return;
        List<Long> l = laps();
        if (l.size() >= 99) return;
        String s = sp().getString("sw_laps", "");
        sp().edit().putString("sw_laps", (s.isEmpty() ? "" : s + ",") + total()).commit();
        refresh(c);
    }

    /** After a restart the running time is worked out from the date and time. */
    static void afterReboot(Context c) {
        if (state() == RUNNING) {   // the uptime started over: carry the time over by the wall clock
            long ran = Math.max(0, System.currentTimeMillis() - sp().getLong("sw_wall", System.currentTimeMillis()));
            sp().edit().putLong("sw_acc", sp().getLong("sw_acc", 0) + ran).putLong("sw_start", SystemClock.elapsedRealtime())
                    .putLong("sw_wall", System.currentTimeMillis()).commit();
        }
        refresh(c);
    }

    /** Shows or removes the notification. */
    public static void refresh(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int st = state();
        if (st == RESET) { nm.cancel(NOTIFICATION_ID); return; }
        NotificationUtils.createChannel(c, NotificationUtils.STOPWATCH_NOTIFICATION_CHANNEL_ID);
        long t = total();
        Notification.Builder b = new Notification.Builder(c, NotificationUtils.STOPWATCH_NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_stopwatch).setColor(Prefs.accent(c)).setOngoing(true).setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PUBLIC).setLocalOnly(true)
                .setContentTitle(tr(R.string.stopwatch))
                .setContentIntent(PendingIntent.getActivity(c, 1, new Intent(c, Clock.class).putExtra(Clock.EXTRA_TAB, Clock.TAB_STOPWATCH)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT));
        if (st == RUNNING) b.setUsesChronometer(true).setShowWhen(true).setWhen(System.currentTimeMillis() - t);
        else b.setShowWhen(false).setContentText(tr(R.string.paused_at, format(t, false)));
        b.addAction(new Notification.Action.Builder(null, tr(st == RUNNING ? R.string.pause : R.string.resume), broadcast(c, ACTION_TOGGLE)).build());
        if (st == RUNNING) b.addAction(new Notification.Action.Builder(null, tr(R.string.lap), broadcast(c, ACTION_LAP)).build());
        else b.addAction(new Notification.Action.Builder(null, tr(R.string.reset), broadcast(c, ACTION_RESET)).build());
        int n = laps().size();
        if (n > 0 && st == RUNNING) b.setSubText(tr(R.string.lap_n, n + 1));
        nm.notify(NOTIFICATION_ID, b.build());
    }

    /** A button in the notification. */
    private static PendingIntent broadcast(Context c, String action) {
        return PendingIntent.getBroadcast(c, 0, new Intent(action).setClass(c, ClockReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** 1:02:03.45, 02:03.45, or without hundredths. */
    public static String format(long ms, boolean hundredths) {
        long h = ms / 3600000, m = ms / 60000 % 60, s = ms / 1000 % 60, cs = ms / 10 % 100;
        String r = h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s) : String.format(java.util.Locale.US, "%02d:%02d", m, s);
        return hundredths ? r + String.format(java.util.Locale.US, ".%02d", cs) : r;
    }
}
