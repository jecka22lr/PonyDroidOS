// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.AudioManager;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.look.PonyDigits;

import java.util.ArrayList;
import java.util.List;

/** What is playing: the cover or the lyrics, a display as portable players had, and the keys of Kyocera's own player. */
public class Now extends Page {
    private ImageView pic; private TextView name, who; private Sung sung; private Display line; private Guide guide; private AudioManager audio; private boolean lyrics, liked, front, asking; private Library.Song of; private Lrc shown;
    private final Runnable changed = this::fill, tick = new Runnable() { @Override public void run() { move(); if (front && Player.playing) main.postDelayed(this, lyrics && Player.words != null && Player.words.timed ? 200 : 500); } };

    /** Builds the player: cover or lyrics, names and the display. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(new BaseAdapter() { @Override public int getCount() { return 0; } @Override public Object getItem(int i) { return null; } @Override public long getItemId(int i) { return i; } @Override public View getView(int i, View v, ViewGroup g) { return null; } }); title.setText(tr(R.string.now_playing)); audio = getSystemService(AudioManager.class); lyrics = Library.prefs(this).getBoolean("lyrics", false);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(14), dp(8), dp(14), dp(6)); l.setFocusable(true); l.setDefaultFocusHighlightEnabled(false); FrameLayout f = new FrameLayout(this); pic = new ImageView(this); pic.setScaleType(ImageView.ScaleType.FIT_CENTER); f.addView(pic, new FrameLayout.LayoutParams(-1, -1)); sung = new Sung(); f.addView(sung, new FrameLayout.LayoutParams(-1, -1)); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        name = text(l, 20, k.text); name.setEllipsize(TextUtils.TruncateAt.MARQUEE); name.setMarqueeRepeatLimit(-1); name.setSelected(true); name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); name.setPadding(0, dp(6), 0, 0); who = text(l, 15, k.dim); line = new Display(); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(86)); p.setMargins(0, dp(6), 0, dp(4)); l.addView(line, p);
        ViewGroup g = (ViewGroup) lv.getParent(); lv.setVisibility(View.GONE); g.addView(l, 0, new FrameLayout.LayoutParams(-1, -1)); guide = new Guide(); guide.setVisibility(View.GONE); g.addView(guide, new FrameLayout.LayoutParams(-1, -1)); l.requestFocus();
    }
    /** A line of text in the middle. */
    private TextView text(LinearLayout l, int size, int color) { TextView t = new TextView(this); t.setTextSize(size); t.setTextColor(color); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER_HORIZONTAL); l.addView(t, new LinearLayout.LayoutParams(-1, -2)); return t; }
    /** Listens to the player while on the screen. */
    @Override protected void onStart() { super.onStart(); Player.restore(this); Player.watchers.add(changed); front = true; fill(); }
    /** Stops listening, and stops moving the bar. */
    @Override protected void onStop() { super.onStop(); Player.watchers.remove(changed); front = false; main.removeCallbacks(tick); }

    /** Shows the song; reads cover and lyrics when it is another one. */
    private void fill() {
        Library.Song s = Player.song; if (s == null) { name.setText(tr(R.string.nothing_playing)); who.setText(""); pic.setImageBitmap(null); sung.setVisibility(View.GONE); keys(); return; }
        if (!s.equals(of)) { of = s; name.setText(s.title); who.setText(s.artist.isEmpty() ? s.album : s.album.isEmpty() ? s.artist : s.artist + " · " + s.album); liked = false; bg(() -> { boolean f = Library.favourite(this, s); ui(() -> { if (s.equals(of)) { liked = f; keys(); } }); }); }
        pic.setImageBitmap(cover(s, dp(290), this::fill)); if (shown != Player.words) { shown = Player.words; sung.set(shown); } pic.setVisibility(lyrics ? View.INVISIBLE : View.VISIBLE); sung.setVisibility(lyrics ? View.VISIBLE : View.GONE);
        keys(); main.removeCallbacks(tick); line.invalidate(); tick.run();
    }
    /** Moves the display and the lyrics. */
    private void move() { line.set(); if (lyrics && Player.song != null) sung.at(Player.position()); }

    /** The display: state, time, volume, the way through the song, and what is switched on. */
    private final class Display extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path tri = new Path(); private final int ink = k.barText, faint = ink & 0xFFFFFF | 0x24000000, most = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); private long shows = -1;
        Display() { super(Now.this); setBackground(k.display()); }
        /** Only draws again for another second. */
        void set() { long s = Player.position() / 1000; if (s != shows) { shows = s; invalidate(); } }
        private void mark(Canvas c, String s, float x, float y, boolean on) { p.setColor(on ? ink : faint); c.drawText(s, x, y, p); }
        @Override protected void onDraw(Canvas c) {
            Library.Song s = Player.song; float w = getWidth(), g = dp(12), high = dp(30), y = dp(10); p.setStyle(Paint.Style.FILL); p.setColor(ink);
            // state and time
            if (Player.playing) { tri.reset(); tri.moveTo(g, y + dp(6)); tri.lineTo(g + dp(15), y + high / 2); tri.lineTo(g, y + high - dp(6)); tri.close(); c.drawPath(tri, p); } else { c.drawRect(g, y + dp(7), g + dp(5), y + high - dp(7), p); c.drawRect(g + dp(9), y + dp(7), g + dp(14), y + high - dp(7), p); }
            long at = s == null ? 0 : Math.min(Player.position(), s.length > 0 ? s.length : Long.MAX_VALUE) / 1000; String t = DateUtils.formatElapsedTime(at); PonyDigits.draw(c, p, t, g + dp(24), y, high, ink);
            p.setColor(ink); p.setTextSize(dp(13)); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); if (s != null && s.length > 0) c.drawText("/ " + DateUtils.formatElapsedTime(s.length / 1000), g + dp(30) + PonyDigits.width(t, high), y + high, p);
            // volume, as steps
            int vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC), n = 10; float bw = dp(4), x = w - g - n * (bw + dp(2)); for (int i = 0; i < n; i++) { p.setColor(i * most < vol * n ? ink : faint); float h = dp(5) + (high - dp(5)) * (i + 1) / n; c.drawRect(x, y + high - h, x + bw, y + high, p); x += bw + dp(2); }
            // the way through the song
            int blocks = 40; float each = (w - 2 * g) / blocks, top = y + high + dp(9); for (int i = 0; i < blocks; i++) { p.setColor(s != null && s.length > 0 && i * s.length < at * 1000 * blocks ? ink : faint); c.drawRect(g + i * each, top, g + (i + 1) * each - dp(1.5f), top + dp(7), p); }
            // what is on
            float base = getHeight() - dp(8); p.setTextSize(dp(11)); mark(c, tr(R.string.mark_shuffle), g, base, Player.shuffle); mark(c, tr(Player.repeat == Player.ONE ? R.string.mark_one : R.string.mark_repeat), g + dp(66), base, Player.repeat != Player.OFF); mark(c, tr(R.string.mark_sleep), g + dp(132), base, Player.sleepAt > 0); mark(c, "♥", g + dp(180), base, liked);
            if (Player.queue.size() > 1) { p.setTextAlign(Paint.Align.RIGHT); mark(c, Player.index + 1 + "/" + Player.queue.size(), w - g, base, true); p.setTextAlign(Paint.Align.LEFT); }
        }
    }
    /** The keys and what they do, as Kyocera's players show them on 0. */
    private final class Guide extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Guide() { super(Now.this); setBackground(k.wash(Now.this)); }
        private void key(Canvas c, float x, float y, float w, float h, String key, String job) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(k.line()); c.drawRoundRect(x + dp(2), y + dp(2), x + w - dp(2), y + h - dp(2), dp(5), dp(5), p); p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); p.setTextSize(dp(17)); p.setColor(job == null ? k.line() : k.dim); c.drawText(key, x + w / 2, y + dp(21), p); if (job == null) return;
            p.setColor(k.text); p.setTextSize(dp(13)); float is = p.measureText(job); if (is > w - dp(8)) p.setTextSize(dp(13) * (w - dp(8)) / is); c.drawText(job, x + w / 2, y + h - dp(9), p);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth() / 3f, h = getHeight() / 7f; String no = null;
            String[] keys = {no, "▲", no, "◀", "OK", "▶", no, "▼", no, "1", "2", "3", "4", "5", "6", "7", "8", "9", "✱", "0", "#"}; int[] jobs = {0, R.string.louder, 0, R.string.rewind, R.string.play_pause, R.string.forward, 0, R.string.quieter, 0, R.string.shuffle, R.string.lyrics, R.string.repeat, R.string.beginning, R.string.queue, R.string.next, 0, 0, 0, R.string.menu, R.string.guide, R.string.fav_short};
            for (int i = 0; i < 21; i++) if (keys[i] != null) key(c, i % 3 * w, i / 3 * h, w, h, keys[i], jobs[i] == 0 ? null : tr(jobs[i]));
        }
    }
    /** The lyrics, the line being sung in the middle. Without times they are scrolled by hand. */
    private final class Sung extends View {
        private Lrc l; private final List<StaticLayout> out = new ArrayList<>(); private final TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG); private int on = -1, wide; private float y; private int[] top = {0};
        /** The lyrics. */
        Sung() { super(Now.this); }
        /** Other lyrics. */
        void set(Lrc x) { l = x; on = -1; y = 0; wide = 0; invalidate(); }
        /** Breaks the lyrics into lines that fit. */
        private void lay() { wide = getWidth(); out.clear(); p.setTextSize(getResources().getDisplayMetrics().scaledDensity * (l != null && l.timed ? 19 : 16)); if (l == null) return; top = new int[l.lines.size() + 1]; for (int i = 0; i < l.lines.size(); i++) { String s = l.lines.get(i).text; if (s.isEmpty()) s = l.timed ? "♪" : " "; StaticLayout t = StaticLayout.Builder.obtain(s, 0, s.length(), p, wide).setAlignment(Layout.Alignment.ALIGN_CENTER).build(); out.add(t); top[i + 1] = top[i] + t.getHeight() + dp(l.timed ? 9 : 2); } }
        /** Goes to the line that is being sung. */
        void at(long ms) { if (l != null && l.timed) { int n = l.at(ms); if (n != on) { on = n; invalidate(); } } }
        /** Scrolls lyrics without times. False when there is nothing to scroll. */
        boolean scroll(int by) { if (l == null || l.timed) return false; float m = Math.max(0, top[top.length - 1] - getHeight()); y = Math.max(0, Math.min(m, y + by * getHeight() * .6f)); invalidate(); return true; }
        /** Draws the lyrics, the line being sung in full colour. */
        @Override protected void onDraw(Canvas c) {
            if (wide != getWidth()) lay(); if (l == null) { p.setTextSize(dp(15)); p.setColor(k.dim); String s = tr(asking ? R.string.looking : R.string.no_lyrics); StaticLayout t = StaticLayout.Builder.obtain(s, 0, s.length(), p, getWidth()).setAlignment(Layout.Alignment.ALIGN_CENTER).build(); c.translate(0, (getHeight() - t.getHeight()) / 2f); t.draw(c); return; }
            int i = Math.max(0, on); float o = l.timed && !out.isEmpty() ? getHeight() / 2f - top[i] - out.get(i).getHeight() / 2f : -y;
            for (int n = 0; n < out.size(); n++) { float a = o + top[n]; if (a > getHeight() || a + out.get(n).getHeight() < 0) continue; p.setColor(!l.timed ? k.text : n == on ? k.accent : k.dim); p.setFakeBoldText(n == on); c.save(); c.translate(0, a); out.get(n).draw(c); c.restore(); }
        }
    }

    // ---- keys

    /** Says at the bottom what the keys do. */
    @Override void keys() { if (line == null) return; if (Player.song == null) { bar.set("✱", tr(R.string.menu)); return; } bar.set("✱", tr(R.string.menu), "OK", tr(Player.playing ? R.string.pause : R.string.play), "#", (liked ? "♥ " : "♡ ") + tr(R.string.fav_short), "0", tr(R.string.guide)); line.invalidate(); }
    /** Not used: OK is handled below. */
    @Override void open(int i) { }
    /** The d-pad as on Kyocera's player: OK is play and pause, up and down the volume, left and right wind, over the end into the next song. Lyrics without times scroll instead of changing the volume. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER;
        if (guide.getVisibility() == View.VISIBLE && c != KeyEvent.KEYCODE_ENDCALL) { if (!down) guide.setVisibility(View.GONE); return true; }
        if (!ok && (c < KeyEvent.KEYCODE_DPAD_UP || c > KeyEvent.KEYCODE_DPAD_RIGHT)) return super.dispatchKeyEvent(e);
        if (ok) { if (!down && !e.isCanceled() && Player.song != null) Player.toggle(this); return true; } if (!down) return true;
        if (c == KeyEvent.KEYCODE_DPAD_UP || c == KeyEvent.KEYCODE_DPAD_DOWN) { int by = c == KeyEvent.KEYCODE_DPAD_UP ? 1 : -1; if (!lyrics || !sung.scroll(-by)) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, by, 0); line.invalidate(); } return true; }
        Library.Song s = Player.song; if (s == null || e.getRepeatCount() % 5 != 0) return true; int by = c == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1; long at = Player.position(), to = at + by * (e.getRepeatCount() == 0 ? 2000 : 10000);   // two seconds a press, held as fast as the original
        if (by < 0 && at < 1500) { if (e.getRepeatCount() == 0) Player.back(this); } else if (by > 0 && s.length > 0 && to >= s.length) { if (e.getRepeatCount() == 0) Player.next(this); } else Player.seekTo(this, Math.max(0, to / 1000 * 1000)); return true;
    }
    /** Cover or lyrics. */
    private void flip() { lyrics = !lyrics; Library.prefs(this).edit().putBoolean("lyrics", lyrics).apply(); fill(); }
    /** Shows the queue. */
    private void queue() { startActivity(new Intent(this, Main.class).putExtra("kind", "queue").putExtra("name", tr(R.string.queue))); }
    /** Mixed or in order; round() goes through off, all and one song. */
    private void mix() { Player.shuffle(this, !Player.shuffle); } private void round() { Player.repeat(this, (Player.repeat + 1) % 3); }
    /** What the number keys do. */
    @Override boolean digit(char c) { if (Player.song == null) return true; if (c == '1') mix(); else if (c == '2') flip(); else if (c == '3') round(); else if (c == '4') Player.previous(this); else if (c == '6') Player.next(this); else if (c == '0') guide.setVisibility(View.VISIBLE); else if (c == '5') queue(); return true; }
    /** Hash makes the song a favourite. */
    @Override void hash() { Library.Song s = Player.song; if (s == null) return; boolean on = !liked; liked = on; keys(); bg(() -> Library.favourite(this, s, on)); }
    /** The star menu. */
    @Override void menu() {
        Library.Song s = Player.song; Menu m = new Menu(); if (s != null) {
            m.add("0  " + tr(R.string.guide), () -> guide.setVisibility(View.VISIBLE)).add("2  " + tr(lyrics ? R.string.show_cover : R.string.show_lyrics), this::flip).add("5  " + tr(R.string.queue), this::queue).add("1  " + tr(Player.shuffle ? R.string.shuffle_off : R.string.shuffle_on), this::mix).add("3  " + tr(Player.repeat == Player.OFF ? R.string.repeat_all : Player.repeat == Player.ALL ? R.string.repeat_one : R.string.repeat_off), this::round);
            m.add(R.string.to_list, () -> Main.pick(this, java.util.Collections.singletonList(s))); if (!s.title.isEmpty() && !s.artist.isEmpty()) m.add(R.string.find_lyrics, () -> find(s)); if (Words.ours(this, s)) m.add(R.string.drop_lyrics, () -> bg(() -> { Words.drop(this, s); Player.lyrics(this, s, Words.find(this, s, s.path.isEmpty() ? null : Tags.read(new java.io.File(s.path)))); }));
            m.add(Player.sleepAt > 0 ? tr(R.string.sleep_off) : tr(R.string.sleep), () -> { if (Player.sleepAt > 0) { Player.sleep(this, 0); return; } Menu z = new Menu(); for (int x : new int[]{10, 20, 30, 45, 60, 90}) z.add(tr(R.string.minutes, x), () -> Player.sleep(this, x)); z.show(tr(R.string.sleep)); }); if (!s.album.isEmpty()) m.add(R.string.album, () -> startActivity(new Intent(this, Main.class).putExtra("kind", "group0").putExtra("key", "" + s.albumId).putExtra("name", s.album))); if (!s.artist.isEmpty()) m.add(R.string.artist, () -> startActivity(new Intent(this, Main.class).putExtra("kind", "group1").putExtra("key", s.artist).putExtra("name", s.artist)));
        }
        m.add(R.string.equalizer, () -> startActivity(new Intent(this, Eq.class))).add(R.string.settings, () -> startActivity(new Intent(this, Settings.class))).show(s == null ? tr(R.string.app_name) : s.title);
    }
    /** Looks for lyrics on the internet, and asks before the first time. */
    private void find(Library.Song s) {
        Runnable go = () -> { Library.prefs(this).edit().putBoolean("online", true).apply(); asking = true; if (!lyrics) flip(); sung.set(shown); bg(() -> { String w = null; boolean bad = false; try { w = Words.fetch(this, s); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("PonyMusic", "lyrics", e); bad = true; } String x = w; boolean b = bad; ui(() -> { asking = false; sung.invalidate(); if (x != null) Player.lyrics(this, s, x); else toast(tr(b ? R.string.no_internet : R.string.lyrics_not_found)); }); }); };
        if (Library.prefs(this).getBoolean("online", false)) go.run(); else sure(tr(R.string.find_lyrics), tr(R.string.lyrics_ask), R.string.search, go);
    }
}
