package org.ponydroidos.equestrian.db.exceptions;

public class DictionaryImportAbortedException extends Exception{
	public DictionaryImportAbortedException() {
		super("Dictionary import stopped by request");
	}
}
