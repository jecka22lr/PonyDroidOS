// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lyrics, with or without times. */
final class Lrc {
    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]"), OFFSET = Pattern.compile("(?im)^\\[offset:\\s*([+-]?\\d+)\\s*\\]"), TAG = Pattern.compile("^\\[[a-zA-Z#]+:.*\\]\\s*$"), WORD = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");
    /** One line of a song and when it is sung. */
    static final class Line { final long at; final String text; Line(long a, String t) { at = a; text = t; } }
    final List<Line> lines = new ArrayList<>(); final boolean timed; final String raw; final long offset;

    /** Whether a text has times in it. */
    static boolean timed(String s) { return s != null && TIME.matcher(s).find(); }
    /** Reads lyrics, with or without times. */
    Lrc(String s) {
        raw = s; timed = timed(s); Matcher o = OFFSET.matcher(s); long off = 0; if (o.find()) try { off = Long.parseLong(o.group(1)); } catch (NumberFormatException ignored) { } offset = off;
        for (String l : s.replace("\r\n", "\n").replace('\r', '\n').split("\n")) {
            if (!timed) { if (!TAG.matcher(l).matches()) lines.add(new Line(-1, l.trim())); continue; }
            Matcher m = TIME.matcher(l); List<Long> at = new ArrayList<>(); int end = 0;
            // one line may be sung several times: [00:12.00][01:15.00]
            while (m.find() && l.substring(end, m.start()).trim().isEmpty()) { String f = m.group(3); long ms = f == null ? 0 : Long.parseLong(f) * (f.length() == 1 ? 100 : f.length() == 2 ? 10 : 1); at.add(Long.parseLong(m.group(1)) * 60000 + Long.parseLong(m.group(2)) * 1000 + ms); end = m.end(); }
            String t = WORD.matcher(l.substring(end)).replaceAll("").trim(); for (long a : at) lines.add(new Line(Math.max(0, a - off), t));
        }
        if (timed) lines.sort((a, b) -> Long.compare(a.at, b.at));
    }
    /** The line being sung, -1 before the first. */
    int at(long ms) { int a = 0, b = lines.size() - 1, r = -1; while (a <= b) { int m = (a + b) / 2; if (lines.get(m).at <= ms) { r = m; a = m + 1; } else b = m - 1; } return r; }
}
