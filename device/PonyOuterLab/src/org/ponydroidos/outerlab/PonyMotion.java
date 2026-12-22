package org.ponydroidos.outerlab;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * PonyDroidOS K7e: gestures and deep standby, all with the lid closed.
 *   Raise to peek: the ADSP's tilt detector (a wake-up sensor, nearly free) wakes a resting panel.
 *   Shake: while the outer screen is on, a hard shake goes to the next (or previous) screen.
 *   Tap to wake: a double tap on the lid wakes a resting panel. Listening keeps the CPU up, so the user picks:
 *     off, for a set number of minutes after the lid closes, or always; optionally always while charging.
 *   Deep standby: after the lid has been closed a while, the radios the user picked go off; opening the lid
 *     brings back exactly the ones we turned off. Never while music plays, a call is up or Bluetooth audio is connected.
 */
final class PonyMotion {
    static final String DS = "org.ponydroidos.outerlab.DEEP_STANDBY";
    static final String[] SHAKE = {"Off", "Next screen", "Previous screen"};
    static final String[] TAPWAKE = {"Off", "For a while after the outer screen goes dark", "Always (uses more battery)"};
    static final String[] TAPSENS = {"Gentle taps", "Normal", "Firm taps only"};

    private final OuterService svc;
    private final SharedPreferences p;
    private final Handler h;
    private final SensorManager sm;
    private final Sensor tilt, acc;
    private final PowerManager.WakeLock tapLock;
    private final AlarmManager alarm;
    private final PendingIntent dsPi;

    private boolean tiltOn, accOn; private int accRate;
    private boolean lastResting; private long armedUntil;

    /** Picking up, tapping and the deep sleep. All of it is off until it is switched on. */
    PonyMotion(OuterService s, SharedPreferences prefs, Handler handler) {
        svc = s; p = prefs; h = handler;
        sm = s.getSystemService(SensorManager.class);
        tilt = sm == null ? null : sm.getDefaultSensor(22, true)   /* TYPE_TILT_DETECTOR is hidden */;
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        tapLock = s.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OuterLab:tapwake");
        alarm = s.getSystemService(AlarmManager.class);
        dsPi = PendingIntent.getBroadcast(s, 11, new Intent(DS).setPackage(s.getPackageName()),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        s.registerReceiver(dsRx, new IntentFilter(DS));
        if (!lidKnownClosed()) restoreRadios("service start");
    }

    /** Whether the lid is closed. */
    private boolean lidKnownClosed() { return svc.pmLidClosed(); }

    // ---------------------------------------------------------------- sensors

    /** Called whenever the lid, panel, resting state or prefs change (OuterService.updateWake). */
    void update() {
        boolean running = svc.engine.running(), closed = svc.pmLidClosed(), resting = svc.pmResting();
        boolean restingClosed = resting && closed;
        long now = SystemClock.elapsedRealtime();
        if (restingClosed && !lastResting) {   // K7g: the window starts when the outer screen goes dark with the lid closed
            long win = Math.max(1, p.getInt("tapwake_min", 2)) * 60_000L;
            armedUntil = now + win; h.postDelayed(this::update, win + 100);
        }
        lastResting = restingClosed;

        boolean wantTilt = running && closed && resting && p.getBoolean("peek", false) && tilt != null;
        if (wantTilt != tiltOn) {
            if (wantTilt) tiltOn = sm.registerListener(tiltL, tilt, SensorManager.SENSOR_DELAY_NORMAL, h);
            else { sm.unregisterListener(tiltL); tiltOn = false; }
            svc.log(tiltOn ? "peek: armed" : "peek: off");
        }

        int tw = p.getInt("tapwake", 0);   // K10o: off by default
        boolean charging = PonyScenes.charging;
        boolean tapArmed = running && closed && resting && tw != 0
                && (tw == 2 || (tw == 1 && now < armedUntil) || (charging && p.getBoolean("tapwake_chg", true)));
        boolean shake = running && closed && !resting && p.getInt("shake", 0) != 0;
        int rate = tapArmed ? 10_000 : shake ? 20_000 : 0;
        if (rate != accRate || (rate != 0) != accOn) {
            if (accOn) { sm.unregisterListener(accL); accOn = false; }
            if (rate != 0 && acc != null) accOn = sm.registerListener(accL, acc, rate, h);
            accRate = accOn ? rate : 0;
        }
        tapping = tapArmed && accOn;
        if (tapping) { if (!tapLock.isHeld()) { tapLock.acquire(); svc.log("tap to wake: listening"); } }
        else if (tapLock.isHeld()) { tapLock.release(); svc.log("tap to wake: stopped listening"); }
        svc.engine.bgCores = closed;
    }

    /** Stops everything. */
    void stop() {
        if (tiltOn) sm.unregisterListener(tiltL);
        if (accOn) sm.unregisterListener(accL);
        tiltOn = accOn = false; accRate = 0;
        if (tapLock.isHeld()) tapLock.release();
    }

    private final SensorEventListener tiltL = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            if (svc.pmLidClosed() && svc.pmResting()) svc.pmWake("peek: picked up");
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    private boolean tapping;
    private float lx, ly, lz, quiet = 1f; private boolean have;
    private long tap1, lastTap, shakeStart, shakeCool; private int shakePeaks;

    private final SensorEventListener accL = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            float x = e.values[0], y = e.values[1], z = e.values[2];
            long t = e.timestamp / 1_000_000L;
            if (have) {
                float j = Math.abs(x - lx) + Math.abs(y - ly) + Math.abs(z - lz);
                if (tapping) tap(j, t);
                else shake(x, y, z, t);
                quiet = quiet * 0.9f + j * 0.1f;
            }
            lx = x; ly = y; lz = z; have = true;
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    /** Two sharp spikes 120-450 ms apart, out of stillness. */
    private void tap(float j, long t) {
        float th = new float[]{0.9f, 1.4f, 2.4f}[Math.max(0, Math.min(2, p.getInt("tap_sens", 1)))];   // K7h: measured lid taps
        th = Math.max(th, quiet * 2.5f);   // and well above the sensor's own noise
        if (j > th * 0.6f) android.util.Log.d("OuterLab", "tap spike " + j + " (needs " + th + ", quiet " + quiet + ")");
        if (j < th || t - lastTap < 70) return;   // a tap rings for ~50 ms: one tap, not three
        boolean still = quiet < th * 0.6f;   // K7g: only refuse while the phone is clearly moving
        lastTap = t;
        if (tap1 != 0 && t - tap1 >= 100 && t - tap1 <= 500) {   // K7h
            tap1 = 0;
            svc.pmWake("tap to wake: double tap");
            return;
        }
        tap1 = still ? t : 0;
    }

    /** Three hard peaks (over about 2 g away from gravity) within 0.8 s. */
    private void shake(float x, float y, float z, long t) {
        float m = (float) Math.sqrt(x * x + y * y + z * z);
        if (Math.abs(m - 9.81f) < 11f || t < shakeCool) return;
        if (t - shakeStart > 800) { shakeStart = t; shakePeaks = 0; }
        if (++shakePeaks >= 2) {   // K7g
            shakePeaks = 0; shakeCool = t + 500;   // K7g: quick repeat shakes count
            if (p.getInt("shake", 0) == 2) svc.pmPrev(); else svc.pmNext();
            svc.log("shake -> " + SHAKE[p.getInt("shake", 0)]);
        }
    }

    // ---------------------------------------------------------------- deep standby

    /** Lid change: closing starts the countdown, opening cancels it and brings back what we turned off. */
    void onLid(boolean open) {
        alarm.cancel(dsPi);
        if (open) { restoreRadios("lid open"); return; }
        if (!p.getBoolean("ds_on", false)) return;
        long at = System.currentTimeMillis() + p.getInt("ds_after", 30) * 60_000L;
        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, dsPi);
        svc.log("deep standby in " + p.getInt("ds_after", 30) + " min");
    }

    private final BroadcastReceiver dsRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { enterStandby(); }
    };

    /** After a while with the lid closed: switches off the radios that were chosen, unless they are in use. */
    private void enterStandby() {
        if (!svc.pmLidClosed() || !p.getBoolean("ds_on", false)) return;
        if (NowPlaying.playing || svc.pmInCall() || btAudio()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 10 * 60_000L, dsPi);
            svc.log("deep standby: busy (music, call or BT audio), retry in 10 min");
            return;
        }
        SharedPreferences.Editor ed = p.edit();
        StringBuilder off = new StringBuilder();
        try {
            android.net.wifi.WifiManager wm = svc.getSystemService(android.net.wifi.WifiManager.class);
            if (p.getBoolean("ds_wifi", true) && wm != null && wm.isWifiEnabled() && wm.setWifiEnabled(false)) {
                ed.putBoolean("ds_r_wifi", true); off.append(" wifi");
            }
        } catch (RuntimeException e) { svc.log("deep standby wifi: " + e.getMessage()); }
        try {
            android.bluetooth.BluetoothAdapter ba = bt();
            if (p.getBoolean("ds_bt", true) && ba != null && ba.isEnabled() && ba.disable()) {
                ed.putBoolean("ds_r_bt", true); off.append(" bt");
            }
        } catch (RuntimeException e) { svc.log("deep standby bt: " + e.getMessage()); }
        try {
            android.telephony.TelephonyManager tm = svc.getSystemService(android.telephony.TelephonyManager.class);
            if (p.getBoolean("ds_data", false) && tm != null && tm.isDataEnabled()) {
                tm.setDataEnabled(false); ed.putBoolean("ds_r_data", true); off.append(" data");
            }
        } catch (RuntimeException e) { svc.log("deep standby data: " + e.getMessage()); }
        ed.apply();
        svc.log("deep standby: off" + (off.length() == 0 ? " (nothing to turn off)" : off));
    }

    /** Switches on again what we switched off, and only that. */
    private void restoreRadios(String why) {
        boolean w = p.getBoolean("ds_r_wifi", false), b = p.getBoolean("ds_r_bt", false), d = p.getBoolean("ds_r_data", false);
        if (!w && !b && !d) return;
        try { if (w) svc.getSystemService(android.net.wifi.WifiManager.class).setWifiEnabled(true); }
        catch (RuntimeException e) { svc.log("restore wifi: " + e.getMessage()); }
        try { android.bluetooth.BluetoothAdapter ba = bt(); if (b && ba != null) ba.enable(); }
        catch (RuntimeException e) { svc.log("restore bt: " + e.getMessage()); }
        try { if (d) svc.getSystemService(android.telephony.TelephonyManager.class).setDataEnabled(true); }
        catch (RuntimeException e) { svc.log("restore data: " + e.getMessage()); }
        p.edit().remove("ds_r_wifi").remove("ds_r_bt").remove("ds_r_data").apply();
        svc.log("deep standby: radios back (" + why + ")");
    }

    /** Bluetooth, or null. */
    private android.bluetooth.BluetoothAdapter bt() {
        android.bluetooth.BluetoothManager bm = svc.getSystemService(android.bluetooth.BluetoothManager.class);
        return bm == null ? null : bm.getAdapter();
    }

    /** Whether Bluetooth is playing sound. */
    private boolean btAudio() {
        try {
            android.bluetooth.BluetoothAdapter ba = bt();
            if (ba == null || !ba.isEnabled()) return false;
            return ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.A2DP) == android.bluetooth.BluetoothProfile.STATE_CONNECTED
                    || ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.HEADSET) == android.bluetooth.BluetoothProfile.STATE_CONNECTED;
        } catch (RuntimeException e) { return false; }
    }
}
