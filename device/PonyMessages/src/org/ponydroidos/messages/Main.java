// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The conversations, newest first. */
public class Main extends Page {
    private List<Store.Chat> items = new ArrayList<>(); private final Rows rows = new Rows(); private boolean loaded, own = true; private volatile int turn; private final Runnable again = this::load;
    private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean s) { main.removeCallbacks(again); main.postDelayed(again, 300); } }, names = new ContentObserver(main) { @Override public void onChange(boolean s) { Store.forgetNames(); main.removeCallbacks(again); main.postDelayed(again, 800); } };

    /** Shows the conversations. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); title.setText(tr(R.string.app_name)); keys(); Note.channels(this);
        getContentResolver().registerContentObserver(Store.ALL, true, watch); getContentResolver().registerContentObserver(android.provider.ContactsContract.AUTHORITY_URI, true, names); bg(() -> { try { Store.stuck(this); } catch (RuntimeException ignored) { } });
    }
    /** Without being the message app we may not read anything, so it asks for that first. */
    @Override protected void onStart() { super.onStart(); own = getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_SMS); if (checkSelfPermission(android.Manifest.permission.READ_SMS) != 0) { own = false; say(tr(R.string.not_ours)); } else load(); keys(); }
    /** Coming back from "use this app": that box doesn't cover us, so there is no onStart. */
    @Override protected void onActivityResult(int q, int r, Intent d) { super.onActivityResult(q, r, d); onStartAgain(); }
    /** The question was answered. */
    private void onStartAgain() { own = getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_SMS); if (own && checkSelfPermission(android.Manifest.permission.READ_SMS) == 0) { say(""); load(); } keys(); }
    /** Stops watching messages and contacts. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(watch); getContentResolver().unregisterContentObserver(names); main.removeCallbacks(again); super.onDestroy(); }

    /** Reads the list away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        int t = ++turn; bg(() -> { if (t != turn) return; List<Store.Chat> l; try { l = Store.chats(this); } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "list", e); return; } ui(() -> {
            if (t != turn) return; Store.Chat was = chat(); int p = lv.getSelectedItemPosition(), s = Math.max(0, Math.min(p, l.size() - 1)); if (was != null && p > 0) for (int i = 0; i < l.size(); i++) if (l.get(i).id == was.id) s = i;
            items = l; loaded = true; rows.notifyDataSetChanged(); say(!own ? tr(R.string.not_ours) : l.isEmpty() ? tr(R.string.none) : ""); if (!l.isEmpty()) { lv.setSelection(s); lv.requestFocus(); }
            int n = 0; for (Store.Chat c : l) if (c.unread) n++; sub.setVisibility(n == 0 ? View.GONE : View.VISIBLE); sub.setText(trn(R.plurals.unread, n, n)); keys(); ui(this::keys);
        }); });
    }
    /** The highlighted conversation, or null. */
    private Store.Chat chat() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }

    /** The parts of one row. */
    private static final class Row { LinearLayout v; ImageView face; TextView name, text, when; }
    /** Turns conversations into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row; unread ones are bold. */
        @Override public View getView(int i, View v, ViewGroup g) {
            Row r;
            if (v == null) {
                r = new Row(); r.v = new LinearLayout(Main.this); r.v.setGravity(Gravity.CENTER_VERTICAL); r.v.setPadding(dp(10), dp(6), dp(10), dp(6)); r.v.setMinimumHeight(dp(52)); r.face = new ImageView(Main.this); r.v.addView(r.face, new LinearLayout.LayoutParams(dp(36), dp(36)));
                LinearLayout t = new LinearLayout(Main.this), top = new LinearLayout(Main.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0);
                r.name = new TextView(Main.this); r.name.setTextSize(17.5f); r.name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); r.name.setTextColor(k.text); r.name.setSingleLine(); r.name.setEllipsize(TextUtils.TruncateAt.END); r.when = new TextView(Main.this); r.when.setTextSize(12); r.when.setTextColor(k.soft()); r.when.setPadding(dp(6), 0, 0, 0); top.setGravity(Gravity.CENTER_VERTICAL); top.addView(r.name, new LinearLayout.LayoutParams(0, -2, 1)); top.addView(r.when);
                r.text = new TextView(Main.this); r.text.setTextSize(13); r.text.setTextColor(k.soft()); r.text.setSingleLine(); r.text.setEllipsize(TextUtils.TruncateAt.END); t.addView(top); t.addView(r.text); r.v.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); r.v.setTag(r);
            } else r = (Row) v.getTag();
            Store.Chat c = items.get(i); String n = c.title(); r.name.setText(c.unread ? "● " + n : n); r.name.setTypeface(null, c.unread ? Typeface.BOLD : Typeface.NORMAL); r.text.setTypeface(null, c.unread ? Typeface.BOLD : Typeface.NORMAL); r.when.setText(when(c.date));
            String s = TextUtils.isEmpty(c.snippet) ? c.picture ? tr(R.string.picture) : "" : c.snippet.replace('\n', ' '); r.text.setText(c.draft != null ? tr(R.string.draft, c.draft) : c.failed ? tr(R.string.not_sent) + ": " + s : s);
            Store.Who w = c.who.size() == 1 ? c.who.get(0) : null; r.face.setImageBitmap(face(w != null && w.name != null ? w.name : "", w == null ? null : w.pic, rows::notifyDataSetChanged)); return r.v;
        }
    }
    /** The time today, else the date. */
    private String when(long t) { return DateUtils.isToday(t) ? DateUtils.formatDateTime(this, t, DateUtils.FORMAT_SHOW_TIME) : DateUtils.formatDateTime(this, t, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NUMERIC_DATE | (System.currentTimeMillis() - t < 300L * 86400000 ? DateUtils.FORMAT_NO_YEAR : 0)); }

    /** Says at the bottom what the keys do. */
    @Override void keys() { if (!own) bar.set(null, null, "OK", tr(R.string.use_this)); else bar.set("✱", tr(R.string.menu), chat() == null ? null : "OK", tr(R.string.open), "#", tr(R.string.new_short)); }
    /** While we aren't the message app, OK asks to become it. */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (!own && (e.getKeyCode() == android.view.KeyEvent.KEYCODE_DPAD_CENTER || e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) { if (e.getAction() == android.view.KeyEvent.ACTION_UP) startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_SMS), 1); return true; }
        return super.dispatchKeyEvent(e);
    }
    /** OK opens the conversation. */
    @Override void open(int i) { startActivity(new Intent(this, Talk.class).putExtra("thread", items.get(i).id)); }
    /** Hash starts a new message. */
    @Override void hash() { if (own) startActivity(new Intent(this, To.class)); }
    /** The green key calls, when it is with one person. */
    @Override void green() { Store.Chat c = chat(); if (c != null && c.who.size() == 1) call(c.who.get(0).number); }
    /** The star menu. */
    @Override void menu() {
        if (!own) return; Store.Chat c = chat(); Menu m = new Menu();
        if (c != null) {
            if (c.who.size() == 1) { m.add(R.string.call, this::green); Store.Who w = c.who.get(0); m.add(w.name == null ? R.string.save_number : R.string.contact, () -> go(contact(w))); }
            m.add(c.unread ? R.string.mark_read : R.string.mark_unread, () -> bg(() -> { if (c.unread) Store.read(this, c.id); else Store.unread(this, c.id); Note.show(this, -1); })); boolean q = Store.muted(this, c.id); m.add(q ? R.string.unmute : R.string.mute, () -> Store.prefs(this).edit().putBoolean("mute_" + c.id, !q).apply());
            m.add(R.string.delete, () -> sure(c.title(), tr(R.string.delete_chat), R.string.delete, () -> bg(() -> { Store.delete(this, c.id); Note.show(this, -1); ui(this::load); })));
        }
        m.add(R.string.new_message, this::hash).add(R.string.find, this::find).add(R.string.settings, () -> startActivity(new Intent(this, Settings.class))).show(c == null ? tr(R.string.app_name) : c.title());
    }
    /** Shows a contact, or offers to save the number. */
    static Intent contact(Store.Who w) { return w.name != null && w.key != null ? new Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.getLookupUri(w.id, w.key)) : new Intent(Intent.ACTION_INSERT_OR_EDIT).setType("vnd.android.cursor.item/contact").putExtra(w.number.contains("@") ? "email" : "phone", w.number); }
    /** Asks what to search for. */
    private void find() {
        EditText t = new EditText(this); t.setSingleLine(); AlertDialog x = new AlertDialog.Builder(this).setTitle(tr(R.string.find)).setView(t).setPositiveButton(tr(R.string.find), (y, i) -> { String s = t.getText().toString().trim(); if (!s.isEmpty()) found(s); }).setNegativeButton(android.R.string.cancel, null).create();
        t.setOnEditorActionListener((v, i, e) -> { x.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; }); x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); x.show(); t.requestFocus();
    }
    /** Shows what was found, with a few words around it. */
    private void found(String s) { bg(() -> { List<Object[]> l = Store.search(this, s); ui(() -> { if (l.isEmpty()) { toast(tr(R.string.not_found)); return; } Menu m = new Menu(); for (Object[] o : l) { String b = ((String) o[2]).replace('\n', ' '); int at = Math.max(0, b.toLowerCase().indexOf(s.toLowerCase()) - 15); m.add((at > 0 ? "…" : "") + b.substring(at, Math.min(b.length(), at + 70)) + "\n" + when((Long) o[3]), () -> startActivity(new Intent(this, Talk.class).putExtra("thread", (Long) o[0]).putExtra("at", (Long) o[1]).putExtra("mms", (Boolean) o[4]))); } m.show(tr(R.string.results, s)); }); }); }
}
