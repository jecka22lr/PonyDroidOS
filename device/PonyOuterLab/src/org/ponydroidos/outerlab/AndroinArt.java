package org.ponydroidos.outerlab;

/**
 * PonyDroidOS: "androin", the spinning glowing Android robot, drawn straight into a 1-bit pixel buffer
 * (128x36, 1 = lit). Pure Java, no Android classes, so it can be previewed off the phone too.
 */
final class AndroinArt {
    final int w, h;
    final int[] px;
    /** A drawing of dots, made once for each size. */
    AndroinArt(int w, int h) { this.w = w; this.h = h; px = new int[w * h]; }

    /** Sets one dot, if it is inside. */
    private void set(int x, int y, int v) { if (x >= 0 && y >= 0 && x < w && y < h) px[y * w + x] = v; }

    /** Fills an ellipse, or its upper half. */
    private void fillEllipse(float cx, float cy, float rx, float ry, int v, boolean topHalfOnly) {
        for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++) {
            if (topHalfOnly && y > cy) break;
            for (int x = (int) Math.floor(cx - rx); x <= (int) Math.ceil(cx + rx); x++) {
                float dx = (x + 0.5f - cx) / rx, dy = (y + 0.5f - cy) / ry;
                if (dx * dx + dy * dy <= 1f) set(x, y, v);
            }
        }
    }

    /** Vertical capsule from y0 to y1, width wd, centred on cx. */
    private void capsule(float cx, float y0, float y1, float wd, int v) {
        float r = wd / 2f;
        for (int y = (int) Math.floor(y0); y <= (int) Math.ceil(y1); y++) {
            for (int x = (int) Math.floor(cx - r); x <= (int) Math.ceil(cx + r); x++) {
                float fx = x + 0.5f, fy = y + 0.5f;
                float ny = Math.max(y0 + r, Math.min(y1 - r, fy));
                float dx = fx - cx, dy = fy - ny;
                if (dx * dx + dy * dy <= r * r) set(x, y, v);
            }
        }
    }

    /** Body: a rect with rounded bottom corners. */
    private void body(float cx, float y0, float y1, float half, int v) {
        float r = 3f;
        for (int y = (int) y0; y <= (int) y1; y++) {
            for (int x = (int) Math.floor(cx - half); x <= (int) Math.ceil(cx + half); x++) {
                float fx = x + 0.5f, fy = y + 0.5f;
                if (fx < cx - half || fx > cx + half) continue;
                if (fy > y1 - r) {
                    float ccx = fx < cx ? cx - half + r : cx + half - r;
                    float dx = fx - ccx, dy = fy - (y1 - r);
                    if ((fx < cx - half + r || fx > cx + half - r) && dx * dx + dy * dy > r * r) continue;
                }
                set(x, y, v);
            }
        }
    }

    /** Draws a line, or a dotted one. */
    private void line(float x0, float y0, float x1, float y1, int v, int dotEvery) {
        int n = (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) {
            if (dotEvery > 1 && (i % dotEvery) != 0) continue;
            float k = n == 0 ? 0 : i / (float) n;
            set(Math.round(x0 + (x1 - x0) * k), Math.round(y0 + (y1 - y0) * k), v);
        }
    }

    /**
     * Draws one frame. angle = robot turn in radians (0 = facing you), t = ms for the light rays,
     * rays = draw the rays behind him.
     */
    void draw(double angle, long t, boolean rays) {
        java.util.Arrays.fill(px, 0);
        float cx = w / 2f;
        if (rays) {   // dotted light rays fanning out behind him, slowly breathing
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI * 2 / 14 + 0.2;
                float len = 16 + 6 * (float) Math.sin(t / 300.0 + i * 1.7);
                float sx = cx + (float) Math.cos(a) * 10, sy = 17 + (float) Math.sin(a) * 9;
                line(sx, sy, cx + (float) Math.cos(a) * (10 + len) * 1.6f, 17 + (float) Math.sin(a) * (9 + len), 1, 2);
            }
        }
        // parts around the vertical axis: x = cx + R sin(phi + angle), depth = cos(phi + angle)
        float armR = 11.5f, legR = 4f;
        float[] armX = new float[2], armZ = new float[2], legX = new float[2], legZ = new float[2];
        for (int s = 0; s < 2; s++) {
            double phi = s == 0 ? -Math.PI / 2 : Math.PI / 2;
            armX[s] = cx + armR * (float) Math.sin(phi + angle);
            armZ[s] = (float) Math.cos(phi + angle);
            legX[s] = cx + legR * (float) Math.sin(phi + angle);
            legZ[s] = (float) Math.cos(phi + angle);
        }
        // clear a halo so rays never touch him
        fillEllipse(cx, 18, 15, 17, 0, false);
        // back arm and back leg first
        int back = armZ[0] < armZ[1] ? 0 : 1, front = 1 - back;
        capsule(armX[back], 13, 23, 4.5f, 1);
        capsule(legX[back], 24, 33, 4.5f, 1);
        // body and head (a cylinder looks the same from every side)
        body(cx, 13, 27, 8.5f, 1);
        fillEllipse(cx, 11, 8.5f, 8f, 1, true);
        // antennas at +-55 degrees on top of the head
        for (int s = -1; s <= 1; s += 2) {
            double phi = s * Math.toRadians(55);
            float ax = cx + 5.5f * (float) Math.sin(phi + angle);
            float z = (float) Math.cos(phi + angle);
            float tip = cx + 8.5f * (float) Math.sin(phi + angle);
            if (z > -0.6f) line(ax, 4, tip, 0, 1, 1);
        }
        // the eyes, only on the side facing you
        for (int s = -1; s <= 1; s += 2) {
            double phi = s * Math.toRadians(30);
            float z = (float) Math.cos(phi + angle);
            if (z > 0.25f) {
                float ex = cx + 7f * (float) Math.sin(phi + angle);
                fillEllipse(ex, 8, 1.2f, 1.2f, 0, false);
            }
        }
        // neck gap between head and body
        for (int x = (int) (cx - 9); x <= (int) (cx + 9); x++) set(x, 12, 0);
        // front leg and front arm, with a dark rim so they read against the body
        capsule(legX[front], 24, 33, 6.5f, 0);
        capsule(legX[front], 24, 33, 4.5f, 1);
        capsule(armX[front], 13, 23, 6.5f, 0);
        capsule(armX[front], 13, 23, 4.5f, 1);
        // a lighter gap under the body so the legs separate from it
        for (int x = (int) (cx - 9); x <= (int) (cx + 9); x++) if (px[28 * w + x] == 1 && Math.abs(x + 0.5f - legX[front]) > 2.5f && Math.abs(x + 0.5f - legX[back]) > 2.5f) set(x, 28, 0);
    }
}
