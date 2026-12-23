// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The themes that come with the phone, and those in PonyDroidOS/conky in the storage. */
final class ConkyThemes {
    /** A theme: its file and its name. */
    static final class One { final String id, name; One(String id, String name) { this.id = id; this.name = name; } }
    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("conky", 0); }
    /** Where people put their own themes. */
    static File folder() { return new File(Environment.getExternalStorageDirectory(), "PonyDroidOS/conky"); }

    /** Our themes, then their own. */
    static List<One> all(Context c, String kind) {
        List<One> l = new ArrayList<>(); String[] own = null; try { own = c.getAssets().list(kind); } catch (IOException e) { android.util.Log.w("PonyConky", "themes", e); }
        if (own != null) { Arrays.sort(own); for (String s : own) { String id = kind.equals("conky") ? s : kind + "/" + s; l.add(new One(id, name(load(c, id), s))); } }
        File[] f = kind.equals("pic") ? null : folder().listFiles((d, n) -> n.endsWith(".txt")); if (f != null) { Arrays.sort(f); for (File x : f) l.add(new One("/" + x.getName(), name(load(c, "/" + x.getName()), x.getName().replace(".txt", "")))); }
        return l;
    }
    /** The name written in the theme, else the name of the file. */
    private static String name(String theme, String or) { for (String l : theme.split("\n")) if (l.startsWith("name ")) return l.substring(5).trim(); return or; }
    /** Reads a theme, "" when that fails. */
    static String load(Context c, String id) {
        try (InputStream i = id.startsWith("/") ? new FileInputStream(new File(folder(), id.substring(1))) : c.getAssets().open(id.indexOf('/') > 0 ? id : "conky/" + id)) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = i.read(b)) > 0 && o.size() < 65536) o.write(b, 0, n); String t = o.toString("UTF-8"); return id.startsWith("/") ? t : words(c, t); }
        catch (IOException e) { android.util.Log.w("PonyConky", id + ": " + e); return ""; }
    }
    /** The theme of one widget, with everything that was changed about it. */
    static String of(Context c, int widget) { String kind = Conky.kind(c, widget), first = kind.equals("conky") ? "01.txt" : kind + "/01.txt", s = load(c, prefs(c).getString("theme" + widget, first)); if (s.isEmpty()) s = load(c, first); return given(c, prefs(c).getString("mine" + widget, "") + dressed(s, prefs(c).getString("style" + widget, ""))); }
    /** The part of the page this theme wants: chosen in Customise, or what suits its shape ("a": less will do). */
    static String share(String theme) {
        int w = 480, h = 640; for (String l : theme.split("\n")) { String[] q = l.trim().split("\\s+"); try { if (q.length == 3 && q[0].equals("my") && q[1].equals("size") && q[2].matches("\\d{1,3}x\\d{1,3}")) return q[2]; if (q.length == 3 && q[0].equals("size")) { w = Integer.parseInt(q[1]); h = Integer.parseInt(q[2]); } } catch (NumberFormatException e) { return "100x100a"; } }
        return (w > 300 ? 100 : 50) + "x" + (h > 540 ? 100 : h > 400 ? 75 : h > 160 ? 50 : 25) + "a";
    }
    /** The day and the weather, which the home screen can't look up itself. */
    static String given(Context c, String t) { String day = prefs(c).getString("until", null); if (t.contains("{until") && day != null) t += "\nset until " + day; t += Fetch.facts(c, t); return t.contains("{weather") || t.contains("{place") ? t + ConkyWeather.lines(c) : t; }
    /** The styles in the order of the picker, "" = as the theme has it. */
    static final String[] STYLES = {"", "theme", "plain", "round", "glossy", "fade", "blocks", "lcd", "thin", "holo"};
    /** A theme with another style over it. */
    static String dressed(String theme, String style) { return style.isEmpty() ? theme : "all " + style + "\n" + theme.replaceAll("(?m)^all .*$", ""); }
    /** @name in our own themes is a word in the phone's language. */
    private static String words(Context c, String t) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("@(@?)([a-z_]+)").matcher(t); StringBuffer b = new StringBuffer(); while (m.find()) { int id = c.getResources().getIdentifier((m.group(1).isEmpty() ? "w_" : "t_") + m.group(2), "string", c.getPackageName()); m.appendReplacement(b, java.util.regex.Matcher.quoteReplacement(id == 0 ? m.group(2) : org.ponydroidos.t.Tr.tr(id))); } return m.appendTail(b).toString();
    }
    /** Where the picture of a widget is kept. */
    static File picture(Context c, int widget) { return new File(c.getFilesDir(), "picture" + widget); }
}
