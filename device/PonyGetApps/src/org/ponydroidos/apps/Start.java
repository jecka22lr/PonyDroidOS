// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlarmManager;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.internal.app.LocalePicker;

import org.ponydroidos.look.Flip;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The first setup, all of it: one activity that swaps its list, so the next page is there at once. The setup wizard of LineageOS only
 * starts it and ends the setup afterwards. Everything here can be changed later in Settings, so nothing has to be answered.
 */
public class Start extends Page {
    private static final String TAG = "PonyStart", PAGE = "page", SUW = "org.lineageos.settings.device.SUW_SETTINGS";
    private static final int WELCOME = 0, LANGUAGE = 1, INTERNET = 2, TIME = 3, PEOPLE = 4, LOOK = 5, KEYS = 6, PRIVACY = 7, STORES = 8, DONE = 9;
    /** The letters on the number keys, to jump through the languages. */
    private static final String[] LETTERS = {"", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};

    /** One row: what it is, what it says below, whether it has a switch, and what OK does. */
    private static final class Row { final String name, more; final Boolean on; final Runnable ok; Row(String name, String more, Boolean on, Runnable ok) { this.name = name; this.more = more; this.on = on; this.ok = ok; } }

    private int page; private final List<Row> rows = new ArrayList<>(); private final Rows list = new Rows(); private Art art; private SharedPreferences store; private List<LocalePicker.LocaleInfo> languages;
    private final Runnable tick = new Runnable() { @Override public void run() { if (page == INTERNET || page == TIME) fill(); main.postDelayed(this, 2000); } };

    /** Goes on where it was left: the Home key and a new language both start it again. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(list); store = getSharedPreferences("start", 0); art = new Art(this); ((FrameLayout) lv.getParent()).addView(art, new FrameLayout.LayoutParams(-1, -1)); sub.setSingleLine(false); sub.setMaxLines(3);
        if (!store.contains(PAGE)) first();
        page = Math.min(store.getInt(PAGE, WELCOME), DONE); show(0);
    }
    /** Looks again: Settings may have changed something. */
    @Override protected void onResume() { super.onResume(); fill(); main.postDelayed(tick, 2000); }
    @Override protected void onPause() { super.onPause(); main.removeCallbacks(tick); }

    /** What holds from the beginning. Kisekae's own welcome is not needed any more, its themes are a page here. */
    private void first() {
        quietly(() -> Settings.Global.putInt(getContentResolver(), "pony_setup_done", 1));
        quietly(() -> getPackageManager().setComponentEnabledSetting(new ComponentName("org.ponydroidos.setup", "org.ponydroidos.setup.FirstRun"), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP));
        quietly(this::home);
    }
    /** Android has several home screens here and none is the default on a new phone, so it would ask. Themes may change it later. */
    private void home() {
        RoleManager r = getSystemService(RoleManager.class);         // K11h-home: until the end the setup itself (or Android's empty screen) holds this, that doesn't count
        for (String now : r.getRoleHolders(RoleManager.ROLE_HOME)) if (!now.equals("org.lineageos.setupwizard") && !now.equals("org.ponydroidos.setup") && !now.equals("com.android.settings")) return;
        r.addRoleHolderAsUser(RoleManager.ROLE_HOME, "com.android.launcher3", 0, android.os.Process.myUserHandle(), getMainExecutor(), ok -> Log.i(TAG, "home screen set: " + ok));
    }
    /** Does something that may fail without stopping the setup. */
    private static void quietly(Runnable r) { try { r.run(); } catch (RuntimeException | LinkageError e) { Log.w(TAG, "skipped", e); } }

    // ---- the pages

    /** Another page. It is remembered at once. */
    private void turn(int to) {
        if (to < WELCOME) return;
        if (to == KEYS && page == PRIVACY) to = LOOK;   // going back: the keys are known by now
        if (to == KEYS) { startActivityForResult(new Intent(this, Keys.class), KEYS); return; }
        if (to == STORES) { startActivityForResult(new Intent(SUW).setClass(this, Main.class), STORES); return; }
        if (to > DONE) { store.edit().clear().commit(); setResult(RESULT_OK); finish(); return; }
        page = to; store.edit().putInt(PAGE, to).apply(); show(0);
        if (page == DONE) quietly(this::home);   // once more, in case it was refused at the start
    }
    /** The keys or the stores were passed, or CLR came back from them. */
    @Override protected void onActivityResult(int q, int r, Intent i) { if (r == RESULT_OK && (q == KEYS || q == STORES)) turn(q + 1); }

    /** Title, text and rows of the current page. */
    private void show(int at) {
        boolean drawn = page == WELCOME || page == DONE; art.setVisibility(drawn ? View.VISIBLE : View.GONE); lv.setVisibility(drawn ? View.GONE : View.VISIBLE); ((View) title.getParent()).setVisibility(drawn ? View.GONE : View.VISIBLE);
        int[] t = {0, R.string.s_language, R.string.s_internet, R.string.s_time, R.string.s_people, R.string.s_look, 0, R.string.s_privacy}, s = {0, R.string.s_language_sub, R.string.s_internet_sub, R.string.s_time_sub, R.string.s_people_sub, R.string.s_look_sub, 0, R.string.s_privacy_sub};
        if (!drawn) { title.setText(tr(t[page])); sub.setText(tr(s[page])); sub.setVisibility(View.VISIBLE); }
        fill(); if (page == LANGUAGE) at = current(); lv.setSelection(at); if (drawn) art.requestFocus(); else lv.requestFocus(); art.invalidate(); keys();
    }
    /** Makes the rows new, the highlight stays where it is. */
    private void fill() {
        rows.clear();
        switch (page) {
            case LANGUAGE: for (LocalePicker.LocaleInfo l : languages()) rows.add(new Row(l.getLabel(), null, null, () -> speak(l.getLocale()))); break;
            case INTERNET: {
                boolean sim = getSystemService(TelephonyManager.class).getSimState() != TelephonyManager.SIM_STATE_ABSENT;
                rows.add(new Row(tr(R.string.s_wifi), tr(wifi() ? R.string.s_connected : R.string.s_wifi_none), null, () -> go(new Intent(Settings.ACTION_WIFI_SETTINGS))));
                rows.add(new Row(tr(R.string.s_mobile), tr(sim ? R.string.s_mobile_sub : R.string.s_no_sim), mobile(), () -> { mobile(!mobile()); fill(); })); break;
            }
            case TIME: {
                boolean auto = Settings.Global.getInt(getContentResolver(), Settings.Global.AUTO_TIME, 1) == 1; TimeZone z = TimeZone.getDefault(); Date now = new Date();
                rows.add(new Row(DateFormat.getTimeFormat(this).format(now) + ", " + DateFormat.getLongDateFormat(this).format(now), z.getDisplayName(z.inDaylightTime(now), TimeZone.LONG), null, () -> go(new Intent(Settings.ACTION_DATE_SETTINGS))));
                rows.add(new Row(tr(R.string.s_auto), tr(R.string.s_auto_sub), auto, () -> { for (String k : new String[]{Settings.Global.AUTO_TIME, Settings.Global.AUTO_TIME_ZONE}) Settings.Global.putInt(getContentResolver(), k, auto ? 0 : 1); fill(); })); break;
            }
            case PEOPLE: {
                String cards = "org.ponydroidos.contacts.Cards";
                rows.add(new Row(tr(R.string.s_from_sim), tr(R.string.s_from_sim_sub), null, () -> go(new Intent("sim").setClassName("org.ponydroidos.contacts", cards))));
                rows.add(new Row(tr(R.string.s_from_file), tr(R.string.s_from_file_sub), null, () -> go(new Intent("file").setClassName("org.ponydroidos.contacts", cards))));
                rows.add(new Row(tr(R.string.s_typing), tr(R.string.s_typing_sub), null, () -> go(new Intent(Intent.ACTION_MAIN).setClassName("org.ponydroidos.equestrian", "org.ponydroidos.equestrian.settings.Settings")))); break;
            }
            case LOOK:
                rows.add(new Row(tr(R.string.s_theme), tr(R.string.s_theme_sub), null, () -> go(new Intent("org.ponydroidos.setup.LOOK").setPackage("org.ponydroidos.setup").putExtra("themes", true))));
                rows.add(new Row(tr(R.string.s_outer), tr(R.string.s_outer_sub), null, () -> go(new Intent(Intent.ACTION_MAIN).setClassName("org.ponydroidos.outerlab", "org.ponydroidos.outerlab.LabActivity"))));
                rows.add(new Row(tr(R.string.s_size), tr(R.string.s_size_sub), null, () -> go(new Intent(Settings.ACTION_DISPLAY_SETTINGS))));
                rows.add(new Row(tr(R.string.s_sound), tr(R.string.s_sound_sub), null, () -> go(new Intent(Settings.ACTION_SOUND_SETTINGS)))); break;
            case PRIVACY: {
                LocationManager l = getSystemService(LocationManager.class); boolean on = l.isLocationEnabled(), locked = getSystemService(android.app.KeyguardManager.class).isDeviceSecure();
                rows.add(new Row(tr(R.string.s_lock), tr(locked ? R.string.s_lock_on : R.string.s_lock_sub), null, () -> go(new Intent(android.app.admin.DevicePolicyManager.ACTION_SET_NEW_PASSWORD))));
                rows.add(new Row(tr(R.string.s_location), tr(R.string.s_location_sub), on, () -> { quietly(() -> l.setLocationEnabledForUser(!on, UserHandle.of(UserHandle.myUserId()))); fill(); }));
                Intent back = new Intent("com.stevesoltys.seedvault.RESTORE_BACKUP"); if (back.resolveActivity(getPackageManager()) != null) rows.add(new Row(tr(R.string.s_restore), tr(R.string.s_restore_sub), null, () -> go(back))); break;
            }
            default:
        }
        list.notifyDataSetChanged();
    }

    // ---- language and time

    /** All languages of the system in their own words, without Android's made-up ones for testing. Read once. */
    private List<LocalePicker.LocaleInfo> languages() {
        if (languages == null) { languages = new ArrayList<>(); for (LocalePicker.LocaleInfo l : LocalePicker.getAllAssetLocales(this, false)) if (!l.getLocale().getCountry().matches("X[ABC]")) languages.add(l); }
        return languages;
    }
    /** The row of the language the phone speaks now. */
    private int current() {
        Locale now = getResources().getConfiguration().getLocales().get(0); int near = 0;
        for (int i = languages().size() - 1; i >= 0; i--) { Locale l = languages.get(i).getLocale(); if (l.equals(now)) return i; if (l.getLanguage().equals(now.getLanguage())) near = i; } return near;
    }
    /** Switches the phone's language and goes on. A new language also suggests the time zone, until the network knows better. */
    private void speak(Locale l) {
        page = INTERNET; store.edit().putInt(PAGE, page).commit(); quietly(() -> zone(l.getCountry()));
        if (l.equals(getResources().getConfiguration().getLocales().get(0))) { show(0); return; }
        quietly(() -> LocalePicker.updateLocale(l));   // Android starts this screen again in the new language
    }
    /** Only from the value of a new phone, never over a zone that was chosen or came from the network. */
    private void zone(String country) {
        if (country.isEmpty() || !TimeZone.getDefault().hasSameRules(TimeZone.getTimeZone("GMT")) || getSystemService(TelephonyManager.class).getNetworkCountryIso().length() > 0) return;
        try {   // Android's own table of countries, only reachable by name
            Object all = Class.forName("libcore.timezone.TimeZoneFinder").getMethod("getInstance").invoke(null), z = all.getClass().getMethod("lookupCountryTimeZones", String.class).invoke(all, country.toLowerCase(Locale.ROOT));
            Object id = z == null ? null : z.getClass().getMethod("getDefaultTimeZoneId").invoke(z); if (id != null) getSystemService(AlarmManager.class).setTimeZone((String) id);
        } catch (ReflectiveOperationException e) { Log.w(TAG, "time zone", e); }
    }

    // ---- internet

    /** Whether Wi-Fi is connected. */
    private boolean wifi() {
        ConnectivityManager c = getSystemService(ConnectivityManager.class);
        for (Network n : c.getAllNetworks()) { NetworkCapabilities q = c.getNetworkCapabilities(n); if (q != null && q.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true; } return false;
    }
    /** Mobile data: the setting counts even before there is a SIM card. */
    private boolean mobile() { return Settings.Global.getInt(getContentResolver(), "mobile_data", 1) == 1; }
    private void mobile(boolean on) { Settings.Global.putInt(getContentResolver(), "mobile_data", on ? 1 : 0); quietly(() -> getSystemService(TelephonyManager.class).setDataEnabled(on)); }

    // ---- keys

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        if (art == null) return; int i = lv.getSelectedItemPosition(); Row r = i >= 0 && i < rows.size() ? rows.get(i) : null;
        if (page == WELCOME) bar.set("OK", tr(R.string.s_start), "#", tr(R.string.s_emergency), "*", tr(R.string.s_vision));
        else if (page == DONE) bar.set("CLR", tr(R.string.back), "OK", tr(R.string.s_finish));
        else if (page == LANGUAGE) bar.set("CLR", tr(R.string.back), "OK", tr(R.string.s_choose));
        else bar.set("CLR", tr(R.string.back), r == null || r.ok == null ? null : "OK", tr(r != null && r.on != null ? r.on ? R.string.s_off : R.string.turn_on : R.string.s_open), "#", tr(R.string.next));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER, up = e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled();
        if (c == KeyEvent.KEYCODE_BACK) { if (up) turn(page - 1); return true; }   // on the first page there is nothing to go back to
        if (ok && (page == WELCOME || page == DONE)) { if (up) turn(page + 1); return true; }
        return super.dispatchKeyEvent(e);
    }
    @Override void open(int i) { if (i < rows.size() && rows.get(i).ok != null) rows.get(i).ok.run(); }
    /** Star on the first page: larger text and the like, before anything has to be read. */
    @Override void menu() { if (page == WELCOME) go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
    /** Hash goes on. On the first page it is the emergency call, which has to be possible from the start. */
    @Override void hash() { if (page == WELCOME) go(new Intent("com.android.phone.EmergencyDialer.DIAL")); else if (page != LANGUAGE && page != DONE) turn(page + 1); }
    /** 2 to 9 jump to the next language that starts with one of their letters. */
    @Override boolean digit(char c) {
        if (page != LANGUAGE || c < '2') return false; int n = rows.size(), from = Math.max(0, lv.getSelectedItemPosition()); String of = LETTERS[c - '0'], was = first(from);
        for (int i = 1; i <= n; i++) { String f = first((from + i) % n); if (of.contains(f) && !f.equals(was)) { lv.setSelection((from + i) % n); return true; } } return true;
    }
    /** The first letter of a language's name, small and without accents. */
    private String first(int i) { String s = Normalizer.normalize(rows.get(i).name, Normalizer.Form.NFD); return s.isEmpty() ? "-" : s.substring(0, 1).toLowerCase(Locale.ROOT); }

    // ---- drawing

    /** Turns rows into views: name, text below, switch at the end. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v;
            if (l == null) {
                l = new LinearLayout(Start.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(12), dp(7), dp(12), dp(7)); l.setMinimumHeight(dp(44));
                LinearLayout m = new LinearLayout(Start.this); m.setOrientation(LinearLayout.VERTICAL); for (int n = 0; n < 2; n++) { TextView x = new TextView(Start.this); x.setTextSize(n == 0 ? 17 : 14); m.addView(x); } l.addView(m, new LinearLayout.LayoutParams(0, -2, 1));
                TextView t = new TextView(Start.this); t.setTextSize(22); t.setPadding(dp(8), 0, 0, 0); l.addView(t);
            }
            Row r = rows.get(i); LinearLayout m = (LinearLayout) l.getChildAt(0); TextView a = (TextView) m.getChildAt(0), b = (TextView) m.getChildAt(1), end = (TextView) l.getChildAt(1);
            a.setTextColor(k.text); b.setTextColor(k.soft()); end.setTextColor(k.text); a.setText(r.name); b.setText(r.more); b.setVisibility(r.more == null ? View.GONE : View.VISIBLE); end.setText(r.on == null ? "" : r.on ? "☑" : "☐"); end.setVisibility(r.on == null ? View.GONE : View.VISIBLE); return l;
        }
    }

    /** The first and the last page: the accent colour, the pony in the grass and a few words. */
    private final class Art extends View {
        private Flip.Meadow meadow; private final Flip f = new Flip(k.accent); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Art(Context c) { super(c); setFocusable(true); setDefaultFocusHighlightEnabled(false); p.setTextAlign(Paint.Align.CENTER); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { meadow = new Flip.Meadow(w, h, k.accent, k.accent, Flip.INK, 9, 250, 500, 0, 470, 60); }
        @Override protected void onDraw(Canvas c) {
            meadow.draw(c); float u = getWidth() / 480f; p.setColor(f.on); p.setTypeface(Flip.bold());
            line(c, page == DONE ? tr(R.string.s_ready) : "PonyDroidOS", 58 * u, 86 * u, u); p.setTypeface(android.graphics.Typeface.DEFAULT); line(c, tr(page == DONE ? R.string.s_ready_sub : R.string.s_welcome), 25 * u, 132 * u, u);
        }
        /** One line in the middle, smaller when it would not fit. */
        private void line(Canvas c, String s, float size, float y, float u) { p.setTextSize(size); float w = p.measureText(s), room = getWidth() - 32 * u; if (w > room) p.setTextSize(size * room / w); c.drawText(s, getWidth() / 2f, y, p); }
    }
}
