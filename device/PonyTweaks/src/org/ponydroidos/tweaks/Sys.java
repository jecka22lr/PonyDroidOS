package org.ponydroidos.tweaks;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemProperties;
import android.provider.DeviceConfig;
import android.provider.Settings;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Small helpers: sysfs, properties, prefs. The app runs as system uid. */
final class Sys {
    static final String BOOST = "/sys/module/leds_lp5569kc/parameters/pony_boost";
    static final String THERM_UEV = "/sys/module/thermal_sys/parameters/pony_thermal_uevents";
    static final String ZRAM_ALGO = "/sys/block/zram0/comp_algorithm";
    static final String P_BG = "persist.sys.ponydroidos.bg_apps";
    static final String P_ZRAM = "persist.sys.ponydroidos.zram_comp";
    static final String P_THERM = "persist.sys.ponydroidos.thermal_uevents";
    static final int BG_RECOMMENDED = 6;

    /** Reads a small system file, "" when that fails. */
    static String read(String path) {
        try { return new String(Files.readAllBytes(Paths.get(path))).trim(); }
        catch (Exception e) { return ""; }
    }

    /** Writes to a system file. False when it isn't allowed. */
    static boolean write(String path, String v) {
        try (FileOutputStream o = new FileOutputStream(path)) { o.write(v.getBytes()); return true; }
        catch (Exception e) { return false; }
    }

    /** Reads a number from a system file. */
    static int readInt(String path, int def) {
        try { return Integer.parseInt(read(path)); } catch (Exception e) { return def; }
    }

    /** Millidegrees in thermal_zoneN/temp. Finds the zone by its type name. */
    static int zoneTemp(String type) {
        for (int i = 0; i < 64; i++) {
            String t = read("/sys/class/thermal/thermal_zone" + i + "/type");
            if (t.isEmpty()) break;
            if (t.equals(type)) return readInt("/sys/class/thermal/thermal_zone" + i + "/temp", Integer.MIN_VALUE);
        }
        return Integer.MIN_VALUE;
    }

    /** The hottest core. */
    static int cpuMaxC() {
        int m = Integer.MIN_VALUE;
        for (int c = 0; c < 4; c++) m = Math.max(m, zoneTemp("apc1-cpu" + c + "-usr"));
        return m == Integer.MIN_VALUE ? m : m / 1000;
    }

    /** How warm the battery is. */
    static int batteryC() {
        int t = readInt("/sys/class/power_supply/battery/temp", Integer.MIN_VALUE);   // tenths of a degree
        return t == Integer.MIN_VALUE ? t : t / 10;
    }

    /** How warm the board is. */
    static int boardC() {
        int t = zoneTemp("xo-therm-adc");
        return t == Integer.MIN_VALUE ? t : t / 1000;
    }

    /** How memory is being compressed. */
    static String currentZram() {
        String s = read(ZRAM_ALGO);
        int a = s.indexOf('['), b = s.indexOf(']');
        return a >= 0 && b > a ? s.substring(a + 1, b) : "?";
    }

    /** How many apps may wait in the background. */
    static int bgApps() {
        try { return Integer.parseInt(SystemProperties.get(P_BG, "" + BG_RECOMMENDED)); }
        catch (NumberFormatException e) { return BG_RECOMMENDED; }
    }

    /** Changes that, now and after a restart. */
    static void setBgApps(int n) {
        SystemProperties.set(P_BG, Integer.toString(n));
        DeviceConfig.setProperty("activity_manager", "max_cached_processes", Integer.toString(n), false);
    }

    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("tweaks", Context.MODE_PRIVATE); }

    /** The kernel applies a new boost level on the next brightness change: nudge it. */
    static void setBoost(Context c, int level) {
        write(BOOST, Integer.toString(level));
        try {   // K10a: the Sunlight tile is an active tile now: tell it
            android.service.quicksettings.TileService.requestListeningState(c, new android.content.ComponentName(c, SunlightTile.class));
        } catch (RuntimeException ignored) { }
        try {
            int b = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 255);
            Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, b > 1 ? b - 1 : b + 1);
            Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, b);
        } catch (RuntimeException ignored) { }
    }

    /** How much brighter than normal the screen is now. */
    static int boostNow() { return readInt(BOOST, 0); }

    /** LineageOS keeps some settings in its own provider (double-tap to sleep and friends). */
    static int lineageInt(Context c, String name, int def) {
        try {
            Bundle b = c.getContentResolver().call(Uri.parse("content://lineagesettings"), "GET_system", name, null);
            String v = b == null ? null : b.getString("value");
            return v == null ? def : Integer.parseInt(v);
        } catch (Exception e) { return def; }
    }

    /** Stores one of Lineage's own settings. */
    static void lineagePut(Context c, String name, String v) {
        try {
            Bundle e = new Bundle();
            e.putString("value", v);
            c.getContentResolver().call(Uri.parse("content://lineagesettings"), "PUT_system", name, e);
        } catch (Exception ignored) { }
    }

    static final String SND = "/system/media/audio/ui/";
    /** K10i: a Kyocera sound: the user's import (Kisekae > Kyocera files), else the ROM's. */
    static String stock(String kc) { String f = "/data/ponystock/ui/" + kc; return new java.io.File(f).exists() ? f : SND + kc; }

    /** Only functions, nothing to make. */
    private Sys() { }
}
