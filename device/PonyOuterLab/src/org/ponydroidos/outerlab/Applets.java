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
import android.os.Handler;
import android.provider.CalendarContract;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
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
                new Applets2.FindPhone(), new Applets2.Weather(), new NextEvent(), new Applets2.Recorder(), new Applets2.CameraApplet(true),
                new Nightstand()};
    }
    static final String FIRST = "music,timer,torch,camera,games,faces"; static final int MOST = 6;

    /** K10v: up to six applets of your own choice, the rest behind All. */
    static Launcher.Folder root(SharedPreferences p) {
        List<Launcher.Item> all = new ArrayList<>(java.util.Arrays.asList(every())), first = new ArrayList<>();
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
        Typeface font;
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
            font = Lib.SMALL;   // draws clean at these sizes
            menus.clear();
            menus.add(new Launcher.Menu(root(p), font));
            SideKey.noDouble = true;
            lastKey = android.os.SystemClock.uptimeMillis();
            sfxOn();   // K8r
            show();
            svc.log("launcher open");
        }

        /** Closes the launcher and what is open in it. */
        void close() {
            Scenes.Scene old = appletScene; Launcher.Applet a = applet;
            applet = null; appletScene = null;
            menus.clear(); svc.engine.hold = null;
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
            menus.clear(); svc.engine.hold = null;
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
            h.removeCallbacks(timeout); String back = "BACK", shut = "CLOSE", one;
            if (appletScene != null) { String n = appletScene instanceof HoldAware ? ((HoldAware) appletScene).holdName() : null; one = n == null ? back : n; }
            else one = menus.get(menus.size() - 1).cur() instanceof Launcher.Back ? back : "OPEN";
            boolean calm = appletScene != null; SideKey.needMs = SideKey.holdMs + (calm ? Hold.CALM : 0); more = calm ? Hold.CALM_MORE : Hold.MORE;   // K10y
            String two = one.equals(back) || appletScene == null && menus.size() == 1 ? shut : back;
            svc.engine.hold = new Hold(android.os.SystemClock.uptimeMillis(), SideKey.needMs, more, Hold.ELASTIC, one, two, font, 10); svc.engine.wake();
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
                menus.add(new Launcher.Menu((Launcher.Folder) it, font));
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
            h.removeCallbacks(timeout);
            if (appletScene == null && svc.engine.hold == null) h.postDelayed(timeout, 8000);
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
                Scenes.text(p, Lib.SMALL, 10);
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
        Watchfaces() { super("faces", "Themes", "テーマ"); }
        @Override String info() { return PonyFaces.FACES.length + " faces"; }
        @Override Scenes.Scene open(OuterService svc) {
            List<Supplier<Scenes.Scene>> make = new ArrayList<>();
            for (int i = 0; i < PonyFaces.FACES.length; i++) {
                final int f = i;
                make.add(() -> PonyFaces.face(Lib.prefs(svc), f));
            }
            return new Cycler(PonyFaces.FACES, make, svc.prefs().getInt("clock", 0)) {
                @Override void changed(int i) { svc.prefs().edit().putInt("clock", i).apply(); }
            };
        }
    }

    // ================================================================ Music
    static final class Music extends Launcher.Applet {
        /** What is playing, lyrics and the visualizer. */
        Music() { super("music", "Music", "ミュージック"); }
        @Override String info() { return "Now playing, lyrics, visualizer"; }
        @Override Scenes.Scene open(OuterService svc) {
            Typeface tf = Typeface.DEFAULT;
            List<Supplier<Scenes.Scene>> make = new ArrayList<>();
            make.add(() -> new Scenes.NowPlayingScene(Lib.npTemplates(), tf, 40));
            make.add(() -> {
                Scenes.Lyrics l = new Scenes.Lyrics(tf, 40, true, 0, Lib.npTemplates());
                l.size1 = 16; l.size2 = 12; l.sizeOne = 22;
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
            if (v == null) { Scenes.text(p, Lib.SMALL, 10); c.drawText(error, 4, 21, p); return; }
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
                    Scenes.text(p, Lib.DIGITS, 20);
                    String s = String.format(Locale.ROOT, "%02d:%02d.%d", t / 60000 % 100, t / 1000 % 60, t / 100 % 10);
                    c.drawText(s, (W - p.measureText(s)) / 2f, 25, p);
                    Scenes.text(p, Lib.SMALL, 8);
                    String hint = state == 0 ? "TAP = START" : state == 1 ? "TAP = PAUSE" : "TAP = RESET";
                    c.drawText(hint, (W - p.measureText(hint)) / 2f, H - 1, p);
                }
            };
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
                    Scenes.text(p, Lib.SMALL, 10);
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
                    p.reset(); p.setColor(Color.WHITE);
                    PonyFaces.line(c, p, new SimpleDateFormat("HHmm", Locale.ROOT).format(now), 22, 11, 18, 14, 4, 2, 2);
                    Scenes.text(p, Lib.SMALL, 8);
                    String d = new SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(now).toUpperCase(Locale.ROOT);
                    c.drawText(d, (W - p.measureText(d)) / 2f, 7, p);
                    android.app.AlarmManager am = svc.getSystemService(android.app.AlarmManager.class);
                    android.app.AlarmManager.AlarmClockInfo ai = am == null ? null : am.getNextAlarmClock();
                    String a = ai == null ? "NO ALARM" : "ALARM " + new SimpleDateFormat("EEE HH:mm", Locale.ENGLISH).format(new Date(ai.getTriggerTime())).toUpperCase(Locale.ROOT);
                    c.drawText(a, (W - p.measureText(a)) / 2f, 34, p);
                }
            };
        }
    }

    // ================================================================ Blinkies
}
