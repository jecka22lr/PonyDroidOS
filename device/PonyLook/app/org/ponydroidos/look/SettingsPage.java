// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.content.Context;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceGroup;
import android.view.View;
import android.widget.TextView;

/** A settings page with the same rows as our other lists. */
public class SettingsPage extends PreferenceFragment {
    /** Before the list is made. */
    @Override public void onActivityCreated(Bundle b) { if (getPreferenceScreen() != null) dress(getPreferenceScreen()); super.onActivityCreated(b); }

    private static void dress(PreferenceGroup g) {
        for (int i = 0; i < g.getPreferenceCount(); i++) {
            Preference p = g.getPreference(i);
            if (p instanceof PreferenceGroup) dress((PreferenceGroup) p);
            if (!(p instanceof Band)) p.setLayoutResource(R.layout.pony_row);
        }
    }

    /** A section's name, on the band of the theme. */
    public static final class Band extends PreferenceCategory {
        public Band(Context c) { super(c); setLayoutResource(R.layout.pony_band); }
        @Override protected void onBindView(View v) {
            super.onBindView(v); PonyLook k = new PonyLook(getContext()); v.setBackgroundColor(k.section()); ((TextView) v).setTextColor(k.sectionText());
        }
    }
}
