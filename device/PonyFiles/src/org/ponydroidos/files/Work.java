// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** Keeps a job going while the app is closed. It only runs while there is one. */
public class Work extends Service {
    /** The screen that shows how far the work is. */
    interface Watcher { void onWork(Job j); }
    static volatile Job job;
    static Watcher watcher;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock awake;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Job j = job; if (j == null) return;
            if (watcher != null) watcher.onWork(j);
            if (j.over) { job = null; if (awake != null) awake.release(); awake = null; stopForeground(true); if (watcher == null) result(j); stopSelf(); return; }
            getSystemService(NotificationManager.class).notify(1, note(j));
            main.postDelayed(this, 500);
        }
    };

    /** False when another one is still going. */
    static boolean start(Context c, Job j) {
        if (job != null) return false;
        job = j; c.startForegroundService(new Intent(c, Work.class)); return true;
    }
    /** "Copying", "Moving" and so on. */
    static String title(Job j) { return tr(new int[]{R.string.copying, R.string.moving, R.string.deleting, R.string.packing, R.string.unpacking}[j.kind]); }
    /** How far it is: by bytes, or by files when there are no bytes to count. -1 = can't say. */
    static int percent(Job j) { long t = j.total; return t <= 0 ? j.count > 0 ? Math.min(100, j.files * 100 / j.count) : -1 : (int) Math.min(100, j.done * 100 / t); }

    /** What all our notifications have in common. */
    private Notification.Builder base() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("work", tr(R.string.channel_work), NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(this, "work").setSmallIcon(R.drawable.ic_folder)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Files.class).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE));
    }
    /** The notification while it works, with the bar. */
    private Notification note(Job j) {
        int p = percent(j);
        return base().setContentTitle(title(j)).setContentText(j.now).setOngoing(true).setOnlyAlertOnce(true).setProgress(100, Math.max(0, p), p < 0).build();
    }
    /** The app was closed meanwhile: say how it went only when something went wrong. */
    private void result(Job j) {
        if (!j.failed.isEmpty()) getSystemService(NotificationManager.class).notify(2, base().setContentTitle(tr(R.string.not_everything_worked)).setContentText(Say.failed(j)).setStyle(new Notification.BigTextStyle().bigText(Say.failed(j))).setAutoCancel(true).build());
    }
    /** Starts the work and keeps the phone awake for it. Called without work (Android restarting us), it ends itself. */
    @Override public int onStartCommand(Intent i, int flags, int id) {
        Job j = job;
        if (j == null) { startForeground(1, base().build()); stopForeground(true); stopSelf(); return START_NOT_STICKY; }
        startForeground(1, note(j));
        if (awake == null) {
            awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ponyfiles:work"); awake.setReferenceCounted(false); awake.acquire(6 * 3600 * 1000L);
            new Thread(j, "work").start(); main.post(tick);
        }
        return START_NOT_STICKY;
    }
    /** Nobody connects to this service. */
    @Override public IBinder onBind(Intent i) { return null; }
}
