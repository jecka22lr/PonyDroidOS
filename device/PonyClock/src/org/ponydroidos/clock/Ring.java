// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.clock.engine.AlarmInstance;
import org.ponydroidos.clock.engine.AlarmService;
import org.ponydroidos.clock.engine.AlarmStateManager;
import org.ponydroidos.clock.engine.Prefs;
import org.ponydroidos.clock.engine.Timers;

import java.util.Date;
import java.util.List;

/** The ringing screen for alarms and timers, all by keys: OK stops, # (or the side and volume keys) snoozes. Shows over the lock
 *  screen. Turning the phone over only counts when it was switched on in Settings > Experimental, and only while this is up. */
public class Ring extends Activity implements SensorEventListener {
    public static final String EXTRA_TIMER = "timer";

    private boolean timer, handled;
    private AlarmInstance instance;
    private Ui ui;
    private TextView now, title, info;
    private LinearLayout keyList;
    private org.ponydroidos.look.KeyBar keys;
    private Pulse pulse;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() {
        @Override public void run() { show(); main.postDelayed(this, 1000 - System.currentTimeMillis() % 1000 + 5); }
    };
    private final BroadcastReceiver done = new BroadcastReceiver() {
        /** It was stopped somewhere else, for example in the notification. */
        @Override public void onReceive(Context c, Intent i) {
            if (timer) { if (Timers.expired().isEmpty()) finish(); else show(); }
            else if (AlarmService.ALARM_DONE_ACTION.equals(i.getAction())) {
                AlarmInstance n = instance == null ? null : AlarmInstance.getInstance(getContentResolver(), instance.mId);
                if (n == null || n.mAlarmState != AlarmInstance.FIRED_STATE) finish();
            }
        }
    };

    /** Shows over the lock screen that an alarm or timer rings. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Prefs.init(this);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        ui = new Ui(this);

        FrameLayout f = new FrameLayout(this);
        pulse = new Pulse(this);
        f.addView(pulse, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(ui.dp(16), ui.dp(28), ui.dp(16), ui.dp(16));
        title = ui.text(20, ui.accent); title.setGravity(Gravity.CENTER); title.setMaxLines(2);
        l.addView(title, new LinearLayout.LayoutParams(-1, -2));
        now = ui.text(64, ui.text); now.setGravity(Gravity.CENTER); now.setFontFeatureSettings("tnum"); now.setSingleLine();
        l.addView(now, new LinearLayout.LayoutParams(-1, -2));
        info = ui.text(16, ui.dim); info.setGravity(Gravity.CENTER);
        l.addView(info, new LinearLayout.LayoutParams(-1, -2));
        l.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        keyList = new LinearLayout(this);
        keyList.setOrientation(LinearLayout.VERTICAL);
        l.addView(keyList, new LinearLayout.LayoutParams(-1, -2));
        f.addView(l, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        keys = new org.ponydroidos.look.KeyBar(this);
        root.addView(keys, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        load(getIntent());
    }

    /** Another one rings. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); load(i); }

    /** Finds out what rings. */
    private void load(Intent i) {
        timer = i.getBooleanExtra(EXTRA_TIMER, false);
        handled = false;
        if (timer) {
            if (Timers.expired().isEmpty()) { finish(); return; }
        } else {
            instance = i.getData() == null ? null : AlarmInstance.getInstance(getContentResolver(), AlarmInstance.getId(i.getData()));
            if (instance == null || instance.mAlarmState != AlarmInstance.FIRED_STATE) { finish(); return; }
        }
        keyList.removeAllViews();
        int act = Prefs.getKeyAction();
        if (timer) {
            keys.set("OK", tr(R.string.stop), "#", tr(R.string.plus_minute));
            keyRow(tr(R.string.side_volume), tr(R.string.stop));
        } else {
            keys.set("OK", tr(R.string.stop), "#", tr(R.string.snooze_n, Prefs.getSnoozeLength()));
            if (act != Prefs.DO_NOTHING) keyRow(tr(R.string.side_volume), act == Prefs.DO_DISMISS ? tr(R.string.stop) : tr(R.string.snooze));
        }
        if (Prefs.getFlipAction() != Prefs.DO_NOTHING) keyRow(tr(R.string.face_down), Prefs.getFlipAction() == Prefs.DO_DISMISS ? tr(R.string.stop) : tr(R.string.snooze));
        show();
    }

    /** A line that says what a key does. */
    private void keyRow(String key, String what) {
        TextView t = ui.text(16, ui.dim); t.setGravity(Gravity.CENTER); t.setPadding(0, ui.dp(4), 0, ui.dp(4)); t.setText(key + ": " + what);
        keyList.addView(t);
    }

    /** Shows what rings and for how long. */
    private void show() {
        now.setText(DateFormat.getTimeFormat(this).format(new Date()));
        if (timer) {
            List<Timers.Timer> l = Timers.expired();
            if (l.isEmpty()) return;
            Timers.Timer t = l.get(0);
            title.setText(l.size() > 1 ? tr(R.string.n_timers_up, l.size()) : t.label.isEmpty() ? tr(R.string.times_up) : t.label);
            info.setText(tr(R.string.timer_of, Timers.format(t.length)) + "  ·  " + Timers.format(t.left()));
        } else if (instance != null) {
            title.setText(instance.mLabel.isEmpty() ? tr(R.string.alarm) : instance.mLabel);
            info.setText(DateFormat.format(DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), "EEEEMMMMd"), new Date()));
        }
    }

    /** On the screen: listen, and use the sensor only if turning the phone over is switched on. */
    @Override protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(AlarmService.ALARM_DONE_ACTION);
        f.addAction(Clock.ACTION_CHANGED);
        registerReceiver(done, f);
        main.post(clock);
        pulse.run = true; pulse.invalidate();
        if (Prefs.getFlipAction() != Prefs.DO_NOTHING) {
            SensorManager sm = getSystemService(SensorManager.class);
            Sensor s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            faceUp = false; samples = 0;
            if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL, 300 * 1000);
        }
        if (!timer && instance != null) {
            AlarmInstance n = AlarmInstance.getInstance(getContentResolver(), instance.mId);
            if (n == null || n.mAlarmState != AlarmInstance.FIRED_STATE) finish();
        } else if (timer && Timers.expired().isEmpty()) finish();
    }
    /** Off the screen: stop all that. */
    @Override protected void onPause() {
        super.onPause();
        unregisterReceiver(done);
        main.removeCallbacks(clock);
        pulse.run = false;
        getSystemService(SensorManager.class).unregisterListener(this);
    }

    // ---- what the keys do

    /** Stops it. */
    private void stop() {
        if (handled) return;
        handled = true;
        if (timer) Timers.stopAllExpired(this);
        else if (instance != null) AlarmStateManager.deleteInstanceAndUpdateParent(this, instance);
        Toast.makeText(this, tr(timer ? R.string.timer_stopped : R.string.alarm_stopped), Toast.LENGTH_SHORT).show();
        finish();
    }
    /** Lets it ring again later; a timer gets a minute more. */
    private void snooze() {
        if (handled) return;
        if (timer) {
            List<Timers.Timer> l = Timers.expired();
            if (!l.isEmpty()) Timers.addMinute(this, l.get(0).id);
            if (Timers.expired().isEmpty()) { handled = true; finish(); } else show();
            return;
        }
        handled = true;
        if (instance != null) AlarmStateManager.setSnoozeState(this, instance, true);
        finish();
    }
    /** Does what is set for the other keys. */
    private void act(int what) {
        if (what == Prefs.DO_DISMISS) stop(); else if (what == Prefs.DO_SNOOZE) snooze();
    }

    /** Which key does what. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean up = e.getAction() == KeyEvent.ACTION_UP;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                if (up) stop();
                return true;
            case KeyEvent.KEYCODE_POUND:
                if (up) snooze();
                return true;
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_F12: case KeyEvent.KEYCODE_CAMERA: case KeyEvent.KEYCODE_FOCUS:
                if (up) { if (timer) stop(); else act(Prefs.getKeyAction()); }
                return true;
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_MENU:
                if (up) Toast.makeText(this, tr(timer ? R.string.ring_hint_timer : R.string.ring_hint), Toast.LENGTH_SHORT).show();
                return true;
        }
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 || k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT) return true;
        return super.dispatchKeyEvent(e);
    }

    // ---- turning the phone over (opt in)

    private boolean faceUp;
    private int samples;
    /** Turned from face up to face down. */
    @Override public void onSensorChanged(SensorEvent ev) {
        float z = ev.values[2], g = SensorManager.STANDARD_GRAVITY;
        if (!faceUp) {
            samples = z > 0.7f * g && z < 1.3f * g ? samples + 1 : 0;
            if (samples >= 3) { faceUp = true; samples = 0; }
        } else {
            samples = z < -0.7f * g && z > -1.3f * g ? samples + 1 : 0;
            if (samples >= 3) { getSystemService(SensorManager.class).unregisterListener(this); act(Prefs.getFlipAction()); }
        }
    }
    /** Not needed. */
    @Override public void onAccuracyChanged(Sensor s, int a) {}

    /** Slow rings of the accent colour behind the time. Drawn by hand: the ROM turns animations off. */
    private final class Pulse extends View {
        boolean run;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** The rings behind the time. */
        Pulse(Context c) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(ui.dp(3)); }
        /** Draws them. */
        @Override protected void onDraw(Canvas c) {
            float t = (SystemClock.uptimeMillis() % 2000) / 2000f;
            float cx = getWidth() / 2f, cy = getHeight() * 0.26f, max = getWidth() * 0.48f;
            for (int i = 0; i < 2; i++) {
                float u = (t + i * 0.5f) % 1f;
                p.setColor(ui.accent);
                p.setAlpha((int) (110 * (1 - u)));
                c.drawCircle(cx, cy, max * (0.45f + 0.55f * u), p);
            }
            if (run) postInvalidateDelayed(66);
        }
    }
}
