// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.setup;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.preference.EditTextPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.SwitchPreference;
import android.text.InputFilter;
import android.util.Log;
import android.widget.EditText;
import android.widget.Toast;

import org.ponydroidos.look.PonyFace;
import org.ponydroidos.look.PonyLook;
import org.ponydroidos.look.SettingsPage;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.Consumer;

/** Settings > Advanced customisation: a clock face and colours of one's own. */
@SuppressWarnings("deprecation")
public class Custom extends Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit(); }

    public static class Page extends SettingsPage {
        private static final String[] COLOURS = {"FFFFFF", "14181E", "C62828", "FB8C00", "FDD835", "43A047", "1E88E5", "8E24AA", "F06292"};
        private static final int FONT = 1, MOST = 24 << 20;
        private Context c; private PreferenceCategory cat;

        @Override public void onCreate(Bundle b) {
            super.onCreate(b); c = getActivity(); setPreferenceScreen(getPreferenceManager().createPreferenceScreen(c));

            cat(R.string.face);
            add(new Preference(c), R.string.clock).setIntent(new Intent(c, SetupActivity.class).putExtra(SetupActivity.CLOCK, true));
            String[] f = PonyFace.changes(c);
            colour(R.string.colour, f[2], v -> face(2, v));
            list(R.string.size, f[0].isEmpty() ? "1" : f[0], new String[]{"0", "1", "2"}, new String[]{tr(R.string.small), tr(R.string.normal), tr(R.string.large)}, v -> face(0, v));
            list(R.string.place, f[1].isEmpty() ? "0" : f[1], new String[]{"0", "1", "2"}, new String[]{tr(R.string.bottom), tr(R.string.middle), tr(R.string.top)}, v -> face(1, v));
            SwitchPreference date = new SwitchPreference(c); date.setPersistent(false); date.setChecked(!f[3].equals("0")); date.setOnPreferenceChangeListener((p, v) -> { face(3, (Boolean) v ? "" : "0"); return true; }); add(date, R.string.date);
            EditTextPreference words = new EditTextPreference(c); words.setPersistent(false); words.setText(f[4]); words.setSummary(f[4]); words.setDialogTitle(tr(R.string.words)); words.getEditText().setSingleLine(); words.getEditText().setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
            words.setOnPreferenceChangeListener((p, v) -> { face(4, v.toString().trim()); p.setSummary(v.toString().trim()); return true; }); add(words, R.string.words);
            Preference font = add(new Preference(c), R.string.font); font.setSummary(tr(R.string.font_hint));
            font.setOnPreferenceClickListener(p -> { try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), FONT); } catch (RuntimeException e) { Log.w(Look.TAG, "font", e); say(R.string.could_not); } return true; });

            cat(R.string.colours);
            for (Object[] o : new Object[][]{{"accent", R.string.accent}, {"sel", R.string.sel}, {"bar", R.string.bars}}) colour((Integer) o[1], own((String) o[0]), v -> look((String) o[0], v));
            add(new Preference(c), R.string.undo).setOnPreferenceClickListener(p -> { Sys.sysStrPut(c, PonyLook.COLOURS, null); Look.colours(c); getActivity().recreate(); return true; });

            cat(R.string.outer);
            add(new Preference(c), R.string.outer).setIntent(new Intent().setClassName("org.ponydroidos.outerlab", "org.ponydroidos.outerlab.LabActivity"));
        }

        private void cat(int title) { cat = new SettingsPage.Band(c); cat.setTitle(tr(title)); getPreferenceScreen().addPreference(cat); }
        private <T extends Preference> T add(T x, int title) { x.setTitle(tr(title)); cat.addPreference(x); return x; }
        private void say(int text) { Toast.makeText(c, tr(text), Toast.LENGTH_SHORT).show(); }
        private ListPreference list(int title, String now, String[] values, String[] names, Consumer<String> put) {
            ListPreference x = new ListPreference(c); x.setPersistent(false); x.setEntryValues(values); x.setEntries(names); x.setSummary("%s"); x.setDialogTitle(tr(title)); x.setValue(now);
            x.setOnPreferenceChangeListener((p, v) -> { put.accept((String) v); return true; }); return add(x, title);
        }
        /** The theme's own, one of nine, or a code. */
        private void colour(int title, String now, Consumer<String> put) {
            int n = COLOURS.length; String[] v = new String[n + 2], names = new String[n + 2]; v[0] = ""; names[0] = tr(R.string.theme_own); String[] said = getResources().getStringArray(R.array.colour_names);
            for (int i = 0; i < n; i++) { v[i + 1] = COLOURS[i]; names[i + 1] = said[i]; } v[n + 1] = "code"; names[n + 1] = tr(R.string.own_code);
            ListPreference x = list(title, now, v, names, put); if (x.getEntry() == null) x.setSummary("#" + now);
            x.setOnPreferenceChangeListener((p, o) -> {
                if (!"code".equals(o)) { x.setSummary("%s"); put.accept((String) o); return true; }
                EditText e = new EditText(c); e.setSingleLine(); e.setHint(tr(R.string.code_hint)); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
                new AlertDialog.Builder(c).setTitle(tr(title)).setView(e).setNegativeButton(android.R.string.cancel, null).setPositiveButton(android.R.string.ok, (d, w) -> {
                    String s = e.getText().toString().trim().replace("#", "").toUpperCase(java.util.Locale.ROOT); if (!s.matches("[0-9A-F]{6}")) { say(R.string.code_hint); return; } x.setValue(null); x.setSummary("#" + s); put.accept(s);
                }).show(); return false;
            });
        }

        private void face(int n, String v) { String[] f = PonyFace.changes(c); f[n] = v; Sys.sysStrPut(c, PonyFace.CHANGES, String.join(",", f)); }
        private String own(String key) { String s = Sys.sysStr(c, PonyLook.COLOURS); if (s != null) for (String p : s.split(",")) if (p.startsWith(key + "=")) return p.substring(key.length() + 1); return ""; }
        private void look(String key, String v) {
            StringBuilder s = new StringBuilder(); for (String k : new String[]{"accent", "sel", "bar"}) { String x = k.equals(key) ? v : own(k); if (!x.isEmpty()) s.append(s.length() > 0 ? "," : "").append(k).append('=').append(x); }
            Sys.sysStrPut(c, PonyLook.COLOURS, s.length() == 0 ? null : s.toString()); Look.colours(c); getActivity().recreate();
        }

        /** Copied beside the real one first, and only used when Android can read it. */
        @Override public void onActivityResult(int req, int res, Intent i) {
            super.onActivityResult(req, res, i); if (req != FONT || res != RESULT_OK || i == null || i.getData() == null) return;
            android.net.Uri from = i.getData(); Activity a = getActivity();
            new Thread(() -> {
                File part = new File(PonyFace.FONT + ".part"); boolean ok = false;
                try (InputStream in = a.getContentResolver().openInputStream(from); FileOutputStream out = new FileOutputStream(part)) {
                    byte[] b = new byte[16384]; int all = 0; for (int n; (n = in.read(b)) > 0; ) { if ((all += n) > MOST) throw new IOException("too big"); out.write(b, 0, n); }
                    out.getFD().sync(); Typeface t = new Typeface.Builder(part).build(); ok = t != null && part.setReadable(true, false) && part.renameTo(new File(PonyFace.FONT));
                } catch (IOException | RuntimeException e) { Log.w(Look.TAG, "font", e); }
                part.delete(); if (ok) { Sys.sysStrPut(a, PonyFace.KEY, null); Sys.sysStrPut(a, PonyFace.KEY, PonyFace.OWN); }   // told even when it was on already
                boolean done = ok; a.runOnUiThread(() -> Toast.makeText(a, tr(done ? R.string.own_font : R.string.not_a_font), Toast.LENGTH_SHORT).show());
            }, "font").start();
        }
    }
}
