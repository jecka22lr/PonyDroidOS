// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS, with parts of Traditional T9 (Apache-2.0)
package org.ponydroidos.equestrian.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import org.ponydroidos.equestrian.Cmd;
import org.ponydroidos.equestrian.Suggestions;
import org.ponydroidos.equestrian.ime.modes.InputMode;
import org.ponydroidos.equestrian.ime.modes.InputModeKind;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.languages.LanguageCollection;
import org.ponydroidos.equestrian.util.chars.Characters;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Every setting. The names of the stored values are Traditional T9's, so its settings can be copied over. */
public final class SettingsStore {
	public static final int AUTO_ASSISTANCE_BEFORE_TEXT = 50; // chars
	public static final int AUTO_ASSISTANCE_AFTER_TEXT = 2; // chars
	public static final int BACKSPACE_ACCELERATION_MAX_CHARS = 20; // most chars deleted at once in very long words
	public static final int BACKSPACE_ACCELERATION_MAX_CHARS_NO_SPACE = 4; // the same for languages without spaces
	public static final int BACKSPACE_ACCELERATION_REPEAT_DEBOUNCE = 5;
	public static final int CLIPBOARD_PREVIEW_LENGTH = 20;
	public static final int COMPOSING_TEXT_RESTART_THRESHOLD = 150; // ms
	public static final int DICTIONARY_AUTO_LOAD_COOLDOWN_TIME = 1200000; // 20 minutes in ms
	public static final int DICTIONARY_DOWNLOAD_CONNECTION_TIMEOUT = 10000; // ms
	public static final int DICTIONARY_DOWNLOAD_READ_TIMEOUT = 10000; // ms
	public static final int DICTIONARY_IMPORT_BATCH_SIZE = 5000; // words
	public static final int DICTIONARY_IMPORT_PROGRESS_UPDATE_TIME = 250; // ms
	public static final long INPUT_CONNECTION_MAX_WAIT = 50; // ms
	public static final int SHIFT_STATE_DEBOUNCE_TIME = 175; // ms
	public static final byte SLOW_QUERY_TIME = 50; // ms
	public static final int SLOW_QUERY_TIMEOUT = 3000; // ms
	public static final int SUGGESTIONS_MAX = 20;
	public static final int SUGGESTIONS_MIN = 8;
	public static final int WORD_BACKGROUND_TASKS_DELAY = 15000; // ms
	public static final int WORD_FREQUENCY_MAX = 25500;
	public static final int WORD_FREQUENCY_NORMALIZATION_DIVIDER = 100;
	public static final int WORD_PAIR_MAX = 1250;
	public static final int WORD_PAIR_MAX_WORD_LENGTH = 6;
	public static final String CHARS_GROUP_0 = "0", CHARS_GROUP_1 = "1";

	private static final String HOTKEYS_READY = "hotkeys_v6";
	private final SharedPreferences prefs;

	public SettingsStore(Context c) { prefs = PreferenceManager.getDefaultSharedPreferences(c); }

	private boolean on(String key, boolean def) { return prefs.getBoolean(key, def); }
	private int number(String key, int def) { try { return Integer.parseInt(prefs.getString(key, "" + def)); } catch (RuntimeException e) { return def; } }

	// ---- keys
	/** Fills in the default keys the first time. Keys this phone lacks stay empty. */
	public void prepareKeys() {
		if (on(HOTKEYS_READY, false)) return;
		SharedPreferences.Editor e = prefs.edit();
		for (Cmd c : Cmd.KEYS) {
			int k = c.key != 0 && KeyCharacterMap.deviceHasKey(Math.abs(c.key)) ? c.key : 0;
			if (c == Cmd.SPACE_KOREAN && k == 0) k = KeyEvent.KEYCODE_STAR;
			if (c == Cmd.BACKSPACE && !KeyCharacterMap.deviceHasKey(KeyEvent.KEYCODE_CLEAR) && !KeyCharacterMap.deviceHasKey(KeyEvent.KEYCODE_DEL)) k = KeyEvent.KEYCODE_BACK;
			e.putString(c.id, "" + k);
		}
		e.putBoolean(HOTKEYS_READY, true).apply();
	}
	public void resetKeys() { prefs.edit().remove(HOTKEYS_READY).apply(); prepareKeys(); }
	public int getKey(Cmd c) { return number(c.id, 0); }
	/** One key does one thing: whatever had this key loses it. Star is the exception, it is also the space of Korean. */
	public void setKey(Cmd c, int key) {
		SharedPreferences.Editor e = prefs.edit();
		if (key != 0) for (Cmd o : Cmd.KEYS) if (o != c && o != Cmd.SPACE_KOREAN && getKey(o) == key) e.putString(o.id, "0");
		e.putString(c.id, "" + key).apply();
	}
	public int getKeyBackspace() { return getKey(Cmd.BACKSPACE); }
	public boolean getHoldToType() { return on("pref_hold_to_type", true); }
	public int getKeyPadDebounceTime() { return number("pref_key_pad_debounce_time", 0); }

	// ---- languages
	public ArrayList<Integer> getEnabledLanguageIds() {
		ArrayList<Integer> list = new ArrayList<>();
		for (String s : prefs.getStringSet("pref_languages", Collections.emptySet())) try { list.add(Integer.parseInt(s)); } catch (NumberFormatException ignored) { }
		if (list.isEmpty()) list.add(LanguageCollection.getDefault().getId());
		Collections.sort(list);
		return list;
	}
	public void saveEnabledLanguageIds(List<Integer> ids) {
		Set<String> s = new HashSet<>();
		for (int id : ids) if (LanguageCollection.getLanguage(id) != null) s.add("" + id);
		if (!s.isEmpty()) prefs.edit().putStringSet("pref_languages", s).apply();
	}
	public int getInputLanguage() { return prefs.getInt("pref_input_language", LanguageCollection.getDefault().getId()); }
	public void saveInputLanguage(int id) { if (id != prefs.getInt("pref_input_language", -1)) prefs.edit().putInt("pref_input_language", id).apply(); }
	/** The newer word list the user fetched, as upstream's revision. Empty once this app comes with another one than back then. */
	public String getWordListRevision(Language l, String own) {
		String[] s = prefs.getString("words_revision_" + l.getId(), "").split(">");
		return s.length == 2 && s[0].equals(own) ? s[1] : "";
	}
	public void setWordListRevision(Language l, String own, String newer) { prefs.edit().putString("words_revision_" + l.getId(), own + ">" + newer).apply(); }
	public String[] getRecentEmojis() { return prefs.getString("emoji_recent", "").split(" "); }
	public void saveRecentEmojis(java.util.List<String> l) { prefs.edit().putString("emoji_recent", String.join(" ", l)).apply(); }
	/** 0 is the yellow one. */
	public int getEmojiTone() { return prefs.getInt("emoji_tone", 0); }
	public void saveEmojiTone(int t) { prefs.edit().putInt("emoji_tone", t).apply(); }

	/** Two languages are switched directly, more get a list to pick from. */
	public boolean getQuickSwitchLanguage() { return getEnabledLanguageIds().size() < 3; }

	// ---- the last used way of typing
	public int getInputMode() { return prefs.getInt("pref_input_mode", InputMode.MODE_PREDICTIVE); }
	public void saveInputMode(int mode) { prefs.edit().putInt("pref_input_mode", mode).apply(); }
	/** Japanese by Latin letters, as Traditional T9 does it, in place of kana. */
	public boolean getRomaji() { return on("japanese_romaji", false); }
	public void saveRomaji(boolean on) { prefs.edit().putBoolean("japanese_romaji", on).apply(); }
	public int getTextCase() { return prefs.getInt("pref_text_case", InputMode.CASE_LOWER); }
	public void saveTextCase(int c) { prefs.edit().putInt("pref_text_case", c).apply(); }

	// ---- typing
	public boolean getPredictiveMode() { return on("pref_predictive_mode", true); }
	public boolean getAutoSpacePredictive() { return on("auto_space_predictive", true); }
	public boolean getAutoSpaceAbc() { return getAutoSpacePredictive(); }
	public boolean getAutoTextCasePredictive() { return on("auto_text_case_predictive", true); }
	public boolean getAutoTextCaseAbc() { return getAutoTextCasePredictive(); }
	public boolean getAutoCapitalsAfterNewlinePredictive() { return getAutoTextCasePredictive() && on("auto_capitals_after_newline_predictive", false); }
	public boolean getAutoCapitalsAfterNewlineAbc() { return getAutoCapitalsAfterNewlinePredictive(); }
	public boolean getAutoTrimTrailingSpace() { return on("auto_trim_trailing_space", true); }
	public boolean isAutoTextCaseOn(InputMode m) { return (InputModeKind.isPredictive(m) || InputModeKind.isABC(m)) && getAutoTextCasePredictive(); }
	public boolean isAutoAssistanceOn(InputMode m) {
		return InputModeKind.isPredictive(m) && (getAutoSpacePredictive() || getAutoTextCasePredictive() || getPredictWordPairs())
			|| InputModeKind.isABC(m) && (getAutoSpacePredictive() || getAutoTextCasePredictive());
	}
	public boolean getPredictTopWords() { return on("pref_predict_top_words", true); }
	public boolean getPredictWordPairs() { return getPredictTopWords() && on("pref_predict_word_pairs", true); }
	public boolean getBackspaceAcceleration() { return on("backspace_acceleration", false); }
	public boolean getBackspaceRecomposing() { return on("backspace_recomposing", true); }
	public int getAutoAcceptTimeoutAbc() { return wait(number("pref_abc_auto_accept_time", 800)); }
	public int getAutoAcceptTimeoutPredictive() { return -1; }
	private int wait(int ms) { return ms > 0 ? ms + getKeyPadDebounceTime() : ms; }
	public String getDoubleZeroChar() { String s = prefs.getString("pref_double_zero_char", "."); return s.equals("\\n") ? "\n" : s; }
	public boolean areEmojisEnabled() { return on("pref_emojis", true); }
	public boolean getShowSuggestions() { return getInputMode() != InputMode.MODE_ABC || on("show_suggestions_abc", false); }

	// ---- compatibility with apps
	public boolean getAllowComposingText() { return on("pref_allow_composing_text", true); }
	public boolean getAutoDisableComposing() { return getAllowComposingText() && on("hack_auto_disable_composing", true); }
	public boolean getSendWithEnterInChatApps() { return on("hack_send_with_enter_in_chat_apps", false); }

	// ---- look
	public boolean isStatusIconEnabled() { return on("pref_status_icon", true); }
	/** Size of the words in the bar, in sp. */
	public int getTextSize() { return number("pref_bar_text_size", 20); }

	// ---- the characters on 0 and 1
	public ArrayList<String> getOrderedKeyChars(Language l, int key) {
		if (l == null) return new ArrayList<>();
		ArrayList<String> own = l.getKeyCharacters(key);
		if (key != 0) return own;
		ArrayList<String> r = new ArrayList<>(own.size() + 4);
		r.add(Characters.getSpace(l)); r.add("\n"); r.add("\t"); r.addAll(own);
		r.add(Math.min(7, r.size()), Suggestions.SHOW_GROUP_0_SUGGESTION);
		return r;
	}
	/** The same in one list: letter and number mode can't open the "more" entry, so the currency signs come with the others, $ next to %. */
	public ArrayList<String> getAllKeyChars(Language l, int key) {
		ArrayList<String> r = getOrderedKeyChars(l, key);
		if (key != 0 || !r.remove(Suggestions.SHOW_GROUP_0_SUGGESTION)) return r;
		for (String c : Characters.getCurrencies(l)) {
			if (r.contains(c)) continue;
			if (c.equals("$") && r.contains("%")) r.add(r.indexOf("%") + 1, c); else r.add(c);
		}
		return r;
	}
	public ArrayList<String> getCharsExtraAsList(Language l, String group) { return CHARS_GROUP_0.equals(group) ? new ArrayList<>(Characters.getCurrencies(l)) : new ArrayList<>(); }
}
