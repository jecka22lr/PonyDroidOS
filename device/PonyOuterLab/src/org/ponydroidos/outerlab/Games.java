/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.Locale;
import java.util.Random;

/**
 * PonyDroidOS K8q: side-key games on the outer screen. The Games applet is a list (tap = next, hold = play, Back
 * at the end); in a game tap is the action and hold goes back to the list. Best scores are kept. Tap-only games:
 * Floaty, Stacker, Stop at 10.00, Quick draw, Flip, Fishing, Jump rope. K8q also: the 3D tilt games (Road racer,
 * Tube, Ring flyer, Maze): tilt steers, tap is the action, hold is still back. The tilt sensor runs only while one
 * is being played with the lid closed. Cave copter, Lander (hold to thrust) and Beat tap come later.
 */
final class Games {
    static final int W = Scenes.W, H = Scenes.H;
    /** The small font. */
    static Typeface small() { return Lib.font("Silkscreen.ttf"); }

    /** One game: drawn and played inside the Games scene. */
    abstract static class Game {
        final String id, name; final boolean lowerIsBetter;
        boolean over, kept, won; int score; String result = "";   // K8r: kept = the best was saved for this round
        Random r = new Random();
        /** A game with its name and whether less is better, as with times. */
        Game(String id, String name, boolean lowerIsBetter) { this.id = id; this.name = name; this.lowerIsBetter = lowerIsBetter; }
        abstract void reset();
        abstract void tap(long ms);
        /** K8r: stop any looping sound (left the game, or it ended). */
        void quiet() { }
        abstract void step(Canvas c, Paint p, long ms, float dt);
        /** The best result so far. */
        String best(SharedPreferences sp) {
            int b = sp.getInt("best_" + id, -1);
            return b < 0 ? "-" : lowerIsBetter ? fmt(b) : String.valueOf(b);
        }
        /** A result in words. */
        String fmt(int v) { return String.valueOf(v); }
    }

    /** K8r: chiptune sound effects for the games, synthesized (square / triangle / noise, no samples). Written once
     *  as tiny WAVs to Outer Lab's cache, played through a SoundPool that only exists while Games is open. Quiet
     *  unless the ringer is on Normal, and off with Outer Lab > Games > Game sounds. */
    static final class Sfx {
        static final int FLAP = 0, POINT = 1, OVER = 2, BEST = 3, DROP = 4, TICK = 5, GO = 6, FLIP = 7, BITE = 8,
                MISS = 9, JUMP = 10, BRAKE = 11, BOOST = 12, STEP = 13, BUMP = 14, TURN = 15, WIN = 16,
                KICK = 17, HAT = 18, HIT = 19, CLICK = 20, OPEN = 21, SHUT = 22,
                ENGINE = 23;   // the road racer's engine: a looped hum, pitched with the speed
        static final int SQ = 0, NOISE = 1, TRI = 2;
        /** Each sound: segments of {start Hz, end Hz, ms, wave}. */
        static final float[][][] SPEC = {
            {{300, 700, 70, TRI}},                                                          // FLAP
            {{1320, 1320, 45, SQ}, {1760, 1760, 70, SQ}},                                   // POINT
            {{660, 660, 90, SQ}, {520, 520, 90, SQ}, {390, 390, 90, SQ}, {260, 200, 220, SQ}},   // OVER
            {{523, 523, 70, SQ}, {659, 659, 70, SQ}, {784, 784, 70, SQ}, {1047, 1047, 180, SQ}}, // BEST
            {{260, 180, 60, SQ}},                                                           // DROP
            {{1200, 1200, 18, SQ}},                                                         // TICK
            {{1568, 1568, 140, SQ}},                                                        // GO
            {{500, 900, 60, TRI}},                                                          // FLIP
            {{700, 200, 90, TRI}},                                                          // BITE
            {{140, 120, 160, SQ}},                                                          // MISS
            {{350, 700, 90, TRI}},                                                          // JUMP
            {{3000, 1500, 120, NOISE}},                                                     // BRAKE
            {{200, 1200, 220, SQ}},                                                         // BOOST
            {{2000, 800, 35, NOISE}},                                                       // STEP
            {{110, 90, 70, SQ}},                                                            // BUMP
            {{900, 900, 12, SQ}},                                                           // TURN
            {{784, 784, 60, SQ}, {1047, 1047, 60, SQ}, {1319, 1319, 60, SQ}, {1568, 1568, 200, SQ}}, // WIN
            {{150, 50, 90, TRI}},                                                           // KICK (Beat tap)
            {{9000, 7000, 25, NOISE}},                                                      // HAT (Beat tap)
            {{1568, 1568, 35, SQ}},                                                         // HIT (Beat tap)
            {{2400, 2400, 6, TRI}},                                                         // CLICK (launcher: next item)
            {{600, 900, 40, TRI}},                                                          // OPEN (launcher: into an applet)
            {{900, 600, 40, TRI}},                                                          // SHUT (launcher: back out)
        };
        static final int RATE = 22050;
        static android.media.SoundPool pool; static int[] ids; static OuterService svc; static android.media.AudioManager am;

        static int users;   // the launcher and the Games scene share one pool; it goes when both have let go
        /** Loads the sounds, once for everybody who uses them. */
        static synchronized void open(OuterService s) {
            users++;
            if (pool != null) return;
            svc = s; am = s.getSystemService(android.media.AudioManager.class);
            pool = new android.media.SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
                    new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            ids = new int[SPEC.length + 1];
            for (int k = 0; k < SPEC.length; k++) {
                try {
                    java.io.File f = new java.io.File(s.getCacheDir(), "sfx2_" + k + ".wav");   // bump the 1 when SPEC changes
                    if (!f.exists()) try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(wav(SPEC[k])); }
                    ids[k] = pool.load(f.getPath(), 1);
                } catch (Throwable e) { s.log("sfx " + k + ": " + e); }
            }
            try {
                java.io.File f = new java.io.File(s.getCacheDir(), "sfx3_engine.wav");
                if (!f.exists()) try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(engine()); }
                ids[ENGINE] = pool.load(f.getPath(), 1);
            } catch (Throwable e) { s.log("sfx engine: " + e); }
        }

        /** Whether sounds are wanted: not in silent or vibrate. */
        static boolean allowed() {
            return svc.prefs().getBoolean("game_sounds", true)
                    && (am == null || am.getRingerMode() == android.media.AudioManager.RINGER_MODE_NORMAL);
        }

        /** Starts a looping sound; returns its stream (0 = none). */
        static synchronized int loop(int k, float vol) {
            if (pool == null || ids == null || ids[k] == 0 || !allowed()) return 0;
            return pool.play(ids[k], vol, vol, 0, -1, 1f);
        }
        /** Changes how fast a sound plays, for the engine. */
        static synchronized void rate(int stream, float r) { if (pool != null && stream != 0) pool.setRate(stream, Math.max(0.5f, Math.min(2f, r))); }
        /** Stops a sound. */
        static synchronized void stop(int stream) { if (pool != null && stream != 0) pool.stop(stream); }

        /** The engine: a calm, rounded hum at 147 Hz (8 soft harmonics, so a phone speaker that can't play the low
         *  fundamental still carries it) with a slow shallow swell, 60 cycles long (0.41 s) so the loop has no seam. */
        static byte[] engine() {
            final int P = 150, n = P * 60;   // 22050 / 150 = 147 Hz
            float[] raw = new float[n]; float pk = 0;
            for (int i = 0; i < n; i++) {
                double ph = 2 * Math.PI * i / P, v = 0;
                for (int k = 1; k < 9; k++) v += Math.sin(k * ph) / Math.pow(k, 1.9);
                raw[i] = (float) (v * (0.88 + 0.12 * Math.sin(2 * Math.PI * 2 * i / n)));   // 2 slow swells per loop
                pk = Math.max(pk, Math.abs(raw[i]));
            }
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVE".getBytes()).put("fmt ".getBytes()).putInt(16)
                    .putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16)
                    .put("data".getBytes()).putInt(n * 2);
            for (int i = 0; i < n; i++) b.putShort((short) (raw[i] / pk * 0.9f * 32767));
            return b.array();
        }

        /** Lets go of the sounds when nobody uses them any more. */
        static synchronized void release() {
            if (users > 0) users--;
            if (users == 0 && pool != null) { pool.release(); pool = null; }
        }

        /** The launcher's ticks: their own switch (Outer Lab > Launcher > Click sounds). */
        static synchronized void ui(int k) {
            if (pool == null || ids == null || ids[k] == 0 || !svc.prefs().getBoolean("ln_sounds", true)) return;
            if (am != null && am.getRingerMode() != android.media.AudioManager.RINGER_MODE_NORMAL) return;
            pool.play(ids[k], 0.5f, 0.5f, 1, 0, 1f);
        }

        /** Plays a sound. */
        static synchronized void play(int k) {
            if (pool == null || ids == null || ids[k] == 0) return;
            if (!allowed()) return;
            pool.play(ids[k], 0.7f, 0.7f, 1, 0, 1f);
        }

        /** 16-bit mono PCM in a WAV wrapper. */
        static byte[] wav(float[][] segs) {
            int n = 0; for (float[] g : segs) n += (int) (g[2] * RATE / 1000);
            short[] pcm = new short[n]; int at = 0; double ph = 0; float noise = 0; Random rnd = new Random(7);
            for (int si = 0; si < segs.length; si++) {
                float[] g = segs[si]; int len = (int) (g[2] * RATE / 1000);
                boolean last = si == segs.length - 1;
                for (int i = 0; i < len; i++, at++) {
                    float t = i / (float) len, f = g[0] + (g[1] - g[0]) * t;
                    double before = ph; ph += f / RATE;
                    float v;
                    if (g[3] == NOISE) { if ((int) ph != (int) before) noise = rnd.nextFloat() * 2 - 1; v = noise; }
                    else if (g[3] == TRI) { double fr = ph % 1; v = (float) (fr < .5 ? fr * 4 - 1 : 3 - fr * 4); }
                    else v = (ph % 1) < .5 ? 1 : -1;
                    float env = Math.min(1, i / (RATE * .002f)) * Math.min(1, (len - i) / (RATE * .003f));   // no clicks
                    if (last) env *= 1 - t * .6f;                                                          // a little tail
                    pcm[at] = (short) (v * env * 0.32f * 32767);
                }
            }
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVE".getBytes()).put("fmt ".getBytes()).putInt(16)
                    .putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16)
                    .put("data".getBytes()).putInt(n * 2);
            for (short v : pcm) b.putShort(v);
            return b.array();
        }
    }

    /** Every game, in list order (the launcher's Games and the Lid Games app). */
    static Game[] all() {
        return new Game[]{new Floaty(), new Stacker(), new Stop10(), new QuickDraw(), new Flip(), new Fishing(), new JumpRope(),
                new Racer(), new Tube(), new RingFlyer(), new Maze(), new BeatTap(),
                new CaveCopter(), new Lander()};
    }

    /** The games. */
    static final class Applet extends Launcher.Applet {
        Applet() { super("games", "Games", "ゲーム"); }
        @Override String info() { return "14 games"; }
        @Override Scenes.Scene open(OuterService svc) { return new GamesScene(svc); }
    }

    /** The list of games, and the one being played. */
    static final class GamesScene extends Scenes.Scene implements Applets.HoldAware, Applets.Closer {
        final OuterService svc;
        final Game[] games = all();
        int idx; Game playing; long last = -1, overAt = -1, tiltAsked;
        static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

        GamesScene(OuterService svc) { this.svc = svc; Sfx.open(svc); }   // K8r: sounds while Games is open
        @Override public void close() { if (playing != null) playing.quiet(); Sfx.release(); }

        @Override boolean ownsTap() { return true; }
        @Override int fps() { return playing != null ? 30 : 0; }
        @Override boolean still() { return playing == null; }

        @Override void onTap() {
            if (playing == null) { idx = (idx + 1) % (games.length + 1); return; }
            if (playing.over) { if (last - overAt > 600) { playing.reset(); playing.over = false; playing.kept = false; playing.won = false; } return; }   // tap = again
            playing.tap(last);
        }

        /** Lid Games: straight into one game. */
        void play(String id) {
            for (int i = 0; i < games.length; i++) if (games[i].id.equals(id)) { idx = i; playing = games[i]; playing.reset(); playing.over = false; playing.kept = false; playing.won = false; }
        }

        @Override public String holdName() { return playing != null || idx == games.length ? null : "PLAY"; }

        /** Hold: play the game in the list, or back to the list from a game. Back in the list: leave Games. */
        @Override public boolean onHold() {
            if (playing != null) { playing.quiet(); playing = null; return true; }
            if (idx == games.length) return false;
            playing = games[idx];
            playing.reset(); playing.over = false; playing.kept = false; playing.won = false;
            return true;
        }

        /** Moves the game along and draws it, or draws the list. */
        @Override void draw(Canvas c, Paint p, long ms) {
            float dt = last < 0 ? 0 : Math.min(0.1f, (ms - last) / 1000f);
            last = ms;
            if (playing == null) { list(c, p); return; }
            boolean wasOver = playing.over;
            if (playing instanceof Tilt) {   // K8q: the tilt games keep the sensor on (it stops 3 s after they end)
                long now = System.currentTimeMillis();
                PonyFaces.fluidAt = now;
                // not running yet (or the lid was open): ask again about once a second, on Outer Lab's main thread
                if (Tilt.off() && now - tiltAsked > 1000) { tiltAsked = now; MAIN.post(svc::tiltOn); }
            }
            playing.step(c, p, ms, dt);
            if (playing instanceof Tilt && !playing.over && Tilt.off()) {   // lid open: the sensor stays off
                Scenes.text(p, small(), 8); p.setColor(Color.BLACK);
                c.drawRect(0, H - 9, W, H, p); p.setColor(Color.WHITE);
                c.drawText("CLOSE THE LID TO TILT", 2, H - 1, p);
            }
            if (playing.over) {
                // K8r: games that end on a tap (Stacker, Stop at 10.00, Quick draw, Fishing, Maze) were over before
                // this frame, so "just ended" never fired and their bests were never saved
                if (!playing.kept) {
                    playing.kept = true; overAt = ms;
                    Sfx.play(keep(playing) ? Sfx.BEST : playing.won ? Sfx.WIN : Sfx.OVER);   // K8r
                }
                p.reset(); p.setColor(Color.BLACK);
                c.drawRect(14, 6, W - 14, H - 6, p);
                p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE);
                c.drawRect(14.5f, 6.5f, W - 14.5f, H - 6.5f, p);
                Scenes.text(p, small(), 8);
                String a = playing.result, b = "BEST " + playing.best(svc.prefs());
                c.drawText(a, (W - p.measureText(a)) / 2f, 17, p);
                c.drawText(b, (W - p.measureText(b)) / 2f, 27, p);
            }
        }

        /** Saves a new best; true when it was one. */
        boolean keep(Game g) {
            SharedPreferences sp = svc.prefs();
            int b = sp.getInt("best_" + g.id, -1);
            if (g.score >= 0 && (b < 0 || (g.lowerIsBetter ? g.score < b : g.score > b))) { sp.edit().putInt("best_" + g.id, g.score).apply(); return true; }
            return false;
        }

        /** Draws the list with the best results. */
        void list(Canvas c, Paint p) {   // the mockup's list: header with the count, the game, its best
            p.reset(); p.setColor(Color.WHITE);
            c.drawRect(0, 0, W, 11, p);
            Scenes.text(p, small(), 8).setColor(Color.BLACK);
            c.drawText("GAMES", 2, 9, p);
            String n = (idx + 1) + "/" + (games.length + 1);
            c.drawText(n, W - p.measureText(n) - 2, 9, p);
            boolean back = idx == games.length;
            Scenes.text(p, small(), 12);
            c.drawText("> " + (back ? "BACK" : games[idx].name), 3, 25, p);
            Scenes.text(p, small(), 8);
            c.drawText(back ? "HOLD TO LEAVE" : "BEST " + games[idx].best(svc.prefs()) + "   HOLD = PLAY", 3, 35, p);
        }
    }

    // ================================================================ Floaty: tap to float, dodge the gaps
    static final class Floaty extends Game {
        float y, v; float[] gx = new float[3], gy = new float[3]; boolean[] passed = new boolean[3];
        static final int GAP = 9;   // K8r: half the gap (was 7, with a sprite 12 px tall)
        /** Fly between the pipes: a tap goes up. */
        Floaty() { super("floaty", "FLOATY", false); }
        @Override void reset() {
            y = H / 2f; v = 0; score = 0;
            for (int i = 0; i < 3; i++) { gx[i] = W + i * 50; gy[i] = 11 + r.nextInt(H - 21); passed[i] = false; }
        }
        @Override void tap(long ms) { if (!over) { v = -55; Sfx.play(Sfx.FLAP); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                v += 160 * dt; y += v * dt;
                float speed = 32 + score * 1.2f;
                for (int i = 0; i < 3; i++) {
                    gx[i] -= speed * dt;
                    if (gx[i] < -8) { gx[i] += 150; gy[i] = 11 + r.nextInt(H - 21); passed[i] = false; }
                    if (!passed[i] && gx[i] + 6 < 18) { passed[i] = true; score++; Sfx.play(Sfx.POINT); }
                    boolean inX = gx[i] < 22 && gx[i] + 6 > 17;
                    if (inX && (y - 4 < gy[i] - GAP || y + 3 > gy[i] + GAP)) over = true;   // K8r: the box is the sprite
                }
                if (y < 0 || y > H) over = true;
                if (over) result = "SCORE " + score;
            }
            p.reset(); p.setColor(Color.WHITE);
            c.drawRect(18, y - 4, 21, y - 1, p);              // K8r: the balloon (the sprite is y - 4 .. y + 3)
            c.drawRect(19, y - 1, 20, y + 1, p);              // its string
            c.drawRect(17, y + 1, 22, y + 3, p);              // the cat under it
            for (int i = 0; i < 3; i++) {                     // the pipes, with a gap
                c.drawRect(gx[i], 0, gx[i] + 6, gy[i] - GAP, p);
                c.drawRect(gx[i], gy[i] + GAP, gx[i] + 6, H, p);
            }
            Scenes.text(p, small(), 8);
            c.drawText(String.valueOf(score), 2, 8, p);
        }
    }

    // ================================================================ Stacker: tap to drop, overhang is cut off
    static final class Stacker extends Game {
        float bx, bw, dir, lx, lw; int layers;
        /** Stack the blocks: a tap drops one. */
        Stacker() { super("stacker", "STACKER", false); }
        @Override void reset() { lx = 34; lw = 60; bw = 60; bx = 0; dir = 1; layers = 0; score = 0; }
        @Override void tap(long ms) {
            if (over) return;
            float a = Math.max(bx, lx), b = Math.min(bx + bw, lx + lw);
            if (b <= a) { over = true; result = "SCORE " + score; return; }
            lx = a; lw = b - a; bw = lw; layers++; score = layers; Sfx.play(Sfx.DROP);
            bx = dir > 0 ? 0 : W - bw;
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                bx += dir * (40 + layers * 6) * dt;
                if (bx < 0) { bx = 0; dir = 1; }
                if (bx + bw > W) { bx = W - bw; dir = -1; }
            }
            p.reset(); p.setColor(Color.WHITE);
            int shown = Math.min(layers, 5);
            for (int i = 0; i < shown; i++) c.drawRect(lx, H - 4 - i * 5, lx + lw, H - 1 - i * 5, p);   // the tower (top 5)
            float y = H - 4 - shown * 5;
            c.drawRect(bx, y, bx + bw, y + 3, p);           // the moving block
            Scenes.text(p, small(), 12);
            c.drawText(String.valueOf(score), 2, 13, p);
        }
    }

    // ================================================================ Stop at 10.00: the clock hides after 3 s
    static final class Stop10 extends Game {
        long start = -1; long stoppedAt = -1; boolean hid;
        /** Stop the clock at exactly ten seconds, without seeing it. */
        Stop10() { super("stop10", "STOP AT 10.00", true); }
        @Override String fmt(int v) { return String.format(Locale.ROOT, "%.2f", v / 100f); }
        @Override void reset() { start = -1; stoppedAt = -1; score = -1; hid = false; }
        @Override void tap(long ms) {
            if (start < 0 || over) return;
            stoppedAt = ms;
            int cs = (int) ((ms - start) / 10);
            score = Math.abs(cs - 1000);
            over = true;
            result = String.format(Locale.ROOT, "%.2f  OFF BY %.2f", cs / 100f, score / 100f);
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (start < 0) start = ms;
            long t = (stoppedAt > 0 ? stoppedAt : ms) - start;
            if (!hid && t >= 3000) { hid = true; Sfx.play(Sfx.TICK); }   // the clock goes dark
            Scenes.text(p, small(), 8);
            String h = "STOP AT 10.00";
            c.drawText(h, (W - p.measureText(h)) / 2f, 8, p);
            Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 18);
            String s = t < 3000 || over ? String.format(Locale.ROOT, "%05.2f", t / 1000f) : "--.--";
            c.drawText(s, (W - p.measureText(s)) / 2f, 31, p);
        }
    }

    // ================================================================ Quick draw: press when ! shows, not before
    static final class QuickDraw extends Game {
        long start = -1, goAt; boolean went;
        /** Tap as soon as it says so, not before. */
        QuickDraw() { super("quickdraw", "QUICK DRAW", true); }
        @Override String fmt(int v) { return String.format(Locale.ROOT, "%.3f S", v / 1000f); }
        @Override void reset() { start = -1; score = -1; went = false; }
        @Override void tap(long ms) {
            if (start < 0 || over) return;
            over = true;
            if (ms < goAt) { score = -1; result = "TOO SOON!"; return; }
            score = (int) (ms - goAt);
            result = String.format(Locale.ROOT, "%.3f S", score / 1000f);
        }
        /** A small cat. */
        static void cat(Canvas c, Paint p, float x, float y, boolean flip) {   // a little blocky cat, 10x9
            int[] rows = {0b1000000001, 0b1100000011, 0b1111111111, 0b1101111011, 0b1111111111, 0b1111001111, 0b0111111110, 0b0110000110, 0b0110000110};
            for (int r = 0; r < rows.length; r++) for (int k = 0; k < 10; k++)
                if ((rows[r] >> (flip ? k : 9 - k) & 1) == 1) c.drawRect(x + k, y + r, x + k + 1, y + r + 1, p);
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (start < 0) { start = ms; goAt = ms + 1500 + r.nextInt(3500); }
            if (!went && !over && ms >= goAt) { went = true; Sfx.play(Sfx.GO); }
            p.reset(); p.setColor(Color.WHITE);
            cat(c, p, 6, 20, false);
            cat(c, p, W - 16, 20, true);
            if (ms >= goAt && !(over && score < 0)) {
                Scenes.text(p, small(), 16);
                c.drawText("!", (W - p.measureText("!")) / 2f, 17, p);
            }
            if (!over && ms >= goAt + 3000) { over = true; score = -1; result = "TOO SLOW"; }
        }
    }

    // ================================================================ Flip: tap to swap ceiling and floor
    static final class Flip extends Game {
        boolean top; float sw;   // sw: 0 floor .. 1 ceiling, animating
        float[] ox = new float[4]; boolean[] oTop = new boolean[4]; boolean[] passed = new boolean[4];
        /** Run on the floor or the ceiling: a tap changes sides. */
        Flip() { super("flip", "FLIP", false); }
        @Override void reset() {
            top = false; sw = 0; score = 0;
            for (int i = 0; i < 4; i++) { ox[i] = W + 20 + i * 45 + r.nextInt(15); oTop[i] = r.nextBoolean(); passed[i] = false; }
        }
        @Override void tap(long ms) { if (!over) { top = !top; Sfx.play(Sfx.FLIP); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                sw += ((top ? 1 : 0) - sw) * Math.min(1, dt * 14);
                float speed = 45 + score * 1.5f;
                for (int i = 0; i < 4; i++) {
                    ox[i] -= speed * dt;
                    if (ox[i] < -8) { ox[i] += 180; oTop[i] = r.nextBoolean(); passed[i] = false; }
                    if (!passed[i] && ox[i] + 8 < 10) { passed[i] = true; score++; Sfx.play(Sfx.TICK); }
                    boolean hitX = ox[i] < 16 && ox[i] + 8 > 10;
                    boolean atTop = sw > 0.5f;
                    if (hitX && oTop[i] == atTop && Math.abs(sw - (atTop ? 1 : 0)) < 0.35f) { over = true; result = "SCORE " + score; }
                }
            }
            p.reset(); p.setColor(Color.WHITE);
            c.drawRect(0, 0, W, 2, p); c.drawRect(0, H - 2, W, H, p);   // ceiling and floor
            float y = 3 + (1 - sw) * (H - 13);                            // the runner, sliding between them
            c.drawRect(10, y, 16, y + 7, p);
            if (((ms / 120) & 1) == 0) c.drawRect(11, sw > 0.5f ? y - 1 : y + 7, 13, sw > 0.5f ? y : y + 8, p);   // running legs
            for (int i = 0; i < 4; i++) c.drawRect(ox[i], oTop[i] ? 2 : H - 10, ox[i] + 8, oTop[i] ? 10 : H - 2, p);
            Scenes.text(p, small(), 8);
            c.drawText(String.valueOf(score), W - 14, 11, p);
        }
    }

    // ================================================================ Fishing: tap the moment the float dips
    static final class Fishing extends Game {
        long biteAt, biteUntil, nextAt; int strikes; long flashUntil; String flash = "";
        /** Tap when a fish bites. */
        Fishing() { super("fishing", "FISHING", false); }
        @Override void reset() { score = 0; strikes = 0; biteAt = -1; nextAt = -1; flash = ""; }
        @Override void tap(long ms) {
            if (over) return;
            if (biteAt >= 0 && ms >= biteAt && ms <= biteUntil) { score++; flash = "CAUGHT!"; Sfx.play(Sfx.POINT); biteAt = -1; nextAt = ms + 900 + r.nextInt(2500); }
            else { strikes++; flash = "TOO SOON"; if (strikes < 3) Sfx.play(Sfx.MISS); }
            flashUntil = ms + 700;
            if (strikes >= 3) { over = true; result = "FISH " + score; }
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (nextAt < 0) nextAt = ms + 1200 + r.nextInt(2500);
            if (!over && biteAt < 0 && ms >= nextAt) { biteAt = ms; biteUntil = ms + Math.max(220, 520 - score * 20); Sfx.play(Sfx.BITE); }
            if (!over && biteAt >= 0 && ms > biteUntil) {   // missed it
                strikes++; flash = "MISSED"; flashUntil = ms + 700; biteAt = -1; nextAt = ms + 900 + r.nextInt(2500);
                if (strikes < 3) Sfx.play(Sfx.MISS);
                if (strikes >= 3) { over = true; result = "FISH " + score; }
            }
            boolean biting = biteAt >= 0 && ms >= biteAt;
            p.reset(); p.setColor(Color.WHITE);
            for (int x = 0; x < W; x += 6) c.drawRect(x, 22 + ((x / 6 + ms / 300) % 2), x + 4, 23 + ((x / 6 + ms / 300) % 2), p);   // water
            c.drawLine(0, 2, 70, 14, p);                                   // the rod
            c.drawLine(70, 14, 70, biting ? 23 : 18, p);                   // the line
            float fy = biting ? 22 : 17 + (float) Math.sin(ms / 400.0) * 1.5f;
            c.drawRect(68, fy, 73, fy + 4, p);                             // the float
            if (biting) { Scenes.text(p, small(), 8); c.drawText("BITE!", W - 34, 9, p); }
            Scenes.text(p, small(), 8);
            c.drawText(score + "  " + "XXX".substring(0, Math.min(3, strikes)), 2, H - 2, p);
            if (ms < flashUntil) c.drawText(flash, W - p.measureText(flash) - 2, H - 2, p);
        }
    }

    // ================================================================ Jump rope: faster every 10 jumps
    static final class JumpRope extends Game {
        float phase, jumpT = -1; float speed;
        /** Tap to jump over the rope. */
        JumpRope() { super("jumprope", "JUMP ROPE", false); }
        @Override void reset() { phase = 0; jumpT = -1; score = 0; speed = 0.9f; }
        @Override void tap(long ms) { if (!over && jumpT < 0) { jumpT = 0; Sfx.play(Sfx.JUMP); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                float before = phase;
                phase = (phase + dt * speed) % 1f;
                if (jumpT >= 0) { jumpT += dt; if (jumpT > 0.42f) jumpT = -1; }
                boolean underFeet = before < 0.5f && phase >= 0.5f;   // the rope passes the bottom
                if (underFeet) {
                    if (jumpT > 0.06f && jumpT < 0.38f) { score++; if (score % 10 == 0) { speed += 0.18f; Sfx.play(Sfx.POINT); } else Sfx.play(Sfx.TICK); }
                    else { over = true; result = "JUMPS " + score; }
                }
            }
            float lift = jumpT < 0 ? 0 : (float) Math.sin(Math.min(1, jumpT / 0.42f) * Math.PI) * 9;
            p.reset(); p.setColor(Color.WHITE);
            c.drawRect(0, H - 1, W, H, p);
            QuickDraw.cat(c, p, 59, H - 10 - lift, false);               // the jumper
            c.drawRect(20, 4, 24, H - 1, p); c.drawRect(104, 4, 108, H - 1, p);   // the two turners
            float ry = 6 + (float) (Math.cos(phase * 2 * Math.PI) * -0.5 + 0.5) * (H - 8);   // the rope's lowest point
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
            android.graphics.Path rope = new android.graphics.Path();
            rope.moveTo(24, 6); rope.quadTo(64, ry * 2 - 6, 104, 6);
            c.drawPath(rope, p);
            p.setStyle(Paint.Style.FILL);
            Scenes.text(p, small(), 8);
            c.drawText(String.valueOf(score), 2, 9, p);
        }
    }

    // ================================================================ the 3D tilt games
    /** A tilt game: steering comes from the accelerometer, -1 (left) .. 1 (right). */
    abstract static class Tilt extends Game {
        /** A game that is steered by tilting. */
        Tilt(String id, String name, boolean lower) { super(id, name, lower); }
        /** The sensor isn't running (lid open, or not started yet): the values sit at their resting defaults. */
        static boolean off() { return PonyWater.gx == 0f && PonyWater.gy == 1f; }
        /** How far the phone is tilted, from -1 to 1. */
        static float steer() { return Math.max(-1f, Math.min(1f, PonyWater.gx * 1.6f)); }   // ~35 degrees = full lock
        /** Keeps a value between two others. */
        static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    }

    // ---------------------------------------------------------------- Road racer: tilt to steer, tap to brake
    static final class Racer extends Tilt {
        static final int HZ = 12;   // horizon
        float pos, speed, px, curve, target, nextBend, brakeT, scenery;
        float[] cz = new float[3], cx = new float[3];
        int engine; float engineRate = -1;   // K8r: the engine hum's stream and its last pitch
        /** Road racer: tilt to steer, tap to brake. */
        Racer() { super("racer", "ROAD RACER", false); }
        @Override void quiet() { Sfx.stop(engine); engine = 0; engineRate = -1; }
        @Override void reset() {
            quiet();
            pos = 0; speed = 0; px = 0; curve = 0; target = 0; nextBend = 150; brakeT = 0; scenery = 0; score = 0;
            for (int i = 0; i < 3; i++) { cz[i] = 80 + i * 70; cx[i] = (r.nextFloat() - .5f) * 1.2f; }
        }
        @Override void tap(long ms) { if (!over) { brakeT = 0.5f; Sfx.play(Sfx.BRAKE); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                boolean off = Math.abs(px) > 1.05f;
                float top = off ? 30 : 75 + pos / 400f;
                if (brakeT > 0) { brakeT -= dt; speed = Math.max(0, speed - 90 * dt); }
                else speed += ((top > speed) ? 22 : -60) * dt;
                int lapWas = (int) (pos / 2000);
                pos += speed * dt;
                if ((int) (pos / 2000) != lapWas) Sfx.play(Sfx.POINT);   // a new lap
                if (pos > nextBend) { target = (r.nextInt(5) - 2) / 2f; nextBend = pos + 120 + r.nextInt(200); }
                curve += (target - curve) * Math.min(1, dt * 0.8f);
                px += steer() * dt * 2.2f - curve * speed / 75f * dt * 1.1f;   // steering against the bend's pull
                px = clamp(px, -1.6f, 1.6f);
                scenery += curve * speed * dt * 0.05f;
                for (int i = 0; i < 3; i++) {
                    cz[i] -= (speed - 40) * dt;   // the other cars do 40
                    if (cz[i] < -10 || cz[i] > 260) { cz[i] = 200 + r.nextInt(60); cx[i] = (r.nextFloat() - .5f) * 1.3f; }
                    if (cz[i] > 2 && cz[i] < 8 && Math.abs(cx[i] - px) < 0.32f) { over = true; result = "DIST " + score + " M"; }
                }
                score = (int) (pos / 4);
                if (engine == 0) { engine = Sfx.loop(Sfx.ENGINE, 0.42f); engineRate = 0.85f; }
                // calm: a narrow pitch range (0.85 idle .. ~1.1 cruising), eased over ~0.6 s so it settles
                float goal = 0.85f + speed / 300f, er = engineRate + (goal - engineRate) * Math.min(1, dt / 0.6f);
                if (Math.abs(er - engineRate) > 0.004f || engineRate < 0) { engineRate = er; Sfx.rate(engine, er); }
            }
            if (over && engine != 0) quiet();
            p.reset(); p.setColor(Color.WHITE);
            // the mountains on the horizon, sliding with the bends
            float sh = scenery * 20;
            for (int x = 0; x < W; x++) {
                float u = x + sh;
                int hgt = (int) (3 + 2.5f * Math.sin(u * 0.09f) + 1.8f * Math.sin(u * 0.23f + 1));
                if (hgt > 0) c.drawRect(x, HZ - hgt, x + 1, HZ - hgt + 1, p);
            }
            c.drawRect(0, HZ, W, HZ + 1, p);
            for (int y = HZ + 1; y < H; y++) {   // the road, a row at a time
                float k = (y - HZ) / (float) (H - HZ);            // 0 at the horizon, 1 at the bottom
                float z = 6 / k;                                 // distance of this row
                float half = 3 + k * 58;
                float cx0 = W / 2f + curve * (1 - k) * (1 - k) * 46 - px * half;
                boolean dash = ((pos + z * 4) % 16) < 8;
                if (dash || k > .9f) { c.drawRect(cx0 - half, y, cx0 - half + 1, y + 1, p); c.drawRect(cx0 + half, y, cx0 + half + 1, y + 1, p); }
                if (dash && ((pos + z * 4) % 32) < 8) c.drawRect(cx0, y, cx0 + 1, y + 1, p);   // centre line
            }
            for (int i = 0; i < 3; i++) {   // the other cars
                if (cz[i] < 3 || cz[i] > 200) continue;
                float k = Math.min(1, 6 / cz[i] * 1.2f); int y = (int) (HZ + k * (H - HZ));
                float half = 3 + k * 58, cx0 = W / 2f + curve * (1 - k) * (1 - k) * 46 - px * half;
                float x = cx0 + cx[i] * half, w = Math.max(2, 12 * k), h = Math.max(1, 5 * k);
                p.setStyle(Paint.Style.STROKE); c.drawRect(x - w / 2, y - h, x + w / 2, y, p); p.setStyle(Paint.Style.FILL);
            }
            int cxp = W / 2 - 6, cy = H - 6;   // your car
            c.drawRect(cxp + 3, cy, cxp + 9, cy + 1, p); c.drawRect(cxp, cy + 1, cxp + 12, cy + 4, p);
            p.setColor(Color.BLACK); c.drawRect(cxp + 4, cy + 1, cxp + 8, cy + 2, p); p.setColor(Color.WHITE);
            c.drawRect(cxp, cy + 4, cxp + 3, cy + 6, p); c.drawRect(cxp + 9, cy + 4, cxp + 12, cy + 6, p);
            Scenes.text(p, small(), 8);
            c.drawText("LAP " + (1 + (int) (pos / 2000)), 1, 7, p);
            String sc = String.valueOf(score); c.drawText(sc, W - p.measureText(sc) - 1, 7, p);
        }
    }

    // ---------------------------------------------------------------- Tube: tilt to roll the tunnel, tap to jump
    static final class Tube extends Tilt {
        static final int N = 6;
        float rot, dist, jumpT = -1, speed;
        float[] oz = new float[N], oa = new float[N];
        /** Through the tube: tilt to turn, tap to jump. */
        Tube() { super("tube", "TUBE", false); }
        @Override void reset() {
            rot = 0; dist = 0; jumpT = -1; speed = 6; score = 0;
            for (int i = 0; i < N; i++) { oz[i] = 4 + i * 2.2f; oa[i] = r.nextFloat() * 6.283f; }
        }
        @Override void tap(long ms) { if (!over && jumpT < 0) { jumpT = 0; Sfx.play(Sfx.JUMP); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            final float CX = W / 2f, CY = H / 2f;
            if (!over) {
                rot += steer() * dt * 3.2f;
                speed = 6 + dist / 60f;
                dist += speed * dt;
                if (jumpT >= 0) { jumpT += dt; if (jumpT > .55f) jumpT = -1; }
                for (int i = 0; i < N; i++) {
                    oz[i] -= speed * dt;
                    if (oz[i] < 0.6f) {
                        float d = (float) Math.atan2(Math.sin(oa[i] + rot - Math.PI / 2), Math.cos(oa[i] + rot - Math.PI / 2));
                        if (Math.abs(d) < 0.42f && jumpT < 0) { over = true; result = "DIST " + score; }
                        oz[i] += N * 2.2f; oa[i] = r.nextFloat() * 6.283f; if (!over) { score++; Sfx.play(Sfx.TICK); }
                    }
                }
            }
            p.reset(); p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE);
            for (int k = 0; k < 7; k++) {   // the rings of the tunnel, coming at you
                float z = 0.8f + ((k * 1.4f - dist) % 9.8f + 9.8f) % 9.8f;
                float rx = 62 / z, ry = 17 / z;
                c.drawOval(CX - rx, CY - ry, CX + rx, CY + ry, p);
            }
            for (int k = 0; k < 8; k++) {   // the seams along it, turning as you roll
                double a = rot + k * Math.PI / 4;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                c.drawLine(CX + ca * 6, CY + sa * 1.6f, CX + ca * 80, CY + sa * 22, p);
            }
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < N; i++) {   // the blocks on the wall
                if (oz[i] < 0.6f) continue;
                double a = oa[i] + rot;
                float x = CX + (float) Math.cos(a) * 62 / oz[i], y = CY + (float) Math.sin(a) * 17 / oz[i], s = Math.max(1, 7 / oz[i]);
                c.drawRect(x - s, y - s * .6f, x + s, y + s * .6f, p);
            }
            float lift = jumpT < 0 ? 0 : (float) Math.sin(jumpT / .55f * Math.PI) * 9;   // you, at the bottom
            float y = H - 4 - lift;
            c.drawRect(CX - 3, y - 2, CX + 3, y + 1, p); c.drawRect(CX - 1, y - 4, CX + 1, y - 2, p);
            Scenes.text(p, small(), 8);
            c.drawText(String.valueOf(score), 1, 7, p);
        }
    }

    // ---------------------------------------------------------------- Ring flyer: tilt to aim, tap to boost, 45 s
    static final class RingFlyer extends Tilt {
        static final int N = 4;
        float ax, ay, gy0, t, boostT, ground;
        float[] rx = new float[N], ry = new float[N], rz = new float[N];
        /** Fly through the rings: tilt to steer, tap to go faster. */
        RingFlyer() { super("rings", "RING FLYER", false); }
        @Override void reset() {
            ax = 0; ay = 0; gy0 = Float.NaN; t = 45; boostT = 0; ground = 0; score = 0;
            for (int i = 0; i < N; i++) place(i, 6 + i * 5);
        }
        /** Puts a ring somewhere further on. */
        void place(int i, float z) { rz[i] = z; rx[i] = (r.nextFloat() - .5f) * 1.6f; ry[i] = (r.nextFloat() - .5f) * 1.0f; }
        @Override void tap(long ms) { if (!over) { boostT = 1f; Sfx.play(Sfx.BOOST); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                if (Float.isNaN(gy0) && !off()) gy0 = PonyWater.gy;   // the way you hold it now = level flight
                float up = Float.isNaN(gy0) ? 0 : clamp((PonyWater.gy - gy0) * 2.5f, -1, 1);
                ax += (steer() - ax) * Math.min(1, dt * 4); ay += (up - ay) * Math.min(1, dt * 4);
                if (boostT > 0) boostT -= dt;
                float v = boostT > 0 ? 12 : 6;
                ground += v * dt;
                t -= dt; if (t <= 0) { t = 0; over = true; result = "RINGS " + score; }
                for (int i = 0; i < N; i++) {
                    rz[i] -= v * dt;
                    if (rz[i] < 0.5f) {
                        if (Math.abs(rx[i] - ax) < 0.3f && Math.abs(ry[i] - ay) < 0.3f) { score++; Sfx.play(Sfx.POINT); }
                        place(i, rz[(i + N - 1) % N] + 5);
                    }
                }
            }
            p.reset(); p.setColor(Color.WHITE);
            float hz = 22 + ay * 10;   // the horizon dips as you climb
            c.drawRect(0, hz, W, hz + 1, p);
            for (int k = 1; k < 6; k++) {   // dots on the ground, rushing past
                float z = ((k * 1.5f - ground) % 7.5f + 7.5f) % 7.5f + 0.4f;
                float y = hz + 14 / z;
                if (y >= H) continue;
                for (int j = -6; j <= 6; j++) { float x = W / 2f + (j * 0.6f - ax) * 50 / z; c.drawRect(x, y, x + 1, y + 1, p); }
            }
            p.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < N; i++) {   // the rings
                if (rz[i] < 0.5f || rz[i] > 16) continue;
                float x = W / 2f + (rx[i] - ax) * 60 / rz[i], y = 16 + (ry[i] - ay) * -30 / rz[i], rr = 9 / rz[i];
                c.drawOval(x - rr, y - rr, x + rr, y + rr, p);
            }
            p.setStyle(Paint.Style.FILL);   // your plane, a little wedge
            float sx = W / 2f, sy = H - 6;
            c.drawRect(sx - 7, sy, sx + 7, sy + 1, p); c.drawRect(sx - 2, sy - 2, sx + 2, sy + 2, p); c.drawRect(sx - 1, sy - 4, sx + 1, sy - 2, p);
            if (boostT > 0 && ((ms / 80) & 1) == 0) c.drawRect(sx - 1, sy + 2, sx + 1, sy + 4, p);
            Scenes.text(p, small(), 8);
            c.drawText("RINGS " + score, 1, 7, p);
            String tt = String.valueOf((int) Math.ceil(t)); c.drawText(tt, W - p.measureText(tt) - 1, 7, p);
        }
    }

    // ---------------------------------------------------------------- Maze: tilt to turn, tap to walk, find the star
    static final class Maze extends Tilt {
        static final int M = 7;
        boolean[][] wallE = new boolean[M][M], wallS = new boolean[M][M]; boolean[][] seen = new boolean[M][M];
        int x, y, dir, sx, sy; float t, bumpT; boolean centred = true;
        static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};
        /** Find the way out: tilt to turn, tap to walk. */
        Maze() { super("maze", "MAZE", true); }
        @Override String fmt(int v) { return String.format(Locale.ROOT, "%.1fs", v / 10f); }
        @Override void reset() {
            for (int i = 0; i < M; i++) for (int j = 0; j < M; j++) { wallE[i][j] = wallS[i][j] = true; seen[i][j] = false; }
            boolean[][] vis = new boolean[M][M];
            java.util.ArrayDeque<int[]> st = new java.util.ArrayDeque<>();   // a random depth-first maze
            st.push(new int[]{0, 0}); vis[0][0] = true;
            while (!st.isEmpty()) {
                int[] c = st.peek(); int[] ord = {0, 1, 2, 3};
                for (int i = 3; i > 0; i--) { int k = r.nextInt(i + 1), tmp = ord[i]; ord[i] = ord[k]; ord[k] = tmp; }
                boolean moved = false;
                for (int d : ord) {
                    int nx = c[0] + DX[d], ny = c[1] + DY[d];
                    if (nx < 0 || ny < 0 || nx >= M || ny >= M || vis[nx][ny]) continue;
                    open(c[0], c[1], d); vis[nx][ny] = true; st.push(new int[]{nx, ny}); moved = true; break;
                }
                if (!moved) st.pop();
            }
            x = 0; y = 0; dir = 1; t = 0; bumpT = 0; centred = true; score = 0;
            sx = M - 1; sy = M - 1; seen[0][0] = true;
        }
        /** Takes away a wall. */
        void open(int cx, int cy, int d) {
            if (d == 0) wallS[cx][cy - 1] = false; else if (d == 2) wallS[cx][cy] = false;
            else if (d == 1) wallE[cx][cy] = false; else wallE[cx - 1][cy] = false;
        }
        /** Whether there is a wall on that side. */
        boolean wall(int cx, int cy, int d) {
            int nx = cx + DX[d], ny = cy + DY[d];
            if (nx < 0 || ny < 0 || nx >= M || ny >= M) return true;
            return d == 0 ? wallS[cx][cy - 1] : d == 2 ? wallS[cx][cy] : d == 1 ? wallE[cx][cy] : wallE[cx - 1][cy];
        }
        @Override void tap(long ms) {
            if (over) return;
            if (wall(x, y, dir)) { bumpT = 0.25f; Sfx.play(Sfx.BUMP); return; }
            x += DX[dir]; y += DY[dir]; seen[x][y] = true;
            if (!(x == sx && y == sy)) Sfx.play(Sfx.STEP);
            if (x == sx && y == sy) { over = true; won = true; score = Math.max(1, (int) (t * 10)); result = "FOUND IN " + fmt(score); }
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                t += dt; if (bumpT > 0) bumpT -= dt;
                float s = steer();   // a firm tilt turns a quarter; level it to turn again
                if (centred && Math.abs(s) > 0.55f) { dir = (dir + (s > 0 ? 1 : 3)) % 4; centred = false; Sfx.play(Sfx.TURN); }
                else if (Math.abs(s) < 0.25f) centred = true;
            }
            p.reset(); p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE);
            final float CX = 43, CY = H / 2f;   // the corridor view on the left, compass and time, then the map
            final float[] hw = {43, 28, 17, 10, 5.5f}, hh = {17.5f, 11, 6.5f, 3.8f, 2};
            int cx = x, cy = y; int L = (dir + 3) % 4, R = (dir + 1) % 4;
            for (int d = 0; d < 4; d++) {
                float a = hw[d], b = hh[d], a2 = hw[d + 1], b2 = hh[d + 1];
                if (wall(cx, cy, L)) { c.drawLine(CX - a, CY - b, CX - a2, CY - b2, p); c.drawLine(CX - a, CY + b, CX - a2, CY + b2, p); }
                else { c.drawLine(CX - a, CY - b2, CX - a2, CY - b2, p); c.drawLine(CX - a, CY + b2, CX - a2, CY + b2, p); }
                if (wall(cx, cy, R)) { c.drawLine(CX + a, CY - b, CX + a2, CY - b2, p); c.drawLine(CX + a, CY + b, CX + a2, CY + b2, p); }
                else { c.drawLine(CX + a, CY - b2, CX + a2, CY - b2, p); c.drawLine(CX + a, CY + b2, CX + a2, CY + b2, p); }
                c.drawLine(CX - a2, CY - b2, CX - a2, CY + b2, p); c.drawLine(CX + a2, CY - b2, CX + a2, CY + b2, p);
                if (cx == sx && cy == sy && d > 0) star(c, p, CX, CY + b * .3f, b * .5f, ms);
                if (wall(cx, cy, dir)) { c.drawLine(CX - a2, CY - b2, CX + a2, CY - b2, p); c.drawLine(CX - a2, CY + b2, CX + a2, CY + b2, p); break; }
                cx += DX[dir]; cy += DY[dir];
                if (d == 3 && cx == sx && cy == sy) star(c, p, CX, CY, 2, ms);
            }
            if (bumpT > 0) c.drawRect(1, 1, 86, H - 2, p);   // bumped into a wall
            p.setStyle(Paint.Style.FILL);   // the map: the cells you've walked, you as a blinking dot, the star's corner
            int mx = W - 4 * M - 3, my = 2;
            for (int i = 0; i < M; i++) for (int j = 0; j < M; j++) if (seen[i][j]) c.drawRect(mx + i * 4 + 1, my + j * 4 + 1, mx + i * 4 + 3, my + j * 4 + 3, p);
            p.setStyle(Paint.Style.STROKE); c.drawRect(mx - .5f, my - .5f, mx + 4 * M + .5f, my + 4 * M + .5f, p); p.setStyle(Paint.Style.FILL);
            if (((ms / 250) & 1) == 0) { p.setColor(Color.BLACK); c.drawRect(mx + x * 4 + 1, my + y * 4 + 1, mx + x * 4 + 3, my + y * 4 + 3, p); p.setColor(Color.WHITE); }
            c.drawRect(mx + sx * 4 + 1, my + sy * 4 + 1, mx + sx * 4 + 3, my + sy * 4 + 3, p);
            Scenes.text(p, small(), 8);
            c.drawText("NESW".substring(dir, dir + 1), 89, 9, p);
            String ts = String.valueOf((int) t); c.drawText(ts, mx - 2 - p.measureText(ts), H - 2, p);
        }
        /** A star. */
        static void star(Canvas c, Paint p, float x, float y, float r, long ms) {
            r = Math.max(1.5f, r) * (1 + 0.15f * (float) Math.sin(ms / 150.0));
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(x - r, y, x + r, y, p); c.drawLine(x, y - r, x, y + r, p);
            c.drawLine(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, p); c.drawLine(x - r * .7f, y + r * .7f, x + r * .7f, y - r * .7f, p);
        }
    }

    // ================================================================ Beat tap: tap as the notes cross the line
    static final class BeatTap extends Game {
        static final int HITX = 18; static final float PXB = 34;   // pixels per beat
        final java.util.ArrayList<double[]> notes = new java.util.ArrayList<>();   // {beat, 0 waiting / 1 hit / 2 missed}
        double beat, genUpTo, lastNote; long lastUp; float bpm; int lives, combo, hits, nextBeat; String judge = ""; long judgeUntil;
        /** Tap on the beat. */
        BeatTap() { super("beattap", "BEAT TAP", false); }
        @Override void reset() {
            notes.clear(); beat = 0; genUpTo = 4; lastNote = -9; lastUp = -1; bpm = 96;
            lives = 3; combo = 0; hits = 0; nextBeat = 0; score = 0; judge = "";
        }
        /** Which beat it is now, by the clock and not by the pictures, so it stays exact. */
        double now() { return beat + (lastUp < 0 ? 0 : (android.os.SystemClock.uptimeMillis() - lastUp) * bpm / 60000.0); }
        /** Shows how good the tap was. */
        void say(String j) { judge = j; judgeUntil = android.os.SystemClock.uptimeMillis() + 500; }
        @Override void tap(long ms) {
            if (over) return;
            double b = now(), bestD = 9; double[] best = null;
            for (double[] n : notes) if (n[1] == 0 && Math.abs(n[0] - b) < bestD) { bestD = Math.abs(n[0] - b); best = n; }
            double sec = bestD * 60 / bpm;
            if (best != null && sec < 0.13) {   // the clock is the real time of the tap, not the frame's
                best[1] = 1; combo++; hits++;
                score += sec < 0.06 ? 2 : 1; say(sec < 0.06 ? "PERFECT" : "GOOD");
                Sfx.play(Sfx.HIT);
                if (hits % 16 == 0 && bpm < 150) bpm += 6;   // a little faster every 16 notes
            } else { combo = 0; say("EARLY"); }
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            long up = android.os.SystemClock.uptimeMillis();
            if (!over) {
                if (lastUp >= 0) beat += Math.min(250, up - lastUp) * bpm / 60000.0;   // a pause doesn't skip notes
                lastUp = up;
                while (nextBeat <= beat) { Sfx.play(nextBeat % 2 == 0 ? Sfx.KICK : Sfx.HAT); nextBeat++; }   // the beat
                while (genUpTo < beat + 6) {   // notes on eighths: most on the beat, some in between
                    boolean on = genUpTo % 1 == 0;
                    if (genUpTo - lastNote >= 0.5 && r.nextFloat() < (on ? 0.6f : 0.25f)) { notes.add(new double[]{genUpTo, 0}); lastNote = genUpTo; }
                    genUpTo += 0.5;
                }
                double late = 0.13 * bpm / 60;
                for (java.util.Iterator<double[]> it = notes.iterator(); it.hasNext(); ) {
                    double[] n = it.next();
                    if (n[1] == 0 && n[0] < beat - late) {
                        n[1] = 2; combo = 0; lives--; say("MISS");
                        if (lives <= 0) { over = true; result = "SCORE " + score; } else Sfx.play(Sfx.MISS);
                    }
                    if (n[0] < beat - 1 || n[1] == 1) it.remove();
                }
            }
            p.reset(); p.setColor(Color.WHITE);
            for (int x = 0; x < W; x += 4) { c.drawRect(x, 12, x + 2, 13, p); c.drawRect(x, 26, x + 2, 27, p); }   // the lane
            double frac = beat % 1;
            c.drawRect(HITX - 1, 9, HITX + (frac < 0.15 ? 2 : 1), 30, p);   // the line, thicker on the beat
            for (double[] n : notes) {
                if (n[1] != 0) continue;
                float x = (float) (HITX + (n[0] - beat) * PXB);
                if (x > W + 4) continue;
                c.drawRect(x - 2, 15, x + 2, 24, p);
            }
            Scenes.text(p, small(), 8);
            c.drawText(String.valueOf(score), 2, 8, p);
            if (combo > 1) { String cb = "x" + combo; c.drawText(cb, W - p.measureText(cb) - 2, 8, p); }
            if (android.os.SystemClock.uptimeMillis() < judgeUntil) c.drawText(judge, (W - p.measureText(judge)) / 2f, 8, p);
            c.drawText("XXX".substring(0, Math.max(0, lives)), W - 16, H - 1, p);
        }
    }

    // ================================================================ Cave copter: tap switches climb / dive
    /** K8s: the copter always moves: tap flips it between climbing and diving (no hold, hold is back). The cave
     *  narrows and wiggles more the further you get; pillars hang in the middle now and then. */
    static final class CaveCopter extends Game {
        static final int COLS = W / 4 + 2;
        float[] top = new float[COLS], bot = new float[COLS]; float scroll, y, vy, mid, gap, pillarAt = -1, pillarY;
        boolean up; float dist; int smoke, ticked;
        static final int PH = 4;   // K8t: block height (was 6, right in the middle)
        /** Helicopter in a cave: a tap changes between up and down. */
        CaveCopter() { super("copter", "CAVE COPTER", false); }
        @Override void reset() {
            mid = H / 2f; gap = 30; scroll = 0; dist = 0; y = H / 2f; vy = 0; up = false; score = 0; pillarAt = -1; ticked = 0;
            for (int i = 0; i < COLS; i++) { top[i] = mid - gap / 2; bot[i] = mid + gap / 2; }
        }
        @Override void tap(long ms) { if (!over) { up = !up; Sfx.play(Sfx.FLIP); } }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                float speed = 34 + dist / 40;
                dist += speed * dt; score = (int) (dist / 10);
                vy += ((up ? -32 : 32) - vy) * Math.min(1, dt * 5);   // eases into the climb or dive
                y += vy * dt;
                scroll += speed * dt;
                while (scroll >= 4) {   // a new column of cave on the right
                    scroll -= 4;
                    System.arraycopy(top, 1, top, 0, COLS - 1); System.arraycopy(bot, 1, bot, 0, COLS - 1);
                    gap = Math.max(15, 30 - dist / 120);
                    mid += (r.nextFloat() - .5f) * Math.min(6, 2 + dist / 300);
                    mid = Math.max(gap / 2 + 1, Math.min(H - gap / 2 - 1, mid));
                    top[COLS - 1] = mid - gap / 2; bot[COLS - 1] = mid + gap / 2;
                    if (pillarAt < 0 && r.nextFloat() < 0.02f + dist / 40000) {   // K8t: a small block, high or low
                        pillarAt = W + 4;
                        pillarY = r.nextBoolean() ? mid - gap / 2 + 2 : mid + gap / 2 - 2 - PH;
                    }
                    if (score / 25 > ticked) { ticked = score / 25; Sfx.play(Sfx.TICK); }   // a tick every 25
                }
                if (pillarAt >= 0) { pillarAt -= speed * dt; if (pillarAt < -4) pillarAt = -1; }
                int col = (int) ((20 + scroll) / 4);   // the copter sits at x 16..24
                boolean hit = y - 2 < Math.max(top[col], top[col + 1]) || y + 2 > Math.min(bot[col], bot[col + 1]);
                if (pillarAt >= 0 && pillarAt < 25 && pillarAt + 3 > 15 && y + 2 > pillarY && y - 2 < pillarY + PH) hit = true;
                if (hit) { over = true; result = "DIST " + score; }
            }
            p.reset(); p.setColor(Color.WHITE);
            for (int i = 0; i < COLS; i++) {   // the cave
                float x = i * 4 - scroll;
                c.drawRect(x, 0, x + 4, top[i], p); c.drawRect(x, bot[i], x + 4, H, p);
            }
            p.setColor(Color.BLACK); c.drawRect(0, 0, 18, 9, p); p.setColor(Color.WHITE);   // room for the score
            if (pillarAt >= 0) c.drawRect(pillarAt, pillarY, pillarAt + 3, pillarY + PH, p);
            float cy = y;   // the copter: body, tail, rotor that spins
            c.drawRect(18, cy - 1, 24, cy + 2, p); c.drawRect(14, cy, 18, cy + 1, p);
            int rw = ((ms / 60) & 1) == 0 ? 4 : 2;
            c.drawRect(21 - rw, cy - 3, 21 + rw, cy - 2, p);
            if (!over && ((ms / 100) % 3) == 0) { smoke = (smoke + 1) % 3; c.drawRect(11 - smoke * 2, cy + (up ? 1 : -1), 12 - smoke * 2, cy + (up ? 2 : 0), p); }
            Scenes.text(p, small(), 8);
            p.setColor(Color.BLACK); c.drawText(String.valueOf(score), 2, 8, p); p.setColor(Color.WHITE);
            c.drawText(String.valueOf(score), 1, 7, p);
        }
    }

    // ================================================================ Lander: tilt to drift, tap to fire the engine
    /** K8s: tilt left / right drifts the lander sideways, each tap is a short burn upwards (fuel is limited). Touch
     *  down on the pad slowly and level to land; each landing makes the pad smaller and the ground rougher. */
    static final class Lander extends Tilt {
        float x, y, vx, vy, fuel, burnT, padX, padW; int level; float[] ground = new float[W + 1]; long landedAt;
        static final float SAFE_VY = 13, SAFE_VX = 12;   // K8t: touchdown limits, shown on screen as SLOW / FAST
        /** Land softly on the pad: tilt to drift, tap to burn. */
        Lander() { super("lander", "LANDER", false); }
        @Override void reset() { level = 0; score = 0; next(); }
        /** The next level, with a smaller pad. */
        void next() {
            vx = 0; vy = 0; fuel = 100; burnT = 0; landedAt = -1; y = 4;
            padW = Math.max(10, 24 - level * 2); padX = 6 + r.nextInt((int) (W - padW - 12));
            // K8t: start within reach of the pad (it could start 100 px away with no way to get there)
            float pc = padX + padW / 2f, off = (20 + r.nextInt(25 + level * 3)) * (r.nextBoolean() ? 1 : -1);
            if (pc + off < 6 || pc + off > W - 6) off = -off;
            x = Math.max(6, Math.min(W - 6, pc + off));
            float g = H - 5;
            for (int i = 0; i <= W; i++) {
                if (i >= padX && i <= padX + padW) { ground[i] = H - 4; continue; }
                g += (r.nextFloat() - .5f) * (1.5f + level * .4f); g = Math.max(H - 14, Math.min(H - 1, g));
                ground[i] = g;
            }
        }
        @Override void tap(long ms) {
            if (over || landedAt >= 0) return;
            if (fuel <= 0) { Sfx.play(Sfx.BUMP); return; }
            burnT = 0.25f; fuel = Math.max(0, fuel - 8); Sfx.play(Sfx.BRAKE);   // the hiss of the burn
        }
        @Override void step(Canvas c, Paint p, long ms, float dt) {
            if (!over) {
                if (landedAt >= 0) { if (ms - landedAt > 1200) { level++; next(); } }
                else {
                    vx += (steer() * 28 - vx) * Math.min(1, dt * 3f);   // K8t: quicker, wider drift
                    vy += 6 * dt;                                   // the moon's pull (K8t: gentler)
                    if (burnT > 0) { burnT -= dt; vy -= 40 * dt; }
                    x += vx * dt; y += vy * dt;
                    if (x < 3) { x = 3; vx = 0; } if (x > W - 4) { x = W - 4; vx = 0; }
                    if (y < 2) { y = 2; vy = Math.max(0, vy); }
                    float gl = Math.min(ground[(int) Math.max(0, x - 3)], ground[(int) Math.min(W, x + 3)]);
                    if (y + 4 >= gl) {   // touch down
                        boolean onPad = x - 3 >= padX && x + 3 <= padX + padW;
                        if (onPad && vy < SAFE_VY && Math.abs(vx) < SAFE_VX) {   // K8t: fairer (it was nearly impossible)
                            landedAt = ms; y = gl - 4; score += 100 + (int) fuel; Sfx.play(Sfx.WIN);
                        } else { over = true; result = "SCORE " + score; }
                    }
                }
            }
            p.reset(); p.setColor(Color.WHITE);
            for (int i = 0; i < W; i++) c.drawRect(i, ground[i], i + 1, H, p);   // the ground
            p.setColor(Color.BLACK); c.drawRect(padX, H - 4, padX + padW + 1, H - 3, p); p.setColor(Color.WHITE);
            c.drawRect(padX, H - 5, padX + padW + 1, H - 4, p);                  // the pad, a bright strip
            if (!(over && !won)) {   // the lander: a little dome on legs
                c.drawRect(x - 2, y, x + 2, y + 2, p); c.drawRect(x - 1, y - 1, x + 1, y, p);
                c.drawRect(x - 3, y + 2, x - 2, y + 4, p); c.drawRect(x + 2, y + 2, x + 3, y + 4, p);
                if (burnT > 0 && ((ms / 50) & 1) == 0) c.drawRect(x - 1, y + 2, x + 1, y + 5, p);   // the flame
            } else {   // wreckage
                for (int k = 0; k < 6; k++) c.drawRect(x - 5 + k * 2, y + 3 - (k % 2) * 2, x - 4 + k * 2, y + 4 - (k % 2) * 2, p);
            }
            Scenes.text(p, small(), 8);
            c.drawText("FUEL " + (int) fuel, 1, 7, p);
            String sc = landedAt >= 0 ? "LANDED!" : String.valueOf(score);
            c.drawText(sc, W - p.measureText(sc) - 1, 7, p);
            if (!over && landedAt < 0) {   // K8t: is this speed safe to land at?
                String sp = vy < SAFE_VY && Math.abs(vx) < SAFE_VX ? "SLOW" : "FAST";
                if (sp.equals("SLOW") || ((ms / 200) & 1) == 0) c.drawText(sp, (W - p.measureText(sp)) / 2f, 7, p);
                float pc = padX + padW / 2f;   // an arrow towards the pad while it's off to the side
                if (Math.abs(pc - x) > padW / 2f && ((ms / 300) & 1) == 0)   // beside the lander, not over the readouts
                    c.drawText(pc < x ? "<" : ">", pc < x ? x - 10 : x + 6, y + 5, p);
            }
        }
    }
}
