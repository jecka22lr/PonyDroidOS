/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.SystemClock;

/** K9c: PonyDroidOS gestures. The accelerometer only runs while they can happen, so standby isn't touched:
 *  - while ringing: turn the phone face down to silence it (gest_flip); pick it up to make the ring quieter (gest_pickup).
 *  - after the "Torch gesture" key action: chop chop (two quick down-up flicks) within 4 s toggles the torch. */
final class Gestures implements SensorEventListener {
    private final Context c; private final SharedPreferences p; private final Handler h; private final OuterService svc;
    private final SensorManager sm; private final Sensor acc;
    private boolean ringing, chopArmed, listening;
    private RingMotion motion;   // K9x: tilt instead of shaking
    private float gx, gy, gz; private boolean haveG;   // gravity estimate
    private boolean quietened; private int ringVolWas = -1;
    private long lastPeak = -1; private int peaks;

    /** Looks for gestures, but only while one can happen. */
    Gestures(OuterService svc, SharedPreferences p, Handler h) {
        this.svc = svc; this.c = svc; this.p = p; this.h = h;
        sm = c.getSystemService(SensorManager.class);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    /** A call began or stopped ringing. */
    void ringing(boolean on) {
        if (on == ringing) return;
        ringing = on;
        if (on) { motion = new RingMotion(); quietened = false; haveG = false; }
        else { if (motion != null && listening) svc.log("gesture: ringing ended, gravity " + motion.at()); restoreRing(); }
        update();
    }

    /** Waits a few seconds for the chop. */
    void armChop() {
        chopArmed = true; peaks = 0; lastPeak = -1;
        svc.log("gesture: chop armed");
        h.removeCallbacks(disarm); h.postDelayed(disarm, 4000);
        update();
    }
    private final Runnable disarm = () -> { chopArmed = false; update(); };

    /** Switches the sensor on or off, depending on whether anybody needs it. */
    private void update() {
        boolean want = acc != null && ((ringing && (p.getBoolean("gest_flip", false) || p.getBoolean("gest_pickup", false))) || chopArmed);
        if (want == listening) return;
        listening = want;
        if (want) sm.registerListener(this, acc, chopArmed ? SensorManager.SENSOR_DELAY_GAME : SensorManager.SENSOR_DELAY_UI, h);
        else sm.unregisterListener(this);
    }

    /** Looks at the movement. */
    @Override public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1], z = e.values[2];
        long now = SystemClock.uptimeMillis();
        if (!haveG) { gx = x; gy = y; gz = z; haveG = true; }
        float dx = x - gx, dy = y - gy, dz = z - gz;
        double move = Math.sqrt(dx * dx + dy * dy + dz * dz);
        gx += 0.1f * dx; gy += 0.1f * dy; gz += 0.1f * dz;   // slow gravity estimate
        if (chopArmed) {   // a chop: a sharp spike over ~2 g of movement; two within 600 ms
            if (move > 18 && (lastPeak < 0 || now - lastPeak > 150)) {
                if (lastPeak >= 0 && now - lastPeak < 600) peaks++; else peaks = 1;
                lastPeak = now;
                if (peaks >= 2) { chopArmed = false; h.removeCallbacks(disarm); update(); svc.gestureTorch(); }
            }
        }
        if (!ringing) return;
        switch (motion.feed(x, y, z, now)) {
            case RingMotion.TURNED: if (p.getBoolean("gest_flip", false)) silence(); break;
            case RingMotion.LIFTED: if (p.getBoolean("gest_pickup", false) && !quietened) quieten(); break;
        }
    }

    /** Face down: stop ringing. */
    private void silence() {
        try { c.getSystemService(android.telecom.TelecomManager.class).silenceRinger(); svc.log("gesture: face down, silenced"); }
        catch (Throwable t) { svc.log("gesture: silence failed " + t); }
        restoreRing();
        ringing = false; update();
    }

    /** Picked up: ring softly. */
    private void quieten() {
        quietened = true;
        AudioManager am = c.getSystemService(AudioManager.class);
        int v = am.getStreamVolume(AudioManager.STREAM_RING);
        if (v <= 1) { svc.log("gesture: picked up, the ring is at its quietest already"); return; }
        ringVolWas = v;
        am.setStreamVolume(AudioManager.STREAM_RING, Math.max(1, v / 3), 0);
        svc.log("gesture: picked up, ring " + v + " -> " + Math.max(1, v / 3));
    }

    /** Puts the ring volume back. */
    private void restoreRing() {
        if (ringVolWas < 0) return;
        try { c.getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_RING, ringVolWas, 0); } catch (Throwable ignored) { }
        ringVolWas = -1;
    }

    /** Stops everything and puts the volume back. */
    void shutdown() { ringing = false; chopArmed = false; restoreRing(); if (listening) sm.unregisterListener(this); listening = false; }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
