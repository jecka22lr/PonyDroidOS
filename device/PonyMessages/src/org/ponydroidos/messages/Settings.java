// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

/** The settings of the message app. */
public class Settings extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); setTitle(tr(R.string.settings)); if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true); if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit(); }
    /** The arrow in the title bar. */
    @Override public boolean onNavigateUp() { finish(); return true; }
    /** The list of settings. */
    public static class Page extends PreferenceFragment {
        /** Adds the rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b); getPreferenceManager().setSharedPreferencesName("messages"); PreferenceScreen s = getPreferenceManager().createPreferenceScreen(getActivity()); setPreferenceScreen(s); Context c = getActivity();
            Preference n = new Preference(c); n.setTitle(tr(R.string.notifications)); n.setSummary(tr(R.string.notifications_sum)); n.setIntent(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.getPackageName())); s.addPreference(n);
            add(s, "reports", false, R.string.reports, R.string.reports_sum); add(s, "group", Post.group(c), R.string.group, R.string.group_sum); add(s, "auto", true, R.string.auto, R.string.auto_sum); add(s, "roaming", false, R.string.roaming, R.string.roaming_sum); s.findPreference("roaming").setDependency("auto");
        }
        /** Adds one switch. */
        private void add(PreferenceScreen s, String key, boolean on, int title, int sum) { SwitchPreference p = new SwitchPreference(getActivity()); p.setKey(key); p.setDefaultValue(on); p.setTitle(tr(title)); p.setSummary(tr(sum)); s.addPreference(p); }
    }
}
