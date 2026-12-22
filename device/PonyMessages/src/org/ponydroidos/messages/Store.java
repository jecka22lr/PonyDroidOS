// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.Telephony;
import android.provider.Telephony.Mms;
import android.provider.Telephony.Sms;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;

import com.google.android.mms.pdu.PduHeaders;
import com.google.android.mms.pdu.PduPersister;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Android's own message storage. No copy of our own is kept, so nothing can get out of step. Not for the screen's thread. */
final class Store {
    /** Only functions, nothing to make. */
    private Store() { }
    static final Uri ALL = Uri.parse("content://mms-sms/"), THREADS = Uri.parse("content://mms-sms/conversations?simple=true"), CANON = Uri.parse("content://mms-sms/canonical-addresses"), PART = Uri.parse("content://mms/part");
    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("messages", 0); }

    // ---- people

    /** Somebody a message is from or to. */
    static final class Who { String number, name, pic; long id = -1; String key; String shown() { return name != null ? name : PhoneNumberUtils.isGlobalPhoneNumber(number) ? android.text.BidiFormatter.getInstance().unicodeWrap(nice(number), android.text.TextDirectionHeuristics.LTR) : number; } }
    /** A number with its spaces in the right places. */
    private static String nice(String n) { String f = PhoneNumberUtils.formatNumber(n, java.util.Locale.getDefault().getCountry()); return f == null ? n : f; }
    private static final Map<String, Who> known = new HashMap<>();
    /** The contacts changed: look the names up again. */
    static void forgetNames() { synchronized (known) { known.clear(); } }
    /** Looks up whose number it is, once per number. */
    static Who who(Context c, String number) {
        String n = number == null ? "" : number; synchronized (known) { Who w = known.get(n); if (w != null) return w; }
        Who w = new Who(); w.number = n; boolean mail = n.contains("@");
        if (n.isEmpty() || n.equals("Unknown sender")) w.name = tr(R.string.unknown);
        else try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(mail ? ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI : ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n)), mail ? new String[]{"contact_id", "display_name", "photo_thumb_uri", "lookup"} : new String[]{"contact_id", "display_name", "photo_thumb_uri", "lookup"}, null, null, null)) {
            if (q != null && q.moveToFirst()) { w.id = q.getLong(0); w.name = q.getString(1); w.pic = q.getString(2); w.key = q.getString(3); }
        } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "who", e); }
        synchronized (known) { known.put(n, w); } return w;
    }

    // ---- conversations

    /** One conversation in the list. */
    static final class Chat {
        long id, date; int count; String snippet, draft; boolean unread, failed, picture; List<Who> who = new ArrayList<>();
        /** The names of everybody in it. */
        String title() { List<String> l = new ArrayList<>(); for (Who w : who) l.add(w.shown()); return l.isEmpty() ? tr(R.string.unknown) : TextUtils.join(", ", l); }
    }
    /** All conversations, newest first. */
    static List<Chat> chats(Context c) {
        Map<Long, String> canon = new HashMap<>(); ContentResolver r = c.getContentResolver(); SharedPreferences p = prefs(c); Set<Long> seen = new HashSet<>();
        try (Cursor q = r.query(CANON, new String[]{"_id", "address"}, null, null, null)) { while (q != null && q.moveToNext()) canon.put(q.getLong(0), q.getString(1)); }
        List<Chat> l = new ArrayList<>();
        try (Cursor q = r.query(THREADS, new String[]{"_id", "date", "message_count", "recipient_ids", "snippet", "snippet_cs", "read", "error", "has_attachment"}, null, null, "date DESC")) {
            while (q != null && q.moveToNext()) {
                Chat x = new Chat(); x.id = q.getLong(0); x.date = q.getLong(1); x.count = q.getInt(2); x.draft = p.getString("draft_" + x.id, null); seen.add(x.id); if (x.count == 0 && x.draft == null) continue;
                for (String i : (q.getString(3) == null ? "" : q.getString(3)).split(" ")) if (!i.isEmpty()) x.who.add(who(c, canon.get(Long.parseLong(i))));
                x.snippet = q.getString(4); int cs = q.getInt(5); if (cs != 0 && x.snippet != null) x.snippet = utf(x.snippet, cs); x.unread = q.getInt(6) == 0; x.failed = q.getInt(7) != 0; x.picture = q.getInt(8) != 0; l.add(x);
            }
        }
        return l;
    }
    /** The picture message tables keep text in the bytes it came in. */
    static String utf(String s, int charset) { return s == null ? null : new com.google.android.mms.pdu.EncodedStringValue(charset == 0 ? 106 : charset, PduPersister.getBytes(s)).getString(); }
    /** The numbers in a conversation. */
    static List<String> numbers(Context c, long thread) {
        List<String> l = new ArrayList<>();
        try (Cursor q = c.getContentResolver().query(THREADS, new String[]{"recipient_ids"}, "_id=" + thread, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) for (String i : q.getString(0).split(" ")) if (!i.isEmpty()) try (Cursor a = c.getContentResolver().query(ContentUris.withAppendedId(Uri.parse("content://mms-sms/canonical-address"), Long.parseLong(i)), null, null, null, null)) { if (a != null && a.moveToFirst()) l.add(a.getString(0)); }
        }
        return l;
    }
    /** The conversation with these numbers; Android makes one when there is none. */
    static long thread(Context c, List<String> numbers) { return Telephony.Threads.getOrCreateThreadId(c, new HashSet<>(numbers)); }

    // ---- messages

    /** A picture or other file in a message. */
    static final class Bit { long id; String type, name; Uri uri() { return ContentUris.withAppendedId(PART, id); } boolean image() { return type.startsWith("image/"); } }
    /** One message, SMS or MMS. */
    static final class Msg {
        long id, date, sent; boolean mms, mine, waiting, unread; int box, status = -1, error, size; String text, from, where, subject; List<Bit> bits = new ArrayList<>();
        /** Its address in Android's messages. */
        Uri uri() { return ContentUris.withAppendedId(mms ? Mms.CONTENT_URI : Sms.CONTENT_URI, id); }
        /** Whether sending went wrong. */
        boolean failed() { return box == Sms.MESSAGE_TYPE_FAILED; } boolean sending() { return box == Sms.MESSAGE_TYPE_OUTBOX || box == Sms.MESSAGE_TYPE_QUEUED; }
    }
    /** The newest messages, oldest of them first. */
    static List<Msg> messages(Context c, long thread, int limit) {
        List<Msg> l = new ArrayList<>(); ContentResolver r = c.getContentResolver();
        try (Cursor q = r.query(Sms.CONTENT_URI, new String[]{"_id", "date", "type", "body", "address", "status", "error_code", "date_sent", "read"}, "thread_id=" + thread + " AND type!=3", null, "date DESC LIMIT " + limit)) {
            while (q != null && q.moveToNext()) { Msg m = new Msg(); m.id = q.getLong(0); m.date = q.getLong(1); m.box = q.getInt(2); m.mine = m.box != 1; m.text = q.getString(3); m.from = q.getString(4); m.status = q.getInt(5); m.error = q.getInt(6); m.sent = q.getLong(7); m.unread = q.getInt(8) == 0; l.add(m); }
        }
        // what is left to fetch, and what was sent and received. Reports and the like stay hidden
        try (Cursor q = r.query(Mms.CONTENT_URI, new String[]{"_id", "date", "msg_box", "m_type", "sub", "sub_cs", "ct_l", "m_size", "st", "read"}, "thread_id=" + thread + " AND msg_box!=3 AND m_type IN (128,130,132)", null, "date DESC LIMIT " + limit)) {
            while (q != null && q.moveToNext()) {
                Msg m = new Msg(); m.mms = true; m.id = q.getLong(0); m.date = q.getLong(1) * 1000; m.box = q.getInt(2); m.mine = m.box != 1; m.waiting = q.getInt(3) == PduHeaders.MESSAGE_TYPE_NOTIFICATION_IND; m.subject = utf(q.getString(4), q.getInt(5)); m.where = q.getString(6); m.size = q.getInt(7); m.status = q.getInt(8); m.unread = q.getInt(9) == 0; l.add(m);
            }
        }
        l.sort((a, b) -> a.date != b.date ? Long.compare(a.date, b.date) : Long.compare(a.id, b.id)); if (l.size() > limit) l = new ArrayList<>(l.subList(l.size() - limit, l.size()));
        for (Msg m : l) if (m.mms) { parts(c, m); if (!m.mine) m.from = from(c, m.id); }
        return l;
    }
    /** Reads the text and files of an MMS. */
    static void parts(Context c, Msg m) {
        if (m.waiting) return; StringBuilder t = new StringBuilder();
        try (Cursor q = c.getContentResolver().query(PART, new String[]{"_id", "ct", "text", "name", "cl", "fn"}, "mid=" + m.id, null, "seq,_id")) {
            while (q != null && q.moveToNext()) {
                String ct = q.getString(1); if (ct == null || ct.equals("application/smil")) continue;
                if (ct.equals("text/plain")) { String s = q.getString(2); if (!TextUtils.isEmpty(s)) { if (t.length() > 0) t.append('\n'); t.append(s); } continue; }
                Bit b = new Bit(); b.id = q.getLong(0); b.type = ct; for (int i = 3; i < 6 && TextUtils.isEmpty(b.name); i++) b.name = q.getString(i); m.bits.add(b);
            }
        }
        m.text = t.toString();
    }
    /** Who an MMS is from. */
    static String from(Context c, long mms) { try (Cursor q = c.getContentResolver().query(Uri.parse("content://mms/" + mms + "/addr"), new String[]{"address"}, "type=" + PduHeaders.FROM, null, null)) { return q != null && q.moveToFirst() ? q.getString(0) : ""; } }
    /** Finds messages with these words in them. */
    static List<Object[]> search(Context c, String words) {
        List<Object[]> l = new ArrayList<>(); String like = "%" + words.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        try (Cursor q = c.getContentResolver().query(Sms.CONTENT_URI, new String[]{"_id", "thread_id", "body", "date"}, "body LIKE ? ESCAPE '\\' AND type!=3", new String[]{like}, "date DESC LIMIT 200")) { while (q != null && q.moveToNext()) l.add(new Object[]{q.getLong(1), q.getLong(0), q.getString(2), q.getLong(3), false}); }
        try (Cursor q = c.getContentResolver().query(PART, new String[]{"mid", "text"}, "ct='text/plain' AND text LIKE ? ESCAPE '\\'", new String[]{like}, "_id DESC LIMIT 100")) { while (q != null && q.moveToNext()) try (Cursor m = c.getContentResolver().query(ContentUris.withAppendedId(Mms.CONTENT_URI, q.getLong(0)), new String[]{"thread_id", "date"}, null, null, null)) { if (m != null && m.moveToFirst()) l.add(new Object[]{m.getLong(0), q.getLong(0), q.getString(1), m.getLong(1) * 1000, true}); } }
        l.sort((a, b) -> Long.compare((Long) b[3], (Long) a[3])); return l;
    }

    // ---- changing

    /** Marks a conversation as read. */
    static void read(Context c, long thread) {
        ContentValues v = new ContentValues(); v.put("read", 1); v.put("seen", 1); String w = "thread_id=" + thread + " AND (read=0 OR seen=0)";
        c.getContentResolver().update(Sms.CONTENT_URI, v, w, null); c.getContentResolver().update(Mms.CONTENT_URI, v, w, null);
    }
    /** Marks the last message somebody else sent as unread. */
    static void unread(Context c, long thread) {
        List<Msg> l = messages(c, thread, 30); for (int i = l.size() - 1; i >= 0; i--) if (!l.get(i).mine) { ContentValues v = new ContentValues(); v.put("read", 0); c.getContentResolver().update(l.get(i).uri(), v, null, null); return; }
    }
    /** Deletes a conversation, with its draft and settings. */
    static void delete(Context c, long thread) { c.getContentResolver().delete(ContentUris.withAppendedId(Uri.parse("content://mms-sms/conversations"), thread), null, null); prefs(c).edit().remove("draft_" + thread).remove("mute_" + thread).apply(); }
    /** Keeps a message that isn't finished; an empty one is forgotten. */
    static void draft(Context c, long thread, String s) { if (thread <= 0) return; if (TextUtils.isEmpty(s)) prefs(c).edit().remove("draft_" + thread).apply(); else prefs(c).edit().putString("draft_" + thread, s).apply(); }
    /** Whether a conversation is quiet. */
    static boolean muted(Context c, long thread) { return prefs(c).getBoolean("mute_" + thread, false); }
    /** Whether a number is blocked. */
    static boolean blocked(Context c, String number) { try { return !TextUtils.isEmpty(number) && android.provider.BlockedNumberContract.canCurrentUserBlockNumbers(c) && android.provider.BlockedNumberContract.isBlocked(c, number); } catch (RuntimeException e) { return false; } }
    /** Anything still "being sent" after a while never will be: the phone was switched off in between. */
    static void stuck(Context c) {
        ContentValues v = new ContentValues(); v.put("type", Sms.MESSAGE_TYPE_FAILED); c.getContentResolver().update(Sms.CONTENT_URI, v, "type IN (4,6) AND date<" + (System.currentTimeMillis() - 600000), null);
        v = new ContentValues(); v.put("msg_box", Mms.MESSAGE_BOX_FAILED); c.getContentResolver().update(Mms.CONTENT_URI, v, "msg_box=4 AND date<" + (System.currentTimeMillis() / 1000 - 1800), null);
        v = new ContentValues(); v.put("st", Post.STATE_FAILED); c.getContentResolver().update(Mms.CONTENT_URI, v, "m_type=130 AND st=" + Post.STATE_FETCHING + " AND date<" + (System.currentTimeMillis() / 1000 - 1800), null);
    }
}
