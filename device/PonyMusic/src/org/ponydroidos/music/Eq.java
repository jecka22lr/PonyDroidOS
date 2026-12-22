// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.audiofx.Equalizer;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;

/** The equalizer: a slider per band, bass last. */
public class Eq extends Page {
    private int[] band = {}, hz = {}; private int bass, sel, low = -1500, high = 1500; private boolean on; private Sliders s;
    /** At 60, 230, 910, 3600 and 14000 Hz, in dB. Between them it is a straight line. */
    private static final int[] AT = {60, 230, 910, 3600, 14000}; private static final int[][] SET = {{0, 0, 0, 0, 0}, {5, 3, -1, 2, 4}, {-1, 2, 4, 3, -1}, {4, 1, -2, 2, 5}, {3, 2, -1, 2, 3}, {6, 2, 0, 3, 4}, {-3, 0, 4, 3, 0}, {0, 0, 0, 3, 6}}; private static final int[] NAMES = {R.string.p_flat, R.string.p_rock, R.string.p_pop, R.string.p_classic, R.string.p_jazz, R.string.p_dance, R.string.p_voice, R.string.p_treble};
    /** Shows the sliders. How many there are depends on the phone. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(new BaseAdapter() { @Override public int getCount() { return 0; } @Override public Object getItem(int i) { return null; } @Override public long getItemId(int i) { return i; } @Override public View getView(int i, View v, ViewGroup g) { return null; } }); title.setText(tr(R.string.equalizer)); lv.setVisibility(View.GONE); SharedPreferences p = Library.prefs(this); on = p.getBoolean("eq", false); bass = p.getInt("bass", 0); String[] v = p.getString("bands", "").split(",");
        try { Equalizer e = new Equalizer(0, getSystemService(android.media.AudioManager.class).generateAudioSessionId()); band = new int[e.getNumberOfBands()]; hz = new int[band.length]; short[] r = e.getBandLevelRange(); low = r[0]; high = r[1]; for (short i = 0; i < band.length; i++) { hz[i] = e.getCenterFreq(i) / 1000; band[i] = i < v.length && !v[i].isEmpty() ? Integer.parseInt(v[i]) : 0; } e.release(); } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "eq", e); say(tr(R.string.no_eq)); }
        s = new Sliders(); ((ViewGroup) lv.getParent()).addView(s, 0, new FrameLayout.LayoutParams(-1, -1)); if (band.length == 0) s.setVisibility(View.GONE); keys();
    }
    /** Stores the sliders; it can be heard at once. */
    private void save() { StringBuilder b = new StringBuilder(); for (int x : band) b.append(b.length() == 0 ? "" : ",").append(x); Library.prefs(this).edit().putBoolean("eq", on).putInt("bass", bass).putString("bands", b.toString()).apply(); Player.sound(this); s.invalidate(); keys(); }
    /** The sliders, drawn by hand. */
    private final class Sliders extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Sliders() { super(Eq.this); }
        /** Draws the bands and the bass, the chosen one in the accent colour. */
        @Override protected void onDraw(Canvas c) {
            int n = band.length + 1; float w = getWidth() / (float) n, t = dp(34), h = getHeight() - dp(34) - t; p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < n; i++) {
                boolean b = i == band.length; float x = w * i + w / 2, v = b ? bass / 1000f : (band[i] - low) / (float) (high - low), y = t + h * (1 - v), z = b ? t + h : t + h * (high / (float) (high - low)); if (i == sel) { android.graphics.drawable.Drawable d = k.selected(); d.setBounds((int) (w * i) + dp(2), dp(6), (int) (w * i + w) - dp(2), getHeight() - dp(4)); d.draw(c); }
                int ink = k.text; p.setColor(ink & 0xFFFFFF | 0x50000000); c.drawRoundRect(x - dp(2), t, x + dp(2), t + h, dp(2), dp(2), p); p.setColor(on ? i == sel ? ink : k.accent : k.dim); c.drawRoundRect(x - dp(2), Math.min(y, z), x + dp(2), Math.max(y, z), dp(2), dp(2), p); float r = dp(8) * Math.min(1, k.round * 2); c.drawRoundRect(x - dp(9), y - dp(6), x + dp(9), y + dp(6), r, r, p);
                p.setColor(ink); p.setTextSize(dp(12)); c.drawText(b ? bass / 10 + "%" : (band[i] > 0 ? "+" : "") + band[i] / 100, x, dp(22), p); c.drawText(b ? tr(R.string.bass) : hz[i] >= 1000 ? (hz[i] + 500) / 1000 + "k" : "" + hz[i], x, getHeight() - dp(13), p);
            }
        }
    }
    /** Says at the bottom what the keys do. */
    @Override void keys() { if (s == null) return; bar.set("✱", tr(R.string.presets), band.length == 0 ? null : "OK", tr(on ? R.string.turn_off : R.string.turn_on), "0", tr(R.string.middle)); sub.setVisibility(View.VISIBLE); sub.setText(tr(on ? R.string.is_on : R.string.is_off)); }
    /** Not used: OK is handled below. */
    @Override void open(int i) { }
    /** Left and right choose a slider, up and down move it, OK switches all of it on or off. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); if (c < KeyEvent.KEYCODE_DPAD_UP || c > KeyEvent.KEYCODE_DPAD_CENTER || band.length == 0) return super.dispatchKeyEvent(e); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; if (c == KeyEvent.KEYCODE_DPAD_CENTER) { if (!down) { on = !on; save(); } return true; } if (!down) return true;
        if (c == KeyEvent.KEYCODE_DPAD_LEFT) { sel = (sel + band.length) % (band.length + 1); s.invalidate(); } else if (c == KeyEvent.KEYCODE_DPAD_RIGHT) { sel = (sel + 1) % (band.length + 1); s.invalidate(); } else { int d = c == KeyEvent.KEYCODE_DPAD_UP ? 1 : -1; on = true; if (sel == band.length) bass = Math.max(0, Math.min(1000, bass + 100 * d)); else band[sel] = Math.max(low, Math.min(high, band[sel] + 100 * d)); save(); } return true;
    }
    /** 0 puts a slider in the middle. */
    @Override boolean digit(char c) { if (c == '0' && band.length > 0) { if (sel == band.length) bass = 0; else band[sel] = 0; save(); } return true; }
    /** The menu with ready-made settings. */
    @Override void menu() { if (band.length == 0) return; Menu m = new Menu(); for (int i = 0; i < SET.length; i++) { int[] v = SET[i]; m.add(NAMES[i], () -> { for (int b = 0; b < band.length; b++) { int n = 0; while (n < 3 && hz[b] > AT[n + 1]) n++; double f = Math.max(0, Math.min(1, Math.log(hz[b] / (double) AT[n]) / Math.log(AT[n + 1] / (double) AT[n]))); band[b] = Math.max(low, Math.min(high, (int) Math.round((v[n] + (v[n + 1] - v[n]) * f)) * 100)); } on = true; save(); }); } m.show(tr(R.string.presets)); }
}
