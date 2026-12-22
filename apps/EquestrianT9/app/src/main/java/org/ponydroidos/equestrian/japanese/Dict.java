// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.japanese;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** The dictionary made by japanese/pack.py. It stays on the storage and is read in place. Not safe for two threads at once. */
final class Dict {
	static final int STEP = 64;
	private static final int BLOCK = 16, LETTERS = 0x58;
	private final ByteBuffer b;
	private final int blocks, keys, columns, pairsAt, blocksAt, topAt, topsAt, connAt, keysAt;
	/** Kinds of words. Class 0 of a side is the edge of a sentence. */
	final int pairs, edgeLeft, edgeRight, unknown;

	/** Reads the dictionary straight from its file, so it takes almost no memory. */
	Dict(ByteBuffer in) {
		b = in.slice().order(ByteOrder.LITTLE_ENDIAN);
		if (b.capacity() < 64 || b.getInt(0) != 0x31304A50) throw new IllegalArgumentException("not a dictionary");
		pairs = b.getInt(4); blocks = b.getInt(8); keys = b.getInt(12); columns = b.getInt(16);
		edgeLeft = b.getInt(24); edgeRight = b.getInt(28); unknown = b.getInt(32);
		pairsAt = b.getInt(36); blocksAt = b.getInt(40); topAt = b.getInt(44); topsAt = b.getInt(48); connAt = b.getInt(52); keysAt = b.getInt(56);
	}
	/** The class a word has towards what comes before it. */
	int left(int pair) { return b.getShort(pairsAt + pair * 6) & 0xFFFF; }
	/** The class a word has towards what comes after it. */
	int right(int pair) { return b.getShort(pairsAt + pair * 6 + 2) & 0xFFFF; }
	/** A word that can begin a clause. */
	boolean starts(int pair) { return (b.get(pairsAt + pair * 6 + 4) & 1) != 0; }
	/** Whether it is something that goes before a word. */
	boolean isPrefix(int pair) { return (b.get(pairsAt + pair * 6 + 4) & 2) != 0; }
	/** The cost of a word of class left after one of class right. */
	int cost(int right, int left) { return (b.get(connAt + right * columns + left) & 0xFF) * STEP; }

	/** 0 for what is no kana. */
	static byte code(char c) { return c >= 0x3041 && c <= 0x3096 ? (byte) (c - 0x3040) : c == 'ー' ? (byte) 0x57 : (byte) 0; }
	/** Kana as the numbers used in the file. */
	static byte[] codes(CharSequence s) { byte[] r = new byte[s.length()]; for (int i = 0; i < r.length; i++) r[i] = code(s.charAt(i)); return r; }
	/** One such number as kana. */
	static char letter(byte c) { return c == 0x57 ? 'ー' : (char) (c + 0x3040); }
	/** Several of them as kana. */
	static String kana(byte[] c, int from, int to) { char[] r = new char[to - from]; for (int i = from; i < to; i++) r[i - from] = letter(c[i]); return new String(r); }
	/** Hiragana as katakana. */
	static String katakana(CharSequence s) { char[] r = new char[s.length()]; for (int i = 0; i < r.length; i++) { char c = s.charAt(i); r[i] = c >= 0x3041 && c <= 0x3096 ? (char) (c + 0x60) : c; } return new String(r); }

	// ---- going through the readings, which are sorted
	final byte[] key = new byte[64];
	int keyLength;
	private int at, index, words, end;

	/** Goes to the first reading that is not before this one. */
	boolean seek(byte[] t, int from, int length) {
		int lo = 0, hi = blocks - 1;
		while (lo < hi) {       // the last block that begins at or before it
			int mid = (lo + hi + 1) >>> 1, p = keysAt + b.getInt(blocksAt + mid * 4), n = b.get(p + 1), c = 0;
			for (int i = 0; c == 0 && i < length && i < n; i++) c = b.get(p + 2 + i) - t[from + i];
			if (c == 0) c = n - length;
			if (c <= 0) lo = mid; else hi = mid - 1;
		}
		index = lo * BLOCK - 1; at = keysAt + b.getInt(blocksAt + lo * 4); keyLength = 0;
		while (next()) {
			int c = 0;
			for (int i = 0; c == 0 && i < length && i < keyLength; i++) c = key[i] - t[from + i];
			if (c == 0) c = keyLength - length;
			if (c >= 0) return true;
		}
		return false;
	}
	/** Goes to the next reading. Only what differs from the one before is stored. */
	boolean next() {
		if (++index >= keys) return false;
		int same = b.get(at++), more = b.get(at++);
		for (int i = 0; i < more; i++) key[same + i] = b.get(at++);
		keyLength = same + more;
		int n = varint(); words = at; end = at += n;
		return true;
	}
	/** Whether the reading begins like this. */
	boolean startsWith(byte[] t, int from, int length) {
		if (keyLength < length) return false;
		for (int i = 0; i < length; i++) if (key[i] != t[from + i]) return false;
		return true;
	}
	/** A number that takes as few bytes as possible. */
	private int varint() { int r = 0, s = 0, x; do { x = b.get(at++); r |= (x & 127) << s; s += 7; } while (x < 0); return r; }

	// ---- the words of the reading it stands on, the most common first
	/** The word just read, and the place to get its writing from. */
	int pair, cost, word;
	/** Back to the first word of this reading. */
	void rewind() { at = words; }
	/** Goes to the next word of this reading. */
	boolean nextWord() {
		if (at >= end) return false;
		word = at;
		int h = b.get(at++) & 0xFF; pair = varint(); cost = (b.get(at++) & 0xFF) * STEP;
		at += (h >> 2) * 2 + ((h & 3) == 2 ? 1 : 0);
		return true;
	}
	/** To be called after the last word, before next(). */
	void leave() { at = end; }
	/** How the word at this place is written. */
	String text(int word, String reading) {
		int back = at; at = word;
		int h = b.get(at++) & 0xFF, n = h >> 2; varint(); at++;
		String r;
		if ((h & 3) == 0) r = reading;
		else if ((h & 3) == 1) r = katakana(reading);
		else {
			int tail = (h & 3) == 2 ? b.get(at++) : 0;
			byte[] c = new byte[n * 2]; for (int i = 0; i < c.length; i++) c[i] = b.get(at + i);
			r = new String(c, StandardCharsets.UTF_16LE) + reading.substring(reading.length() - tail);
		}
		at = back;
		return r;
	}

	/** Gets each guessed word. */
	interface Guess { void word(String reading, String text, int pair, int cost); }
	/** The most likely words after only one or two letters. False if there are so few that looking through them all is quick. */
	boolean guesses(byte[] t, int length, Guess g) {
		if (length < 1 || length > 2) return false;
		int p = b.getInt(topAt + (t[0] * LETTERS + (length > 1 ? t[1] : 0)) * 4);
		if (p == 0) return false;
		int back = at; at = topsAt + p - 1;
		for (int n = b.get(at++) & 0xFF; n > 0; n--) {
			int l = b.get(at++); byte[] k = new byte[l]; for (int i = 0; i < l; i++) k[i] = b.get(at++);
			int size = varint(), w = at, after = at + size; String reading = kana(k, 0, l);
			at++; int pr = varint(), c = (b.get(at) & 0xFF) * STEP;
			g.word(reading, text(w, reading), pr, c);
			at = after;
		}
		at = back;
		return true;
	}
}
