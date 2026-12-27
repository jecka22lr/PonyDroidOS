// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.telecom.PhoneAccount;
import android.telecom.TelecomManager;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The calls. Type a number and it becomes the keypad, with everybody it could be. */
public class Main extends Page {
    /** A person to be found by typing: name, number and the keys that spell the name. */
    static final class One { String name, kana, number, digits, pic, kind; }
    private List<Calls.Run> runs = new ArrayList<>(); private List<One> people = new ArrayList<>(); private List<Object> items = new ArrayList<>(); private TextView number; private final StringBuilder typed = new StringBuilder(); private final Rows rows = new Rows();
    private boolean missed, adding, front, held, loaded; private volatile int turn; private final Runnable again = this::load, names = this::people;
    private final ContentObserver log = new ContentObserver(main) { @Override public void onChange(boolean s) { main.removeCallbacks(again); main.postDelayed(again, 300); } }, book = new ContentObserver(main) { @Override public void onChange(boolean s) { Calls.forgetNames(); main.removeCallbacks(names); main.postDelayed(names, 800); main.removeCallbacks(again); main.postDelayed(again, 900); } };

    /** Shows the calls, or the number being typed. */
    @Override protected void onCreate(Bundle b) {
        PhoneApp.shown = true; super.onCreate(b); build(rows); getContentResolver().registerContentObserver(CallLog.Calls.CONTENT_URI, true, log); getContentResolver().registerContentObserver(ContactsContract.AUTHORITY_URI, true, book); if (b != null) { typed.append(b.getString("typed", "")); missed = b.getBoolean("missed"); adding = b.getBoolean("adding"); head(); } else read(getIntent()); people(); load();
    }
    /** Opened again while running, for example by a number key on the home screen. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); read(i); show(true); }
    /** Keeps the typed number in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("typed", typed.toString()); b.putBoolean("missed", missed); b.putBoolean("adding", adding); }
    /** Back on the screen: look for new calls. */
    @Override protected void onResume() { super.onResume(); front = true; if (loaded) load(); }
    /** Off the screen. */
    @Override protected void onPause() { super.onPause(); front = false; Dial.quiet(); }
    /** Stops watching the calls and contacts. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(log); getContentResolver().unregisterContentObserver(book); main.removeCallbacks(again); main.removeCallbacks(names); super.onDestroy(); }

    /** Works out what is wanted: a number to call, the missed calls, or a second call. */
    private void read(Intent i) {
        held = false; typed.setLength(0); missed = i.getBooleanExtra("missed", false); adding = i.getBooleanExtra("add_call_mode", false); Uri u = i.getData(); String t = i.resolveType(this);
        if (u != null && PhoneAccount.SCHEME_TEL.equals(u.getScheme()) && u.getSchemeSpecificPart() != null) typed.append(Dial.clean(u.getSchemeSpecificPart()));
        else if (u != null && PhoneAccount.SCHEME_VOICEMAIL.equals(u.getScheme())) ui(() -> Dial.voicemail(this));
        else if (u != null && t != null && t.startsWith("vnd.android.cursor.item/p")) bg(() -> { try (Cursor q = getContentResolver().query(u, new String[]{"number"}, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) { String n = Dial.clean(q.getString(0)); ui(() -> { typed.setLength(0); typed.append(n); show(true); }); } } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "read", e); } });
        head();
    }
    /** Reads the calls away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        int t = ++turn; boolean m = missed; bg(() -> {
            if (t != turn) return; List<Calls.Run> l; try { l = Calls.runs(this, m); } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "log", e); ui(() -> say(tr(R.string.cannot_read))); return; }
            ui(() -> { if (t != turn) return; runs = l; boolean first = !loaded; loaded = true; if (typed.length() == 0 || first) show(first); if (front) seen(l); });
        });
    }
    /** On the screen is seen. */
    private void seen(List<Calls.Run> l) {
        bg(() -> {
            try { boolean f = false; for (Calls.Run r : l) for (Calls.Call x : r.calls) f |= x.fresh && x.type == CallLog.Calls.MISSED_TYPE; if (f) { Calls.seen(this); getSystemService(TelecomManager.class).cancelMissedCallsNotification(); Missed.clear(this); } } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "seen", e); }
        });
    }
    /** Reads everybody with a number, so typing finds them at once. */
    private void people() {
        bg(() -> {
            List<One> l = new ArrayList<>(); try (Cursor q = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME_PRIMARY, Phone.PHONETIC_NAME, Phone.NUMBER, Phone.PHOTO_THUMBNAIL_URI, Phone.TYPE, Phone.LABEL}, null, null, Phone.STARRED + " DESC," + Phone.SORT_KEY_PRIMARY)) {
                while (q != null && q.moveToNext()) { One o = new One(); o.name = q.getString(0); o.kana = q.getString(1); o.number = q.getString(2); if (o.number == null) continue; if (o.name == null) o.name = o.number; o.digits = T9.digits(o.number); o.pic = q.getString(3); o.kind = String.valueOf(Phone.getTypeLabel(getResources(), q.getInt(4), q.getString(5))); l.add(o); }
            } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "people", e); }
            ui(() -> { people = l; if (typed.length() > 0) show(false); });
        });
    }

    // ---- what is on the screen

    /** The title: the typed number, or which list this is. */
    private void head() {
        boolean n = typed.length() > 0; title.setText(tr(adding ? R.string.add_call : missed ? R.string.missed_calls : R.string.app_name));
        if (number == null) { number = new org.ponydroidos.look.PonyDigits(this); number.setTextSize(40); number.setTextColor(k.barText); number.setGravity(Gravity.CENTER); number.setBackground(k.display()); number.setPadding(dp(8), dp(10), dp(8), dp(10)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(dp(8), dp(8), dp(8), dp(6)); all.addView(number, 1, p); }
        number.setText(typed); number.setVisibility(n ? View.VISIBLE : View.GONE);
    }
    /** Puts together what is shown: the calls, or the typed number with everyone it fits. */
    private void show(boolean top) {
        List<Object> l = new ArrayList<>(); String t = typed.toString(); int p = lv.getSelectedItemPosition();
        if (t.isEmpty()) l.addAll(runs); else {
            l.add(t); if (t.matches("[0-9+]+")) { String n = T9.digits(t); List<Object> later = new ArrayList<>(), last = new ArrayList<>(); for (One o : people) { int[] at = t.startsWith("+") ? null : T9.find(o.name, n); if (at == null && o.kana != null && !t.startsWith("+")) at = T9.find(o.kana, n); if (at != null) (at[0] == 0 ? l : later).add(o); else if (T9.inNumber(o.digits, n)) last.add(o); } l.addAll(later); l.addAll(last);
                if (n.length() > 2) { java.util.Set<String> had = new java.util.HashSet<>(); for (Calls.Run r : runs) { String x = r.who.number; if (r.who.name == null && T9.inNumber(T9.digits(x), n) && had.add(x)) { One o = new One(); o.name = Calls.nice(x); o.number = x; o.kind = tr(R.string.app_name); l.add(o); } } } }
        }
        items = l; rows.notifyDataSetChanged(); say(l.isEmpty() && loaded ? tr(missed ? R.string.none_missed : R.string.none) : ""); if (!l.isEmpty()) { lv.setSelection(top || !t.isEmpty() ? 0 : Math.max(0, Math.min(p, l.size() - 1))); lv.requestFocus(); } head(); keys(); ui(this::keys);
    }
    /** The highlighted row, or null. */
    private Object at() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }
    /** The number of a row, whatever kind of row it is. */
    private static String number(Object o) { return o instanceof String ? (String) o : o instanceof One ? ((One) o).number : o instanceof Calls.Run ? ((Calls.Run) o).who.number : ""; }
    /** The sign for a call: out, missed, refused, in. */
    static String mark(int type) { switch (type) { case CallLog.Calls.OUTGOING_TYPE: return "↗"; case CallLog.Calls.MISSED_TYPE: return "✕"; case CallLog.Calls.REJECTED_TYPE: return "⊘"; case CallLog.Calls.BLOCKED_TYPE: return "⊘"; default: return "↙"; } }
    /** The same in words. */
    static String kind(int type) { return tr(type == CallLog.Calls.OUTGOING_TYPE ? R.string.t_out : type == CallLog.Calls.MISSED_TYPE ? R.string.t_missed : type == CallLog.Calls.REJECTED_TYPE ? R.string.t_rejected : type == CallLog.Calls.BLOCKED_TYPE ? R.string.t_blocked : type == CallLog.Calls.ANSWERED_EXTERNALLY_TYPE ? R.string.t_elsewhere : R.string.t_in); }
    /** The time today, the weekday this week, else the date. */
    private String when(long t) { long now = System.currentTimeMillis(); return DateUtils.isToday(t) ? DateUtils.formatDateTime(this, t, DateUtils.FORMAT_SHOW_TIME) : DateUtils.formatDateTime(this, t, now - t < 6L * 86400000 ? DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY | DateUtils.FORMAT_SHOW_TIME : DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH | (now - t < 300L * 86400000 ? DateUtils.FORMAT_NO_YEAR : 0)); }

    /** Turns calls and people into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. */
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Main.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(10), dp(5), dp(10), dp(5)); l.setMinimumHeight(dp(52)); l.addView(new ImageView(Main.this), new LinearLayout.LayoutParams(dp(36), dp(36))); LinearLayout t = new LinearLayout(Main.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0); for (int n = 0; n < 2; n++) { TextView x = new TextView(Main.this); x.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) x.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); x.setSingleLine(); x.setEllipsize(TextUtils.TruncateAt.END); x.setTextColor(n == 0 ? android.content.res.ColorStateList.valueOf(k.text) : k.soft()); t.addView(x); } l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); }
            LinearLayout t = (LinearLayout) l.getChildAt(1); TextView a = (TextView) t.getChildAt(0), b = (TextView) t.getChildAt(1); ImageView f = (ImageView) l.getChildAt(0); Object o = items.get(i); b.setVisibility(View.VISIBLE); a.setTypeface(Typeface.DEFAULT_BOLD);
            if (o instanceof String) { a.setText(tr(R.string.call_this, Calls.nice((String) o))); b.setVisibility(View.GONE); f.setImageBitmap(face("", null, null)); }
            else if (o instanceof One) { One x = (One) o; a.setText(x.name); b.setText(Calls.nice(x.number) + " · " + x.kind); f.setImageBitmap(face(x.name, x.pic, rows::notifyDataSetChanged)); }
            else {
                Calls.Run r = (Calls.Run) o; Calls.Call c = r.last(); a.setText(r.who.shown() + (r.calls.size() > 1 ? " (" + r.calls.size() + ")" : "")); String m = mark(c.type); SpannableString s = new SpannableString(m + "  " + when(c.date) + (r.who.name == null && !TextUtils.isEmpty(c.place) ? " · " + c.place : ""));
                if (c.type == CallLog.Calls.MISSED_TYPE) s.setSpan(new ForegroundColorSpan(0xFFE53935), 0, m.length(), 0); b.setText(s); f.setImageBitmap(face(r.who.name == null ? "" : r.who.name, r.who.pic, rows::notifyDataSetChanged));
            } return l;
        }
    }

    // ---- keys. Star and hash belong to the number here, so the menu sits on the right

    /** Says at the bottom what the keys do. */
    @Override void keys() { Object o = at(); boolean n = typed.length() > 0; bar.set("▶", tr(R.string.menu), o == null ? null : "OK", tr(n ? R.string.call : R.string.open), n ? "CLR" : "◀", tr(n ? R.string.erase : missed ? R.string.all : R.string.missed)); }
    /** Number keys type at once. Everything here has to be quick, as people dial blind. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; char s = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9 ? (char) ('0' + c - KeyEvent.KEYCODE_0) : c == KeyEvent.KEYCODE_STAR ? '*' : c == KeyEvent.KEYCODE_POUND ? '#' : 0;
        if (s != 0) {
            if (down && e.getRepeatCount() == 0) { held = false; typed.append(s); Dial.tone(this, s); String t = typed.toString(); if (Dial.atOnce(t) && Dial.code(this, t)) typed.setLength(0); show(true); } else if (down && !held && e.getEventTime() - e.getDownTime() > 450) { held = true; hold(s); } return true;
        }
        if (c == KeyEvent.KEYCODE_DPAD_RIGHT) { if (!down && !e.isCanceled()) menu(); return true; }
        if (c == KeyEvent.KEYCODE_DPAD_LEFT) { if (!down && !e.isCanceled() && typed.length() == 0) { missed = !missed; items = new ArrayList<>(); rows.notifyDataSetChanged(); loaded = false; head(); load(); } return true; }
        return super.dispatchKeyEvent(e);
    }
    /** A held key: + on 0, a pause on star, a wait on hash, speed dial on the others. */
    private void hold(char s) {
        if (typed.length() == 0) return; if (s == '0') swap('+'); else if (s == '*' && typed.length() > 1) swap(','); else if (s == '#' && typed.length() > 1) swap(';');
        else if (typed.length() == 1 && s >= '1' && s <= '9') { typed.setLength(0); show(true); if (s == '1') Dial.voicemail(this); else { String n = Calls.prefs(this).getString("speed_" + s, null); if (n != null) call(n); else new AlertDialog.Builder(this).setTitle(tr(R.string.speed)).setMessage(tr(R.string.speed_none, String.valueOf(s))).setPositiveButton(tr(R.string.choose), (x, i) -> startActivity(new Intent(this, Speed.class).putExtra("key", s - '0'))).setNegativeButton(android.R.string.cancel, null).show(); } }
    }
    /** Replaces the sign that was typed when the key went down. */
    private void swap(char x) { typed.setCharAt(typed.length() - 1, x); show(true); }
    /** The green key calls the highlighted number. */
    @Override void green() { Object o = at(); if (o == null || o instanceof Calls.Run && typed.length() == 0 && number(o).isEmpty()) return; dial(number(o)); }
    /** Calls and empties the screen for the next time. */
    private void dial(String n) { call(n); typed.setLength(0); show(true); if (adding) finish(); }
    /** OK: calls the typed number, or shows more about a call from the list. */
    @Override void open(int i) { Object o = items.get(i); if (o instanceof Calls.Run) { if (adding && !number(o).isEmpty()) dial(number(o)); else startActivity(new Intent(this, Number.class).putExtra("number", number(o))); } else dial(number(o)); }
    /** Back takes off the last digit, then goes from the missed calls to all of them, then leaves. */
    @Override public void onBackPressed() { if (typed.length() > 0) { typed.setLength(typed.length() - 1); show(true); } else if (missed) { missed = false; loaded = false; head(); load(); } else super.onBackPressed(); }
    /** The menu. */
    @Override void menu() {
        Object o = at(); String n = number(o); Menu m = new Menu(); String head = tr(R.string.app_name);
        if (o != null && !n.isEmpty()) {
            head = o instanceof Calls.Run ? ((Calls.Run) o).who.shown() : o instanceof One ? ((One) o).name : n; m.add(R.string.message, () -> go(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", n, null)))); boolean known = o instanceof One ? ((One) o).digits != null : o instanceof Calls.Run && ((Calls.Run) o).who.name != null;
            if (!known) m.add(R.string.save_number, () -> go(new Intent(Intent.ACTION_INSERT_OR_EDIT).setType("vnd.android.cursor.item/contact").putExtra("phone", n)));
        }
        if (typed.length() > 0) m.add(R.string.pause, () -> { typed.append(','); show(true); }).add(R.string.wait, () -> { typed.append(';'); show(true); }).add(R.string.erase_all, () -> { typed.setLength(0); show(true); });
        if (o instanceof Calls.Run) { Calls.Run r = (Calls.Run) o; m.add(R.string.edit_number, () -> { typed.setLength(0); typed.append(Dial.clean(n)); show(true); }).add(trn(R.plurals.forget, r.calls.size(), r.calls.size()), () -> bg(() -> Calls.delete(this, r.calls))); }
        if (typed.length() == 0) m.add(R.string.contacts, () -> go(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS))).add(R.string.voicemail, () -> Dial.voicemail(this)); if (typed.length() == 0 && !runs.isEmpty()) m.add(R.string.clear, () -> sure(tr(R.string.clear), tr(R.string.clear_sure), R.string.delete, () -> bg(() -> Calls.clear(this))));
        m.add(R.string.settings, () -> startActivity(new Intent(this, Settings.class))).show(head);
    }
}
