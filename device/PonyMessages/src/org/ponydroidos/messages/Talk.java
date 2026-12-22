// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.telephony.SmsMessage;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.util.LruCache;
import android.util.Patterns;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;

/** One conversation: the messages, and the line to write in under them. */
public class Talk extends Page {
    private static final int PICTURE = 1, CAMERA = 2, SAVE = 3, FILE = 4;
    /** The conversation on the screen right now: it needs no notifications. */
    static volatile long shown = -1;
    private long thread = -1; private List<String> to = new ArrayList<>(); private List<Store.Who> who = new ArrayList<>(); private List<Store.Msg> items = new ArrayList<>(); private final List<Post.Add> add = new ArrayList<>();
    private final Rows rows = new Rows(); private EditText text; private TextView count, with; private int limit = 60; private boolean loaded, front, more, busy; private volatile int turn; private long at = -1; private boolean atMms; private Store.Bit saving;
    private final LruCache<Long, Bitmap> pics = new LruCache<Long, Bitmap>(6 * 1024 * 1024) { @Override protected int sizeOf(Long k, Bitmap b) { return b.getByteCount(); } }; private final Set<Long> asked = new HashSet<>();
    private final Runnable again = this::load; private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean s) { main.removeCallbacks(again); main.postDelayed(again, 250); } };

    /** Builds the conversation: messages above, the text field below. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); lv.setStackFromBottom(true); lv.setDividerHeight(0); lv.setOnFocusChangeListener((v, f) -> keys());
        with = new TextView(this); with.setTextSize(13); with.setTextColor(k.accent); with.setPadding(dp(12), dp(3), dp(12), 0); with.setVisibility(View.GONE); all.addView(with, all.getChildCount() - 1);
        LinearLayout w = new LinearLayout(this); w.setGravity(Gravity.CENTER_VERTICAL); w.setPadding(dp(6), dp(2), dp(8), dp(2)); text = new EditText(this); text.setTextSize(17); text.setHint(tr(R.string.write_here)); text.setMaxLines(4); text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT); text.setHorizontallyScrolling(false); text.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI); text.setMaxLines(4);
        text.setOnEditorActionListener((v, i, e) -> { if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) send(); return true; }); text.setOnFocusChangeListener((v, f) -> keys());
        text.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { } @Override public void onTextChanged(CharSequence s, int a, int c, int d) { } @Override public void afterTextChanged(Editable s) { counter(); keys(); } });
        w.addView(text, new LinearLayout.LayoutParams(0, -2, 1)); count = new TextView(this); count.setTextSize(12); count.setTextColor(k.dim); count.setPadding(dp(6), 0, 0, 0); w.addView(count); all.addView(w, all.getChildCount() - 1, new LinearLayout.LayoutParams(-1, -2));
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); getContentResolver().registerContentObserver(Store.ALL, true, watch); read(getIntent(), b == null);
        if (b != null) { text.setText(b.getString("text")); ArrayList<Uri> f = b.getParcelableArrayList("files"); if (f != null) files(f); if (b.getString("save_type") != null) { saving = new Store.Bit(); saving.id = b.getLong("save_id"); saving.type = b.getString("save_type"); } }
    }
    /** Another conversation was opened, from a notification for example. The unfinished message is kept. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); keep(); turn++; setIntent(i); items = new ArrayList<>(); rows.notifyDataSetChanged(); add.clear(); text.setText(null); loaded = false; limit = 60; read(i, true); }
    /** Keeps text and files in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("text", text.getText().toString()); ArrayList<Uri> f = new ArrayList<>(); for (Post.Add a : add) f.add(a.uri); b.putParcelableArrayList("files", f); if (saving != null) { b.putLong("save_id", saving.id); b.putString("save_type", saving.type); } }

    /** Works out who it is with and what is already written. */
    private void read(Intent i, boolean fresh) {
        thread = i.getLongExtra("thread", -1); at = i.getLongExtra("at", -1); atMms = i.getBooleanExtra("mms", false); ArrayList<String> n = i.getStringArrayListExtra("to"); String body = i.getStringExtra("body"); ArrayList<Uri> f = i.getParcelableArrayListExtra("files");
        bg(() -> {
            try { if (n != null && !n.isEmpty()) { thread = Store.thread(this, n); to = n; } else to = Store.numbers(this, thread); List<Store.Who> l = new ArrayList<>(); for (String x : to) l.add(Store.who(this, x)); who = l; } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "talk", e); ui(() -> { toast(tr(R.string.cannot_open)); finish(); }); return; }
            ui(() -> { if (front) shown = thread; List<String> l = new ArrayList<>(); for (Store.Who w : who) l.add(w.shown()); title.setText(l.isEmpty() ? tr(R.string.unknown) : TextUtils.join(", ", l)); boolean one = who.size() == 1 && who.get(0).name != null; sub.setVisibility(one || who.size() > 1 ? View.VISIBLE : View.GONE); sub.setText(one ? who.get(0).number : tr(Post.group(this) ? R.string.as_group : R.string.each_alone)); if (fresh) { String d = body != null ? body : Store.prefs(this).getString("draft_" + thread, null); if (d != null) { text.setText(d); text.setSelection(text.length()); } if (f != null) files(f); } load(); });
        });
    }
    /** On the screen: its messages count as read now. */
    @Override protected void onResume() { super.onResume(); front = true; shown = thread; if (thread >= 0) load(); }
    /** Off the screen: keep the unfinished message. */
    @Override protected void onPause() { super.onPause(); front = false; shown = -1; keep(); }
    /** Stops watching for new messages. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(watch); main.removeCallbacks(again); super.onDestroy(); }
    /** Not while it is being sent: send() sees to the draft then, or a sent message would come back as one. */
    private void keep() { if (!busy) Store.draft(this, thread, text.getText().toString()); }

    /** Reads the messages away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        if (thread < 0) return; int t = ++turn; long th = thread; bg(() -> {
            if (t != turn) return; List<Store.Msg> l; try { l = Store.messages(this, th, limit); boolean u = false; for (Store.Msg m : l) u |= m.unread && !m.mine; if (front && u) { Store.read(this, th); Note.show(this, Note.QUIET); } } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "load", e); return; }
            ui(() -> {
                if (t != turn) return; boolean first = !loaded, end = lv.getLastVisiblePosition() >= items.size() - 1; Store.Msg was = msg(); int grown = more ? l.size() - items.size() : 0; items = l; loaded = true; more = false; rows.notifyDataSetChanged(); say(l.isEmpty() ? tr(R.string.first_message) : "");
                if (first) { lv.setSelection(l.size() - 1); if (at >= 0) { for (int i = 0; i < l.size(); i++) if (l.get(i).id == at && l.get(i).mms == atMms) { lv.setSelection(i); lv.requestFocus(); at = -1; break; } if (at >= 0 && limit < 5000 && l.size() == limit) { limit = 5000; loaded = false; load(); return; } } if (at < 0 && lv.isFocused()) { } else text.requestFocus(); }
                else if (grown > 0) lv.setSelection(grown); else if (end && !lv.isFocused()) lv.setSelection(l.size() - 1); else if (was != null && lv.isFocused()) for (int i = 0; i < l.size(); i++) if (l.get(i).id == was.id && l.get(i).mms == was.mms) { lv.setSelection(i); break; } keys();
            });
        });
    }
    /** The highlighted message, or null. */
    private Store.Msg msg() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }

    // ---- the messages

    /** Picture, video, sound, card or file. */
    static String kind(String t) { return tr(t.startsWith("image/") ? R.string.picture : t.startsWith("video/") ? R.string.video : t.startsWith("audio/") ? R.string.sound : t.contains("vcard") ? R.string.card : R.string.file); }
    /** Turns messages into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row: ours on one side, theirs on the other, a date where a new day begins. */
        @Override public View getView(int i, View v, ViewGroup g) {
            Store.Msg m = items.get(i); LinearLayout out = new LinearLayout(Talk.this); out.setOrientation(LinearLayout.VERTICAL); out.setPadding(dp(8), dp(3), dp(8), dp(3)); out.setGravity(m.mine ? Gravity.END : Gravity.START);
            boolean day = i == 0 || !same(items.get(i - 1).date, m.date); if (day) { TextView t = line(DateUtils.formatDateTime(Talk.this, m.date, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_ALL), 12, k.dim); t.setPadding(0, dp(6), 0, dp(4)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.gravity = Gravity.CENTER_HORIZONTAL; out.addView(t, p); }
            LinearLayout b = new LinearLayout(Talk.this); b.setOrientation(LinearLayout.VERTICAL); b.setPadding(dp(9), dp(5), dp(9), dp(5)); b.setBackground(m.mine ? mine() : k.plate(org.ponydroidos.look.PonyLook.CARD, false, false)); int c = m.mine ? org.ponydroidos.look.PonyLook.on(k.accent) : k.onPlate(org.ponydroidos.look.PonyLook.CARD, false, false);
            if (who.size() > 1 && !m.mine && (i == 0 || day || items.get(i - 1).mine || !TextUtils.equals(items.get(i - 1).from, m.from))) { TextView t = line(name(m.from), 12, c); t.setTypeface(null, android.graphics.Typeface.BOLD); b.addView(t); }
            if (!TextUtils.isEmpty(m.subject)) { TextView t = line(m.subject, 16, c); t.setTypeface(null, android.graphics.Typeface.BOLD); b.addView(t); }
            for (Store.Bit x : m.bits) { Bitmap p = x.image() ? pic(x) : null; if (p != null) { ImageView w = new ImageView(Talk.this); w.setImageBitmap(p); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(p.getWidth(), p.getHeight()); q.setMargins(0, dp(2), 0, dp(3)); b.addView(w, q); } else b.addView(line("[" + kind(x.type) + "]" + (x.image() || TextUtils.isEmpty(x.name) ? "" : " " + x.name), 15, c)); }
            if (m.waiting) b.addView(line(m.status == Post.STATE_FETCHING ? tr(R.string.fetching) : m.status == Post.STATE_EXPIRED ? tr(R.string.expired) : tr(m.status == Post.STATE_FAILED ? R.string.fetch_failed : R.string.picture_waiting) + (m.size > 0 ? " (" + Formatter.formatShortFileSize(Talk.this, m.size) + ")" : ""), 15, c));
            if (!TextUtils.isEmpty(m.text)) { boolean big = m.bits.isEmpty() && android.icu.lang.UCharacter.hasBinaryProperty(m.text.codePointAt(0), 57) && m.text.codePointCount(0, m.text.length()) <= 6 && !m.text.matches(".*[\\p{L}\\p{N}].*"); b.addView(line(m.text, big ? 30 : 16, c)); }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); if (m.mine) p.setMarginStart(dp(34)); else p.setMarginEnd(dp(34)); out.addView(b, p);
            String s = DateUtils.formatDateTime(Talk.this, m.date, DateUtils.FORMAT_SHOW_TIME); if (m.failed()) s = tr(R.string.not_sent) + " · " + s; else if (m.sending()) s = tr(R.string.sending); else if (m.mine && !m.mms && m.status == 0) s = tr(R.string.arrived) + " · " + s; else if (m.mine && !m.mms && m.status >= 64) s = tr(R.string.not_arrived) + " · " + s;
            boolean next = i + 1 < items.size() && items.get(i + 1).mine == m.mine && items.get(i + 1).date - m.date < 120000 && !m.failed() && !m.sending() && !items.get(i + 1).failed(); if (!next) { TextView t = line(s, 11, m.failed() ? 0xFFE53935 : k.dim); t.setPadding(dp(3), dp(1), dp(3), 0); out.addView(t, new LinearLayout.LayoutParams(-2, -2)); } return out;
        }
    }
    /** Whether two times are on the same day. */
    private static boolean same(long a, long b) { java.util.Calendar x = java.util.Calendar.getInstance(), y = java.util.Calendar.getInstance(); x.setTimeInMillis(a); y.setTimeInMillis(b); return x.get(java.util.Calendar.YEAR) == y.get(java.util.Calendar.YEAR) && x.get(java.util.Calendar.DAY_OF_YEAR) == y.get(java.util.Calendar.DAY_OF_YEAR); }
    /** The balloon of our own messages. */
    private Drawable mine() { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(k.accent); g.setCornerRadius(dp(24) * k.round); return g; }
    /** A line of text. */
    private TextView line(String s, int size, int color) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t; }
    /** The name that goes with a number in this conversation. */
    private String name(String n) { for (Store.Who w : who) if (w.number.equals(n) || android.telephony.PhoneNumberUtils.compare(w.number, n)) return w.shown(); return n == null ? "" : n; }
    /** A small version of a picture; it comes in later. */
    private Bitmap pic(Store.Bit x) {
        Bitmap b = pics.get(x.id); if (b != null || !asked.add(x.id)) return b; int side = dp(170);
        bg(() -> { try { Bitmap p = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), x.uri()), (d, i, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int w = i.getSize().getWidth(), h = i.getSize().getHeight(), l = Math.max(w, h); if (l > side) d.setTargetSize(Math.max(1, w * side / l), Math.max(1, h * side / l)); }); ui(() -> { pics.put(x.id, p); asked.remove(x.id); boolean end = lv.getLastVisiblePosition() >= items.size() - 1; rows.notifyDataSetChanged(); if (end && !lv.isFocused()) lv.setSelection(items.size() - 1); }); } catch (IOException | RuntimeException | OutOfMemoryError ignored) { } }); return null;
    }

    // ---- writing

    /** Whether it has to go as an MMS: with files, or to a group. */
    private boolean asMms() { return !add.isEmpty() || to.size() > 1 && Post.group(this); }
    /** How many letters are left, and in how many parts it goes. */
    private void counter() { String s = text.getText().toString(); if (asMms()) { count.setText(s.isEmpty() && add.isEmpty() ? "" : "MMS"); return; } if (s.isEmpty()) { count.setText(""); return; } int[] l = SmsMessage.calculateLength(s, false); count.setText(l[0] > 1 ? l[2] + "\n×" + l[0] : l[2] < 30 ? String.valueOf(l[2]) : ""); }
    /** Looks up the picked files. */
    private void files(List<Uri> l) { bg(() -> { List<Post.Add> x = new ArrayList<>(); for (Uri u : l) try { x.add(Post.look(this, u)); } catch (RuntimeException ignored) { } ui(() -> { add.addAll(x); attached(); }); }); }
    /** Shows which files go with the message. */
    private void attached() { List<String> n = new ArrayList<>(); for (Post.Add a : add) n.add(kind(a.type) + ": " + a.name); with.setText(TextUtils.join("\n", n)); with.setVisibility(n.isEmpty() ? View.GONE : View.VISIBLE); counter(); keys(); }
    /** Sends the message, unless there is nothing to send or no SIM. */
    private void send() {
        String s = text.getText().toString(); if (busy || thread < 0 || to.isEmpty() || s.trim().isEmpty() && add.isEmpty()) return;
        android.telephony.TelephonyManager tm = getSystemService(android.telephony.TelephonyManager.class); if (tm.getSimState() == android.telephony.TelephonyManager.SIM_STATE_ABSENT) { toast(tr(R.string.no_sim)); return; }
        busy = true; long th = thread; boolean mms = asMms(); List<Post.Add> a = new ArrayList<>(add); List<String> n = new ArrayList<>(to);
        bg(() -> {
            String bad = null; try { if (mms) Post.mms(this, n, s, a); else Post.text(this, th, n, s); } catch (Post.TooBig e) { bad = tr(R.string.too_big, Formatter.formatShortFileSize(this, Post.max())); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMessages", "send", e); bad = tr(R.string.cannot_send); }
            Store.draft(this, th, bad == null ? null : s); String b = bad; ui(() -> { busy = false; if (b != null) { toast(b); return; } if (th != thread) return; text.setText(null); add.clear(); attached(); lv.setSelection(items.size() - 1); load(); });
        });
    }

    // ---- keys

    private boolean armed, ok;   // ok: its press began here, not in the keyboard or a box that just closed
    /** Whether the text runs from right to left; then the arrow for the menu changes sides. */
    private boolean rtl() { return text.getLayout() != null && text.length() > 0 ? text.getLayout().getParagraphDirection(text.getLayout().getLineCount() - 1) < 0 : getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; }

    /** Says at the bottom what the keys do: other ones while writing. */
    @Override void keys() {
        if (text == null || bar == null) return;
        if (text.isFocused()) { bar.set(items.isEmpty() ? null : "▲", tr(R.string.messages), text.length() > 0 || !add.isEmpty() ? "OK" : null, tr(R.string.send), rtl() ? "◀" : "▶", tr(R.string.menu)); return; }
        Store.Msg m = msg(); String w = m == null ? null : m.failed() ? tr(R.string.again) : m.waiting ? tr(R.string.fetch) : !m.bits.isEmpty() ? tr(R.string.open) : tr(R.string.menu); bar.set("✱", tr(R.string.menu), w == null ? null : "OK", w, "#", tr(R.string.write));
    }
    /** All keys. While writing, most belong to the keyboard; only the edges of the text are ours. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (text.isFocused()) {
            if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER) { if (down) { if (e.getRepeatCount() == 0) ok = true; } else { boolean y = ok && !e.isCanceled(); ok = false; if (y) send(); } return true; }
            // past the end of the text there is nowhere to go, so that is where the menu is
            if (c == (rtl() ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT) && text.getSelectionStart() == text.length() && text.getSelectionEnd() == text.length()) { if (down && e.getRepeatCount() == 0) armed = true; else if (!down && armed) { armed = false; if (!e.isCanceled()) menu(); } return true; }
            armed = false;
            if (c == KeyEvent.KEYCODE_DPAD_UP && down && (text.getLayout() == null || text.getLayout().getLineForOffset(Math.max(0, text.getSelectionStart())) == 0) && !items.isEmpty()) { lv.requestFocus(); lv.setSelection(items.size() - 1); return true; }
        } else {
            if (c == KeyEvent.KEYCODE_DPAD_DOWN && down && lv.isFocused() && lv.getSelectedItemPosition() >= items.size() - 1 && !lv.canScrollList(1)) { text.requestFocus(); return true; }
            if (c == KeyEvent.KEYCODE_DPAD_UP && down && lv.isFocused() && lv.getSelectedItemPosition() == 0 && items.size() == limit && !more) { more = true; limit += 100; load(); return true; }
            // letters go straight into the text
            if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) { if (!down) { text.requestFocus(); getSystemService(InputMethodManager.class).showSoftInput(text, 0); } return true; }
        }
        return super.dispatchKeyEvent(e);
    }
    /** Hash goes to the text field. */
    @Override void hash() { text.requestFocus(); getSystemService(InputMethodManager.class).showSoftInput(text, 0); }
    /** The green key calls; in a group it asks whom. */
    @Override void green() { if (to.size() == 1) call(to.get(0)); else if (!to.isEmpty()) { Menu m = new Menu(); for (Store.Who w : who) m.add(w.shown(), () -> call(w.number)); m.show(tr(R.string.call)); } }
    /** OK on a message: send it again, fetch it, or open what is in it. */
    @Override void open(int i) {
        Store.Msg m = items.get(i);
        if (m.failed()) bg(() -> Post.again(this, m, to)); else if (m.waiting) { if (m.status != Post.STATE_FETCHING) bg(() -> Post.fetch(this, m.id)); } else if (m.bits.size() == 1) view(m.bits.get(0)); else if (!m.bits.isEmpty()) { Menu x = new Menu(); for (Store.Bit b : m.bits) x.add(kind(b.type) + (TextUtils.isEmpty(b.name) ? "" : ": " + b.name), () -> view(b)); x.show(tr(R.string.open)); } else menu();
    }
    /** Opens a picture or file. */
    private void view(Store.Bit b) { go(new Intent(Intent.ACTION_VIEW).setDataAndType(b.uri(), b.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }

    /** The star menu. */
    @Override void menu() {
        Store.Msg m = msg(); Menu x = new Menu();
        if (m != null && !text.isFocused()) {
            if (!TextUtils.isEmpty(m.text)) {
                String code = m.mine ? null : Note.code(m.text); if (code != null) x.add(tr(R.string.copy_code, code), () -> copy(code)); Set<String> seen = new LinkedHashSet<>();
                Matcher w = Patterns.WEB_URL.matcher(m.text); while (w.find() && seen.size() < 4) { String u = w.group(); int s = w.start(); if (s > 0 && m.text.charAt(s - 1) == '@' || !seen.add(u)) continue; x.add(tr(R.string.open_link, u), () -> go(new Intent(Intent.ACTION_VIEW, Uri.parse(u.matches("(?i)[a-z]+://.*") ? u : "https://" + u)))); }
                Matcher p = Patterns.PHONE.matcher(m.text); int n = 0; while (p.find() && n < 3) { String t = p.group().trim(); if (T9.digits(t).length() < 7 || T9.digits(t).equals(code) || !seen.add(t)) continue; n++; x.add(tr(R.string.call_number, t), () -> call(t)); }
                x.add(R.string.copy, () -> copy(m.text)).add(R.string.forward, () -> startActivity(new Intent(this, To.class).putExtra("sms_body", m.text)));
            }
            for (Store.Bit b : m.bits) x.add(tr(R.string.save_file, kind(b.type)), () -> { saving = b; go2(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(b.type).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, TextUtils.isEmpty(b.name) ? "message" : b.name), SAVE); });
            if (m.failed()) x.add(R.string.again, () -> bg(() -> Post.again(this, m, to)));
            x.add(R.string.details, () -> details(m)).add(R.string.delete, () -> sure(tr(R.string.delete), tr(R.string.delete_message), R.string.delete, () -> bg(() -> getContentResolver().delete(m.uri(), null, null))));
        }
        x.add(R.string.add_picture, () -> go2(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PICTURE)).add(R.string.take_picture, () -> go2(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Parts.uri(shot())).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION), CAMERA)).add(R.string.add_file, () -> go2(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), FILE));
        if (!add.isEmpty()) x.add(R.string.remove_files, () -> { add.clear(); attached(); }); if (!who.isEmpty()) x.add(R.string.call, this::green); if (who.size() == 1) x.add(who.get(0).name == null ? R.string.save_number : R.string.contact, () -> go(Main.contact(who.get(0)))); x.show(title.getText().toString());
    }
    /** Where the camera puts a picture. */
    private File shot() { return Parts.file(this, "shot.jpg"); }
    /** Asks another app for something. */
    private void go2(Intent i, int code) { try { startActivityForResult(i, code); } catch (android.content.ActivityNotFoundException e) { toast(tr(R.string.no_app)); } }
    /** Copies a text. */
    private void copy(String s) { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(null, s)); toast(tr(R.string.copied)); }
    /** When it was sent, by whom, and how big it is. */
    private void details(Store.Msg m) {
        int f = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_YEAR; String s = tr(m.mms ? R.string.is_mms : R.string.is_sms) + "\n" + (m.mine ? tr(R.string.d_to, TextUtils.join(", ", to)) : tr(R.string.d_from, m.from)) + "\n" + (m.mine ? DateUtils.formatDateTime(this, m.date, f) : tr(R.string.d_received, DateUtils.formatDateTime(this, m.date, f)) + (m.sent > 0 ? "\n" + tr(R.string.d_sent, DateUtils.formatDateTime(this, m.sent, f)) : "")) + (m.failed() && m.error != 0 ? "\n" + tr(R.string.d_error, m.error) : "");
        new AlertDialog.Builder(this).setTitle(tr(R.string.details)).setMessage(s).setPositiveButton(android.R.string.ok, null).show();
    }
    /** What another app gave: a file to send, or a place to save one. */
    @Override protected void onActivityResult(int q, int r, Intent d) {
        super.onActivityResult(q, r, d); if (r != RESULT_OK) return; List<Uri> l = new ArrayList<>();
        if (q == SAVE) { Store.Bit b = saving; Uri u = d == null ? null : d.getData(); if (b == null || u == null) return; bg(() -> { try (InputStream i = getContentResolver().openInputStream(b.uri()); OutputStream o = getContentResolver().openOutputStream(u, "wt")) { byte[] x = new byte[16384]; int n; while ((n = i.read(x)) > 0) o.write(x, 0, n); ui(() -> toast(tr(R.string.saved))); } catch (IOException | RuntimeException e) { ui(() -> toast(tr(R.string.not_saved))); } }); return; }
        if (q == CAMERA) { File f = Parts.file(this, "p" + System.currentTimeMillis() + ".jpg"); if (shot().renameTo(f)) l.add(Parts.uri(f)); } else if (d != null) { if (d.getClipData() != null) for (int i = 0; i < d.getClipData().getItemCount(); i++) l.add(d.getClipData().getItemAt(i).getUri()); else if (d.getData() != null) l.add(d.getData()); }
        files(l); text.requestFocus();
    }
}
