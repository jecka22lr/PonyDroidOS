/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.provider.CalendarContract;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

/** PonyDroidOS K8l: the first applets, and the navigation that ties the launcher to the side key. */
final class Applets {
    static final int W = Scenes.W, H = Scenes.H;

    /** Scenes that hold something (a sensor, the visualizer) let go of it here. */
    interface Closer { void close(); }
    /** K8q: an applet that uses hold itself (Games: play / back to the list); false = hold goes back as usual. */
    interface HoldAware {
        boolean onHold();
        /** K10v: what the hold bar calls it, null = back. */
        default String holdName() { return null; }
    }
    /** K8q: an applet doing something that must not be cut off by the resting screen (Recorder while recording). */
    interface Busy { boolean busy(); }

    /** Every applet, the useful ones first: this is the order behind All too. */
    static Launcher.Item[] every() {
        return new Launcher.Item[]{new Watchfaces(), new Music(), new Timer(), new Applets2.TorchApplet(), new Applets2.CameraApplet(false), new Games.Applet(),
                new Applets2.FindPhone(), new Applets2.Weather(), new NextEvent(), new Applets2.Recorder(), new Applets2.CameraApplet(true), new Steps(),
                new Nightstand(), new LedMaker(), new Blinkies(), new Beer()};
    }
    static final String FIRST = "faces,music,timer,torch,camera,games"; static final int MOST = 6;

    /** K10v: up to six applets of your own choice, the rest behind All. */
    static Launcher.Folder root(SharedPreferences p) {
        Launcher.Folder.back = p.getBoolean("ln_back", false); List<Launcher.Item> all = new ArrayList<>(java.util.Arrays.asList(every())), first = new ArrayList<>();
        for (String id : p.getString("ln_first", FIRST).split(",")) for (Launcher.Item i : all) if (i.id.equals(id) && first.size() < MOST) { first.add(i); all.remove(i); break; }
        if (!all.isEmpty()) first.add(new Launcher.Folder("all", "All", "すべて", all.toArray(new Launcher.Item[0]))); return new Launcher.Folder("root", "Menu", "メニュー", first.toArray(new Launcher.Item[0]));
    }

    // ================================================================ navigation
    /** The launcher's state: a stack of menus, and the applet open on top, if any. */
    static final class Nav {
        final OuterService svc;
        final Handler h;
        final List<Launcher.Menu> menus = new ArrayList<>();
        Launcher.Applet applet;
        Scenes.Scene appletScene;
        int style;
        Typeface font, bigFont;
        long lastKey;   // uptime of the last tap or hold, for the idle screen
        boolean sfx;    // K8r: holding the shared sound pool (click sounds)
        /** Loads the sounds of the launcher. */
        void sfxOn() { if (!sfx) { sfx = true; Games.Sfx.open(svc); } }
        /** Lets go of them. */
        void sfxOff() { if (sfx) { sfx = false; Games.Sfx.release(); } }
        Scenes.Scene lastShown;

        /** Knows which menu or applet is open in the launcher. */
        Nav(OuterService svc, Handler h) { this.svc = svc; this.h = h; }

        /** Whether the launcher is open. */
        boolean active() { return !menus.isEmpty(); }
        /** What is on top. */
        Scenes.Scene top() { return appletScene != null ? appletScene : menus.get(menus.size() - 1); }

        /** Opens the launcher. */
        void open() {
            SharedPreferences p = svc.prefs();
            style = Math.max(0, Math.min(Launcher.STYLES.length - 1, p.getInt("ln_style", 0)));
            String f = p.getString("ln_font", "");
            // Silkscreen and PonyGothic16 draw clean at these sizes; that other terminal font turns M into N below 16 px
            font = f.isEmpty() ? Lib.font(style == 1 ? "PonyGothic16.ttf" : "Silkscreen.ttf") : Lib.font(f);
            bigFont = f.isEmpty() ? Lib.font("PonyGothic16.ttf") : Lib.font(f);
            menus.clear();
            menus.add(new Launcher.Menu(root(p), style, font, bigFont));
            SideKey.noDouble = true;
            lastKey = android.os.SystemClock.uptimeMillis();
            sfxOn();   // K8r
            show();
            svc.log("launcher open (" + Launcher.STYLES[style] + ")");
        }

        /** K8q: Lid Games: the launcher opens straight into one game (hold goes back to the Games list). */
        void openGame(String id) {
            if (active()) close();
            open();
            Games.Applet ga = new Games.Applet();
            ga.svc = svc;
            Games.GamesScene gs = (Games.GamesScene) ga.open(svc);
            gs.play(id);
            applet = ga; appletScene = gs;
            lastKey = android.os.SystemClock.uptimeMillis();
            show();
        }

        /** Closes the launcher and what is open in it. */
        void close() {
            Scenes.Scene old = appletScene; Launcher.Applet a = applet;
            applet = null; appletScene = null;
            menus.clear(); lean(false); svc.engine.hold = null;
            h.removeCallbacks(timeout);
            SideKey.noDouble = false;
            svc.log("launcher closed");
            svc.applyScene();
            release(old, a);
            sfxOff();   // K8r: after the applet, so Games lets go first
        }

        /** Outer Lab stopping: let go of the applet's sensor / visualizer / sounds without drawing anything. */
        void shutdown() {
            Scenes.Scene old = appletScene; Launcher.Applet a = applet;
            applet = null; appletScene = null;
            menus.clear(); lean(false); svc.engine.hold = null;
            h.removeCallbacks(timeout);
            SideKey.noDouble = false;
            release(old, a);
            sfxOff();
        }

        /** A tap: for the applet, or the next entry. */
        void tap() {
            lastKey = android.os.SystemClock.uptimeMillis();
            synchronized (svc.engine) {   // the render thread draws under this lock: a tap never lands mid-frame
                if (appletScene != null) appletScene.onTap();
                else { menus.get(menus.size() - 1).onTap(); Games.Sfx.ui(Games.Sfx.CLICK); }   // K8r: a tick per item
            }
            show();
        }

        /** K10v: the key went down: the bar shows what letting go will do. */
        void press() {
            h.removeCallbacks(timeout); boolean jp = style == 1; String back = jp ? "戻る" : "BACK", shut = jp ? "閉じる" : "CLOSE", one;
            if (appletScene != null) { String n = appletScene instanceof HoldAware ? ((HoldAware) appletScene).holdName() : null; one = n == null ? back : n; }
            else one = menus.get(menus.size() - 1).cur() instanceof Launcher.Back ? back : jp ? "開く" : "OPEN";
            boolean calm = appletScene != null; SideKey.needMs = SideKey.holdMs + (calm ? Hold.CALM : 0); more = calm ? Hold.CALM_MORE : Hold.MORE;   // K10y
            String two = one.equals(back) || appletScene == null && menus.size() == 1 ? shut : back;
            svc.engine.hold = new Hold(android.os.SystemClock.uptimeMillis(), SideKey.needMs, more, svc.prefs().getInt("ln_hold", Hold.ELASTIC), one, two, Lib.font(jp ? "PonyGothic16.ttf" : "Silkscreen.ttf"), jp ? 12 : 10); svc.engine.wake();
        }
        /** The key was let go. */
        void release() { if (svc.engine.hold != null) { svc.engine.hold = null; svc.engine.wake(); if (active()) show(); } }

        private int more = Hold.MORE;
        /** K10y: was this hold long enough for the second field? */
        boolean isFar(long ms) { return ms >= SideKey.needMs + more; }
        /** far: held on to the second field. */
        void hold(boolean far) {
            if (far) { far(); return; }
            lastKey = android.os.SystemClock.uptimeMillis();
            if (appletScene instanceof HoldAware) {   // K8q: Games uses hold for play / back to its list
                boolean kept;
                synchronized (svc.engine) { kept = ((HoldAware) appletScene).onHold(); }
                if (kept) { show(); return; }
            }
            if (appletScene != null) {   // the menu goes up first, then the applet lets go
                Games.Sfx.ui(Games.Sfx.SHUT);   // K8r
                Scenes.Scene old = appletScene; Launcher.Applet a = applet;
                applet = null; appletScene = null;
                show();
                release(old, a);
                return;
            }
            Launcher.Menu m = menus.get(menus.size() - 1);
            Launcher.Item it = m.cur();
            Games.Sfx.ui(it instanceof Launcher.Back ? Games.Sfx.SHUT : Games.Sfx.OPEN);   // K8r
            if (it instanceof Launcher.Back) {
                menus.remove(menus.size() - 1);
                if (menus.isEmpty()) { close(); return; }
            } else if (it instanceof Launcher.Folder) {
                menus.add(new Launcher.Menu((Launcher.Folder) it, style, font, bigFont));
            } else if (it instanceof Launcher.Applet) {
                applet = (Launcher.Applet) it;
                applet.svc = svc;
                appletScene = applet.open(svc);
                svc.log("applet " + applet.label);
            }
            show();
        }

        /** Held on to the second step: leaves the applet or the launcher. */
        private void far() {
            lastKey = android.os.SystemClock.uptimeMillis(); Games.Sfx.ui(Games.Sfx.SHUT);
            if (appletScene != null) {   // from a list that opens things: back to the menu, from anywhere else: out
                if (!(appletScene instanceof HoldAware) || ((HoldAware) appletScene).holdName() == null) { close(); return; }
                Scenes.Scene old = appletScene; Launcher.Applet a = applet; applet = null; appletScene = null; show(); release(old, a); return;
            }
            boolean out = menus.size() == 1 || menus.get(menus.size() - 1).cur() instanceof Launcher.Back; if (out) { close(); return; }
            menus.remove(menus.size() - 1); show();
        }

        // ---- K10v: tilting left and right moves through a menu. Off unless asked for, and the sensor only runs while a menu is up
        private float flat; private int seen; private long stepped; private boolean leaning, listening;
        private final SensorEventListener lean = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                if (appletScene != null || !active() || svc.engine.hold != null) return; float x = svc.tiltSign() * e.values[0] / 9.81f; if (seen < 4) { flat += x / 4; seen++; return; }
                float d = x - flat; long t = android.os.SystemClock.uptimeMillis(); if (Math.abs(d) < .12f) { leaning = false; return; } if (Math.abs(d) < .22f || leaning && t - stepped < 450) return;
                leaning = true; stepped = t; lastKey = t; synchronized (svc.engine) { menus.get(menus.size() - 1).step(d > 0 ? 1 : -1); } Games.Sfx.ui(Games.Sfx.CLICK); show();
            }
            @Override public void onAccuracyChanged(Sensor s, int a) { }
        };
        /** Listens for tilting, only when that is switched on and the lid is closed. */
        private void lean(boolean on) {
            on &= svc.prefs().getBoolean("ln_tilt", false) && svc.pmLidClosed(); if (on == listening) return; SensorManager m = svc.getSystemService(SensorManager.class); Sensor a = m == null ? null : m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); if (a == null) return;
            if (on) { flat = 0; seen = 0; leaning = false; listening = m.registerListener(lean, a, SensorManager.SENSOR_DELAY_UI, h); } else { m.unregisterListener(lean); listening = false; }
        }

        /** Under the engine lock, so the render thread is never halfway through drawing what gets closed. */
        void release(Scenes.Scene old, Launcher.Applet a) {
            synchronized (svc.engine) {
                if (old instanceof Closer) ((Closer) old).close();
                if (a != null) a.close();
            }
        }

        /** Puts what is on top on the screen. */
        void show() {
            Scenes.Scene t = top();
            if (t != lastShown && t instanceof Launcher.Menu) ((Launcher.Menu) t).reshow();   // back on screen: fresh again
            lastShown = t;
            svc.engine.setResting(t);
            svc.applyFlags(true);   // the right way up for the lid, every time (it used to keep a stale flip)
            svc.engine.wake();
            h.removeCallbacks(timeout); lean(appletScene == null);
            if (appletScene == null && svc.engine.hold == null) h.postDelayed(timeout, Math.max(3, svc.prefs().getInt("ln_timeout", 8)) * 1000L);
        }

        /** A menu left alone goes back to the normal screen; an open applet stays. */
        final Runnable timeout = () -> { if (active() && appletScene == null) close(); };
    }

    // ================================================================ a scene that cycles through others
    /** Tap moves to the next sub-screen; its name shows for a moment at the bottom. */
    static class Cycler extends Scenes.Scene implements Closer {
        final String[] names; final List<Supplier<Scenes.Scene>> make;
        Scenes.Scene cur; int idx; long shownAt = -1, lastMs;
        boolean showStarts;   // the name shows from the next frame drawn

        /** Several scenes; a tap goes to the next. */
        Cycler(String[] names, List<Supplier<Scenes.Scene>> make, int start) {
            this.names = names; this.make = make;
            idx = Math.max(0, Math.min(names.length - 1, start));
            cur = make.get(idx).get();
        }

        @Override void onTap() {
            if (cur instanceof Closer) ((Closer) cur).close();
            idx = (idx + 1) % names.length;
            cur = make.get(idx).get();
            showStarts = true;
            changed(idx);
        }
        /** For those that remember which one it was. */
        void changed(int idx) { }
        @Override boolean ownsTap() { return true; }
        @Override boolean ownsDoubleTap() { return true; }
        @Override boolean still() { return cur.still() && !showStarts && (shownAt < 0 || lastMs - shownAt > 1500); }
        @Override int fps() { return cur.fps(); }
        @Override String name() { return names[idx]; }
        @Override public void close() { if (cur instanceof Closer) ((Closer) cur).close(); }

        @Override void draw(Canvas c, Paint p, long ms) {
            lastMs = ms;
            if (showStarts) { shownAt = ms; showStarts = false; }
            cur.render(c, p, ms);
            if (shownAt >= 0 && ms - shownAt < 1500) {   // the new sub-screen's name, inverted, at the bottom
                Scenes.text(p, Lib.font("Silkscreen.ttf"), 10);
                String t = names[idx].toUpperCase(Locale.ROOT);
                float w = p.measureText(t) + 6;
                p.setColor(Color.WHITE);
                c.drawRect((W - w) / 2f, H - 12, (W + w) / 2f, H, p);
                p.setColor(Color.BLACK);
                c.drawText(t, (W - w) / 2f + 3, H - 2, p);
            }
        }
    }

    // ================================================================ Watchfaces
    /** Every clock face; tap = next. The face you leave on becomes your clock. */
    static final class Watchfaces extends Launcher.Applet {
        /** The watch faces. */
        Watchfaces() { super("faces", "Watch", "時計"); }   // "Watchfaces" didn't fit some styles
        @Override String info() { return PonyFaces.FACES.length + " faces"; }
        @Override Scenes.Scene open(OuterService svc) {
            List<Supplier<Scenes.Scene>> make = new ArrayList<>();
            for (int i = 0; i < PonyFaces.FACES.length; i++) {
                final int f = i;
                make.add(() -> PonyFaces.face(f, svc.font(), svc.prefs().getBoolean("face_own_font", true)));
            }
            return new Cycler(PonyFaces.FACES, make, svc.prefs().getInt("clock_face", 0)) {
                @Override void changed(int i) { svc.prefs().edit().putInt("clock_face", i).apply(); }
            };
        }
    }

    // ================================================================ Music
    static final class Music extends Launcher.Applet {
        /** What is playing, lyrics and the visualizer. */
        Music() { super("music", "Music", "ミュージック"); }
        @Override String info() { return "Now playing, lyrics, visualizer"; }
        @Override Scenes.Scene open(OuterService svc) {
            SharedPreferences p = svc.prefs();
            Typeface tf = svc.font();
            int speed = p.getInt("speed", 40);
            List<Supplier<Scenes.Scene>> make = new ArrayList<>();
            make.add(() -> { Scenes.Scene s = new Scenes.NowPlayingScene(Lib.npTemplates(p), tf, speed); s.style = Lib.style(p, "np_"); return s; });
            make.add(() -> {
                Scenes.Lyrics l = new Scenes.Lyrics(tf, speed, p.getBoolean("lyr_next", true), p.getInt("lyr_offset", 0), Lib.npTemplates(p));
                l.size1 = p.getInt("lyr_size1", 16); l.size2 = p.getInt("lyr_size2", 12); l.sizeOne = p.getInt("lyr_size_one", 22);
                l.style = Lib.style(p, "lyr_"); l.fallback.style = Lib.style(p, "np_");
                return l;
            });
            make.add(Visualizer::new);
            return new Cycler(new String[]{"Now playing", "Lyrics", "Visualizer"}, make, 0);
        }
    }

    /** Bars from what's playing right now (the system mix). Only runs while it's on screen. */
    static final class Visualizer extends Scenes.Scene implements Closer {
        android.media.audiofx.Visualizer v;
        byte[] fft;
        final float[] bars = new float[24];
        String error;

        /** Moves with the music. */
        Visualizer() {
            try {
                v = new android.media.audiofx.Visualizer(0);
                v.setCaptureSize(Math.max(128, android.media.audiofx.Visualizer.getCaptureSizeRange()[0]));
                v.setEnabled(true);
                fft = new byte[v.getCaptureSize()];
            } catch (Throwable e) { v = null; error = "no audio to show"; }
        }

        @Override int fps() { return 20; }
        @Override boolean ownsTap() { return true; }
        @Override public void close() { try { if (v != null) { v.setEnabled(false); v.release(); } } catch (Throwable ignored) { } v = null; }

        @Override void draw(Canvas c, Paint p, long ms) {
            if (v == null) { Scenes.text(p, Lib.font("Silkscreen.ttf"), 10); c.drawText(error, 4, 21, p); return; }
            boolean got = false;
            try { got = v.getFft(fft) == android.media.audiofx.Visualizer.SUCCESS; } catch (Throwable ignored) { }
            int n = fft.length / 2;
            for (int b = 0; b < bars.length; b++) {
                float target = 0;
                if (got) {   // log-spaced bins, low notes on the left
                    int lo = 1 + (int) Math.pow(n - 1, b / (float) bars.length), hi = Math.max(lo + 1, 1 + (int) Math.pow(n - 1, (b + 1f) / bars.length));
                    for (int k = lo; k < hi && k < n; k++) {
                        float re = fft[2 * k], im = fft[2 * k + 1];
                        target = Math.max(target, (float) Math.hypot(re, im));
                    }
                    target = (float) Math.min(1.0, Math.log10(1 + target) / 2.1);
                }
                bars[b] = target > bars[b] ? target : bars[b] * 0.85f;   // fast up, slow fall
                float h = Math.max(1, bars[b] * (H - 2));
                p.setColor(Color.WHITE);
                c.drawRect(b * 5 + 4, H - h, b * 5 + 7, H, p);
            }
        }
    }

    // ================================================================ Timer
    /** A stopwatch. Tap: start, pause, reset, start... */
    static final class Timer extends Launcher.Applet {
        /** A stopwatch. */
        Timer() { super("timer", "Timer", "タイマー"); }
        @Override String info() { return "Stopwatch"; }
        @Override Scenes.Scene open(OuterService svc) {
            return new Scenes.Scene() {
                long startedAt = -1, banked; int state;   // 0 reset, 1 running, 2 paused
                long now;
                @Override void onTap() {
                    if (state == 0) { startedAt = now; state = 1; }
                    else if (state == 1) { banked += now - startedAt; state = 2; }
                    else { banked = 0; state = 0; }
                }
                @Override boolean ownsTap() { return true; }
                @Override int fps() { return state == 1 ? 10 : 2; }
                @Override void draw(Canvas c, Paint p, long ms) {
                    now = ms;
                    long t = banked + (state == 1 ? ms - startedAt : 0);
                    Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 20);
                    String s = String.format(Locale.ROOT, "%02d:%02d.%d", t / 60000 % 100, t / 1000 % 60, t / 100 % 10);
                    c.drawText(s, (W - p.measureText(s)) / 2f, 25, p);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
                    String hint = state == 0 ? "TAP = START" : state == 1 ? "TAP = PAUSE" : "TAP = RESET";
                    c.drawText(hint, (W - p.measureText(hint)) / 2f, H - 1, p);
                }
            };
        }
    }

    // ================================================================ Steps
    /** Steps today, from the step counter (counted by the sensor hub, so no CPU while away). */
    static final class Steps extends Launcher.Applet {
        /** The steps of today. */
        Steps() { super("steps", "Steps", "歩数計"); }
        @Override Scenes.Scene open(OuterService svc) { return new StepScene(svc); }
    }

    /** Counts from what the sensor says, which only knows the steps since the phone started. */
    static final class StepScene extends Scenes.Scene implements Closer, SensorEventListener {
        final OuterService svc; final SensorManager sm; final Sensor s;
        volatile long today = -1;
        long savedAt;   // K8o: steps_last is written at most every 30 s

        /** Starts listening to the sensor. */
        StepScene(OuterService svc) {
            this.svc = svc;
            sm = svc.getSystemService(SensorManager.class);
            s = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL);
        }

        /** New steps; stored now and then, not each time. */
        @Override public void onSensorChanged(SensorEvent e) {
            long total = (long) e.values[0];
            SharedPreferences p = svc.prefs();
            String day = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date());
            long base = p.getLong("steps_base", -1);
            if (!day.equals(p.getString("steps_day", "")) || base < 0 || total < base) {   // a new day, or a reboot reset the counter
                base = total - (day.equals(p.getString("steps_day", "")) ? Math.max(0, p.getLong("steps_last", 0)) : 0);
                p.edit().putString("steps_day", day).putLong("steps_base", base).apply();
            }
            today = total - base;
            long now = android.os.SystemClock.elapsedRealtime();
            if (now - savedAt > 30_000) { savedAt = now; p.edit().putLong("steps_last", today).apply(); }
        }
        @Override public void onAccuracyChanged(Sensor sensor, int a) { }
        @Override public void close() {
            if (s != null) sm.unregisterListener(this);
            if (today >= 0) svc.prefs().edit().putLong("steps_last", today).apply();   // the last count, kept
        }
        @Override boolean ownsTap() { return true; }
        @Override boolean still() { return true; }

        @Override void draw(Canvas c, Paint p, long ms) {
            if (s == null) { Scenes.text(p, Lib.font("Silkscreen.ttf"), 10); c.drawText("NO STEP COUNTER", 4, 21, p); return; }
            long n = today < 0 ? svc.prefs().getLong("steps_last", 0) : today;
            Launcher.Icons.draw(c, p, "steps", 2, 6, 24, false);
            Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 18);
            c.drawText(String.valueOf(n), 32, 22, p);
            Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
            c.drawText("STEPS TODAY", 32, 32, p);
            int goal = Math.max(1, svc.prefs().getInt("steps_goal", 6000));
            p.setColor(Color.WHITE);
            c.drawRect(96, 30, 126, 31, p);
            c.drawRect(96, 28, 96 + 30 * Math.min(1f, n / (float) goal), 33, p);
        }
    }

    // ================================================================ Next event
    static final class NextEvent extends Launcher.Applet {
        /** The next appointment. */
        NextEvent() { super("event", "Next event", "予定"); }
        @Override Scenes.Scene open(OuterService svc) {
            return new Scenes.Scene() {
                volatile String when = "READING...", what = ""; long readAt = -60_001; float scroll;
                volatile boolean reading;
                @Override boolean ownsTap() { return true; }
                @Override void onTap() { readAt = -60_001; }   // tap = read again
                @Override int fps() { return 20; }
                /** The calendar is read on its own thread: never on the render thread, which holds the engine lock. */
                void read(long ms) {
                    readAt = ms;
                    if (reading) return;
                    reading = true;
                    new Thread(() -> { try { query(); } finally { reading = false; } }, "outer-nextevent").start();
                }
                /** Looks for the next appointment within a week. */
                void query() {
                    String w = "NOTHING IN 7 DAYS", t = "";
                    long now = System.currentTimeMillis();
                    android.net.Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
                    android.content.ContentUris.appendId(b, now);
                    android.content.ContentUris.appendId(b, now + 7 * 86_400_000L);
                    try (Cursor cur = svc.getContentResolver().query(b.build(),
                            new String[]{CalendarContract.Instances.BEGIN, CalendarContract.Instances.TITLE, CalendarContract.Instances.ALL_DAY},
                            CalendarContract.Instances.END + " > ?", new String[]{String.valueOf(now)}, CalendarContract.Instances.BEGIN + " ASC")) {
                        if (cur != null && cur.moveToFirst()) {
                            long begin = cur.getLong(0);   // K8o: read off the render thread
                            boolean allDay = cur.getInt(2) == 1;
                            Calendar a = Calendar.getInstance(), e = Calendar.getInstance();
                            e.setTimeInMillis(begin);
                            int days = (e.get(Calendar.YEAR) - a.get(Calendar.YEAR)) * 366 + e.get(Calendar.DAY_OF_YEAR) - a.get(Calendar.DAY_OF_YEAR);
                            String day = days <= 0 ? "TODAY" : days == 1 ? "TOMORROW"
                                    : new SimpleDateFormat("EEE d", Locale.ENGLISH).format(e.getTime()).toUpperCase(Locale.ROOT);
                            w = day + (allDay ? "" : "  " + new SimpleDateFormat("HH:mm", Locale.ROOT).format(e.getTime()));
                            t = cur.getString(1) == null ? "(no title)" : cur.getString(1);
                        }
                    } catch (Throwable ex) { w = "NO CALENDAR"; }
                    if (!t.equals(what)) scroll = 0;
                    what = t; when = w;
                }
                @Override void draw(Canvas c, Paint p, long ms) {
                    if (ms - readAt > 60_000) read(ms);
                    Launcher.Icons.draw(c, p, "event", 1, 1, 12, false);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 10);
                    c.drawText(when, 16, 10, p);
                    Scenes.text(p, Typeface.DEFAULT_BOLD, 15);
                    float w = p.measureText(what);
                    if (w <= W - 4) c.drawText(what, 2, 30, p);
                    else {   // too long: it slides past, with a gap before it comes round again
                        scroll = (scroll + 0.8f) % (w + 30);
                        c.drawText(what, 2 - scroll, 30, p);
                        c.drawText(what, 2 - scroll + w + 30, 30, p);
                    }
                }
            };
        }
    }

    // ================================================================ Nightstand
    /** A big still clock with the date and the next alarm. One frame a second. */
    static final class Nightstand extends Launcher.Applet {
        /** A big clock. */
        Nightstand() { super("nightstand", "Nightstand", "置き時計"); }
        @Override Scenes.Scene open(OuterService svc) {
            return new Scenes.Scene() {
                @Override boolean still() { return true; }
                @Override boolean ownsTap() { return true; }
                @Override void draw(Canvas c, Paint p, long ms) {
                    Date now = new Date();
                    Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 24);
                    c.drawText(new SimpleDateFormat("HH:mm", Locale.ROOT).format(now), 2, 28, p);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
                    String d = new SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(now).toUpperCase(Locale.ROOT);
                    c.drawText(d, W - p.measureText(d) - 1, 12, p);
                    android.app.AlarmManager am = svc.getSystemService(android.app.AlarmManager.class);
                    android.app.AlarmManager.AlarmClockInfo ai = am == null ? null : am.getNextAlarmClock();
                    String a = ai == null ? "NO ALARM" : "ALARM " + new SimpleDateFormat("EEE HH:mm", Locale.ENGLISH).format(new Date(ai.getTriggerTime())).toUpperCase(Locale.ROOT);
                    c.drawText(a, W - p.measureText(a) - 1, 26, p);
                }
            };
        }
    }

    // ================================================================ iBeer
    /** A mug of beer that stays level as you tilt the phone. Tip it like a glass to your mouth: once the surface
     *  reaches the rim it pours out over the low edge, until it's empty. Tap = a fresh one. */
    static final class Beer extends Launcher.Applet {
        /** A mug of beer; tip it to drink. */
        Beer() { super("beer", "iBeer", "ビール"); }
        @Override String info() { return "Tip it to drink"; }
        @Override Scenes.Scene open(OuterService svc) { svc.tiltOn(); return new BeerScene(svc); }
    }

    /** The mug, with the beer staying level. */
    static final class BeerScene extends Scenes.Scene implements Closer {
        static final int X0 = 22, X1 = 54, Y0 = 4, Y1 = 33;   // inside of the mug
        static final float XM = (X0 + X1) / 2f, FULL = (X1 - X0 + 1) * (Y1 - Y0);
        float vol = 0.85f;   // how full, 0..1
        boolean pouring; long last = -1;
        final Random r = new Random();
        final float[] bx = new float[10], by = new float[10];
        { for (int i = 0; i < bx.length; i++) { bx[i] = X0 + r.nextInt(X1 - X0); by[i] = Y0 + r.nextInt(Y1 - Y0); } }
        final OuterService svc;
        android.media.SoundPool pool;
        int burpId;
        boolean burped;

        /** Loads the sound for when it is empty. */
        BeerScene(OuterService svc) {
            this.svc = svc;
            pool = new android.media.SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
                    new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            burpId = pool.load(svc, R.raw.burp, 1);
        }

        /** The last drop: a burp, unless the phone is on silent or vibrate. */
        void burp() {
            if (burped || pool == null) return;
            burped = true;
            android.media.AudioManager am = svc.getSystemService(android.media.AudioManager.class);
            if (am != null && am.getRingerMode() == android.media.AudioManager.RINGER_MODE_NORMAL) pool.play(burpId, 1f, 1f, 1, 0, 1f);
        }

        @Override public void close() { if (pool != null) { pool.release(); pool = null; } }
        @Override boolean ownsTap() { return true; }
        @Override void onTap() { vol = 0.85f; burped = false; }
        @Override int fps() { return 25; }

        /** Beer area under the surface y = c + k (x - XM), inside the mug. */
        float area(float c, float k) {
            float a = 0;
            for (int x = X0; x <= X1; x++) a += Y1 - Math.max(Y0, Math.min(Y1, c + k * (x - XM)));
            return a;
        }

        @Override void draw(Canvas cv, Paint p, long ms) {
            PonyFaces.fluidAt = System.currentTimeMillis();   // keeps the tilt sensor on while we're up
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f);
            last = ms;
            float gx = PonyWater.gx, gy = PonyWater.gy;
            float k = gy > 0.08f ? Math.max(-6, Math.min(6, -gx / gy)) : (gx >= 0 ? -6 : 6);   // surface across gravity
            // the most the mug holds at this tilt: surface touching the low rim
            float cRim = Y0 - Math.min(k * (X0 - XM), k * (X1 - XM));
            float cap = gy > 0.08f ? area(cRim, k) : 0;
            pouring = vol * FULL > cap + 1;
            if (pouring) {
                vol = Math.max(0, vol - Math.min(vol * FULL - cap, 0.4f * FULL * dt) / FULL);
                if (vol <= 0.01f) burp();
            }
            // where the surface sits for what's left
            float lo = Y0 - 300, hi = Y1 + 300;
            for (int it = 0; it < 24; it++) { float m = (lo + hi) / 2; if (area(m, k) > vol * FULL) lo = m; else hi = m; }
            float c = (lo + hi) / 2;

            p.reset();
            p.setColor(Color.WHITE);
            // the mug: sides, bottom and a handle
            cv.drawRect(X0 - 2, Y0, X0 - 1, Y1 + 2, p);
            cv.drawRect(X1 + 1, Y0, X1 + 2, Y1 + 2, p);
            cv.drawRect(X0 - 2, Y1 + 1, X1 + 2, Y1 + 2, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
            cv.drawRoundRect(new android.graphics.RectF(X1 + 2, 10, X1 + 10, 26), 4, 4, p);
            p.setStyle(Paint.Style.FILL);
            // the beer, then the bubbles in it, then the head of foam on top
            for (int x = X0; x <= X1; x++) {
                float top = c + k * (x - XM);
                if (top >= Y1) continue;
                float t = Math.max(Y0, top);
                cv.drawRect(x, t + 2, x + 1, Y1 + 1, p);
                if (vol > 0.02f) for (int y = (int) t; y < t + 2 && y < Y1; y++) if (((x + y) & 1) == 0) cv.drawPoint(x, y, p);   // foam
            }
            p.setColor(Color.BLACK);
            for (int i = 0; i < bx.length; i++) {
                by[i] -= (6 + i % 4 * 3) * dt;
                float top = c + k * (bx[i] - XM) + 3;
                if (by[i] < top || by[i] < Y0) { by[i] = Y1; bx[i] = X0 + 1 + r.nextInt(X1 - X0 - 1); }
                if (by[i] > top) cv.drawRect(bx[i], by[i], bx[i] + 1, by[i] + 1, p);
            }
            p.setColor(Color.WHITE);
            if (pouring) {   // a little stream off the low rim
                boolean left = k > 0;
                float rx = left ? X0 - 3 : X1 + 3;
                for (int d = 0; d < 6; d++) cv.drawRect(rx + (left ? -d : d) * 0.6f, Y0 + d * 5 + (ms / 40 % 5), rx + (left ? -d : d) * 0.6f + 1, Y0 + d * 5 + 2 + (ms / 40 % 5), p);
            }
            // what to do, in words
            Scenes.text(p, Lib.font("Silkscreen.ttf"), 10);
            String a, b;
            if (vol <= 0.01f) { a = "EMPTY!"; b = "CHEERS!"; }   // tap still pours a fresh one, no need to say so
            else if (pouring) { a = "GLUG"; b = "GLUG..."; }
            else { a = "TIP IT"; b = "TO DRINK"; }
            cv.drawText(a, 70, 15, p);
            cv.drawText(b, 70, 29, p);
        }
    }

    // ================================================================ LED maker
    /** Tap through the LED effects; the one you leave on stays. Off is one of them. */
    static final class LedMaker extends Launcher.Applet {
        /** The effects of the side light. */
        LedMaker() { super("led", "LED maker", "イルミ"); }
        @Override String info() { return "Side LED effects"; }
        @Override Scenes.Scene open(OuterService svc) {
            return new Scenes.Scene() {
                final Led.Mode[] modes = Led.Mode.values();
                int i = svc.prefs().getBoolean("led_running", false) ? svc.prefs().getInt("led_mode", 0) + 1 : 0;   // 0 = off
                @Override boolean ownsTap() { return true; }
                @Override void onTap() {
                    i = (i + 1) % (modes.length + 1);
                    if (i == 0) svc.ledOff();
                    else { svc.prefs().edit().putInt("led_mode", i - 1).apply(); svc.applyLed(); svc.ledStart(); }
                }
                @Override int fps() { return 20; }
                @Override void draw(Canvas c, Paint p, long ms) {
                    String n = i == 0 ? "OFF" : modes[i - 1].name();
                    Launcher.Icons.draw(c, p, "led", 2, 6, 24, false);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 12);
                    c.drawText(n, 32, 20, p);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
                    c.drawText("TAP: NEXT", 32, 32, p);
                    if (i > 0) {   // a little lamp that blinks along roughly like the LED does
                        long t = ms % 1500;
                        boolean on = modes[i - 1] == Led.Mode.SOLID || (modes[i - 1] == Led.Mode.STROBE ? t % 200 < 60 : t < 750);
                        p.setColor(Color.WHITE);
                        p.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE);
                        c.drawCircle(W - 8, 18, 5, p);
                    }
                }
            };
        }
    }

    // ================================================================ Blinkies
    /** The Blinker GIFs; tap = next GIF. */
    static final class Blinkies extends Launcher.Applet {
        /** The user's GIFs. */
        Blinkies() { super("blinkies", "Blinkies", "ステッカー"); }
        @Override Scenes.Scene open(OuterService svc) {
            SharedPreferences p = svc.prefs();
            return new Scenes.Blinker(Lib.gifsIn(p.getString("gif_folder", "*")), p.getInt("gif_tiles", 1),
                    p.getBoolean("gif_random", true), p.getInt("gif_hold", 4) * 1000);
        }
    }
}
