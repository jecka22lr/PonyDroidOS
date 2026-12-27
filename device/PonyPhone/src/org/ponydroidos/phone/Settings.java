// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;
import android.telecom.TelecomManager;
import org.ponydroidos.look.SettingsPage;

/** The settings of the phone app; most of them are Android's own pages. */
public class Settings extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); setTitle(tr(R.string.settings)); if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit(); }
    /** The list of settings. */
    public static class Page extends SettingsPage {
        /** Adds the rows, only those that work on this phone. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b); PreferenceScreen s = getPreferenceManager().createPreferenceScreen(getActivity()); setPreferenceScreen(s); Context c = getActivity(); TelecomManager t = c.getSystemService(TelecomManager.class);
            add(s, R.string.speed, R.string.speed_sum, new Intent(c, Speed.class));
            SwitchPreference p = new SwitchPreference(c); p.setPersistent(false); p.setTitle(tr(R.string.tones)); p.setSummary(tr(R.string.tones_sum)); p.setChecked(Dial.tonesOn(c)); p.setOnPreferenceChangeListener((x, on) -> android.provider.Settings.System.putInt(c.getContentResolver(), android.provider.Settings.System.DTMF_TONE_WHEN_DIALING, (Boolean) on ? 1 : 0)); s.addPreference(p);
            add(s, R.string.ringtone, R.string.ringtone_sum, new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)); add(s, R.string.answers, R.string.answers_sum, new Intent(TelecomManager.ACTION_SHOW_RESPOND_VIA_SMS_SETTINGS)); add(s, R.string.blocked, R.string.blocked_sum, t.createManageBlockedNumbersIntent());
            add(s, R.string.operator, R.string.operator_sum, new Intent(TelecomManager.ACTION_SHOW_CALL_SETTINGS));
            SwitchPreference q = new SwitchPreference(c); q.setPersistent(false); q.setTitle(tr(R.string.own_screen)); q.setSummary(tr(R.string.own_screen_sum)); android.content.ComponentName own = new android.content.ComponentName(c, CallService.class);
            q.setChecked(c.getPackageManager().getComponentEnabledSetting(own) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED); s.addPreference(q);
            q.setOnPreferenceChangeListener((x, on) -> { c.getPackageManager().setComponentEnabledSetting(own, (Boolean) on ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP); return true; });
            add(s, R.string.call_screen, R.string.call_screen_sum, new Intent().setClassName("com.android.dialer", "com.android.dialer.app.settings.DialerSettingsActivity"));
        }
        /** Adds a row that opens another page. */
        private void add(PreferenceScreen s, int title, int sum, Intent i) { Preference p = new Preference(getActivity()); p.setTitle(tr(title)); p.setSummary(tr(sum)); p.setOnPreferenceClickListener(x -> { try { startActivity(i); } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "settings", e); } return true; }); s.addPreference(p); }
    }
}
