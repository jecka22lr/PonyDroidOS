// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;

import org.ponydroidos.look.PonyLook;

/** All there is to see of the keyboard: one row with the words, or how it types right now, and the number key menus. */
@SuppressLint("ViewConstructor")
final class Bar extends View {
	static final int WORDS = 0, MENU = 1, TEXT = 2, LANGUAGES = 3, EMOJIS = 4;
	/** While that page is open. */
	Emojis emojis;
	private final EquestrianT9 ime;
	private final PonyLook look;
	/** cap = the glossy key of the Flipped theme, null with the others. */
	private final Drawable back, picked, cap;
	private final TextPaint words = new TextPaint(Paint.ANTI_ALIAS_FLAG), small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
	private final Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final float d;
	private final int row, cell;
	/** Where each word begins, in pixels from the start of the list, and how far the list is scrolled. */
	private float[] at = new float[0];
	private float scroll;
	private int page = WORDS;

	/** The bar above the text: words, menu or emojis. */
	Bar(EquestrianT9 ime) {
		super(new ContextThemeWrapper(ime, android.R.style.Theme_DeviceDefault_DayNight));
		this.ime = ime;
		look = new PonyLook(getContext());
		d = getResources().getDisplayMetrics().density;
		float sp = getResources().getDisplayMetrics().scaledDensity;
		words.setTextSize(ime.settings.getTextSize() * sp);
		small.setTextSize(14 * sp);
		small.setTypeface(Typeface.DEFAULT);
		row = Math.round(words.getFontSpacing() + 12 * d);
		cell = Math.round(Math.max(small.getFontSpacing() + 14 * d, 34 * d));
		back = look.keyBar(); picked = look.plate(PonyLook.TILE, true, true);
		cap = look.flip == null ? null : new org.ponydroidos.look.Flip.Plate(look.flip, org.ponydroidos.look.Flip.CAP, false, 6 * d / 1.4f, d / 1.4f, 3 * d / 1.4f);
	}
	/** Changes when the bar has to be made anew. Accent and dark mode are the system's business: it asks for a new one itself. */
	static String look(EquestrianT9 c) { return android.provider.Settings.System.getString(c.getContentResolver(), PonyLook.THEME) + c.settings.getTextSize(); }

	/** What the bar shows. */
	int page() { return page; }
	/** Shows something else. */
	void page(int p) {
		if (p == page) return;
		if (emojis != null) { emojis.close(); emojis = null; }
		if (p == EMOJIS) emojis = new Emojis(getContext(), ime.settings, look, small, this::invalidate);
		page = p; requestLayout(); invalidate();
	}
	/** Something changed: draw again. */
	void changed() { invalidate(); }

	/** One row high, or more for the menu and the emojis. */
	@Override protected void onMeasure(int w, int h) {
		setMeasuredDimension(MeasureSpec.getSize(w), row + (page == WORDS ? 0 : page == EMOJIS ? emojis.height() : 3 * cell + Math.round(4 * d)));
	}

	/** Draws the bar. */
	@Override protected void onDraw(Canvas c) {
		int w = getWidth();
		back.setBounds(0, 0, w, getHeight()); back.draw(c);
		Suggestions s = ime.suggestions;
		if (page == EMOJIS) { drawEmojiStatus(c, w); emojis.draw(c, row, w); return; }
		if (s.shown && !s.isEmpty()) drawWords(c, s, w); else drawStatus(c, w);
		if (page != WORDS) drawMenu(c, w);
	}

	/** Draws the words with the picked one highlighted. */
	private void drawWords(Canvas c, Suggestions s, int w) {
		int n = s.visible.size(); boolean rtl = ime.isRtl();
		float pad = 9 * d;
		if (at.length != n + 1) at = new float[n + 1];
		for (int i = 0; i < n; i++) at[i + 1] = at[i] + Math.max(words.measureText(s.visible.get(i)) + 2 * pad, 30 * d);
		// keep a bit of both neighbours in sight
		float a = at[Math.max(0, s.selected - 1)], b = at[Math.min(n, s.selected + 2)];
		if (b - a > w) { a = at[s.selected]; b = Math.min(at[s.selected + 1], a + w); }
		if (scroll > a) scroll = a; else if (scroll < b - w) scroll = b - w;
		scroll = Math.max(0, Math.min(scroll, at[n] - w));
		float base = row / 2f - (words.ascent() + words.descent()) / 2 + d;
		for (int i = 0; i < n; i++) {
			float x = at[i] - scroll, wide = at[i + 1] - at[i];
			if (x > w || x + wide < 0) continue;
			if (rtl) x = w - x - wide;
			boolean on = i == s.selected;
			if (on) { picked.setBounds(Math.round(x + d), Math.round(5 * d), Math.round(x + wide - d), Math.round(row - 3 * d)); picked.draw(c); }
			words.setColor(on ? look.onPlate(PonyLook.TILE, true, true) : look.keyText());
			c.drawText(s.visible.get(i), x + (wide - words.measureText(s.visible.get(i))) / 2, base, words);
		}
	}

	/** The state of the keyboard on a plate in the accent colour, and a message or the menu's key next to it. */
	private void drawStatus(Canvas c, int w) {
		float x = 6 * d;
		String mode = ime.modeName(), note = ime.note();
		if (!mode.isEmpty()) x += key(c, mode, x, row / 2f + d, row - 13 * d, w * .5f) + 8 * d;
		if (note.isEmpty()) return;
		small.setColor(look.keyText());
		c.drawText(TextUtils.ellipsize(note, small, w - x - 6 * d, TextUtils.TruncateAt.END).toString(), x, row / 2f + d - (small.ascent() + small.descent()) / 2, small);
	}
	/** What is typed or can be typed, the name of the emoji, and the keys for its skin tone and the next group. */
	private void drawEmojiStatus(Canvas c, int w) {
		float mid = row / 2f + d, h = row - 13 * d, x = 6 * d, base = mid - (small.ascent() + small.descent()) / 2, right = w - 6 * d;
		String q = emojis.query(), name = emojis.name();
		x += key(c, q.isEmpty() ? "2-9" : q, x, mid, h, w * .4f) + 6 * d;
		String next = getContext().getString(R.string.emoji_next), skin = getContext().getString(R.string.emoji_skin);
		small.setColor(look.keyText());
		right -= small.measureText(next); c.drawText(next, right, base, small); right -= h + 5 * d; key(c, "#", right, mid, h, w); right -= 8 * d;
		if (emojis.hasTones()) { small.setColor(look.keyText()); right -= small.measureText(skin); c.drawText(skin, right, base, small); right -= h + 5 * d; key(c, "1", right, mid, h, w); right -= 8 * d; }
		small.setColor(look.keyText());
		c.drawText(Emojis.fit(name.isEmpty() ? getContext().getString(emojis.isEmpty() ? R.string.emoji_none : R.string.emoji_search) : name, small, right - x), x, base, small);
	}
	/** Draws the name of a key. */
	private float key(Canvas c, String s, float x, float mid, float h, float max) {
		small.setTypeface(Typeface.DEFAULT_BOLD);
		s = TextUtils.ellipsize(s, small, max, TextUtils.TruncateAt.END).toString();
		float t = small.measureText(s), wide = Math.max(h, t + 12 * d), r = h / 2 * look.round;
		if (cap != null) { cap.setBounds(Math.round(x), Math.round(mid - h / 2), Math.round(x + wide), Math.round(mid + h / 2)); cap.draw(c); small.setColor(look.flip.on); }
		else {
			plate.setColor(look.accent);
			c.drawRoundRect(x, mid - h / 2, x + wide, mid + h / 2, r, r, plate);
			small.setColor(PonyLook.on(look.accent));
		}
		c.drawText(s, x + (wide - t) / 2, mid - (small.ascent() + small.descent()) / 2, small);
		small.setTypeface(Typeface.DEFAULT);
		return wide;
	}

	/** Draws the menu, laid out like the number keys. */
	private void drawMenu(Canvas c, int w) {
		float wide = w / 3f, h = 22 * d;
		for (int i = 0; i < 9; i++) {
			String s = ime.menuText(i);
			if (s == null) continue;
			float x = i % 3 * wide + 5 * d, mid = row + (i / 3 + .5f) * cell;
			key(c, "" + (i + 1), x, mid, h, wide);
			small.setColor(look.keyText()); small.setAlpha(ime.menuOn(i) ? 255 : 100);
			float room = wide - h - 13 * d;
			float size = small.getTextSize(), t = small.measureText(s);
			if (t > room) small.setTextSize(Math.max(size * .78f, size * room / t));
			c.drawText(TextUtils.ellipsize(s, small, room, TextUtils.TruncateAt.END).toString(), x + h + 5 * d, mid - (small.ascent() + small.descent()) / 2, small);
			small.setTextSize(size); small.setAlpha(255);
		}
	}

	/** For the pointer: picks what was tapped. */
	@SuppressLint("ClickableViewAccessibility")
	@Override public boolean onTouchEvent(MotionEvent e) {
		if (e.getAction() != MotionEvent.ACTION_UP) return true;
		Suggestions s = ime.suggestions;
		if (page == EMOJIS) { if (e.getY() > row) ime.onEmoji(emojis.touch(e.getX(), e.getY() - row)); }
		else if (e.getY() > row) ime.onNumber(1 + Math.min(2, (int) (e.getX() * 3 / getWidth())) + 3 * Math.min(2, (int) ((e.getY() - row) / cell)), false, 0);
		else if (s.shown && !s.isEmpty()) {
			float x = (ime.isRtl() ? getWidth() - e.getX() : e.getX()) + scroll;
			for (int i = 0; i < s.visible.size() && i + 1 < at.length; i++) if (x < at[i + 1]) { if (s.select(i)) ime.onOK(); break; }
		} else if (ime.can(Cmd.MENU)) ime.run(Cmd.MENU);
		return true;
	}
}
