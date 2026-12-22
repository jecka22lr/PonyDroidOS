// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

import org.ponydroidos.clock.engine.Alarm;
import org.ponydroidos.clock.engine.Prefs;

/** Settings, on Android's own settings screens so they look like the rest of the phone and follow the theme. */
@SuppressWarnings("deprecation")
public class Settings extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Prefs.init(this);
        setTitle(tr(R.string.settings));
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit();
    }

    /** The list of settings. */
    public static class Page extends PreferenceFragment {
        private static final int ALARM_SOUND = 1, TIMER_SOUND = 2;
        private Preference alarmSound, timerSound;

        /** Adds the rows. The settings are kept where they can be read before the phone is unlocked, or no alarm would ring after a restart. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b);
            getPreferenceManager().setStorageDeviceProtected();
            getPreferenceManager().setSharedPreferencesName("clock");
            Context c = getActivity();
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(c);
            setPreferenceScreen(s);

            PreferenceCategory alarms = cat(s, R.string.alarms);
            String[] min = {"1", "5", "10", "15", "20", "25", "30", "-1"};
            list(alarms, Prefs.SILENCE, R.string.silence_after, "10", min, minutes(min, true));
            String[] snooze = {"1", "2", "3", "4", "5", "10", "15", "20", "25", "30"};
            list(alarms, Prefs.SNOOZE, R.string.snooze_length, "10", snooze, minutes(snooze, false));
            String[] cres = {"0", "5", "10", "15", "20", "30", "45", "60"};
            list(alarms, Prefs.CRESCENDO, R.string.crescendo, "0", cres, seconds(cres));
            alarmSound = new Preference(c);
            alarmSound.setTitle(tr(R.string.default_alarm_sound));
            alarmSound.setOnPreferenceClickListener(p -> { pick(RingtoneManager.TYPE_ALARM, Prefs.getDefaultAlarmRingtoneUri(), ALARM_SOUND); return true; });
            alarms.addPreference(alarmSound);
            list(alarms, Prefs.KEYS, R.string.side_volume_keys, "1", new String[]{"1", "2", "0"},
                    new String[]{tr(R.string.snooze), tr(R.string.stop), tr(R.string.do_nothing)});

            PreferenceCategory timers = cat(s, R.string.tab_timer);
            timerSound = new Preference(c);
            timerSound.setTitle(tr(R.string.timer_sound));
            timerSound.setOnPreferenceClickListener(p -> { pick(RingtoneManager.TYPE_ALARM, Prefs.getTimerRingtoneUri(), TIMER_SOUND); return true; });
            timers.addPreference(timerSound);
            list(timers, Prefs.TIMER_CRESCENDO, R.string.crescendo, "0", cres, seconds(cres));
            SwitchPreference vib = new SwitchPreference(c);
            vib.setKey(Prefs.TIMER_VIBRATE); vib.setTitle(tr(R.string.vibrate)); vib.setDefaultValue(false);
            timers.addPreference(vib);

            PreferenceCategory exp = cat(s, R.string.experimental);
            ListPreference flip = list(exp, Prefs.FLIP, R.string.face_down_setting, "0", new String[]{"0", "1", "2"},
                    new String[]{tr(R.string.do_nothing), tr(R.string.snooze), tr(R.string.stop)});
            flip.setSummary(null);
            flip.setSummary(tr(R.string.face_down_summary, flip.getEntry()));
            flip.setOnPreferenceChangeListener((p, v) -> {
                int i = flip.findIndexOfValue((String) v);
                flip.setSummary(tr(R.string.face_down_summary, flip.getEntries()[i]));
                return true;
            });
            sounds();
        }

        /** Adds a heading. */
        private PreferenceCategory cat(PreferenceScreen s, int title) {
            PreferenceCategory c = new PreferenceCategory(getActivity());
            c.setTitle(tr(title));
            s.addPreference(c);
            return c;
        }
        /** A setting with a list of choices. */
        private ListPreference list(PreferenceCategory cat, String key, int title, String def, String[] values, String[] names) {
            ListPreference l = new ListPreference(getActivity());
            l.setKey(key); l.setTitle(tr(title)); l.setDialogTitle(tr(title));
            l.setEntryValues(values); l.setEntries(names); l.setDefaultValue(def);
            l.setSummary("%s");
            cat.addPreference(l);
            if (l.getValue() == null) l.setValue(def);
            return l;
        }
        /** Numbers as minutes. */
        private static String[] minutes(String[] v, boolean never) {
            String[] r = new String[v.length];
            for (int i = 0; i < v.length; i++) r[i] = never && v[i].equals("-1") ? tr(R.string.never) : tr(R.string.n_minutes, v[i]);
            return r;
        }
        /** Numbers as seconds. */
        private static String[] seconds(String[] v) {
            String[] r = new String[v.length];
            for (int i = 0; i < v.length; i++) r[i] = v[i].equals("0") ? tr(R.string.off) : tr(R.string.n_seconds, v[i]);
            return r;
        }

        /** Asks Android for a sound. */
        private void pick(int type, Uri current, int req) {
            Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, req == ALARM_SOUND)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Alarm.NO_RINGTONE_URI.equals(current) ? null : current);
            try { startActivityForResult(i, req); } catch (android.content.ActivityNotFoundException e) { }
        }
        /** The sound that was picked. */
        @Override public void onActivityResult(int req, int res, Intent data) {
            if (res != Activity.RESULT_OK || data == null) return;
            Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (req == ALARM_SOUND) Prefs.setDefaultAlarmRingtoneUri(u);
            else if (req == TIMER_SOUND) Prefs.setTimerRingtoneUri(u);
            sounds();
        }
        /** Shows which sounds are set. */
        private void sounds() {
            alarmSound.setSummary(AlarmEditor.soundName(Prefs.getDefaultAlarmRingtoneUri()));
            Uri t = Prefs.getTimerRingtoneUri();
            timerSound.setSummary("android.resource".equals(t.getScheme()) ? tr(R.string.timer_sound_own) : AlarmEditor.soundName(t));
        }
    }
}
