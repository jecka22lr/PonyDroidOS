// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import static org.ponydroidos.t.Tr.tr;

import java.util.LinkedHashMap;
import java.util.Map;

/** What Customise can change, as "my" lines for the top of a theme (see PonyTheme). Nothing = as the theme has it. */
final class ConkyLook {
    static final String[] KEYS = {"size", "font", "main", "text", "ground", "strength", "clear", "style", "graphs", "thick", "corners"};
    static final int[] NAMES = {R.string.my_size, R.string.my_font, R.string.my_main, R.string.my_text, R.string.my_ground, R.string.my_strength, R.string.my_clear, R.string.my_style, R.string.my_graphs, R.string.my_thick, R.string.my_corners};
    private static final String[][] FONTS = {{"sans-serif", "Roboto"}, {"sans-serif-light", "Roboto Light"}, {"sans-serif-condensed", "Roboto Condensed"}, {"DroidSans.ttf", "Droid Sans"}, {"serif", "Noto Serif"}, {"PonyMincho-Regular.ttf", "Mincho"}, {"lato", "Lato"}, {"ubuntu", "Ubuntu"}, {"oswald", "Oswald"}, {"comfortaa", "Comfortaa"}, {"exotwo", "Exo 2"}, {"nunito", "Nunito"}, {"rubik", "Rubik"}, {"casual", "Coming Soon"}, {"cursive", "Dancing Script"}, {"monospace", "Droid Sans Mono"}, {"serif-monospace", "Cutive Mono"}, {"VT323.ttf", "VT323"}, {"Silkscreen.ttf", "Silkscreen"}, {"PonyGothic16.ttf", "PonyGothic16"}, {"Doto.ttf", "Doto"}, {"DSEG7-Classic.ttf", "DSEG7"}, {"DSEG14-Classic.ttf", "DSEG14"}};
    private static final String[] COLORS = {"#ffffff", "#c0c0c0", "#808080", "#000000", "#f44336", "#ff7043", "#ffa726", "#ffd54f", "#cddc39", "#66bb6a", "#1de9b6", "#26c6da", "#42a5f5", "#3d5afe", "#9575cd", "#d05ce3", "#f06292", "#a1887f"};
    private static final int[] COLOR_NAMES = {R.string.c_white, R.string.c_silver, R.string.c_grey, R.string.c_black, R.string.c_red, R.string.c_coral, R.string.c_orange, R.string.c_yellow, R.string.c_lime, R.string.c_green, R.string.c_mint, R.string.c_cyan, R.string.c_blue, R.string.c_deep_blue, R.string.c_lavender, R.string.c_purple, R.string.c_pink, R.string.c_brown};
    private static final String[] SIZES = {"100x100", "100x75", "100x50", "100x25", "50x100", "50x50", "50x25"}; private static final int[] SIZE_NAMES = {R.string.z_page, R.string.z_three, R.string.z_half, R.string.z_strip, R.string.z_tall, R.string.z_quarter, R.string.z_small};
    private static final String[] GRAPHS = {"line", "area", "columns", "dots"}; private static final int[] GRAPH_NAMES = {R.string.g_line, R.string.g_area, R.string.g_columns, R.string.g_dots};
    private static final String[] CORNERS = {"0", "8", "20", "40"}; private static final int[] CORNER_NAMES = {R.string.k_square, R.string.k_soft, R.string.k_round, R.string.k_very_round};

    final Map<String, String> set = new LinkedHashMap<>();
    /** Reads the changes back from text. */
    ConkyLook(String lines) { for (String l : lines.split("\n")) { String[] w = l.split(" ", 3); if (w.length == 3 && w[0].equals("my")) set.put(w[1], w[2]); } }
    /** The changes as lines for the theme. */
    String lines() { StringBuilder b = new StringBuilder(); for (Map.Entry<String, String> e : set.entrySet()) b.append("my ").append(e.getKey()).append(' ').append(e.getValue()).append('\n'); return b.toString(); }

    /** Whether this part is a colour. */
    static boolean color(String key) { return key.equals("main") || key.equals("text") || key.equals("ground"); }
    /** The choices for a part. */
    private static String[] values(String key) {
        switch (key) { case "size": return SIZES; case "font": { String[] v = new String[FONTS.length]; for (int i = 0; i < v.length; i++) v[i] = FONTS[i][0]; return v; } case "strength": return new String[]{"0", "20", "40", "60", "80", "100"}; case "clear": return new String[]{"10", "20", "30", "40", "50", "60", "70", "80"}; case "graphs": return GRAPHS; case "thick": return new String[]{"50", "75", "125"}; case "corners": return CORNERS; default: return COLORS; }
    }
    /** An own colour sits between the last one and "as made". */
    void turn(String key, int by) {
        String[] v = values(key); String now = set.get(key); int at = now == null ? -1 : v.length; for (int i = 0; i < v.length; i++) if (v[i].equals(now)) at = i;
        at += by; if (at == v.length || at == -1) set.remove(key); else set.put(key, at < -1 ? v[v.length - 1] : at > v.length ? v[0] : v[at]);
    }
    /** The present choice in words. */
    String name(String key) {
        String now = set.get(key); if (now == null) return tr(key.equals("size") ? R.string.z_fits : R.string.style_own); if (key.equals("strength")) return now.equals("0") ? tr(R.string.k_none) : now + " %"; if (key.equals("thick") || key.equals("clear")) return now + " %"; String[] v = values(key);
        for (int i = 0; i < v.length; i++) if (v[i].equals(now)) return key.equals("font") ? FONTS[i][1] : tr(key.equals("size") ? SIZE_NAMES[i] : key.equals("graphs") ? GRAPH_NAMES[i] : key.equals("corners") ? CORNER_NAMES[i] : COLOR_NAMES[i]); return (now.length() == 9 ? "#" + now.substring(3) + "  " + Math.round(Integer.parseInt(now.substring(1, 3), 16) / 2.55f) + " %" : now).toUpperCase(java.util.Locale.ROOT);
    }
}
