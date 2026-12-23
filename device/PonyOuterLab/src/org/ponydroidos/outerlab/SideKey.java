package org.ponydroidos.outerlab;

import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;

/**
 * Reads the KYF42 side key straight from the "gpio-keys" evdev node
 * (key code 254, not a standard Linux key), so it works with the lid closed
 * and the main screen off. Detects tap, double tap and hold.
 */
final class SideKey {
    /** What the key can do. */
    interface Listener {
        void onRaw(boolean down);
        void onTap();
        void onDoubleTap();
        void onHold();
        /** K10v: in the launcher a hold counts when the key is let go, by how long it was. */
        default void onHeld(long ms) { onHold(); }
        /** Any other event from gpio-keys (lid switch hunting). */
        default void onOther(int type, int code, int value) { }
    }

    static final int CODE = 254;
    /** Double-tap window (release to next press) and hold time, ms; set from prefs. */
    static volatile int doubleMs = 350, holdMs = 600;
    /** K10y: how long this press has to last to be a hold: holdMs, or longer inside an applet (Nav.press sets it). */
    static volatile int needMs = 600;
    /** K8l: the launcher has no double tap, so a tap fires right on release instead of waiting for a second one. */
    static volatile boolean noDouble;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Listener mL;
    private Thread mThread;
    /** PonyDroidOS K5b: held for 2 s after any key or lid event so it is handled before the phone sleeps again. */
    static volatile android.os.PowerManager.WakeLock evLock;
    private volatile boolean mRun;
    private long mLastUp;
    private boolean mPendingTap, mHoldFired, mStaged;
    String device = "?";

    /** Reads the side key straight from the kernel, as Android doesn't pass it on with the lid closed. */
    SideKey(Listener l) { mL = l; }

    /** Finds the kernel's file for it. */
    static String findNode() {
        File[] evs = new File("/sys/class/input").listFiles((d, n) -> n.startsWith("event"));
        if (evs == null) return null;
        for (File e : evs) {
            try {
                String name = new String(Files.readAllBytes(new File(e, "device/name").toPath())).trim();
                if (name.equals("gpio-keys")) return "/dev/input/" + e.getName();
            } catch (Exception ignored) { }
        }
        return null;
    }

    /** Starts reading. */
    void start() {
        if (mRun) return;
        device = findNode();
        if (device == null) { device = "gpio-keys not found"; return; }
        mRun = true;
        mThread = new Thread(this::loop, "sidekey");
        mThread.setDaemon(true);
        mThread.start();
    }

    /** Stops reading. */
    void stop() { mRun = false; if (mThread != null) mThread.interrupt(); }

    private final Runnable mTapTimeout = () -> {
        if (mPendingTap) { mPendingTap = false; SideKey.this.mL.onTap(); }
    };
    private final Runnable mHoldTimeout = () -> { mHoldFired = true; SideKey.this.mL.onHold(); };

    /** Waits for the key; costs nothing while nobody presses it. */
    private void loop() {
        // 64-bit process: struct input_event = 16 (timeval) + 2 + 2 + 4 = 24 bytes
        final int sz = 24;
        byte[] buf = new byte[sz * 16];
        try (FileInputStream in = new FileInputStream(device)) {
            while (mRun) {
                int n = in.read(buf);
                if (n <= 0) break;
                { android.os.PowerManager.WakeLock w = evLock; if (w != null) w.acquire(2000); }   // K5b
                ByteBuffer bb = ByteBuffer.wrap(buf, 0, n).order(ByteOrder.LITTLE_ENDIAN);
                for (int off = 0; off + sz <= n; off += sz) {
                    // kernel timestamp of the event: timing no longer depends on how busy the main thread is
                    final long tms = bb.getLong(off) * 1000L + bb.getLong(off + 8) / 1000L;
                    int type = bb.getShort(off + 16) & 0xffff;
                    int code = bb.getShort(off + 18) & 0xffff;
                    int value = bb.getInt(off + 20);
                    if (type == 1 && code == CODE && value != 2) {
                        final boolean down = value == 1;
                        mMain.post(() -> handle(down, tms));
                    } else if (type != 0 && !(type == 1 && code == CODE)) {
                        mMain.post(() -> mL.onOther(type, code, value));
                    }
                }
            }
        } catch (Exception e) {
            final String msg = e.getMessage();
            mMain.post(() -> device = device + " (" + msg + ")");
        }
    }

    private long mDownAt;

    /** Turns presses into tap, double tap and hold. */
    private void handle(boolean down, long now) {
        if (down) needMs = holdMs;
        mL.onRaw(down);
        if (down) {
            mDownAt = now;
            mHoldFired = false;
            mStaged = noDouble;
            if (mPendingTap && now - mLastUp < doubleMs) {
                // second press of a double tap: never let it turn into a hold
                mPendingTap = false;
                mMain.removeCallbacks(mTapTimeout);
                mMain.removeCallbacks(mHoldTimeout);
                mL.onDoubleTap();
                mHoldFired = true;   // swallow the release
                return;
            }
            if (!mStaged) mMain.postDelayed(mHoldTimeout, holdMs);
        } else {
            mMain.removeCallbacks(mHoldTimeout);
            if (mStaged && now - mDownAt >= needMs) { mL.onHeld(now - mDownAt); return; }   // K10v
            if (!mHoldFired && now - mDownAt >= holdMs) {   // held long enough by the kernel's clock
                mHoldFired = true;
                mL.onHold();
                return;
            }
            if (!mHoldFired && noDouble) { mL.onTap(); return; }   // K8l
            if (!mHoldFired) {
                mPendingTap = true;
                mLastUp = now;
                mMain.postDelayed(mTapTimeout, doubleMs);
            }
        }
    }
}
