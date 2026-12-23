package org.ponydroidos.outerlab;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Shared bits for the service and the Lab UI: prefs, fonts, GIF folders, scene names. */
final class Lib {
    static final String[] SCENES = {"Clock", "Text", "Marquee", "Bouncing ball", "Starfield", "FPS stress",
            "Blinker (GIFs)", "Now playing", "Lyrics", "Notifications", "Picture"};   // K9a: Picture
    static final int NOW_PLAYING = 7, BLINKER = 6, LYRICS = 8, NOTIFS = 9, PICTURE = 10;
    static final String[] GIF_ROOTS = {"/product/media/stickers", "/sdcard/Pictures/Blinker"};
    static final String DEFAULT_ORDER = "7,8,0,9,6,2,1,3,4,5";
    static final String DEFAULT_ROT = "0,6,7";

    /** The screens the user has added, in order. First run of 3.13 adopts every screen once (old behaviour). */
    static List<Integer> screens(SharedPreferences p) {
        List<Integer> o = ints(p.getString("rot_order", DEFAULT_ORDER));
        if (!p.getBoolean("rot_v2", false)) {
            for (int i = 0; i < SCENES.length; i++) if (!o.contains(i)) o.add(i);
            p.edit().putString("rot_order", csv(o)).putBoolean("rot_v2", true).apply();
        }
        o.removeIf(i -> i < 0 || i >= SCENES.length);
        return o;
    }

    /** Our settings. */
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("outer", Context.MODE_PRIVATE);
    }

    /** 0 slide, 1 fade in place, 2 slide with faded edges, 3 blink word by word; 3.9's text_fade maps to 1. */
    static int textMode(SharedPreferences p) {
        if (p.contains("text_mode")) return p.getInt("text_mode", 0);
        return p.getBoolean("text_fade", false) ? 1 : 0;
    }

    /** Text style for one place: prefix "" general, "n_" notifications, "np_" now playing, "lyr_" lyrics.
     *  A place that was never set copies the general style (what 3.12 used everywhere). */
    static Scenes.TextStyle style(SharedPreferences p, String prefix) {
        Scenes.TextStyle s = new Scenes.TextStyle();
        s.mode = p.contains(prefix + "text_mode") ? p.getInt(prefix + "text_mode", 0) : textMode(p);
        s.blinkMs = p.getInt(prefix + "blink_ms", p.getInt("blink_ms", 400));
        s.gapMs = p.getInt(prefix + "blink_gap", p.getInt("blink_gap", 150));
        s.blinkAll = p.getBoolean(prefix + "blink_all", p.getBoolean("blink_all", true));
        return s;
    }

    /** Now playing line templates (also the Lyrics fallback). */
    static String[] npTemplates(SharedPreferences p) {
        int n = p.getInt("np_lines", 2);
        String[] def = {"{albumartist} · {album}", "{title}", "{artist}"};
        String[] tpl = new String[n];
        for (int i = 0; i < n; i++) tpl[i] = p.getString("np_tpl" + i, def[i]).replace("\\u00b7", "·");
        return tpl;
    }

    // ---------------------------------------------------------------- fonts

    static final List<String> fontNames = new ArrayList<>();
    static final List<Typeface> fonts = new ArrayList<>();

    /** Loads the fonts once. */
    static synchronized void loadFonts() {
        if (!fonts.isEmpty()) return;
        add("Default", Typeface.DEFAULT);
        add("Sans bold", Typeface.DEFAULT_BOLD);
        add("Serif", Typeface.SERIF);
        add("Monospace", Typeface.MONOSPACE);
        add("Condensed", Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        for (String x : extraFonts) {   // K8b
            File f = new File(x);
            if (f.exists()) try { add(f.getName(), Typeface.createFromFile(f)); } catch (RuntimeException ignored) { }
        }
        for (String dir : new String[] {"/sdcard/Fonts", "/data/system/ponydroid/fonts", "/product/fonts"}) {
            File[] fs = new File(dir).listFiles((d, n) -> {
                String l = n.toLowerCase(Locale.ROOT);
                return l.endsWith(".ttf") || l.endsWith(".otf");
            });
            if (fs == null) continue;
            Arrays.sort(fs);
            for (File f : fs) {
                if (fontNames.contains(f.getName())) continue;   // K8b: no duplicates
                try { add(f.getName(), Typeface.createFromFile(f)); } catch (RuntimeException ignored) { }
            }
        }
    }

    /** Adds a font under a name. */
    private static void add(String n, Typeface t) { fontNames.add(n); fonts.add(t); }

    static final String[] extraFonts = {"/system/fonts/PonyPixel.ttf"};   // PonyDroidOS K8b: our own fonts in /system/fonts

    /** A font by its name, the default one when it is gone. */
    static Typeface font(String name) {
        loadFonts();
        int i = index(name);
        return fonts.get(i < 0 ? 0 : i);
    }

    /** Where a font is in the list. K10z: DotGothic16 is now PonyGothic16, the same letters with their dots on the grid. */
    static int index(String name) { return fontNames.indexOf("DotGothic16.ttf".equals(name) ? "PonyGothic16.ttf" : name); }

    /** Fonts drawn dot by dot. They have no bold of their own, and a made-up bold runs their letters together. */
    private static final List<String> DOTS = Arrays.asList("PonyGothic16.ttf", "PonyPixel.ttf", "Silkscreen.ttf", "VT323.ttf", "Doto.ttf");

    /** K10z: the bold version of a font; a dot font stays as it is. */
    static Typeface bold(Typeface tf) {
        int i = fonts.indexOf(tf);
        return i >= 0 && DOTS.contains(fontNames.get(i)) ? tf : Typeface.create(tf, Typeface.BOLD);
    }

    /** K10z: the nearest size at which a dot font keeps all its dots; 0 = too small for it, the default font reads better. */
    static float cleanSize(Typeface tf, float size) {
        int i = fonts.indexOf(tf);
        switch (i < 0 ? "" : fontNames.get(i)) {
            case "PonyGothic16.ttf": return size < 13 ? 0 : size >= 15 && size <= 20 ? 16 : size;
            case "PonyPixel.ttf": return size < 14 ? 0 : size >= 14 && size <= 18 ? 16 : size;
            case "VT323.ttf": return size < 13 ? 0 : size < 19 ? 16 : size;
            case "DSEG14-Classic.ttf": return size < 14 ? 0 : size;
            case "Silkscreen.ttf": return size > 8 && size < 12 ? 0 : size;
            case "Doto.ttf": return size >= 9 && size <= 12 ? 10 : size == 15 ? 16 : size >= 19 && size <= 23 ? 20 : size;
            default: return size;
        }
    }

    // ---------------------------------------------------------------- GIFs

    /** The translated name of a face, scene or style for the main screen; the name itself when there is no text for it. */
    static String label(String en) {
        android.content.res.Resources r = org.ponydroidos.t.Tr.res(); int id = r.getIdentifier("n_" + slug(en), "string", "org.ponydroidos.outerlab");
        return id == 0 ? en : r.getString(id);
    }
    /** label() for a whole list. */
    static String[] labels(String[] en) { String[] o = new String[en.length]; for (int i = 0; i < o.length; i++) o[i] = label(en[i]); return o; }
    /** "Garakei (Japanese)" becomes garakei_japanese, the name of its text. */
    static String slug(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", ""); }

    /** Whether a file is a GIF. */
    static boolean isGif(String n) { return n.toLowerCase(Locale.ROOT).endsWith(".gif"); }

    /** Parallel lists: label, path ("*" = everything). */
    static void gifFolders(List<String> names, List<String> paths) {
        names.add(org.ponydroidos.t.Tr.tr(R.string.all_stickers));
        paths.add("*");
        for (String root : GIF_ROOTS) addGifDirs(new File(root), root, 0, names, paths);
    }

    /** Looks for folders with GIFs, not too deep. */
    private static void addGifDirs(File d, String root, int depth, List<String> names, List<String> paths) {
        File[] kids = d.listFiles();
        if (kids == null || depth > 4) return;
        Arrays.sort(kids);
        boolean has = false;
        for (File k : kids) if (k.isFile() && isGif(k.getName())) { has = true; break; }
        if (has) {
            String rel = d.getPath().equals(root) ? "" : d.getPath().substring(root.length() + 1);
            names.add(new File(root).getName() + (rel.isEmpty() ? "" : "/" + rel));
            paths.add(d.getPath());
        }
        for (File k : kids) if (k.isDirectory()) addGifDirs(k, root, depth + 1, names, paths);
    }

    /** All GIFs in a folder. */
    static List<String> gifsIn(String dir) {
        List<String> out = new ArrayList<>();
        if ("*".equals(dir)) for (String root : GIF_ROOTS) collect(new File(root), out, 0, true);
        else collect(new File(dir), out, 0, false);
        return out;
    }

    /** Collects GIFs, also in the folders below if asked. */
    private static void collect(File d, List<String> out, int depth, boolean recurse) {
        File[] kids = d.listFiles();
        if (kids == null || depth > 4) return;
        Arrays.sort(kids);
        for (File k : kids) {
            if (k.isFile() && isGif(k.getName())) out.add(k.getPath());
            else if (recurse && k.isDirectory()) collect(k, out, depth + 1, true);
        }
    }

    // ---------------------------------------------------------------- csv ints

    /** Reads numbers with commas between them. */
    static List<Integer> ints(String csv) {
        List<Integer> r = new ArrayList<>();
        for (String s : csv.split(",")) {
            try { if (!s.trim().isEmpty()) r.add(Integer.parseInt(s.trim())); } catch (NumberFormatException ignored) { }
        }
        return r;
    }

    /** Writes them. */
    static String csv(List<Integer> l) {
        StringBuilder b = new StringBuilder();
        for (int i : l) { if (b.length() > 0) b.append(','); b.append(i); }
        return b.toString();
    }
}
