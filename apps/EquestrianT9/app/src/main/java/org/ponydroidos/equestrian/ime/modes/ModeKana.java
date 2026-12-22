// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.ime.modes;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.hacks.InputType;
import org.ponydroidos.equestrian.japanese.Converter;
import org.ponydroidos.equestrian.japanese.Japanese;
import org.ponydroidos.equestrian.japanese.Kana;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.languages.LanguageKind;
import org.ponydroidos.equestrian.settings.SettingsStore;

import java.util.ArrayList;
import java.util.List;

/** Japanese the way Japanese phones do it: kana by tapping, the kanji to pick from while typing. The first entry is always the kana as typed. */
public final class ModeKana extends InputMode {
	private static final int LONGEST = 40;
	private final StringBuilder kana = new StringBuilder();
	/** The last letter still turns when its key is pressed again. */
	private boolean open;
	private final boolean learns;
	@NonNull private volatile List<Converter.Pick> picks = new ArrayList<>();

	ModeKana(SettingsStore settings, @NonNull Language language, @Nullable InputType inputType) { super(settings, inputType); this.language = language; learns = inputType == null || inputType.mayLearn(); }

	@Override public int getId() { return MODE_KANA; }
	@NonNull @Override public String toString() { return "かな漢字"; }
	@NonNull @Override public String toAccessibilityString(@NonNull Context c) { return toString(); }
	@Override protected boolean setLanguage(@Nullable Language l) { return LanguageKind.isJapanese(l) && super.setLanguage(l); }
	@Override public InputMode copy(InputMode other) { return this; }

	// ---- letters
	@Override public boolean onNumber(int n, boolean hold, int repeat, @NonNull String[] around) {
		char next = !hold && open && kana.length() > 0 ? Kana.turn(kana.charAt(kana.length() - 1), n, 1) : 0;
		if (next != 0) kana.setCharAt(kana.length() - 1, next);
		else if (kana.length() < LONGEST) { kana.append(hold ? (char) ('0' + n) : Kana.first(n)); open = !hold; }
		return true;
	}
	/** ゛, ゜ and small letters. */
	public void star() { change(Kana.star(kana.charAt(kana.length() - 1))); }
	/** Pressed once too often. */
	public void turnBack() { char c = kana.charAt(kana.length() - 1); int k = Kana.key(c); if (k >= 0) change(Kana.turn(c, k, -1)); }
	private void change(char c) { if (c != 0) { kana.setCharAt(kana.length() - 1, c); open = true; } }
	/** The next press of the same key begins a new letter. False if it did already. */
	public boolean close() { boolean was = open; open = false; return was; }
	@Override public boolean onBackspace() { if (kana.length() < 2) return false; kana.setLength(kana.length() - 1); open = false; return true; }

	@Override public boolean isTyping() { return kana.length() > 0; }
	@Override public int getSequenceLength() { return isTyping() ? 1000 : 0; }
	@Override public void reset() { super.reset(); kana.setLength(0); open = false; picks = new ArrayList<>(); Japanese.stop(); }

	// ---- words
	@Override public void loadSuggestions(String current) {
		String k = kana.toString(); picks = new ArrayList<>(); ArrayList<String> own = new ArrayList<>(); if (!k.isEmpty()) own.add(k); suggestions = own;
		onSuggestionsUpdated.run();         // the letters at once, the kanji as soon as they are found
		if (k.isEmpty()) { Japanese.stop(); return; }
		Runnable tell = onSuggestionsUpdated;
		Japanese.pick(k, l -> { ArrayList<String> all = new ArrayList<>(l.size() + 1); all.add(k); for (Converter.Pick p : l) if (!p.text.equals(k)) all.add(p.text); picks = l; suggestions = all; tell.run(); });
	}
	private Converter.Pick find(String word) { for (Converter.Pick p : picks) if (p.text.equals(word)) return p; return null; }
	/** The letters this word leaves for the next one. */
	@NonNull public String rest(String word) { Converter.Pick p = word.contentEquals(kana) ? null : find(word); return p == null || p.used >= kana.length() ? "" : kana.substring(p.used); }

	/** One word is written, the letters it doesn't cover are still being typed. */
	public void onPicked(@NonNull String word) {
		String rest = rest(word); learn(word); reset();
		kana.append(rest);
	}
	@Override public void onAcceptSuggestion(@NonNull String word, boolean preserve) { learn(word); reset(); }
	private void learn(String word) {
		if (!learns || word.isEmpty()) return;
		Converter.Pick p = find(word);
		if (p != null) Japanese.learn(p.reading, p.text); else if (word.length() > 1 && word.contentEquals(kana)) Japanese.learn(word, word);
	}
}
