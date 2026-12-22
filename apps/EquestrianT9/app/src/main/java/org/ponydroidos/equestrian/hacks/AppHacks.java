package org.ponydroidos.equestrian.hacks;

import android.inputmethodservice.InputMethodService;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.ime.helpers.Key;
import org.ponydroidos.equestrian.Suggestions;
import org.ponydroidos.equestrian.ime.helpers.TextField;
import org.ponydroidos.equestrian.ime.helpers.TextSelection;
import org.ponydroidos.equestrian.ime.modes.InputMode;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.util.HighlightedText;
import org.ponydroidos.equestrian.util.Text;
import org.ponydroidos.equestrian.util.Timer;

public class AppHacks {


	private final static String COMPOSING_TEXT_TO_RESTART_TIMER = "COMPOSING_RESTART_TIMER";
	private long composingTextToRestartTime = Integer.MAX_VALUE;

	@Nullable private InputType inputType;
	@Nullable private TextField textField;
	@Nullable private TextSelection textSelection;


	public void setDependencies(@Nullable InputType inputType, @Nullable TextField textField, @Nullable TextSelection textSelection) {
		this.inputType = inputType;
		this.textField = textField;
		this.textSelection = textSelection;
	}


	public void onBeforeStart(@NonNull InputMethodService ims, @NonNull SettingsStore settings, @Nullable Language language, @Nullable EditorInfo field, @NonNull InputMode inputMode, @NonNull Suggestions suggestionOps, boolean restarting) {
		acceptComposingTextOnCursorReset(inputMode, suggestionOps, new TextField(ims, settings, field));
		mitigateRestartOnKeypressComposingTextCorruption(ims, settings, language, field, restarting);
	}


	public void setComposingText(@NonNull String word) {
		if (inputType == null || textField == null) {
			return;
		}

		if (inputType.isWhatsApp() && Text.isGraphic(word)) {
			textField.replaceComposingText(word);
		} else {
			textField.setComposingText(word);
		}
	}


	public void setComposingTextWithHighlightedStem(@NonNull String word, @Nullable String stem, boolean isStemFilterFuzzy) {
		final HighlightedText highText =
			new HighlightedText(word, true, false)
			.setRegion(0, stem != null ? stem.length() : 0, true, isStemFilterFuzzy, false);

		setComposingText(highText);
	}


	public void setComposingTextPartsWithHighlightedJoining(@NonNull String word, @NonNull String suffix) {
		final HighlightedText highText = new HighlightedText(word + suffix, false, false)
			.setRegion(word.length() - 1, word.length(), true, false, true);

		setComposingText(highText);
	}


	private void setComposingText(@NonNull HighlightedText word) {
		if (inputType == null || textField == null) {
			return;
		}

		// manually delete and set the composing text for WhatsApp, because it fails to do so with
		// graphic characters
		if (inputType.isWhatsApp() && Text.isGraphic(word.toString())) {
			textField.replaceComposingText(word.toString());
			return;
		}

		// disable composing text for stupid search fields in eBay or Deezer, which restart the connection
		// on every key press, causing duplication of the composing text.
		if (isComposingCausingRestarts()) {
			textField.disableComposing();
		}
		Timer.start(COMPOSING_TEXT_TO_RESTART_TIMER);

		// set the composing text in the app
		textField.setComposingText(word.highlight());
	}


	public boolean onBackspace(@NonNull SettingsStore settings, @NonNull InputMode inputMode) {
		if (inputType == null || textField == null || textSelection == null) {
			return false;
		}
		if (inputType.isTermux()) {
			return false;
		}

		// When Backspace function is assigned to a different key (not hardware Backspace), we must
		// allow the key to function normally if there is nothing to delete (e.g. "Back" navigates back).
		return
			settings.getKeyBackspace() != 0
			&& !Key.isHardwareBackspace(settings.getKeyBackspace())
			&& inputMode.noSuggestions()
			&& textSelection.isEmpty()
			&& textField.getTextBeforeCursor(null, 1).isEmpty();
	}


	public boolean onAction(int action) {
		if (inputType == null || textField == null) {
			return false;
		}


		if (action == TextField.IME_ACTION_NEWLINE) {
			textField.setText("\n");
			return true;
		}

		return false;
	}


	public boolean onEnter() {
		if (inputType == null || textField == null) {
			return false;
		}

		if (inputType.isTermux() || inputType.isMultilineTextInNonSystemApp()) {
			// Termux supports only ENTER, so we convert DPAD_CENTER for it.
			// Any extra installed apps are likely not designed for hardware keypads, so again,
			// we don't want to send DPAD_CENTER to them.
			return textField.sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
		}

		// The rest of the cases are probably system apps or numeric fields, which should
		// now how to handle the incoming OK key code, be it ENTER or DPAD_CENTER.
		// As per the docs, we must return "false", to indicate that we have not "seen" the key press.
		return false;
	}


	private boolean isComposingCausingRestarts() {
		return composingTextToRestartTime <= SettingsStore.COMPOSING_TEXT_RESTART_THRESHOLD;
	}


	public boolean isRestartForbidden() {
		return inputType == null || !inputType.isFirefoxUrl();
	}


	public boolean acceptComposingTextOnCursorReset(@NonNull InputMode inputMode, @NonNull Suggestions suggestionOps, @Nullable TextField textField) {
		if (!isComposingCausingRestarts() && textField != null && textField.isEmpty() && !(inputMode.getSuggestions().isEmpty() && suggestionOps.isEmpty())) {
			inputMode.onAcceptSuggestion(suggestionOps.acceptIncomplete());
			inputMode.reset();
			return true;
		}

		return false;
	}


	public int getEditorAction(@NonNull SettingsStore settings) {
		int action = textField != null ? textField.getAction() : EditorInfo.IME_ACTION_UNSPECIFIED;
		final boolean isChatField = action != EditorInfo.IME_ACTION_GO && action != EditorInfo.IME_ACTION_SEARCH
			&& action != EditorInfo.IME_ACTION_PREVIOUS && action != EditorInfo.IME_ACTION_NEXT
			&& inputType != null && inputType.isChatField();
		final boolean isSlackChatField = isChatField && inputType.isSlack();

		// Slack ignores `IME_ACTION_SEND`, and its default action is to send the message. To achieve
		// the same effect as in other apps we invert the logic.
		if (isSlackChatField) {
			return settings.getSendWithEnterInChatApps() ? action : TextField.IME_ACTION_NEWLINE;
		}

		if (isChatField && settings.getSendWithEnterInChatApps()) {
			return EditorInfo.IME_ACTION_SEND;
		}

		return action;
	}


	public boolean shouldRefreshComposingTextBeforeCommit(@NonNull String currentSuggestion) {
		return inputType != null && inputType.isWhatsApp() && Text.isGraphic(currentSuggestion);
	}


	private void mitigateRestartOnKeypressComposingTextCorruption(@NonNull InputMethodService ims, @NonNull SettingsStore settings, @Nullable Language language, EditorInfo field, boolean restarting) {
		if (!settings.getAutoDisableComposing()) {
			return;
		}

		if (!restarting) {
			composingTextToRestartTime = Integer.MAX_VALUE;
			return;
		}

		final long time = Timer.stop(COMPOSING_TEXT_TO_RESTART_TIMER);
		if (time > 0 && !isComposingCausingRestarts() && time <= SettingsStore.COMPOSING_TEXT_RESTART_THRESHOLD) {
			composingTextToRestartTime = time;

			// delete the corrupted character that went out of control
			// the surrounding if ensures we do it once
			TextField corruptedField = textField == null ? new TextField(ims, settings, field) : textField;
			corruptedField.deleteChars(language, 1);
		}
	}


}
