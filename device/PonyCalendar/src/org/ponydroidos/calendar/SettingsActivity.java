// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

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
import android.provider.Settings;

/** Settings, as a plain Android settings screen. */
public class SettingsActivity extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(tr(R.string.settings));
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Prefs()).commit();
    }

    /** The list of settings. */
    public static class Prefs extends PreferenceFragment {
        /** Adds the rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b);
            getPreferenceManager().setSharedPreferencesName("calendar");
            Context c = getActivity();
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(c);
            setPreferenceScreen(s);
            s.addPreference(list(c, "start", tr(R.string.s_start), "month", new String[]{tr(R.string.month), tr(R.string.agenda)}, new String[]{"month", "agenda"}));
            s.addPreference(list(c, "week_start", tr(R.string.s_week_start), "auto",
                    new String[]{tr(R.string.s_auto), tr(R.string.s_sat), tr(R.string.s_sun), tr(R.string.s_mon)}, new String[]{"auto", "sat", "sun", "mon"}));
            SwitchPreference wn = new SwitchPreference(c); wn.setKey("week_numbers"); wn.setTitle(tr(R.string.s_week_numbers)); wn.setDefaultValue(false);
            s.addPreference(wn);
            s.addPreference(list(c, "length", tr(R.string.s_length), "60", new String[]{tr(R.string.n_min, 15), tr(R.string.n_min, 30), tr(R.string.one_hour),
                    tr(R.string.n_min, 90), tr(R.string.two_hours)}, new String[]{"15", "30", "60", "90", "120"}));
            s.addPreference(reminders(c, "rem_default", tr(R.string.s_rem_default), "10", Ev.TIMED, false));
            s.addPreference(reminders(c, "rem_allday", tr(R.string.s_rem_allday), "900", Ev.ALLDAY, true));
            s.addPreference(list(c, "snooze", tr(R.string.s_snooze), "5", new String[]{tr(R.string.n_min, 5), tr(R.string.n_min, 10), tr(R.string.n_min, 15),
                    tr(R.string.n_min, 30), tr(R.string.one_hour)}, new String[]{"5", "10", "15", "30", "60"}));
            Preference sound = new Preference(c); sound.setTitle(tr(R.string.s_sound)); sound.setSummary(tr(R.string.s_sound_sum));
            sound.setOnPreferenceClickListener(p -> {
                Alerts.channel(c);
                startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, Alerts.CHANNEL));
                return true;
            });
            s.addPreference(sound);
            Preference cals = new Preference(c); cals.setTitle(tr(R.string.calendars)); cals.setSummary(tr(R.string.s_calendars_sum));
            cals.setOnPreferenceClickListener(p -> { startActivity(new Intent(c, CalendarsActivity.class)); return true; });
            s.addPreference(cals);
            Preference about = new Preference(c); about.setTitle(tr(R.string.s_about)); about.setSummary(tr(R.string.s_about_sum)); about.setSelectable(false);
            s.addPreference(about);
        }

        /** A setting with a list of choices. */
        private static ListPreference list(Context c, String key, String title, String def, String[] names, String[] values) {
            ListPreference l = new ListPreference(c); l.setKey(key); l.setTitle(title); l.setDialogTitle(title); l.setDefaultValue(def);
            l.setEntries(names); l.setEntryValues(values); l.setSummary("%s"); l.setPersistent(true);
            return l;
        }
        /** A setting for the usual reminder. */
        private static ListPreference reminders(Context c, String key, String title, String def, int[] mins, boolean allDay) {
            String[] n = new String[mins.length], v = new String[mins.length];
            for (int i = 0; i < mins.length; i++) { n[i] = Ev.reminder(mins[i], allDay); v[i] = String.valueOf(mins[i]); }
            return list(c, key, title, def, n, v);
        }
    }
}
