/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.checkup;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.app.Fragment;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.preference.Preference;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.MenuItem;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pony Checkup: what drains the battery, who keeps the phone awake, and the usual suspects with a one-key fix.
 * Built like Kisekae and Settings: stock preference rows and theme attributes only, so it follows the system look
 * (and the era SystemUI themes later). Every row in a list is a real entry, so the d-pad starts at the top.
 * Works only while open: a battery sample every 5 s, no service, nothing scheduled.
 */
public class CheckupActivity extends Activity {
    static final int BATTERY_MAH = 1500;   // stock KYF42 pack (power_profile.xml)
    static final String PS = "/sys/class/power_supply/battery/";
    static final Uri LINEAGE_SYSTEM = Uri.parse("content://lineagesettings/system");
    static final Uri LINEAGE_SECURE = Uri.parse("content://lineagesettings/secure");

    final Handler ui = new Handler(Looper.getMainLooper());
    HandlerThread worker;
    Handler bg;

    // ---- what we know; read on the worker thread, shown on the UI thread
    final List<long[]> samples = new ArrayList<>();   // {elapsed ms, mA}
    long startedAt;
    volatile String status = "";
    volatile int pct;
    volatile long nowMa, avgMa;
    volatile List<String[]> cpu = new ArrayList<>();    // {percent, process}
    volatile List<String[]> wake = new ArrayList<>();   // {who, tag, how long, long?, package}
    volatile String sleep = tr(R.string.reading);
    final List<Check> checks = new ArrayList<>();

    /** One thing that was looked at: how it is, and how to fix it when it isn't good. */
    static final class Check {
        String title, summary, fixed; boolean bad; Runnable fix;
    }

    Runnable onData;   // the page on screen redraws itself

    /** Shows the first page. */
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new MainFragment()).commit();
    }

    /** Measures only while the app is on the screen. */
    @Override
    protected void onResume() {
        super.onResume();
        worker = new HandlerThread("checkup");
        worker.start();
        bg = new Handler(worker.getLooper());
        synchronized (samples) { samples.clear(); }
        startedAt = SystemClock.elapsedRealtime();
        bg.post(sampler);
        refresh();
    }

    /** Off the screen: stop measuring. */
    @Override
    protected void onPause() {
        super.onPause();
        bg.removeCallbacksAndMessages(null);
        worker.quitSafely();
    }

    /** Opens another page. */
    void push(Fragment f) {
        getFragmentManager().beginTransaction().replace(android.R.id.content, f).addToBackStack(null).commit();
    }

    /** The arrow in the title bar. */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }

    void changed() { ui.post(() -> { if (onData != null) onData.run(); }); }

    // ================================================================ reading
    final Runnable sampler = new Runnable() {
        @Override public void run() {
            status = read(PS + "status").trim();
            pct = (int) parseLong(read(PS + "capacity").trim());
            nowMa = parseLong(read(PS + "current_now").trim()) / 1000;
            long now = SystemClock.elapsedRealtime();
            synchronized (samples) {
                if (onBattery()) {
                    samples.add(new long[]{now, nowMa});
                    while (now - samples.get(0)[0] > 5 * 60_000) samples.remove(0);
                    long sum = 0;
                    for (long[] x : samples) sum += x[1];
                    avgMa = sum / samples.size();
                } else { samples.clear(); avgMa = 0; }
            }
            changed();
            bg.postDelayed(this, 5000);
        }
    };

    /** Whether the phone runs on its battery; on the charger the numbers say nothing. */
    boolean onBattery() { return "Discharging".equalsIgnoreCase(status) || "Not charging".equalsIgnoreCase(status); }
    /** How long it has been measuring. */
    long measuredSecs() { return (SystemClock.elapsedRealtime() - startedAt) / 1000; }
    /** Whether that is long enough to believe: a minute. */
    boolean measured() { return onBattery() && avgMa > 0 && measuredSecs() >= 60; }
    /** How long the battery would last like this. */
    String screenLeft() { return hm(BATTERY_MAH * pct / 100.0 / Math.max(1, avgMa)); }

    /** Reads everything again, away from the screen. */
    void refresh() {
        bg.post(() -> {
            cpu = cpuTop();
            wake = wakelocks();
            sleep = standby();
            ui.post(() -> { buildChecks(); if (onData != null) onData.run(); });
        });
    }

    /** "dumpsys cpuinfo": the busiest five over the last few minutes, 0.5% or more. */
    List<String[]> cpuTop() {
        List<String[]> out = new ArrayList<>();
        Pattern p = Pattern.compile("^\\s*([\\d.]+)% \\d+/([^:]+):");
        for (String line : run("dumpsys", "cpuinfo")) {
            Matcher m = p.matcher(line);
            if (!m.find()) continue;
            if (Double.parseDouble(m.group(1)) < 0.5 || m.group(2).startsWith(getPackageName())) continue;
            out.add(new String[]{m.group(1), m.group(2)});
            if (out.size() == 5) break;
        }
        return out;
    }

    /** "dumpsys power": every partial wake lock held right now. */
    List<String[]> wakelocks() {
        List<String[]> out = new ArrayList<>();
        Pattern p = Pattern.compile("PARTIAL_WAKE_LOCK\\s+'([^']*)'.*?ACQ=-(\\S+).*?\\(uid=(\\d+)");
        boolean in = false;
        for (String line : run("dumpsys", "power")) {
            if (line.startsWith("Wake Locks:")) { in = true; continue; }
            if (in && !line.startsWith("  ")) break;
            if (!in) continue;
            Matcher m = p.matcher(line);
            if (!m.find()) continue;
            long ms = durationMs(m.group(2));
            int uid = Integer.parseInt(m.group(3));
            String[] pkgs = getPackageManager().getPackagesForUid(uid);
            String pkg = uid >= 10000 && pkgs != null && pkgs.length > 0 ? pkgs[0] : null;
            out.add(new String[]{uidName(uid, pkg), m.group(1), hm(ms / 3_600_000.0), ms > 10 * 60_000 ? "1" : "0", pkg});
        }
        return out;
    }

    /** How much of the screen-off time on battery the CPU slept ("dumpsys batterystats"). */
    String standby() {
        Pattern p = Pattern.compile("Time on battery screen off: (.+?) \\(.*?realtime, (.+?) \\(.*?uptime");
        for (String line : run("dumpsys", "batterystats", "--charged")) {
            Matcher m = p.matcher(line);
            if (!m.find()) continue;
            long real = durationMs(m.group(1).replace(" ", "")), up = durationMs(m.group(2).replace(" ", ""));
            if (real < 60_000) return tr(R.string.not_enough_screen_off_time_on_battery);
            long asleep = Math.max(0, Math.min(100, 100 - up * 100 / real));
            return asleep < 80 ? tr(R.string.asleep_of_with_the_screen_off_something, asleep, hm(real / 3_600_000.0))
                    : tr(R.string.asleep_of_with_the_screen_off, asleep, hm(real / 3_600_000.0));
        }
        return tr(R.string.no_data_yet);
    }

    /** Looks at the settings that cost the most battery. */
    void buildChecks() {
        checks.clear();
        ContentResolver r = getContentResolver();
        int br = Settings.System.getInt(r, Settings.System.SCREEN_BRIGHTNESS, 102);
        add(br > 150, tr(R.string.brightness), br * 100 / 255 + "%",
                tr(R.string.the_backlight_is_the_biggest_drain_with), tr(R.string.brightness_set_to_40),
                () -> Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, 102));

        boolean keyOnly = "1".equals(lineage(LINEAGE_SYSTEM, "button_backlight_only_when_pressed"));
        String to = lineage(LINEAGE_SECURE, "button_backlight_timeout");
        add(!keyOnly, tr(R.string.keypad_light), tr(R.string.on_with_a_key_press_off_after, to == null ? 5 : parseLong(to) / 1000),
                tr(R.string.stays_lit_the_whole_time_the_screen), tr(R.string.keypad_light_key_presses_only),
                () -> { lineagePut(LINEAGE_SYSTEM, "button_backlight_only_when_pressed", "1");
                        lineagePut(LINEAGE_SECURE, "button_backlight_timeout", "5000"); });

        int timeout = Settings.System.getInt(r, Settings.System.SCREEN_OFF_TIMEOUT, 60_000);
        add(timeout > 5 * 60_000, tr(R.string.screen_timeout), hm(timeout / 3_600_000.0),
                tr(R.string.the_screen_stays_on_long_after_you, hm(timeout / 3_600_000.0)),
                tr(R.string.screen_timeout_set_to_1_min), () -> Settings.System.putInt(r, Settings.System.SCREEN_OFF_TIMEOUT, 60_000));

        boolean scan = Settings.Global.getInt(r, "wifi_scan_always_enabled", 0) == 1;
        add(scan, tr(R.string.wi_fi_scanning), tr(R.string.t_off), tr(R.string.looks_for_networks_even_with_wi_fi), tr(R.string.wi_fi_scanning_off),
                () -> Settings.Global.putInt(r, "wifi_scan_always_enabled", 0));

        boolean ble = Settings.Global.getInt(r, "ble_scan_always_enabled", 0) == 1;
        add(ble, tr(R.string.bluetooth_scanning), tr(R.string.t_off), tr(R.string.looks_for_devices_even_with_bluetooth_off), tr(R.string.bluetooth_scanning_off),
                () -> Settings.Global.putInt(r, "ble_scan_always_enabled", 0));
    }

    /** Adds one of those. */
    void add(boolean bad, String title, String ok, String badText, String fixed, Runnable fix) {
        Check c = new Check();
        c.title = title; c.bad = bad; c.summary = bad ? badText : ok; c.fixed = fixed; c.fix = fix;
        checks.add(c);
    }

    /** How many things could be better. */
    int toFix() { int n = 0; for (Check c : checks) if (c.bad) n++; return n; }
    /** How many apps keep the phone awake for long. */
    int longWake() { int n = 0; for (String[] w : wake) if (w[3].equals("1")) n++; return n; }

    // ================================================================ pages
    /** Shared base: a preference page that redraws when new numbers come in. */
    public abstract static class Page extends PreferenceFragment {
        /** The screen the page is in. */
        CheckupActivity a() { return (CheckupActivity) getActivity(); }
        abstract String title();
        abstract void fill(PreferenceScreen s);

        /** On the screen: set the title and draw. */
        @Override
        public void onResume() {
            super.onResume();
            a().setTitle(title());
            if (a().getActionBar() != null) a().getActionBar().setDisplayHomeAsUpEnabled(!(this instanceof MainFragment));
            a().onData = this::draw;
            draw();
        }

        /** Fills the page. Rows that are there already only get new numbers, so the highlight stays where it is. */
        void draw() {
            if (getActivity() == null) return;
            PreferenceScreen s = getPreferenceScreen();
            if (s == null) { s = getPreferenceManager().createPreferenceScreen(getActivity()); setPreferenceScreen(s); }
            fill(s);
        }

        /** A row; the same key updates in place, so the focused row keeps its focus while numbers change. */
        Preference row(PreferenceScreen s, String key, String title, String summary, Runnable click) {
            Preference p = s.findPreference(key);
            if (p == null) { p = new Preference(getActivity()); p.setKey(key); p.setOrder(s.getPreferenceCount()); s.addPreference(p); }
            p.setTitle(title);
            p.setSummary(summary);
            p.setOnPreferenceClickListener(click == null ? null : x -> { click.run(); return true; });
            return p;
        }

        /** Rows that change in number (apps, wake locks): rebuilt, but only when the list really changed. */
        void rebuild(PreferenceScreen s, String sig) {
            if (!sig.equals(lastSig)) { s.removeAll(); lastSig = sig; }
        }
        String lastSig = "";

        /** Opens Android's page about an app. */
        void openApp(String pkg) {
            if (pkg == null) return;
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
            } catch (Throwable ignored) { }
        }
    }

    /** The first page. */
    public static class MainFragment extends Page {
        /** Its title. */
        String title() { return tr(R.string.checkup); }
        /** What is on it. */
        void fill(PreferenceScreen s) {
            CheckupActivity a = a();
            // the header: what you came for, not selectable, so the d-pad starts on the first entry
            Preference head = row(s, "head",
                    a.measured() ? tr(R.string.ma_about_of_screen_on_left, a.avgMa, a.screenLeft())
                            : a.onBattery() ? tr(R.string.measuring_the_drain_s, a.measuredSecs()) : a.status + ", " + a.pct + "%",
                    a.measured() ? tr(R.string.now_average_of_the_last_min, a.pct, Math.min(5, a.measuredSecs() / 60))
                            : a.onBattery() ? tr(R.string.keep_checkup_open_for_a_minute_the)
                            : tr(R.string.unplug_the_charger_to_measure_the_drain), null);
            head.setSelectable(false);
            row(s, "drain", tr(R.string.battery_drain), a.measured() ? tr(R.string.ma_on_average, a.avgMa) : tr(R.string.details_and_how_its_measured),
                    () -> a.push(new DrainFragment()));
            row(s, "cpu", tr(R.string.apps_using_the_cpu), a.cpu.isEmpty() ? tr(R.string.everything_is_idle)
                    : a.cpu.size() > 1 ? trn(R.plurals.cpu_and_more, a.cpu.size() - 1, a.appName(a.cpu.get(0)[1]), a.cpu.get(0)[0], a.cpu.size() - 1)
                    : a.appName(a.cpu.get(0)[1]) + " " + a.cpu.get(0)[0] + "%",
                    () -> a.push(new CpuFragment()));
            int lw = a.longWake();
            row(s, "wake", tr(R.string.keeping_the_phone_awake), a.wake.isEmpty() ? tr(R.string.nothing_right_now)
                    : lw > 0 ? tr(R.string.held_for_over_10_min, a.wake.size(), lw) : a.wake.size() + " held", () -> a.push(new WakeFragment()));
            int n = a.toFix();
            row(s, "checks", tr(R.string.quick_checks), n == 0 ? tr(R.string.all_fine) : trn(R.plurals.things_to_look_at, n, n),
                    () -> a.push(new ChecksFragment()));
            row(s, "sleep", tr(R.string.standby), a.sleep, () -> {
                try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); } catch (Throwable ignored) { }
            });
            row(s, "save", tr(R.string.save_a_report), tr(R.string.everything_above_as_a_text_file_in), a::saveReport);
            row(s, "refresh", tr(R.string.refresh), tr(R.string.read_everything_again), a::refresh);
        }
    }

    /** The page about the battery. */
    public static class DrainFragment extends Page {
        /** Its title. */
        String title() { return tr(R.string.battery_drain); }
        /** What is on it. */
        void fill(PreferenceScreen s) {
            CheckupActivity a = a();
            row(s, "state", tr(R.string.battery), a.status + ", " + a.pct + "%", null);
            row(s, "now", tr(R.string.right_now), a.onBattery() ? a.nowMa + " mA" : tr(R.string.on_the_charger), null);
            row(s, "avg", tr(R.string.average), a.measured() ? tr(R.string.ma_over_the_last_min, a.avgMa, Math.min(5, a.measuredSecs() / 60))
                    : a.onBattery() ? tr(R.string.measuring_s, a.measuredSecs()) : tr(R.string.unplug_to_measure), null);
            row(s, "left", tr(R.string.screen_on_left), a.measured() ? tr(R.string.about_at_this_rate, a.screenLeft()) : tr(R.string.after_a_minute_on_battery), null);
            row(s, "how", tr(R.string.how_its_measured), tr(R.string.the_battery_gauge_reports_the_current_about, BATTERY_MAH), null);
        }
    }

    /** The page about the processor. */
    public static class CpuFragment extends Page {
        /** Its title. */
        String title() { return tr(R.string.apps_using_the_cpu); }
        /** What is on it. */
        void fill(PreferenceScreen s) {
            CheckupActivity a = a();
            StringBuilder sig = new StringBuilder();
            for (String[] c : a.cpu) sig.append(c[1]).append(',');
            rebuild(s, sig.toString());
            if (a.cpu.isEmpty()) row(s, "none", tr(R.string.everything_is_idle), tr(R.string.nothing_used_0_5_or_more_in), null);
            for (String[] c : a.cpu) {
                final String pkg = a.isApp(c[1]) ? c[1].split(":")[0] : null;
                Preference p = row(s, "c_" + c[1], a.appName(c[1]), tr(R.string.of_the_cpu_over_the_last_few, c[0]),
                        pkg == null ? null : () -> openApp(pkg));
                Drawable d = a.appIcon(c[1]);
                if (d != null) p.setIcon(d);
            }
        }
    }

    /** The page about what keeps the phone awake. */
    public static class WakeFragment extends Page {
        /** Its title. */
        String title() { return tr(R.string.keeping_the_phone_awake); }
        /** What is on it. */
        void fill(PreferenceScreen s) {
            CheckupActivity a = a();
            StringBuilder sig = new StringBuilder();
            for (String[] w : a.wake) sig.append(w[1]).append(',');
            rebuild(s, sig.toString());
            if (a.wake.isEmpty()) row(s, "none", tr(R.string.nothing), tr(R.string.no_app_is_holding_the_phone_awake), null);
            for (String[] w : a.wake) {
                final String pkg = w[4];
                Preference p = row(s, "w_" + w[1], w[0], w[3].equals("1") ? tr(R.string.for_over_10_minutes_worth_a_look, w[1], w[2])
                        : tr(R.string.t_for, w[1], w[2]), pkg == null ? null : () -> openApp(pkg));
                Drawable d = pkg == null ? null : a.appIcon(pkg);
                if (d != null) p.setIcon(d);
            }
        }
    }

    /** The page with things to fix. */
    public static class ChecksFragment extends Page {
        /** Its title. */
        String title() { return tr(R.string.quick_checks); }
        /** What is on it. */
        void fill(PreferenceScreen s) {
            CheckupActivity a = a();
            for (Check c : a.checks) {
                row(s, "k_" + c.title, c.title, c.summary, !c.bad ? null : () -> {
                    c.fix.run();
                    Toast.makeText(getActivity(), c.fixed, Toast.LENGTH_SHORT).show();
                    a.refresh();
                });
            }
            row(s, "outer", tr(R.string.outer_screen), tr(R.string.outer_lab_power_use_pause_it_with), () -> {
                Intent i = getActivity().getPackageManager().getLaunchIntentForPackage("org.ponydroidos.outerlab");
                if (i != null) startActivity(i);
            });
        }
    }

    // ================================================================ report
    void saveReport() {
        StringBuilder r = new StringBuilder();
        r.append("Pony Checkup ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date())).append("\n\n== Battery\n");
        r.append(status).append(", ").append(pct).append("%\n");
        if (measured()) r.append(avgMa).append(" mA average, about ").append(screenLeft()).append(" of screen on left\n");
        else r.append(onBattery() ? "Not measured long enough yet\n" : "On the charger\n");
        r.append("\n== Apps using the CPU\n");
        for (String[] c : cpu) r.append(c[0]).append("% ").append(c[1]).append('\n');
        r.append("\n== Keeping the phone awake\n");
        for (String[] w : wake) r.append(w[0]).append(" '").append(w[1]).append("' ").append(w[2]).append(w[3].equals("1") ? " LONG" : "").append('\n');
        r.append("\n== Quick checks\n");
        for (Check c : checks) r.append(c.bad ? "! " : "  ").append(c.title).append(": ").append(c.summary).append('\n');
        r.append("\n== Standby\n").append(sleep).append('\n');
        String name = "pony-checkup-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/PonyDroidOS");
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(r.toString().getBytes()); }
            Toast.makeText(this, tr(R.string.report_saved, "Download/PonyDroidOS/" + name), Toast.LENGTH_LONG).show();
        } catch (Throwable e) {
            Toast.makeText(this, tr(R.string.report_not_saved), Toast.LENGTH_SHORT).show();
        }
    }

    // ================================================================ helpers
    String lineage(Uri table, String key) {
        try (Cursor c = getContentResolver().query(table, new String[]{"value"}, "name=?", new String[]{key}, null)) {
            return c != null && c.moveToFirst() ? c.getString(0) : null;
        } catch (Throwable e) { return null; }
    }

    /** Changes one of Lineage's own settings, which are kept apart from Android's. */
    void lineagePut(Uri table, String key, String value) {
        try {
            ContentValues v = new ContentValues();
            v.put("name", key);
            v.put("value", value);
            getContentResolver().insert(table, v);
        } catch (Throwable e) { Toast.makeText(this, tr(R.string.couldnt_change, key), Toast.LENGTH_SHORT).show(); }
    }

    /** Whether a process belongs to an app. */
    boolean isApp(String proc) {
        try { getPackageManager().getApplicationInfo(proc.split(":")[0], 0); return true; }
        catch (Throwable e) { return false; }
    }

    /** The name of an app. */
    String appName(String proc) {
        String pkg = proc.split(":")[0];
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return getPackageManager().getApplicationLabel(ai).toString();
        } catch (PackageManager.NameNotFoundException e) {
            if (proc.equals("system_server")) return tr(R.string.android_system);
            if (proc.startsWith("kworker") || proc.startsWith("ksoftirq") || proc.startsWith("kswapd")) return tr(R.string.kernel);
            if (proc.contains("hardware.sensors")) return tr(R.string.sensors);
            if (proc.contains("surfaceflinger") || proc.contains("composer")) return tr(R.string.display);
            return proc;
        }
    }

    /** The icon of an app, or null. */
    Drawable appIcon(String proc) {
        try { return getPackageManager().getApplicationIcon(proc.split(":")[0]); }
        catch (Throwable e) { return null; }
    }

    /** The name behind a user number. */
    String uidName(int uid, String pkg) {
        if (pkg != null) return appName(pkg);
        if (uid == 1000) return tr(R.string.android_system);
        if (uid == 1001) return tr(R.string.phone);
        if (uid == 0) return tr(R.string.kernel);
        return tr(R.string.uid, uid);
    }

    static List<String> run(String... cmd) {
        List<String> out = new ArrayList<>();
        try {
            Process pr = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(pr.getInputStream()))) {
                for (String l; (l = r.readLine()) != null; ) out.add(l);
            }
            pr.waitFor();
        } catch (Throwable ignored) { }
        return out;
    }

    /** The first line of a system file, "" when that fails. */
    static String read(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) { String l = r.readLine(); return l == null ? "" : l; }
        catch (Throwable e) { return ""; }
    }

    /** A number, 0 when it isn't one. */
    static long parseLong(String s) {
        try { return Long.parseLong(s); } catch (Throwable e) { return 0; }
    }

    /** "1h12m23s391ms" or "10m6s700ms" -> ms */
    static long durationMs(String s) {
        long ms = 0;
        Matcher m = Pattern.compile("(\\d+)(d|h|ms|m|s)").matcher(s);
        while (m.find()) {
            long n = Long.parseLong(m.group(1));
            switch (m.group(2)) {
                case "d": ms += n * 86_400_000L; break;
                case "h": ms += n * 3_600_000L; break;
                case "m": ms += n * 60_000L; break;
                case "s": ms += n * 1000L; break;
                default: ms += n;
            }
        }
        return ms;
    }

    /** Hours in words. */
    static String hm(double hours) {
        long min = Math.round(hours * 60);
        if (min < 1) return tr(R.string.under_a_minute);
        if (min < 60) return min + " min";
        return tr(R.string.h_min, min / 60, min % 60);
    }
}
