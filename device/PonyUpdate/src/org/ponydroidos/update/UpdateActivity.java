package org.ponydroidos.update;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.EditTextPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

import java.text.DateFormat;
import java.util.Date;

/** System updates: this build, the latest release, Check now, Download, how to flash, the daily check switch.
 *  A plain Android 11 Settings screen (DeviceDefault, so it follows the phone's theme). */
public class UpdateActivity extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        CheckJob.schedule(this);
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Screen()).commit();
    }

    /** The page about updates. */
    public static class Screen extends PreferenceFragment {
        Preference latest, download, check;

        /** Adds the rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b);
            getPreferenceManager().setSharedPreferencesName("update");
            PreferenceScreen s = getPreferenceManager().createPreferenceScreen(getActivity());
            setPreferenceScreen(s);
            PreferenceCategory now = cat(s, tr(R.string.this_phone));
            Preference build = new Preference(getActivity());
            build.setTitle(tr(R.string.ponydroidos_build)); build.setSummary(DateFormat.getDateTimeInstance().format(new Date(Build.TIME)) + "\n" + Build.DISPLAY);
            build.setSelectable(false); now.addPreference(build);
            PreferenceCategory up = cat(s, tr(R.string.updates));
            latest = new Preference(getActivity()); latest.setTitle(tr(R.string.latest_release));
            latest.setOnPreferenceClickListener(p -> { notes(); return true; }); up.addPreference(latest);
            download = new Preference(getActivity()); download.setTitle(tr(R.string.download));
            download.setOnPreferenceClickListener(p -> {
                String u = Check.prefs(getActivity()).getString("url", "");
                if (!u.isEmpty()) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
                return true;
            });
            up.addPreference(download);
            check = new Preference(getActivity()); check.setTitle(tr(R.string.check_now));
            check.setOnPreferenceClickListener(p -> { checkNow(); return true; }); up.addPreference(check);
            Preference how = new Preference(getActivity()); how.setTitle(tr(R.string.how_to_install_an_update));
            how.setSummary(tr(R.string.on_a_computer_the_sd_card_fastboot));
            how.setOnPreferenceClickListener(p -> {
                new AlertDialog.Builder(getActivity()).setTitle(tr(R.string.installing_an_update)).setMessage(
                        tr(R.string.t_1_download_the_update_on_a_computer))
                        .setPositiveButton(android.R.string.ok, null).show();
                return true;
            });
            up.addPreference(how);
            PreferenceCategory opt = cat(s, tr(R.string.options));
            SwitchPreference auto = new SwitchPreference(getActivity());
            auto.setKey("auto"); auto.setTitle(tr(R.string.check_once_a_day)); auto.setSummary(tr(R.string.only_with_a_network_and_a_battery));
            auto.setDefaultValue(true);
            auto.setOnPreferenceChangeListener((p, v) -> { getActivity().getWindow().getDecorView().post(() -> CheckJob.schedule(getActivity())); return true; });
            opt.addPreference(auto);
            EditTextPreference repo = new EditTextPreference(getActivity());
            repo.setKey("repo"); repo.setTitle(tr(R.string.release_source_github)); repo.setDefaultValue(Check.DEFAULT_REPO);
            repo.setSummary(Check.prefs(getActivity()).getString("repo", Check.DEFAULT_REPO));
            repo.setOnPreferenceChangeListener((p, v) -> { p.setSummary(v.toString()); return true; });
            opt.addPreference(repo);
            refresh(null);
        }

        /** Adds a heading. */
        PreferenceCategory cat(PreferenceScreen s, String t) { PreferenceCategory c = new PreferenceCategory(getActivity()); c.setTitle(t); s.addPreference(c); return c; }

        /** Shows what is known: the last build, and when we looked. */
        void refresh(String error) {
            SharedPreferences p = Check.prefs(getActivity());
            String name = p.getString("name", "");
            long checked = p.getLong("checked", 0);
            String when = checked == 0 ? "never" : DateFormat.getDateTimeInstance().format(new Date(checked));
            if (name.isEmpty()) latest.setSummary(tr(R.string.last_checked, error != null ? error : tr(R.string.no_release_found_yet), when));
            else latest.setSummary(tr(R.string.last_checked_centre_whats_new, name + (p.getBoolean("newer", false) ? "  " + tr(R.string.newer_than_this_phone) : "  " + tr(R.string.you_have_it)), when));
            download.setEnabled(p.getBoolean("newer", false) && !p.getString("url", "").isEmpty());
            download.setSummary(download.isEnabled() ? tr(R.string.opens_the_download_in_the_browser) : tr(R.string.nothing_newer_to_download));
        }

        /** Looks right now. */
        void checkNow() {
            check.setSummary(tr(R.string.checking));
            new Thread(() -> {
                String err = Check.run(getActivity(), false);
                if (getActivity() != null) getActivity().runOnUiThread(() -> { check.setSummary(null); refresh(err); });
            }).start();
        }

        /** Shows what is new in the last build. */
        void notes() {
            SharedPreferences p = Check.prefs(getActivity());
            if (p.getString("name", "").isEmpty()) return;
            String notes = p.getString("notes", "");
            new AlertDialog.Builder(getActivity()).setTitle(p.getString("name", "")).setMessage(notes.isEmpty() ? tr(R.string.no_notes) : notes)
                    .setPositiveButton(android.R.string.ok, null)
                    .setNeutralButton(tr(R.string.open_on_github), (d, w) -> { String u = p.getString("page", ""); if (!u.isEmpty()) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); })
                    .show();
        }
    }
}
