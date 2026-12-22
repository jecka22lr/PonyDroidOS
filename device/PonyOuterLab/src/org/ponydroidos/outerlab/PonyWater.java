package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Looper;

import java.util.Random;

/**
 * PonyDroidOS K7b: the battery as real water. A few hundred droplets with pressure, stickiness and viscosity
 * (double density relaxation, Clavet et al. 2005), gravity from the accelerometer in both directions,
 * drawn as one smooth surface. Battery level = how much water there is. Tuned off-device first.
 */
final class PonyWater {
    static final int W = Scenes.W, H = Scenes.H;
    static final int NFULL = 400, MAXN = 520;
    // battery body and the box the water lives in
    static final int BX0 = 3, BX1 = W - 8, BY0 = 3, BY1 = H - 4;
    static final float X0 = 5, X1 = 118, Y0 = 5, Y1 = 30;
    static final float HH = 5f, K = 0.3f, KN = 0.6f, RHO0 = 1f, G = 0.10f, VISC = 0.3f;
    static final int CS = 4, GX = W / CS + 2, GY = H / CS + 2;

    /** Gravity on the screen (unit-ish, y down) and shake kicks, fed by OuterService while water shows. */
    static volatile float gx = 0f, gy = 1f, kickX, kickY;
    /** The last water drawn on the engine thread, so plug-in -> charging -> unplug carry the same water. */
    private static volatile Water last;

    /** Water made of drops that push each other, so it follows the phone when it is tilted. */
    static final class Water extends Scenes.Scene {
        final int mode; final long holdMs; final boolean ltr, outline; final Typeface tf;
        final float[] px = new float[MAXN], py = new float[MAXN], vx = new float[MAXN], vy = new float[MAXN],
                ox = new float[MAXN], oy = new float[MAXN];
        int n = -1;
        final int[] head = new int[GX * GY], next = new int[MAXN], nb = new int[64];
        final float[] nq = new float[64];
        final float[] field = new float[W * H];
        final int[] out = new int[W * H], mp = new int[W * H];
        final Bitmap buf = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        final Bitmap mask = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        final Canvas mc = new Canvas(mask);
        final Random rnd = new Random();
        long start = -1;

        /** mode: 0 live charging screen, 1 plug-in (pours in), 2 unplug (drains out). */
        Water(int mode, long holdMs, boolean leftToRight, boolean outline, Typeface tf) {
            this.mode = mode; this.holdMs = holdMs; this.ltr = leftToRight; this.outline = outline; this.tf = tf;
        }
        @Override String name() { return mode == 2 ? "Unplugged" : "Charging"; }
        @Override void onDoubleTap() { if (mode != 0) finished = true; }

        /** How many drops belong to this battery level. */
        private int target() {
            int lvl = Math.max(0, Math.min(100, PonyScenes.level < 0 ? 50 : PonyScenes.level));
            return Math.round(NFULL * lvl / 100f);
        }

        /** Starts from the water already on screen, or a settled pool for the current level. */
        private void init() {
            Water o = last;
            boolean onEngine = Looper.myLooper() != Looper.getMainLooper();
            if (onEngine && o != null && o != this && o.n > 0) {
                n = o.n;
                System.arraycopy(o.px, 0, px, 0, n); System.arraycopy(o.py, 0, py, 0, n);
                System.arraycopy(o.vx, 0, vx, 0, n); System.arraycopy(o.vy, 0, vy, 0, n);
                return;
            }
            n = mode == 1 ? 0 : target();
            int perRow = 44;
            for (int i = 0; i < n; i++) {
                px[i] = X0 + (i % perRow) * 2.55f + (rnd.nextFloat() - 0.5f) * 0.3f;
                py[i] = Y1 - (i / perRow) * 2.4f;
                vx[i] = 0; vy[i] = 0;
            }
        }

        /** Adds a drop. */
        private void add(float x, float y, float dvx, float dvy) {
            if (n >= MAXN) return;
            px[n] = x; py[n] = y; vx[n] = dvx; vy[n] = dvy; n++;
        }

        /** Removes a drop; the last one takes its place. */
        private void remove(int i) { n--; px[i] = px[n]; py[i] = py[n]; vx[i] = vx[n]; vy[i] = vy[n]; }

        /** Sorts the drops into squares, so each only has to look at its neighbours. */
        private void grid() {
            java.util.Arrays.fill(head, -1);
            for (int i = 0; i < n; i++) {
                int c = cell(px[i], py[i]);
                next[i] = head[c]; head[c] = i;
            }
        }

        /** The square a place is in. */
        private static int cell(float x, float y) {
            int cx = Math.max(0, Math.min(GX - 1, (int) (x / CS))), cy = Math.max(0, Math.min(GY - 1, (int) (y / CS)));
            return cy * GX + cx;
        }

        /** One step: gravity, drops pushing each other, walls. */
        private void step(float ax, float ay) {
            for (int i = 0; i < n; i++) { vx[i] += ax; vy[i] += ay; }
            // viscosity: neighbours moving toward each other slow down (goopy, calm surface)
            grid();
            for (int i = 0; i < n; i++) {
                int cx = Math.max(0, Math.min(GX - 1, (int) (px[i] / CS))), cy = Math.max(0, Math.min(GY - 1, (int) (py[i] / CS)));
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int x = cx + dx, y = cy + dy;
                    if (x < 0 || y < 0 || x >= GX || y >= GY) continue;
                    for (int j = head[y * GX + x]; j >= 0; j = next[j]) {
                        if (j <= i) continue;
                        float rx = px[j] - px[i], ry = py[j] - py[i], r2 = rx * rx + ry * ry;
                        if (r2 >= HH * HH || r2 < 1e-6f) continue;
                        float r = (float) Math.sqrt(r2), q = r / HH;
                        rx /= r; ry /= r;
                        float u = (vx[i] - vx[j]) * rx + (vy[i] - vy[j]) * ry;
                        if (u > 0) {
                            float imp = (1 - q) * VISC * u * 0.5f;
                            vx[i] -= imp * rx; vy[i] -= imp * ry; vx[j] += imp * rx; vy[j] += imp * ry;
                        }
                    }
                }
            }
            for (int i = 0; i < n; i++) { ox[i] = px[i]; oy[i] = py[i]; px[i] += vx[i]; py[i] += vy[i]; }
            // double density relaxation: pressure keeps the volume, near-pressure keeps droplets apart
            grid();
            for (int i = 0; i < n; i++) {
                float rho = 0, rhoN = 0;
                int m = 0;
                int cx = Math.max(0, Math.min(GX - 1, (int) (px[i] / CS))), cy = Math.max(0, Math.min(GY - 1, (int) (py[i] / CS)));
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int x = cx + dx, y = cy + dy;
                    if (x < 0 || y < 0 || x >= GX || y >= GY) continue;
                    for (int j = head[y * GX + x]; j >= 0; j = next[j]) {
                        if (j == i) continue;
                        float rx = px[j] - px[i], ry = py[j] - py[i], r2 = rx * rx + ry * ry;
                        if (r2 >= HH * HH) continue;
                        float q = 1 - (float) Math.sqrt(r2) / HH;
                        rho += q * q; rhoN += q * q * q;
                        if (m < 64) { nb[m] = j; nq[m] = q; m++; }
                    }
                }
                float pr = K * (rho - RHO0), prN = KN * rhoN, sx = 0, sy = 0;
                for (int t = 0; t < m; t++) {
                    int j = nb[t]; float q = nq[t];
                    float rx = px[j] - px[i], ry = py[j] - py[i], r = (float) Math.sqrt(rx * rx + ry * ry);
                    if (r < 1e-4f) { rx = (j & 1) == 0 ? 0.01f : -0.01f; ry = 0.01f; r = 0.0142f; }
                    rx /= r; ry /= r;
                    float d = 0.5f * (pr * q + prN * q * q);
                    px[j] += d * rx; py[j] += d * ry; sx -= d * rx; sy -= d * ry;
                }
                px[i] += sx; py[i] += sy;
            }
            // walls, then velocity from what actually happened
            for (int i = 0; i < n; i++) {
                if (px[i] < X0) px[i] = X0; else if (px[i] > X1) px[i] = X1;
                if (py[i] < Y0) py[i] = Y0; else if (py[i] > Y1) py[i] = Y1;
                vx[i] = px[i] - ox[i]; vy[i] = py[i] - oy[i];
                if (px[i] <= X0 || px[i] >= X1) vy[i] *= 0.98f;
                if (py[i] <= Y0 || py[i] >= Y1) vx[i] *= 0.98f;
            }
        }

        /** Draws the water, taking as many steps as time went by. */
        @Override void draw(Canvas c, Paint p, long ms) {
            if (start < 0) start = ms;
            if (n < 0) init();
            long t = ms - start;
            boolean onEngine = Looper.myLooper() != Looper.getMainLooper();
            if (onEngine) { last = this; PonyFaces.fluidAt = System.currentTimeMillis(); }

            // gravity: the accelerometer on the engine thread, plain "down" for the gallery tiles
            float gX = onEngine ? gx : 0f, gY = onEngine ? gy : 1f;
            float mag = (float) Math.sqrt(gX * gX + gY * gY);
            if (mag < 0.25f) { gY += 0.25f - mag; }   // lying flat: still settles a little
            if (onEngine && (kickX != 0 || kickY != 0)) {
                float kx = kickX, ky = kickY; kickX = 0; kickY = 0;
                for (int i = 0; i < n; i++) { vx[i] += kx * (0.7f + rnd.nextFloat() * 0.6f); vy[i] += ky * (0.7f + rnd.nextFloat() * 0.6f); }
            }

            int want = target();
            if (mode == 1) {   // pour in from the top of the fill side
                float k = Math.min(1f, t / 1200f);
                int goal = Math.round(want * k);
                for (int a = 0; a < 6 && n < goal; a++)
                    add(ltr ? X0 + 2 + rnd.nextFloat() * 4 : X1 - 2 - rnd.nextFloat() * 4, Y0 + rnd.nextFloat() * 2,
                            (ltr ? 0.6f : -0.6f) * rnd.nextFloat(), 0.4f);
            } else if (mode == 2) {   // drain: water leaves through the far side, then whatever's left fades
                gX += ltr ? 0.6f : -0.6f;
                for (int i = n - 1; i >= 0; i--) if (ltr ? px[i] >= X1 - 0.5f : px[i] <= X0 + 0.5f) remove(i);
                int goal = Math.round(want * Math.max(0f, 1f - t / 1500f));
                while (n > goal + 40) remove(rnd.nextInt(n));
            } else {   // live: follow the level a droplet at a time
                if (n < want) add(X0 + rnd.nextFloat() * (X1 - X0), Y0 + 1, 0, 0);
                else if (n > want) remove(rnd.nextInt(n));
            }
            if (mode != 0 && t > (mode == 2 ? 1500 : 1200) + holdMs) finished = true;

            step(gX * G, gY * G);

            // one smooth surface from all droplets
            java.util.Arrays.fill(field, 0f);
            for (int i = 0; i < n; i++) {
                int bx = (int) px[i] - 4, by = (int) py[i] - 4;
                for (int y = Math.max(0, by); y <= Math.min(H - 1, by + 8); y++) {
                    float dy = y + 0.5f - py[i];
                    for (int x = Math.max(0, bx); x <= Math.min(W - 1, bx + 8); x++) {
                        float dx = x + 0.5f - px[i], d2 = dx * dx + dy * dy;
                        if (d2 < 14f) { float f = 1 - d2 / 14f; field[y * W + x] += f * f; }
                    }
                }
            }

            // percentage, inverted where the water covers it
            int lvl = Math.max(0, Math.min(100, PonyScenes.level < 0 ? 50 : PonyScenes.level));
            Scenes.text(p, Typeface.create(tf, Typeface.BOLD), 16);
            mask.eraseColor(Color.BLACK);
            String s = mode == 2 ? "Unplugged" : lvl + "%";
            if (mode == 2) p.setTextSize(13);
            mc.drawText(s, (W - p.measureText(s)) / 2f, Scenes.baseline(p, BY0, BY1), p);
            mask.getPixels(mp, 0, W, 0, 0, W, H);

            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                int i = y * W + x;
                boolean inside = x > BX0 && x < BX1 && y > BY0 && y < BY1;
                boolean on = inside && field[i] > 0.9f;
                if (outline) {
                    boolean frame = ((x == BX0 || x == BX1) && y >= BY0 && y <= BY1) || ((y == BY0 || y == BY1) && x >= BX0 && x <= BX1);
                    boolean tip = (ltr ? (x > BX1 && x <= BX1 + 3) : (x < BX0 && x >= BX0 - 3)) && y >= H / 2 - 5 && y <= H / 2 + 4;
                    if (frame || tip) on = true;
                }
                boolean txt = (mp[i] & 0xff) > 128;
                out[i] = (on ^ txt) ? 0xffffffff : 0xff000000;
            }
            buf.setPixels(out, 0, W, 0, 0, W, H);
            c.drawBitmap(buf, 0, 0, null);
        }
    }

    /** Whether a scene needs the tilt sensor for its water. */
    static boolean isLiquid(Scenes.Scene s) { return s instanceof Water || s instanceof PonyScenes.Fluid; }
}
