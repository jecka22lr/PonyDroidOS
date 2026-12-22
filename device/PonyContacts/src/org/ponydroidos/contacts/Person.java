// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import static org.ponydroidos.t.Tr.tr;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.*;
import android.provider.ContactsContract.Contacts;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One contact: OK does the obvious thing with a line, # sends a message to a number. */
public class Person extends Page {
    private static final int JOIN = 1, RING = 2, BUZZ = 3;
    private Uri uri; private long id = -1; private Book.One one; private boolean voicemail; private String ring; private int parts;
    private Bitmap face; private String under; private List<Book.Item> items = new ArrayList<>(); private final Rows rows = new Rows();
    private final Runnable again = this::load;
    private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean self) { main.removeCallbacks(again); main.postDelayed(again, 300); } };

    /** Shows one person, or somebody who isn't stored yet. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); uri = getIntent().getData(); keys();
        if (uri == null || checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != 0) { toast(tr(uri == null ? R.string.gone : R.string.needs_permission)); finish(); return; }
        String s = uri.getScheme(); if ("tel".equals(s) || "mailto".equals(s)) known(s.equals("tel"), uri.getSchemeSpecificPart()); else load();
        getContentResolver().registerContentObserver(ContactsContract.AUTHORITY_URI, true, watch);
    }
    /** Stops watching for changes. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(watch); main.removeCallbacks(again); super.onDestroy(); }

    /** From a call or a message: show whose number it is, or offer to save it. */
    private void known(boolean tel, String s) {
        bg(() -> {
            long c = -1; Uri u = Uri.withAppendedPath(tel ? ContactsContract.PhoneLookup.CONTENT_FILTER_URI : Email.CONTENT_LOOKUP_URI, Uri.encode(s));
            try (android.database.Cursor q = getContentResolver().query(u, new String[]{tel ? ContactsContract.PhoneLookup.CONTACT_ID : Email.CONTACT_ID}, null, null, null)) { if (q != null && q.moveToFirst()) c = q.getLong(0); } catch (RuntimeException ignored) { }
            Book.One o = c < 0 ? null : Book.one(this, c);
            ui(() -> { if (o != null) { uri = o.uri(); load(); return; } String x = tel ? ContactsContract.Intents.Insert.PHONE : ContactsContract.Intents.Insert.EMAIL; Bundle e = getIntent().getExtras(); Intent i = new Intent(Intent.ACTION_INSERT_OR_EDIT).setClass(this, Pick.class); if (e != null) i.putExtras(e); go(i.putExtra(x, s)); finish(); });
        });
    }

    /** Reads everything about them away from the screen. */
    private void load() {
        bg(() -> {
            if (uri == null || "tel".equals(uri.getScheme()) || "mailto".equals(uri.getScheme())) return;
            long c; Book.One o; List<Book.Item> l = new ArrayList<>(); String u = null; int n = 0; boolean vm = false; String rt = null;
            try {
                c = Book.contact(this, uri); o = c < 0 ? null : Book.one(this, c);
                if (o != null) {
                    n = Book.raws(this, c).size();
                    try (android.database.Cursor q = getContentResolver().query(android.content.ContentUris.withAppendedId(Contacts.CONTENT_URI, c), new String[]{Contacts.SEND_TO_VOICEMAIL, Contacts.CUSTOM_RINGTONE}, null, null, null)) { if (q != null && q.moveToFirst()) { vm = q.getInt(0) != 0; rt = q.getString(1); } }
                    String[] order = {Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE, Event.CONTENT_ITEM_TYPE, Website.CONTENT_ITEM_TYPE, Im.CONTENT_ITEM_TYPE, SipAddress.CONTENT_ITEM_TYPE, Relation.CONTENT_ITEM_TYPE, Nickname.CONTENT_ITEM_TYPE, Note.CONTENT_ITEM_TYPE};
                    List<Book.Item> all = Book.items(this, ContactsContract.Data.CONTACT_ID, c);
                    for (String m : order) for (Book.Item i : all) if (m.equals(i.mime) && !i.text().trim().isEmpty() && !twice(l, i)) l.add(i);
                    // what other apps hang on a contact: "Message +31 6 ..."
                    for (Book.Item i : all) if (i.mime != null && i.mime.startsWith("vnd.android.cursor.item/vnd.") && i.d[3] != null && !i.d[3].isEmpty()) l.add(i);
                    for (Book.Item i : all) if (Organization.CONTENT_ITEM_TYPE.equals(i.mime) && u == null) { String a = i.d[4], b = i.d[1]; u = TextUtils.isEmpty(a) ? b : TextUtils.isEmpty(b) ? a : a + ", " + b; }
                }
            } catch (RuntimeException e) { android.util.Log.w("PonyContacts", "load", e); return; }
            Bitmap f = o == null ? null : Book.face(k, Book.pic(this, o.pic, dp(64)), o.name, dp(64)); String us = u, r = rt; int ps = n; boolean v = vm;
            ui(() -> {
                if (o == null) { toast(tr(R.string.gone)); finish(); return; }
                boolean first = one == null; id = c; one = o; uri = o.uri(); face = f; under = us; parts = ps; ring = r; voicemail = v; items = l; title.setText(o.name); rows.notifyDataSetChanged(); if (first) { lv.setSelection(l.isEmpty() ? 0 : 1); lv.requestFocus(); } keys(); ui(this::keys);
            });
        });
    }
    /** Whether an entry is already in the list. */
    private static boolean twice(List<Book.Item> l, Book.Item i) { for (Book.Item o : l) if (o.mime.equals(i.mime) && (i.mime.equals(Phone.CONTENT_ITEM_TYPE) ? PhoneNumberUtils.compare(o.text(), i.text()) : o.text().equalsIgnoreCase(i.text()))) return true; return false; }

    /** Turns the entries into rows, with the name and picture on top. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return one == null ? 0 : Math.max(2, items.size() + 1); }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return i == 0 ? 0 : 1; }
        /** The top row can't be picked. */
        @Override public boolean areAllItemsEnabled() { return false; }
        /** The top row can't be picked. */
        @Override public boolean isEnabled(int i) { return i > 0; }
        /** Fills a row. */
        @Override public View getView(int i, View v, ViewGroup g) {
            if (i == 0) {
                LinearLayout l = new LinearLayout(Person.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(12), dp(10), dp(12), dp(8)); ImageView p = new ImageView(Person.this); p.setImageBitmap(face); l.addView(p, new LinearLayout.LayoutParams(dp(64), dp(64)));
                LinearLayout t = new LinearLayout(Person.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(12), 0, 0, 0); t.addView(line((one.star ? "★ " : "") + one.name, 20, k.text, 2)); if (under != null) t.addView(line(under, 14, k.dim, 2)); if (voicemail) t.addView(line(tr(R.string.to_voicemail), 14, k.dim, 1));
                l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); return l;
            }
            LinearLayout l = (LinearLayout) v; TextView[] t;
            if (l == null) { l = new LinearLayout(Person.this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(14), dp(6), dp(14), dp(6)); l.setMinimumHeight(dp(50)); t = new TextView[]{line("", 18, k.text, 6), line("", 13, k.dim, 1)}; l.addView(t[0]); l.addView(t[1]); l.setTag(t); } else t = (TextView[]) l.getTag();
            if (items.isEmpty()) { t[0].setText(tr(R.string.add_number)); t[1].setVisibility(View.GONE); return l; }
            Book.Item x = items.get(i - 1); boolean other = x.mime.startsWith("vnd.android.cursor.item/vnd."); String kind = other ? x.d[2] : Say.kind(Person.this, x); boolean usual = false; if (x.main) for (Book.Item y : items) usual |= y != x && y.mime.equals(x.mime);
            t[0].setText(other ? x.d[3] : x.mime.equals(Event.CONTENT_ITEM_TYPE) ? Say.shown(x.text()) : x.text()); t[1].setVisibility(TextUtils.isEmpty(kind) ? View.GONE : View.VISIBLE); t[1].setText(usual ? tr(R.string.usual, kind) : kind); return l;
        }
    }
    /** A line of text. */
    private TextView line(String s, int size, int color, int max) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setMaxLines(max); t.setEllipsize(TextUtils.TruncateAt.END); return t; }

    // ---- keys

    /** The highlighted entry, or null. */
    private Book.Item item() { int i = lv.getSelectedItemPosition() - 1; return i >= 0 && i < items.size() ? items.get(i) : null; }
    /** Whether that is a phone number. */
    private boolean phone() { Book.Item i = item(); return i != null && i.mime.equals(Phone.CONTENT_ITEM_TYPE); }
    /** Says at the bottom what the keys do for this entry. */
    @Override void keys() {
        Book.Item i = item(); String w = null;
        if (i != null) switch (i.mime) {
            case Phone.CONTENT_ITEM_TYPE: case SipAddress.CONTENT_ITEM_TYPE: w = tr(R.string.call); break;
            case Email.CONTENT_ITEM_TYPE: w = tr(R.string.write); break;
            case StructuredPostal.CONTENT_ITEM_TYPE: w = tr(R.string.map); break;
            case Website.CONTENT_ITEM_TYPE: w = tr(R.string.open); break;
            default: w = tr(i.mime.startsWith("vnd.android.cursor.item/vnd.") ? R.string.open : R.string.copy);
        } else if (one != null && items.isEmpty()) w = tr(R.string.edit);
        bar.set("✱", tr(R.string.menu), w == null ? null : "OK", w, one == null ? null : "#", tr(phone() ? R.string.message : R.string.edit));
    }
    /** Hash: a message to this number, else change the contact. */
    @Override void hash() { Book.Item i = item(); if (one == null) return; if (phone()) text(i.text()); else edit(); }
    /** The green key calls this number, else the usual one. */
    @Override void green() { Book.Item i = item(); if (one == null) return; if (phone()) call(i.text()); else number(one, false, x -> call(x.text())); }
    /** OK does what fits: call, write, show on a map, open. */
    @Override void open(int at) {
        Book.Item i = at > 0 && at <= items.size() ? items.get(at - 1) : null; if (i == null) { edit(); return; }
        switch (i.mime) {
            case Phone.CONTENT_ITEM_TYPE: call(i.text()); break;
            case SipAddress.CONTENT_ITEM_TYPE: go(new Intent(Intent.ACTION_CALL, Uri.fromParts("sip", i.text(), null))); break;
            case Email.CONTENT_ITEM_TYPE: go(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", i.text(), null))); break;
            case StructuredPostal.CONTENT_ITEM_TYPE: go(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(i.text())))); break;
            case Website.CONTENT_ITEM_TYPE: go(new Intent(Intent.ACTION_VIEW, Uri.parse(i.text().contains("://") ? i.text() : "https://" + i.text()))); break;
            default: if (i.mime.startsWith("vnd.android.cursor.item/vnd.")) go(new Intent(Intent.ACTION_VIEW).setDataAndType(i.uri(), i.mime)); else copy(i);
        }
    }
    /** Copies the entry. */
    private void copy(Book.Item i) { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(null, i.mime.equals(Event.CONTENT_ITEM_TYPE) ? Say.shown(i.text()) : i.text())); toast(tr(R.string.copied)); }
    /** Opens the form. */
    private void edit() { go(new Intent(this, Edit.class).setAction(Intent.ACTION_EDIT).setData(uri)); }

    /** The star menu. */
    @Override void menu() {
        if (one == null) return; Book.Item i = item(); Menu m = new Menu();
        if (phone()) {
            m.add(R.string.message, () -> text(i.text())).add(R.string.change_first, () -> go(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", i.text(), null)))); int n = 0; for (Book.Item x : items) if (x.mime.equals(i.mime)) n++;
            if (n > 1 && !i.main) m.add(R.string.make_usual, () -> change(() -> Book.main(this, i.id), null));
        }
        if (i != null && i.mime.startsWith("vnd.android.cursor.item/") && !i.mime.startsWith("vnd.android.cursor.item/vnd.")) m.add(R.string.copy, () -> copy(i));
        m.add(R.string.edit, this::edit).add(one.star ? R.string.unstar : R.string.star, () -> change(() -> Book.set(this, id, Contacts.STARRED, one.star ? 0 : 1), null)).add(R.string.share, () -> share(Collections.singletonList(one.key), one.name)).add(R.string.ringtone, this::ring).add(R.string.vibration, this::buzz)
         .add(voicemail ? R.string.let_ring : R.string.never_ring, () -> change(() -> Book.set(this, id, Contacts.SEND_TO_VOICEMAIL, voicemail ? 0 : 1), null)).add(R.string.to_home, this::home).add(R.string.join, () -> startActivityForResult(new Intent(this, Pick.class).setAction("org.ponydroidos.contacts.JOIN").putExtra("not", id), JOIN));
        if (parts > 1) m.add(R.string.split, () -> sure(one.name, tr(R.string.split_text, parts), R.string.split, () -> change(() -> Book.split(this, id), this::finish)));
        m.add(R.string.delete, () -> sure(tr(R.string.delete_q, one.name), tr(R.string.delete_text), R.string.delete, () -> change(() -> Book.delete(this, uri), this::finish))).show(one.name);
    }
    /** Puts them on the home screen: the page, or a call or message at one press. */
    private void home() {
        Menu m = new Menu().add(R.string.home_contact, () -> People.shortcut(this, one, null, false, false));
        if (one.phone) m.add(R.string.home_call, () -> number(one, true, x -> People.shortcut(this, one, x.text(), false, false))).add(R.string.home_message, () -> number(one, true, x -> People.shortcut(this, one, x.text(), true, false)));
        m.show(tr(R.string.to_home));
    }
    /** Picks their ringtone. */
    private void ring() {
        Uri d = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        try { startActivityForResult(new Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true).putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, d).putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ring == null ? d : ring.isEmpty() ? null : Uri.parse(ring)), RING); } catch (android.content.ActivityNotFoundException e) { toast(tr(R.string.no_app)); }
    }
    /** The pattern is picked in our Vibration page and kept with the contact; Telecom reads it when this person calls. */
    private void buzz() {
        bg(() -> { String s = Book.buzz(this, id); ui(() -> { try { startActivityForResult(new Intent("org.ponydroidos.vibration.PICK").setPackage("org.ponydroidos.vibration").putExtra("title", one.name).putExtra("pattern", s), BUZZ); } catch (android.content.ActivityNotFoundException e) { toast(tr(R.string.no_app)); } }); });
    }
    /** What was picked: a ringtone, or another contact to join with. */
    @Override protected void onActivityResult(int q, int r, Intent x) {
        super.onActivityResult(q, r, x); if (r != RESULT_OK || x == null || id < 0) return;
        if (q == JOIN) { long o = x.getLongExtra("id", -1); if (o >= 0) change(() -> Book.join(this, id, o), () -> { toast(tr(R.string.joined)); load(); }); }
        if (q == BUZZ) { String b = x.getStringExtra("pattern"); change(() -> Book.buzz(this, id, b), null); }
        if (q == RING) { Uri u = x.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI); change(() -> Book.set(this, id, Contacts.CUSTOM_RINGTONE, u == null ? "" : RingtoneManager.isDefault(u) ? null : u.toString()), null); }
    }
}
