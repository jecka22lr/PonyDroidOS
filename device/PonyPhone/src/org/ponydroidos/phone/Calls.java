// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.BlockedNumberContract;
import android.provider.CallLog;
import android.provider.ContactsContract.PhoneLookup;
import android.telephony.PhoneNumberUtils;
import android.text.BidiFormatter;
import android.text.TextDirectionHeuristics;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The list of calls, as Android keeps it. Not for the screen's thread. */
final class Calls {
    /** Only functions, nothing to make. */
    private Calls() { }
    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("phone", 0); }

    /** Whose number it is, as far as the contacts know. */
    static final class Who { String number, name, pic, key; long id = -1; String shown() { return name != null ? name : nice(number); } }
    /** Always left to right, also between Hebrew or Arabic words. */
    static String nice(String n) { if (TextUtils.isEmpty(n)) return tr(R.string.hidden); String f = PhoneNumberUtils.formatNumber(n, java.util.Locale.getDefault().getCountry()); return BidiFormatter.getInstance().unicodeWrap(f == null ? n : f, TextDirectionHeuristics.LTR); }
    private static final Map<String, Who> known = new HashMap<>();
    /** The contacts changed: look the names up again. */
    static void forgetNames() { synchronized (known) { known.clear(); } }
    /** Looks up whose number it is, once per number. */
    static Who who(Context c, String number) {
        String n = number == null ? "" : number; synchronized (known) { Who w = known.get(n); if (w != null) return w; }
        Who w = new Who(); w.number = n;
        if (!n.isEmpty()) try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n)), new String[]{"contact_id", "display_name", "photo_thumb_uri", "lookup"}, null, null, null)) { if (q != null && q.moveToFirst()) { w.id = q.getLong(0); w.name = q.getString(1); w.pic = q.getString(2); w.key = q.getString(3); } } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "who", e); }
        synchronized (known) { known.put(n, w); } return w;
    }

    /** One call from the list. */
    static final class Call { long id, date, length; int type; boolean fresh, video; String number, place; }
    /** Calls in a row with the same person, newest first. */
    static final class Run { final List<Call> calls = new ArrayList<>(); Who who; Call last() { return calls.get(0); } boolean missed() { return last().type == CallLog.Calls.MISSED_TYPE; } }
    /** Reads calls, newest first. */
    static List<Call> read(Context c, String where, String[] args, int limit) {
        List<Call> l = new ArrayList<>(); Uri u = CallLog.Calls.CONTENT_URI.buildUpon().appendQueryParameter(CallLog.Calls.LIMIT_PARAM_KEY, String.valueOf(limit)).build();
        try (Cursor q = c.getContentResolver().query(u, new String[]{"_id", "number", "date", "duration", "type", "new", "features", "geocoded_location", "presentation"}, where, args, "date DESC")) {
            while (q != null && q.moveToNext()) { Call x = new Call(); x.id = q.getLong(0); x.number = q.getInt(8) == CallLog.Calls.PRESENTATION_ALLOWED ? q.getString(1) : ""; if (x.number == null || x.number.startsWith("-")) x.number = ""; x.date = q.getLong(2); x.length = q.getLong(3); x.type = q.getInt(4); x.fresh = q.getInt(5) == 1; x.video = (q.getInt(6) & CallLog.Calls.FEATURES_VIDEO) != 0; x.place = q.getString(7); l.add(x); }
        }
        return l;
    }
    /** Whether two numbers are the same, also when only one has the country in front. */
    static boolean same(String a, String b) { return a.equals(b) || !a.isEmpty() && !b.isEmpty() && PhoneNumberUtils.compare(a, b); }
    /** The list with calls in a row to the same person taken together. */
    static List<Run> runs(Context c, boolean missed) {
        List<Run> l = new ArrayList<>(); Run r = null;
        for (Call x : read(c, missed ? "type=" + CallLog.Calls.MISSED_TYPE : null, null, 500)) { if (r == null || !same(r.last().number, x.number) || (r.last().type == CallLog.Calls.MISSED_TYPE) != (x.type == CallLog.Calls.MISSED_TYPE)) { r = new Run(); r.who = who(c, x.number); l.add(r); } r.calls.add(x); }
        return l;
    }
    /** All calls with one number. */
    static List<Call> with(Context c, String number) { List<Call> l = new ArrayList<>(); for (Call x : read(c, null, null, 1000)) if (same(x.number, number)) l.add(x); return l; }
    /** Deletes these calls from the list. */
    static void delete(Context c, List<Call> l) { StringBuilder b = new StringBuilder(); for (Call x : l) b.append(b.length() == 0 ? "" : ",").append(x.id); if (b.length() > 0) c.getContentResolver().delete(CallLog.Calls.CONTENT_URI, "_id IN (" + b + ")", null); }
    /** Empties the list. */
    static void clear(Context c) { c.getContentResolver().delete(CallLog.Calls.CONTENT_URI, null, null); }
    /** The number called last, for calling it again. */
    static String lastDialled(Context c) { List<Call> l = read(c, "type=" + CallLog.Calls.OUTGOING_TYPE, null, 1); return l.isEmpty() ? null : l.get(0).number; }
    /** The missed ones have been looked at. */
    static void seen(Context c) { ContentValues v = new ContentValues(); v.put("new", 0); v.put("is_read", 1); c.getContentResolver().update(CallLog.Calls.CONTENT_URI, v, "type=" + CallLog.Calls.MISSED_TYPE + " AND (new=1 OR is_read=0 OR is_read IS NULL)", null); }

    /** Whether this number is blocked. */
    static boolean blocked(Context c, String n) { try { return !TextUtils.isEmpty(n) && BlockedNumberContract.canCurrentUserBlockNumbers(c) && BlockedNumberContract.isBlocked(c, n); } catch (RuntimeException e) { return false; } }
    /** Blocks a number or lets it through again. */
    static void block(Context c, String n, boolean on) { if (on) { ContentValues v = new ContentValues(); v.put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, n); c.getContentResolver().insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, v); } else BlockedNumberContract.unblock(c, n); }
}
