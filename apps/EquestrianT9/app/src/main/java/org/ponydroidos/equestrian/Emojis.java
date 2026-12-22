// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;

import org.ponydroidos.equestrian.settings.SettingsStore;
import org.ponydroidos.equestrian.util.Logger;
import org.ponydroidos.equestrian.util.SupremeExecutor;
import org.ponydroidos.look.PonyLook;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The emoji page: groups along the top, a grid for the d-pad, and a search by name on the number keys. Only in memory while it is open. */
final class Emojis {
	static final int COLUMNS = 8, ROWS = 5, RECENT = 40;
	private static final String[] TONES = {"", "🏻", "🏼", "🏽", "🏾", "🏿"};
	private static final String T9 = "22233344455566677778889999";

	/** One emoji with its name and search words. */
	private static final class Emoji {
		String s, name, words;
		boolean tones;
		/** The search words as they are typed on the number keys, each after a space. */
		String keys;
	}
	private final SettingsStore settings;
	private final Runnable changed;
	private final PonyLook look;
	private final TextPaint face = new TextPaint(Paint.ANTI_ALIAS_FLAG), small;
	private final Drawable picked;
	private final float d;
	final int tabs, cell;

	/** Group 0 are the ones used last. */
	private final List<List<Emoji>> groups = new ArrayList<>();
	private final List<String> icons = new ArrayList<>(Arrays.asList("🕘", "😀", "👋", "🐻", "🍔", "🚗", "⚽", "💡", "❤️", "🏁"));
	private List<Emoji> shown = new ArrayList<>();
	private String query = "";
	private int group = -1, selected, top;
	/** After writing one, the next number begins a new search. */
	private boolean onTabs, ready, closed, written;

	/** The emojis; the list is read in the background. */
	Emojis(Context c, SettingsStore settings, PonyLook look, TextPaint small, Runnable changed) {
		this.settings = settings; this.look = look; this.small = small; this.changed = changed;
		d = c.getResources().getDisplayMetrics().density;
		cell = c.getResources().getDisplayMetrics().widthPixels / COLUMNS;
		tabs = Math.round(36 * d);
		picked = look.plate(PonyLook.TILE, true, true);
		Context app = c.getApplicationContext();
		SupremeExecutor.submit(() -> {
			List<List<Emoji>> all = load(app);
			SupremeExecutor.executeOnMainThread(() -> { if (closed) return; groups.addAll(all); ready = true; open(groups.get(0).isEmpty() ? 1 : 0); this.changed.run(); });
		});
	}
	/** Closed: whatever is still loading isn't wanted any more. */
	void close() { closed = true; }
	/** How high the page is. */
	int height() { return tabs + ROWS * cell; }

	/** Reads the list, leaving out what this phone's font can't draw. */
	private List<List<Emoji>> load(Context c) {
		List<List<Emoji>> all = new ArrayList<>();
		List<Emoji> recent = new ArrayList<>(), list = null;
		all.add(recent);
		Paint p = new Paint();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("emojis.txt"), StandardCharsets.UTF_8))) {
			for (String l; (l = r.readLine()) != null; ) {
				if (l.startsWith("# ")) continue;
				if (l.startsWith("@")) { all.add(list = new ArrayList<>()); continue; }
				String[] f = l.split("\t", -1);
				if (list == null || f.length < 4 || !p.hasGlyph(f[0])) continue;
				Emoji e = new Emoji(); e.s = f[0]; e.tones = !f[1].isEmpty(); e.name = f[2]; e.words = f[3];
				list.add(e);
			}
		} catch (IOException e) { Logger.e("Emojis", "" + e); }
		for (String s : settings.getRecentEmojis()) for (int g = 1; g < all.size(); g++) for (Emoji e : all.get(g)) if (e.s.equals(s)) recent.add(e);
		return all;
	}
	/** Opens a group. */
	private void open(int g) { group = (g + groups.size()) % groups.size(); shown = groups.get(group); query = ""; selected = top = 0; }

	// ---------------------------------------------------------------- keys

	/** Returns the emoji to write, an empty text if the key was used for something else, or null to close the page. */
	String key(int k) {
		if (!ready) return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DEL ? null : "";
		int n = shown.size();
		if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DEL) written = false;
		switch (k) {
			case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_DEL:
				if (query.isEmpty()) return null;
				search(query.substring(0, query.length() - 1)); break;
			case KeyEvent.KEYCODE_POUND: onTabs = false; open(group + 1); break;
			case KeyEvent.KEYCODE_STAR: onTabs = false; open(group - 1); break;
			case KeyEvent.KEYCODE_DPAD_LEFT: if (onTabs) open(group - 1); else if (n > 0) selected = (selected + n - 1) % n; break;
			case KeyEvent.KEYCODE_DPAD_RIGHT: if (onTabs) open(group + 1); else if (n > 0) selected = (selected + 1) % n; break;
			case KeyEvent.KEYCODE_DPAD_UP: if (selected >= COLUMNS) selected -= COLUMNS; else { onTabs = true; if (!query.isEmpty()) open(group); } break;
			case KeyEvent.KEYCODE_DPAD_DOWN: if (onTabs) onTabs = false; else if (selected / COLUMNS < (n - 1) / COLUMNS) selected = Math.min(n - 1, selected + COLUMNS); break;
			case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
				if (onTabs) { onTabs = false; break; }
				if (n > 0) return use(shown.get(selected));
				break;
			case KeyEvent.KEYCODE_1: if (n > 0 && shown.get(selected).tones) settings.saveEmojiTone((settings.getEmojiTone() + 1) % TONES.length); break;
			default: if (k >= KeyEvent.KEYCODE_2 && k <= KeyEvent.KEYCODE_9) { onTabs = false; search((written ? "" : query) + (char) ('0' + k - KeyEvent.KEYCODE_0)); }
		}
		int row = selected / COLUMNS;
		if (row < top) top = row; else if (row >= top + ROWS) top = row - ROWS + 1;
		return "";
	}
	/** Puts it among the recent ones and gives it in the chosen skin colour. */
	private String use(Emoji e) {
		List<Emoji> recent = groups.get(0);
		if (group != 0 || !query.isEmpty()) { recent.remove(e); recent.add(0, e); while (recent.size() > RECENT) recent.remove(recent.size() - 1); }
		else if (selected > 0) { recent.remove(e); recent.add(0, e); selected = top = 0; }
		ArrayList<String> l = new ArrayList<>(); for (Emoji r : recent) l.add(r.s);
		settings.saveRecentEmojis(l);
		written = true;
		return toned(e);
	}
	/** The emoji in the chosen skin colour. */
	private String toned(Emoji e) {
		int t = settings.getEmojiTone();
		if (!e.tones || t <= 0 || t >= TONES.length) return e.s;
		int n = Character.charCount(e.s.codePointAt(0));
		return e.s.substring(0, n) + TONES[t] + e.s.substring(n < e.s.length() && e.s.charAt(n) == '\uFE0F' ? n + 1 : n);
	}
	/** Names that start with it first, then the other words. */
	private void search(String q) {
		if (q.isEmpty()) { open(group); return; }
		List<Emoji> first = new ArrayList<>(), inName = new ArrayList<>(), rest = new ArrayList<>();
		for (int g = 1; g < groups.size(); g++) for (Emoji e : groups.get(g)) {
			if (e.keys == null) e.keys = " " + digits(e.name) + "\n " + digits(e.words);
			int i = e.keys.indexOf(" " + q);
			if (i == 0) first.add(e); else if (i > 0) (i < e.keys.indexOf('\n') ? inName : rest).add(e);
		}
		first.addAll(inName); first.addAll(rest);
		// a key too many changes nothing, so the way back is short
		if (first.isEmpty() && !query.isEmpty() && !written) return;
		query = q; shown = first; selected = top = 0; written = false;
	}
	/** A word as it is typed on the number keys. */
	private static String digits(String s) {
		StringBuilder b = new StringBuilder(s.length());
		for (char c : java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toLowerCase(java.util.Locale.ROOT).toCharArray())
			if (c >= 'a' && c <= 'z') b.append(T9.charAt(c - 'a')); else if (c >= '0' && c <= '9') b.append(c); else if (c == ' ' || c == '-') b.append(' ');
		return b.toString();
	}

	/** A tap; returns the same as key(). */
	String touch(float x, float y) {
		if (!ready) return "";
		if (y < tabs) { onTabs = false; open((int) (x / (COLUMNS * cell) * groups.size())); return ""; }
		int i = (top + (int) ((y - tabs) / cell)) * COLUMNS + (int) (x / cell);
		if (i < 0 || i >= shown.size()) return "";
		selected = i; onTabs = false;
		return use(shown.get(i));
	}

	// ---------------------------------------------------------------- what is in the bar's row, and the grid

	/** What is being searched for. */
	String query() { return query; }
	/** The name of the highlighted one. */
	String name() { return !ready || onTabs || shown.isEmpty() ? "" : shown.get(selected).name; }
	/** Whether the highlighted one comes in skin colours. */
	boolean hasTones() { return ready && !onTabs && !shown.isEmpty() && shown.get(selected).tones; }
	/** Whether nothing was found. */
	boolean isEmpty() { return ready && shown.isEmpty(); }

	/** Draws the page. */
	void draw(Canvas c, float y, int w) {
		if (!ready) return;
		float wide = (float) w / groups.size();
		for (int i = 0; i < groups.size() && i < icons.size(); i++) {
			boolean on = i == group && query.isEmpty();
			if (on && onTabs) { picked.setBounds(Math.round(i * wide + d), Math.round(y + 2 * d), Math.round((i + 1) * wide - d), Math.round(y + tabs - 2 * d)); picked.draw(c); }
			emoji(c, icons.get(i), i * wide, y, wide, tabs, 19 * d, on ? 255 : 110);
			if (on && !onTabs) { small.setColor(look.accent); c.drawRect(i * wide + 3 * d, y + tabs - 3 * d, (i + 1) * wide - 3 * d, y + tabs - d, small); }
		}
		y += tabs;
		for (int i = top * COLUMNS; i < shown.size() && i < (top + ROWS) * COLUMNS; i++) {
			float x = i % COLUMNS * cell, at = y + (i / COLUMNS - top) * cell;
			if (i == selected && !onTabs) { picked.setBounds(Math.round(x + d), Math.round(at + d), Math.round(x + cell - d), Math.round(at + cell - d)); picked.draw(c); }
			emoji(c, toned(shown.get(i)), x, at, cell, cell, cell * .56f, 255);
		}
		int rows = (shown.size() + COLUMNS - 1) / COLUMNS;
		if (rows > ROWS) {
			float all = ROWS * cell, len = Math.max(12 * d, all * ROWS / rows), at = y + (all - len) * top / (rows - ROWS);
			small.setColor(look.accent); c.drawRect(w - 2 * d, at, w, at + len, small);
		}
	}
	/** Draws one emoji. */
	private void emoji(Canvas c, String s, float x, float y, float w, float h, float size, int alpha) {
		face.setTextSize(size); face.setColor(look.keyText()); face.setAlpha(alpha);
		c.drawText(s, x + (w - face.measureText(s)) / 2, y + h / 2 - (face.ascent() + face.descent()) / 2, face);
	}
	/** Cuts a text to fit. */
	static String fit(String s, TextPaint p, float w) { return TextUtils.ellipsize(s, p, Math.max(0, w), TextUtils.TruncateAt.END).toString(); }
}
