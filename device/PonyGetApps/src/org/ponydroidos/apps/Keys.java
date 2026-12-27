// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

import static org.ponydroidos.t.Tr.tr;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;

/**
 * Teaches the keys by pressing them: a drawing of the keypad shows which one, and nothing opens while learning. Afterwards all keys as a list.
 * A page of the first setup, later in Tweaks > Help. The system hands the keys around the d-pad and the bottom row to this screen only,
 * while its window has its own name (PhoneWindowManager.ponyLesson); on the list they work as always.
 */
public class Keys extends Page {
    /** One thing to learn: the keys that count, whether to hold, and the words. */
    private static final class Step { final int[] codes; final boolean hold; final int name, text; Step(int name, int text, boolean hold, int... codes) { this.name = name; this.text = text; this.hold = hold; this.codes = codes; } }

    /** The bottom row, Android's navigation keys. F1 and CLR are both Back to Android, so they get names of their own here. */
    private static final int F1 = 1001, F2 = 1002, F3 = 1003;
    private final List<Step> steps = new ArrayList<>(); private int at; private boolean right, setup; private String said = ""; private Art art; private final Rows rows = new Rows();
    private static final int[] NAMES = {R.string.k_ok, R.string.k_clr, R.string.k_star, R.string.k_around, R.string.k_bottom, R.string.k_f1, R.string.k_f2, R.string.k_f3, R.string.k_end, R.string.k_digits, R.string.k_side, R.string.k_change}, TEXTS = {R.string.k_ok_sub, R.string.k_clr_sub, R.string.k_star_sub, R.string.k_around_sub, R.string.k_bottom_sub, R.string.k_f1_sub, R.string.k_f2_sub, R.string.k_f3_sub, R.string.k_end_sub, R.string.k_digits_sub, R.string.k_side_sub, R.string.k_change_sub};
    private final Runnable next = () -> { right = false; said = ""; at++; show(); };

    /** Starts with the first key. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); setup = getCallingActivity() != null; art = new Art(this); ((FrameLayout) lv.getParent()).addView(art, new FrameLayout.LayoutParams(-1, -1));
        steps.add(new Step(R.string.l_move, R.string.l_move_text, false, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT));
        steps.add(new Step(R.string.l_ok, R.string.l_ok_text, false, KeyEvent.KEYCODE_DPAD_CENTER)); steps.add(new Step(R.string.l_hold, R.string.l_hold_text, true, KeyEvent.KEYCODE_DPAD_CENTER));
        steps.add(new Step(R.string.l_back, R.string.l_back_text, false, KeyEvent.KEYCODE_BACK)); steps.add(new Step(R.string.l_star, R.string.l_star_text, false, KeyEvent.KEYCODE_STAR));
        int[] n = {R.string.l_notes, R.string.l_quick, R.string.l_light, R.string.l_volume}, t = {R.string.l_notes_text, R.string.l_quick_text, R.string.l_light_text, R.string.l_volume_text};
        for (int i = 0; i < 4; i++) { String own = Settings.System.getString(getContentResolver(), "pony_key_f" + (i + 1)); if (own == null || own.isEmpty()) steps.add(new Step(n[i], t[i], false, KeyEvent.KEYCODE_F1 + i)); }   // a key changed in Tweaks does something else, so it is left out
        bottom("back", R.string.l_f1, R.string.l_f1_text, F1); bottom("home", R.string.l_f2, R.string.l_f2_text, F2); bottom("recents", R.string.l_f3, R.string.l_f3_text, F3);
        at = b != null ? b.getInt("at") : getIntent().getIntExtra("at", 0); title.setText(tr(R.string.s_keys)); sub.setVisibility(View.VISIBLE); show();
    }
    /** A key of the bottom row: the words tell what a press does, and holding it is what counts. Left out if Tweaks gave its hold something else. */
    private void bottom(String key, int name, int text, int code) { String own = Settings.System.getString(getContentResolver(), "pony_key_" + key + "_long"); if (own == null || own.isEmpty()) steps.add(new Step(name, text, true, code)); }
    /** Which key it is: the bottom row by its own names, F1 told from CLR by the number the keypad sends. */
    private static int code(KeyEvent e) {
        switch (e.getKeyCode()) { case KeyEvent.KEYCODE_ENTER: return KeyEvent.KEYCODE_DPAD_CENTER; case KeyEvent.KEYCODE_HOME: return F2; case KeyEvent.KEYCODE_APP_SWITCH: return F3; case KeyEvent.KEYCODE_BACK: return e.getScanCode() == 63 ? F1 : KeyEvent.KEYCODE_BACK; default: return e.getKeyCode(); }
    }
    /** Keeps the place. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("at", at); }
    private boolean list() { return at >= steps.size(); }
    /** The current key, or the list when all are done. */
    private void show() { android.view.WindowManager.LayoutParams a = getWindow().getAttributes(); a.setTitle(list() ? "keys, the list" : getComponentName().flattenToString()); getWindow().setAttributes(a); art.setVisibility(list() ? View.GONE : View.VISIBLE); lv.setVisibility(list() ? View.VISIBLE : View.GONE); sub.setText(list() ? tr(R.string.s_keys_sub) : tr(R.string.l_count, at + 1, steps.size())); (list() ? lv : art).requestFocus(); rows.notifyDataSetChanged(); art.invalidate(); keys(); }
    /** Says at the bottom what the keys do. While learning CLR is left out where it is the answer. */
    @Override void keys() { if (art == null) return; if (list()) bar.set("CLR", tr(R.string.back), "#", tr(setup ? R.string.next : R.string.l_done)); else bar.set("#", tr(R.string.l_skip)); }

    /** Every key comes by here: the wanted one goes on, others say what they are for, and none of them opens anything. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = code(e); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, up = !down && !e.isCanceled();
        if (list()) { if (e.getKeyCode() != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e); if (up) { at = steps.size() - 1; show(); } return true; }
        if (c == KeyEvent.KEYCODE_POUND) { if (up) end(); return true; }
        if (right) return true; Step s = steps.get(at); boolean wanted = false; for (int x : s.codes) wanted |= x == c; boolean held = e.getEventTime() - e.getDownTime() >= 450 || e.isLongPress();
        if (wanted && (s.hold ? held : up)) { right = true; said = tr(R.string.l_right); art.invalidate(); main.postDelayed(next, 700); return true; }
        if (!up) return true;
        if (wanted) said = tr(R.string.l_longer); else if (c == KeyEvent.KEYCODE_BACK) { if (at == 0) { finish(); return true; } at--; said = ""; show(); return true; } else said = other(c);
        art.invalidate(); return true;
    }
    /** What a key that was not asked for does. */
    private String other(int c) {
        for (Step s : steps) if (!s.hold || c >= F1) for (int x : s.codes) if (x == c) return tr(R.string.l_other, tr(s.name));
        return tr(c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9 ? R.string.l_digit : R.string.l_not);
    }
    /** Learned or skipped. */
    private void end() { setResult(RESULT_OK); finish(); }
    @Override void hash() { end(); }
    @Override void menu() { }
    @Override void open(int i) { }
    @Override protected void onDestroy() { main.removeCallbacks(next); super.onDestroy(); }

    /** All keys and what they do. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return NAMES.length; }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Keys.this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(12), dp(7), dp(12), dp(7)); for (int n = 0; n < 2; n++) { TextView x = new TextView(Keys.this); x.setTextSize(n == 0 ? 17 : 14); l.addView(x); } }
            TextView a = (TextView) l.getChildAt(0), b = (TextView) l.getChildAt(1); a.setTextColor(k.text); b.setTextColor(k.soft()); a.setText(tr(NAMES[i])); b.setText(tr(TEXTS[i])); return l;
        }
    }

    /** The words, and below them the keypad of the KYF42 with the wanted key in the accent colour. */
    private final class Art extends View {
        private final int hot = PonyLook.on(k.accent); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private Canvas c; private float u; private Path[] signs;
        Art(Context x) { super(x); setFocusable(true); setDefaultFocusHighlightEnabled(false); }
        /** One paragraph in the middle; returns where it ends. */
        private float words(String s, float size, int colour, boolean bold, float y) {
            t.setTextSize(size); t.setColor(colour); t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); int w = getWidth() - dp(24); StaticLayout l = StaticLayout.Builder.obtain(s, 0, s.length(), t, w).setAlignment(Layout.Alignment.ALIGN_CENTER).build();
            c.save(); c.translate(dp(12), y); l.draw(c); c.restore(); return y + l.getHeight();
        }
        @Override protected void onDraw(Canvas canvas) {
            c = canvas; if (list()) return; Step s = steps.get(at); float y = words(tr(s.name), dp(22), k.text, true, dp(10)); y = words(tr(s.text), dp(15), k.soft().getDefaultColor(), false, y + dp(4)); words(said, dp(16), k.accent, true, y + dp(6));
            float top = Math.max(y + dp(32), dp(120)); u = Math.min(getWidth() / 480f, (getHeight() - top - dp(8)) / 452f); c.save(); c.translate((getWidth() - 480 * u) / 2, top);
            cap(KeyEvent.KEYCODE_F1, "", 34, 0, 100, 74); cap(KeyEvent.KEYCODE_F3, "", 34, 84, 100, 74); cap(KeyEvent.KEYCODE_F2, "", 346, 0, 100, 74); cap(KeyEvent.KEYCODE_F4, "", 346, 84, 100, 74);
            cap(KeyEvent.KEYCODE_DPAD_UP, "", 152, 0, 176, 158); boolean ok = lit(KeyEvent.KEYCODE_DPAD_CENTER); arrows(ok); cap(KeyEvent.KEYCODE_DPAD_CENTER, "OK", 200, 46, 80, 64);
            for (int i = 0; i < 4; i++) sign(i, i % 2 == 0 ? 84 : 396, i < 2 ? 36 : 120);
            String[] n = {"", "CLR", "", "1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#", "F1", "F2", "F3"}; int[] codes = {KeyEvent.KEYCODE_CALL, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ENDCALL, 8, 9, 10, 11, 12, 13, 14, 15, 16, KeyEvent.KEYCODE_STAR, 7, KeyEvent.KEYCODE_POUND, F1, F2, F3};
            for (int i = 0; i < n.length; i++) { float x = 34 + i % 3 * 142, r = 172 + i / 3 * 47; cap(codes[i], n[i], x, r, 128, 38); if (i == 0 || i == 2) { p.setColor(i == 0 ? 0xFF35C46A : 0xFFE5484D); c.drawRoundRect((x + 46) * u, (r + 15) * u, (x + 82) * u, (r + 22) * u, 4 * u, 4 * u, p); } }
            c.restore();
        }
        private boolean lit(int code) { for (int x : steps.get(at).codes) if (x == code) return true; return false; }
        /** One key; the wanted one in the accent colour. */
        private void cap(int code, String s, float x, float y, float w, float h) {
            boolean on = lit(code); android.graphics.drawable.Drawable cap = k.plate(PonyLook.BUTTON, on, false); cap.setBounds(Math.round(x * u), Math.round(y * u), Math.round((x + w) * u), Math.round((y + h) * u)); cap.draw(c); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextSize(24 * u); t.setColor(on ? hot : 0xFFE6E8E7); c.drawText(s, (x + w / 2) * u - t.measureText(s) / 2, (y + h / 2 + 8) * u, t);
        }
        /** What is printed on the four keys around the d-pad: contacts, camera, mail and apps, as on the phone. */
        private void sign(int i, float x, float y) {
            if (signs == null) { signs = new Path[4]; String[] d = {"M12 6C9 4 5 4 3 5v13c3-1 6-1 9 1 3-2 6-2 9-1V5c-2-1-6-1-9 1zM12 6v13", "M2 7h5l2-3h6l2 3h5v13H2z", "M3 4h18v16H3zM3 5l9 10 9-10", "M12 3v18M3 12h18M5 7h14M5 17h14M12 3C6 8 6 16 12 21M12 3c6 5 6 13 0 18"}; for (int j = 0; j < 4; j++) signs[j] = android.util.PathParser.createPathFromPathData(d[j]); signs[1].addCircle(12, 13, 4, Path.Direction.CW); signs[3].addCircle(12, 12, 9, Path.Direction.CW); }
            p.setColor(lit(KeyEvent.KEYCODE_F1 + i) ? hot : 0xFFE6E8E7); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f); p.setStrokeJoin(Paint.Join.ROUND);
            float z = (i == 3 ? 1.35f : 1.7f) * u; c.save(); c.translate(x * u - 12 * z, (y - (i == 3 ? 9 : 0)) * u - 12 * z); c.scale(z, z); c.drawPath(signs[i], p); c.restore(); p.setStyle(Paint.Style.FILL);
            if (i == 3) { t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextSize(15 * u); t.setColor(p.getColor()); c.drawText("アプリ", x * u - t.measureText("アプリ") / 2, (y + 27) * u, t); }
        }
        /** The four directions on the d-pad. */
        private void arrows(boolean ok) {
            p.setColor(!ok && lit(KeyEvent.KEYCODE_DPAD_UP) ? hot : 0xFFE6E8E7);
            for (int i = 0; i < 4; i++) { c.save(); c.rotate(90 * i, 240 * u, 79 * u); float r = (i % 2 == 0 ? 64 : 73) * u; Path a = new Path(); a.moveTo(240 * u, 79 * u - r - 7 * u); a.lineTo(230 * u, 79 * u - r + 6 * u); a.lineTo(250 * u, 79 * u - r + 6 * u); a.close(); c.drawPath(a, p); c.restore(); }
        }
    }
}
