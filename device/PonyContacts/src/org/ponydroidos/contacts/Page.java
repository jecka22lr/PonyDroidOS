// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.CommonDataKinds.Phone;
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
    PonyLook k; float d; TextView title, sub, empty; ListView lv; KeyBar bar; final Handler main = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();

    /** What all our lists look like: title, list, key names at the bottom. */
    void build(BaseAdapter rows) {
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); k = new PonyLook(this); d = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL); head.setBackground(k.titleBar()); head.setPadding(dp(11), dp(3), dp(11), dp(4)); head.setMinimumHeight(dp(34)); head.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(this); title.setTextSize(19); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); title.setTextColor(k.barText); title.setSingleLine(); title.setEllipsize(TextUtils.TruncateAt.END); head.addView(k.sign(title));
        sub = new TextView(this); sub.setTextSize(13); sub.setTextColor(k.barText); sub.setAlpha(.75f); sub.setSingleLine(); sub.setEllipsize(TextUtils.TruncateAt.END); sub.setVisibility(View.GONE); head.addView(sub);
        l.addView(head, new LinearLayout.LayoutParams(-1, -2)); FrameLayout f = new FrameLayout(this);
        lv = new ListView(this); lv.setAdapter(rows); lv.setSelector(k.selector()); lv.setDrawSelectorOnTop(false); lv.setDivider(new android.graphics.drawable.ColorDrawable(k.line())); lv.setDividerHeight(1); lv.setDefaultFocusHighlightEnabled(false);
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
    /** A message. */
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    /** The text in the middle of an empty list. */
    void say(String s) { empty.setText(s); empty.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    /** Stops what is still running in the background. */
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }

    /** All keys come by here first. They count when let go, so holding one can mean something else. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, num = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9;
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
    /** Changes something and says so if it didn't work. */
    interface Job { void run() throws java.io.IOException; }
    void change(Job j, Runnable then) { bg(() -> { try { j.run(); if (then != null) ui(then); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("PonyContacts", "change", e); ui(() -> toast(tr(R.string.not_saved))); } }); }

    // ---- going to other apps

    /** Opens another app, or says that there is none for it. */
    void go(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException | SecurityException e) { toast(tr(R.string.no_app)); } }
    /** Calls at once when allowed, else opens the phone app with the number filled in. */
    void call(String n) { go(new Intent(checkSelfPermission(android.Manifest.permission.CALL_PHONE) == 0 ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", n, null))); }
    /** Starts a message. */
    void text(String n) { go(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", n, null))); }
    /** What to do with the number that was picked. */
    interface Use { void of(Book.Item i); }
    /** The number to use: the only one, the usual one, or ask. */
    void number(Book.One o, boolean ask, Use then) { pick(o, Phone.CONTENT_ITEM_TYPE, ask, then); }
    /** The same for any kind of entry. */
    void pick(Book.One o, String mime, boolean ask, Use then) {
        bg(() -> { List<Book.Item> l = Book.items(this, o.id, mime); ui(() -> {
            if (l.isEmpty()) { toast(tr(R.string.no_number)); return; }
            if (l.size() == 1 || !ask && l.get(0).main) { then.of(l.get(0)); return; }
            Menu m = new Menu(); for (Book.Item i : l) m.add(i.text() + "\n" + Say.kind(this, i), () -> then.of(i)); m.show(o.name);
        }); });
    }
    /** Shares contacts as cards. */
    void share(List<String> keys, String name) {
        Uri u = keys.size() == 1 ? Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_VCARD_URI, keys.get(0)) : Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_MULTI_VCARD_URI, Uri.encode(TextUtils.join(":", keys)));
        go(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/x-vcard").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), name));
    }
}
