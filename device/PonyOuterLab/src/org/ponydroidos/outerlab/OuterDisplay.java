package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.util.Log;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Direct access to the KYF42 outer panel: fbdev fb2 "subdisplay",
 * 128x36 visible, 128x72 virtual (two pages), RGB565 LE, monochrome (lit on blue).
 * Frames are double buffered: draw into the hidden page, then pan to it.
 */
final class OuterDisplay {
    static final int W = 128, H = 36;
    private static final String TAG = "OuterLab";
    private static final String FB = "/dev/graphics/fb2";
    private static final String SYS = "/sys/class/graphics/fb2/";
    private static final int FRAME_BYTES = W * H * 2;

    private RandomAccessFile mFb;
    private int mPage;
    private final byte[] mFrame = new byte[FRAME_BYTES];
    private final byte[] mLastFrame = new byte[FRAME_BYTES];
    long mSkipped;
    private final int[] mPixels = new int[W * H];
    volatile boolean flip180;
    volatile boolean invert;
    volatile int threshold = 110;
    volatile boolean dither;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private long mFrames, mFpsStart;
    volatile float fps;
    String lastError = "";

    /** Panel brightness for the kernel's pony_brightness node (LD7032 reg 0x12, stock 0x56 = 86); -1 = leave alone. */
    static volatile int brightness = -1;
    static final String BRIGHT = SYS + "pony_brightness";

    /** Whether the kernel lets us change the brightness. */
    static boolean brightnessAvailable() { return new java.io.File(BRIGHT).exists(); }

    /** The kernel re-sends it after every panel power-on too; this covers older kernels' first open. */
    static void applyBrightness() {
        int b = brightness;
        if (b >= 0 && brightnessAvailable()) writeSys(BRIGHT, Integer.toString(b));
    }

    /** Opens the screen. */
    synchronized boolean open() {
        if (mFb != null) return true;
        try {
            mFb = new RandomAccessFile(FB, "rw");
            java.util.Arrays.fill(mLastFrame, (byte) 1);   // force the first push
            power(true);
            applyBrightness();
            return true;
        } catch (IOException e) {
            lastError = "open fb2: " + e.getMessage();
            Log.e(TAG, lastError);
            return false;
        }
    }

    /** Closes the screen. */
    synchronized void close() {
        if (mFb != null) {
            try { mFb.close(); } catch (IOException ignored) { }
            mFb = null;
        }
    }

    /** PonyDroidOS 3.16: sysfs nodes stay open. Opening one costs a kernfs open plus an SELinux
     *  lookup every time, and the render + LED threads write ~76 times a second. */
    private static final java.util.HashMap<String, FileOutputStream> sOpen = new java.util.HashMap<>();

    /** Writes to a system file; tries twice. */
    static synchronized boolean writeSys(String path, String value) {
        byte[] b = value.getBytes();
        for (int attempt = 0; attempt < 2; attempt++) {
            FileOutputStream o = sOpen.get(path);
            try {
                if (o == null) { o = new FileOutputStream(path); sOpen.put(path, o); }
                o.write(b);
                return true;
            } catch (IOException e) {
                sOpen.remove(path);
                if (o != null) try { o.close(); } catch (IOException ignored) { }
                if (attempt == 1) { Log.e(TAG, "write " + path + ": " + e.getMessage()); return false; }
            }
        }
        return false;
    }

    /** Stealth mode: panel and side LED dark until switched off again (calls optionally still shown). */
    static volatile boolean stealth, stealthCalls, callUp;
    static volatile boolean stealthNotifs, notifUp;   // PonyDroidOS K5c: stealth can let notifications through
    /** Whether stealth keeps the screen dark right now. */
    static boolean hidden() { return stealth && !(stealthCalls && callUp) && !(stealthNotifs && notifUp); }

    private volatile boolean mPowered = true;

    /** Switches the panel itself. */
    void power(boolean on) {
        writeSys(SYS + "blank", on ? "0" : "4");
    }

    /** Panel off = blank and stop pushing. Panel on = reopen, the same path as Start (unblank alone doesn't wake it). */
    synchronized void setPower(boolean on) {
        if (on && hidden()) return;   // stealth
        mPowered = on;
        if (on) {
            close();
            open();
            java.util.Arrays.fill(mLastFrame, (byte) 1);
        } else {
            power(false);
        }
    }

    /** Whether the panel is on. */
    boolean powered() { return mPowered; }

    /** Push a 128x36 bitmap (any colours; thresholded on luminance). */
    synchronized boolean push(Bitmap b) {
        if (hidden()) return true;    // stealth
        if (!mPowered) return true;
        if (mFb == null && !open()) return false;
        b.getPixels(mPixels, 0, W, 0, 0, W, H);
        int t = threshold;
        for (int i = 0; i < W * H; i++) {
            int src = flip180 ? (W * H - 1 - i) : i;
            int p = mPixels[src];
            int a = (p >>> 24);
            int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, bl = p & 0xff;
            int lum = ((r * 77 + g * 150 + bl * 29) >> 8) * a / 255;
            boolean on = dither
                    ? lum * 16 > BAYER[((i / W) & 3) * 4 + ((i % W) & 3)] * 255 + 128
                    : lum >= t;
            if (invert) on = !on;
            byte v = on ? (byte) 0xff : 0;
            mFrame[i * 2] = v;
            mFrame[i * 2 + 1] = v;
        }
        // unchanged frame (clock between minutes, paused scenes): skip the SPI write and pan entirely
        if (java.util.Arrays.equals(mFrame, mLastFrame)) { mSkipped++; return true; }
        System.arraycopy(mFrame, 0, mLastFrame, 0, FRAME_BYTES);
        try {
            int next = mPage ^ 1;
            mFb.seek((long) next * FRAME_BYTES);
            mFb.write(mFrame);
            if (!writeSys(SYS + "pan", "0," + (next * H))) return false;
            mPage = next;
        } catch (IOException e) {
            lastError = "write fb2: " + e.getMessage();
            Log.e(TAG, lastError);
            return false;
        }
        long now = System.nanoTime();
        if (mFpsStart == 0) mFpsStart = now;
        mFrames++;
        if (now - mFpsStart > 1_000_000_000L) {
            fps = mFrames * 1e9f / (now - mFpsStart);
            mFrames = 0;
            mFpsStart = now;
        }
        return true;
    }
}
