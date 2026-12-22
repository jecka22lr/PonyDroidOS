package org.ponydroidos.equestrian.db.entities;

import androidx.annotation.NonNull;

public class WordPosition {
	public String sequence;
	public int start;
	public int end;

	public static WordPosition create(@NonNull String sequence, int start, int end) {
		WordPosition position = new WordPosition();
		position.sequence = sequence;
		position.start = start;
		position.end = end;

		return position;
	}
}
