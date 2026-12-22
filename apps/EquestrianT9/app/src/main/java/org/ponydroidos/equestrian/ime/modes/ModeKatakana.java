package org.ponydroidos.equestrian.ime.modes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.ponydroidos.equestrian.hacks.InputType;
import org.ponydroidos.equestrian.ime.helpers.TextField;
import org.ponydroidos.equestrian.ime.modes.predictions.KanaPredictions;
import org.ponydroidos.equestrian.languages.Language;
import org.ponydroidos.equestrian.settings.SettingsStore;

public class ModeKatakana extends ModeHiragana {
	protected ModeKatakana(@NonNull SettingsStore settings, @NonNull Language lang, @Nullable InputType inputType, @Nullable TextField textField) {
		super(settings, lang, inputType, textField);
		NAME = "カタカナ";
	}

	@Override
	protected void initPredictions() {
		predictions = new KanaPredictions(settings, true);
		predictions.setWordsChangedHandler(this::onPredictions);
	}

	@Override
	public int getId() {
		return MODE_KATAKANA;
	}
}
