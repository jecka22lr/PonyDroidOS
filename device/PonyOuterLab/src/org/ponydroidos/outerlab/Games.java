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
 * Floaty, Stacker, Stop at 10.00, Quick draw, Flip, Fishing, Jump rope.
 * Cave copter, Lander (hold to thrust) and Beat tap come later.
 */
final class Games {
    static final int W = Scenes.W, H = Scenes.H;
    /** The small font. */
    static Typeface small() { return Lib.SMALL; }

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
            return am == null || am.getRingerMode() == android.media.AudioManager.RINGER_MODE_NORMAL;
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

        /** The launcher's ticks. */
        static synchronized void ui(int k) {
            if (pool == null || ids == null || ids[k] == 0) return;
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

    /** Every game, in list order. */
    static Game[] all() {
        return new Game[]{new Floaty(), new Stacker(), new Stop10(), new QuickDraw(), new Flip(), new Fishing(), new JumpRope(), new BeatTap(),
                new CaveCopter()};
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
        int idx; Game playing; long last = -1, overAt = -1;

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
            playing.step(c, p, ms, dt);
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
            Scenes.text(p, Lib.DIGITS, 18);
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

}
