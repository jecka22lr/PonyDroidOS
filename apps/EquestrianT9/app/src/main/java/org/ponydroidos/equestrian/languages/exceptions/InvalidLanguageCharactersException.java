package org.ponydroidos.equestrian.languages.exceptions;

import org.ponydroidos.equestrian.languages.Language;

public class InvalidLanguageCharactersException extends Exception {

	public InvalidLanguageCharactersException(Language language, String extraMessage) {
		super("Some characters are not supported in language: " + language.getName() + ". " + extraMessage);
	}

}

