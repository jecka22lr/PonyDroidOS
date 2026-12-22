// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import static org.ponydroidos.t.Tr.tr;

import android.accounts.Account;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.*;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.Intents.Insert;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A new contact, or changes to one. Only what was changed is written, everything else stays as it was. */
public class Edit extends Activity {
    private static final int PICTURE = 1, CAMERA = 2;
    /** A text field and the place in the storage it belongs to: which entry, which column. */
    private static final class Field { String mime, column, was = "", label; long id = -1; int type, typeWas; EditText text; TextView kind; Field same; }

    private PonyLook k; private float d; private LinearLayout form; private TextView title; private KeyBar bar; private ImageView face; private ScrollView scroll; private View add, picture;
    private final List<Field> fields = new ArrayList<>(); private final ExecutorService io = Executors.newSingleThreadExecutor(); private final Handler main = new Handler(Looper.getMainLooper());
    private long contact = -1, raw = -1; private Account home; private List<Account> homes = new ArrayList<>(); private Bitmap photo; private boolean photoSet, hadPhoto, saving, ready;

    /** Screen pixels for a size that is the same on every screen. */
    private int dp(float x) { return Math.round(x * d); }
    private void ui(Runnable r) { main.post(() -> { if (!isDestroyed()) r.run(); }); }
    /** A message. */
    private void toast(int s) { Toast.makeText(this, tr(s), Toast.LENGTH_LONG).show(); }

    /** Builds the form, filled in when there is a contact already. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); k = new PonyLook(this); d = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        title = new TextView(this); title.setBackground(k.titleBar()); title.setTextColor(k.barText); title.setTextSize(18); title.setGravity(Gravity.CENTER_VERTICAL); title.setPadding(dp(12), dp(6), dp(12), dp(7)); title.setMinimumHeight(dp(46)); l.addView(title, new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(this); form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(0, 0, 0, dp(10)); scroll.addView(form); l.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1)); bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l);
        if (checkSelfPermission(android.Manifest.permission.WRITE_CONTACTS) != 0) { toast(R.string.needs_permission); finish(); return; }
        Uri u = getIntent().getData(); boolean edit = Intent.ACTION_EDIT.equals(getIntent().getAction()) && u != null; title.setText(tr(edit ? R.string.edit : R.string.new_contact)); bar.set();
        io.execute(() -> {
            List<Book.Item> had = new ArrayList<>(); Bitmap f = null; String name = "";
            try {
                homes = Book.accounts(this); home = Book.home(this);
                if (edit) {
                    contact = Book.contact(this, u); Book.One o = contact < 0 ? null : Book.one(this, contact); if (o == null) { ui(() -> { toast(R.string.gone); finish(); }); return; }
                    List<Long> m = Book.mine(this, contact); if (!m.isEmpty()) { raw = m.get(0); had = Book.items(this, Data.RAW_CONTACT_ID, raw); }
                    f = Book.pic(this, o.pic, dp(56)); name = o.name;
                }
            } catch (RuntimeException e) { android.util.Log.w("PonyContacts", "edit", e); ui(() -> { toast(R.string.gone); finish(); }); return; }
            List<Book.Item> h = had; Bitmap x = f; String n = name; ui(() -> build(h, x, n));
        });
    }
    /** Stops what is still running in the background. */
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }

    // ---- the form

    /** Puts the fields in the form: picture, names, then what the contact has. */
    private void build(List<Book.Item> had, Bitmap pic, String name) {
        hadPhoto = pic != null;
        LinearLayout p = row(); p.setOrientation(LinearLayout.HORIZONTAL); p.setGravity(Gravity.CENTER_VERTICAL); face = new ImageView(this); face.setImageBitmap(Book.face(k, pic, name, dp(48))); p.addView(face, new LinearLayout.LayoutParams(dp(48), dp(48))); TextView t = words(tr(R.string.picture), 17, k.text); t.setPadding(dp(12), 0, 0, 0); p.addView(t); p.setOnClickListener(v -> picture()); picture = p; form.addView(p);
        if (raw < 0 && !homes.isEmpty()) { LinearLayout w = row(); w.addView(words(tr(R.string.saved_in), 13, k.dim)); TextView v = words(home == null ? tr(R.string.this_phone) : home.name, 17, k.text); w.addView(v); w.setOnClickListener(x -> { String[] n = new String[homes.size() + 1]; n[0] = tr(R.string.this_phone); for (int i = 0; i < homes.size(); i++) n[i + 1] = homes.get(i).name; new AlertDialog.Builder(this).setTitle(tr(R.string.saved_in)).setItems(n, (y, i) -> { home = i == 0 ? null : homes.get(i - 1); v.setText(n[i]); }).show(); }); form.addView(w); }

        Book.Item nm = first(had, StructuredName.CONTENT_ITEM_TYPE), og = first(had, Organization.CONTENT_ITEM_TYPE); boolean lastFirst = Locale.getDefault().getLanguage().matches("ja|zh|ko|hu|vi");
        Field a = part(null, nm, StructuredName.CONTENT_ITEM_TYPE, 2, 0), b = part(a, nm, StructuredName.CONTENT_ITEM_TYPE, 3, 0); if (lastFirst) { show(b, tr(R.string.last_name)); show(a, tr(R.string.first_name)); } else { show(a, tr(R.string.first_name)); show(b, tr(R.string.last_name)); }
        if (nm != null && (nm.d[7] != null || nm.d[9] != null) || Locale.getDefault().getLanguage().equals("ja")) spoken(a, nm);
        for (String m : new String[]{Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE}) { boolean any = false; for (Book.Item i : had) if (m.equals(i.mime)) { entry(i, m); any = true; } if (!any) entry(null, m); }
        if (og != null) company(og);
        for (String m : MORE) for (Book.Item i : had) if (m.equals(i.mime) && (!m.equals(Event.CONTENT_ITEM_TYPE) || i.type() == Event.TYPE_BIRTHDAY)) entry(i, m);
        extras(getIntent().getExtras());
        LinearLayout more = row(); TextView w = words(tr(R.string.add_field), 17, k.accent); more.addView(w); more.setOnClickListener(v -> more()); add = more; form.addView(more);
        LinearLayout s = row(); TextView y = words(tr(R.string.save), 18, k.accent); y.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); y.setGravity(Gravity.CENTER); s.addView(y, new LinearLayout.LayoutParams(-1, -2)); s.setOnClickListener(v -> save()); form.addView(s);
        ready = true; Field go = fields.get(lastFirst ? 1 : 0); if (raw >= 0 && getIntent().hasExtra(Insert.PHONE)) go = fields.get(0); go.text.requestFocus(); getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private static final String[] MORE = {StructuredPostal.CONTENT_ITEM_TYPE, Event.CONTENT_ITEM_TYPE, Website.CONTENT_ITEM_TYPE, Nickname.CONTENT_ITEM_TYPE, Note.CONTENT_ITEM_TYPE};
    /** The first entry of a kind. */
    private static Book.Item first(List<Book.Item> l, String m) { for (Book.Item i : l) if (m.equals(i.mime)) return i; return null; }
    /** A text. */
    private TextView words(String s, int size, int color) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t; }
    /** A row that can be highlighted. */
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setFocusable(true); l.setClickable(true); l.setBackground(k.selector()); l.setDefaultFocusHighlightEnabled(false); l.setPadding(dp(14), dp(7), dp(14), dp(7));
        l.setOnFocusChangeListener((v, f) -> { if (f) bar.set("✱", tr(R.string.menu), "OK", tr(R.string.choose)); }); return l;
    }
    /** One column of an entry, not on the screen yet. with = another column of the same entry. */
    private Field part(Field with, Book.Item i, String mime, int column, int type) {
        Field f = new Field(); f.mime = mime; f.column = "data" + column; f.same = with; if (i != null) { f.id = i.id; f.was = i.d[column] == null ? "" : i.d[column]; f.type = i.type(); f.label = i.d[3]; } else f.type = type; f.typeWas = f.type;
        f.text = new EditText(this); f.text.setTextSize(18); f.text.setText(mime.equals(Event.CONTENT_ITEM_TYPE) && Say.date(f.was) != null ? Say.typed(this, Say.date(f.was)) : f.was); fields.add(f); return f;
    }
    /** Shows a field. The keyboard fits what goes in: numbers, names, an address. */
    private void show(Field f, String label) {
        TextView t = words(label, 13, k.dim); t.setPadding(dp(14), dp(5), dp(14), 0); int at = add == null ? form.getChildCount() : form.indexOfChild(add);
        int c = InputType.TYPE_CLASS_TEXT;
        switch (f.mime) {
            case Phone.CONTENT_ITEM_TYPE: c = InputType.TYPE_CLASS_PHONE; break;
            case Email.CONTENT_ITEM_TYPE: c |= InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; break;
            case Website.CONTENT_ITEM_TYPE: c |= InputType.TYPE_TEXT_VARIATION_URI; break;
            case Event.CONTENT_ITEM_TYPE: c = InputType.TYPE_CLASS_NUMBER; f.text.setHint(Say.hint(this)); break;
            case StructuredPostal.CONTENT_ITEM_TYPE: case Note.CONTENT_ITEM_TYPE: c |= InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES; break;
            case StructuredName.CONTENT_ITEM_TYPE: c |= InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS; break;
            default: c |= InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        }
        f.text.setInputType(c); if ((c & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0 || (c & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) { f.text.setSingleLine(); f.text.setImeOptions(EditorInfo.IME_ACTION_NEXT); } else f.text.setMaxLines(5);
        f.text.setOnFocusChangeListener((v, on) -> { if (on) bar.set(); });
        if (!types(f).isEmpty()) { f.kind = t; t.setTextSize(14); t.setTextColor(k.accent); t.setFocusable(true); t.setClickable(true); t.setBackground(k.selector()); t.setDefaultFocusHighlightEnabled(false); t.setPadding(dp(14), dp(5), dp(14), dp(5)); t.setOnClickListener(v -> kind(f)); t.setOnFocusChangeListener((v, on) -> { if (on) bar.set("✱", tr(R.string.menu), "OK", tr(R.string.change)); }); kindText(f); }
        form.addView(t, at); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(dp(10), 0, dp(10), 0); form.addView(f.text, at + 1, p);
    }
    /** A field for an entry; without one it is empty and of the usual kind. */
    private Field entry(Book.Item i, String m) {
        int type = m.equals(Phone.CONTENT_ITEM_TYPE) ? Phone.TYPE_MOBILE : m.equals(Email.CONTENT_ITEM_TYPE) ? Email.TYPE_HOME : m.equals(StructuredPostal.CONTENT_ITEM_TYPE) ? StructuredPostal.TYPE_HOME : m.equals(Event.CONTENT_ITEM_TYPE) ? Event.TYPE_BIRTHDAY : m.equals(Website.CONTENT_ITEM_TYPE) ? Website.TYPE_HOMEPAGE : m.equals(Nickname.CONTENT_ITEM_TYPE) ? Nickname.TYPE_DEFAULT : 0;
        Field f = part(null, i, m, 1, type); show(f, tr(m.equals(Event.CONTENT_ITEM_TYPE) ? R.string.birthday : m.equals(Website.CONTENT_ITEM_TYPE) ? R.string.website : m.equals(Nickname.CONTENT_ITEM_TYPE) ? R.string.nickname : R.string.note)); return f;
    }
    /** Company and job, which are stored together. */
    private Field company(Book.Item og) { Field c = part(null, og, Organization.CONTENT_ITEM_TYPE, 1, Organization.TYPE_WORK), j = part(c, og, Organization.CONTENT_ITEM_TYPE, 4, Organization.TYPE_WORK); show(c, tr(R.string.company)); show(j, tr(R.string.job)); return c; }
    /** How the name is said, which Japanese names are sorted by. */
    private Field spoken(Field name, Book.Item nm) { Field f = part(name, nm, StructuredName.CONTENT_ITEM_TYPE, 9, 0), g = part(name, nm, StructuredName.CONTENT_ITEM_TYPE, 7, 0); show(f, tr(R.string.last_spoken)); show(g, tr(R.string.first_spoken)); return f; }

    /** The kinds to choose from, empty where there is nothing to choose. */
    private static List<Integer> types(Field f) {
        switch (f.mime) {
            case Phone.CONTENT_ITEM_TYPE: return java.util.Arrays.asList(Phone.TYPE_MOBILE, Phone.TYPE_HOME, Phone.TYPE_WORK, Phone.TYPE_WORK_MOBILE, Phone.TYPE_MAIN, Phone.TYPE_FAX_HOME, Phone.TYPE_FAX_WORK, Phone.TYPE_OTHER);
            case Email.CONTENT_ITEM_TYPE: return java.util.Arrays.asList(Email.TYPE_HOME, Email.TYPE_WORK, Email.TYPE_MOBILE, Email.TYPE_OTHER);
            case StructuredPostal.CONTENT_ITEM_TYPE: return java.util.Arrays.asList(StructuredPostal.TYPE_HOME, StructuredPostal.TYPE_WORK, StructuredPostal.TYPE_OTHER);
            default: return java.util.Collections.emptyList();
        }
    }
    /** "Mobile", "Work" and so on. */
    private String kindName(Field f, int t) { CharSequence s = f.mime.equals(Phone.CONTENT_ITEM_TYPE) ? Phone.getTypeLabel(getResources(), t, f.label) : f.mime.equals(Email.CONTENT_ITEM_TYPE) ? Email.getTypeLabel(getResources(), t, f.label) : StructuredPostal.getTypeLabel(getResources(), t, f.label); return s.toString(); }
    /** Writes the kind above the field. */
    private void kindText(Field f) { f.kind.setText(tr(f.mime.equals(Phone.CONTENT_ITEM_TYPE) ? R.string.phone : f.mime.equals(Email.CONTENT_ITEM_TYPE) ? R.string.email : R.string.address) + " · " + kindName(f, f.type) + "  ▾"); }
    /** Lets the user pick the kind. */
    private void kind(Field f) {
        List<Integer> l = new ArrayList<>(types(f)); if (!l.contains(f.typeWas)) l.add(f.typeWas); String[] n = new String[l.size()]; for (int i = 0; i < n.length; i++) n[i] = kindName(f, l.get(i));
        new AlertDialog.Builder(this).setTitle(tr(R.string.kind)).setSingleChoiceItems(n, l.indexOf(f.type), (x, i) -> { f.type = l.get(i); kindText(f); x.dismiss(); f.text.requestFocus(); }).show();
    }
    /** Whether the form has such a field already. */
    private boolean has(String mime) { for (Field f : fields) if (f.mime.equals(mime)) return true; return false; }
    /** Whether the form has the spoken name already. */
    private boolean hasSpoken() { for (Field f : fields) if (f.column.equals("data9")) return true; return false; }
    /** The menu for adding a field: only what isn't there yet, or can be there twice. */
    private void more() {
        List<String> n = new ArrayList<>(); List<Runnable> r = new ArrayList<>();
        /** One row of that menu, and the field it makes. */
        class Add { void it(int s, java.util.function.Supplier<Field> f) { n.add(tr(s)); r.add(() -> { Field x = f.get(); x.text.requestFocus(); }); } } Add a = new Add();
        a.it(R.string.phone, () -> entry(null, Phone.CONTENT_ITEM_TYPE)); a.it(R.string.email, () -> entry(null, Email.CONTENT_ITEM_TYPE)); a.it(R.string.address, () -> entry(null, StructuredPostal.CONTENT_ITEM_TYPE));
        if (!has(Event.CONTENT_ITEM_TYPE)) a.it(R.string.birthday, () -> entry(null, Event.CONTENT_ITEM_TYPE)); if (!has(Organization.CONTENT_ITEM_TYPE)) a.it(R.string.company, () -> company(null)); a.it(R.string.website, () -> entry(null, Website.CONTENT_ITEM_TYPE));
        if (!has(Nickname.CONTENT_ITEM_TYPE)) a.it(R.string.nickname, () -> entry(null, Nickname.CONTENT_ITEM_TYPE)); if (!has(Note.CONTENT_ITEM_TYPE)) a.it(R.string.note, () -> entry(null, Note.CONTENT_ITEM_TYPE)); if (!hasSpoken()) a.it(R.string.spoken, () -> { Field x = fields.get(0); Book.Item none = null; Field s = spoken(x, none); for (Field f : fields) if (f.same == x) f.id = x.id; return s; });
        new AlertDialog.Builder(this).setTitle(tr(R.string.add_field)).setItems(n.toArray(new String[0]), (x, i) -> r.get(i).run()).show();
    }

    // ---- what another app sent along

    /** What another app wants filled in. */
    private void extras(Bundle e) {
        if (e == null) return;
        String n = str(e, Insert.NAME); if (!n.isEmpty() && fields.get(0).text.length() + fields.get(1).text.length() == 0) split(n);
        String[][] w = {{Insert.PHONE, Insert.PHONE_TYPE}, {Insert.SECONDARY_PHONE, Insert.SECONDARY_PHONE_TYPE}, {Insert.TERTIARY_PHONE, Insert.TERTIARY_PHONE_TYPE}}, m = {{Insert.EMAIL, Insert.EMAIL_TYPE}, {Insert.SECONDARY_EMAIL, Insert.SECONDARY_EMAIL_TYPE}, {Insert.TERTIARY_EMAIL, Insert.TERTIARY_EMAIL_TYPE}};
        for (String[] x : w) put(Phone.CONTENT_ITEM_TYPE, str(e, x[0]), num(e, x[1])); for (String[] x : m) put(Email.CONTENT_ITEM_TYPE, str(e, x[0]), num(e, x[1]));
        put(StructuredPostal.CONTENT_ITEM_TYPE, str(e, Insert.POSTAL), num(e, Insert.POSTAL_TYPE)); put(Note.CONTENT_ITEM_TYPE, str(e, Insert.NOTES), 0); org(str(e, Insert.COMPANY), str(e, Insert.JOB_TITLE));
        ArrayList<ContentValues> l = null; try { l = e.getParcelableArrayList(Insert.DATA); } catch (RuntimeException ignored) { } if (l == null) return;
        for (ContentValues v : l) {
            String t = v.getAsString(Data.MIMETYPE), s = v.getAsString("data1"); if (t == null) continue; Integer y = null; try { y = v.getAsInteger("data2"); } catch (RuntimeException ignored) { }
            if (t.equals(Organization.CONTENT_ITEM_TYPE)) org(s, v.getAsString("data4")); else if (t.equals(StructuredName.CONTENT_ITEM_TYPE)) { if (fields.get(0).text.length() + fields.get(1).text.length() == 0) { String g = v.getAsString("data2"), f = v.getAsString("data3"); if (g != null || f != null) { fields.get(0).text.setText(g); fields.get(1).text.setText(f); } else if (s != null) split(s); } }
            else if (t.equals(Phone.CONTENT_ITEM_TYPE) || t.equals(Email.CONTENT_ITEM_TYPE) || java.util.Arrays.asList(MORE).contains(t) && (!t.equals(Event.CONTENT_ITEM_TYPE) || y != null && y == Event.TYPE_BIRTHDAY)) put(t, t.equals(Event.CONTENT_ITEM_TYPE) && Say.date(s) != null ? Say.typed(this, Say.date(s)) : s, y == null ? 0 : y);
        }
    }
    /** A text from the other app, "" when there is none. */
    private static String str(Bundle e, String key) { CharSequence s = e.getCharSequence(key); return s == null ? "" : s.toString().trim(); }
    /** A number from the other app, 0 when there is none. */
    private static int num(Bundle e, String key) { Object o = e.get(key); return o instanceof Integer ? (Integer) o : 0; }
    /** Splits a name at the last space into first and last name. */
    private void split(String n) { int s = n.lastIndexOf(' '); fields.get(0).text.setText(s < 0 ? n : n.substring(0, s)); fields.get(1).text.setText(s < 0 ? "" : n.substring(s + 1)); }
    /** Fills in company and job where they are still empty. */
    private void org(String c, String j) { c = c == null ? "" : c; j = j == null ? "" : j; if (c.isEmpty() && j.isEmpty()) return; if (!has(Organization.CONTENT_ITEM_TYPE)) company(null); for (Field f : fields) if (f.mime.equals(Organization.CONTENT_ITEM_TYPE) && f.text.length() == 0) f.text.setText(f.column.equals("data1") ? c : j); }
    /** Fills in a number or address, unless it is there already. */
    private void put(String m, String s, int type) {
        if (s == null || s.isEmpty()) return; Field to = null;
        for (Field f : fields) if (f.mime.equals(m)) { String t = f.text.getText().toString(); if (m.equals(Phone.CONTENT_ITEM_TYPE) ? android.telephony.PhoneNumberUtils.compare(t, s) : t.equalsIgnoreCase(s)) return; if (to == null && t.isEmpty() && f.id < 0) to = f; }
        if (to == null) to = entry(null, m); to.text.setText(s); if (type > 0 && types(to).contains(type)) { to.type = type; kindText(to); }
    }

    // ---- the picture

    /** Take a picture, choose one or take it off. */
    private void picture() {
        List<String> n = new ArrayList<>(); n.add(tr(R.string.take_picture)); n.add(tr(R.string.choose_picture)); if (photoSet ? photo != null : hadPhoto) n.add(tr(R.string.no_picture));
        new AlertDialog.Builder(this).setTitle(tr(R.string.picture)).setItems(n.toArray(new String[0]), (x, i) -> {
            try {
                if (i == 0) startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Shot.URI).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION), CAMERA);
                else if (i == 1) startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), PICTURE);
                else { photo = null; photoSet = true; face.setImageBitmap(Book.face(k, null, "", dp(48))); }
            } catch (ActivityNotFoundException e) { toast(R.string.no_app); }
        }).show();
    }
    /** The picture came back: cut it square and small. */
    @Override protected void onActivityResult(int q, int r, Intent x) {
        super.onActivityResult(q, r, x); if (r != RESULT_OK) return; Uri u = q == CAMERA ? Shot.URI : x == null ? null : x.getData(); if (u == null) return;
        io.execute(() -> { try { Bitmap b = Book.square(this, u, 720); ui(() -> { photo = b; photoSet = true; if (face != null) face.setImageBitmap(Book.face(k, b, "", dp(48))); }); } catch (IOException | RuntimeException | OutOfMemoryError e) { ui(() -> toast(R.string.bad_picture)); } if (q == CAMERA) Shot.file(this).delete(); });
    }

    // ---- saving

    /** What is in a field, ready to be stored; null for a date that doesn't exist. */
    private String value(Field f) { String s = f.text.getText().toString().trim(); if (f.mime.equals(Event.CONTENT_ITEM_TYPE) && !s.isEmpty()) { int[] was = Say.date(f.was); if (was == null ? s.equals(f.was) : s.equals(Say.typed(this, was))) return f.was; return Say.stored(this, s); } return s; }
    /** Whether anything is different from before. */
    private boolean changed() { if (!ready) return false; if (photoSet) return true; for (Field f : fields) { String v = value(f); if (v == null || !v.equals(f.was) || f.type != f.typeWas && !v.isEmpty()) return true; } return false; }

    /** Stores only what changed, all at once or not at all. */
    private void save() {
        if (saving || !ready) return; boolean any = photoSet && photo != null;
        for (Field f : fields) { String v = value(f); if (v == null) { toast(R.string.bad_date); f.text.requestFocus(); return; } any |= !v.isEmpty(); }
        if (!changed() || !any && raw < 0) { if (raw < 0) toast(R.string.nothing_to_save); setResult(RESULT_CANCELED); finish(); return; }
        saving = true; ArrayList<ContentProviderOperation> ops = new ArrayList<>(); boolean fresh = raw < 0; if (fresh) ops.add(Book.raw(home));
        for (Field f : fields) {
            if (f.same != null) continue; ContentValues v = new ContentValues(); boolean full = false, diff = f.type != f.typeWas;
            for (Field g : fields) if (g == f || g.same == f) { String s = value(g); full |= !s.isEmpty(); if (!s.equals(g.was)) { diff = true; if (s.isEmpty()) v.putNull(g.column); else v.put(g.column, s); } else if (f.id < 0 && !s.isEmpty()) v.put(g.column, s); }
            if (!diff) continue;
            boolean name = f.mime.equals(StructuredName.CONTENT_ITEM_TYPE); Uri at = f.id < 0 ? null : ContentUris.withAppendedId(Data.CONTENT_URI, f.id);
            if (!full) { if (f.id >= 0) ops.add(ContentProviderOperation.newDelete(at).build()); continue; }
            if (!name && !f.mime.equals(Note.CONTENT_ITEM_TYPE)) { v.put("data2", f.type); if (f.type != 0) v.putNull("data3"); }
            // an address typed as one text: its old parts no longer fit
            if (f.mime.equals(StructuredPostal.CONTENT_ITEM_TYPE) && v.containsKey("data1")) for (int i = 4; i <= 10; i++) v.putNull("data" + i);
            if (at != null) { ops.add(ContentProviderOperation.newUpdate(at).withValues(v).build()); continue; }
            v.put(Data.MIMETYPE, f.mime); ContentProviderOperation.Builder b = ContentProviderOperation.newInsert(Data.CONTENT_URI).withValues(v); ops.add((fresh ? b.withValueBackReference(Data.RAW_CONTACT_ID, 0) : b.withValue(Data.RAW_CONTACT_ID, raw)).build());
        }
        io.execute(() -> {
            try {
                List<Long> others = fresh && contact >= 0 ? Book.raws(this, contact) : null; if (!ops.isEmpty()) { ContentProviderResult[] r = Book.run(this, ops); if (fresh) raw = ContentUris.parseId(r[0].uri); }
                if (others != null) Book.together(this, raw, others); if (photoSet) Book.photo(this, raw, photo); if (fresh) Book.home(this, home);
                long c = Book.contact(this, ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, raw)); Book.One o = c < 0 ? null : Book.one(this, c);
                ui(() -> {
                    toast(R.string.saved); if (o != null) setResult(RESULT_OK, new Intent().setData(o.uri()));
                    if (o != null && fresh && contact < 0 && getCallingActivity() == null) startActivity(new Intent(this, Person.class).setAction(Intent.ACTION_VIEW).setData(o.uri())); finish();
                });
            } catch (IOException | RuntimeException e) { android.util.Log.w("PonyContacts", "save", e); ui(() -> { saving = false; toast(R.string.not_saved); }); }
        });
    }

    /** The star key opens the menu, but inside a text field it belongs to the keyboard. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_STAR && !(getCurrentFocus() instanceof EditText)) { if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled() && ready) new AlertDialog.Builder(this).setTitle(title.getText()).setItems(new String[]{tr(R.string.save), tr(R.string.add_field), tr(R.string.discard)}, (x, i) -> { if (i == 0) save(); else if (i == 1) more(); else finish(); }).show(); return true; }
        return super.dispatchKeyEvent(e);
    }
    /** Back asks first when something was changed. */
    @Override public void onBackPressed() {
        if (saving) return; if (!changed()) { super.onBackPressed(); return; }
        new AlertDialog.Builder(this).setTitle(tr(R.string.save_q)).setItems(new String[]{tr(R.string.save), tr(R.string.discard), tr(R.string.keep_editing)}, (x, i) -> { if (i == 0) save(); else if (i == 1) finish(); }).show();
    }
}
