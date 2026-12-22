// SPDX-License-Identifier: Apache-2.0
// Based on Traditional T9, Copyright Dimo Karaivanov and contributors.
// Changed by PonyDroidOS, December 2026: the service and its eleven layers, the 35 command classes and the panels are
// this one class; gone are the touch layouts, voice input, next word guesses and the checks that woke the phone up.
package org.ponydroidos.equestrian;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.db.DataStore;
import org.ponydroidos.equestrian.db.words.DictionaryLoader;
import org.ponydroidos.equestrian.hacks.AppHacks;
import org.ponydroidos.equestrian.hacks.InputType;
import org.ponydroidos.equestrian.ime.helpers.CursorOps;
import org.ponydroidos.equestrian.ime.helpers.InputConnectionAsync;
import org.ponydroidos.equestrian.ime.helpers.InputModeValidator;
import org.ponydroidos.equestrian.ime.helpers.Key;
import org.ponydroidos.equestrian.ime.helpers.TextField;
import org.ponydroidos.equestrian.ime.helpers.TextSelection;
import org.ponydroidos.equestrian.ime.modes.InputMode;
import org.ponydroidos.equestrian.ime.modes.InputModeKind;
import org.ponydroidos.equestrian.ime.modes.ModeCheonjiin;
import org.ponydroidos.equestrian.ime.modes.ModeKana;
import org.ponydroidos.equestrian.ime.modes.ModeRecomposing;
import org.ponydroidos.equestrian.japanese.Japanese;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.languages.LanguageCollection;
import org.ponydroidos.equestrian.languages.LanguageKind;
import org.ponydroidos.equestrian.settings.Settings;
import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.ui.StatusIcon;
import org.ponydroidos.equestrian.util.Logger;
import org.ponydroidos.equestrian.util.SupremeExecutor;
import org.ponydroidos.equestrian.util.Text;
import org.ponydroidos.equestrian.util.Timer;
import org.ponydroidos.equestrian.util.chars.Characters;
import org.ponydroidos.equestrian.util.sys.Clipboard;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.concurrent.Future;

/** The keyboard. Keys come in at the top, words come out of the mode, and the bar shows both. */
public final class EquestrianT9 extends InputMethodService {
	private final Handler shiftLater = new Handler(Looper.getMainLooper()), wordsLater = new Handler(Looper.getMainLooper()), tidyLater = new Handler(Looper.getMainLooper());
	private final AppHacks appHacks = new AppHacks();
	private final Runnable onLoading = this::onLoading;
	SettingsStore settings;
	Suggestions suggestions;
	@Nullable private Bar bar;
	@Nullable private String barLook;
	@Nullable private Future<?> preparing;

	@NonNull private InputType inputType = new InputType(null, null);
	@NonNull private TextField textField = new TextField(null, null, null);
	@NonNull private TextSelection selection = new TextSelection(null, null);
	@NonNull private InputMode mode = InputMode.getInstance(null, null, null, null, InputMode.MODE_PASSTHROUGH);
	@NonNull private ArrayList<Integer> allowedModes = new ArrayList<>(), languages = new ArrayList<>();
	@Nullable private Language language;
	private int shownCase = InputMode.CASE_UNDEFINED;
	private boolean waitingForSpaceTrim;

	// ---------------------------------------------------------------- life

	@Override public void onCreate() {
		super.onCreate();
		settings = new SettingsStore(this);
		suggestions = new Suggestions(settings, appHacks, this::onAcceptedLater, this::barChanged);
		preparing = SupremeExecutor.submit(() -> prepare(this));
		DictionaryLoader.listen(onLoading, true);
	}
	/** Also called by the settings, which can run without the keyboard. */
	public static void prepare(android.content.Context c) {
		LanguageCollection.init(c.getApplicationContext());
		DataStore.init(c.getApplicationContext());
	}
	private void ready() {
		if (preparing == null) return;
		try { preparing.get(); } catch (Exception e) { Logger.e("EquestrianT9", "Starting again: " + e); prepare(this); }
		preparing = null;
		settings.prepareKeys();
	}
	@Override public void onDestroy() {
		DictionaryLoader.listen(onLoading, false);
		tidyLater.removeCallbacksAndMessages(null);
		finishTyping(true);
		InputConnectionAsync.destroy();
		super.onDestroy();
	}

	@Override public View onCreateInputView() { barLook = Bar.look(this); return bar = new Bar(this); }
	@Override public boolean onEvaluateFullscreenMode() { return false; }
	@Override public boolean onEvaluateInputViewShown() {
		super.onEvaluateInputViewShown();
		ready();
		if (language == null) findLanguage();
		setField(getCurrentInputEditorInfo());
		return wanted();
	}
	private boolean wanted() { return findModeId() != InputMode.MODE_PASSTHROUGH; }
	private void showBar() { if (!isInputViewShown() && wanted()) requestShowSelf(InputMethodManager.SHOW_IMPLICIT); }

	@Override public void onStartInput(EditorInfo field, boolean restarting) { start(field, restarting); }
	@Override public void onStartInputView(EditorInfo field, boolean restarting) { start(field, restarting); }
	@Override public void onFinishInputView(boolean finishing) { super.onFinishInputView(finishing); finishTyping(finishing); }
	@Override public void onFinishInput() { super.onFinishInput(); stop(); }

	private void start(EditorInfo field, boolean restarting) {
		ready();
		appHacks.onBeforeStart(this, settings, language, field, mode, suggestions, restarting);
		boolean again = restarting || textField.equals(getCurrentInputConnection(), field);
		setField(field);
		boolean otherLanguage = findLanguage();
		boolean same = !otherLanguage && mode.getId() == findModeId();
		if (again && same && appHacks.isRestartForbidden()) { showMode(); return; }
		// the bar coming up is no new field: the first letter is already being typed
		if (!restarting && again && same && mode.isTyping()) { showMode(); return; }

		resetRepeat();
		mode = InputMode.getInstance(settings, language, inputType, textField, findModeId());
		InputModeValidator.validateTextCase(mode, settings.getTextCase());
		if (bar != null) bar.page(Bar.WORDS);
		suggestions.set(null);
		updateCase(textField.getSurroundingStringForAutoAssistance(settings, mode)[0], false, false);
		if (InputModeKind.isPassthrough(mode)) { stop(); return; }

		tidyLater.removeCallbacksAndMessages(null);
		if (bar != null && !Bar.look(this).equals(barLook)) setInputView(onCreateInputView());
		if (!isInputViewShown()) updateInputViewShown();
		if (inputType.isText()) DataStore.loadWordPairs(LanguageCollection.getAll(languages));
		loadWordList();
	}
	private void stop() {
		finishTyping(true);
		if (isInputViewShown()) updateInputViewShown();
		tidyLater.removeCallbacksAndMessages(null);
		tidyLater.postDelayed(() -> SupremeExecutor.submit(() -> {
			if (DictionaryLoader.isRunning()) return;
			DataStore.saveWordPairs();
			DataStore.normalizeNext();
		}), SettingsStore.WORD_BACKGROUND_TASKS_DELAY);
	}
	private void finishTyping(boolean leaving) {
		wordsLater.removeCallbacksAndMessages(null);
		shiftLater.removeCallbacksAndMessages(null);
		suggestions.cancelDelayedAccept();
		// a whole sentence can be waiting here: it stays as it is shown
		if (mode instanceof ModeKana) { suggestions.commit(false, true); Japanese.save(); } else suggestions.clear();
		if (bar != null) bar.page(Bar.WORDS);
		if (leaving) {
			mode = InputMode.getInstance(null, null, null, null, InputMode.MODE_PASSTHROUGH);
			setField(null);
		} else mode.reset();
		showMode();
	}
	private void setField(@Nullable EditorInfo field) {
		if (textField.equals(getCurrentInputConnection(), field)) return;
		InputMethodService me = field != null ? this : null;
		inputType = new InputType(me, field);
		textField = new TextField(me, settings, field);
		selection = new TextSelection(me, inputType);
		appHacks.setDependencies(inputType, textField, selection);
		suggestions.setField(textField, inputType.isLimited());
	}
	/** True if it is another one than before. */
	private boolean findLanguage() {
		int old = language != null ? language.getId() : -1;
		languages = InputModeValidator.validateEnabledLanguages(settings.getEnabledLanguageIds());
		language = InputModeValidator.validateLanguage(LanguageCollection.getLanguage(settings.getInputLanguage()), languages);
		settings.saveInputLanguage(language.getId());
		Language wanted = textField.getLanguage(languages);
		if (wanted != null) language = wanted;
		return old != language.getId();
	}
	private int findModeId() {
		if (language == null || !inputType.isValid() || inputType.isLimited() && !inputType.isTeamsInitial() && !inputType.isTermux()) return InputMode.MODE_PASSTHROUGH;
		allowedModes = new ArrayList<>(inputType.determineInputModes(this));
		boolean kana = LanguageKind.isJapanese(language) && allowedModes.contains(InputMode.MODE_PREDICTIVE) && !inputType.isEmail() && Japanese.available(this);
		if (kana) { allowedModes.add(0, InputMode.MODE_KANA); Japanese.open(this); }
		else if (LanguageKind.isJapanese(language) && allowedModes.contains(InputMode.MODE_ABC)) { allowedModes.add(InputMode.MODE_HIRAGANA); allowedModes.add(InputMode.MODE_KATAKANA); }
		if (!language.hasABC()) allowedModes.remove((Integer) InputMode.MODE_ABC);
		if (!settings.getPredictiveMode()) allowedModes.remove((Integer) InputMode.MODE_PREDICTIVE);
		int m = settings.getInputMode();
		if (kana && m != InputMode.MODE_123 && !(m == InputMode.MODE_PREDICTIVE && settings.getRomaji())) return InputMode.MODE_KANA;
		return InputModeValidator.validateMode(m, allowedModes);
	}
	private void loadWordList() { if (InputModeKind.isPredictive(mode) && language != null) DictionaryLoader.autoLoad(this, settings, language); }

	// ---------------------------------------------------------------- the bar

	private void barChanged() { if (bar != null) bar.changed(); }
	private void onLoading() { barChanged(); if (DictionaryLoader.error() != null && isInputViewShown()) toast(DictionaryLoader.error()); }
	private void toast(int text) { toast(getString(text)); }
	private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }
	boolean isRtl() { return LanguageKind.isRTL(language); }
	/** On the plate at the start of the bar: the language or the letters, written the way the next word will be. */
	String modeName() { return page() == Bar.WORDS && !InputModeKind.isPassthrough(mode) ? mode.toString() : ""; }
	String note() {
		int p = page();
		if (p == Bar.LANGUAGES) return getString(R.string.language);
		if (p != Bar.WORDS) return getString(R.string.commands_select_command);
		if (DictionaryLoader.isRunning()) return getString(R.string.dictionary_loading, DictionaryLoader.language() + " " + DictionaryLoader.percent() + " %");
		return settings.getKey(Cmd.MENU) == -KeyEvent.KEYCODE_STAR && !InputModeKind.isRecomposing(mode) ? getString(R.string.hint_menu) : "";
	}
	private int page() { return bar == null ? Bar.WORDS : bar.page(); }
	private void page(int p) { if (bar != null) bar.page(p); }

	/** Text and state of the number keys while a menu is open. */
	@Nullable String menuText(int i) {
		if (page() == Bar.LANGUAGES) { Language l = i < languages.size() ? LanguageCollection.getLanguage(languages.get(i)) : null; return l == null ? null : l.getName(); }
		return getString((page() == Bar.MENU ? Cmd.MENU_KEYS : Cmd.TEXT_KEYS)[i].label);
	}
	boolean menuOn(int i) { return page() != Bar.MENU || can(Cmd.MENU_KEYS[i]); }

	/** Writes the language and case into the status bar. */
	private void showMode() {
		findShownCase();
		if (settings.isStatusIconEnabled()) {
			int icon = new StatusIcon(mode, language, shownCase).resourceId;
			if (icon == 0) hideStatusIcon(); else showStatusIcon(icon);
		} else hideStatusIcon();
		barChanged();
	}
	private void findShownCase() {
		int c = mode.getTextCase();
		if (language == null || !language.hasUpperCase()) { shownCase = InputMode.CASE_UNDEFINED; return; }
		Text word = new Text(language, suggestions.getCurrent());
		if (c == InputMode.CASE_UPPER || word.isEmpty() || !word.isAlphabetic()) { shownCase = c; return; }
		int w = word.getTextCase();
		shownCase = w == InputMode.CASE_UPPER ? InputMode.CASE_CAPITALIZE : w;
	}
	private void updateCaseLater(@Nullable String before, boolean find, boolean onlyLetters) {
		shiftLater.removeCallbacksAndMessages(null);
		shiftLater.postDelayed(() -> updateCase(before, find, onlyLetters), SettingsStore.SHIFT_STATE_DEBOUNCE_TIME);
	}
	private void updateCase(@Nullable String before, boolean find, boolean onlyLetters) {
		if (onlyLetters && !new Text(suggestions.getCurrent()).isAlphabetic()) return;
		if (find) mode.determineNextWordTextCase(before != null ? before : textField.getStringBeforeCursor(), -1);
		showMode();
	}

	// ---------------------------------------------------------------- keys

	private int ignoreUp, emojiKey, lastKey, repeats, lastNumber, numberRepeats;
	private boolean backspaceDone, okDone, backDone;

	private boolean off() { return getCurrentInputConnection() == null || InputModeKind.isPassthrough(mode); }
	private void resetRepeat() { repeats = numberRepeats = lastKey = lastNumber = 0; }

	@Override public boolean onKeyDown(int k, KeyEvent e) {
		if (tooSoon(k, e)) return true;
		if (off()) return false;
		if (page() == Bar.EMOJIS && isEmojiKey(k)) {
			emojiKey = k;
			if (e.getRepeatCount() == 0 || Key.isArrow(k)) onEmoji(bar.emojis.key(k));
			return true;
		}
		if (Key.isBackspace(settings, k)) {
			if (backspaceDone = closeMenu(e.getRepeatCount()) || onBackspace(e.getRepeatCount())) return true;
		}
		if (Key.isNumber(k)) { e.startTracking(); return true; }
		if (isHoldKey(-k)) e.startTracking();
		// never the default of the service: it would hide the bar instead of going back in the app
		if (k == KeyEvent.KEYCODE_BACK) { waitingForSpaceTrim = false; return backDone = closeMenu(e.getRepeatCount()); }
		backDone = false;
		okDone = Key.isOK(k) && e.getRepeatCount() == 0 && onOK();
		return okDone
			|| Key.isOK(k) && e.getRepeatCount() > 0
			|| onKey(-k, false, true) || onKey(k, true, true)
			|| Key.isPoundOrStar(k) && onText(String.valueOf((char) e.getUnicodeChar()), true)
			|| super.onKeyDown(k, e);
	}
	@Override public boolean onKeyLongPress(int k, KeyEvent e) {
		if (off()) return false;
		if (e.getRepeatCount() > 1) return true;
		ignoreUp = k;
		resetRepeat();
		if (Key.isNumber(k)) return onNumber(Key.codeToNumber(k), true, 0);
		if (onKey(-k, false, false)) return true;
		ignoreUp = 0;
		return false;
	}
	@Override public boolean onKeyUp(int k, KeyEvent e) {
		if (tooSoon(k, e)) return true;
		if (k == emojiKey) { emojiKey = 0; return true; }
		if (off()) return false;
		if (k == ignoreUp) { ignoreUp = 0; return true; }
		if (Key.isBackspace(settings, k) && backspaceDone) return true;
		repeats = lastKey == k ? repeats + 1 : 0;
		lastKey = k;
		if (Key.isNumber(k)) {
			numberRepeats = lastNumber == k ? numberRepeats + 1 : 0;
			lastNumber = k;
			return onNumber(Key.codeToNumber(k), false, numberRepeats);
		}
		if (k == KeyEvent.KEYCODE_BACK) return backDone;
		return Key.isOK(k) && okDone
			|| onKey(k, repeats > 0, false)
			|| Key.isPoundOrStar(k) && onText(String.valueOf((char) e.getUnicodeChar()), false)
			|| super.onKeyUp(k, e);
	}
	/** For worn keypads that send one press twice. */
	private boolean tooSoon(int k, KeyEvent e) {
		int ms = settings.getKeyPadDebounceTime();
		if (ms <= 0 || e.isLongPress()) return false;
		String t = "key_" + k;
		if (Timer.get(t) > 0 && Timer.get(t) < ms) return true;
		if (e.getAction() == KeyEvent.ACTION_UP) Timer.start(t);
		return false;
	}
	private boolean isHoldKey(int k) {
		if (InputModeKind.isRecomposing(mode) && (Key.isArrowLeft(-k) || Key.isArrowRight(-k))) return true;
		for (Cmd c : Cmd.KEYS) if (settings.getKey(c) == k) return true;
		return false;
	}

	/** Negative means held. With check, only tells whether the key would do something, so the app gets it if not. */
	private boolean onKey(int k, boolean repeat, boolean check) {
		if (k == 0 || k < 0 && Key.isNumber(-k) && !settings.getHoldToType()) return false;
		if (InputModeKind.isRecomposing(mode)) {
			if (Key.isArrowUp(k)) { if (!check) ((ModeRecomposing) mode).duplicateLetter(); return true; }
			if (Key.isArrowLeft(-k) || Key.isArrowRight(-k)) { if (!check) ((ModeRecomposing) mode).skipLetter(Key.isArrowLeft(-k)); return true; }
		}
		if (mode instanceof ModeKana && mode.isTyping() && page() == Bar.WORDS && onKanaKey(k, check)) return true;
		if (Key.isArrowLeft(k) && trimSpace(check)) return true;
		for (Cmd c : Cmd.KEYS) {
			if (settings.getKey(c) != k) continue;
			if (c == Cmd.SHIFT) return can(c) && (check || run(c)) || settings.getKey(Cmd.SPACE_KOREAN) == k && space(check);
			if (c == Cmd.SPACE_KOREAN) return space(check);
			if (c == Cmd.FILTER) return !suggestions.isEmpty() && page() == Bar.WORDS && (check || filter(repeat));
			return can(c) && (check || run(c));
		}
		return false;
	}

	/** While kana wait for their kanji: star for the little marks, hash back, right ends a letter, down and up go through the words. */
	private boolean onKanaKey(int k, boolean check) {
		ModeKana m = (ModeKana) mode; boolean picking = suggestions.getCurrentIndex() > 0;
		if (k == KeyEvent.KEYCODE_STAR || k == KeyEvent.KEYCODE_POUND) {
			if (check) return true;
			if (picking) { onAccepted(suggestions.acceptCurrent(), -1); return true; }
			if (k == KeyEvent.KEYCODE_STAR) m.star(); else m.turnBack();
			loadWords(null, null);
		} else if (k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_DPAD_RIGHT) { if (!check && (k == KeyEvent.KEYCODE_DPAD_DOWN || picking || !m.close())) scroll(false); }
		else if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_LEFT) { if (!check && picking) scroll(true); }
		else return false;
		return true;
	}
	private boolean isEmojiKey(int k) { return Key.isNumber(k) || Key.isPoundOrStar(k) || Key.isArrow(k) || Key.isOK(k) || Key.isBackspace(settings, k) || k == KeyEvent.KEYCODE_BACK; }
	/** What the emoji page answered to a key: something to write, nothing, or that it is done. */
	void onEmoji(@Nullable String s) {
		if (s == null) { page(Bar.WORDS); updateCase(null, true, false); return; }
		if (!s.isEmpty()) textField.setText(s);
		barChanged();
	}

	/** Back and CLR close a menu before they do anything else. */
	private boolean closeMenu(int repeat) {
		if (page() == Bar.WORDS || page() == Bar.TEXT && !selection.isEmpty()) return false;
		if (repeat > 0) return true;
		if (page() == Bar.TEXT && !suggestions.isEmpty()) suggestions.clear(); else page(Bar.WORDS);
		return true;
	}

	private boolean onBackspace(int repeat) {
		if (appHacks.onBackspace(settings, mode)) { mode.reset(); return false; }
		suggestions.cancelDelayedAccept();
		resetRepeat();
		boolean fast = settings.getBackspaceAcceleration() && repeat > 0;
		if (fast && repeat % SettingsStore.BACKSPACE_ACCELERATION_REPEAT_DEBOUNCE != 0) return true;
		if (mode instanceof ModeKana && mode.isTyping() && suggestions.getCurrentIndex() > 0) { if (repeat == 0) loadWords(null, null); return true; }     // back to the letters first
		mode.beforeDeleteText();
		if (repeat == 0 && mode.onBackspace() && selection.isEmpty()) {
			loadWords(null, InputModeKind.isRecomposing(mode) ? null : () -> recompose(0, false));
		} else {
			suggestions.commit(false, true);
			mode.reset();
			delete(fast);
			updateCaseLater(null, mode.noSuggestions(), false);
			recompose(repeat, !selection.isEmpty());
		}
		return true;
	}
	private void delete(boolean many) {
		int n = 1;
		if (!selection.isEmpty()) { n = selection.length(); selection.clear(false); }
		else if (many) { n = textField.getComposingText().length(); if (n == 0) n = Math.max(textField.getPaddedWordBeforeCursorLength(), 1); }
		textField.deleteChars(language, n);
	}
	/** Deleting up to a word takes it back into typing. */
	private void recompose(int repeat, boolean selected) {
		if (!settings.getBackspaceRecomposing() || repeat > 0 || page() != Bar.WORDS || selected || !suggestions.isEmpty() || DictionaryLoader.isRunning()) return;
		String word = mode.recompose();
		if (textField.recompose(word)) loadWords(word, null); else mode.reset();
	}

	boolean onNumber(int n, boolean hold, int repeat) {
		waitingForSpaceTrim = false;
		int p = page();
		if (p == Bar.LANGUAGES) { if (n > 0 && n <= languages.size()) { page(Bar.WORDS); setLanguage(languages.get(n - 1)); } return true; }
		if (p == Bar.MENU) {
			if (n == 0 || !can(Cmd.MENU_KEYS[n - 1])) return true;
			Cmd c = Cmd.MENU_KEYS[n - 1];
			if (c != Cmd.UNDO && c != Cmd.REDO) page(Bar.WORDS);
			run(c);
			return true;
		}
		if (p == Bar.TEXT) {
			if (!suggestions.isEmpty() && n != 9) suggestions.acceptCurrent();
			if (n > 0) run(Cmd.TEXT_KEYS[n - 1]); else if (!InputModeKind.isNumeric(mode)) onText(Characters.getSpace(language), false);
			return true;
		}
		if (hold && onKey(-Key.numberToCode(n), false, false)) return true;

		suggestions.cancelDelayedAccept();
		hold = hold && settings.getHoldToType();
		if (mode instanceof ModeKana && mode.isTyping() && suggestions.getCurrentIndex() > 0) onAccepted(suggestions.acceptCurrent(), -1);
		String[] around = textField.getSurroundingStringForAutoAssistance(settings, mode);
		if (mode.shouldAcceptPreviousSuggestion(suggestions.getCurrent(), n, hold)) {
			String last = suggestions.acceptIncompleteAndKeepList();
			mode.onAcceptSuggestion(last);
			around = fixSpaces(last, around, false, n);
		}
		mode.determineNextWordTextCase(around[0], n);
		if (!mode.onNumber(n, hold, repeat, around)) { showBar(); return false; }
		if (mode.shouldSelectNextSuggestion() && !mode.noSuggestions()) {
			scroll(false);
			suggestions.scheduleDelayedAccept(mode.getAutoAcceptTimeout());
		} else loadWords(null, null);
		return true;
	}

	private boolean onText(String text, boolean check) {
		if (mode.shouldIgnoreText(text)) return false;
		if (check) return true;
		suggestions.cancelDelayedAccept();
		String last = suggestions.acceptIncomplete();
		String[] around = textField.getSurroundingStringForAutoAssistance(settings, mode);
		if (!last.isEmpty()) { mode.onAcceptSuggestion(last); around = fixSpaces(last, around, false, -1); }
		mode.onAcceptSuggestion(text);
		textField.setText(text);
		around[0] += text;
		around = fixSpaces(text, around, true, -1);
		if (around[0].endsWith(Characters.getSpace(language))) waitingForSpaceTrim = true;
		showBar();
		mode.determineNextWordTextCase(around[0], -1);
		updateCase(around[0], false, false);
		return true;
	}
	private boolean space(boolean check) {
		if (!suggestions.isEmpty() && LanguageKind.isCJK(language)) { if (!check) onAccepted(suggestions.acceptCurrent(), KeyEvent.KEYCODE_ENTER); return true; }
		return onText(Characters.getSpace(language), check);
	}

	boolean onOK() {
		suggestions.cancelDelayedAccept();
		waitingForSpaceTrim = false;
		if (!suggestions.isEmpty()) {
			if (mode.shouldReplacePreviousSuggestion(suggestions.getCurrent())) mode.onReplaceSuggestion(suggestions.getCurrentRaw());
			else onAccepted(InputModeKind.isRecomposing(mode) ? suggestions.acceptEdited() : suggestions.acceptCurrent(), KeyEvent.KEYCODE_ENTER);
			return true;
		}
		if (page() != Bar.WORDS) { page(Bar.WORDS); return true; }
		int action = appHacks.getEditorAction(settings);
		boolean done;
		if (action == TextField.IME_ACTION_ENTER) {
			done = appHacks.onEnter();
			if (done) showBar();
			updateCase(null, true, false);
		} else {
			done = appHacks.onAction(action) || textField.performAction(action);
			if (!done) updateCase(null, true, false);
		}
		return done;
	}

	@Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end, int from, int to) {
		super.onUpdateSelection(oldStart, oldEnd, start, end, from, to);
		selection.onSelectionUpdate(start, end);
		if (CursorOps.isInputReset(oldStart, oldEnd, start, end, from, to)) {
			waitingForSpaceTrim = false;
			if (!appHacks.acceptComposingTextOnCursorReset(mode, suggestions, textField)) suggestions.clear();
		} else if (CursorOps.isMovedWhileTyping(start, end, from, to)) {
			waitingForSpaceTrim = false;
			mode.onCursorMove(suggestions.acceptIncomplete());
		} else if (CursorOps.isMovedFar(start, end, oldStart, oldEnd)) waitingForSpaceTrim = false;
	}

	// ---------------------------------------------------------------- words

	private void loadWords(@Nullable String current, @Nullable Runnable after) {
		if (InputModeKind.isPredictive(mode) && DictionaryLoader.isRunning()) {
			mode.reset();
			toast(R.string.dictionary_loading_please_wait);
			if (after != null) after.run();
			return;
		}
		mode.setOnSuggestionsUpdated(() -> onWords(after)).loadSuggestions(current == null ? suggestions.getCurrent() : current);
	}
	/** From any thread. */
	private void onWords(@Nullable Runnable after) {
		wordsLater.removeCallbacksAndMessages(null);
		wordsLater.post(() -> showWords(after));
	}
	private void showWords(@Nullable Runnable after) {
		String[] around = null;
		if (mode.shouldAcceptPreviousSuggestion(suggestions.getCurrent())) around = acceptPrevious();
		ArrayList<String> list = mode.getSuggestions();
		suggestions.set(list, mode.getRecommendedSuggestionIdx(), mode.containsGeneratedSuggestions());
		if (suggestions.scheduleDelayedAccept(mode.getAutoAcceptTimeout())) { if (after != null) after.run(); return; }
		String word = compose(InputModeKind.isRecomposing(mode) ? suggestions.getCurrent() : suggestions.getCurrent(language, mode.getSequenceLength()));
		updateCaseLater(around != null ? around[0] + word : word, list.isEmpty(), !list.isEmpty());
		showBar();
		if (after != null) after.run();
	}
	/** Shows the word in the text field while it is being typed. */
	private String compose(String word) {
		if (InputModeKind.isRecomposing(mode)) { word = mode.getWordStem() + word; appHacks.setComposingTextPartsWithHighlightedJoining(word, mode.getRecomposingSuffix()); }
		else if (mode instanceof ModeKana) appHacks.setComposingTextWithHighlightedStem(word + ((ModeKana) mode).rest(word), null, false);
		else appHacks.setComposingTextWithHighlightedStem(word, mode.getWordStem(), mode.isStemFilterFuzzy());
		return word;
	}
	/** The next key started a new word, like a comma after letters. */
	private String[] acceptPrevious() {
		String word = suggestions.getCurrent(language, InputModeKind.isABC(mode) ? 1 : mode.getSequenceLength() - 1);
		if (Characters.PLACEHOLDER.equals(word)) word = "";
		suggestions.commit(false, true);
		mode.onAcceptSuggestion(word, true);
		String[] around = fixSpaces(word, textField.getSurroundingStringForAutoAssistance(settings, mode), false, mode.getFirstKey());
		mode.determineNextWordTextCase(around[0], -1);
		return around;
	}
	private void onAcceptedLater(String word) { onAccepted(word, -1); showBar(); }
	private void onAccepted(String word, int fromKey) {
		if (mode instanceof ModeKana) {
			((ModeKana) mode).onPicked(word); resetRepeat(); waitingForSpaceTrim = false;
			if (mode.isTyping()) loadWords(null, null); else showMode();
			return;
		}
		mode.onAcceptSuggestion(word);
		if (Clipboard.contains(word)) Clipboard.copy(this, word);
		if (!word.isEmpty()) {
			String[] around = fixSpaces(word, textField.getSurroundingStringForAutoAssistance(settings, mode), true, fromKey);
			mode.determineNextWordTextCase(around[0], -1);
			updateCase(around[0], false, false);
			resetRepeat();
		}
		if (!Characters.getSpace(language).equals(word)) waitingForSpaceTrim = true;
	}
	/** Spaces before and after words and punctuation. Returns what is around the cursor afterwards. */
	private String[] fixSpaces(@Nullable String word, @NonNull String[] around, boolean byHand, int nextKey) {
		if (word == null || word.isEmpty() || !settings.isAutoAssistanceOn(mode)) return around;
		String before = around[0], after = around[1];
		if (mode.shouldDeletePrecedingSpace(before)) {
			textField.deletePrecedingSpace(word);
			if (before.endsWith(" " + word)) before = before.substring(0, before.length() - word.length() - 1) + word;
		}
		if (mode.shouldAddPrecedingSpace(before)) {
			textField.addPrecedingSpace(word);
			if (before.endsWith(word)) before = before.substring(0, before.length() - word.length()) + " " + word;
		}
		if (mode.shouldAddTrailingSpace(word, before, after, byHand, nextKey)) { textField.setText(" "); before += " "; }
		return new String[]{before, after};
	}
	/** Left right after a word takes back the space that was added by itself. */
	private boolean trimSpace(boolean check) {
		if (!waitingForSpaceTrim || !settings.getAutoTrimTrailingSpace() || !suggestions.isEmpty()) return false;
		String after = textField.getStringAfterCursor(1), before = after.isEmpty() || after.charAt(0) == '\n' ? textField.getStringBeforeCursor(2) : "";
		if (before.length() != 2 || Character.isWhitespace(before.charAt(0)) || before.charAt(1) != Characters.getSpace(language).charAt(0)) { waitingForSpaceTrim = false; return false; }
		if (!check) { textField.deleteChars(language, 1); waitingForSpaceTrim = false; }
		return true;
	}

	// ---------------------------------------------------------------- commands

	private boolean letters() { return InputModeKind.isPredictive(mode) || InputModeKind.isABC(mode); }
	private boolean plainLanguage() { return language != null && !language.isTranscribed(); }

	boolean can(Cmd c) {
		if (off()) return false;
		switch (c) {
			case SHIFT: return !InputModeKind.isNumeric(mode);
			case NEXT_MODE: return allowedModes.size() > 1;
			case NEXT_LANGUAGE: return languages.size() > 1 && !InputModeKind.isNumeric(mode);
			case PREVIOUS: case NEXT: case FILTER: case FILTER_CLEAR: return !suggestions.isEmpty();
			case ADD_WORD: return settings.getPredictiveMode() && letters() && plainLanguage();
			case EDIT_WORD: return letters() && plainLanguage();
			case PREDICTION: return letters() && plainLanguage() && page() == Bar.WORDS;
			case EMOJI: return !inputType.isLimited() && !InputModeKind.isNumeric(mode) && !InputModeKind.isRecomposing(mode);
			case EDIT_TEXT: case UNDO: case REDO: return !inputType.isLimited();
			default: return true;
		}
	}
	/** Accepts what is being typed as it is. */
	private void settle() { suggestions.cancelDelayedAccept(); mode.onAcceptSuggestion(suggestions.acceptIncomplete()); resetRepeat(); }

	boolean run(Cmd c) {
		boolean rtl = isRtl();
		switch (c) {
			case MENU: suggestions.cancelDelayedAccept(); if (page() == Bar.WORDS) { settle(); page(Bar.MENU); } else page(Bar.WORDS); return true;
			case EDIT_TEXT:
				if (page() == Bar.TEXT) { onOK(); return true; }
				settle(); mode.reset(); page(Bar.TEXT); return true;
			case SETTINGS:
				settle();
				startActivity(new Intent(this, Settings.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true;
			case KEYBOARDS: settle(); getSystemService(InputMethodManager.class).showInputMethodPicker(); return true;
			case HIDE: settle(); mode.reset(); requestHideSelf(0); return true;
			case BACKSPACE: if (!onBackspace(0)) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); return true;
			case UNDO: case REDO: suggestions.cancelDelayedAccept(); suggestions.acceptCurrent(); return textField.sendDownUpKeyEvents(KeyEvent.KEYCODE_Z, c == Cmd.REDO, true);
			case SHIFT: return shift();
			case NEXT: scroll(false); return true;
			case PREVIOUS: scroll(true); return true;
			case FILTER: return filter(false);
			case FILTER_CLEAR: return clearFilter();
			case SPACE_KOREAN: return space(false);
			case NEXT_MODE:
				suggestions.scheduleDelayedAccept(mode.getAutoAcceptTimeout());
				setMode(allowedModes.get((allowedModes.indexOf(mode.getId()) + 1) % allowedModes.size()));
				showBar(); return true;
			case PREDICTION: setMode(InputModeKind.isPredictive(mode) ? InputMode.MODE_ABC : InputMode.MODE_PREDICTIVE); return true;
			case NEXT_LANGUAGE:
				suggestions.cancelDelayedAccept();
				if (settings.getQuickSwitchLanguage() || languages.size() > 9 || bar == null || page() == Bar.LANGUAGES) { page(Bar.WORDS); setLanguage(languages.get((languages.indexOf(language == null ? 0 : language.getId()) + 1) % languages.size())); }
				else { showBar(); page(Bar.LANGUAGES); }
				return true;
			case EMOJI: settle(); mode.reset(); showBar(); page(Bar.EMOJIS); return true;
			case ADD_WORD: addWord(); return true;
			case EDIT_WORD: editWord(); return true;

			case SELECT_LEFT: selection.selectNextChar(!rtl); return true;
			case SELECT_RIGHT: selection.selectNextChar(rtl); return true;
			case SELECT_WORD_LEFT: selection.selectNextWord(!rtl); return true;
			case SELECT_WORD_RIGHT: selection.selectNextWord(rtl); return true;
			case SELECT_NONE: selection.clear(); return true;
			case SELECT_ALL: selection.selectAll(); return true;
			case CUT: case COPY: {
				CharSequence s = selection.getSelectedText();
				if (s.length() == 0) return false;
				Clipboard.copy(this, s);
				if (c == Cmd.CUT) textField.setText("");
				return true;
			}
			case PASTE: {
				if (!suggestions.isEmpty()) { suggestions.clear(); return true; }
				LinkedList<CharSequence> clips = Clipboard.getAll(this);
				if (clips.isEmpty()) { toast(R.string.commands_clipboard_is_empty); return true; }
				mode.reset();
				suggestions.setClipboard(clips);
				appHacks.setComposingTextWithHighlightedStem(suggestions.getCurrent(), null, false);
				return true;
			}
			default: return false;
		}
	}

	private void scroll(boolean back) {
		suggestions.cancelDelayedAccept();
		suggestions.scroll(back ? -1 : 1);
		String word = suggestions.getCurrent();
		if (page() == Bar.TEXT) { appHacks.setComposingTextWithHighlightedStem(word, null, false); return; }
		mode.setWordStem(word, true);
		compose(word);
		if (InputModeKind.isInstanceOfCheonjiin(mode)) ((ModeCheonjiin) mode).setSurroundingText(textField.getSurroundingStringForAutoAssistance(settings, mode));
		showMode();
	}
	private boolean filter(boolean repeat) {
		if (!mode.supportsFiltering()) { toast(R.string.function_filter_suggestions_not_available); return true; }
		suggestions.cancelDelayedAccept();
		String s = repeat ? suggestions.get(1) : "";
		if (s.isEmpty()) s = suggestions.getCurrent(language, mode.getSequenceLength());
		if (s.isEmpty()) mode.reset();
		else if (mode.setWordStem(s, repeat)) mode.setOnSuggestionsUpdated(() -> onWords(null)).loadSuggestions(s);
		return true;
	}
	private boolean clearFilter() {
		suggestions.cancelDelayedAccept();
		int stem = mode.getWordStem().length();
		boolean on = mode.isStemFilterFuzzy() || stem > 0 && mode.getSequenceLength() != stem;
		if (mode.clearWordStem() && on) mode.setOnSuggestionsUpdated(() -> onWords(null)).loadSuggestions(suggestions.getCurrent(language, mode.getSequenceLength()));
		else settle();
		return true;
	}

	private boolean shift() {
		suggestions.scheduleDelayedAccept(mode.getAutoAcceptTimeout());
		String word = !suggestions.isEmpty() && mode.isTyping() ? suggestions.getCurrent() : "";
		if (!mode.nextTextCase(word, shownCase)) return false;
		mode.skipNextTextCaseDetection();
		if (!InputModeKind.isRecomposing(mode)) settings.saveTextCase(mode.getTextCase());
		if (!word.isEmpty() && (word.length() > 1 || Character.isAlphabetic(word.charAt(0)))) {
			int i = suggestions.getCurrentIndex() - (suggestions.containsStem() ? 1 : 0);
			suggestions.set(mode.getSuggestions(), i, mode.containsGeneratedSuggestions());
			if (InputModeKind.isRecomposing(mode)) compose(suggestions.getCurrent()); else appHacks.setComposingText(suggestions.getCurrent());
		}
		showMode();
		return true;
	}
	private void setMode(int id) {
		if (id == mode.getId() || id != InputMode.MODE_RECOMPOSING && !allowedModes.contains(id)) return;
		settle();
		mode = InputMode.getInstance(settings, language, inputType, textField, id);
		InputModeValidator.validateTextCase(mode, settings.getTextCase());
		if (LanguageKind.isJapanese(language) && (id == InputMode.MODE_KANA || id == InputMode.MODE_PREDICTIVE)) { settings.saveRomaji(id == InputMode.MODE_PREDICTIVE); settings.saveInputMode(InputMode.MODE_PREDICTIVE); }
		else if (id != InputMode.MODE_RECOMPOSING) settings.saveInputMode(mode.getId());
		showMode();
		loadWordList();
	}
	private void setLanguage(int id) {
		if (!languages.contains(id)) return;
		language = LanguageCollection.getLanguage(id);
		settings.saveInputLanguage(id);
		mode = InputMode.getInstance(settings, language, inputType, textField, findModeId()).copy(mode);
		if (mode.isTyping()) loadWords(null, this::showMode); else showMode();
		loadWordList();
		showBar();
	}

	private void addWord() {
		if (DictionaryLoader.isRunning()) { toast(R.string.dictionary_loading_please_wait); return; }
		settle();
		String word = textField.getSurroundingWord(language);
		if (word.isEmpty()) { toast(R.string.add_word_no_selection); return; }
		DataStore.put(r -> SupremeExecutor.executeOnMainThread(() -> toast(r.toHumanFriendlyString(this))), language, word, settings.getPredictTopWords());
	}
	private void editWord() {
		if (DictionaryLoader.isRunning()) { toast(R.string.dictionary_loading_please_wait); return; }
		int old = mode.getId();
		if (old == InputMode.MODE_RECOMPOSING) return;
		String word = suggestions.getCurrent(language, mode.getSequenceLength());
		if (word.isEmpty()) word = textField.recomposeSurroundingWord(language); else suggestions.set(null);
		if (word.isEmpty()) { toast(R.string.edit_word_no_selection); return; }
		setMode(InputMode.MODE_RECOMPOSING);
		if (mode.setWordStem(word, false)) {
			((ModeRecomposing) mode).setOnFinishListener(() -> setMode(old));
			loadWords("", null);
		} else {
			textField.finishComposingText();
			setMode(old);
			toast(getString(R.string.edit_word_invalid_characters, word, language == null ? "" : language.getName()));
		}
	}
}
