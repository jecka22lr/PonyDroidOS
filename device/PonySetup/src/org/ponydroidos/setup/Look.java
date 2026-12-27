// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.setup;

import android.app.ActivityManager;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.util.Log;

import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Puts themes and wallpapers on. A theme is a folder (see PonyLook); its accent and its battery and signal marks are overlays with its name, for what Android draws itself. */
final class Look {
    static final String TAG = "PonyThemes", FIRST = "sh06a", OFF = "off", WALLS = "/product/media/wallpapers/pony/", HOME = "org.ponydroidos.menu";
    private static final String ACCENT = "org.ponydroidos.accent.", WALL_ID = "pony_wall_id", SOUNDS = "pony_sounds_2009", SILENT = "/system/media/audio/ui/kc_silence", LID = "/system/media/audio/ui/kc_lid_open.mp3";
    private Look() { }

    /** All themes on the phone: none, the first one, ours by name, then the ones people brought. */
    static List<String> themes() {
        List<String> l = new ArrayList<>();
        for (int i = PonyLook.PLACES.length - 1; i >= 0; i--) {
            String[] all = new File(PonyLook.PLACES[i]).list(); if (all == null) continue; java.util.Arrays.sort(all);
            for (String s : all) if (!l.contains(s) && new File(PonyLook.PLACES[i] + s + "/theme.txt").exists()) l.add(FIRST.equals(s) ? 0 : l.size(), s);
        }
        if (l.remove(OFF)) l.add(0, OFF);
        return l;
    }

    /** The wallpaper goes first, as only that can go wrong; the name is stored last, so a theme that stopped halfway doesn't count. */
    static boolean putOn(Context c, String id) {
        PonyLook k = new PonyLook(c, id); if (k.word("name") == null) return false;
        String wall = new File(WALLS + id + ".jpg").exists() ? id : k.word("wall"); boolean keep = (OFF.equals(id) || OFF.equals(PonyLook.theme(c))) && own(c);   // switching themes off and on leaves a photo of one's own alone
        if (wall != null && !keep && !wallpaper(c, wall)) return false;
        List<Sys.Ov> all = Sys.overlays();
        if (Sys.installed(c, ACCENT + id)) Sys.pickManaged(c, Sys.byCategory(all, Sys.CAT_ACCENT), Sys.CAT_ACCENT, ACCENT + id);
        Sys.nightMode(c, k.light ? 1 : 2);
        if (OFF.equals(id)) Sys.sysStrPut(c, "pony_theme_last", PonyLook.theme(c)); Sys.sysStrPut(c, PonyLook.THEME, id); colours(c); return true;
    }

    /** Tells everything that is not made of our screens which colours are on. */
    static void colours(Context c) { PonyLook k = new PonyLook(c); guide(c, k); Sys.setProp("persist.sys.ponydroidos.focus_color", String.format("%06X", k.sel & 0xFFFFFF)); fresh(c); }

    /** The standby screen once could have a wallpaper of its own that nothing replaced: it goes, once. */
    static void standby(Context c) {
        if (Sys.sys(c, "pony_lock_wall", 0) == 1) return;
        try { WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_LOCK); Sys.sysPut(c, "pony_lock_wall", 1); } catch (IOException | RuntimeException e) { Log.w(TAG, "standby wallpaper", e); }
    }

    /** The colours of the key guide, which the system draws. */
    static void guide(Context c, PonyLook k) { Sys.sysStrPut(c, "pony_bar", String.format("%06X,%06X", k.colour("bar", 0xE6EAF0) & 0xFFFFFF, k.barText & 0xFFFFFF)); }

    /** One of our photos. The number Android gives it tells it from one people chose themselves. */
    static boolean wallpaper(Context c, String name) {
        try (FileInputStream in = new FileInputStream(WALLS + name + ".jpg")) {
            int n = WallpaperManager.getInstance(c).setStream(in, null, true, WallpaperManager.FLAG_SYSTEM); Sys.sysPut(c, WALL_ID, n); Sys.sysStrPut(c, "pony_wall", name); return n > 0;
        } catch (IOException | RuntimeException e) { Log.e(TAG, "wallpaper " + name, e); return false; }
    }
    /** Whether the wallpaper is one someone chose: a photo, a live one, anything we didn't put there. */
    static boolean own(Context c) {
        try {
            WallpaperManager m = WallpaperManager.getInstance(c); if (m.getWallpaperInfo() != null) return true;
            int now = m.getWallpaperId(WallpaperManager.FLAG_SYSTEM);
            try (ParcelFileDescriptor f = m.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)) { return f != null && now != Sys.sys(c, WALL_ID, -1) && now != Sys.sys(c, "pony_flip_wall", -1); }   // the last one: drawn by the theme of older versions
        } catch (IOException | RuntimeException e) { Log.w(TAG, "own", e); return true; }   // when in doubt it stays
    }

    /** The folder Themes on the phone, for a PC to put themes into; made when it isn't there. Null while the storage can't be read. */
    static android.net.Uri folder(Context c) {
        final String at = "com.android.externalstorage.documents", name = "Themes", dir = android.provider.DocumentsContract.Document.MIME_TYPE_DIR; android.content.ContentResolver r = c.getContentResolver();
        try (android.database.Cursor q = r.query(android.provider.DocumentsContract.buildDocumentUri(at, "primary:" + name), null, null, null, null)) { if (q != null && q.moveToFirst()) return android.provider.DocumentsContract.buildTreeDocumentUri(at, "primary:" + name); }
        catch (RuntimeException e) { Log.i(TAG, "no folder yet"); }
        try { return android.provider.DocumentsContract.createDocument(r, android.provider.DocumentsContract.buildDocumentUri(at, "primary:"), dir, name) == null ? null : android.provider.DocumentsContract.buildTreeDocumentUri(at, "primary:" + name); }
        catch (IOException | RuntimeException e) { Log.w(TAG, "folder", e); return null; }
    }

    /** Whether the phone has no theme we know: it is new, or comes from a version with other themes. */
    static boolean wanted(Context c) { return !themes().isEmpty() && !themes().contains(PonyLook.theme(c)); }
    /** Gives such a phone the first theme and takes away what older versions left behind. */
    static void first(Context c) {
        List<Sys.Ov> all = Sys.overlays();
        for (String k : new String[]{Sys.CAT_FONT, Sys.CAT_SHAPE, Sys.CAT_SIGNAL, Sys.CAT_WIFI}) Sys.pickManaged(c, Sys.byCategory(all, k), k, null);
        for (String t : Sys.ICON_PACK_TARGETS) Sys.pickManaged(c, Sys.byCategory(all, Sys.ICON_PACK_CAT + t), Sys.ICON_PACK_CAT + t, null);
        for (String[] s : new String[][]{{"berry_switch_style", "com.android.system.switch."}, {"berry_qs_tile_style", "com.android.systemui.qstile."}, {"berry_rounded_style", "com.android.system.rounded."}}) { Sys.sysPut(c, s[0], 0); Sys.pick(Sys.byPrefix(all, s[1]), null); }
        for (String k : new String[]{"pony_part_colour", "pony_part_wall", "pony_menu_icons", "pony_part_bar", "pony_home"}) Sys.sysStrPut(c, k, null);
        Sys.sysPut(c, "status_bar_battery_style", 0); Sys.sysPut(c, "lockscreen_lock_icon", 0); Sys.lineagePut(c, "status_bar_clock", 0); bar(c);
        sounds(c); if (putOn(c, FIRST)) home(c);
    }

    /** The lid opens and closes with a sound, the d-pad ticks; locking itself is quiet, or closing the phone would play two. */
    private static void sounds(Context c) {
        if (Sys.sys(c, SOUNDS, 0) == 1 || !new File(LID).exists()) return;
        for (String k : new String[]{"lock_sound", "unlock_sound"}) Settings.Global.putString(c.getContentResolver(), k, SILENT);
        Sys.sysStrPut(c, "pony_lid_sound_open", ""); Sys.sysStrPut(c, "pony_lid_sound_close", "");   // "" = the files of the ROM
        Sys.sysPut(c, Settings.System.SOUND_EFFECTS_ENABLED, 1); Sys.sysPut(c, SOUNDS, 1);
    }

    /** The height of the status bar our screens are made for. */
    static void bar(Context c) {
        String want = "org.ponydroidos.sbsize.standard_modern.";
        for (Sys.Ov o : Sys.overlays()) if (o.pkg.startsWith("org.ponydroidos.sbsize.") && o.enabled != o.pkg.startsWith(want)) { Sys.setEnabled(o.pkg, !o.enabled); if (!o.enabled) Sys.toTop(o.pkg); }
    }

    /** What the Home key opens. */
    private static void home(Context c) {
        try {
            Object rm = c.getSystemService("role");
            rm.getClass().getMethod("addRoleHolderAsUser", String.class, String.class, int.class, android.os.UserHandle.class, java.util.concurrent.Executor.class, java.util.function.Consumer.class)
                    .invoke(rm, "android.app.role.HOME", HOME, 0, android.os.Process.myUserHandle(), c.getMainExecutor(), (java.util.function.Consumer<Boolean>) ok -> Log.i(TAG, "home " + ok));
        } catch (ReflectiveOperationException | RuntimeException e) { Log.e(TAG, "home", e); }
    }

    /** Our apps waiting in the background still hold the old colours: they are ended once the new ones are in. */
    private static void fresh(Context c) {
        Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).postDelayed(() -> new Thread(() -> {
            try {
                ActivityManager am = app.getSystemService(ActivityManager.class);
                am.getClass().getMethod("forceStopPackage", String.class).invoke(am, HOME);   // or Android opens it with the colours it had before
                for (ApplicationInfo a : app.getPackageManager().getInstalledApplications(0)) if ((a.packageName.startsWith("org.ponydroidos.") || a.packageName.equals("org.lineageos.jelly")) && !a.packageName.equals(app.getPackageName())) am.killBackgroundProcesses(a.packageName);
            } catch (ReflectiveOperationException | RuntimeException e) { Log.w(TAG, "fresh", e); }
        }).start(), 1500);
    }
}
