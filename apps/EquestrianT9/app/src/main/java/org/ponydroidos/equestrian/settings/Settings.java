// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.PreferenceGroup;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;
import android.view.KeyEvent;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.ponydroidos.equestrian.Cmd;
import org.ponydroidos.equestrian.EquestrianT9;
import org.ponydroidos.equestrian.R;
import org.ponydroidos.equestrian.db.DataStore;
import org.ponydroidos.equestrian.db.entities.CustomWord;
import org.ponydroidos.equestrian.db.entities.WordFile;
import org.ponydroidos.equestrian.db.words.DictionaryDeleter;
import org.ponydroidos.equestrian.db.words.DictionaryLoader;
import org.ponydroidos.equestrian.db.words.WordListUpdate;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.languages.LanguageCollection;
import org.ponydroidos.equestrian.util.SupremeExecutor;
import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;

/** Settings, on Android's own settings screens so they look like the rest of the phone and follow the theme. */
@SuppressWarnings("deprecation")
public class Settings extends Activity {
	@Override protected void onCreate(Bundle b) {
		PonyLook.install(getApplication());
		super.onCreate(b);
		EquestrianT9.prepare(this);
		new SettingsStore(this).prepareKeys();
		if (b == null) getFragmentManager().beginTransaction().replace(android.R.id.content, new Main()).commit();
	}

	/** Short ways to fill a screen. */
	public abstract static class Page extends PreferenceFragment {
		SettingsStore store; PreferenceScreen screen;
		abstract int title();
		abstract void fill();
		@Override public void onCreate(Bundle b) {
			super.onCreate(b);
			store = new SettingsStore(getActivity());
			setPreferenceScreen(screen = getPreferenceManager().createPreferenceScreen(getActivity()));
			fill();
		}
		@Override public void onResume() { super.onResume(); getActivity().setTitle(title()); }
		PreferenceCategory cat(int title) { PreferenceCategory c = new PreferenceCategory(getActivity()); c.setTitle(title); screen.addPreference(c); return c; }
		Preference row(PreferenceGroup g, CharSequence title, CharSequence sum, Runnable r) {
			Preference p = new Preference(getActivity()); p.setTitle(title); p.setSummary(sum);
			if (r != null) p.setOnPreferenceClickListener(x -> { r.run(); return true; });
			g.addPreference(p); return p;
		}
		Preference link(PreferenceGroup g, int title, int sum, Page to) {
			return row(g, getString(title), sum == 0 ? null : getString(sum), () -> getFragmentManager().beginTransaction().replace(android.R.id.content, to).addToBackStack(null).commit());
		}
		SwitchPreference onOff(PreferenceGroup g, String key, boolean def, int title, int sum) {
			SwitchPreference p = new SwitchPreference(getActivity()); p.setKey(key); p.setDefaultValue(def); p.setTitle(title); if (sum != 0) p.setSummary(sum);
			g.addPreference(p); return p;
		}
		void list(PreferenceGroup g, String key, String def, int title, String[] values, String[] names) {
			ListPreference l = new ListPreference(getActivity());
			l.setKey(key); l.setTitle(title); l.setDialogTitle(title); l.setEntryValues(values); l.setEntries(names); l.setDefaultValue(def); l.setSummary("%s");
			g.addPreference(l);
			if (l.getValue() == null || l.findIndexOfValue(l.getValue()) < 0) l.setValue(def);
		}
		String[] texts(int... ids) { String[] s = new String[ids.length]; for (int i = 0; i < s.length; i++) s[i] = getString(ids[i]); return s; }
		void toast(String s) { Activity a = getActivity(); if (a != null) Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
		void ui(Runnable r) { SupremeExecutor.executeOnMainThread(() -> { if (isAdded()) r.run(); }); }
	}

	public static class Main extends Page {
		private Preference languages, update;
		private final Runnable loading = this::showLoading;
		@Override int title() { return R.string.app_name; }
		@Override void fill() {
			PreferenceCategory c = cat(R.string.pref_choose_languages);
			languages = link(c, R.string.pref_choose_languages, 0, new Languages());
			update = row(c, getString(R.string.words_update), getString(R.string.words_update_summary), this::update);
			link(c, R.string.pref_category_custom_words, R.string.delete_words_link_summary, new Words());

			c = cat(R.string.pref_category_predictive_mode);
			onOff(c, "pref_predictive_mode", true, R.string.pref_category_predictive_mode, R.string.words_mode_summary);
			onOff(c, "pref_predict_top_words", true, R.string.pref_predict_top_words, R.string.pref_predict_top_words_summary).setDependency("pref_predictive_mode");
			onOff(c, "pref_predict_word_pairs", true, R.string.pref_predict_word_pairs, R.string.pref_predict_word_pairs_summary).setDependency("pref_predict_top_words");
			onOff(c, "backspace_recomposing", true, R.string.pref_backspace_recomposing, R.string.pref_backspace_recomposing_summary).setDependency("pref_predictive_mode");
			list(c, "pref_double_zero_char", ".", R.string.pref_double_zero_char, new String[]{".", ",", "\\n", ""}, new String[]{".", ",", getString(R.string.char_newline), getString(R.string.char_space)});

			c = cat(R.string.pref_category_abc_mode);
			list(c, "pref_abc_auto_accept_time", "800", R.string.pref_abc_auto_accept, new String[]{"-1", "350", "500", "800", "1200"},
				texts(R.string.pref_abc_auto_accept_off, R.string.pref_abc_auto_accept_fastest, R.string.pref_abc_auto_accept_fast, R.string.pref_abc_auto_accept_normal, R.string.pref_abc_auto_accept_slow));
			onOff(c, "show_suggestions_abc", false, R.string.pref_show_suggestions_abc, R.string.pref_show_suggestions_abc_summary);

			c = cat(R.string.pref_category_typing);
			onOff(c, "auto_space_predictive", true, R.string.pref_auto_space, R.string.pref_auto_space_summary);
			onOff(c, "auto_trim_trailing_space", true, R.string.pref_auto_trim_trailing_space, R.string.pref_auto_trim_trailing_space_summary);
			onOff(c, "auto_text_case_predictive", true, R.string.pref_auto_text_case, R.string.pref_auto_text_case_summary);
			onOff(c, "auto_capitals_after_newline_predictive", false, R.string.pref_auto_capitals_after_newline, R.string.pref_auto_capitals_after_newline_summary).setDependency("auto_text_case_predictive");
			onOff(c, "pref_emojis", true, R.string.pref_one_key_emoji, 0);

			c = cat(R.string.pref_category_keypad_hardware);
			link(c, R.string.pref_category_function_keys, 0, new Keys());
			onOff(c, "pref_hold_to_type", true, R.string.pref_hold_to_type, R.string.pref_hold_to_type_summary);
			onOff(c, "backspace_acceleration", false, R.string.pref_backspace_acceleration, R.string.pref_backspace_acceleration_summary);
			String[] ms = {"0", "20", "50", "75", "100", "150", "250"}, names = new String[ms.length];
			for (int i = 0; i < ms.length; i++) names[i] = i == 0 ? getString(R.string.pref_hack_key_pad_debounce_off) : ms[i] + " ms";
			list(c, "pref_key_pad_debounce_time", "0", R.string.pref_hack_key_pad_debounce_time, ms, names);

			c = cat(R.string.pref_category_appearance);
			list(c, "pref_bar_text_size", "20", R.string.pref_suggestion_font_size, new String[]{"16", "20", "24", "28"}, texts(R.string.size_small, R.string.size_normal, R.string.size_large, R.string.size_largest));
			onOff(c, "pref_status_icon", true, R.string.pref_status_icon, R.string.pref_status_icon_summary);

			c = cat(R.string.pref_category_hacks);
			onOff(c, "hack_send_with_enter_in_chat_apps", false, R.string.pref_hack_send_with_enter_in_chat_apps, R.string.pref_hack_send_with_enter_in_chat_apps_summary);
			onOff(c, "pref_allow_composing_text", true, R.string.pref_allow_composing_text, R.string.pref_allow_composing_text_summary);
			onOff(c, "hack_auto_disable_composing", true, R.string.pref_hack_auto_disable_composing, R.string.pref_hack_auto_disable_composing_summary).setDependency("pref_allow_composing_text");

			c = cat(R.string.pref_category_about);
			if (org.ponydroidos.equestrian.japanese.Japanese.available(getActivity()) && store.getEnabledLanguageIds().contains(534570)) row(c, getString(R.string.japanese_forget), getString(R.string.japanese_forget_summary), () ->
				new AlertDialog.Builder(getActivity()).setTitle(R.string.japanese_forget).setMessage(R.string.japanese_forget_summary).setPositiveButton(android.R.string.ok, (d, i) -> org.ponydroidos.equestrian.japanese.Japanese.forget(getActivity())).setNegativeButton(android.R.string.cancel, null).show());
			row(c, getString(R.string.about_title), getString(R.string.about_summary), this::licence);
		}
		@Override public void onResume() {
			super.onResume();
			ArrayList<String> n = new ArrayList<>();
			for (Language l : LanguageCollection.getAll(store.getEnabledLanguageIds(), true)) n.add(l.getName());
			languages.setSummary(String.join(", ", n));
			DictionaryLoader.listen(loading, true);
			showLoading();
		}
		@Override public void onPause() { super.onPause(); DictionaryLoader.listen(loading, false); }
		private void showLoading() {
			update.setSummary(DictionaryLoader.isRunning() ? getString(R.string.dictionary_loading, DictionaryLoader.language() + " " + DictionaryLoader.percent() + " %")
				: DictionaryLoader.error() != null ? DictionaryLoader.error() : getString(R.string.words_update_summary));
		}
		private void update() {
			if (DictionaryLoader.isRunning()) return;
			update.setSummary(R.string.words_update_checking); update.setEnabled(false);
			Context app = getActivity().getApplicationContext();
			WordListUpdate.check(app, store, LanguageCollection.getAll(store.getEnabledLanguageIds()), n -> {
				if (!isAdded()) return;
				update.setEnabled(true);
				if (n <= 0) update.setSummary(n == 0 ? R.string.words_update_none : R.string.words_update_failed); else showLoading();
			});
		}
		private void licence() {
			String text;
			try (java.io.InputStream in = getActivity().getAssets().open("LICENSE.txt"); java.util.Scanner s = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) { text = s.next().replaceAll("(?m)^ +", ""); } catch (java.io.IOException e) { return; }
			try (java.io.InputStream in = getActivity().getAssets().open("japanese/LICENSE.txt"); java.util.Scanner s = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) { text = s.next() + "\n\n" + text; } catch (java.io.IOException ignored) { }
			new AlertDialog.Builder(getActivity()).setTitle(R.string.about_title).setMessage(getString(R.string.about_text) + "\n\n" + text).setPositiveButton(android.R.string.ok, null).show();
		}
	}

	public static class Languages extends Page {
		private final Runnable loading = this::refresh;
		private ArrayList<Integer> loaded = new ArrayList<>();
		private boolean wasRunning;
		@Override int title() { return R.string.language_selection_title; }
		@Override void fill() {
			row(screen, getString(R.string.words_delete_unused), getString(R.string.words_delete_unused_summary), this::deleteUnused);
			ArrayList<Integer> on = store.getEnabledLanguageIds();
			ArrayList<Language> all = LanguageCollection.getAll(on, true);
			for (Language l : LanguageCollection.getAll(true)) if (!on.contains(l.getId())) all.add(l);
			for (Language l : all) {
				CheckBoxPreference p = new CheckBoxPreference(getActivity());
				p.setPersistent(false); p.setKey("" + l.getId()); p.setTitle(l.getName()); p.setChecked(on.contains(l.getId()));
				p.setOnPreferenceChangeListener((x, v) -> set(l, (Boolean) v));
				screen.addPreference(p);
			}
			refresh();
		}
		@Override public void onResume() { super.onResume(); DictionaryLoader.listen(loading, true); }
		@Override public void onPause() { super.onPause(); DictionaryLoader.listen(loading, false); }
		private boolean set(Language l, boolean on) {
			List<Integer> ids = store.getEnabledLanguageIds();
			if (on) ids.add(l.getId()); else ids.remove((Integer) l.getId());
			if (ids.isEmpty()) return false;
			store.saveEnabledLanguageIds(ids);
			if (on && !loaded.contains(l.getId()) && !(l.getId() == 534570 && !store.getRomaji() && org.ponydroidos.equestrian.japanese.Japanese.available(getActivity()))) DictionaryLoader.load(getActivity().getApplicationContext(), store, l);
			return true;
		}
		private void refresh() {
			boolean run = DictionaryLoader.isRunning();
			if (run && wasRunning) {
				// only the row being loaded moves
				for (int i = 1; i < screen.getPreferenceCount(); i++) { Preference p = screen.getPreference(i); if (DictionaryLoader.language().contentEquals(p.getTitle())) p.setSummary(DictionaryLoader.percent() + " %"); }
				return;
			}
			wasRunning = run;
			if (!run && DictionaryLoader.error() != null) toast(DictionaryLoader.error());
			Context c = getActivity().getApplicationContext();
			ArrayList<Language> all = LanguageCollection.getAll();
			DataStore.exists(ids -> {
				String[] text = new String[all.size()];
				for (int i = 0; i < text.length; i++) {
					WordFile f = new WordFile(c, all.get(i), c.getAssets());
					text[i] = f.getFormattedWords(c.getString(R.string.language_selection_words)) + ", " + (ids.contains(all.get(i).getId()) ? c.getString(R.string.language_selection_language_loaded) : f.getFormattedSize());
				}
				ui(() -> { loaded = ids; for (int i = 0; i < text.length; i++) { Preference p = screen.findPreference("" + all.get(i).getId()); if (p != null) p.setSummary(text[i]); } });
			}, all);
		}
		private void deleteUnused() {
			if (DictionaryLoader.isRunning()) return;
			ArrayList<Integer> on = store.getEnabledLanguageIds(); ArrayList<Language> off = new ArrayList<>();
			for (int id : loaded) if (!on.contains(id)) off.add(LanguageCollection.getLanguage(id));
			if (off.isEmpty()) { toast(getString(R.string.words_delete_unused_none)); return; }
			DictionaryDeleter.getInstance(getActivity().getApplicationContext()).deleteLanguages(off, () -> ui(() -> { toast(getString(R.string.dictionary_truncated)); refresh(); }));
		}
	}

	/** The words the user added, to correct or remove. */
	public static class Words extends Page {
		private static final int MAX = 500;
		@Override int title() { return R.string.pref_category_custom_words; }
		@Override void fill() {}
		@Override public void onResume() { super.onResume(); load(); }
		private void load() {
			DataStore.getCustomWords(l -> ui(() -> {
				screen.removeAll();
				if (l.isEmpty()) row(screen, getString(R.string.words_none), getString(R.string.words_none_summary), null).setSelectable(false);
				for (CustomWord w : l) row(screen, w.word, w.language.getName(), () -> edit(w));
			}), "", MAX, 0);
		}
		private void edit(CustomWord w) {
			EditText e = new EditText(getActivity()); e.setText(w.word); e.setSelection(w.word.length()); e.setSingleLine();
			FrameLayout f = new FrameLayout(getActivity()); int p = Math.round(20 * getResources().getDisplayMetrics().density); f.setPadding(p, p / 2, p, 0); f.addView(e);
			new AlertDialog.Builder(getActivity()).setTitle(R.string.edit_word_title).setView(f)
				.setPositiveButton(R.string.edit_word_save, (d, i) -> DataStore.editCustomWord(r -> ui(() -> { if (r.statusCode() != 0) toast(r.toHumanFriendlyString(getActivity())); load(); }), w.language, w.word, e.getText().toString()))
				.setNeutralButton(R.string.delete, (d, i) -> DataStore.deleteCustomWord(() -> ui(() -> { toast(getString(R.string.delete_words_deleted_x, w.word)); load(); }), w.language, w.word))
				.setNegativeButton(android.R.string.cancel, null).show();
		}
	}

	public static class Keys extends Page {
		private int down;
		@Override int title() { return R.string.pref_category_function_keys; }
		@Override void fill() {
			for (Cmd c : Cmd.KEYS) { Preference p = row(screen, getString(c.name), "", () -> ask(c)); p.setKey(c.id); p.setPersistent(false); }
			row(screen, getString(R.string.function_reset_keys_title), null, () -> { store.resetKeys(); show(); toast(getString(R.string.function_reset_keys_done)); });
			show();
		}
		private void show() { for (Cmd c : Cmd.KEYS) screen.findPreference(c.id).setSummary(name(store.getKey(c))); }
		private String name(int k) {
			if (k == 0) return "--";
			String s;
			switch (Math.abs(k)) {
				case KeyEvent.KEYCODE_STAR: s = "✱"; break;
				case KeyEvent.KEYCODE_POUND: s = "#"; break;
				case KeyEvent.KEYCODE_DPAD_UP: s = "▲"; break;
				case KeyEvent.KEYCODE_DPAD_DOWN: s = "▼"; break;
				case KeyEvent.KEYCODE_DPAD_LEFT: s = "◀"; break;
				case KeyEvent.KEYCODE_DPAD_RIGHT: s = "▶"; break;
				case KeyEvent.KEYCODE_BACK: s = getString(R.string.key_back); break;
				case KeyEvent.KEYCODE_CALL: s = getString(R.string.key_call); break;
				case KeyEvent.KEYCODE_VOLUME_UP: s = getString(R.string.key_volume_up); break;
				case KeyEvent.KEYCODE_VOLUME_DOWN: s = getString(R.string.key_volume_down); break;
				default: s = KeyEvent.keyCodeToString(Math.abs(k)).replace("KEYCODE_", "").replace('_', ' ');
			}
			return k < 0 ? s + " " + getString(R.string.key_hold_key) : s;
		}
		private void ask(Cmd c) {
			down = 0;
			AlertDialog d = new AlertDialog.Builder(getActivity()).setTitle(c.name).setMessage(getString(R.string.function_assign_instructions, getString(c.name))).create();
			d.setOnKeyListener((x, k, e) -> {
				if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) return true;
				if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
					if (e.getAction() == KeyEvent.ACTION_UP && down == k) { if (k == KeyEvent.KEYCODE_2) set(c, 0); if (k == KeyEvent.KEYCODE_2 || k == KeyEvent.KEYCODE_0) x.dismiss(); }
					if (e.getAction() == KeyEvent.ACTION_DOWN) down = k;
					return true;
				}
				if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) down = k; else if (down == k && e.getRepeatCount() == 1) { down = 0; set(c, -k); x.dismiss(); } }
				else if (down == k) { down = 0; set(c, k); x.dismiss(); }
				return true;
			});
			d.show();
		}
		private void set(Cmd c, int k) { store.setKey(c, k); show(); }
	}
}
