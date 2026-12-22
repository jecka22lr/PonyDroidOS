// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.vibration;

import static org.ponydroidos.t.Tr.tr;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** The patterns: a few to start with, and one's own. */
final class Pattern {
    static final int SOFT = 90, MIDDLE = 170, STRONG = 255;
    final String id, name, parts; final boolean own;
    /** A vibration: its name and its parts. */
    private Pattern(String id, String name, String parts, boolean own) { this.id = id; this.name = name; this.parts = parts; this.own = own; }
    /** Where the user's own ones are kept. */
    private static SharedPreferences box(Context c) { return c.getSharedPreferences("patterns", 0); }

    /** The user's own ones, then ours. */
    static List<Pattern> all(Context c) {
        List<Pattern> l = new ArrayList<>(); for (java.util.Map.Entry<String, ?> e : new TreeMap<>(box(c).getAll()).entrySet()) l.add(new Pattern(e.getKey(), e.getKey(), String.valueOf(e.getValue()), true));
        l.add(new Pattern("1", tr(R.string.p_soft), "300:90,1000:0", false));
        l.add(new Pattern("2", tr(R.string.p_heart), "90:170,140:0,130:255,900:0", false));
        l.add(new Pattern("3", tr(R.string.p_wave), "120:80,120:130,120:190,200:255,120:190,120:130,120:80,700:0", false));
        l.add(new Pattern("4", tr(R.string.p_ticks), "40:255,160:0,40:255,160:0,40:255,900:0", false));
        l.add(new Pattern("5", tr(R.string.p_old), "1000:255,1500:0", false)); return l;
    }
    /** Whether the name is in use. */
    static boolean taken(Context c, String name) { return box(c).contains(name); }
    /** Stores one. */
    static void save(Context c, String name, String parts) { box(c).edit().putString(name, parts).apply(); }
    /** Deletes one. */
    static void delete(Context c, String name) { box(c).edit().remove(name).apply(); }
    /** The name that goes with a pattern. */
    static String nameOf(Context c, String parts) { for (Pattern p : all(c)) if (p.parts.equals(parts)) return p.name; return tr(R.string.own); }

    /** {ms, strength} in turns. */
    static int[] numbers(String parts) {
        String[] s = parts.split(","); int[] n = new int[s.length * 2];
        try { for (int i = 0; i < s.length; i++) { String[] q = s[i].split(":"); n[i * 2] = Integer.parseInt(q[0]); n[i * 2 + 1] = Integer.parseInt(q[1]); } } catch (RuntimeException e) { return new int[0]; } return n;
    }
}
