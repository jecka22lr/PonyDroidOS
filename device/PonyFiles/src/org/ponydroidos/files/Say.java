// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.content.Context;
import android.text.format.DateUtils;
import android.text.format.Formatter;

/** Sizes, dates and what went wrong, in words. */
final class Say {
    /** The time for today's files, the date for older ones. */
    static String when(Context c, long t) {
        if (t <= 0) return "";
        return DateUtils.isToday(t) ? DateUtils.formatDateTime(c, t, DateUtils.FORMAT_SHOW_TIME)
                : DateUtils.formatDateTime(c, t, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH);
    }
    /** The second line of a row: size and time, as far as they are known. */
    static String line(Context c, Node n) {
        String s = n.dir || n.size < 0 ? "" : Formatter.formatShortFileSize(c, n.size), w = when(c, n.time);
        return s.isEmpty() ? w : w.isEmpty() ? s : s + "  ·  " + w;
    }
    /** Turns the code of an error into a sentence. */
    static String wrong(String e) {
        if (e.contains("ENOSPC")) return tr(R.string.err_full);
        if (e.contains("EACCES") || e.contains("EPERM") || e.contains("Permission")) return tr(R.string.err_denied);
        if (e.contains("ENOENT")) return tr(R.string.err_gone);
        if (e.contains("EEXIST")) return tr(R.string.err_exists);
        if (e.contains("EROFS") || e.contains("Read-only")) return tr(R.string.err_read_only);
        if (e.contains("EIO") || e.contains("SHORT")) return tr(R.string.err_card);
        if (e.contains("INTO_ITSELF")) return tr(R.string.err_into_itself);
        if (e.contains("LINK")) return tr(R.string.err_link);
        if (e.contains("PASSWORD")) return tr(R.string.err_password);
        if (e.contains("BROKEN") || e.contains("zip")) return tr(R.string.err_archive);
        if (e.contains("ROOT_READ_ONLY")) return tr(R.string.err_root_read_only);
        if (e.contains("ROOT_OFF_LIMITS")) return tr(R.string.err_root_off_limits);
        return e;
    }
    /** What didn't work, the first eight of them. */
    static String failed(Job j) {
        StringBuilder s = new StringBuilder(); int n = 0;
        for (String f : j.failed) {
            if (n++ == 8) { s.append("\n…"); break; }
            int i = f.lastIndexOf(": "); if (s.length() > 0) s.append('\n');
            s.append(i > 0 ? f.substring(0, i) + ": " + wrong(f.substring(i + 2)) : wrong(f));
        }
        return s.toString();
    }
    /** "3 items", in the right plural. */
    static String items(int n) { return trn(R.plurals.items, n, n); }
}
