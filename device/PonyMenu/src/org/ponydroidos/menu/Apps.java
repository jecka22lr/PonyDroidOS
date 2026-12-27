// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.menu;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.os.Process;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the cells open: the twelve of the menu, which never change, and all other apps for Tools. */
final class Apps {
    static final int TOOLS = 11;
    private static final String CAMERA = "org.ponydroidos.camera";

    /** One thing to open. art = the name of its picture in the theme. */
    static final class Item {
        String name, art, pkg; Intent open; LauncherActivityInfo app; boolean off;
        boolean own() { return app != null && (app.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) == 0; }
    }

    /** The twelve cells, in the order of the keys. */
    static Item[] menu(Context c) {
        return new Item[]{
                app(c, R.string.phone, "phone", "org.ponydroidos.phone"), app(c, R.string.contacts, "book", "org.ponydroidos.contacts"), app(c, R.string.messages, "mail", "org.ponydroidos.messages"),
                kind(c, R.string.browser, "globe", null, Intent.CATEGORY_APP_BROWSER), app(c, R.string.camera, "cam", CAMERA),
                kind(c, R.string.gallery, "prints", new ComponentName(CAMERA, "net.sourceforge.opencamera.PonyGalleryHome"), Intent.CATEGORY_APP_GALLERY),
                app(c, R.string.music, "music", "org.ponydroidos.music"), app(c, R.string.calendar, "cal", "org.ponydroidos.calendar"), app(c, R.string.clock, "clock", "org.ponydroidos.clock"),
                app(c, R.string.files, "folder", "org.ponydroidos.files"), app(c, R.string.settings, "gears", "com.android.settings"), item(c, R.string.tools, "tools")};
    }

    private static Item item(Context c, int name, String art) { Item i = new Item(); i.name = c.getString(name); i.art = art; return i; }

    private static Item app(Context c, int name, String art, String pkg) {
        Item i = item(c, name, art); i.pkg = pkg; i.open = c.getPackageManager().getLaunchIntentForPackage(pkg);
        try { i.off = !c.getPackageManager().getApplicationInfo(pkg, 0).enabled; } catch (PackageManager.NameNotFoundException e) { i.off = false; }
        return i;
    }

    /** Ours if it is there, else whatever the owner uses for this. */
    private static Item kind(Context c, int name, String art, ComponentName ours, String category) {
        Item i = item(c, name, art); PackageManager pm = c.getPackageManager();
        Intent any = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category), own = ours == null ? null : Intent.makeMainActivity(ours);
        i.open = own != null && pm.resolveActivity(own, 0) != null ? own : pm.resolveActivity(any, 0) != null ? any : null;
        return i;
    }

    /** Every app with an icon that has no cell in the menu, so none can get lost: installed ones first, the newest on top, then ours by name. */
    static List<Item> tools(Context c, Item[] menu) {
        PackageManager pm = c.getPackageManager(); Set<ComponentName> has = new HashSet<>(); List<Item> all = new ArrayList<>();
        for (Item i : menu) if (i.open != null) { ComponentName n = i.open.getComponent(); has.add(n != null ? n : i.open.resolveActivity(pm)); }
        for (LauncherActivityInfo a : c.getSystemService(LauncherApps.class).getActivityList(null, Process.myUserHandle())) {
            if (has.contains(a.getComponentName())) continue;
            Item i = new Item(); i.app = a; i.pkg = a.getComponentName().getPackageName(); i.name = a.getLabel().toString(); i.open = Intent.makeMainActivity(a.getComponentName()); all.add(i);
        }
        all.sort(Comparator.<Item>comparingLong(i -> i.own() ? -i.app.getFirstInstallTime() : 0).thenComparing(i -> i.name, String.CASE_INSENSITIVE_ORDER));
        return all;
    }
}
