// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.vibration;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.PonyVibes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** How strong, what for calls, what for notifications, and the patterns. In Settings > Sound. */
public class Main extends Page {
    private static final String STRENGTH = "pony_vibration_strength"; private static final int FIRST = 3; private List<Pattern> list = new ArrayList<>(); private Vibrator v; private final Rows rows = new Rows();

    /** Shows the vibrations. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); v = getSystemService(Vibrator.class); build(rows); title.setText(tr(R.string.app_name)); }
    /** Reads them again, as one may have been made. */
    @Override protected void onResume() { super.onResume(); again(); if (lv.getSelectedItemPosition() < 0) lv.setSelection(0); lv.requestFocus(); }
    /** Off the screen: the motor stops. */
    @Override protected void onPause() { super.onPause(); v.cancel(); }
    /** Reads the list again. */
    private void again() { list = Pattern.all(this); rows.notifyDataSetChanged(); ui(this::keys); }
    /** How strong everything vibrates, in percent. */
    private int strength() { return Settings.System.getInt(getContentResolver(), STRENGTH, 100); }
    /** What is set for calls or notifications. */
    private String set(String key) { return Settings.System.getString(getContentResolver(), key); }
    /** The name of that. */
    private String shown(String key) { String s = set(key); return s == null || s.isEmpty() ? tr(R.string.usual) : Pattern.nameOf(this, s); }

    /** Turns the settings and vibrations into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return FIRST + list.size(); }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. */
        @Override public View getView(int i, View o, ViewGroup g) {
            LinearLayout l = (LinearLayout) o; if (l == null) { l = new LinearLayout(Main.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(14), dp(6), dp(14), dp(6)); l.setMinimumHeight(dp(50)); LinearLayout m = new LinearLayout(Main.this); m.setOrientation(LinearLayout.VERTICAL); for (int n = 0; n < 2; n++) { TextView t = new TextView(Main.this); t.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END); m.addView(t); } l.addView(m, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(new Strip(Main.this), new LinearLayout.LayoutParams(dp(84), dp(26))); }
            LinearLayout m = (LinearLayout) l.getChildAt(0); TextView a = (TextView) m.getChildAt(0), b = (TextView) m.getChildAt(1); Strip s = (Strip) l.getChildAt(1); a.setTextColor(k.text); b.setTextColor(k.dim); s.setVisibility(i < FIRST ? View.GONE : View.VISIBLE); b.setVisibility(i < FIRST ? View.VISIBLE : View.GONE);
            if (i == 0) { a.setText(tr(R.string.strength)); b.setText(v.hasAmplitudeControl() ? strength() + " %" : tr(R.string.not_here)); } else if (i < FIRST) { a.setText(tr(i == 1 ? R.string.calls : R.string.notifications)); b.setText(shown(i == 1 ? PonyVibes.CALLS : PonyVibes.NOTIFICATIONS)); }
            else { Pattern p = list.get(i - FIRST); a.setText(p.name); s.set(p.parts, k.text, k.dim); } return l;
        }
    }
    /** The highlighted vibration, or null. */
    private Pattern at() { int i = lv.getSelectedItemPosition() - FIRST; return i >= 0 && i < list.size() ? list.get(i) : null; }
    /** Says at the bottom what the keys do. */
    @Override void keys() { boolean p = at() != null; bar.set("✱", tr(R.string.menu), "OK", tr(p ? R.string.play : R.string.change), "#", tr(R.string.new_short)); }
    /** OK changes a setting or plays a vibration. */
    @Override void open(int i) { if (i == 0) strong(); else if (i < FIRST) choose(i == 1 ? PonyVibes.CALLS : PonyVibes.NOTIFICATIONS); else play(list.get(i - FIRST).parts); }
    /** Hash makes a new one. */
    @Override void hash() { go(new Intent(this, Make.class)); }
    /** Plays one. */
    private void play(String parts) { v.cancel(); VibrationEffect e = PonyVibes.parse(parts, false); if (e != null) v.vibrate(e); }
    /** Uses one for calls or notifications. */
    private void use(String key, String parts) { Settings.System.putString(getContentResolver(), key, parts); again(); }

    /** Asks which one to use. */
    private void choose(String key) {
        Menu m = new Menu(); m.add(R.string.usual, () -> use(key, "")); for (Pattern p : list) m.add(p.name, () -> { use(key, p.parts); play(p.parts); }); m.show(tr(key.equals(PonyVibes.CALLS) ? R.string.calls : R.string.notifications));
    }
    /** The slider for the strength, if this phone's motor can do that. */
    private void strong() {
        if (!v.hasAmplitudeControl()) { toast(tr(R.string.not_here)); return; } SeekBar s = new SeekBar(this); s.setMax(9); s.setProgress(Math.max(0, strength() / 10 - 1)); s.setKeyProgressIncrement(1); TextView t = new TextView(this); t.setTextSize(18); t.setTextColor(k.text); t.setGravity(Gravity.CENTER); t.setText(strength() + " %"); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(16), dp(16), dp(16), dp(8)); l.addView(t); l.addView(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            /** Shakes with the new strength, so it can be felt right away. */
            @Override public void onProgressChanged(SeekBar x, int n, boolean user) { int p = (n + 1) * 10; Settings.System.putInt(getContentResolver(), STRENGTH, p); t.setText(p + " %"); main.removeCallbacksAndMessages("try"); main.postDelayed(() -> { v.cancel(); v.vibrate(VibrationEffect.createOneShot(400, 255)); }, "try", 120); }
            /** Not needed. */
            @Override public void onStartTrackingTouch(SeekBar x) { }
            /** Not needed. */
            @Override public void onStopTrackingTouch(SeekBar x) { }
        });
        new AlertDialog.Builder(this).setTitle(tr(R.string.strength)).setView(l).setPositiveButton(android.R.string.ok, null).setOnDismissListener(d -> again()).show(); s.requestFocus();
    }
    /** The star menu. */
    @Override void menu() {
        Menu m = new Menu(); Pattern p = at(); String head = tr(R.string.app_name);
        if (p != null) {
            head = p.name; m.add(R.string.use_calls, () -> use(PonyVibes.CALLS, p.parts)); m.add(R.string.use_notifications, () -> use(PonyVibes.NOTIFICATIONS, p.parts));
            if (p.own) { m.add(R.string.rename, () -> ask(tr(R.string.name), p.name, s -> { if (s.equals(p.name)) return; Pattern.save(this, s, p.parts); Pattern.delete(this, p.name); again(); })); m.add(R.string.delete, () -> sure(p.name, tr(R.string.delete_text), R.string.delete, () -> { Pattern.delete(this, p.name); again(); })); }
            m.add(R.string.share, () -> go(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, p.parts), p.name)));
        }
        m.add(R.string.paste, this::paste); m.show(head);
    }
    /** Takes a vibration somebody sent as text. */
    private void paste() {
        ClipData c = getSystemService(ClipboardManager.class).getPrimaryClip(); CharSequence t = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).getText(); String s = t == null ? "" : t.toString().replaceAll("\\s", ""); if (PonyVibes.parse(s, false) == null) { toast(tr(R.string.no_pattern)); return; }
        play(s); ask(tr(R.string.name), "", n -> { Pattern.save(this, n, s); again(); });
    }
}
