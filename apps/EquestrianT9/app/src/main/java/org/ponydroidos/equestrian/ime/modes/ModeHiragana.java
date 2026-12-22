package org.ponydroidos.equestrian.ime.modes;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.hacks.InputType;
import org.ponydroidos.equestrian.ime.helpers.TextField;
import org.ponydroidos.equestrian.ime.modes.predictions.KanaPredictions;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.settings.SettingsStore;

public class ModeHiragana extends ModeKanji {
	protected ModeHiragana(@NonNull SettingsStore settings, @NonNull Language lang, @Nullable InputType inputType, @Nullable TextField textField) {
		super(settings, lang, inputType, textField);
		NAME = "ひらがな";
	}

	@Override
	protected void initPredictions() {
		predictions = new KanaPredictions(settings, false);
		predictions.setWordsChangedHandler(this::onPredictions);
	}

	@Override
	public int getId() {
		return MODE_HIRAGANA;
	}


	@NonNull
	@Override
	public String toAccessibilityString(@NonNull Context c) {
		return NAME;
	}
}
