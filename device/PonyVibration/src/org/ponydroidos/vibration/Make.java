// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.vibration;

import static org.ponydroidos.t.Tr.tr;

import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tap a pattern: 1 soft, 2 middle, 3 or OK strong. It vibrates while a key is held, and the pauses count. */
public class Make extends Page {
    private static final int LONGEST = 15000, MOST = 98; private Vibrator v; private Strip strip; private TextView text; private final StringBuilder parts = new StringBuilder(); private int count, held = -1, strength; private long since, began; private boolean done;
    private final Runnable tick = this::tick;

    /** The screen for tapping a vibration of your own. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(new BaseAdapter() { @Override public int getCount() { return 0; } @Override public Object getItem(int i) { return null; } @Override public long getItemId(int i) { return i; } @Override public View getView(int i, View o, ViewGroup g) { return o; } });
        v = getSystemService(Vibrator.class); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); title.setText(tr(R.string.new_one)); FrameLayout f = (FrameLayout) lv.getParent(); f.removeAllViews(); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(16), dp(16), dp(16), dp(16)); l.setGravity(Gravity.CENTER);
        strip = new Strip(this); l.addView(strip, new LinearLayout.LayoutParams(-1, dp(90))); text = new TextView(this); text.setTextSize(16); text.setTextColor(k.text); text.setGravity(Gravity.CENTER); text.setPadding(0, dp(18), 0, 0); l.addView(text); f.addView(l, new FrameLayout.LayoutParams(-1, -1)); l.setFocusable(true); l.setDefaultFocusHighlightEnabled(false); l.requestFocus();
        if (b != null && b.getBoolean("done")) { parts.append(b.getString("parts")); done = true; } else clear(); draw();
    }
    /** Keeps what was tapped in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("parts", parts.toString()); b.putBoolean("done", done); }
    /** Off the screen: the key counts as let go and the motor stops. */
    @Override protected void onPause() { super.onPause(); if (held >= 0) up(); v.cancel(); }
    /** Starts over. */
    private void clear() { main.removeCallbacks(tick); v.cancel(); parts.setLength(0); count = 0; held = -1; done = false; began = 0; draw(); }

    /** How strong a key is: 1 soft, 2 middle, 3 and OK full. 0 = not one of these. */
    private static int hard(int c) { return c == KeyEvent.KEYCODE_1 ? Pattern.SOFT : c == KeyEvent.KEYCODE_2 ? Pattern.MIDDLE : c == KeyEvent.KEYCODE_3 || c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER ? Pattern.STRONG : 0; }
    /** Pressing a key shakes the phone for as long as it is held, and that is what gets recorded. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), h = hard(c); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; if (h == 0) return super.dispatchKeyEvent(e);
        if (done) { if (down && e.getRepeatCount() == 0) play(); return true; }
        if (down && held < 0 && e.getRepeatCount() == 0) down(c, h, e.getEventTime()); else if (!down && c == held) up(); return true;
    }
    /** Adds a part: so long, so strong. */
    private void part(long ms, int s) { parts.append(parts.length() == 0 ? "" : ",").append(Math.max(1, ms)).append(':').append(s); count++; }
    /** A key went down: the pause ends, the motor starts. */
    private void down(int c, int h, long now) { if (began == 0) began = now; else part(now - since, 0); held = c; strength = h; since = now; v.vibrate(VibrationEffect.createOneShot(LONGEST, h)); main.post(tick); }
    /** The key was let go: the motor stops, a pause begins. */
    private void up() { v.cancel(); long now = SystemClock.uptimeMillis(); part(now - since, strength); held = -1; since = now; if (count >= MOST) finishIt(); draw(); }
    /** Moves the drawing along while recording, and ends it when it gets too long. */
    private void tick() { if (done || began == 0) return; if (SystemClock.uptimeMillis() - began > LONGEST) { finishIt(); return; } draw(); main.postDelayed(tick, 60); }
    /** Ends the recording with a short pause, for when it repeats. */
    private void finishIt() { if (held >= 0) up(); if (done || began == 0) return; main.removeCallbacks(tick); part(Math.min(2000, Math.max(300, SystemClock.uptimeMillis() - since)), 0); done = true; draw(); }

    /** Draws what there is so far. */
    private void draw() {
        String s = parts.toString(); if (!done && began > 0) s += (s.isEmpty() ? "" : ",") + Math.max(1, SystemClock.uptimeMillis() - since) + ":" + (held >= 0 ? strength : 0);
        strip.set(s, k.accent, k.dim); if (!done) strip.atLeast(4000); text.setText(tr(done ? R.string.made : R.string.how)); keys();
    }
    /** Plays it. */
    private void play() { v.cancel(); VibrationEffect e = android.os.PonyVibes.parse(parts.toString(), false); if (e != null) v.vibrate(e); }
    /** Says at the bottom what the keys do. */
    @Override void keys() { if (done) bar.set("*", tr(R.string.again), "OK", tr(R.string.play), "#", tr(R.string.save)); else bar.set("CLR", tr(R.string.back), "1 2 3", tr(R.string.tap), began > 0 ? "#" : null, tr(R.string.done)); }
    /** Star starts over. */
    @Override void menu() { clear(); }
    /** Hash ends the recording, then asks for a name. */
    @Override void hash() { if (!done) finishIt(); else ask(tr(R.string.name), "", s -> { Pattern.save(this, s, parts.toString()); setResult(RESULT_OK); finish(); }); }
    /** Not used: OK is one of the recording keys. */
    @Override void open(int i) { }
}
