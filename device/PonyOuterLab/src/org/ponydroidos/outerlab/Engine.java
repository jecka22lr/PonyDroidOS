package org.ponydroidos.outerlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import java.util.ArrayDeque;

/**
 * Render loop for the outer panel. One "resting" scene plus a queue of
 * one-shot scenes (notifications) that play on top and then fall back.
 */
final class Engine {
    final OuterDisplay display = new OuterDisplay();
    final Bitmap frame = Bitmap.createBitmap(Scenes.W, Scenes.H, Bitmap.Config.ARGB_8888);
    private final Canvas mCanvas = new Canvas(frame);
    private final Paint mPaint = new Paint();
    private final ArrayDeque<Scenes.Scene> mQueue = new ArrayDeque<>();
    private Scenes.Scene mResting = new Scenes.Clock(android.graphics.Typeface.DEFAULT);
    private Scenes.Scene mCurrent;
    private Thread mThread;
    private volatile boolean mRun;
    volatile int targetFps = 30;
    volatile boolean blackout;   // side-key hold can blank the panel
    /** Power use: no rendering at all (lid open, nobody can see the panel). */
    volatile boolean paused;
    /** PonyDroidOS K7e: lid closed: the render thread lives in the background cpuset (fewer cores). */
    volatile boolean bgCores;
    private int mCoresApplied = -1;
    /** Moves the drawing to one core while the lid is closed, and back to all when it opens. */
    private void applyCores() {
        int want = bgCores ? 1 : 0;
        if (want == mCoresApplied) return;
        mCoresApplied = want;
        String set = want == 1 ? (new java.io.File("/dev/cpuset/pony_outer/tasks").exists() ? "pony_outer" : "background")
                : "foreground";   // K7h: our own one-core set (background spans all four here)
        boolean ok = OuterDisplay.writeSys("/dev/cpuset/" + set + "/tasks", String.valueOf(android.os.Process.myTid()));
        String cpus = "?";
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/dev/cpuset/" + set + "/cpus"))) {
            cpus = r.readLine();
        } catch (java.io.IOException | RuntimeException ignored) { }
        String msg = "render thread -> cpuset " + set + " (cpus " + cpus + ")" + (ok ? "" : " FAILED");
        android.util.Log.i("OuterLab", msg);
        OuterService sv = OuterService.instance;   // K7g: also in Outer Lab's own log
        if (sv != null) sv.log(msg);
    }
    /** K10v: the side key is down in the launcher: the hold bar over everything. */
    volatile Hold hold;
    /** Power use: still scenes (clock, plain text) at 1 frame per second. */
    volatile boolean slowStill = true;
    Runnable onSceneChange;
    /** PonyDroidOS K5b: called when a notification or call starts (wake lock check), and after each pushed frame. */
    Runnable onBusy, onFrame;
    /** PonyDroidOS K5e: screen-change transition (PonyScenes.TRANSITIONS index) and its length. */
    volatile int trMode = 1, trMs = 250;
    volatile boolean trCharge;   // K5f: also animate into / out of the charging screen
    private Scenes.Scene mShown;
    private Bitmap mPrev;
    private long mTrStart;
    private final int[] mTa = new int[Scenes.W * Scenes.H], mTb = new int[Scenes.W * Scenes.H];
    private void busy() { Runnable r = onBusy; if (r != null) r.run(); }
    private final Object mSleep = new Object();

    /** Ends a long sleep early: new scene, notification, call, unpause. */
    void wake() { synchronized (mSleep) { mSleep.notifyAll(); } }

    /** PonyDroidOS K7h: Outer Lab's animation speed, an index into Scenes.SPEEDS. */
    static volatile int defaultSpeedIdx;
    /** What is shown when nothing else is. */
    synchronized void setResting(Scenes.Scene s) {
        if (s != null && s.speedIdx == 0 && defaultSpeedIdx > 0 && defaultSpeedIdx < Scenes.SPEEDS.length) {
            s.speedIdx = defaultSpeedIdx; s.speedMul = Scenes.SPEEDS[defaultSpeedIdx];
        }
        mResting = s; if (mQueue.isEmpty()) mCurrent = null; wake(); }
    /** Shows something for a while, after whatever is waiting already. */
    synchronized void enqueue(Scenes.Scene s) {
        mQueue.add(s);
        if (OuterDisplay.stealth && OuterDisplay.stealthNotifs) { OuterDisplay.notifUp = true; display.setPower(true); }   // K5c
        wake();
        busy();
    }
    /** PonyDroidOS K5g: drop plug / unplug animations (queued or on screen); returns the one on screen. */
    synchronized Scenes.Scene dropPlug() {
        Scenes.Scene shown = null;
        if (mCurrent != null && PonyScenes.isPlug(mCurrent)) { shown = mCurrent; mCurrent.finished = true; }
        mQueue.removeIf(PonyScenes::isPlug);
        return shown;
    }
    /** PonyDroidOS K6j: drop notification pop-ups (queued or on screen). */
    synchronized void dropNotifs() {
        if (mCurrent instanceof Scenes.Notification) mCurrent.finished = true;
        mQueue.removeIf(q -> q instanceof Scenes.Notification);
        OuterDisplay.notifUp = false;
    }
    /** Forgets what was waiting. */
    synchronized void clearQueue() { mQueue.clear(); mCurrent = null; OuterDisplay.notifUp = false; }
    /** How many are waiting. */
    synchronized int queued() { return mQueue.size(); }
    /** Whether one of those is on the screen. */
    synchronized boolean showingQueued() { return mCurrent != null; }
    /** Drawn over everything while set (incoming / ongoing call). */
    private Scenes.Scene mOverlay;
    /** Shows something over everything else, or takes that away again. */
    synchronized void setOverlay(Scenes.Scene s) {
        mOverlay = s;
        OuterDisplay.callUp = s != null;   // stealth can let calls through
        if (OuterDisplay.stealth) display.setPower(s != null && !OuterDisplay.hidden());
        wake();
        busy();
    }
    /** What is over everything else, or null. */
    synchronized Scenes.Scene overlay() { return mOverlay; }
    /** What is on the screen: the overlay first, then what was waiting, then the usual. */
    synchronized Scenes.Scene current() { return mOverlay != null ? mOverlay : mCurrent != null ? mCurrent : mResting; }

    /** A tap for what is on the screen. */
    synchronized void tap() { current().onTap(); wake(); }
    /** A double tap for what is on the screen. */
    synchronized void doubleTap() {
        Scenes.Scene c = current();
        c.onDoubleTap();
    }

    /** Whether anything is being drawn. */
    boolean running() { return mRun; }

    /** Opens the screen and starts the thread that draws. */
    synchronized void start() {
        if (mRun) return;
        if (!display.open()) return;
        mRun = true;
        mThread = new Thread(() -> {   // K8n: the render loop survives anything a frame throws
            while (mRun) {
                try { loop(); }
                catch (Throwable t) {
                    display.lastError = "render: " + t;
                    android.util.Log.e("OuterLab", "render loop restarted", t);
                    mPrev = null;
                    try { Thread.sleep(500); } catch (InterruptedException e) { break; }
                }
            }
        }, "outer-render");
        mThread.start();
    }

    /** Stops drawing and waits for the thread to end. */
    void stop() {
        mRun = false;
        Thread t = mThread;
        if (t != null) {
            t.interrupt();
            try { t.join(500); } catch (InterruptedException ignored) { }
        }
        mThread = null;
    }

    /** Sleeps, but wakes up at once when something changes. */
    private void nap(long ms) throws InterruptedException {
        synchronized (mSleep) { mSleep.wait(Math.max(1, ms)); }
    }

    /** Draws picture after picture, only as often as what is shown needs. */
    private void loop() {
        while (mRun) {
            applyCores();   // K7e
            if (OuterDisplay.hidden()) {   // stealth: nothing to draw
                try { nap(1000); } catch (InterruptedException e) { break; }
                continue;
            }
            if ((paused || !display.powered()) && overlay() == null) {   // K5b: panel off, nothing to draw
                mShown = null; mPrev = null;   // K5e: no transition from a stale frame
                try { nap(1000); } catch (InterruptedException e) { break; }
                continue;
            }
            long t0 = System.nanoTime();
            long ms = android.os.SystemClock.uptimeMillis();
            Scenes.Scene s;
            boolean changed = false;
            synchronized (this) {
                if (mCurrent != null && mCurrent.finished) { mCurrent = null; changed = true; }
                if (mCurrent == null && !mQueue.isEmpty()) { mCurrent = mQueue.poll(); changed = true; }
                if (mCurrent == null && mQueue.isEmpty() && OuterDisplay.notifUp) {   // K5c: stealth notification done
                    OuterDisplay.notifUp = false;
                    if (OuterDisplay.stealth) display.setPower(mOverlay != null && !OuterDisplay.hidden());
                }
                s = current();
                if (s != mShown) {   // K5e: a new screen: remember the old picture for the transition
                    if (mShown != null && trMode > 0 && trMs > 0 && s != mOverlay && mShown != mOverlay
                            && (trCharge || !(PonyWater.isLiquid(s) || PonyWater.isLiquid(mShown)))   /* K7b */) {   // K5f
                        synchronized (frame) { mPrev = frame.copy(Bitmap.Config.ARGB_8888, false); }
                        mTrStart = ms;
                    } else mPrev = null;
                    mShown = s;
                }
                synchronized (frame) {
                    mCanvas.drawColor(Color.BLACK);
                    if (!blackout || s == mOverlay) {
                        Scenes.curSpeed = s.speedMul;
                        Scenes.st = Scenes.general;
                        try { s.render(mCanvas, mPaint, ms); }
                        catch (RuntimeException e) { display.lastError = "scene: " + e; }
                    }
                    Hold hb = hold;
                    if (mPrev != null) {
                        float k = (ms - mTrStart) / (float) Math.max(1, trMs);
                        if (k >= 1f) mPrev = null;
                        else {
                            Bitmap cur = frame.copy(Bitmap.Config.ARGB_8888, false);
                            try { PonyScenes.transition(trMode, mPrev, cur, k, mCanvas, mTa, mTb); }
                            catch (RuntimeException e) { mPrev = null; mCanvas.drawBitmap(cur, 0, 0, null); }
                        }
                    }
                    if (hb != null && s != mOverlay) hb.draw(mCanvas, mPaint, ms);   // K10v
                }
            }
            if (changed && onSceneChange != null) onSceneChange.run();
            synchronized (frame) { display.push(frame); }
            { Runnable f = onFrame; if (f != null) f.run(); }   // K5b
            int fps = targetFps;
            { int sf = s.fps(); if (sf > 0 && fps > sf) fps = sf; }   // K7e: the scene's natural rate
            if (PonyWater.isLiquid(s) && fps > 0 && fps < 40) fps = 40;   // K7b   // K7a: liquid moves smoothly
            if (slowStill && s.still() && queued() == 0 && mPrev == null) fps = 1;   // clock & co: one frame a second is plenty
            if (hold != null && fps < 30) fps = 30;   // K10v
            if (fps == 1) {
                // wake on the next second boundary, or earlier for a new scene / notification / call
                long wait = 1000 - (System.currentTimeMillis() % 1000) + 5;
                try { nap(wait); } catch (InterruptedException e) { break; }
            } else if (fps > 0) {
                long left = 1_000_000_000L / fps - (System.nanoTime() - t0);
                if (left > 0) {
                    try { Thread.sleep(left / 1_000_000L, (int) (left % 1_000_000L)); }
                    catch (InterruptedException e) { break; }
                }
            }
        }
    }
}
