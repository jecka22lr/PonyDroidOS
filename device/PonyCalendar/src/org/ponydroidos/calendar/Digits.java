// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import android.content.Context;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;

/** Typing a date or a time with the number keys. A date goes in the phone's own order (day, month, year for most), a time as
 *  hours and minutes on the 24 hour clock: 9 then OK is 9:00, 930 is 9:30, 2145 is 21:45. */
final class Digits {
    final boolean time;
    final char[] order;            // 'd', 'M', 'y' in the phone's order
    final StringBuilder buf = new StringBuilder();

    /** Typing a date or time with only the number keys, in the order of the phone's language. */
    Digits(Context c, boolean time) {
        this.time = time;
        char[] o = android.text.format.DateFormat.getDateFormatOrder(c);
        order = o.length == 3 ? o : new char[]{'d', 'M', 'y'};
    }
    /** How many digits a part of the date has. */
    private static int len(char f) { return f == 'y' ? 4 : 2; }
    /** How many digits make it complete. */
    int full() { return time ? 4 : 8; }
    /** Whether nothing was typed yet. */
    boolean empty() { return buf.length() == 0; }
    /** Starts over. */
    void clear() { buf.setLength(0); }
    /** True when the entry is complete. */
    boolean add(int digit) { if (buf.length() < full()) buf.append(digit); return buf.length() >= full(); }
    /** Takes off the last digit. */
    void back() { if (buf.length() > 0) buf.setLength(buf.length() - 1); }

    /** What has been typed so far, blanks shown as _. */
    String shown() {
        if (time) {
            String s = buf + "____".substring(buf.length());
            return s.substring(0, 2) + ":" + s.substring(2);
        }
        StringBuilder s = new StringBuilder(); int p = 0;
        for (int i = 0; i < 3; i++) {
            int n = len(order[i]);
            for (int k = 0; k < n; k++, p++) s.append(p < buf.length() ? buf.charAt(p) : '_');
            if (i < 2) s.append(order[0] == 'y' ? '-' : '/');
        }
        return s.toString();
    }

    /** The date typed, fields not typed yet are taken from cur. Null when it isn't a date. */
    LocalDate date(LocalDate cur) {
        int d = cur.getDayOfMonth(), m = cur.getMonthValue(), y = cur.getYear(), p = 0;
        for (int i = 0; i < 3; i++) {
            int n = len(order[i]);
            if (p + n > buf.length()) break;
            int v = Integer.parseInt(buf.substring(p, p + n)); p += n;
            if (order[i] == 'd') d = v; else if (order[i] == 'M') m = v; else y = v;
        }
        try { return LocalDate.of(y, m, d); } catch (DateTimeException e) { return null; }
    }

    /** The typed time; "9" is 9:00 and "930" is 9:30. Null when there is no such time. */
    LocalTime time() {
        String s = buf.toString(); int h, m = 0;
        if (s.isEmpty()) return null;
        if (s.length() <= 2) h = Integer.parseInt(s);
        else { h = Integer.parseInt(s.substring(0, s.length() - 2)); m = Integer.parseInt(s.substring(s.length() - 2)); }
        if (h > 23 || m > 59) return null;
        return LocalTime.of(h, m);
    }
}
