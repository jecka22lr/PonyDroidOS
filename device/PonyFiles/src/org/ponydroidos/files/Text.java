// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads and changes small text files. */
public class Text extends Activity {
    static final int MOST = 512 * 1024;
    /** More than this takes the phone seconds to lay out in one piece, as a text field has to. */
    private static final int EDIT = 20000;
    static Node open;
    private Node n; private ListView view; private final List<String> parts = new ArrayList<>(); private int pad, ink; private EditText edit; private KeyBar bar; private LinearLayout box; private String text = ""; private Charset cs = StandardCharsets.UTF_8; private boolean whole;

    /** Builds the screen and reads the text away from it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); n = open;
        if (n == null) { finish(); return; }
        setTitle(n.name);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); int p = Math.round(12 * getResources().getDisplayMetrics().density);
        pad = p; ink = new org.ponydroidos.look.PonyLook(this).text;
        view = new ListView(this) { @Override public boolean isInTouchMode() { return true; } }; view.setDivider(null); view.setSelector(new android.graphics.drawable.ColorDrawable(0)); view.setPadding(0, p, 0, p); view.setClipToPadding(false); view.setFocusable(false); view.setAdapter(rows); box.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        edit = new EditText(this); edit.setTextSize(15); edit.setTypeface(Typeface.MONOSPACE); edit.setGravity(android.view.Gravity.TOP); edit.setVisibility(android.view.View.GONE); edit.setSaveEnabled(false);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); box.addView(edit, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new KeyBar(this); box.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(box); keys();
        new Thread(() -> {
            try (InputStream i = n.in()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] q = new byte[16384]; int k; boolean all = true;
                while ((k = i.read(q)) > 0) { if (o.size() + k > MOST) { all = false; break; } o.write(q, 0, k); }
                byte[] d = o.toByteArray(); String s = null;
                for (String x : new String[]{"UTF-8", "Shift_JIS", "ISO-8859-1"}) try { cs = Charset.forName(x); s = cs.newDecoder().decode(ByteBuffer.wrap(d)).toString(); break; } catch (CharacterCodingException e) { if (!all && x.equals("UTF-8")) { s = new String(d, cs); break; } }
                boolean bin = false; for (byte x : d) bin |= x == 0; if (bin) s = s.replace('\0', ' ');      // not a text: looking is fine, saving would break it
                String t = s; boolean w = all, z = bin; runOnUiThread(() -> { text = t; whole = w && !z; put(w ? t : t + "\n\n[" + tr(R.string.too_long) + "]"); keys(); });
            } catch (IOException | RuntimeException e) { runOnUiThread(() -> put(Say.wrong(Job.why(e)))); }
        }).start();
    }
    /** In pieces, so only what is on the screen gets laid out. */
    private void put(String s) {
        parts.clear(); int from = 0, lines = 0, l = s.length();
        for (int i = 0; i < l; i++) { boolean nl = s.charAt(i) == '\n'; if (nl) lines++; if (nl && (lines >= 12 || i - from > 600) || i - from >= 1500 && !Character.isHighSurrogate(s.charAt(i))) { parts.add(s.substring(from, nl ? i : i + 1)); from = i + 1; lines = 0; } }
        if (from < l) parts.add(s.substring(from)); rows.notifyDataSetChanged();
    }
    private final BaseAdapter rows = new BaseAdapter() {
        @Override public int getCount() { return parts.size(); }
        @Override public Object getItem(int i) { return parts.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** There is nothing to pick in a text. */
        @Override public boolean isEnabled(int i) { return false; }
        /** One piece of the text. */
        @Override public android.view.View getView(int i, android.view.View v, android.view.ViewGroup g) { TextView t = (TextView) v; if (t == null) { t = new TextView(Text.this); t.setTextSize(15); t.setTypeface(Typeface.MONOSPACE); t.setPadding(pad, 0, pad, 0); t.setIncludeFontPadding(false); t.setTextColor(ink); } t.setText(parts.get(i)); return t; }
    };
    /** Up and down scroll a bit, left and right nearly a page; 2, 8, 4 and 6 do the same. */
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        int y = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_2 ? -22 : k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_8 ? 22 : k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_4 ? -88 : k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_6 ? 88 : 0;
        if (editing() || y == 0) return super.onKeyDown(k, e); view.scrollListBy(view.getHeight() * y / 100); return true;
    }
    /** While typing, CLR belongs to the keyboard. So OK is a new line and holding it is how you get out. The keyboard keeps the repeats, so the time is taken here. */
    private boolean held, ok; private final Runnable hold = () -> { if (ok && editing()) { held = true; done(); } };
    /** OK while typing: short is a new line, held asks about saving. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (!editing() || e.getKeyCode() != KeyEvent.KEYCODE_DPAD_CENTER) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) { ok = true; held = false; box.removeCallbacks(hold); box.postDelayed(hold, 550); } }
        else { box.removeCallbacks(hold); if (ok && !held && !e.isCanceled()) { int a = Math.max(0, Math.min(edit.getSelectionStart(), edit.getSelectionEnd())), b = Math.max(a, Math.max(edit.getSelectionStart(), edit.getSelectionEnd())); edit.getText().replace(a, b, "\n"); } ok = false; }
        return true;
    }
    /** Whether the text is being changed right now. */
    private boolean editing() { return edit.getVisibility() == android.view.View.VISIBLE; }
    /** Only complete, not too long texts on the phone or card can be changed. */
    private boolean can() { return whole && text.length() <= EDIT && n instanceof Local && n.canWrite(); }
    /** Says at the bottom what OK does. */
    private void keys() { if (editing()) bar.set("OK", tr(R.string.hold_save)); else bar.set(null, null, can() ? "OK" : null, tr(R.string.edit)); }
    /** Switches between reading and changing. */
    private void show(boolean e) {
        edit.setVisibility(e ? android.view.View.VISIBLE : android.view.View.GONE); view.setVisibility(e ? android.view.View.GONE : android.view.View.VISIBLE);
        if (e) { edit.setText(text); edit.requestFocus(); edit.setSelection(0); } else put(text);
        keys();
    }
    /** OK while reading starts changing. */
    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if ((k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) && !editing() && can()) { show(true); return true; }
        return super.onKeyUp(k, e);
    }
    /** A press that began here doesn't count once the screen is gone. */
    @Override protected void onPause() { super.onPause(); ok = false; if (box != null) box.removeCallbacks(hold); }
    /** Back leaves the text, but asks when something was changed. */
    @Override public void onBackPressed() {
        if (!editing()) { super.onBackPressed(); return; }
        done();
    }
    /** Leaves the text field, and asks when something was changed. */
    private void done() {
        if (edit.getText().toString().equals(text)) { show(false); return; }
        new AlertDialog.Builder(this).setTitle(tr(R.string.save_changes)).setPositiveButton(tr(R.string.save), (d, w) -> save(edit.getText().toString()))
                .setNegativeButton(tr(R.string.discard), (d, w) -> show(false)).setNeutralButton(android.R.string.cancel, null).show();
    }
    /** Written next to the old one first, so a full card can't eat the text. */
    private void save(String s) {
        File f = ((Local) n).f, t = new File(f.getParentFile(), ".pony-" + Long.toHexString(System.nanoTime()) + ".part");
        Charset c = cs.newEncoder().canEncode(s) ? cs : StandardCharsets.UTF_8;
        new Thread(() -> {
            String bad = null;
            try { try (FileOutputStream o = new FileOutputStream(t)) { o.write(s.getBytes(c)); o.getFD().sync(); } Local.move(t, f); } catch (IOException e) { t.delete(); bad = Say.wrong(Job.why(e)); }
            String m = bad; runOnUiThread(() -> { if (m == null) { text = s; cs = c; show(false); } Toast.makeText(this, m == null ? tr(R.string.saved) : m, Toast.LENGTH_SHORT).show(); });
        }).start();
    }
}
