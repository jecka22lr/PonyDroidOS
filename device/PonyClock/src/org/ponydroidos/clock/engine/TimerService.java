// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Runs only while a timer that went off is ringing. Plays the timer sound and stops by itself after "Silence after". */
public final class TimerService extends Service {
    static final String ACTION_QUIT = "quit";
    static volatile boolean sRunning;
    private AsyncRingtonePlayer mPlayer;
    private PowerManager.WakeLock mWake;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Runnable mSilence = this::silence;
    private boolean mPlaying;

    /** Nobody connects to this. */
    @Override public IBinder onBind(Intent i) { return null; }

    /** Rings for the timers that ended. */
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Prefs.init(this);
        sRunning = true;
        startForeground(Timers.FIRING_ID, Timers.firing(this));
        if (intent != null && ACTION_QUIT.equals(intent.getAction()) || Timers.expired().isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        if (!mPlaying) {
            mPlaying = true;
            if (mWake == null) mWake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PonyClock:timer");
            mWake.acquire(31 * 60 * 1000L);
            if (!Alarm.NO_RINGTONE_URI.equals(Prefs.getTimerRingtoneUri())) {
                mPlayer = new AsyncRingtonePlayer(getApplicationContext());
                mPlayer.play(Prefs.getTimerRingtoneUri(), Prefs.getTimerCrescendoDuration());
            }
            if (Prefs.getTimerVibrate()) getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{500, 500}, 0),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            try {   // the ringing screen also while the phone is in use (else only a heads-up the keypad can't reach)
                startActivity(new Intent(this, org.ponydroidos.clock.Ring.class).putExtra(org.ponydroidos.clock.Ring.EXTRA_TIMER, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
            } catch (RuntimeException e) { LogUtils.e("Could not open the ringing screen", e); }
            int min = Prefs.getAlarmTimeout();
            if (min > 0) mMain.postDelayed(mSilence, min * 60000L);
        }
        return START_NOT_STICKY;
    }

    /** Quiet, but the timer stays "up" in the notification until it is stopped. */
    private void silence() {
        if (mPlayer != null) mPlayer.stop();
        getSystemService(Vibrator.class).cancel();
        if (mWake != null && mWake.isHeld()) mWake.release();
    }

    /** Stops the sound. */
    @Override public void onDestroy() {
        sRunning = false;
        mMain.removeCallbacks(mSilence);
        silence();
        mPlayer = null;
        super.onDestroy();
    }
}
