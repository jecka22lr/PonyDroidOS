// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.japanese;

/** The letters on the number keys, in the order Japanese phones have them, and what the star key does to the last one. */
public final class Kana {
	private static final String[] KEYS = {"わをんゎー、。？！・\u3000", "あいうえおぁぃぅぇぉ", "かきくけこ", "さしすせそ", "たちつてとっ", "なにぬねの", "はひふへほ", "まみむめも", "やゆよゃゅょ", "らりるれろ"};
	/** Letters the star key goes round between. */
	private static final String[] ROUND = {"かが", "きぎ", "くぐ", "けげ", "こご", "さざ", "しじ", "すず", "せぜ", "そぞ", "ただ", "ちぢ", "つっづ", "てで", "とど", "はばぱ", "ひびぴ", "ふぶぷ", "へべぺ", "ほぼぽ",
		"あぁ", "いぃ", "うぅゔ", "えぇ", "おぉ", "やゃ", "ゆゅ", "よょ", "わゎ", "、。", "？！"};
	/** Only functions, nothing to make. */
	private Kana() { }
	/** The first letter on a key. */
	public static char first(int key) { return KEYS[key].charAt(0); }
	/** The next letter on the same key, or 0 if this one isn't on it. */
	public static char turn(char c, int key, int by) { int i = KEYS[key].indexOf(plain(c, key)), n = KEYS[key].length(); return i < 0 ? 0 : KEYS[key].charAt((i + by + n) % n); }
	/** が turns on like か. */
	private static char plain(char c, int key) { if (KEYS[key].indexOf(c) >= 0) return c; for (String r : ROUND) if (r.indexOf(c) >= 0) return r.charAt(0); return c; }
	/** The key a letter is on, or -1. */
	public static int key(char c) { for (int i = 0; i < 10; i++) if (KEYS[i].indexOf(plain(c, i)) >= 0) return i; return -1; }
	/** The star key makes a letter small or puts the marks on it. */
	public static char star(char c) { for (String r : ROUND) { int i = r.indexOf(c); if (i >= 0) return r.charAt((i + 1) % r.length()); } return c; }
}
