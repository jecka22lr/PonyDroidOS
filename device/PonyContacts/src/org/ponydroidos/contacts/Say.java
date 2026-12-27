// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;

import android.content.Context;
import android.provider.ContactsContract.CommonDataKinds.*;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;

/** Names of things and dates. */
final class Say {
    /** Only functions, nothing to make. */
    private Say() { }
    /** What an entry is: Mobile, Work e-mail, Birthday. */
    static String kind(Context c, Book.Item i) {
        android.content.res.Resources r = c.getResources(); int t = i.type();
        switch (i.mime) {
            case Phone.CONTENT_ITEM_TYPE: return String.valueOf(Phone.getTypeLabel(r, t, i.d[3]));
            case Email.CONTENT_ITEM_TYPE: return tr(R.string.email) + " · " + Email.getTypeLabel(r, t, i.d[3]);
            case StructuredPostal.CONTENT_ITEM_TYPE: return tr(R.string.address) + " · " + StructuredPostal.getTypeLabel(r, t, i.d[3]);
            case Event.CONTENT_ITEM_TYPE: return String.valueOf(Event.getTypeLabel(r, t, i.d[3]));
            case Relation.CONTENT_ITEM_TYPE: return String.valueOf(Relation.getTypeLabel(r, t, i.d[3]));
            case Im.CONTENT_ITEM_TYPE: { int p = -1; try { p = Integer.parseInt(i.d[5]); } catch (NumberFormatException ignored) { } return String.valueOf(Im.getProtocolLabel(r, p, i.d[6])); }
            case Website.CONTENT_ITEM_TYPE: return tr(R.string.website);
            case Note.CONTENT_ITEM_TYPE: return tr(R.string.note);
            case Nickname.CONTENT_ITEM_TYPE: return tr(R.string.nickname);
            case SipAddress.CONTENT_ITEM_TYPE: return "SIP";
            default: return "";
        }
    }

    // ---- dates: stored as 1990-05-17 or --05-17, typed as numbers in the order of the phone's language

    /** Day, month and year in the order of the phone's language. */
    private static String order(Context c, boolean year) { StringBuilder s = new StringBuilder(); for (char x : DateFormat.getDateFormatOrder(c)) s.append(x == 'd' ? "dd" : x == 'M' ? "MM" : year ? "yyyy" : ""); return s.toString(); }
    /** How to type a date, for example DD-MM-YYYY. */
    static String hint(Context c) { return order(c, true).toUpperCase(Locale.ROOT); }
    /** {year or 0, month, day}, or null. */
    static int[] date(String stored) {
        if (stored == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:(\\d{4})|-)-?(\\d{2})-?(\\d{2})(?:T.*)?").matcher(stored.trim());
        return m.matches() ? check(m.group(1) == null ? 0 : Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))) : null;
    }
    /** Whether such a day exists. Without a year 29 February does. */
    private static int[] check(int y, int m, int d) { return m >= 1 && m <= 12 && d >= 1 && d <= new GregorianCalendar(y == 0 ? 2000 : y, m - 1, 1).getActualMaximum(Calendar.DAY_OF_MONTH) ? new int[]{y, m, d} : null; }
    /** A stored date the way it is typed. */
    static String typed(Context c, int[] x) { return order(c, x[0] != 0).replace("yyyy", String.format(Locale.ROOT, "%04d", x[0])).replace("MM", String.format(Locale.ROOT, "%02d", x[1])).replace("dd", String.format(Locale.ROOT, "%02d", x[2])); }
    /** Typed numbers to the stored form, null if they are no date. */
    static String stored(Context c, String t) {
        t = T9.digits(t); if (t.length() != 4 && t.length() != 8) return null;
        String o = order(c, t.length() == 8); int m = Integer.parseInt(t.substring(o.indexOf("MM"), o.indexOf("MM") + 2)), d = Integer.parseInt(t.substring(o.indexOf("dd"), o.indexOf("dd") + 2)), y = t.length() == 4 ? 0 : Integer.parseInt(t.substring(o.indexOf("yyyy"), o.indexOf("yyyy") + 4));
        return check(y, m, d) == null || t.length() == 8 && y < 1000 ? null : y == 0 ? String.format(Locale.ROOT, "--%02d-%02d", m, d) : String.format(Locale.ROOT, "%04d-%02d-%02d", y, m, d);
    }
    /** A stored date in words. */
    static String shown(String stored) {
        int[] x = date(stored); if (x == null) return stored == null ? "" : stored; Locale l = Locale.getDefault();
        return new SimpleDateFormat(DateFormat.getBestDateTimePattern(l, x[0] == 0 ? "MMMMd" : "yMMMMd"), l).format(new GregorianCalendar(x[0] == 0 ? 2000 : x[0], x[1] - 1, x[2]).getTime());
    }
}
