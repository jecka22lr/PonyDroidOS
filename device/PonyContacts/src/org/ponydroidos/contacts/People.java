// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal;
import android.provider.ContactsContract.Contacts;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.util.LruCache;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everybody. Typing on the number keys finds names and numbers. Other apps get this screen to pick someone. */
public class People extends Page {
    static final int BROWSE = 0, PICK = 1, ADD_TO = 2, JOIN = 3, SHORTCUT = 4, PHOTO = 5;
    private int mode = BROWSE; private String want, words; private long not = -1;
    private List<Book.One> all = Collections.emptyList(); private Map<Long, List<String>> numbers; private final StringBuilder typed = new StringBuilder();
    /** String = a heading, One = somebody, Integer = something to do. */
    private List<Object> items = new ArrayList<>(); private final Rows rows = new Rows(); private volatile int turn; private boolean loaded, asked;
    private final LruCache<String, Bitmap> faces = new LruCache<>(60); private final Set<String> wanted = new HashSet<>();
    private final Runnable again = this::load;
    private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean self) { numbers = null; faces.evictAll(); wanted.clear(); main.removeCallbacks(again); main.postDelayed(again, 400); } };

    /** Shows the list; asks for permission the first time. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); read(getIntent());
        if (b != null) typed.append(b.getString("typed", ""));
        getContentResolver().registerContentObserver(ContactsContract.AUTHORITY_URI, true, watch);
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != 0) { say(tr(R.string.needs_permission)); requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.WRITE_CONTACTS, android.Manifest.permission.CALL_PHONE, android.Manifest.permission.READ_PHONE_STATE}, 1); } else load();
        head(); keys();
    }
    /** Allowed: read the list. */
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) { if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == 0) load(); }
    /** Stops watching for changes. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(watch); main.removeCallbacks(again); super.onDestroy(); }
    /** Keeps the typed letters in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("typed", typed.toString()); }
    /** Opened again while running. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (Intent.ACTION_MAIN.equals(i.getAction())) return; read(i); load(); }

    /** Works out what is wanted: just looking, picking somebody, or a search from another app. */
    private void read(Intent i) {
        String a = i.getAction() == null ? "" : i.getAction(), t = i.resolveType(this); t = t == null ? "" : t;
        mode = BROWSE; want = null; words = null;
        switch (a) {
            case Intent.ACTION_PICK: case Intent.ACTION_GET_CONTENT: mode = PICK; want = t.contains("phone") ? Phone.CONTENT_ITEM_TYPE : t.contains("email") ? Email.CONTENT_ITEM_TYPE : t.contains("postal") ? StructuredPostal.CONTENT_ITEM_TYPE : null; break;
            case Intent.ACTION_INSERT_OR_EDIT: mode = ADD_TO; break;
            case Intent.ACTION_ATTACH_DATA: mode = PHOTO; break;
            case "org.ponydroidos.contacts.JOIN": mode = JOIN; not = i.getLongExtra("not", -1); break;
            case Intent.ACTION_CREATE_SHORTCUT: mode = SHORTCUT; String n = i.getComponent() == null ? "" : i.getComponent().getClassName(); want = n.endsWith("Dial") || n.endsWith("Message") ? Phone.CONTENT_ITEM_TYPE : null; break;
            case Intent.ACTION_SEARCH: words = i.getStringExtra(android.app.SearchManager.QUERY); break;
            case "com.android.contacts.action.LIST_CONTACTS_WITH_PHONES": want = Phone.CONTENT_ITEM_TYPE; break;
        }
    }

    // ---- what is shown

    /** Reads the list away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        int t = ++turn; String m = want != null ? want : mode == BROWSE && Book.prefs(this).getBoolean("only_phone", false) ? Phone.CONTENT_ITEM_TYPE : null, w = words; boolean n = typed.length() > 0;
        bg(() -> { if (t != turn) return; List<Book.One> l; Map<Long, List<String>> x; try { l = Book.list(this, m, w); x = n && numbers == null ? Book.numbers(this) : null; } catch (RuntimeException e) { android.util.Log.w("PonyContacts", "list", e); return; } ui(() -> { if (t != turn) return; all = l; if (x != null) numbers = x; loaded = true; show(true); }); });
    }
    /** Builds the list from what was loaded and typed. */
    private void show(boolean stay) {
        Object was = selected(); int pos = lv.getSelectedItemPosition(); List<Object> l = new ArrayList<>(); String t = typed.toString();
        if (t.isEmpty()) {
            if (mode == ADD_TO) l.add(R.string.new_contact);
            boolean stars = false; if (words == null && mode != JOIN) for (Book.One o : all) if (o.star) { if (!stars) l.add(tr(R.string.favourites)); stars = true; l.add(o); }
            String h = null; for (Book.One o : all) { if (o.id == not) continue; if (words == null && !o.head.equals(h)) l.add(h = o.head); l.add(o); }
        } else {
            List<Object> later = new ArrayList<>(), last = new ArrayList<>();
            for (Book.One o : all) {
                if (o.id == not) continue; int[] at = T9.find(o.name, t); if (at == null && o.kana != null) at = T9.find(o.kana, t);
                if (at != null) (at[0] == 0 ? l : later).add(o); else if (numbers != null && numbers.containsKey(o.id)) for (String x : numbers.get(o.id)) if (T9.inNumber(x, t)) { last.add(o); break; }
            }
            l.addAll(later); l.addAll(last); if (mode == BROWSE && t.length() > 2) { l.add(R.string.call_typed); l.add(R.string.save_typed); }
        }
        items = l; rows.notifyDataSetChanged(); head();
        say(!loaded || !l.isEmpty() ? "" : tr(!t.isEmpty() || words != null ? R.string.nobody_found : want != null && mode != BROWSE ? R.string.nobody_with : R.string.nobody));
        int s = -1; if (stay && was != null) for (int i = 0; i < l.size(); i++) if (same(l.get(i), was) && (s < 0 || Math.abs(i - pos) < Math.abs(s - pos))) s = i;
        if (s < 0) { s = stay ? Math.max(0, Math.min(pos, l.size() - 1)) : 0; while (s < l.size() - 1 && l.get(s) instanceof String) s++; }
        int go = s; if (!l.isEmpty()) { if (go > 0 && l.get(go - 1) instanceof String && !stay) lv.setSelectionFromTop(go, dp(26)); else lv.setSelection(go); lv.requestFocus(); } keys(); ui(this::keys);
    }
    /** Whether two rows are the same person, for keeping the highlight. */
    private static boolean same(Object a, Object b) { return a instanceof Book.One && b instanceof Book.One ? ((Book.One) a).id == ((Book.One) b).id : a.equals(b); }
    /** The highlighted row, or null. */
    private Object selected() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }
    /** The highlighted person, or null. */
    private Book.One one() { Object o = selected(); return o instanceof Book.One ? (Book.One) o : null; }
    /** The title: what was typed, what is searched for, or what is to be picked. */
    private void head() {
        title.setText(typed.length() > 0 ? typed : words != null ? tr(R.string.results, words) : tr(mode == BROWSE ? R.string.app_name : mode == PICK ? want == null ? R.string.pick_contact : want.equals(Phone.CONTENT_ITEM_TYPE) ? R.string.pick_number : want.equals(Email.CONTENT_ITEM_TYPE) ? R.string.pick_email : R.string.pick_address : mode == ADD_TO ? R.string.add_to : mode == JOIN ? R.string.pick_same : R.string.pick_contact));
        int n = 0; for (Object o : items) if (o instanceof Book.One) n++;
        sub.setVisibility(loaded ? View.VISIBLE : View.GONE); sub.setText(typed.length() > 0 || words != null ? trn(R.plurals.people, n, n) : all.isEmpty() ? "" : tr(R.string.type_to_find)); if (sub.length() == 0) sub.setVisibility(View.GONE);
    }

    /** The parts of one row. */
    private static final class Row { LinearLayout v; ImageView face; TextView name, small; }
    /** Turns people into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return items.get(i) instanceof String ? 0 : 1; }
        /** Headings can't be picked. */
        @Override public boolean areAllItemsEnabled() { return false; }
        /** The letters between the names are headings and can't be picked. */
        @Override public boolean isEnabled(int i) { return !(items.get(i) instanceof String); }
        /** Fills a row: a heading, a person, or something to do with the typed number. */
        @Override public View getView(int i, View v, ViewGroup g) {
            Object o = items.get(i);
            if (o instanceof String) { TextView t = (TextView) v; if (t == null) { t = new TextView(People.this); t.setTextSize(13); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextColor(k.accent); t.setPadding(dp(12), dp(8), dp(12), dp(2)); } t.setText((String) o); return t; }
            Row r;
            if (v == null) {
                r = new Row(); r.v = new LinearLayout(People.this); r.v.setGravity(Gravity.CENTER_VERTICAL); r.v.setPadding(dp(10), dp(5), dp(10), dp(5)); r.v.setMinimumHeight(dp(52)); r.face = new ImageView(People.this); r.v.addView(r.face, new LinearLayout.LayoutParams(dp(36), dp(36)));
                LinearLayout t = new LinearLayout(People.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0); r.name = new TextView(People.this); r.name.setTextSize(17.5f); r.name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); r.name.setTextColor(k.text); r.name.setSingleLine(); r.name.setEllipsize(TextUtils.TruncateAt.END); r.small = new TextView(People.this); r.small.setTextSize(13); r.small.setTextColor(k.soft()); r.small.setSingleLine();
                t.addView(r.name); t.addView(r.small); r.v.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); r.v.setTag(r);
            } else r = (Row) v.getTag();
            String small = null;
            if (o instanceof Integer) { r.name.setText((Integer) o == R.string.call_typed ? tr(R.string.call_typed, typed) : tr((Integer) o)); r.face.setImageBitmap(faceOf((Integer) o == R.string.call_typed ? "☎" : "＋", null)); }
            else {
                Book.One p = (Book.One) o; CharSequence n = p.name; String t = typed.toString();
                if (!t.isEmpty()) { int[] at = T9.find(p.name, t); if (at != null) { SpannableString s = new SpannableString(n); s.setSpan(new UnderlineSpan(), at[0], at[1], 0); s.setSpan(new StyleSpan(Typeface.BOLD), at[0], at[1], 0); n = s; } else if (p.kana != null && T9.find(p.kana, t) != null) small = p.kana; else if (numbers != null && numbers.containsKey(p.id)) for (String x : numbers.get(p.id)) if (T9.inNumber(x, t)) { small = x; break; } }
                r.name.setText(n); r.face.setImageBitmap(faceOf(p.name, p.pic));
            }
            r.small.setVisibility(small == null ? View.GONE : View.VISIBLE); r.small.setText(small); return r.v;
        }
    }
    /** Pictures come later, the letter stands in for them. */
    private Bitmap faceOf(String name, String pic) {
        int s = dp(36); String c = name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1)); Bitmap b = pic == null ? null : faces.get(pic); if (b != null) return b;
        b = faces.get("\n" + c); if (b == null) { if (name.equals("☎") || name.equals("＋")) b = sign(name, s); else b = Book.face(k, null, c, s); faces.put("\n" + c, b); }
        if (pic != null && wanted.add(pic)) bg(() -> { Bitmap p = Book.pic(this, pic, s); if (p != null) { Bitmap f = Book.face(k, p, "", s); ui(() -> { faces.put(pic, f); wanted.remove(pic); rows.notifyDataSetChanged(); }); } });
        return b;
    }
    /** The round sign in front of rows that do something. */
    private Bitmap sign(String t, int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); android.graphics.drawable.Drawable x = getDrawable(t.equals("☎") ? R.drawable.ic_call : R.drawable.ic_add); x.setTint(k.accent); int m = s / 8; x.setBounds(m, m, s - m, s - m); x.draw(new android.graphics.Canvas(b)); return b;
    }

    // ---- keys

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        Object o = selected(); String ok = o == null ? null : "OK", w = tr(o instanceof Book.One ? mode == BROWSE ? R.string.open : R.string.choose : o instanceof Integer && (Integer) o == R.string.call_typed ? R.string.call : R.string.add);
        if (typed.length() > 0) bar.set("✱", tr(R.string.menu), ok, w, "CLR", tr(R.string.erase)); else bar.set("✱", tr(R.string.menu), ok, w, mode == BROWSE ? "#" : null, tr(R.string.new_short));
    }
    /** Typing searches right away. */
    @Override boolean digit(char c) { typed.append(c); typed(); return true; }
    /** Something was typed. The numbers are only read when typing starts, as most visits don't need them. */
    private void typed() { if (typed.length() > 0 && numbers == null && !asked) { asked = true; bg(() -> { Map<Long, List<String>> m = Book.numbers(this); ui(() -> { asked = false; numbers = m; show(false); }); }); } show(false); }
    /** Back takes off the last letter, then ends the search, then leaves. */
    @Override public void onBackPressed() {
        if (typed.length() > 0) { typed.setLength(typed.length() - 1); typed(); return; }
        if (words != null && mode != BROWSE || words != null && !Intent.ACTION_SEARCH.equals(getIntent().getAction())) { words = null; load(); return; }
        super.onBackPressed();
    }
    /** Left and right jump from letter to letter. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode();
        if ((c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT) && !items.isEmpty()) { if (e.getAction() == KeyEvent.ACTION_DOWN) jump(c == KeyEvent.KEYCODE_DPAD_RIGHT); return true; }
        return super.dispatchKeyEvent(e);
    }
    /** To the next or the previous letter. */
    private void jump(boolean on) {
        int p = Math.max(0, lv.getSelectedItemPosition()), i;
        if (on) { i = p + 1; while (i < items.size() && !(items.get(i) instanceof String)) i++; if (i >= items.size()) { lv.setSelection(items.size() - 1); return; } }
        else { i = p - 1; while (i > 0 && !(items.get(i) instanceof String)) i--; if (i == p - 1 && i > 0) { i--; while (i > 0 && !(items.get(i) instanceof String)) i--; } i = Math.max(0, i); }
        lv.setSelectionFromTop(Math.min(items.size() - 1, items.get(i) instanceof String ? i + 1 : i), dp(26));
    }
    /** Hash makes a new contact. */
    @Override void hash() { if (mode == BROWSE) go(new Intent(this, Edit.class).setAction(Intent.ACTION_INSERT)); }
    /** The green key calls the highlighted person, or the typed number. */
    @Override void green() { Book.One o = one(); if (mode != BROWSE) return; if (o == null) { if (typed.length() > 2) call(typed.toString()); } else number(o, false, i -> call(i.text())); }

    /** OK on a row: open, pick, or do what the row says. */
    @Override void open(int i) {
        Object o = items.get(i); String t = typed.toString();
        if (o instanceof Integer) {
            if ((Integer) o == R.string.call_typed) call(t);
            else if ((Integer) o == R.string.save_typed) new Menu().add(R.string.new_contact, () -> go(new Intent(this, Edit.class).setAction(Intent.ACTION_INSERT).putExtra(ContactsContract.Intents.Insert.PHONE, t))).add(R.string.add_to, () -> go(new Intent(this, Pick.class).setAction(Intent.ACTION_INSERT_OR_EDIT).putExtra(ContactsContract.Intents.Insert.PHONE, t))).show(t);
            else edit(null);
            return;
        }
        Book.One p = (Book.One) o;
        switch (mode) {
            case BROWSE: startActivity(new Intent(this, Person.class).setAction(Intent.ACTION_VIEW).setData(p.uri())); break;
            case PICK: if (want == null) give(p.uri()); else pick(p, want, true, x -> give(android.content.ContentUris.withAppendedId(want.equals(Phone.CONTENT_ITEM_TYPE) ? Phone.CONTENT_URI : want.equals(Email.CONTENT_ITEM_TYPE) ? Email.CONTENT_URI : StructuredPostal.CONTENT_URI, x.id))); break;
            case ADD_TO: edit(p); break;
            case JOIN: setResult(RESULT_OK, new Intent().putExtra("id", p.id)); finish(); break;
            case PHOTO: photo(p); break;
            case SHORTCUT: if (want == null) shortcut(this, p, null, false, true); else pick(p, want, true, x -> shortcut(this, p, x.text(), getIntent().getComponent().getClassName().endsWith("Message"), true)); break;
        }
    }
    /** Hands the picked person to the asking app and closes. */
    private void give(Uri u) { setResult(RESULT_OK, new Intent().setData(u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); finish(); }
    /** Opens the form, with whatever the other app wants filled in. */
    private void edit(Book.One p) { Intent x = new Intent(this, Edit.class).setAction(p == null ? Intent.ACTION_INSERT : Intent.ACTION_EDIT).setData(p == null ? null : p.uri()).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT); if (getIntent().getExtras() != null) x.putExtras(getIntent().getExtras()); startActivity(x); finish(); }
    /** Gives a person the picture that another app sent. */
    private void photo(Book.One p) {
        Uri u = getIntent().getData(); if (u == null) { finish(); return; }
        change(() -> { List<Long> m = Book.mine(this, p.id); if (m.isEmpty()) throw new java.io.IOException("read only"); Book.photo(this, m.get(0), Book.square(this, u, 720)); }, () -> { toast(tr(R.string.saved)); setResult(RESULT_OK); finish(); });
    }
    /** For the home screen: the contact itself, or a call or message to one number. */
    static void shortcut(Page a, Book.One p, String number, boolean message, boolean answer) {
        a.bg(() -> {
            Bitmap f = Book.face(a.k, Book.pic(a, p.pic, a.dp(48)), p.name, a.dp(48));
            Intent i = number == null ? new Intent(Intent.ACTION_VIEW, p.uri()).setPackage(a.getPackageName()) : message ? new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)) : new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null));
            ShortcutInfo s = new ShortcutInfo.Builder(a, p.key + (number == null ? "" : (message ? " sms " : " tel ") + number)).setShortLabel(p.name).setIcon(Icon.createWithBitmap(f)).setIntent(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).build();
            a.ui(() -> { ShortcutManager m = a.getSystemService(ShortcutManager.class); if (answer) { a.setResult(RESULT_OK, m.createShortcutResultIntent(s)); a.finish(); } else if (!m.isRequestPinShortcutSupported() || !m.requestPinShortcut(s, null)) a.toast(tr(R.string.no_home)); });
        });
    }

    /** The star menu. */
    @Override void menu() {
        Menu m = new Menu(); Book.One o = one();
        if (mode == BROWSE && o != null) {
            if (o.phone) m.add(R.string.call, () -> number(o, false, i -> call(i.text()))).add(R.string.message, () -> number(o, false, i -> text(i.text())));
            m.add(o.star ? R.string.unstar : R.string.star, () -> change(() -> Book.set(this, o.id, Contacts.STARRED, o.star ? 0 : 1), null)).add(R.string.edit, () -> go(new Intent(this, Edit.class).setAction(Intent.ACTION_EDIT).setData(o.uri())))
             .add(R.string.share, () -> share(Collections.singletonList(o.key), o.name)).add(R.string.delete, () -> sure(tr(R.string.delete_q, o.name), tr(R.string.delete_text), R.string.delete, () -> change(() -> Book.delete(this, o.uri()), null)));
        }
        if (mode == BROWSE) m.add(R.string.new_contact, this::hash);
        m.add(R.string.write_to_find, this::write);
        if (mode == BROWSE) m.add(R.string.move_contacts, this::move).add(R.string.settings, this::settings);
        m.show(o == null || mode != BROWSE ? tr(R.string.app_name) : o.name);
    }
    /** Searching with written words instead of number keys. */
    private void write() {
        EditText t = new EditText(this); t.setSingleLine(); t.setText(words); t.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        AlertDialog x = new AlertDialog.Builder(this).setTitle(tr(R.string.write_to_find)).setView(t).setPositiveButton(tr(R.string.find), (y, i) -> { words = t.getText().toString().trim(); if (words.isEmpty()) words = null; typed.setLength(0); load(); }).setNegativeButton(android.R.string.cancel, null).create();
        t.setOnEditorActionListener((v, i, e) -> { x.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; }); x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); x.show(); t.requestFocus();
    }
    /** The menu for bringing contacts in and out. */
    private void move() {
        new Menu().add(R.string.from_sim, () -> go(new Intent(this, Cards.class).setAction(Cards.SIM))).add(R.string.from_file, () -> go(new Intent(this, Cards.class).setAction(Cards.FILE))).add(R.string.to_file, () -> go(new Intent(this, Cards.class).setAction(Cards.SAVE)))
            .add(R.string.share_all, () -> { List<String> l = new ArrayList<>(); for (Book.One o : all) l.add(o.key); if (l.size() > 200) toast(tr(R.string.too_many)); else if (!l.isEmpty()) share(l, tr(R.string.share_all)); }).show(tr(R.string.move_contacts));
    }
    /** The two settings there are. */
    private void settings() {
        boolean lf = Book.lastFirst(this), op = Book.prefs(this).getBoolean("only_phone", false);
        new AlertDialog.Builder(this).setTitle(tr(R.string.settings)).setMultiChoiceItems(new String[]{tr(R.string.last_first), tr(R.string.only_phone)}, new boolean[]{lf, op}, (x, i, on) -> Book.prefs(this).edit().putBoolean(i == 0 ? "last_first" : "only_phone", on).apply()).setPositiveButton(tr(R.string.done), null).setOnDismissListener(x -> load()).show();
    }
}
