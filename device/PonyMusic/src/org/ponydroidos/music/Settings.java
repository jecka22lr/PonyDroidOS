// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

/** The settings of the music app. */
public class Settings extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); setTitle(tr(R.string.settings)); if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true); if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit(); }
    /** The arrow in the title bar. */
    @Override public boolean onNavigateUp() { finish(); return true; }
    /** The list of settings. */
    public static class Page extends PreferenceFragment {
        /** Adds the rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b); getPreferenceManager().setSharedPreferencesName("music"); Context c = getActivity(); PreferenceScreen s = getPreferenceManager().createPreferenceScreen(c); setPreferenceScreen(s);
            Preference e = new Preference(c); e.setTitle(tr(R.string.equalizer)); e.setIntent(new Intent(c, Eq.class)); s.addPreference(e);
            ListPreference l = new ListPreference(c); l.setPersistent(false); l.setTitle(tr(R.string.level)); l.setDialogTitle(tr(R.string.level)); String[] n = {tr(R.string.level_off), tr(R.string.level_song), tr(R.string.level_album)}; l.setEntries(n); l.setEntryValues(new String[]{"0", "1", "2"}); int v = Library.prefs(c).getInt("level", 1); l.setValue("" + v); l.setSummary(n[v]); l.setOnPreferenceChangeListener((p, x) -> { int i = Integer.parseInt((String) x); Library.prefs(c).edit().putInt("level", i).apply(); l.setSummary(n[i]); Player.sound(c); return true; }); s.addPreference(l);
            SwitchPreference p = new SwitchPreference(c); p.setKey("short"); p.setDefaultValue(false); p.setTitle(tr(R.string.short_ones)); p.setSummary(tr(R.string.short_sum)); p.setOnPreferenceChangeListener((x, on) -> { Library.forget(); return true; }); s.addPreference(p);
            Preference a = new Preference(c); a.setTitle(tr(R.string.about)); a.setSummary(tr(R.string.about_text)); a.setSelectable(false); s.addPreference(a);
        }
    }
}
