// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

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
    /** The green key, for screens that use it. */
    void green() { }
    /** A number key. False = this screen does nothing with it. */
    boolean digit(char c) { return false; }

    /** Screen pixels for a size that is the same on every screen. */
    int dp(float x) { return Math.round(x * d); }
    /** Does something away from the screen. */
    void bg(Runnable r) { if (!io.isShutdown()) io.execute(r); }
    void ui(Runnable r) { main.post(() -> { if (!isDestroyed()) r.run(); }); }
    /** A message on the screen. */
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    /** The text in the middle of an empty list. */
    void say(String s) { empty.setText(s); empty.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    /** Stops what is still running in the background. */
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }

    /** All keys come by here first. They count when let go, so holding one can mean something else. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, num = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9;
        if (getCurrentFocus() instanceof android.widget.EditText && c != KeyEvent.KEYCODE_CALL) return super.dispatchKeyEvent(e);
        if (!num && c != KeyEvent.KEYCODE_STAR && c != KeyEvent.KEYCODE_POUND && c != KeyEvent.KEYCODE_CALL) return super.dispatchKeyEvent(e);
        if (down || e.isCanceled()) return true;
        if (c == KeyEvent.KEYCODE_STAR) menu(); else if (c == KeyEvent.KEYCODE_POUND) hash(); else if (c == KeyEvent.KEYCODE_CALL) green(); else digit((char) ('0' + c - KeyEvent.KEYCODE_0));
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

    // ---- pictures of people

    private final android.util.LruCache<String, android.graphics.Bitmap> faces = new android.util.LruCache<>(60); private final java.util.Set<String> wanted = new java.util.HashSet<>();
    /** The picture comes later, the first letter stands in for it. */
    android.graphics.Bitmap face(String name, String pic, Runnable later) {
        int s = dp(36); String c = name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1)); android.graphics.Bitmap b = pic == null ? null : faces.get(pic); if (b != null) return b;
        b = faces.get("\n" + c); if (b == null) { b = draw(null, c, s); faces.put("\n" + c, b); }
        if (pic != null && wanted.add(pic)) bg(() -> { try (java.io.InputStream i = getContentResolver().openInputStream(Uri.parse(pic))) { android.graphics.Bitmap p = android.graphics.BitmapFactory.decodeStream(i); if (p != null) { android.graphics.Bitmap f = draw(p, "", s); ui(() -> { faces.put(pic, f); wanted.remove(pic); later.run(); }); } } catch (java.io.IOException | RuntimeException ignored) { } });
        return b;
    }
    /** A round picture, or the first letter when there is none. */
    private android.graphics.Bitmap draw(android.graphics.Bitmap pic, String letter, int size) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(b); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG); p.setColor(k.accent); float r = size * (k.round > .34f ? .5f : k.round * .5f); c.drawRoundRect(0, 0, size, size, r, r, p);
        if (pic != null) { p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)); c.drawBitmap(pic, null, new android.graphics.Rect(0, 0, size, size), p); return b; }
        p.setColor(PonyLook.on(k.accent)); p.setTextAlign(android.graphics.Paint.Align.CENTER); p.setTextSize(size * .55f); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if (letter.isEmpty() || !Character.isLetter(letter.codePointAt(0))) { c.drawCircle(size / 2f, size * .38f, size * .17f, p); c.drawRoundRect(size * .22f, size * .62f, size * .78f, size * 1.1f, size * .25f, size * .25f, p); } else c.drawText(letter.toUpperCase(), size / 2f, size / 2f - (p.ascent() + p.descent()) / 2, p); return b;
    }

    // ---- going to other apps

    /** Opens another app, or says that there is none for it. */
    void go(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException | SecurityException e) { toast(tr(R.string.no_app)); } }
    /** Calls at once when allowed, else opens the phone app with the number filled in. */
    void call(String n) { go(new Intent(checkSelfPermission(android.Manifest.permission.CALL_PHONE) == 0 ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", n, null))); }
}
