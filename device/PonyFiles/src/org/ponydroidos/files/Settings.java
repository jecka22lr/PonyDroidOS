// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

/** Settings, on Android's own settings screens. */
@SuppressWarnings("deprecation")
public class Settings extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); setTitle(tr(R.string.settings));
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit();
    }
    /** The settings, built in code because they are so few. */
    public static class Page extends PreferenceFragment {
        private SwitchPreference root, write;
        /** Adds the switches; root comes last and warns first. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b); getPreferenceManager().setSharedPreferencesName("files");
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(getActivity()); setPreferenceScreen(s);
            sw(s, "hidden", R.string.show_hidden, R.string.show_hidden_sub, false);
            sw(s, "thumbs", R.string.thumbnails, R.string.thumbnails_sub, true);
            PreferenceCategory c = new PreferenceCategory(getActivity()); c.setTitle(tr(R.string.root)); s.addPreference(c);
            root = sw(c, "root", R.string.root_browse, R.string.root_browse_sub, false);
            write = sw(c, "root_write", R.string.root_change, R.string.root_change_sub, false); write.setEnabled(root.isChecked());
            root.setOnPreferenceChangeListener((p, v) -> {
                if (!(Boolean) v) { write.setChecked(false); write.setEnabled(false); Root.mayWrite = false; return true; }
                root.setEnabled(false); root.setSummary(tr(R.string.root_asking));
                new Thread(() -> {                                    // the root app shows its question now
                    boolean ok = Root.works(); Activity a = getActivity(); if (a == null) return;
                    a.runOnUiThread(() -> { root.setEnabled(true); root.setSummary(tr(ok ? R.string.root_browse_sub : R.string.root_none)); root.setChecked(ok); write.setEnabled(ok); });
                }).start();
                return false;
            });
            write.setOnPreferenceChangeListener((p, v) -> {
                if (!(Boolean) v) { Root.mayWrite = false; return true; }
                new AlertDialog.Builder(getActivity()).setTitle(tr(R.string.root_change)).setMessage(tr(R.string.root_warning))
                        .setPositiveButton(tr(R.string.allow), (d, w) -> { write.setChecked(true); Root.mayWrite = true; }).setNegativeButton(android.R.string.cancel, null).show();
                return false;
            });
        }
        /** Adds one switch. */
        private SwitchPreference sw(android.preference.PreferenceGroup g, String key, int title, int sub, boolean def) {
            SwitchPreference p = new SwitchPreference(getActivity()); p.setKey(key); p.setTitle(tr(title)); p.setSummary(tr(sub)); p.setDefaultValue(def); g.addPreference(p); return p;
        }
    }
}
