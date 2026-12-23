package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import android.os.Bundle;
import android.os.SystemProperties;
import android.preference.EditTextPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;
import android.text.Html;
import android.text.InputType;
import android.widget.CheckBox;

/** PonyDroidOS Tweaks: one list, plain system look. */
public class Main extends Activity {
    /** Shows the one page there is. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Page()).commit();
    }

    /** All of Tweaks: one page with headings. */
    public static class Page extends PreferenceFragment {
        private EditTextPreference mBg;
        private ListPreference mZram, mBoostLevel, mThermLimit;
        private SwitchPreference mBoostNow, mThermWarn, mThermUev;
        private Preference mTemps;
        private String mPendingSound;   // Settings key waiting for a picked file
        private final List<Runnable> mRefreshers = new ArrayList<>();

        /** name, label, built-in press label ("" = no press option), built-in hold label */
        private static final String[][] KEYS = {
            {"f1", tr(R.string.top_left_key), tr(R.string.notifications), tr(R.string.nothing)},
            {"f2", tr(R.string.top_right_key), tr(R.string.quick_settings), tr(R.string.nothing)},
            {"f3", tr(R.string.bottom_left_key), tr(R.string.brightness), tr(R.string.nothing)},
            {"f4", tr(R.string.bottom_right_key), tr(R.string.volume), tr(R.string.nothing)},
            {"side", tr(R.string.side_key_lid_open), tr(R.string.nothing), tr(R.string.nothing)},
            {"end", tr(R.string.end), "", tr(R.string.power_menu)},
            {"back", tr(R.string.back), "", tr(R.string.pointer)},
            {"home", tr(R.string.home), "", tr(R.string.pointer_grid)},
            {"recents", tr(R.string.recents), "", tr(R.string.sound_profiles)},   // K8o: Recents hold default
            {"star", "*", "", tr(R.string.nothing)},
            {"pound", "#", "", tr(R.string.nothing)},
        };
        private static final String[] ACT_LABELS = {tr(R.string.screenshot), tr(R.string.stealth_outer_screen_off), tr(R.string.sunlight_boost),
            tr(R.string.torch), tr(R.string.notifications), tr(R.string.quick_settings), tr(R.string.brightness), tr(R.string.volume), tr(R.string.recent_apps), tr(R.string.last_app),
            tr(R.string.close_current_app), tr(R.string.home), tr(R.string.back), tr(R.string.power_menu), tr(R.string.sleep), tr(R.string.camera), tr(R.string.ringer_mode), tr(R.string.sound_profiles),
            tr(R.string.clear_notifications), /* K10g: Pony Pointer */ tr(R.string.pointer), tr(R.string.pointer_grid), tr(R.string.pointer_scroll_mode), tr(R.string.torch_gesture_chop_chop), /* K10k */ tr(R.string.menu_key), tr(R.string.nothing)};   // K9c
        private static final String[] ACT_VALUES = {"a:SCREENSHOT", "stealth", "sunlight",
            "a:TORCH", "a:NOTIFICATIONS", "a:QS_PANEL", "brightness", "a:VOLUME_PANEL", "a:APP_SWITCH", "a:LAST_APP",
            "a:KILL_APP", "home", "back", "power_menu", "a:SLEEP", "a:LAUNCH_CAMERA", "a:RINGER_MODES", "sound_profiles",   // K8m
            "a:CLEAR_ALL_NOTIFICATIONS", "c9:cursor", "c9:grid", "c9:scroll", "chop_torch", "a:MENU", "none"};

        /** PonyDroidOS K3a: focus highlight props; the round 1 names are still read as a fallback. */
        private static String focusProp(String name, String def) {
            String v = SystemProperties.get("persist.sys.ponydroidos.focus_" + name, "");
            if (v.isEmpty()) v = SystemProperties.get("persist.sys.ponydroid.focus_" + name, "");
            return v.isEmpty() ? def : v;
        }

        /** Changes a setting for the highlight and tells running apps. */
        private static void setFocusProp(String name, String v) {
            SystemProperties.set("persist.sys.ponydroidos.focus_" + name, v);
            SystemProperties.reportSyspropChanged();   // running apps pick it up without a restart
        }

        /** A row for one of those. */
        private ListPreference focusChoice(String title, String name, String def, String[] labels, String[] values) {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(title);
            l.setEntries(labels);
            l.setEntryValues(values);
            Runnable r = () -> {
                String cur = focusProp(name, def);
                if ("color".equals(name)) {
                    cur = cur.startsWith("#") ? cur.substring(1) : cur;
                    if (cur.length() == 8) cur = cur.substring(2);
                    cur = cur.toUpperCase();
                }
                int i = l.findIndexOfValue(cur);
                if (i < 0 && "color".equals(name)) {
                    l.setValue("custom");
                    l.setSummary("#" + cur);
                    return;
                }
                if (i < 0) i = l.findIndexOfValue(def);
                l.setValueIndex(i);
                l.setSummary(labels[i].replace("%", "%%"));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, v) -> {
                if ("custom".equals(v)) {
                    android.widget.EditText et = new android.widget.EditText(c);
                    et.setHint("RRGGBB, e.g. B3263A");
                    et.setSingleLine(true);
                    new AlertDialog.Builder(c).setTitle(tr(R.string.custom_colour)).setView(et)
                            .setPositiveButton(android.R.string.ok, (d, w) -> {
                                String s = et.getText().toString().trim().replace("#", "").toUpperCase();
                                if (s.matches("[0-9A-F]{6}")) setFocusProp("color", s);
                                refresh();
                            }).setNegativeButton(android.R.string.cancel, null).show();
                    return false;
                }
                setFocusProp(name, v.toString());
                r.run();
                return false;
            });
            return l;
        }

        /** Adds a heading. */
        private PreferenceCategory cat(PreferenceScreen root, String title) {
            PreferenceCategory c = new PreferenceCategory(getActivity());
            c.setTitle(title);
            root.addPreference(c);
            return c;
        }

        /** Adds all rows. */
        @Override public void onCreate(Bundle b) {
            super.onCreate(b);
            Context c = getActivity();
            PreferenceScreen root = getPreferenceManager().createPreferenceScreen(c);
            setPreferenceScreen(root);
            // PonyDroidOS K6a: performance mode
            PreferenceCategory perf = cat(root, tr(R.string.performance));
            perf.addPreference(ktBox(tr(R.string.install_boost), "pony_install_boost",
                    tr(R.string.while_apps_install_close_background_apps_and), 0));
            perf.addPreference(appListPref(tr(R.string.performance_mode_for), "pony_perf_apps", "",
                    tr(R.string.opening_one_of_these_closes_background_apps)));

            // PonyDroidOS K6b: memory and typing
            perf.addPreference(choicePref(tr(R.string.swap_size_from_next_boot), "pony_zram_mb", "1024",
                    new String[] {"512 MB", "768 MB", "1 GB", "1.5 GB"}, new String[] {"512", "768", "1024", "1536"}));
            perf.addPreference(ktBox(tr(R.string.swap_to_storage_for_heavy_apps), "pony_zram_wb",
                    tr(R.string.when_a_performance_mode_app_opens_idle), 1));
            PreferenceCategory typing = cat(root, tr(R.string.typing));
            typing.addPreference(ktBox(tr(R.string.hide_on_screen_keypads), "pony_hide_keypads",
                    tr(R.string.pin_lock_sim_pin_and_calls_use), 1));
            typing.addPreference(ktBox(tr(R.string.number_fields_without_the_keyboard_app), "pony_direct_digits",
                    tr(R.string.pins_amounts_and_phone_numbers_take_the), 1));

            // PonyDroidOS K6h: battery and keypad light
            PreferenceCategory batt = cat(root, tr(R.string.battery));
            android.preference.CheckBoxPreference care = ktBox(tr(R.string.battery_care_stop_at_85), "pony_batt_care",
                    tr(R.string.kyoceras_charge_limit_kinder_to_a_battery), 0);
            mRefreshers.add(() -> care.setChecked(ponySysInt("/sys/class/power_supply/battery/battery_care_mode", 0) == 1));
            care.setOnPreferenceChangeListener((p, v) -> {
                boolean on = (Boolean) v;
                Settings.System.putInt(c.getContentResolver(), "pony_batt_care", on ? 1 : 0);
                SystemProperties.set("persist.vendor.batt_care.mode", on ? "1" : "0");
                care.setChecked(on);
                return false;
            });
            batt.addPreference(care);
            PreferenceCategory kpad = cat(root, tr(R.string.keypad));
            android.preference.CheckBoxPreference kl = ktBox(tr(R.string.keypad_light), "pony_keylight",
                    tr(R.string.lights_the_keys_while_the_screen_is), 1);
            kl.setOnPreferenceChangeListener((p, v) -> {
                boolean on = (Boolean) v;
                Settings.System.putInt(c.getContentResolver(), "pony_keylight", on ? 1 : 0);
                try {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put("name", "button_brightness");
                    cv.put("value", on ? "1.0" : "0.0");
                    c.getContentResolver().insert(Uri.parse("content://lineagesettings/secure"), cv);
                } catch (RuntimeException e) {
                    android.util.Log.w("PonyTweaks", "keypad light: " + e);
                }
                kl.setChecked(on);
                return false;
            });
            kpad.addPreference(kl);

            // PonyDroidOS K4g: bug report
            PreferenceCategory help = new PreferenceCategory(c);
            help.setTitle(tr(R.string.help));
            help.setOrder(99980);
            root.addPreference(help);
            Preference learn = new Preference(c);   // K11d
            learn.setTitle(tr(R.string.learn_the_keys));
            learn.setSummary(tr(R.string.learn_the_keys_sub));
            learn.setOrder(99985);
            learn.setOnPreferenceClickListener(p -> {
                try { startActivity(new Intent("org.ponydroidos.apps.KEYS").setPackage("org.ponydroidos.apps")); }
                catch (android.content.ActivityNotFoundException e) { android.util.Log.w("PonyTweaks", "keys: " + e); }
                return true;
            });
            help.addPreference(learn);
            Preference bug = new Preference(c);
            bug.setTitle(tr(R.string.make_a_bug_report));
            bug.setOrder(99990);
            mRefreshers.add(() -> {
                String st = SystemProperties.get("sys.ponydroidos.bugreport.state", "");
                bug.setSummary(st.startsWith("done:") ? tr(R.string.saved, st.substring(5).replace("/storage/", ""))
                        : st.startsWith("failed") ? tr(R.string.couldnt_save_it_is_the_storage_full)   // K8o: K8n's failed state
                        : "running".equals(st) ? tr(R.string.collecting_logs_about_20_s)
                        : tr(R.string.saves_logs_and_phone_state_to_the));
            });
            bug.setOnPreferenceClickListener(p -> {
                SystemProperties.set("sys.ponydroidos.bugreport", "1");
                bug.setSummary(tr(R.string.collecting_logs_about_20_s));
                getView().postDelayed(this::refresh, 25000);
                return true;
            });
            help.addPreference(bug);

            // K8o: credits
            Preference credits = new Preference(c);
            credits.setTitle(tr(R.string.credits));
            credits.setSummary(tr(R.string.the_people_and_projects_ponydroidos_builds_on));
            credits.setOrder(99995);
            credits.setOnPreferenceClickListener(p -> {
                /* K10g: credits, K10g: pointers */ new AlertDialog.Builder(c).setTitle(tr(R.string.credits)).setMessage(tr(R.string.ponydroidos_r_is_built_on_crdroid_and))
                        .setPositiveButton(android.R.string.ok, null).show();
                return true;
            });
            help.addPreference(credits);
            Preference support = new Preference(c);   // K10z: the page the first setup ends with
            support.setTitle(tr(R.string.support_creator)); support.setSummary("ko-fi.com/jecka22lr"); support.setOrder(99996);
            support.setIntent(new android.content.Intent().setClassName("org.ponydroidos.apps", "org.ponydroidos.apps.Support"));
            help.addPreference(support);

            // PonyDroidOS K4f: the egg (OK seven times)
            Preference egg = new Preference(c);
            egg.setTitle(tr(R.string.ponydroidos_r));
            egg.setSummary(tr(R.string.kyocera_kyf42));
            egg.setOrder(100000);
            final int[] eggTaps = {0};
            egg.setOnPreferenceClickListener(p -> {
                if (++eggTaps[0] >= 7) { eggTaps[0] = 0; startActivity(new Intent(c, Egg.class)); }
                return true;
            });
            root.addPreference(egg);
            SharedPreferences sp = Sys.prefs(c);

            // ---------------- Memory
            PreferenceCategory mem = cat(root, tr(R.string.memory));
            mBg = new EditTextPreference(c);
            mBg.setPersistent(false);
            mBg.setTitle(tr(R.string.background_apps));
            mBg.setDialogTitle(tr(R.string.apps_kept_in_the_background));
            mBg.getEditText().setInputType(InputType.TYPE_CLASS_NUMBER);
            mBg.setOnPreferenceChangeListener((p, v) -> {
                int n;
                try { n = Math.max(0, Math.min(64, Integer.parseInt(v.toString().trim()))); }
                catch (NumberFormatException e) { return false; }
                Sys.setBgApps(n);
                refresh();
                return false;
            });
            mem.addPreference(mBg);

            mZram = new ListPreference(c);
            mZram.setPersistent(false);
            mZram.setTitle(tr(R.string.swap_compression));
            mZram.setDialogTitle(tr(R.string.swap_compression_zram));
            mZram.setEntries(new CharSequence[] {tr(R.string.lz4_fastest_default), tr(R.string.zstd_packs_more_slower), tr(R.string.lzo_old_stock)});
            mZram.setEntryValues(new CharSequence[] {"lz4", "zstd", "lzo"});
            mZram.setOnPreferenceChangeListener((p, v) -> {
                SystemProperties.set(Sys.P_ZRAM, v.toString());
                refresh();
                return false;
            });
            mem.addPreference(mZram);

            // ---------------- Display
            PreferenceCategory disp = cat(root, tr(R.string.display));
            mBoostLevel = new ListPreference(c);
            mBoostLevel.setPersistent(false);
            mBoostLevel.setTitle(tr(R.string.sunlight_boost_level));
            mBoostLevel.setEntries(new CharSequence[] {tr(R.string.t_18_ma_about_18_brighter), tr(R.string.t_20_ma_about_32_brighter)});
            mBoostLevel.setEntryValues(new CharSequence[] {"1", "2"});
            mBoostLevel.setOnPreferenceChangeListener((p, v) -> {
                int lvl = Integer.parseInt(v.toString());
                if (lvl == 2 && !sp.getBoolean("warned_20ma", false)) {
                    warn("20 mA", tr(R.string.t_20_ma_is_the_usual_rated_current), "warned_20ma", () -> setLevel(2));
                    return false;
                }
                setLevel(lvl);
                return false;
            });
            disp.addPreference(mBoostLevel);

            mBoostNow = new SwitchPreference(c);
            mBoostNow.setPersistent(false);
            mBoostNow.setTitle(tr(R.string.sunlight_boost));
            mBoostNow.setSummary(tr(R.string.brighter_than_normal_max_until_the_screen));
            mBoostNow.setOnPreferenceChangeListener((p, v) -> {
                Sys.setBoost(c, (Boolean) v ? sp.getInt("boost_level", 1) : 0);
                refresh();
                return false;
            });
            disp.addPreference(mBoostNow);


            // PonyDroidOS K3b: focus highlight (on/off and colour; the round 1 look)
            SwitchPreference fhOn = new SwitchPreference(c);
            fhOn.setPersistent(false);
            fhOn.setTitle(tr(R.string.focus_highlight));
            fhOn.setSummary(tr(R.string.the_coloured_mark_on_whatever_the_d));
            mRefreshers.add(() -> fhOn.setChecked(!"false".equals(focusProp("highlight", "true"))));
            fhOn.setOnPreferenceChangeListener((p, v) -> { setFocusProp("highlight", (Boolean) v ? "true" : "false"); refresh(); return false; });
            disp.addPreference(fhOn);
            disp.addPreference(focusChoice(tr(R.string.highlight_colour), "color", "B3263A",
                    new String[] {tr(R.string.pony_red), tr(R.string.blue), tr(R.string.green), tr(R.string.orange), tr(R.string.purple), tr(R.string.yellow), tr(R.string.white), tr(R.string.custom)},
                    new String[] {"B3263A", "1E88E5", "43A047", "FB8C00", "8E24AA", "FDD835", "FFFFFF", "custom"}));

            // PonyDroidOS K4c: double-tap to sleep (no visible switch in Settings on this phone)
            SwitchPreference dt2s = new SwitchPreference(c);
            dt2s.setPersistent(false);
            dt2s.setTitle(tr(R.string.double_tap_status_bar_to_sleep));
            dt2s.setSummary(tr(R.string.off_by_default_too_easy_to_hit));
            mRefreshers.add(() -> dt2s.setChecked(Sys.lineageInt(c, "double_tap_sleep_gesture", 0) == 1));
            dt2s.setOnPreferenceChangeListener((p, v) -> {
                Sys.lineagePut(c, "double_tap_sleep_gesture", (Boolean) v ? "1" : "0");
                refresh();
                return false;
            });
            disp.addPreference(dt2s);

            // ---------------- DNS
            PreferenceCategory dns = cat(root, tr(R.string.dns));
            ListPreference pdns = new ListPreference(c);
            pdns.setPersistent(false);
            pdns.setTitle(tr(R.string.private_dns));
            pdns.setEntries(new CharSequence[] {tr(R.string.t_off), tr(R.string.automatic), "Cloudflare", "Quad9", "AdGuard", tr(R.string.custom_hostname)});
            pdns.setEntryValues(new CharSequence[] {"off", "opportunistic", "one.one.one.one", "dns.quad9.net", "dns.adguard-dns.com", "custom"});
            Runnable pdnsRefresh = () -> {
                String mode = Settings.Global.getString(c.getContentResolver(), "private_dns_mode");
                String spec = Settings.Global.getString(c.getContentResolver(), "private_dns_specifier");
                if (mode == null) mode = "opportunistic";
                String val = "off".equals(mode) ? "off"
                        : "hostname".equals(mode) && spec != null && !spec.isEmpty() ? spec : "opportunistic";
                int i = pdns.findIndexOfValue(val);
                if (i >= 0) { pdns.setValue(val); pdns.setSummary(pdns.getEntries()[i]); }
                else { pdns.setValue("custom"); pdns.setSummary(tr(R.string.custom_hostname) + ": " + spec); }
            };
            pdns.setOnPreferenceChangeListener((p, v) -> {
                String val = v.toString();
                if ("custom".equals(val)) {
                    android.widget.EditText et = new android.widget.EditText(c);
                    et.setSingleLine(true);
                    et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                    et.setHint("dns.example.com");
                    new AlertDialog.Builder(c).setTitle(tr(R.string.private_dns_hostname)).setView(et)
                            .setPositiveButton(android.R.string.ok, (d, w) -> {
                                String host = et.getText().toString().trim();
                                if (host.matches("[A-Za-z0-9.-]+")) {
                                    Settings.Global.putString(c.getContentResolver(), "private_dns_mode", "hostname");
                                    Settings.Global.putString(c.getContentResolver(), "private_dns_specifier", host);
                                } else {
                                    android.widget.Toast.makeText(c, tr(R.string.private_dns_bad_hostname), android.widget.Toast.LENGTH_SHORT).show();
                                }
                                refresh();
                            }).setNegativeButton(android.R.string.cancel, null).show();
                    return false;
                }
                if ("off".equals(val) || "opportunistic".equals(val)) {
                    Settings.Global.putString(c.getContentResolver(), "private_dns_mode", val);
                    Settings.Global.putString(c.getContentResolver(), "private_dns_specifier", "");
                } else {
                    Settings.Global.putString(c.getContentResolver(), "private_dns_mode", "hostname");
                    Settings.Global.putString(c.getContentResolver(), "private_dns_specifier", val);
                }
                refresh();
                return false;
            });
            mRefreshers.add(pdnsRefresh);
            dns.addPreference(pdns);
            dns.addPreference(ktBox(tr(R.string.vpn_split_dns), "pony_vpn_split_dns",
                    tr(R.string.private_dns_is_switched_off_while_a_vpn_is), 0));
            Preference dnsNote = new Preference(c);
            dnsNote.setTitle(tr(R.string.split_dns));
            dnsNote.setSummary(tr(R.string.android_11_has_no_per_domain_resolver_use_a_vpn_app));
            dnsNote.setSelectable(false);
            dns.addPreference(dnsNote);

            // ---------------- Battery & thermals
            PreferenceCategory bt = cat(root, tr(R.string.battery_thermals));
            Preference charge = new Preference(c);
            charge.setTitle(tr(R.string.charge_limit));
            charge.setSummary(tr(R.string.stop_charging_at_a_level_you_pick));
            charge.setOnPreferenceClickListener(p -> {
                try {   // K4a: smart charging page itself
                    startActivity(new Intent().setClassName("com.android.settings", "com.android.settings.SubSettings")
                            .putExtra(":settings:show_fragment", "com.crdroid.settings.fragments.misc.SmartCharging"));
                } catch (Exception e) {
                    try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); } catch (Exception ignored) { }
                }
                return true;
            });
            bt.addPreference(charge);
            mTemps = new Preference(c);
            mTemps.setTitle(tr(R.string.temperatures_now));
            mTemps.setOnPreferenceClickListener(p -> { refresh(); return true; });
            bt.addPreference(mTemps);

            mThermWarn = new SwitchPreference(c);
            mThermWarn.setPersistent(false);
            mThermWarn.setTitle(tr(R.string.warn_me_when_it_runs_hot));
            mThermWarn.setSummary(tr(R.string.checks_every_15_minutes_at_most_one));
            mThermWarn.setOnPreferenceChangeListener((p, v) -> {
                boolean on = (Boolean) v;
                sp.edit().putBoolean("therm_warn", on).apply();
                ThermalJob.schedule(c, on);
                refresh();
                return false;
            });
            bt.addPreference(mThermWarn);

            mThermLimit = new ListPreference(c);
            mThermLimit.setPersistent(false);
            mThermLimit.setTitle(tr(R.string.warn_above_cpu));
            mThermLimit.setEntries(new CharSequence[] {"70 °C", "80 °C", "90 °C"});
            mThermLimit.setEntryValues(new CharSequence[] {"70", "80", "90"});
            mThermLimit.setOnPreferenceChangeListener((p, v) -> {
                sp.edit().putString("therm_cpu", v.toString()).apply();
                refresh();
                return false;
            });
            bt.addPreference(mThermLimit);

            mThermUev = new SwitchPreference(c);
            mThermUev.setPersistent(false);
            mThermUev.setTitle(tr(R.string.report_every_thermal_reading));
            mThermUev.setSummary(tr(R.string.off_the_kernel_only_announces_trip_crossings));
            mThermUev.setOnPreferenceChangeListener((p, v) -> {
                String s = (Boolean) v ? "1" : "0";
                Sys.write(Sys.THERM_UEV, s);
                SystemProperties.set(Sys.P_THERM, s);
                refresh();
                return false;
            });
            bt.addPreference(mThermUev);

            // ---------------- Keys
            PreferenceCategory keys = cat(root, tr(R.string.keys));
            Preference shot = new Preference(c);
            shot.setTitle(tr(R.string.screenshot));
            shot.setSummary(tr(R.string.screenshot_hold_the_two_lower_keys_beside));
            shot.setSelectable(false);
            keys.addPreference(shot);
            for (String[] k : KEYS) {
                if (!k[2].isEmpty()) keys.addPreference(keyPref(tr(R.string.press, k[1]), k[0], k[2]));
                keys.addPreference(keyPref(tr(R.string.hold, k[1]), k[0] + "_long", k[3]));
            }

            // ---------------- Sounds
            PreferenceCategory snd = cat(root, tr(R.string.sounds));
            Preference fxVol = new Preference(c);
            fxVol.setTitle(tr(R.string.sound_effect_volume));
            mRefreshers.add(() -> fxVol.setSummary(tr(R.string.of_the_stream_below_lid_charger_and, Settings.System.getInt(c.getContentResolver(), "pony_fx_volume", 70))));
            fxVol.setOnPreferenceClickListener(p -> { fxVolumeDialog(); return true; });
            snd.addPreference(fxVol);
            snd.addPreference(choicePref(tr(R.string.volume_follows), "pony_fx_stream", "media",
                    new String[] {tr(R.string.media_volume), tr(R.string.ringer_volume), tr(R.string.alarm_volume_silent_on_some_phones)}, new String[] {"media", "ring", "alarm"}));
            snd.addPreference(choicePref(tr(R.string.mute_them_when), "pony_fx_mute", "silent",
                    new String[] {tr(R.string.never), tr(R.string.ringer_is_on_silent), tr(R.string.ringer_is_on_silent_or_vibrate)},
                    new String[] {"never", "silent", "vibrate"}));
            snd.addPreference(soundPref(tr(R.string.lid_opened), "pony_lid_sound_open", "lid_open"));
            snd.addPreference(soundPref(tr(R.string.lid_closed), "pony_lid_sound_close", "lid_close"));
            snd.addPreference(sysSoundPref(tr(R.string.charger_plugged_in), "pony_plug_sound", "plug", "charging_started_sound"));
            snd.addPreference(soundPref(tr(R.string.charger_unplugged), "pony_unplug_sound", "unplug"));
            snd.addPreference(sysSoundPref(tr(R.string.unlock), "pony_unlock_sound", "unlock", "unlock_sound"));
            // PonyDroidOS K4b: key tones
            PreferenceCategory kt = cat(root, tr(R.string.key_tones));
            kt.addPreference(choicePref(tr(R.string.key_tones), "pony_keytone_mode", "never",
                    new String[] {tr(R.string.never), tr(R.string.only_while_typing), tr(R.string.always)}, new String[] {"never", "typing", "always"}));
            kt.addPreference(keyToneSoundPref());   // K4c
            kt.addPreference(ktBox(tr(R.string.retro_a_pitch_per_key), "pony_keytone_retro_pitch", tr(R.string.like_old_phones_only_for_the_retro), 1));
            kt.addPreference(appListPref(tr(R.string.no_key_tones_in), "pony_keytone_exclude", "",
                    tr(R.string.apps_where_key_tones_never_play_like)));

            Preference sndNote = new Preference(c);
            sndNote.setSummary(tr(R.string.kyocera_and_picked_sounds_use_the_volume));
            sndNote.setSelectable(false);
            snd.addPreference(sndNote);

            refresh();
        }

        /** A row for what a key does. */
        private ListPreference keyPref(String title, String name, String builtin) {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(title);
            CharSequence[] e = new CharSequence[ACT_LABELS.length + 2], v = new CharSequence[ACT_VALUES.length + 2];
            e[0] = tr(R.string.t_default, builtin); v[0] = "";
            for (int i = 0; i < ACT_LABELS.length; i++) { e[i + 1] = ACT_LABELS[i]; v[i + 1] = ACT_VALUES[i]; }
            e[e.length - 1] = tr(R.string.open_an_app); v[v.length - 1] = "app:";
            l.setEntries(e);
            l.setEntryValues(v);
            final String key = "pony_key_" + name;
            Runnable r = () -> {
                String cur = Settings.System.getString(c.getContentResolver(), key);
                if (cur == null) cur = "";
                l.setValue(cur.startsWith("app:") ? "app:" : cur);
                String sum;
                if (cur.startsWith("app:")) sum = tr(R.string.opens, appLabel(cur.substring(4)));
                else { int i = l.findIndexOfValue(cur); sum = i >= 0 ? e[i].toString() : cur; }
                l.setSummary(sum.replace("%", "%%"));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, nv) -> {
                if ("app:".equals(nv)) { pickApp(key, r); return false; }
                Settings.System.putString(c.getContentResolver(), key, nv.toString());
                r.run();
                return false;
            });
            return l;
        }

        /** The name of an app. */
        private String appLabel(String pkg) {
            try {
                android.content.pm.PackageManager pm = getActivity().getPackageManager();
                return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
            } catch (Exception e) { return pkg; }
        }

        /** Asks which app a key opens. */
        private void pickApp(String key, Runnable after) {
            Context c = getActivity();
            android.content.pm.PackageManager pm = c.getPackageManager();
            List<ResolveInfo> apps = pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            List<String[]> rows = new ArrayList<>();
            for (ResolveInfo ri : apps) rows.add(new String[] {ri.loadLabel(pm).toString(), ri.activityInfo.packageName});
            Collections.sort(rows, (x, y) -> x[0].compareToIgnoreCase(y[0]));
            CharSequence[] names = new CharSequence[rows.size()];
            for (int i = 0; i < names.length; i++) names[i] = rows.get(i)[0];
            new AlertDialog.Builder(c).setTitle(tr(R.string.open_which_app)).setItems(names, (d, w) -> {
                Settings.System.putString(c.getContentResolver(), key, "app:" + rows.get(w)[1]);
                after.run();
            }).setNegativeButton(tr(R.string.cancel), null).show();
        }

        /** Kyocera / Off / a file you pick (copied to /data/system/ponydroidos so Outer Lab can read it). */
        private ListPreference soundPref(String title, String key, String fileName) {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(title);
            l.setEntries(new CharSequence[] {tr(R.string.kyocera), tr(R.string.t_off), tr(R.string.pick_a_sound_file)});
            l.setEntryValues(new CharSequence[] {"", "off", "file"});
            Runnable r = () -> {
                String cur = Settings.System.getString(c.getContentResolver(), key);
                if (cur == null) cur = "";
                l.setValue(cur.startsWith("/") ? "file" : cur);
                l.setSummary(cur.isEmpty() ? tr(R.string.kyocera) : "off".equals(cur) ? tr(R.string.t_off) : tr(R.string.your_sound));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, v) -> {
                if ("file".equals(v)) {
                    mPendingSound = key + "|" + fileName;
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 7);
                    return false;
                }
                Settings.System.putString(c.getContentResolver(), key, v.toString());
                r.run();
                return false;
            });
            return l;
        }

        /** The sound that was picked. */
        @Override public void onActivityResult(int req, int res, Intent data) {
            if (req != 7 || res != Activity.RESULT_OK || data == null || mPendingSound == null) return;
            String[] kf = mPendingSound.split("\\|");
            mPendingSound = null;
            File dir = new File("/data/system/ponydroidos");
            dir.mkdirs();
            File out = new File(dir, kf[1] + ".snd");
            try (InputStream in = getActivity().getContentResolver().openInputStream(data.getData());
                 FileOutputStream o = new FileOutputStream(out)) {
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 2_000_000) throw new java.io.IOException("too big (keep it under 2 MB)");
                    o.write(buf, 0, n);
                }
                out.setReadable(true, false);
                Settings.System.putString(getActivity().getContentResolver(), kf[0], out.getPath());
                if (kf.length > 2) setGlobalSound(getActivity(), kf[2], Fx.SILENT);   // K2c
            } catch (Exception e) {
                new AlertDialog.Builder(getActivity()).setMessage(tr(R.string.couldnt_use_that_file, e.getMessage()))
                        .setPositiveButton(android.R.string.ok, null).show();
            }
            refresh();
        }

        /** null = back to Android's own sound (remembered the first time we change it). */
        private ListPreference choicePref(String title, String key, String def, String[] labels, String[] values) {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(title);
            l.setEntries(labels);
            l.setEntryValues(values);
            Runnable r = () -> {
                String cur = Settings.System.getString(c.getContentResolver(), key);
                int i = l.findIndexOfValue(cur == null ? def : cur);
                if (i < 0) i = l.findIndexOfValue(def);
                l.setValueIndex(i);
                l.setSummary(labels[i].replace("%", "%%"));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, v) -> {
                Settings.System.putString(c.getContentResolver(), key, v.toString());
                r.run();
                return false;
            });
            return l;
        }

        /** Sounds Android plays itself (plug, unlock): Kyocera / Android / Off / file. Anything but Android
         *  points Android's own setting at a missing file and lets Outer Lab play ours at the effect volume. */
        private ListPreference sysSoundPref(String title, String key, String fileName, String globalKey) {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(title);
            l.setEntries(new CharSequence[] {tr(R.string.kyocera), tr(R.string.android), tr(R.string.t_off), tr(R.string.pick_a_sound_file)});
            l.setEntryValues(new CharSequence[] {"kyocera", "android", "off", "file"});
            Runnable r = () -> {
                String cur = Settings.System.getString(c.getContentResolver(), key);
                if (cur == null) {   // K2 set Android's own setting to the Kyocera file: move that over
                    String g = Settings.Global.getString(c.getContentResolver(), globalKey);
                    cur = g != null && g.contains("/kc_") && !g.equals(Fx.SILENT) ? "kyocera" : "android";
                    if ("kyocera".equals(cur)) {
                        Settings.System.putString(c.getContentResolver(), key, cur);
                        setGlobalSound(c, globalKey, Fx.SILENT);
                    }
                }
                l.setValue(cur.startsWith("/") ? "file" : cur);
                l.setSummary(cur.startsWith("/") ? tr(R.string.your_sound) : "kyocera".equals(cur) ? tr(R.string.kyocera)
                        : "off".equals(cur) ? tr(R.string.t_off) : tr(R.string.android_follows_the_ringer));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, v) -> {
                if ("file".equals(v)) {
                    mPendingSound = key + "|" + fileName + "|" + globalKey;
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 7);
                    return false;
                }
                Settings.System.putString(c.getContentResolver(), key, v.toString());
                setGlobalSound(c, globalKey, "android".equals(v) ? null : Fx.SILENT);
                r.run();
                return false;
            });
            return l;
        }

        /** The slider for the volume of effects. */
        private void fxVolumeDialog() {
            Context c = getActivity();
            android.widget.SeekBar sb = new android.widget.SeekBar(c);
            sb.setMax(10);
            sb.setProgress(Settings.System.getInt(c.getContentResolver(), "pony_fx_volume", 70) / 10);
            sb.setPadding(48, 32, 48, 32);
            sb.setKeyProgressIncrement(1);
            android.widget.TextView tv = new android.widget.TextView(c);
            tv.setPadding(48, 16, 48, 0);
            tv.setText(sb.getProgress() * 10 + "%");
            android.widget.LinearLayout ll = new android.widget.LinearLayout(c);
            ll.setOrientation(android.widget.LinearLayout.VERTICAL);
            ll.addView(tv);
            ll.addView(sb);
            sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                /** Plays one at the new volume. */
                @Override public void onProgressChanged(android.widget.SeekBar s, int pr, boolean user) {
                    Settings.System.putInt(c.getContentResolver(), "pony_fx_volume", pr * 10);
                    tv.setText(pr * 10 + "%");
                    Fx.play(c, Sys.stock("kc_lid_open.mp3"), true);   // K10i
                }
                /** Not needed. */
                @Override public void onStartTrackingTouch(android.widget.SeekBar s) { }
                /** Not needed. */
                @Override public void onStopTrackingTouch(android.widget.SeekBar s) { }
            });
            new AlertDialog.Builder(c).setTitle(tr(R.string.sound_effect_volume)).setView(ll)
                    .setPositiveButton(android.R.string.ok, null).setOnDismissListener(d -> refresh()).show();
            sb.requestFocus();
        }

        /** PonyDroidOS K6h: small sysfs reader. */
        private static int ponySysInt(String path, int def) {
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(path))) {
                return Integer.parseInt(r.readLine().trim());
            } catch (Exception e) {
                return def;
            }
        }

        /** A row for one of the key tones. */
        private android.preference.CheckBoxPreference ktBox(String title, String key, String summary, int def) {
            Context c = getActivity();
            android.preference.CheckBoxPreference b = new android.preference.CheckBoxPreference(c);
            b.setPersistent(false);
            b.setTitle(title);
            b.setSummary(summary);
            mRefreshers.add(() -> b.setChecked(Settings.System.getInt(c.getContentResolver(), key, def) != 0));
            b.setOnPreferenceChangeListener((p, v) -> {
                Settings.System.putInt(c.getContentResolver(), key, (Boolean) v ? 1 : 0);
                refresh();
                return false;
            });
            return b;
        }

        /** Multi-select of launchable apps, stored as comma-separated packages in Settings.System. */
        private Preference appListPref(String title, String key, String def, String summary) {
            Context c = getActivity();
            Preference p = new Preference(c);
            p.setTitle(title);
            mRefreshers.add(() -> {
                String cur = Settings.System.getString(c.getContentResolver(), key);
                if (cur == null) cur = def;
                int n = cur.isEmpty() ? 0 : cur.split(",").length;
                p.setSummary(summary + " " + (n == 0 ? tr(R.string.none_yet) : trn(R.plurals.app_count, n, n)));
            });
            p.setOnPreferenceClickListener(pp -> {
                android.content.pm.PackageManager pm = c.getPackageManager();
                java.util.List<android.content.pm.ResolveInfo> ris = pm.queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
                java.util.TreeMap<String, String> apps = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                for (android.content.pm.ResolveInfo ri : ris)
                    apps.put(ri.loadLabel(pm).toString() + "\u0000" + ri.activityInfo.packageName, ri.activityInfo.packageName);
                String cur = Settings.System.getString(c.getContentResolver(), key);
                if (cur == null) cur = def;
                java.util.Set<String> sel = new java.util.HashSet<>();
                for (String s : cur.split(",")) if (!s.trim().isEmpty()) sel.add(s.trim());
                String[] labels = new String[apps.size()], pkgs = new String[apps.size()];
                boolean[] on = new boolean[apps.size()];
                int i = 0;
                for (java.util.Map.Entry<String, String> e : apps.entrySet()) {
                    labels[i] = e.getKey().substring(0, e.getKey().indexOf('\u0000'));
                    pkgs[i] = e.getValue();
                    on[i] = sel.contains(pkgs[i]);
                    i++;
                }
                new AlertDialog.Builder(c).setTitle(title)
                        .setMultiChoiceItems(labels, on, (d, w, chk) -> on[w] = chk)
                        .setPositiveButton(android.R.string.ok, (d, w) -> {
                            StringBuilder sb = new StringBuilder();
                            for (int j = 0; j < pkgs.length; j++) if (on[j]) sb.append(sb.length() > 0 ? "," : "").append(pkgs[j]);
                            Settings.System.putString(c.getContentResolver(), key, sb.toString());
                            refresh();
                        })
                        .setNegativeButton(android.R.string.cancel, null).show();
                return true;
            });
            return p;
        }

        /** PonyDroidOS K4c: key tone sound, with "Pick a sound file" (copied like the other custom sounds). */
        private ListPreference keyToneSoundPref() {
            Context c = getActivity();
            ListPreference l = new ListPreference(c);
            l.setPersistent(false);
            l.setTitle(tr(R.string.key_tone_sound));
            l.setEntries(new CharSequence[] {tr(R.string.kyocera), tr(R.string.android), tr(R.string.retro_beep), tr(R.string.pick_a_sound_file)});
            l.setEntryValues(new CharSequence[] {"kyocera", "android", "retro", "file"});
            Runnable r = () -> {
                String cur = Settings.System.getString(c.getContentResolver(), "pony_keytone_sound");
                if (cur == null) cur = "kyocera";
                l.setValue(cur.startsWith("/") ? "file" : cur);
                l.setSummary(cur.startsWith("/") ? tr(R.string.your_sound) : "android".equals(cur) ? tr(R.string.android)
                        : "retro".equals(cur) ? tr(R.string.retro_beep) : tr(R.string.kyocera));
            };
            mRefreshers.add(r);
            l.setOnPreferenceChangeListener((p, v) -> {
                if ("file".equals(v)) {
                    mPendingSound = "pony_keytone_sound|keytone";
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 7);
                    return false;
                }
                Settings.System.putString(c.getContentResolver(), "pony_keytone_sound", v.toString());
                r.run();
                return false;
            });
            return l;
        }

        /** Sets a sound for the whole phone, and remembers the old one so it can be put back. */
        private void setGlobalSound(Context c, String key, String path) {
            SharedPreferences sp = Sys.prefs(c);
            String now = Settings.Global.getString(c.getContentResolver(), key);
            if (!sp.contains("orig_" + key) && now != null && !now.contains("/kc_")) sp.edit().putString("orig_" + key, now).apply();
            Settings.Global.putString(c.getContentResolver(), key, path != null ? path : sp.getString("orig_" + key, now));
        }

        /** How much brighter the sunlight mode gets. */
        private void setLevel(int lvl) {
            Context c = getActivity();
            Sys.prefs(c).edit().putInt("boost_level", lvl).apply();
            SystemProperties.set("persist.sys.ponydroidos.boost_level", Integer.toString(lvl));   // the key action reads this
            if (Sys.boostNow() > 0) Sys.setBoost(c, lvl);
            refresh();
        }

        /** The pushy disclaimer: OK only counts after reading; "Don't show again" remembers it. */
        private void warn(String title, String msg, String key, Runnable ok) {
            Context c = getActivity();
            CheckBox cb = new CheckBox(c);
            cb.setText(tr(R.string.dont_show_again));
            int pad = (int) (20 * c.getResources().getDisplayMetrics().density);
            cb.setPadding(pad, pad / 2, pad, pad / 2);
            new AlertDialog.Builder(c).setTitle(title).setMessage(msg).setView(cb)
                    .setPositiveButton(tr(R.string.use_it), (d, w) -> {
                        if (cb.isChecked()) Sys.prefs(c).edit().putBoolean(key, true).apply();
                        ok.run();
                    })
                    .setNegativeButton(tr(R.string.cancel), null).show();
        }

        /** Back on the screen: show how things are now. */
        @Override public void onResume() { super.onResume(); refresh(); }

        /** Fills in the present values. */
        private void refresh() {
            Context c = getActivity();
            if (c == null) return;
            SharedPreferences sp = Sys.prefs(c);
            int bg = Sys.bgApps();
            mBg.setText(Integer.toString(bg));
            mBg.setSummary(Html.fromHtml(tr(R.string.now_br_i_recommended_i, bg, Sys.BG_RECOMMENDED), 0));

            String want = SystemProperties.get(Sys.P_ZRAM, "lz4"), now = Sys.currentZram();
            mZram.setValue(want);
            mZram.setSummary(want.equals(now) ? tr(R.string.using, now)
                    : tr(R.string.using_switches_to_after_a_restart, now, want));

            int lvl = sp.getInt("boost_level", 1);
            mBoostLevel.setValue(Integer.toString(lvl));
            // ListPreference runs its summary through String.format, so a bare % crashes it
            mBoostLevel.setSummary(lvl == 2 ? tr(R.string.t_20_ma_about_32_brighter_2) : tr(R.string.t_18_ma_about_18_brighter_2));
            mBoostNow.setChecked(Sys.boostNow() > 0);

            int cpu = Sys.cpuMaxC(), batt = Sys.batteryC(), board = Sys.boardC();
            mTemps.setSummary(tr(R.string.cpu_battery_board_tap_to_refresh, fmt(cpu), fmt(batt), fmt(board)));
            mThermWarn.setChecked(sp.getBoolean("therm_warn", false));
            String lim = sp.getString("therm_cpu", "80");
            mThermLimit.setValue(lim);
            mThermLimit.setSummary(tr(R.string.c_the_battery_warning_is_fixed_at, lim));
            mThermLimit.setEnabled(mThermWarn.isChecked());
            mThermUev.setChecked("1".equals(Sys.read(Sys.THERM_UEV)));
            for (Runnable r : mRefreshers) r.run();
        }

        /** A temperature in words. */
        private static String fmt(int t) { return t == Integer.MIN_VALUE ? "?" : t + " °C"; }
    }
}
