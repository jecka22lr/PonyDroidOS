package org.ponydroidos.outerlab;

import android.graphics.Color;

import java.io.File;

/**
 * Side RGB LED (TI LP5569, D1..D3) through the PonyDroidOS kernel node
 * /sys/bus/i2c/devices/5-0040/pony_rgb (write RRGGBB hex).
 * Effects run in software at ~40 Hz.
 */
final class Led {
    static final String NODE = "/sys/bus/i2c/devices/5-0040/pony_rgb";
    /** The effects. */
    enum Mode { SOLID, BLINK, FADE, BREATHE, RAINBOW, PHASE, STROBE }

    volatile Mode mode = Mode.SOLID;
    volatile int c1 = 0xB3263A, c2 = 0x2040FF, c3 = 0x20FF60;
    volatile int periodMs = 1500;   // fade / breathe / rainbow / phase cycle
    volatile int onMs = 300, offMs = 700;
    volatile int brightness = 255;
    private Thread mThread;
    private volatile boolean mRun;
    private int mLast = -1;

    /** PonyDroidOS K5b: a software effect is running (it needs the CPU awake to keep moving). */
    boolean animating() { return mRun && mode != Mode.SOLID && !OuterDisplay.stealth; }

    /** Whether the kernel lets us use the light. */
    static boolean available() { return new File(NODE).exists(); }

    /** Shows a colour, unless it is shown already. */
    void set(int rgb) {
        if (OuterDisplay.stealth) rgb = 0;   // stealth: LED dark too
        rgb = scale(rgb, brightness);
        if (rgb == mLast) return;
        mLast = rgb;
        OuterDisplay.writeSys(NODE, String.format("%06x", rgb & 0xffffff));
    }

    /** A colour, darker. */
    private static int scale(int c, int k) {
        int r = ((c >> 16) & 0xff) * k / 255, g = ((c >> 8) & 0xff) * k / 255, b = (c & 0xff) * k / 255;
        return (r << 16) | (g << 8) | b;
    }

    /** A colour between two others. */
    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xff) * (1 - t) + ((b >> 16) & 0xff) * t);
        int g = (int) (((a >> 8) & 0xff) * (1 - t) + ((b >> 8) & 0xff) * t);
        int bl = (int) ((a & 0xff) * (1 - t) + (b & 0xff) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Starts the effect. */
    synchronized void start() {
        stop();
        mRun = true;
        mThread = new Thread(this::loop, "led");
        mThread.start();
    }

    /** Stops the effect. */
    synchronized void stop() {
        mRun = false;
        if (mThread != null) {
            mThread.interrupt();
            try { mThread.join(300); } catch (InterruptedException ignored) { }
            mThread = null;
        }
    }

    /** Light off. */
    void off() {
        stop();
        mLast = -1;
        OuterDisplay.writeSys(NODE, "000000");
    }

    /** Shows the effect step by step. */
    private void loop() {
        final long t0 = System.currentTimeMillis();
        float[] hsv = {0, 1, 1};
        while (mRun) {
            long t = System.currentTimeMillis() - t0;
            int p = Math.max(100, periodMs);
            float ph = (t % p) / (float) p;
            int col;
            switch (mode) {
                case BLINK:
                    col = (t % (onMs + offMs)) < onMs ? c1 : 0;
                    break;
                case STROBE:
                    col = (t % 120) < 30 ? c1 : 0;
                    break;
                case FADE:   // c1 -> c2 -> c1, linear
                    col = mix(c1, c2, ph < .5f ? ph * 2 : 2 - ph * 2);
                    break;
                case BREATHE: {
                    float k = (float) (1 - Math.cos(ph * 2 * Math.PI)) / 2;
                    col = mix(0, c1, k * k);
                    break;
                }
                case RAINBOW:
                    hsv[0] = ph * 360;
                    col = Color.HSVToColor(hsv) & 0xffffff;
                    break;
                case PHASE: {  // c1 -> c2 -> c3 -> c1 crossfades
                    float s = ph * 3;
                    int seg = (int) s;
                    float f = s - seg;
                    int[] cs = {c1, c2, c3, c1};
                    col = mix(cs[seg], cs[seg + 1], f);
                    break;
                }
                case SOLID:
                default:
                    col = c1;
            }
            set(col);
            if (mode == Mode.SOLID) {
                try { Thread.sleep(200); } catch (InterruptedException e) { return; }
            } else {
                try { Thread.sleep(25); } catch (InterruptedException e) { return; }
            }
        }
    }
}
