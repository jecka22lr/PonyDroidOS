// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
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

import java.util.ArrayList;
import java.util.List;

/** What is playing: the cover or the lyrics, and the controls on the d-pad. */
public class Now extends Page {
    private ImageView pic; private TextView name, who, time, left, state; private Sung sung; private Bar line; private boolean lyrics, liked, held, front, asking; private Library.Song of; private Lrc shown;
    private final Runnable changed = this::fill, tick = new Runnable() { @Override public void run() { move(); if (front && Player.playing) main.postDelayed(this, lyrics && Player.words != null && Player.words.timed ? 200 : 500); } };

    /** Builds the player: cover or lyrics, names, bar and times. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(new BaseAdapter() { @Override public int getCount() { return 0; } @Override public Object getItem(int i) { return null; } @Override public long getItemId(int i) { return i; } @Override public View getView(int i, View v, ViewGroup g) { return null; } }); title.setText(tr(R.string.now_playing)); lyrics = Library.prefs(this).getBoolean("lyrics", false);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(14), dp(8), dp(14), dp(6)); l.setFocusable(true); l.setDefaultFocusHighlightEnabled(false); FrameLayout f = new FrameLayout(this); pic = new ImageView(this); pic.setScaleType(ImageView.ScaleType.FIT_CENTER); f.addView(pic, new FrameLayout.LayoutParams(-1, -1)); sung = new Sung(); f.addView(sung, new FrameLayout.LayoutParams(-1, -1)); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        name = text(l, 20, k.text); name.setEllipsize(TextUtils.TruncateAt.MARQUEE); name.setMarqueeRepeatLimit(-1); name.setSelected(true); name.setPadding(0, dp(6), 0, 0); who = text(l, 15, k.dim); line = new Bar(); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(8)); p.setMargins(0, dp(7), 0, dp(2)); l.addView(line, p);
        LinearLayout t = new LinearLayout(this); time = small(t, Gravity.START); state = small(t, Gravity.CENTER_HORIZONTAL); left = small(t, Gravity.END); l.addView(t, new LinearLayout.LayoutParams(-1, -2)); ViewGroup g = (ViewGroup) lv.getParent(); lv.setVisibility(View.GONE); g.addView(l, 0, new FrameLayout.LayoutParams(-1, -1)); l.requestFocus();
    }
    /** A line of text in the middle. */
    private TextView text(LinearLayout l, int size, int color) { TextView t = new TextView(this); t.setTextSize(size); t.setTextColor(color); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER_HORIZONTAL); l.addView(t, new LinearLayout.LayoutParams(-1, -2)); return t; }
    /** A small text beside the bar. */
    private TextView small(LinearLayout l, int g) { TextView t = new TextView(this); t.setTextSize(13); t.setTextColor(k.dim); t.setGravity(g); t.setSingleLine(); l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); return t; }
    /** Listens to the player while on the screen. */
    @Override protected void onStart() { super.onStart(); Player.restore(this); Player.watchers.add(changed); front = true; fill(); }
    /** Stops listening, and stops moving the bar. */
    @Override protected void onStop() { super.onStop(); Player.watchers.remove(changed); front = false; main.removeCallbacks(tick); }

    /** Shows the song; reads cover and lyrics when it is another one. */
    private void fill() {
        Library.Song s = Player.song; if (s == null) { name.setText(tr(R.string.nothing_playing)); who.setText(""); pic.setImageBitmap(null); sung.setVisibility(View.GONE); keys(); return; }
        if (!s.equals(of)) { of = s; name.setText(s.title); who.setText(s.artist.isEmpty() ? s.album : s.album.isEmpty() ? s.artist : s.artist + " · " + s.album); liked = false; bg(() -> { boolean f = Library.favourite(this, s); ui(() -> { if (s.equals(of)) { liked = f; keys(); } }); }); }
        pic.setImageBitmap(cover(s, dp(200), this::fill)); if (shown != Player.words) { shown = Player.words; sung.set(shown); } pic.setVisibility(lyrics ? View.INVISIBLE : View.VISIBLE); sung.setVisibility(lyrics ? View.VISIBLE : View.GONE);
        String q = Player.queue.size() > 1 ? Player.index + 1 + " / " + Player.queue.size() : ""; state.setText((Player.shuffle ? "⤨ " : "") + (Player.repeat == Player.ONE ? "↻1 " : Player.repeat == Player.ALL ? "↻ " : "") + q + (Player.sleepAt > 0 ? " ☾" : "")); keys(); main.removeCallbacks(tick); tick.run();
    }
    /** Moves the bar, the time and the lyrics. */
    private void move() { Library.Song s = Player.song; if (s == null) return; long p = Math.min(Player.position(), s.length > 0 ? s.length : Long.MAX_VALUE); time.setText(DateUtils.formatElapsedTime(p / 1000)); left.setText(s.length > 0 ? DateUtils.formatElapsedTime(s.length / 1000) : ""); line.set(s.length > 0 ? p / (float) s.length : 0); if (lyrics) sung.at(p); }

    /** The bar that shows how far the song is. */
    private final class Bar extends View {
        private float f; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Bar() { super(Now.this); }
        /** Only draws again when it moved by a pixel or so. */
        void set(float x) { if (Math.abs(x - f) * getWidth() >= .5f) { f = x; invalidate(); } }
        /** Draws the bar, from the right in Hebrew and Arabic. */
        @Override protected void onDraw(Canvas c) { float w = getWidth(), h = getHeight(), r = h / 2 * Math.min(1, k.round * 2); boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL; p.setColor(k.accent & 0xFFFFFF | 0x40000000); c.drawRoundRect(0, 0, w, h, r, r, p); p.setColor(k.accent); if (f > 0) c.drawRoundRect(rtl ? w - w * f : 0, 0, rtl ? w : w * f, h, r, r, p); }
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
    @Override void keys() { if (line == null) return; if (Player.song == null) { bar.set("✱", tr(R.string.menu)); return; } bar.set("✱", tr(R.string.menu), "OK", tr(Player.playing ? R.string.pause : R.string.play), "#", (liked ? "♥ " : "♡ ") + tr(R.string.fav_short)); }
    /** Not used: OK is handled below. */
    @Override void open(int i) { }
    /** The d-pad: OK is play and pause. Left and right change the song, held they run through it. Up is lyrics, down the queue; lyrics without times scroll instead. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; if (c < KeyEvent.KEYCODE_DPAD_UP || c > KeyEvent.KEYCODE_DPAD_CENTER) { if (c != KeyEvent.KEYCODE_ENTER) return super.dispatchKeyEvent(e); } if (Player.song == null) return true;
        boolean side = c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (side && down) { if (e.getRepeatCount() == 0) held = false; else if (e.getEventTime() - e.getDownTime() > 400 && e.getRepeatCount() % 4 == 0) { held = true; Player.seekTo(this, Player.position() + (c == KeyEvent.KEYCODE_DPAD_LEFT ? -5000 : 5000)); } return true; }
        if (down) { if (lyrics && c == KeyEvent.KEYCODE_DPAD_DOWN) sung.scroll(1); else if (lyrics && c == KeyEvent.KEYCODE_DPAD_UP) sung.scroll(-1); return true; } if (e.isCanceled()) return true;
        if (side) { if (!held) { if (c == KeyEvent.KEYCODE_DPAD_LEFT) Player.previous(this); else Player.next(this); } } else if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER) Player.toggle(this); else if (!lyrics || shown == null || shown.timed) { if (c == KeyEvent.KEYCODE_DPAD_UP) flip(); else queue(); } return true;
    }
    /** Cover or lyrics. */
    private void flip() { lyrics = !lyrics; Library.prefs(this).edit().putBoolean("lyrics", lyrics).apply(); fill(); }
    /** Shows the queue. */
    private void queue() { startActivity(new Intent(this, Main.class).putExtra("kind", "queue").putExtra("name", tr(R.string.queue))); }
    /** Mixed or in order; round() goes through off, all and one song. */
    private void mix() { Player.shuffle(this, !Player.shuffle); } private void round() { Player.repeat(this, (Player.repeat + 1) % 3); }
    /** What the number keys do. */
    @Override boolean digit(char c) { if (Player.song == null) return true; if (c == '1') mix(); else if (c == '2') flip(); else if (c == '3') round(); else if (c == '4' || c == '6') Player.seekTo(this, Player.position() + (c == '4' ? -10000 : 10000)); else if (c == '0') Player.seekTo(this, 0); else if (c == '5') queue(); return true; }
    /** Hash makes the song a favourite. */
    @Override void hash() { Library.Song s = Player.song; if (s == null) return; boolean on = !liked; liked = on; keys(); bg(() -> Library.favourite(this, s, on)); }
    /** The star menu. */
    @Override void menu() {
        Library.Song s = Player.song; Menu m = new Menu(); if (s != null) {
            m.add("2  " + tr(lyrics ? R.string.show_cover : R.string.show_lyrics), this::flip).add("5  " + tr(R.string.queue), this::queue).add("1  " + tr(Player.shuffle ? R.string.shuffle_off : R.string.shuffle_on), this::mix).add("3  " + tr(Player.repeat == Player.OFF ? R.string.repeat_all : Player.repeat == Player.ALL ? R.string.repeat_one : R.string.repeat_off), this::round);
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
