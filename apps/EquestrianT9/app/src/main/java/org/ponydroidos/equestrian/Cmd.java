// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian;

import android.view.KeyEvent;

/** What a key or a number in the menus can do. The ids are Traditional T9's; a negative key means holding it. */
public enum Cmd {
	SHIFT("key_shift", R.string.virtual_key_shift, KeyEvent.KEYCODE_STAR),
	NEXT_MODE("key_next_input_mode", R.string.function_next_mode, KeyEvent.KEYCODE_POUND),
	MENU("key_command_palette", R.string.function_show_command_palette, -KeyEvent.KEYCODE_STAR),
	NEXT_LANGUAGE("key_next_language", R.string.function_next_language, -KeyEvent.KEYCODE_POUND, R.string.menu_language),
	PREVIOUS("key_previous_suggestion", R.string.function_previous_suggestion, KeyEvent.KEYCODE_DPAD_LEFT),
	NEXT("key_next_suggestion", R.string.function_next_suggestion, KeyEvent.KEYCODE_DPAD_RIGHT),
	FILTER("key_filter_suggestions", R.string.function_filter_suggestions, KeyEvent.KEYCODE_DPAD_UP),
	FILTER_CLEAR("key_filter_clear", R.string.function_filter_clear, KeyEvent.KEYCODE_DPAD_DOWN),
	BACKSPACE("key_backspace", R.string.function_backspace, 0),
	ADD_WORD("key_add_word", R.string.function_add_word, 0, R.string.menu_add_word),
	EDIT_WORD("key_edit_word", R.string.function_edit_word, 0, R.string.menu_edit_word),
	EMOJI("key_show_emojis", R.string.function_show_emojis, 0, R.string.menu_emoji),
	EDIT_TEXT("key_edit_text", R.string.function_edit_text, 0, R.string.menu_edit_text),
	UNDO("key_undo", R.string.function_undo, 0),
	REDO("key_redo", R.string.function_redo, 0),
	PREDICTION("key_toggle_predictive_mode", R.string.function_toggle_predictive_mode, 0),
	KEYBOARDS("key_select_keyboard", R.string.function_select_keyboard, 0, R.string.menu_keyboards),
	HIDE("key_hide_keyboard", R.string.function_hide_keyboard, 0),
	SETTINGS("key_show_settings", R.string.function_show_settings, 0, R.string.menu_settings),
	SPACE_KOREAN("key_space_korean", R.string.virtual_key_space_korean, KeyEvent.KEYCODE_SPACE),

	SELECT_LEFT(R.string.txt_letter_left), SELECT_NONE(R.string.txt_none), SELECT_RIGHT(R.string.txt_letter_right),
	SELECT_WORD_LEFT(R.string.txt_word_left), SELECT_ALL(R.string.txt_all), SELECT_WORD_RIGHT(R.string.txt_word_right),
	CUT(android.R.string.cut), COPY(android.R.string.copy), PASTE(android.R.string.paste);

	/** Those that can sit on a key of their own. */
	public static final Cmd[] KEYS = java.util.Arrays.copyOf(values(), SPACE_KOREAN.ordinal() + 1);
	/** The two menus over the text field, on the number keys 1 to 9. */
	public static final Cmd[] MENU_KEYS = {ADD_WORD, EDIT_WORD, EMOJI, UNDO, EDIT_TEXT, REDO, NEXT_LANGUAGE, KEYBOARDS, SETTINGS};
	public static final Cmd[] TEXT_KEYS = {SELECT_LEFT, SELECT_NONE, SELECT_RIGHT, SELECT_WORD_LEFT, SELECT_ALL, SELECT_WORD_RIGHT, CUT, COPY, PASTE};

	public final String id;
	/** The full name for the settings, the short one for the menus, and the key it starts out with. */
	public final int name, label, key;
	/** Something the keyboard can do: its name, its key at first, and its short name. */
	Cmd(String id, int name, int key, int label) { this.id = id; this.name = name; this.key = key; this.label = label; }
	/** The same, where both names are equal. */
	Cmd(String id, int name, int key) { this(id, name, key, name); }
	/** Something without a key. */
	Cmd(int name) { this("", name, 0); }
}
