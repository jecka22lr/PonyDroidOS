// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import static org.ponydroidos.t.Tr.tr;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ContentProviderOperation;
import android.content.ContentProviderOperation.Builder;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.OperationApplicationException;
import android.content.SharedPreferences;
import android.content.SyncAdapterType;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.RemoteException;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Contacts;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;

import org.ponydroidos.look.PonyLook;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Android's own contacts storage: reading and changing it. Nothing here may run on the screen's thread. */
final class Book {
    /** Only functions, nothing to make. */
    private Book() { }
    /** One person, as the list needs them. */
    static final class One { long id; String key, name, head, pic, kana; boolean star, phone; Uri uri() { return Contacts.getLookupUri(id, key); } }

    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("contacts", 0); }
    /** Whether names start with the last name. */
    static boolean lastFirst(Context c) { return prefs(c).getBoolean("last_first", false); }

    /** Everybody, in the order of the phone's language. mime = only those with such a thing, words = only those found by them. */
    static List<One> list(Context c, String mime, String words) {
        boolean alt = lastFirst(c); String name = alt ? Contacts.DISPLAY_NAME_ALTERNATIVE : Contacts.DISPLAY_NAME_PRIMARY, head = alt ? "phonebook_label_alt" : "phonebook_label";
        Set<Long> only = null; ContentResolver r = c.getContentResolver();
        if (mime != null && !mime.equals(Phone.CONTENT_ITEM_TYPE)) { only = new HashSet<>(); try (Cursor q = r.query(Data.CONTENT_URI, new String[]{Data.CONTACT_ID}, Data.MIMETYPE + "=?", new String[]{mime}, null)) { while (q != null && q.moveToNext()) only.add(q.getLong(0)); } }
        Uri u = words == null || words.isEmpty() ? Contacts.CONTENT_URI : Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(words));
        List<One> l = new ArrayList<>();
        try (Cursor q = r.query(u, new String[]{Contacts._ID, Contacts.LOOKUP_KEY, name, head, Contacts.PHOTO_THUMBNAIL_URI, Contacts.STARRED, Contacts.HAS_PHONE_NUMBER, Contacts.PHONETIC_NAME}, Phone.CONTENT_ITEM_TYPE.equals(mime) ? Contacts.HAS_PHONE_NUMBER + "=1" : null, null, alt ? Contacts.SORT_KEY_ALTERNATIVE : Contacts.SORT_KEY_PRIMARY)) {
            while (q != null && q.moveToNext()) {
                if (only != null && !only.contains(q.getLong(0))) continue;
                One o = new One(); o.id = q.getLong(0); o.key = q.getString(1); o.name = q.getString(2); if (o.name == null || o.name.isEmpty()) o.name = tr(R.string.no_name); o.head = q.getString(3); if (o.head == null || o.head.isEmpty()) o.head = "#"; o.pic = q.getString(4); o.star = q.getInt(5) != 0; o.phone = q.getInt(6) != 0; o.kana = q.getString(7); l.add(o);
            }
        }
        return l;
    }
    /** Contact to its numbers, digits only, for typing a number. */
    static Map<Long, List<String>> numbers(Context c) {
        Map<Long, List<String>> m = new HashMap<>();
        try (Cursor q = c.getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.CONTACT_ID, Phone.NUMBER}, null, null, null)) { while (q != null && q.moveToNext()) if (q.getString(1) != null) m.computeIfAbsent(q.getLong(0), x -> new ArrayList<>()).add(T9.digits(q.getString(1))); }
        return m;
    }

    /** One entry of a contact: a number, an address, a note. */
    static final class Item {
        long id, raw; String mime, account; final String[] d = new String[16]; boolean main;
        /** What it says: the number, the address, the note. */
        String text() { return d[1] == null ? "" : d[1]; }
        /** Which kind of it: mobile, home, work. */
        int type() { try { return d[2] == null ? 0 : Integer.parseInt(d[2]); } catch (NumberFormatException e) { return 0; } }
        /** Its address in Android's contacts. */
        Uri uri() { return ContentUris.withAppendedId(Data.CONTENT_URI, id); }
    }
    private static final String[] DATA; static { DATA = new String[21]; DATA[0] = Data._ID; DATA[1] = Data.RAW_CONTACT_ID; DATA[2] = Data.MIMETYPE; DATA[3] = RawContacts.ACCOUNT_TYPE; DATA[4] = Data.IS_SUPER_PRIMARY; for (int i = 1; i < 15; i++) DATA[4 + i] = "data" + i; DATA[19] = Data.IS_PRIMARY; DATA[20] = Data.CONTACT_ID; }
    /** All entries that belong to a contact (or part of one). */
    static List<Item> items(Context c, String where, long id) {
        List<Item> l = new ArrayList<>();
        try (Cursor q = c.getContentResolver().query(Data.CONTENT_URI, DATA, where + "=?", new String[]{String.valueOf(id)}, Data.IS_SUPER_PRIMARY + " DESC," + Data._ID)) {
            while (q != null && q.moveToNext()) { Item i = new Item(); i.id = q.getLong(0); i.raw = q.getLong(1); i.mime = q.getString(2); i.account = q.getString(3); i.main = q.getInt(4) != 0; boolean pic = ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE.equals(i.mime); for (int n = 1; n < 15; n++) if (!pic && q.getType(4 + n) != Cursor.FIELD_TYPE_BLOB) i.d[n] = q.getString(4 + n); l.add(i); }
        }
        return l;
    }
    /** All entries of one kind. The same number stored twice shows once. */
    static List<Item> items(Context c, long contact, String mime) { List<Item> l = new ArrayList<>(); for (Item i : items(c, Data.CONTACT_ID, contact)) if (mime.equals(i.mime)) { boolean twice = false; for (Item o : l) twice |= mime.equals(Phone.CONTENT_ITEM_TYPE) ? android.telephony.PhoneNumberUtils.compare(o.text(), i.text()) : o.text().equalsIgnoreCase(i.text()); if (!twice) l.add(i); } return l; }

    /** The contact behind any kind of contact address, -1 if it is gone. */
    static long contact(Context c, Uri u) {
        ContentResolver r = c.getContentResolver(); String t = r.getType(u);
        if (RawContacts.CONTENT_ITEM_TYPE.equals(t)) try (Cursor q = r.query(u, new String[]{RawContacts.CONTACT_ID}, null, null, null)) { return q != null && q.moveToFirst() ? q.getLong(0) : -1; }
        if (u.getPath() != null && u.getPath().startsWith("/data")) try (Cursor q = r.query(u, new String[]{Data.CONTACT_ID}, null, null, null)) { return q != null && q.moveToFirst() ? q.getLong(0) : -1; }
        try (Cursor q = r.query(u, new String[]{Contacts._ID}, null, null, null)) { return q != null && q.moveToFirst() ? q.getLong(0) : -1; }
    }
    /** Looks up one person. */
    static One one(Context c, long id) {
        try (Cursor q = c.getContentResolver().query(ContentUris.withAppendedId(Contacts.CONTENT_URI, id), new String[]{Contacts.LOOKUP_KEY, lastFirst(c) ? Contacts.DISPLAY_NAME_ALTERNATIVE : Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_URI, Contacts.STARRED, Contacts.HAS_PHONE_NUMBER}, null, null, null)) {
            if (q == null || !q.moveToFirst()) return null;
            One o = new One(); o.id = id; o.key = q.getString(0); o.name = q.getString(1); if (o.name == null || o.name.isEmpty()) o.name = tr(R.string.no_name); o.pic = q.getString(2); o.star = q.getInt(3) != 0; o.phone = q.getInt(4) != 0; return o;
        }
    }

    // ---- where contacts are kept

    /** The accounts contacts can be written to. The phone itself comes on top of these. */
    static List<Account> accounts(Context c) {
        List<Account> l = new ArrayList<>(); AccountManager m = AccountManager.get(c);
        for (SyncAdapterType t : ContentResolver.getSyncAdapterTypes()) if (t.authority.equals(ContactsContract.AUTHORITY) && t.supportsUploading() && t.isUserVisible()) for (Account a : m.getAccountsByType(t.accountType)) l.add(a);
        return l;
    }
    /** Where the last new contact went, null = the phone. */
    static Account home(Context c) { String s = prefs(c).getString("home", ""); for (Account a : accounts(c)) if ((a.type + "/" + a.name).equals(s)) return a; return null; }
    /** Where new contacts are stored; null is the phone itself. */
    static void home(Context c, Account a) { prefs(c).edit().putString("home", a == null ? "" : a.type + "/" + a.name).apply(); }
    /** The parts of a contact we may change, the oldest first. */
    static List<Long> mine(Context c, long contact) {
        Set<String> ok = new HashSet<>(); for (SyncAdapterType t : ContentResolver.getSyncAdapterTypes()) if (t.authority.equals(ContactsContract.AUTHORITY) && t.supportsUploading()) ok.add(t.accountType);
        List<Long> l = new ArrayList<>();
        try (Cursor q = c.getContentResolver().query(RawContacts.CONTENT_URI, new String[]{RawContacts._ID, RawContacts.ACCOUNT_TYPE}, RawContacts.CONTACT_ID + "=? AND " + RawContacts.DELETED + "=0", new String[]{String.valueOf(contact)}, RawContacts._ID)) { while (q != null && q.moveToNext()) if (q.getString(1) == null || ok.contains(q.getString(1))) l.add(q.getLong(0)); }
        return l;
    }
    /** A contact can be put together from several stored parts. These are the parts. */
    static List<Long> raws(Context c, long contact) { List<Long> l = new ArrayList<>(); try (Cursor q = c.getContentResolver().query(RawContacts.CONTENT_URI, new String[]{RawContacts._ID}, RawContacts.CONTACT_ID + "=? AND " + RawContacts.DELETED + "=0", new String[]{String.valueOf(contact)}, null)) { while (q != null && q.moveToNext()) l.add(q.getLong(0)); } return l; }

    // ---- changing

    static android.content.ContentProviderResult[] run(Context c, ArrayList<ContentProviderOperation> ops) throws IOException { try { return c.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops); } catch (RemoteException | OperationApplicationException | RuntimeException e) { throw new IOException(e); } }
    /** Changes one thing about a contact. */
    static void set(Context c, long contact, String column, Object value) { ContentValues v = new ContentValues(); if (value == null) v.putNull(column); else v.put(column, String.valueOf(value)); c.getContentResolver().update(ContentUris.withAppendedId(Contacts.CONTENT_URI, contact), v, null, null); }
    /** Makes a number the usual one. */
    static void main(Context c, long data) { ContentValues v = new ContentValues(); v.put(Data.IS_PRIMARY, 1); v.put(Data.IS_SUPER_PRIMARY, 1); c.getContentResolver().update(ContentUris.withAppendedId(Data.CONTENT_URI, data), v, null, null); }
    /** The vibration of a contact, in a row of its own so it goes along with joining and lookups. The type is known to Telecom's Ringer too. */
    static final String BUZZ = "vnd.android.cursor.item/vnd.org.ponydroidos.vibration";
    /** The vibration for this person's calls, "" for the normal one. */
    static String buzz(Context c, long contact) { for (Item i : items(c, Data.CONTACT_ID, contact)) if (BUZZ.equals(i.mime) && i.d[1] != null) return i.d[1]; return ""; }
    /** Stores that vibration, instead of an older one. */
    static void buzz(Context c, long contact, String pattern) throws IOException {
        ArrayList<ContentProviderOperation> o = new ArrayList<>(); for (Item i : items(c, Data.CONTACT_ID, contact)) if (BUZZ.equals(i.mime)) o.add(ContentProviderOperation.newDelete(ContentUris.withAppendedId(Data.CONTENT_URI, i.id)).build());
        if (pattern != null && !pattern.isEmpty()) { List<Long> l = mine(c, contact); if (l.isEmpty()) l = raws(c, contact); if (l.isEmpty()) throw new IOException("nowhere to keep it"); o.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValue(Data.RAW_CONTACT_ID, l.get(0)).withValue(Data.MIMETYPE, BUZZ).withValue(Data.DATA1, pattern).build()); }
        if (!o.isEmpty()) run(c, o);
    }
    /** Deletes a contact. */
    static void delete(Context c, Uri contact) { c.getContentResolver().delete(contact, null, null); }
    /** The start of a new contact. */
    static ContentProviderOperation raw(Account a) { return ContentProviderOperation.newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.ACCOUNT_TYPE, a == null ? null : a.type).withValue(RawContacts.ACCOUNT_NAME, a == null ? null : a.name).build(); }
    /** Says that two parts belong together, or don't. */
    private static ContentProviderOperation rule(int type, long a, long b) { return ContentProviderOperation.newUpdate(ContactsContract.AggregationExceptions.CONTENT_URI).withValue("type", type).withValue("raw_contact_id1", a).withValue("raw_contact_id2", b).build(); }
    /** Two contacts become one, or one becomes as many as it was made of. */
    static void join(Context c, long a, long b) throws IOException { ArrayList<ContentProviderOperation> o = new ArrayList<>(); for (long x : raws(c, a)) for (long y : raws(c, b)) o.add(rule(ContactsContract.AggregationExceptions.TYPE_KEEP_TOGETHER, x, y)); run(c, o); }
    static void together(Context c, long raw, List<Long> with) throws IOException { ArrayList<ContentProviderOperation> o = new ArrayList<>(); for (long y : with) o.add(rule(ContactsContract.AggregationExceptions.TYPE_KEEP_TOGETHER, raw, y)); if (!o.isEmpty()) run(c, o); }
    static void split(Context c, long contact) throws IOException { ArrayList<ContentProviderOperation> o = new ArrayList<>(); List<Long> l = raws(c, contact); for (int i = 0; i < l.size(); i++) for (int j = i + 1; j < l.size(); j++) o.add(rule(ContactsContract.AggregationExceptions.TYPE_KEEP_SEPARATE, l.get(i), l.get(j))); run(c, o); }

    // ---- pictures

    /** The middle square of a picture, for a contact. */
    static Bitmap square(Context c, Uri u, int max) throws IOException {
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (x, info, s) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight(), m = Math.min(w, h); x.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            if (m > max) { w = Math.max(max, Math.round(w * (float) max / m)); h = Math.max(max, Math.round(h * (float) max / m)); x.setTargetSize(w, h); m = max; }
            x.setCrop(new Rect((w - m) / 2, (h - m) / 2, (w - m) / 2 + m, (h - m) / 2 + m));
        });
        return b;
    }
    /** Stores the picture, or takes it off. */
    static void photo(Context c, long raw, Bitmap b) throws IOException {
        if (b == null) { c.getContentResolver().delete(Data.CONTENT_URI, Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=?", new String[]{String.valueOf(raw), ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE}); return; }
        Uri u = Uri.withAppendedPath(ContentUris.withAppendedId(RawContacts.CONTENT_URI, raw), RawContacts.DisplayPhoto.CONTENT_DIRECTORY);
        try (android.content.res.AssetFileDescriptor f = c.getContentResolver().openAssetFileDescriptor(u, "rw"); OutputStream o = f == null ? null : f.createOutputStream()) { if (o == null) throw new IOException("no photo file"); b.compress(Bitmap.CompressFormat.JPEG, 92, o); }
    }
    /** The contact's picture or first letter in the shape of the theme. */
    static Bitmap face(PonyLook k, Bitmap pic, String name, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); p.setColor(k.accent); float r = size * (k.round > .34f ? .5f : k.round * .5f);
        c.drawRoundRect(0, 0, size, size, r, r, p);
        if (pic != null) { p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)); c.drawBitmap(pic, null, new Rect(0, 0, size, size), p); return b; }
        String s = ""; for (int i = 0; i < name.length(); i += Character.charCount(name.codePointAt(i))) if (Character.isLetter(name.codePointAt(i))) { s = new String(Character.toChars(Character.toUpperCase(name.codePointAt(i)))); break; }
        p.setColor(PonyLook.on(k.accent)); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(size * .55f); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if (s.isEmpty()) { c.drawCircle(size / 2f, size * .38f, size * .17f, p); c.drawRoundRect(size * .22f, size * .62f, size * .78f, size * 1.1f, size * .25f, size * .25f, p); } else c.drawText(s, size / 2f, size / 2f - (p.ascent() + p.descent()) / 2, p);
        return b;
    }
    /** A picture no bigger than needed. */
    static Bitmap pic(Context c, String uri, int size) {
        if (uri == null) return null;
        try (InputStream i = c.getContentResolver().openInputStream(Uri.parse(uri))) {
            Bitmap b = android.graphics.BitmapFactory.decodeStream(i); if (b == null) return null; int m = Math.min(b.getWidth(), b.getHeight());
            Bitmap s = Bitmap.createBitmap(b, (b.getWidth() - m) / 2, (b.getHeight() - m) / 2, m, m); return m > size * 2 ? Bitmap.createScaledBitmap(s, size, size, true) : s;
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }
}
