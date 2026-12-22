// SPDX-License-Identifier: Apache-2.0
// Based on SuggestionOps and SuggestionsBar of Traditional T9, Copyright Dimo Karaivanov and contributors.
// Changed by PonyDroidOS, December 2026: one class without any views of its own, no next word guesses.
package org.ponydroidos.equestrian;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.hacks.AppHacks;
import org.ponydroidos.equestrian.ime.helpers.TextField;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.util.Text;
import org.ponydroidos.equestrian.util.TextTools;
import org.ponydroidos.equestrian.util.chars.Characters;
import org.ponydroidos.equestrian.util.sys.Clipboard;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Consumer;

/** The words to pick from, and putting the picked one into the text field. */
public final class Suggestions {
	private static final String CLIPBOARD_SUFFIX = "\u200B...\u200B";
	public static final String SHOW_GROUP_0_SUGGESTION = "(…\u200A)";
	public static final String SHOW_GROUP_1_SUGGESTION = "(…\u200B)";
	private static final String SHOW_MORE = "(...)";
	private static final String STEM_SUFFIX = "… +";
	private static final String STEM_VARIATION_PREFIX = "…";
	private static final String STEM_PUNCTUATION_VARIATION_PREFIX = "\u200B";

	private final Handler delayed = new Handler(Looper.getMainLooper());
	private final Consumer<String> onDelayedAccept;
	private final Runnable onChange;
	private final AppHacks appHacks;
	private final SettingsStore settings;
	@NonNull private TextField textField = new TextField(null, null, null);
	private boolean limited;

	/** What the bar shows. */
	final ArrayList<String> visible = new ArrayList<>();
	int selected = 0;
	boolean shown = true;
	@Nullable private List<String> words = null;
	@NonNull private String stem = "";

	Suggestions(SettingsStore settings, AppHacks appHacks, Consumer<String> onDelayedAccept, Runnable onChange) {
		this.settings = settings; this.appHacks = appHacks; this.onDelayedAccept = onDelayedAccept; this.onChange = onChange;
	}
	void setField(@NonNull TextField f, boolean limited) { textField = f; this.limited = limited; }

	public boolean isEmpty() { return visible.isEmpty(); }
	public boolean containsStem() { return !stem.isEmpty(); }
	public int getCurrentIndex() { return selected; }

	public void clear() {
		set(null);
		appHacks.setComposingText("");
		textField.finishComposingText();
	}
	public void set(@Nullable List<String> list) { set(list, 0, false); }
	public void set(@Nullable List<String> list, int select, boolean containsGenerated) {
		shown = limited || settings.getShowSuggestions();
		fill(list, select, containsGenerated);
	}
	void setClipboard(@NonNull LinkedList<CharSequence> clips) {
		ArrayList<String> l = new ArrayList<>(clips.size());
		for (int i = clips.size() - 1; i >= 0; i--) { String s = Clipboard.getPreview(i, CLIPBOARD_SUFFIX); if (s != null) l.add(s); }
		shown = true;
		fill(l, 0, false);
	}

	private void fill(@Nullable List<String> list, int select, boolean containsGenerated) {
		boolean had = !visible.isEmpty();
		if ((words == null || words.isEmpty()) && (list == null || list.isEmpty())) { if (had) onChange.run(); return; }
		words = list;
		selected = list == null || list.isEmpty() ? 0 : Math.max(select, 0);
		visible.clear();
		setStem(list, containsGenerated);
		boolean onlySpecial = list != null && !list.isEmpty() && !new Text(list.get(0)).isAlphabetic();
		addVisible(onlySpecial ? Integer.MAX_VALUE : SettingsStore.SUGGESTIONS_MAX);
		selected = Math.max(Math.min(selected, visible.size() - 1), 0);
		onChange.run();
	}
	private void setStem(@Nullable List<String> list, boolean containsGenerated) {
		stem = "";
		if (list == null || list.size() < 2) return;
		String first = list.get(0);
		stem = containsGenerated && first.length() > 1 ? first.substring(0, first.length() - 1) : "";
		// a single letter with punctuation, like "j'", looks better as it is
		if (stem.length() == 1 && first.length() == 2 && !Character.isAlphabetic(first.charAt(1))) stem = "";
		boolean alone = true;
		for (int i = 1; alone && i < list.size(); i++) alone = !list.get(i).contains(stem);
		if (alone) stem = "";
		if (!stem.isEmpty() && !list.contains(stem)) { visible.add(stem + STEM_SUFFIX); selected++; }
	}
	private void addVisible(int limit) {
		if (words == null) return;
		for (int i = 0, end = Math.min(limit, words.size()); i < end; i++) visible.add(shorten(words.get(i)));
		if (words.size() > limit) visible.add(SHOW_MORE);
	}
	private String shorten(String s) {
		if (stem.isEmpty() || s.length() != stem.length() + 1 || !s.toLowerCase().startsWith(stem.toLowerCase())) return readable(s);
		String end = s.substring(stem.length());
		char c = end.charAt(0);
		String prefix = Characters.isFathatan(c) ? " " : Character.isAlphabetic(c) && !Characters.isCombiningPunctuation(c) ? STEM_VARIATION_PREFIX : STEM_PUNCTUATION_VARIATION_PREFIX;
		return prefix + readable(end);
	}
	private static String readable(String s) {
		if (TextTools.isCombining(s)) return Characters.COMBINING_BASE + s;
		return switch (s) {
			case "\n" -> Characters.NEW_LINE;
			case "\t" -> Characters.TAB;
			case Characters.ZWJ -> Characters.ZWJ_GRAPHIC;
			case Characters.ZWNJ -> Characters.ZWNJ_GRAPHIC;
			default -> s;
		};
	}

	/** The word behind entry number id, without the shortenings of the bar. */
	@NonNull public String get(int id) {
		String s = getRaw(id);
		if (s.endsWith(CLIPBOARD_SUFFIX) && words != null) s = Clipboard.get(words.size() - id - 1);
		if (s.equals(SHOW_MORE) || s.equals(SHOW_GROUP_1_SUGGESTION) || s.equals(SHOW_GROUP_0_SUGGESTION)) return Characters.PLACEHOLDER;
		if (s.equals(Characters.NEW_LINE)) return "\n";
		if (s.equals(Characters.TAB)) return "\t";
		s = s.replace(Characters.ZWNJ_GRAPHIC, Characters.ZWNJ).replace(Characters.ZWJ_GRAPHIC, Characters.ZWJ);
		if (s.length() == 1) return s;
		int end = s.indexOf(STEM_SUFFIX), start = 0;
		if (end == -1) end = s.length();
		for (String p : new String[]{STEM_VARIATION_PREFIX, STEM_PUNCTUATION_VARIATION_PREFIX, Characters.COMBINING_BASE}) {
			int i = s.indexOf(p) + 1;
			if (i < end) start = Math.max(start, i);
		}
		return start == 0 && end == s.length() ? s : stem + s.substring(start, end);
	}
	@NonNull public String getRaw(int id) {
		int i = containsStem() ? id - 1 : id;
		return i < 0 || words == null || i >= words.size() ? "" : words.get(i);
	}
	public String getCurrent() { return get(selected); }
	public String getCurrentRaw() { return getRaw(selected); }
	public String getCurrent(Language language, int maxLength) {
		if (maxLength == 0 || isEmpty()) return "";
		Text t = new Text(language, getCurrent());
		return maxLength > 0 && !t.isEmpty() && t.codePointLength() > maxLength ? t.substringCodePoints(0, maxLength) : t.toString();
	}

	public void scroll(int by) {
		int n = visible.size();
		if (n <= 1) return;
		selected += by;
		if (selected >= n) selected = containsStem() ? 1 : 0;
		else if (selected < 0 || selected == 0 && containsStem()) selected = n - 1;
		if (visible.get(selected).equals(SHOW_MORE)) {
			visible.clear();
			addVisible(Integer.MAX_VALUE);
			if (by < 0) selected = visible.size() - 1;
			selected = Math.max(0, Math.min(selected, visible.size() - 1));
		}
		onChange.run();
	}
	/** By touch. False if it only made the list longer. */
	boolean select(int i) {
		if (i < 0 || i >= visible.size() || containsStem() && i == 0) return false;
		selected = i;
		if (visible.get(i).equals(SHOW_MORE)) { visible.clear(); addVisible(Integer.MAX_VALUE); onChange.run(); return false; }
		return true;
	}

	// ---- into the text field
	public String acceptCurrent() {
		String s = getCurrent();
		if (Characters.PLACEHOLDER.equals(s)) return "";
		if (!s.isEmpty()) commit(true, true);
		return s;
	}
	public String acceptEdited() {
		String s = getCurrent();
		if (s.isEmpty() || Characters.PLACEHOLDER.equals(s)) return "";
		String c = textField.getComposingText();
		if (c.length() > s.length() && !c.endsWith(s)) appHacks.setComposingText(c.substring(0, c.length() - s.length()) + s);
		textField.finishComposingText();
		return s;
	}
	public String acceptIncomplete() {
		String s = getCurrent();
		if (Characters.PLACEHOLDER.equals(s)) return "";
		commit(false, true);
		return s;
	}
	/** Leaves the list alone, so it doesn't flash while the next words are being looked up. */
	public String acceptIncompleteAndKeepList() {
		if (Characters.PLACEHOLDER.equals(getCurrent())) return "";
		commit(false, false);
		return getCurrent();
	}
	public void commit(boolean entire, boolean clearList) {
		if (!isEmpty()) {
			if (entire) {
				String s = getCurrent();
				if (appHacks.shouldRefreshComposingTextBeforeCommit(s)) textField.replaceComposingText(s);
				if (textField.getComposingText().equals(s)) textField.finishComposingText(); else textField.setText(s);
			} else textField.finishComposingText();
		}
		if (clearList) set(null);
	}
	/** Picks the current word after so many ms; 0 is at once and negative never. */
	public boolean scheduleDelayedAccept(int delay) {
		cancelDelayedAccept();
		if (isEmpty()) return false;
		if (delay == 0) { onDelayedAccept.accept(acceptCurrent()); return true; }
		if (delay > 0) delayed.postDelayed(() -> onDelayedAccept.accept(acceptCurrent()), delay);
		return false;
	}
	public void cancelDelayedAccept() { delayed.removeCallbacksAndMessages(null); }
}
