// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.provider.Settings;
import android.util.DisplayMetrics;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** Ponyfetch: facts about the phone next to a picture, like fastfetch in a terminal. Drawn by the same board as Pony Conky. */
public final class Fetch extends Conky {
    /** The pictures that come with it, and "own" for the user's. */
    static final String[] ARTS = {"pony", "droid", "own"};
    static final int[] ART_NAMES = {R.string.p_pony, R.string.p_droid, R.string.p_own};
    /** The address of a picture. */
    static Uri picture(Context c, int id, String art) { return art.equals("own") ? own(c, id) : Uri.parse("content://org.ponydroidos.widgets.conky/art/" + art); }
    /** One of our pictures as a file, copied out of the app the first time and after it changed. */
    static synchronized File file(Context c, String art) throws FileNotFoundException {
        String asset = art.equals("pony") ? "logo.png" : art.equals("droid") ? "droid.gif" : null; if (asset == null) throw new FileNotFoundException(); File f = new File(c.getFilesDir(), asset), n = new File(c.getFilesDir(), "new-" + asset);
        try (InputStream i = c.getAssets().open(asset)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] q = new byte[16384]; int l; if (f.exists() && f.length() == i.available()) return f;
            while ((l = i.read(q)) > 0) b.write(q, 0, l); try (FileOutputStream o = new FileOutputStream(n)) { b.writeTo(o); } if (!n.renameTo(f)) throw new IOException("rename"); return f;
        } catch (IOException e) { android.util.Log.w("PonyConky", asset, e); throw new FileNotFoundException(); }
    }
    /** What stays the same while the phone runs. The home screen gets it as words of the theme and doesn't have to look anything up. */
    static String facts(Context c, String theme) {
        StringBuilder b = new StringBuilder();
        if (theme.contains("{who}")) b.append("\nset who ").append(who(c));
        if (theme.contains("{chip}")) b.append("\nset chip Qualcomm 215 (").append(Runtime.getRuntime().availableProcessors()).append(')');
        if (theme.contains("{screen}")) { DisplayMetrics d = new DisplayMetrics(); c.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(0).getRealMetrics(d); b.append("\nset screen ").append(Math.min(d.widthPixels, d.heightPixels)).append('x').append(Math.max(d.widthPixels, d.heightPixels)); }
        if (theme.contains("{packages}")) { int all = 0, own = 0; for (ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) { all++; if ((a.flags & ApplicationInfo.FLAG_SYSTEM) == 0) own++; } b.append("\nset packages ").append(all).append(" (+").append(own).append(')'); }
        if (theme.contains("{theme}")) b.append("\nset theme ").append(look(c));
        return b.toString();
    }
    /** The name in the first line, name@phone unless the user typed something else. */
    static String who(Context c) { String s = ConkyThemes.prefs(c).getString("who", ""); return s.isEmpty() ? "pony@" + android.os.Build.MODEL.toLowerCase(Locale.ROOT) : s; }
    /** The theme applied in Kisekae: a16 is the one of Android 1.6. */
    private static String look(Context c) { String s = Settings.System.getString(c.getContentResolver(), "pony_theme"); return s == null || s.isEmpty() ? "Android 11" : s.matches("a\\d{2}") ? "Android " + s.charAt(1) + "." + s.charAt(2) : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1); }
}
