package org.ponydroidos.setup;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.util.Log;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** K10d: third-party icon packs (the ADW / Nova / Go format: an appfilter.xml that maps
 *  ComponentInfo{package/activity} to a drawable). Kisekae > App icons lists the installed ones; picking one copies its
 *  icons once into /data/ponyicons/x_<pack>/ as PNGs, which android.content.pm.PonyIcons already reads. So apps
 *  pay nothing at runtime, and apps the pack doesn't cover keep their own icon. */
final class IconPacks {
    private static final String TAG = "PonyIconPacks";
    static final String DIR = "/data/ponyicons/";
    private static final String[] ACTIONS = {"org.adw.launcher.THEMES", "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME", "com.gau.go.launcherex.theme", "com.anddoes.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK"};
    private static final int PX = 144;   // 48 dp at xxhdpi: sharp on this hdpi screen, small on disk

    /** A folder name for an icon pack, made from its package. */
    static String id(String pkg) {
        String s = "x_" + pkg.toLowerCase().replaceAll("[^a-z0-9]", "_");
        return s.length() > 80 ? s.substring(0, 80) : s;
    }

    /** package -> label of every installed icon pack */
    static Map<String, String> installed(Context c) {
        Map<String, String> m = new LinkedHashMap<>();
        PackageManager pm = c.getPackageManager();
        for (String a : ACTIONS) {
            try {
                for (ResolveInfo r : pm.queryIntentActivities(new Intent(a), PackageManager.MATCH_DISABLED_COMPONENTS)) {
                    String p = r.activityInfo.packageName;
                    if (!m.containsKey(p)) m.put(p, String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm)));
                }
            } catch (Throwable ignored) { }
        }
        return m;
    }

    /** the pack's appfilter: "package/class" (and "package" for its first entry) -> drawable name */
    static Map<String, String> filter(Context pack) {
        Map<String, String> m = new HashMap<>();
        XmlPullParser x = null; InputStream in = null;
        try {
            Resources r = pack.getResources();
            int id = r.getIdentifier("appfilter", "xml", pack.getPackageName());
            if (id != 0) x = r.getXml(id);
            else {
                in = pack.getAssets().open("appfilter.xml");
                x = XmlPullParserFactory.newInstance().newPullParser();
                x.setInput(in, null);
            }
            for (int e = x.getEventType(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
                if (e != XmlPullParser.START_TAG || !"item".equals(x.getName())) continue;
                String comp = x.getAttributeValue(null, "component"), d = x.getAttributeValue(null, "drawable");
                if (comp == null || d == null || !comp.startsWith("ComponentInfo{") || !comp.endsWith("}")) continue;
                String[] pc = comp.substring(14, comp.length() - 1).split("/");
                if (pc.length != 2 || pc[0].isEmpty()) continue;
                String cls = pc[1].startsWith(".") ? pc[0] + pc[1] : pc[1];
                m.putIfAbsent(pc[0] + "/" + cls, d);
                m.putIfAbsent(pc[0], d);
            }
        } catch (Throwable e) {
            Log.w(TAG, "appfilter of " + pack.getPackageName() + ": " + e);
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
        return m;
    }

    /** A picture from an icon pack. */
    static Drawable drawable(Context pack, String name) {
        try {
            Resources r = pack.getResources();
            int id = r.getIdentifier(name, "drawable", pack.getPackageName());
            if (id == 0) id = r.getIdentifier(name, "mipmap", pack.getPackageName());
            return id == 0 ? null : r.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXHIGH, null);
        } catch (Throwable e) { return null; }
    }

    /** the pack's icon for each of these packages, for the Kisekae preview */
    static List<Drawable> preview(Context c, String packPkg, String[] pkgs) {
        List<Drawable> l = new ArrayList<>();
        try {
            Context pack = c.createPackageContext(packPkg, 0);
            Map<String, String> f = filter(pack);
            for (String p : pkgs) {
                String n = f.get(p);
                Drawable d = n == null ? null : drawable(pack, n);
                if (d != null) l.add(d);
            }
        } catch (Throwable ignored) { }
        return l;
    }

    /** copies the icons of every launchable app the pack covers; returns how many (0 = nothing, the old copy stays) */
    static int extract(Context c, String packPkg) {
        final File out = new File(DIR + id(packPkg)), tmp = new File(DIR + "." + id(packPkg) + ".new");
        int n = 0;
        try {
            Context pack = c.createPackageContext(packPkg, 0);
            Map<String, String> f = filter(pack);
            if (f.isEmpty()) return 0;
            wipe(tmp); tmp.mkdirs();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            Map<String, Boolean> pkgDone = new HashMap<>();
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(main, PackageManager.MATCH_ALL)) {
                String p = r.activityInfo.packageName, cls = r.activityInfo.name;
                String pf = fileName(p), cf = fileName(cls);
                String exact = f.get(p + "/" + cls), any = f.get(p);
                if (cf != null && exact != null && save(pack, exact, new File(tmp, cf + ".png"))) n++;   // per activity
                if (pf != null && !pkgDone.containsKey(p) && (any != null || exact != null)
                        && save(pack, exact != null ? exact : any, new File(tmp, pf + ".png"))) { pkgDone.put(p, true); n++; }
            }
            if (n == 0) { wipe(tmp); return 0; }
            wipe(out);
            if (!tmp.renameTo(out)) { wipe(tmp); return 0; }
            for (File x : new File[]{out}) { x.setReadable(true, false); x.setExecutable(true, false); }
            File[] fs = out.listFiles();
            if (fs != null) for (File x : fs) x.setReadable(true, false);
        } catch (Throwable e) {
            Log.w(TAG, "extract " + packPkg, e);
            wipe(tmp);
            return 0;
        }
        Log.i(TAG, packPkg + ": " + n + " icons");
        return n;
    }

    /** Component names become file names under /data/ponyicons; reject anything that is not a plain name. */
    private static String fileName(String s) {
        if (s == null || s.isEmpty() || s.length() > 200 || s.contains("..")) return null;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (!(ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z' || ch >= '0' && ch <= '9' || ch == '.' || ch == '_' || ch == '$')) return null;
        }
        return s;
    }

    /** Stores one icon as a file, so the pack itself needn't be loaded any more. */
    private static boolean save(Context pack, String name, File to) {
        Drawable d = drawable(pack, name);
        if (d == null) return false;
        try (FileOutputStream o = new FileOutputStream(to)) {
            Bitmap b = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, PX, PX);
            d.draw(new Canvas(b));
            return b.compress(Bitmap.CompressFormat.PNG, 100, o);
        } catch (Throwable e) { return false; }
    }

    /** Deletes a folder and what is in it. */
    static void wipe(File f) {
        File[] fs = f.listFiles();
        if (fs != null) for (File x : fs) x.delete();
        f.delete();
    }
}
