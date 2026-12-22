package org.ponydroidos.setup;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** System plumbing for Kisekae: overlays, crDroid's theme list, settings (AOSP and Lineage), props. Runs as uid system. */
final class Sys {
    static final String TAG = "Kisekae";
    static final String JSON_KEY = "theme_customization_overlay_packages";
    static final String CAT_ACCENT = "android.theme.customization.accent_color";
    static final String CAT_FONT = "android.theme.customization.font";
    static final String CAT_SHAPE = "android.theme.customization.adaptive_icon_shape";
    static final String CAT_SIGNAL = "android.theme.customization.signal_icon";
    static final String CAT_WIFI = "android.theme.customization.wifi_icon";
    static final String[] ICON_PACK_TARGETS = {"android", "systemui", "settings", "launcher", "themepicker"};
    static final String ICON_PACK_CAT = "android.theme.customization.icon_pack.";

    /** Only functions, nothing to make. */
    private Sys() { }

    // ------------------------------------------------------------ overlays
    static final class Ov {
        final String pkg, category;
        final boolean enabled;
        /** One overlay: a small package that changes how others look. */
        Ov(String p, String c, boolean e) { pkg = p; category = c; enabled = e; }
    }

    /** Android's overlay service. It isn't in the public API, hence the detour. */
    private static Object om() throws Exception {
        IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "overlay");
        return Class.forName("android.content.om.IOverlayManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
    }

    /** Every overlay on the phone. */
    @SuppressWarnings("unchecked")
    static List<Ov> overlays() {
        List<Ov> out = new ArrayList<>();
        try {
            Object om = om();
            Map<String, List<Object>> all = (Map<String, List<Object>>) om.getClass().getMethod("getAllOverlays", int.class).invoke(om, 0);
            for (List<Object> l : all.values()) for (Object oi : l) {
                String p = (String) oi.getClass().getField("packageName").get(oi);
                String c = (String) oi.getClass().getField("category").get(oi);
                boolean en = (Boolean) oi.getClass().getMethod("isEnabled").invoke(oi);
                out.add(new Ov(p, c, en));
            }
        } catch (Throwable e) { Log.e(TAG, "overlays", e); }
        return out;
    }

    /** All overlays of one kind. */
    static List<String> byCategory(List<Ov> all, String cat) {
        List<String> r = new ArrayList<>();
        for (Ov o : all) if (cat.equals(o.category)) r.add(o.pkg);
        Collections.sort(r);
        return r;
    }

    /** All overlays whose name starts like this. */
    static List<String> byPrefix(List<Ov> all, String prefix) {
        List<String> r = new ArrayList<>();
        for (Ov o : all) if (o.pkg.startsWith(prefix)) r.add(o.pkg);
        Collections.sort(r);
        return r;
    }

    /** Which of these is on, or null. */
    static String enabledOf(List<Ov> all, List<String> pkgs) {
        for (Ov o : all) if (o.enabled && pkgs.contains(o.pkg)) return o.pkg;
        return null;
    }

    /** Switches an overlay on or off. */
    static void setEnabled(String pkg, boolean on) {
        try { Object om = om(); om.getClass().getMethod("setEnabled", String.class, boolean.class, int.class).invoke(om, pkg, on, 0); }
        catch (Throwable e) { Log.w(TAG, "setEnabled " + pkg, e); }
    }

    /** Makes an overlay win over the others. */
    static void toTop(String pkg) {
        try { Object om = om(); om.getClass().getMethod("setHighestPriority", String.class, int.class).invoke(om, pkg, 0); }
        catch (Throwable e) { Log.w(TAG, "setHighestPriority " + pkg, e); }
    }

    /** Turn one overlay on and its siblings off (null = all off). Siblings are the list given. */
    static void pick(List<String> siblings, String pkg) {
        for (String s : siblings) if (!s.equals(pkg)) setEnabled(s, false);
        if (pkg != null) { setEnabled(pkg, true); toTop(pkg); }
    }

    // ------------------------------------------------------------ crDroid / SystemUI theme list
    /** Write a category into theme_customization_overlay_packages (null removes it). SystemUI re-applies the list. */
    static void themeJson(Context c, String category, String pkg) {
        try {
            ContentResolver cr = c.getContentResolver();
            String s = Settings.Secure.getString(cr, JSON_KEY);
            JSONObject j = s == null || s.isEmpty() ? new JSONObject() : new JSONObject(s);
            if (pkg == null) j.remove(category); else j.put(category, pkg);
            j.put("_applied_timestamp", System.currentTimeMillis());
            Settings.Secure.putString(cr, JSON_KEY, j.toString());
        } catch (Throwable e) { Log.e(TAG, "theme json " + category, e); }
    }

    /** A crDroid-managed category: the theme list plus a direct switch, so it holds whoever reads it. */
    static void pickManaged(Context c, List<String> siblings, String category, String pkg) {
        themeJson(c, category, pkg);
        pick(siblings, pkg);
    }

    // ------------------------------------------------------------ settings
    static int sys(Context c, String k, int def) { return Settings.System.getInt(c.getContentResolver(), k, def); }
    /** Stores a number in Android's settings. */
    static void sysPut(Context c, String k, int v) {
        try { Settings.System.putInt(c.getContentResolver(), k, v); } catch (Throwable e) { Log.e(TAG, "system " + k, e); }
    }
    /** Reads a text from Android's settings. */
    static String sysStr(Context c, String k) { return Settings.System.getString(c.getContentResolver(), k); }
    /** Stores a text in Android's settings. */
    static void sysStrPut(Context c, String k, String v) {
        try { Settings.System.putString(c.getContentResolver(), k, v); } catch (Throwable e) { Log.e(TAG, "system " + k, e); }
    }

    private static final Uri LINEAGE = Uri.parse("content://lineagesettings");
    /** LineageSettings.System, through its provider (status_bar_clock, status_bar_am_pm...). */
    static int lineage(Context c, String k, int def) {
        try {
            Bundle b = c.getContentResolver().call(LINEAGE, "GET_system", k, null);
            String v = b == null ? null : b.getString("value");
            return v == null ? def : Integer.parseInt(v);
        } catch (Throwable e) { return def; }
    }
    /** Stores a number in Lineage's own settings, which are kept apart from Android's. */
    static void lineagePut(Context c, String k, int v) {
        try {
            Bundle a = new Bundle(); a.putString("value", Integer.toString(v));
            c.getContentResolver().call(LINEAGE, "PUT_system", k, a);
        } catch (Throwable e) { Log.e(TAG, "lineage " + k, e); }
    }

    /** The same, for settings that count for the whole phone. */
    static void lineageGlobalPut(Context c, String k, int v) {
        try {
            Bundle a = new Bundle(); a.putString("value", Integer.toString(v));
            c.getContentResolver().call(LINEAGE, "PUT_global", k, a);
        } catch (Throwable e) { Log.e(TAG, "lineage global " + k, e); }
    }

    /** SystemUI caches status bar icons and does not reload them on an overlay change; restart it (it is persistent). */
    static void restartSystemUI(Context c) {
        try {
            Object am = c.getSystemService(Context.ACTIVITY_SERVICE);
            am.getClass().getMethod("forceStopPackage", String.class).invoke(am, "com.android.systemui");
        } catch (Throwable e) { Log.e(TAG, "restart SystemUI", e); }
    }

    // ------------------------------------------------------------ display size (what Settings and developer options use)
    private static Object wm() throws Exception {
        return Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null);
    }
    /** The size of things as the phone came. */
    static int initialDensity() {
        try { Object w = wm(); return (Integer) w.getClass().getMethod("getInitialDisplayDensity", int.class).invoke(w, 0); }
        catch (Throwable e) { return 240; }
    }
    /** The size of things as set now. */
    static int density() {
        try { Object w = wm(); return (Integer) w.getClass().getMethod("getBaseDisplayDensity", int.class).invoke(w, 0); }
        catch (Throwable e) { return initialDensity(); }
    }
    /** Changes the size of things; the original one clears the setting instead. */
    static void setDensity(int dpi) {
        try {
            Object w = wm();
            if (dpi <= 0 || dpi == initialDensity())
                w.getClass().getMethod("clearForcedDisplayDensityForUser", int.class, int.class).invoke(w, 0, -2);
            else
                w.getClass().getMethod("setForcedDisplayDensityForUser", int.class, int.class, int.class).invoke(w, 0, dpi, -2);
        } catch (Throwable e) { Log.e(TAG, "density " + dpi, e); }
    }
    /** The size of letters. */
    static float fontScale(Context c) {
        return Settings.System.getFloat(c.getContentResolver(), Settings.System.FONT_SCALE, 1f);
    }
    /** Changes the size of letters. */
    static void fontScale(Context c, float f) {
        try { Settings.System.putFloat(c.getContentResolver(), Settings.System.FONT_SCALE, f); } catch (Throwable e) { Log.e(TAG, "font scale", e); }
    }

    // ------------------------------------------------------------ misc
    static boolean installed(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; } catch (Throwable e) { return false; }
    }

    /** The name of an app or overlay. */
    static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence l = pm.getApplicationLabel(ai);
            if (l != null && l.length() > 0 && !l.toString().equals(pkg)) return l.toString();
        } catch (Throwable ignored) { }
        String s = pkg.substring(pkg.lastIndexOf('.') + 1).replace('_', ' ');
        return s.isEmpty() ? pkg : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Reads a system property. */
    static String prop(String k, String def) {
        try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, k, def);
            return v == null || v.isEmpty() ? def : v;
        } catch (Throwable e) { return def; }
    }
    /** Sets a system property. */
    static void setProp(String k, String v) {
        try { Class.forName("android.os.SystemProperties").getMethod("set", String.class, String.class).invoke(null, k, v); }
        catch (Throwable e) { Log.e(TAG, "setprop " + k, e); }
    }

    /** Dark mode: on, off or by the clock. */
    static int nightMode(Context c) {
        try { return ((android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE)).getNightMode(); }
        catch (Throwable e) { return 1; }
    }
    /** Changes dark mode. */
    static void nightMode(Context c, int m) {
        try { ((android.app.UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE)).setNightMode(m); }
        catch (Throwable e) { Log.e(TAG, "night mode", e); }
    }

}
