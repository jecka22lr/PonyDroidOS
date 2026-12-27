/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.recorder;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.Environment;
import android.os.IBinder;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The recording itself. A service, so that closing the phone does not cut the microphone off. */
public class Tape extends Service {
    static File file;
    /** When it began, 0 = nothing is being recorded. */
    static long since;
    private static MediaRecorder recorder;
    /** The open screen, told when a recording has started or could not. */
    static Runnable changed;

    static File folder() { return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Recordings"); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager n = getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("tape", tr(R.string.recording), NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "tape").setSmallIcon(R.drawable.ic_recorder).setContentTitle(tr(R.string.recording))
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE)).build());
        if (since == 0) begin();
        if (since == 0) { stopSelf(); android.widget.Toast.makeText(this, tr(R.string.cannot), android.widget.Toast.LENGTH_LONG).show(); }
        if (changed != null) changed.run();
        return START_NOT_STICKY;
    }

    private void begin() {
        folder().mkdirs();
        file = new File(folder(), new SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(new Date()) + ".m4a");
        MediaRecorder r = new MediaRecorder();
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioSamplingRate(44100); r.setAudioEncodingBitRate(96000); r.setOutputFile(file); r.prepare(); r.start();
            recorder = r; since = SystemClock.elapsedRealtime();
        } catch (IOException | RuntimeException e) { android.util.Log.w("PonyRecorder", "start", e); r.release(); file.delete(); }
    }

    /** Ends it; the file is kept unless it is to be thrown away or nothing went into it. */
    static void end(boolean keep) {
        if (recorder == null) return;
        try { recorder.stop(); } catch (RuntimeException e) { keep = false; }
        recorder.release(); recorder = null; since = 0;
        if (!keep) file.delete();
    }

    /** Stopped from outside: what was recorded stays. */
    @Override public void onDestroy() { end(true); super.onDestroy(); }
}
