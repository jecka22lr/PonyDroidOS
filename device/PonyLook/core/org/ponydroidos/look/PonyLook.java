// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.app.ActionBar;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.provider.Settings;

import java.io.File;
import java.util.Properties;

/**
 * The one look all our screens share: flat bars, plain rows, thin lines, as on the i-mode phones of 2009.
 * A theme is a folder: theme.txt with its colours, and its pictures. It brings colours and pictures; shapes and behaviour never change.
 * install() dresses every screen of an app; the sizes are in res/values/pony_look.xml.
 */
public final class PonyLook {
    public static final String THEME = "pony_theme", COLOURS = "pony_colours";
    /** Where themes are: the ones people brought themselves, then ours. */
    public static final String[] PLACES = {"/data/ponythemes/", "/product/media/ponythemes/"};
    public final int accent, text, dim, bg, barText, sel;
    public final boolean light;
    /** Corner size of small plates, 0 = square, 1 = round. */
    public final float round = 0.15f;
    final float d;
    private final int bar;
    private final Theme t; private final Properties own = new Properties();

    /** The theme that is on. */
    public PonyLook(Context c) { this(c, theme(c), Settings.System.getString(c.getContentResolver(), COLOURS)); }
    /** Any other theme, to show it in a list. */
    public PonyLook(Context c, String id) { this(c, id, null); }
    /** With people's own colours in place of the theme's: "accent=2F7FD8,sel=BFE0FF,bar=E2ECF6", any of them. */
    private PonyLook(Context c, String id, String colours) {
        if (colours != null) for (String s : colours.split(",")) { String[] p = s.split("=", 2); if (p.length == 2) own.put(p[0], p[1]); }
        d = c.getResources().getDisplayMetrics().density; t = Theme.of(id);
        TypedArray a = c.obtainStyledAttributes(new int[]{android.R.attr.colorAccent}); int mark = colour("accent", a.getColor(0, 0xFF607D8B) | 0xFF000000); a.recycle();
        light = t.light(); text = light ? 0xFF14181E : 0xFFFFFFFF; dim = light ? 0xFF59616E : 0xFFBEBEBE; bg = light ? 0xFFFFFFFF : 0xFF000000;
        bar = colour("bar", light ? 0xFFE6EAF0 : 0xFF141619); barText = colour("barText", text); // people's own colours never hide the cursor or the text on it
        accent = own.containsKey("accent") && Math.abs(Color.luminance(mark) - Color.luminance(bg)) < .35f ? mix(mark, text, .35f) : mark;
        int row = colour("sel", mix(bg, accent, .5f)); sel = own.containsKey("sel") && on(row) != on(bg) ? mix(bg, row, .35f) : row;
    }

    /** The name of the theme that is on. */
    public static String theme(Context c) { String s = Settings.System.getString(c.getContentResolver(), THEME); return s == null ? "" : s; }
    /** Changes when a screen has to be made again: with the theme or people's own colours. */
    public static String worn(Context c) { return theme(c) + "/" + Settings.System.getString(c.getContentResolver(), COLOURS); }
    /** One of the theme's own colours, for what only one screen has. */
    public int colour(String key, int none) {
        if (own.containsKey(key)) return Theme.colour(own, key, none);
        if (key.equals("barText") && own.containsKey("bar")) return on(bar);
        if (key.equals("inkOn") && own.containsKey("sel")) return on(sel);
        return Theme.colour(t.p, key, none);
    }
    /** A text of the theme, null when it has none. */
    public String word(String key) { return t.p.getProperty(key); }
    /** One of the theme's pictures, null when it has none. Never kept here: whoever shows it holds it. */
    public Bitmap picture(String name) { return picture(name, null); }
    public Bitmap picture(String name, BitmapFactory.Options o) {
        if (t.dir == null || name == null) return null;
        String art = word("art"), dir = art == null || name.equals("back.jpg") ? t.dir : PLACES[1] + art;   // "art": the theme it has its icons from
        return BitmapFactory.decodeFile(dir + "/" + name, o);
    }

    /** The name of an app's picture in a theme, null for one we have none for. */
    public static String art(String pkg, String cls) {
        if (cls != null && (cls.contains("PonyGallery") || cls.endsWith("PonyAlbums"))) return "prints";
        switch (pkg) {
            case "org.ponydroidos.phone": return "phone";
            case "org.ponydroidos.contacts": return "book";
            case "org.ponydroidos.messages": return "mail";
            case "org.lineageos.jelly": return "globe";
            case "org.ponydroidos.camera": return "cam";
            case "org.ponydroidos.music": return "music";
            case "org.ponydroidos.calendar": return "cal";
            case "org.ponydroidos.clock": return "clock";
            case "org.ponydroidos.files": return "folder";
            case "com.android.settings": return "gears";
            case "org.ponydroidos.menu": return "tools";
            case "org.ponydroidos.recorder": return "mic";
            case "org.ponydroidos.calculator": return "calc";
            case "org.ponydroidos.equestrian": return "t9";
            case "org.ponydroidos.apps": return "down";
            case "org.ponydroidos.setup": return "dress";
            default: return null;
        }
    }
    /** The same for any app: one we don't know gets the picture for what it does, so all of a list belongs together. */
    public static String art(android.content.pm.ApplicationInfo a, String cls) {
        String s = art(a.packageName, cls); if (s != null) return s;
        switch (a.category) {
            case android.content.pm.ApplicationInfo.CATEGORY_AUDIO: return "note";
            case android.content.pm.ApplicationInfo.CATEGORY_VIDEO: return "tv";
            case android.content.pm.ApplicationInfo.CATEGORY_IMAGE: return "prints";
            case android.content.pm.ApplicationInfo.CATEGORY_SOCIAL: return "person";
            case android.content.pm.ApplicationInfo.CATEGORY_NEWS: return "pages";
            case android.content.pm.ApplicationInfo.CATEGORY_MAPS: return "pin";
            case android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY: return "data";
            default: return "apps";
        }
    }

    /** A folder with theme.txt in it. */
    private static final class Theme {
        private static volatile Theme last;
        final String id, dir; final Properties p = new Properties(); private final long when;
        private Theme(String id, File f) {
            this.id = id; dir = f == null ? null : f.getParent(); when = f == null ? 0 : f.lastModified();
            if (f != null) try (java.io.Reader r = new java.io.FileReader(f)) { p.load(r); } catch (java.io.IOException | IllegalArgumentException e) { android.util.Log.w("PonyLook", id, e); }
        }
        static Theme of(String id) {
            File f = null; if (id.matches("[a-z0-9_]+")) for (String s : PLACES) if (f == null && new File(s + id + "/theme.txt").canRead()) f = new File(s + id + "/theme.txt");
            Theme t = last; if (t == null || !t.id.equals(id) || t.when != (f == null ? 0 : f.lastModified())) last = t = new Theme(id, f); return t;
        }
        boolean light() { return "1".equals(p.getProperty("light")); }
        static int colour(Properties p, String k, int none) { try { return (int) Long.parseLong(p.getProperty(k, "-"), 16) | 0xFF000000; } catch (NumberFormatException e) { return none; } }
    }

    /** Behind every screen of ours: the theme's own picture, so faint that text stays clear. A sixteenth of the size, which also makes it soft. */
    public Drawable wash(Context c) {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 16; o.inMutable = true; Bitmap b = picture("back.jpg", o); if (b == null) return new ColorDrawable(bg);
        new Canvas(b).drawColor(bg & 0xFFFFFF | (light ? 0xD4 : 0xC0) << 24); return new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
    }

    // ---- the bars

    /** Behind a title or a row of tabs. */
    public Drawable titleBar() { return new Bar(bar, accent, 2 * d, false); }
    /** The title bar of a page. */
    public android.widget.TextView heading(Context c, CharSequence s) {
        android.widget.TextView t = new android.widget.TextView(c); t.setText(s); t.setTextSize(19); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setTextColor(barText); t.setSingleLine();
        t.setBackground(titleBar()); t.setGravity(android.view.Gravity.CENTER_VERTICAL); t.setPadding(Math.round(11 * d), 0, Math.round(11 * d), 0); t.setHeight(Math.round(34 * d)); return sign(t);
    }
    /** Puts the app's picture before its title. */
    public android.widget.TextView sign(android.widget.TextView t) {
        Drawable p = sign(t.getContext()); t.setCompoundDrawablesRelative(p, null, null, null); t.setCompoundDrawablePadding(Math.round(7 * d)); return t;
    }
    private Drawable sign(Context c) {
        String a = art(c.getPackageName(), c.getClass().getName()); Bitmap b = a == null ? null : picture("l_" + a + ".webp"); if (b == null) return null;
        Drawable p = new android.graphics.drawable.BitmapDrawable(c.getResources(), b); p.setBounds(0, 0, Math.round(23 * d), Math.round(23 * d)); return p;
    }
    /** Around the number that opens a row. */
    public Drawable number() { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(3 * d); g.setStroke(Math.round(1.4f * d), text); return g; }
    /** Behind large figures: a small display in the colour of the bars. */
    public Drawable display() { GradientDrawable g = new GradientDrawable(); g.setColor(bar); g.setCornerRadius(8 * d); g.setStroke(Math.round(d), mix(bar, barText, .3f)); return g; }
    /** Behind the key names at the bottom. */
    public Drawable keyBar() { return new Bar(bar, mix(bar, barText, .25f), d, true); }
    /** The text on keyBar(). */
    public int keyText() { return barText; }
    /** What marks the row the d-pad is on. */
    public Drawable selected() { GradientDrawable g = new GradientDrawable(); g.setColor(sel); g.setCornerRadius(6 * d); g.setStroke(Math.round(2 * d), mix(accent, text, .35f)); return g; }
    /** Text on selected(). */
    public int selectedText() { return on(sel); }
    /** Behind the name of a section, that name, and the small text at the end of a row. */
    public int section() { return mix(bg, bar, light ? .35f : .8f); }
    public int sectionText() { return own.containsKey("bar") ? on(section()) : mix(barText, section(), .1f); }
    public int valueText() { return own.containsKey("bar") ? text : mix(barText, bg, .08f); }
    /** For ListView.setSelector and as the background of rows that take the focus. */
    public Drawable selector() {
        StateListDrawable s = new StateListDrawable();
        for (int st : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused, android.R.attr.state_selected}) s.addState(new int[]{st}, selected());
        s.addState(new int[0], new ColorDrawable(0));
        return s;
    }
    /** The thin line between rows. */
    public int line() { return mix(bg, text, .18f); }

    // ---- surfaces: rows and cards, buttons, tiles, tabs, text fields

    public static final int CARD = 0, BUTTON = 1, TILE = 2, TAB = 3, FIELD = 4;
    /** Behind a whole screen that paints itself. */
    public int screen() { return bg; }
    /** Text straight on the background of a screen. */
    public int screenText() { return text; }

    private int fill(int what, boolean lit, boolean on) { return what == FIELD ? mix(bg, text, light ? 0 : .09f) : lit ? accent : on ? sel : mix(bg, text, light ? .06f : .13f); }
    /** lit = switched on, on = the d-pad is on it. */
    public Drawable plate(int what, boolean lit, boolean on) {
        if (what == TAB && !lit) return new ColorDrawable(0);
        GradientDrawable g = new GradientDrawable(); g.setColor(fill(what, lit, on)); g.setCornerRadius(what == TAB ? 0 : 5 * d);
        if (what != TAB) g.setStroke(Math.round((on ? 2 : 1) * d), on ? lit ? text : accent : mix(bg, text, .3f));
        return g;
    }
    /** The text or icon on a plate. */
    public int onPlate(int what, boolean lit, boolean on) { return what == TAB && !lit ? barText : what == FIELD || !lit && !on ? text : on(fill(what, lit, on)); }
    /** For the small second line of a list: dim, but as clear as the first one where the highlight is behind it. */
    public android.content.res.ColorStateList soft() { return new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_selected}, {}}, new int[]{text, dim}); }
    /** The second line on a plate, still readable when it is highlighted. */
    public int dimOnPlate(int what, boolean lit, boolean on) { return mix(onPlate(what, lit, on), what == TAB && !lit ? bar : fill(what, lit, on), on ? .12f : .32f); }
    /** For a Button or EditText. */
    public Drawable plates(int what) {
        StateListDrawable s = new StateListDrawable();
        for (int st : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused}) s.addState(new int[]{st}, plate(what, false, true));
        s.addState(new int[0], plate(what, false, false)); return s;
    }
    /** Text colours that go with plates(). */
    public android.content.res.ColorStateList plateText(int what) {
        return new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}}, new int[]{onPlate(what, false, true), onPlate(what, false, true), onPlate(what, false, false)});
    }

    /** Something between two colours; 0 is the first, 1 the second. */
    public static int mix(int a, int b, float f) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }
    /** Black or white, whichever reads better on c. */
    public static int on(int c) { return Color.luminance(c) > .3f ? 0xFF000000 : 0xFFFFFFFF; }

    /** One colour with a line along one edge. */
    private static final class Bar extends Drawable {
        private final Paint p = new Paint(); private final int fill, line; private final float h; private final boolean top;
        Bar(int fill, int line, float h, boolean top) { this.fill = fill; this.line = line; this.h = h; this.top = top; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); p.setColor(fill); c.drawRect(b, p); p.setColor(line);
            if (top) c.drawRect(b.left, b.top, b.right, b.top + h, p); else c.drawRect(b.left, b.bottom - h, b.right, b.bottom, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    // ---- dressing the screens

    /** Call once from Application.onCreate. */
    public static void install(Application app) { app.registerActivityLifecycleCallbacks(new Dresser()); }

    /** Dresses every screen of an app in the theme, and starts it again when the theme changed meanwhile. */
    private static final class Dresser implements Application.ActivityLifecycleCallbacks {
        private final java.util.WeakHashMap<Activity, String> worn = new java.util.WeakHashMap<>();

        /** Before the screen is built, so everything it creates already has the colours. */
        @Override public void onActivityPreCreated(Activity a, Bundle b) {
            worn.put(a, worn(a));
            TypedArray t = a.obtainStyledAttributes(new int[]{android.R.attr.windowIsFloating, android.R.attr.windowNoDisplay, android.R.attr.windowIsTranslucent, android.R.attr.windowNoTitle, android.R.attr.windowFullscreen});
            boolean skip = t.getBoolean(0, false) || t.getBoolean(1, false) || t.getBoolean(2, false), bare = t.getBoolean(3, false), full = t.getBoolean(4, false); t.recycle();
            if (skip) return;
            boolean light = Theme.of(theme(a)).light();
            a.getTheme().applyStyle(light ? bare ? android.R.style.Theme_DeviceDefault_Light_NoActionBar : android.R.style.Theme_DeviceDefault_Light_DarkActionBar : bare ? android.R.style.Theme_DeviceDefault_NoActionBar : android.R.style.Theme_DeviceDefault, true);
            int s = a.getResources().getIdentifier(light ? "PonyLook.Light" : "PonyLook.Keitai", "style", a.getPackageName());
            if (s != 0) a.getTheme().applyStyle(s, true);
            a.getWindow().setBackgroundDrawable(new PonyLook(a).wash(a));
            if (full) a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);   // the style above took it away
        }
        /** The title bar is there only after the screen was made. */
        @Override public void onActivityPostCreated(Activity a, Bundle b) {
            ActionBar bar = a.getActionBar(); if (bar == null) return;
            PonyLook k = new PonyLook(a); bar.setBackgroundDrawable(k.titleBar()); bar.setElevation(0);
            android.view.View v = a.findViewById(a.getResources().getIdentifier("action_bar", "id", "android"));
            if (v instanceof android.widget.Toolbar) { android.widget.Toolbar t = (android.widget.Toolbar) v; t.setTitleTextColor(k.barText); t.setSubtitleTextColor(k.barText); if (t.getNavigationIcon() != null) t.getNavigationIcon().setTint(k.barText); if (t.getOverflowIcon() != null) t.getOverflowIcon().setTint(k.barText);
                Drawable p = k.sign(a); if (p != null) { android.graphics.drawable.LayerDrawable l = new android.graphics.drawable.LayerDrawable(new Drawable[]{p}); int s = Math.round(23 * k.d); l.setLayerSize(0, s, s); l.setLayerInsetEnd(0, s / 4); t.setLogo(l); } }
        }
        /** The theme was changed in Settings while the app was open. */
        @Override public void onActivityStarted(Activity a) { String w = worn.get(a); if (w != null && !w.equals(worn(a))) a.recreate(); }
        /** Not needed. */
        @Override public void onActivityCreated(Activity a, Bundle b) { }
        /** Not needed. */
        @Override public void onActivityResumed(Activity a) { }
        /** Not needed. */
        @Override public void onActivityPaused(Activity a) { }
        /** Not needed. */
        @Override public void onActivityStopped(Activity a) { }
        /** Not needed. */
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
        /** The screen is gone, so its theme needn't be remembered. */
        @Override public void onActivityDestroyed(Activity a) { worn.remove(a); }
    }
}
