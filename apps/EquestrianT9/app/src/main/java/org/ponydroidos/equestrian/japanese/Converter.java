// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian.japanese;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Turns kana into kanji: the cheapest chain of words, counting how common each is and how well neighbours go together. */
public final class Converter {
	/** What can be picked. It stands for the first so many letters of what was typed; the rest stays for the next pick. */
	public static final class Pick {
		public final String text, reading; public final int used; final int cost;
		/** One suggestion: the text, the kana it stands for, how much of what was typed it uses, and how unlikely it is. */
		Pick(String text, String reading, int used, int cost) { this.text = text; this.reading = reading; this.used = used; this.cost = cost; }
		@Override public String toString() { return text; }
	}
	/** One word in the net. */
	private static final class Node {
		int start, end, pair, left, right, own, before, after; int word = -1; boolean plain;
		Node prev, next, sibling;       // sibling: the next one with the same start
	}
	private static final int ODD = 9000, FAR = Integer.MAX_VALUE / 4, WORST = 9000, SCAN = 2500;

	private final Dict d;
	private final int[] seenPair, stamp;
	private final Node[] bestBySide;
	private int now;
	/** Turns kana into Japanese text with the words of the dictionary. */
	public Converter(java.nio.ByteBuffer dictionary) {
		d = new Dict(dictionary);
		seenPair = new int[d.pairs]; stamp = new int[1 << 16]; bestBySide = new Node[1 << 16];
	}

	private byte[] t; private String s;
	private Node[] from;

	/** Lays out every word that fits and finds the cheapest way to each and from each to the end. */
	private boolean lay(String text, int left, int right) {
		s = text; t = Dict.codes(text); int n = t.length; from = new Node[n + 1];
		@SuppressWarnings("unchecked") ArrayList<Node>[] to = new ArrayList[n + 1];
		for (int i = 0; i < n; i++) {
			if (i > 0 && to[i] == null) continue;       // no word ends here
			if (t[i] == 0) put(odd(i, 0), i);           // a comma, a digit: stays what it is
			else {
				for (int len = 1; i + len <= n && t[i + len - 1] != 0; len++) {
					if (!d.seek(t, i, len) || !d.startsWith(t, i, len)) break;
					if (d.keyLength != len) { len += run(i, len) - 1; continue; }
					now++;
					for (d.rewind(); d.nextWord(); ) {
						if (seenPair[d.pair] == now) continue;      // a rarer one of the same kind can't win
						seenPair[d.pair] = now; Node w = node(i, i + len, d.pair, d.cost); w.word = d.word; put(w, i);
					}
					d.leave();
				}
				put(odd(i, ODD), i);
			}
			// the cheapest way here from the left, by the class of the word before
			now++; int sides = 0; int[] side = new int[to[i] == null ? 1 : to[i].size()];
			if (i > 0) for (Node p : to[i]) if (stamp[p.right] != now) { stamp[p.right] = now; bestBySide[p.right] = p; side[sides++] = p.right; } else if (p.before < bestBySide[p.right].before) bestBySide[p.right] = p;
			for (Node w = from[i]; w != null; w = w.sibling) {
				if (i == 0) w.before = d.cost(left, w.left) + w.own;
				else for (int q = 0; q < sides; q++) { Node p = bestBySide[side[q]]; int c = p.before + d.cost(p.right, w.left) + w.own; if (c < w.before) { w.before = c; w.prev = p; } }
				if (to[w.end] == null) to[w.end] = new ArrayList<>(); to[w.end].add(w);
			}
		}
		if (n == 0 || to[n] == null) return false;
		for (int i = n; i > 0; i--) {
			if (to[i] == null) continue;
			now++; int sides = 0; int count = 0; for (Node w = from[i]; w != null; w = w.sibling) count++; int[] side = new int[count];
			for (Node w = from[i]; w != null; w = w.sibling) if (stamp[w.left] != now) { stamp[w.left] = now; bestBySide[w.left] = w; side[sides++] = w.left; } else if (w.after < bestBySide[w.left].after) bestBySide[w.left] = w;
			for (Node p : to[i]) {
				if (i == n) { p.after = p.own + d.cost(p.right, right); continue; }
				for (int q = 0; q < sides; q++) { Node w = bestBySide[side[q]]; int c = w.after + d.cost(p.right, w.left) + p.own; if (c < p.after) { p.after = c; p.next = w; } }
			}
		}
		Arrays.fill(bestBySide, 0, Math.min(bestBySide.length, 4096), null);
		return true;
	}
	/** How many more letters until a word can end: readings jump over lengths nobody uses. */
	private int run(int i, int len) { int same = len; while (same < d.keyLength && i + same < t.length && d.key[same] == t[i + same]) same++; return Math.max(1, same == d.keyLength ? same - len : 1); }
	/** A word at this place. */
	private Node node(int start, int end, int pair, int own) { Node w = new Node(); w.start = start; w.end = end; w.pair = pair; w.left = d.left(pair); w.right = d.right(pair); w.own = own; w.before = w.after = FAR; return w; }
	/** A single letter the dictionary has no word for. */
	private Node odd(int i, int cost) { Node w = node(i, i + 1, d.unknown, cost); w.plain = cost == 0; if (w.plain) { w.left = d.edgeLeft; w.right = d.edgeRight; } return w; }
	/** Adds a word that begins here. */
	private void put(Node w, int i) { w.sibling = from[i]; from[i] = w; }
	/** The text of a word. */
	private String text(Node w) { return w.word < 0 ? s.substring(w.start, w.end) : d.text(w.word, s.substring(w.start, w.end)); }
	/** The text from here to the end. */
	private String rest(Node w) { StringBuilder b = new StringBuilder(); for (Node x = w.next; x != null; x = x.next) b.append(text(x)); return b.toString(); }
	/** The likeliest word to begin with. */
	private Node best(int left) { Node r = null; int c = FAR; for (Node w = from[0]; w != null; w = w.sibling) { int x = d.cost(left, w.left) + w.after; if (w.after < FAR && x < c) { c = x; r = w; } } return r; }
	/** How unlikely it is to begin with this word. */
	private int starts(int left, Node w) { return d.cost(left, w.left) + w.after; }
	/** Where the clause that begins with this word ends. */
	private Node clauseEnd(Node w) {
		boolean stuck = d.isPrefix(w.pair) && w.word >= 0;
		while (w.next != null && !w.plain && !w.next.plain && (stuck || w.next.word < 0 || !d.starts(w.next.pair))) { stuck = d.isPrefix(w.next.pair) && w.next.word >= 0; w = w.next; }
		return w;
	}

	/** Every way to write all of it that differs in its first word. */
	private void all(String text, int left, int right, List<Pick> out) {
		if (!lay(text, left, right)) return;
		Node b = best(left); if (b == null) return;
		int limit = starts(left, b) + WORST, n = t.length; ArrayList<Pick> l = new ArrayList<>();
		for (Node w = from[0]; w != null; w = w.sibling) {
			if (w.after >= FAR || starts(left, w) > limit) continue;
			String tail = rest(w); int base = starts(left, w) - w.own;
			if (w.word < 0) { l.add(new Pick(text(w) + tail, text, n, base + w.own)); continue; }
			if (!d.seek(t, 0, w.end)) continue;
			String r = text.substring(0, w.end);
			for (d.rewind(); d.nextWord(); ) if (d.pair == w.pair && base + d.cost <= limit) l.add(new Pick(d.text(d.word, r) + tail, text, n, base + d.cost));
			d.leave();
		}
		l.sort((x, y) -> x.cost - y.cost); out.addAll(l);
	}

	/** Longer words that begin with this. */
	private void guesses(String text, int left, List<Pick> out, String head, String headReading, int used) {
		byte[] c = Dict.codes(text); for (byte x : c) if (x == 0) return;
		ArrayList<Pick> l = new ArrayList<>(); int n = c.length;
		Dict.Guess g = (r, w, pair, cost) -> { if (r.length() > n && d.starts(pair)) l.add(new Pick(head + w, headReading + r, used, cost + d.cost(left, d.left(pair)) + 350 * (r.length() - n))); };
		if (!d.guesses(c, n, g) && d.seek(c, 0, n)) {
			int i = 0;
			do {
				if (!d.startsWith(c, 0, n)) break;
				if (d.keyLength > n) { String r = null; for (d.rewind(); d.nextWord(); ) if (d.cost < 9500 && d.starts(d.pair)) { if (r == null) r = Dict.kana(d.key, 0, d.keyLength); g.word(r, d.text(d.word, r), d.pair, d.cost); } d.leave(); }
			} while (++i < SCAN && d.next());
		}
		l.sort((x, y) -> x.cost - y.cost); out.addAll(l.subList(0, Math.min(l.size(), 16)));
	}

	/** What the bar shows for these letters, best first. Never the letters themselves. */
	public List<Pick> picks(String text, List<Pick> learned) {
		ArrayList<Pick> r = new ArrayList<>(); HashSet<String> seen = new HashSet<>(); seen.add(text);
		if (text.isEmpty()) return r;
		ArrayList<Pick> whole = new ArrayList<>(), more = new ArrayList<>(), clause = new ArrayList<>();
		all(text, d.edgeRight, d.edgeLeft, whole);
		Node b = from[0] == null ? null : best(d.edgeRight), e = b == null ? null : clauseEnd(b);
		int cut = e == null ? text.length() : e.end, after = e == null || e.next == null ? d.edgeLeft : e.next.left, last = -1, lastLeft = d.edgeRight; String head = "";
		if (b != null) { StringBuilder h = new StringBuilder(); Node before = null; for (Node w = b; w != null; before = w, w = w.next) { if (w.start > 0 && w.word >= 0 && d.starts(w.pair)) { last = w.start; lastLeft = before.right; head = h.toString(); } h.append(text(w)); } }
		// the lengths of all words at the start, for picking a shorter piece than suggested
		ArrayList<Integer> ends = new ArrayList<>(); if (cut < text.length() || from[0] != null) for (Node w = from[0]; w != null; w = w.sibling) if (w.word >= 0 && w.end < text.length() && !ends.contains(w.end)) ends.add(w.end);
		guesses(text, d.edgeRight, more, "", "", text.length());
		if (last > 0 && text.length() - last >= 2) { ArrayList<Pick> tail = new ArrayList<>(); guesses(text.substring(last), lastLeft, tail, head, text.substring(0, last), text.length()); more.addAll(0, tail.subList(0, Math.min(3, tail.size()))); }
		if (cut < text.length()) all(text.substring(0, cut), d.edgeRight, after, clause);

		for (Pick p : learned) if (p.reading.equals(text)) add(p, r, seen);
		add(whole, 0, 1, r, seen);
		for (Pick p : learned) add(p, r, seen);
		add(whole, 1, 3, r, seen); add(clause, 0, 2, r, seen); add(more, 0, 8, r, seen); add(clause, 2, 40, r, seen); add(whole, 3, 60, r, seen);
		ends.sort((x, y) -> y - x);
		for (int n : ends) if (n != cut) {
			byte[] c = Dict.codes(text); if (!d.seek(c, 0, n)) continue; String x = text.substring(0, n); int k = 0;
			for (d.rewind(); k < 20 && d.nextWord(); k++) add(new Pick(d.text(d.word, x), x, n, d.cost), r, seen); d.leave();
		}
		add(more, 8, 16, r, seen); add(new Pick(Dict.katakana(text), text, text.length(), 0), r, seen);
		return r;
	}
	/** Adds some suggestions, each only once. */
	private static void add(List<Pick> l, int a, int b, List<Pick> r, HashSet<String> seen) { for (int i = a; i < Math.min(b, l.size()); i++) add(l.get(i), r, seen); }
	/** Adds a suggestion, unless it is there. */
	private static void add(Pick p, List<Pick> r, HashSet<String> seen) { if (seen.add(p.text)) r.add(p); }
}
