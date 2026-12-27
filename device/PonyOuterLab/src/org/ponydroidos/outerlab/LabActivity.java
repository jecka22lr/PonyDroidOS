/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.EditTextPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.SwitchPreference;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.ponydroidos.look.SettingsPage;

/** Settings of the outer screen, on Android's own settings screens like the rest of the phone. */
@SuppressWarnings("deprecation")
public class LabActivity extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        OuterService.start(this);
        setTitle(tr(R.string.outer_screen));
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit();
    }

    /** The list of settings. */
    public static class Page extends SettingsPage implements SharedPreferences.OnSharedPreferenceChangeListener {
        private Context c;
        private SharedPreferences p;
        private PreferenceCategory cat;

        /** Adds the rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b);
            c = getActivity();
            getPreferenceManager().setSharedPreferencesName("outer");
            p = getPreferenceManager().getSharedPreferences();
            setPreferenceScreen(getPreferenceManager().createPreferenceScreen(c));

            cat(R.string.outer_screen);
            open(R.string.clock_faces, Gallery.CLOCK);
            text("own_words", R.string.own_words);
            row(R.string.my_screens, this::screens);
            row(R.string.ln_first, this::menu);
            list("panel_bright", R.string.brightness, 86, new int[]{20, 86, 127}, R.string.low, R.string.normal, R.string.high);
            toggle("night_dim", false, R.string.dim_at_night);
            list("idle_mode", R.string.when_idle_show, 3, new int[]{3, 1, 0}, R.string.panel_off, R.string.idle_clock, R.string.idle_moving);
            toggle("stealth", false, R.string.stealth);

            cat(R.string.calls_and_notifications);
            toggle("real_notifs", true, R.string.notifications);
            toggle("call_card", true, R.string.show_incoming_and_ongoing_calls);
            toggle("lid_answer", true, R.string.opening_the_lid_answers_after_you_saw);
            toggle("lid_end_call", true, R.string.closing_the_lid_ends_the_call_not);

            cat(R.string.battery_and_charging);
            toggle("chg_screen", true, R.string.charging_screen_while_plugged_in);
            open(R.string.charging_screen_title, Gallery.CHARGE);
            toggle("ds_on", false, R.string.deep_standby_radios_off_after_the_lid).setSummary(tr(R.string.never_while_music_plays_or_a_call));

            cat(R.string.launcher_and_apps);
            toggle("np_jump", true, R.string.jump_to_now_playing_when_music_starts);
            toggle("rec_privacy", false, R.string.privacy_mode_recording_once_then_the_panel);

            cat(R.string.find_my_phone);
            text("fmp_name", R.string.your_name);
            text("fmp_number", R.string.a_number_to_call);
            text("fmp_word", R.string.secret_word_for_ring_by_text_4);
        }

        @Override public void onResume() { super.onResume(); p.registerOnSharedPreferenceChangeListener(this); }
        @Override public void onPause() { p.unregisterOnSharedPreferenceChangeListener(this); super.onPause(); }
        /** The outer screen follows at once. */
        @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
            OuterService s = OuterService.instance;
            if (s != null) s.settingChanged(key);
        }

        /** Adds a heading; the rows after it go below it. */
        private void cat(int title) { cat = new SettingsPage.Band(c); cat.setTitle(tr(title)); getPreferenceScreen().addPreference(cat); }
        /** Adds a row. */
        private <T extends Preference> T add(T x, int title) { x.setTitle(tr(title)); cat.addPreference(x); return x; }
        /** A row that does something. */
        private void row(int title, Runnable r) { add(new Preference(c), title).setOnPreferenceClickListener(x -> { r.run(); return true; }); }
        /** A row that opens the previews of one kind. */
        private void open(int title, int kind) { add(new Preference(c), title).setIntent(new Intent(c, Gallery.class).putExtra(Gallery.EXTRA, kind)); }
        /** A switch. */
        private SwitchPreference toggle(String key, boolean on, int title) {
            SwitchPreference x = new SwitchPreference(c); x.setKey(key); x.setDefaultValue(on); return add(x, title);
        }
        /** A list. The outer screen reads numbers, Android's list only keeps texts. */
        private void list(String key, int title, int def, int[] values, int... names) {
            ListPreference x = new ListPreference(c); String[] v = new String[values.length], n = new String[values.length];
            for (int i = 0; i < v.length; i++) { v[i] = String.valueOf(values[i]); n[i] = tr(names[i]); }
            x.setPersistent(false); x.setEntryValues(v); x.setEntries(n); x.setSummary("%s"); x.setDialogTitle(tr(title)); x.setValue(String.valueOf(p.getInt(key, def)));
            x.setOnPreferenceChangeListener((y, o) -> { p.edit().putInt(key, Integer.parseInt((String) o)).apply(); return true; }); add(x, title);
        }
        /** A text. */
        private void text(String key, int title) {
            EditTextPreference x = new EditTextPreference(c); x.setKey(key); x.setDialogTitle(tr(title)); add(x, title);
        }

        /** Which screens the side key goes through. The clock is what is left when all are off. */
        private void screens() {
            List<Integer> all = Lib.ORDER, on = Lib.ints(p.getString("rot_on", Lib.DEFAULT_ROT));
            String[] names = new String[all.size()]; boolean[] is = new boolean[names.length];
            for (int i = 0; i < names.length; i++) { names[i] = Lib.label(Lib.SCENES[all.get(i)]); is[i] = on.contains(all.get(i)); }
            new AlertDialog.Builder(c).setTitle(tr(R.string.my_screens)).setMultiChoiceItems(names, is, (d, i, yes) -> {
                on.remove(all.get(i)); if (yes) on.add(all.get(i));
                p.edit().putString("rot_on", Lib.csv(on)).apply();
            }).show();
        }

        /** Which apps come first when the side key is held. */
        private void menu() {
            Launcher.Item[] all = Applets.every(); List<String> on = new ArrayList<>(Arrays.asList(p.getString("ln_first", Applets.FIRST).split(",")));
            String[] names = new String[all.length]; boolean[] is = new boolean[all.length];
            for (int i = 0; i < all.length; i++) { names[i] = all[i].label; is[i] = on.contains(all[i].id); }
            on.removeIf(id -> Arrays.stream(all).noneMatch(x -> x.id.equals(id)));
            new AlertDialog.Builder(c).setTitle(tr(R.string.ln_first)).setMultiChoiceItems(names, is, (d, i, yes) -> {
                on.remove(all[i].id);
                if (yes && on.size() < Applets.MOST) on.add(all[i].id);
                else if (yes) { is[i] = false; ((AlertDialog) d).getListView().setItemChecked(i, false); }
                p.edit().putString("ln_first", TextUtils.join(",", on)).apply();
            }).show();
        }
    }
}
