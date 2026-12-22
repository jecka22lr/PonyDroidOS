/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

/** K9x: what the phone does while it rings, from the accelerometer. Works on the direction of gravity, smoothed over
 *  about half a second, so the vibration motor doesn't count as movement and a vibrating phone can still be turned over. */
final class RingMotion {
    static final int NOTHING = 0, TURNED = 1, LIFTED = 2;
    private static final double TAU = 350, SETTLE = 900, HOLD = 500, LIFT = 250;
    private double gx, gy, gz, sx, sy, sz;
    private long t0 = -1, last, downSince = -1, liftSince = -1;
    private boolean started, lifted, turned;

    /** One reading, t in ms. TURNED and LIFTED come once each. */
    int feed(double x, double y, double z, long t) {
        if (t0 < 0) { t0 = last = t; gx = x; gy = y; gz = z; return NOTHING; }
        double a = 1 - Math.exp(-(t - last) / TAU); last = t;
        gx += a * (x - gx); gy += a * (y - gy); gz += a * (z - gz);
        double g = Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (g < 4) return NOTHING;   // falling or shaken hard: no direction to go by
        if (!started) {
            sx += x; sy += y; sz += z;   // how it lay when it began to ring: the average
            if (t - t0 < SETTLE) return NOTHING;
            double s = Math.max(1, Math.sqrt(sx * sx + sy * sy + sz * sz));
            started = true; sx /= s; sy /= s; sz /= s;
            return NOTHING;
        }
        double cos = (gx * sx + gy * sy + gz * sz) / g;
        // turned over: flat on a side now, the other way up than before (or, if it wasn't flat before, face down)
        boolean flat = Math.abs(gz / g) > 0.85;
        boolean over = flat && (Math.abs(sz) > 0.5 ? gz * sz < 0 : gz < 0);
        if (!over) downSince = -1; else if (downSince < 0) downSince = t;
        if (!turned && over && t - downSince >= HOLD) { turned = true; return TURNED; }
        boolean off = cos < Math.cos(Math.toRadians(20));
        if (!off) liftSince = -1; else if (liftSince < 0) liftSince = t;
        if (!lifted && off && t - liftSince >= LIFT) { lifted = true; return LIFTED; }
        return NOTHING;
    }
    /** The position, for the log. */
    String at() { return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", gx, gy, gz); }
}
