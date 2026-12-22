// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A screen with a title, a list and the key bar. */
abstract class Page extends Activity {
    PonyLook k; float d; TextView title, sub, empty; ListView lv; KeyBar bar; LinearLayout all; final Handler main = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();

    /** What our lists look like: title, list, key names at the bottom. */
    void build(BaseAdapter rows) {
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); k = new PonyLook(this); d = getResources().getDisplayMetrics().density;
        LinearLayout l = all = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL); head.setBackground(k.titleBar()); head.setPadding(dp(12), dp(6), dp(12), dp(7)); head.setMinimumHeight(dp(46)); head.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(this); title.setTextSize(18); title.setTextColor(k.barText); title.setSingleLine(); title.setEllipsize(TextUtils.TruncateAt.END); head.addView(title);
        sub = new TextView(this); sub.setTextSize(13); sub.setTextColor(k.barText); sub.setAlpha(.75f); sub.setSingleLine(); sub.setEllipsize(TextUtils.TruncateAt.END); sub.setVisibility(View.GONE); head.addView(sub);
        l.addView(head, new LinearLayout.LayoutParams(-1, -2)); FrameLayout f = new FrameLayout(this);
        lv = new ListView(this); lv.setAdapter(rows); lv.setSelector(k.selector()); lv.setDrawSelectorOnTop(false); lv.setDivider(null); lv.setDefaultFocusHighlightEnabled(false);
        lv.setOnItemClickListener((p, v, i, id) -> open(i));
        lv.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            /** The highlight moved: the key names may change. */
            @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) { keys(); }
            @Override public void onNothingSelected(AdapterView<?> p) { keys(); }
        });
        f.addView(lv, new FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(this); empty.setTextSize(16); empty.setTextColor(k.dim); empty.setGravity(Gravity.CENTER); empty.setPadding(dp(20), 0, dp(20), 0); empty.setVisibility(View.GONE); f.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1)); bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l);
    }
    abstract void open(int i);
    abstract void keys();
    abstract void menu();
    /** The hash key, for screens that use it. */
    void hash() { }
    /** A number key. False = this screen does nothing with it. */
    boolean digit(char c) { return false; }

    /** Screen pixels for a size that is the same on every screen. */
    int dp(float x) { return Math.round(x * d); }
    /** Does something away from the screen. */
    void bg(Runnable r) { if (!io.isShutdown()) io.execute(r); }
    void ui(Runnable r) { main.post(() -> { if (!isDestroyed()) r.run(); }); }
    /** A message. */
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    /** The text in the middle of an empty list. */
    void say(String s) { empty.setText(s); empty.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    /** Stops what is still running in the background, covers included. */
    @Override protected void onDestroy() { io.shutdown(); look.shutdownNow(); super.onDestroy(); }

    /** All keys come by here first. They count when let go, so holding one can mean something else. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, num = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9;
        if (getCurrentFocus() instanceof android.widget.EditText) return super.dispatchKeyEvent(e);
        if (!num && c != KeyEvent.KEYCODE_STAR && c != KeyEvent.KEYCODE_POUND) return super.dispatchKeyEvent(e);
        if (down || e.isCanceled()) return true;
        if (c == KeyEvent.KEYCODE_STAR) menu(); else if (c == KeyEvent.KEYCODE_POUND) hash(); else digit((char) ('0' + c - KeyEvent.KEYCODE_0));
        return true;
    }

    // ---- questions

    /** A list to pick from: names and what they do. */
    final class Menu {
        private final List<String> names = new ArrayList<>(); private final List<Runnable> jobs = new ArrayList<>();
        /** Adds a row to a menu. */
        Menu add(int name, Runnable r) { return add(tr(name), r); }
        /** Adds a row to a menu. */
        Menu add(String name, Runnable r) { names.add(name); jobs.add(r); return this; }
        void show(String title) { if (!names.isEmpty() && !isFinishing()) new AlertDialog.Builder(Page.this).setTitle(title).setItems(names.toArray(new String[0]), (x, i) -> jobs.get(i).run()).show(); }
    }
    void sure(String title, String text, int yes, Runnable r) { new AlertDialog.Builder(this).setTitle(title).setMessage(text).setPositiveButton(tr(yes), (x, i) -> r.run()).setNegativeButton(android.R.string.cancel, null).show(); }

    // ---- covers

    private final android.util.LruCache<String, android.graphics.Bitmap> covers = new android.util.LruCache<String, android.graphics.Bitmap>(3 << 20) { @Override protected int sizeOf(String k, android.graphics.Bitmap b) { return b.getByteCount(); } }; private final java.util.Set<String> wanted = new java.util.HashSet<>(); private final ExecutorService look = Executors.newSingleThreadExecutor();
    /** The cover comes later, a note stands in for it. */
    android.graphics.Bitmap cover(Library.Song s, int side, Runnable later) {
        String key = side + "/" + (s.id < 0 ? s.path : "" + s.albumId); android.graphics.Bitmap b = covers.get(key); if (b != null) return b;
        if (s.id >= 0 && !look.isShutdown() && wanted.add(key)) look.execute(() -> { android.graphics.Bitmap p = Library.art(this, s, side); if (p != null) { android.graphics.Bitmap f = shape(p, side); ui(() -> { covers.put(key, f); wanted.remove(key); later.run(); }); } }); return plain(side);
    }
    /** The note that stands in for a missing cover, drawn once per size. */
    android.graphics.Bitmap plain(int side) { android.graphics.Bitmap b = covers.get("plain" + side); if (b == null) { b = shape(null, side); covers.put("plain" + side, b); } return b; }
    /** Cuts a cover to the shape of the theme, or draws the note. */
    private android.graphics.Bitmap shape(android.graphics.Bitmap pic, int s) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(b); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG); p.setColor(k.accent); float r = Math.min(s * .12f, dp(16) * k.round); c.drawRoundRect(0, 0, s, s, r, r, p);
        if (pic != null) { p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)); int w = pic.getWidth(), h = pic.getHeight(), m = Math.min(w, h); c.drawBitmap(pic, new android.graphics.Rect((w - m) / 2, (h - m) / 2, (w + m) / 2, (h + m) / 2), new android.graphics.Rect(0, 0, s, s), p); }
        else { android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_note); d.setTint(PonyLook.on(k.accent)); d.setBounds(s / 5, s / 5, s * 4 / 5, s * 4 / 5); d.draw(c); } return b;
    }

    // ---- going to other apps

    /** Opens another app, or says that there is none for it. */
    void go(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException | SecurityException e) { toast(tr(R.string.no_app)); } }
}
