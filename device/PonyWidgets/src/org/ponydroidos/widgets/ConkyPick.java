// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PonyBoard;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.UUID;

/** Left and right go through the themes, up and down through the styles of bars and rings, live. Opens when the widget is put on the home screen, and with OK on the widget. */
public final class ConkyPick extends Activity {
    private static final long GIF_MAX = 4 << 20;
    private static final int[] STYLES = {R.string.style_own, R.string.style_theme, R.string.style_plain, R.string.style_round, R.string.style_glossy, R.string.style_fade, R.string.style_blocks, R.string.style_lcd, R.string.style_thin, R.string.style_holo};
    private int id, at, style; private List<ConkyThemes.One> all; private String kind, art = "pony"; private String[] keys = ConkyLook.KEYS; private PonyBoard board; private TextView name, count, dress; private KeyBar bar; private boolean takes;
    private ConkyLook mine; private boolean changing; private int row, styleBefore; private String before; private LinearLayout strip; private TextView what, value; private android.view.View swatch; private android.widget.FrameLayout page; private boolean sized;

    /** Shows the themes, one at a time, live and in the size they get. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0); setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); if (getActionBar() != null) getActionBar().hide();
        PonyLook k = new PonyLook(this); float d = getResources().getDisplayMetrics().density; LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackgroundColor(k.screen());
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setBackground(k.titleBar()); top.setPadding((int) (12 * d), 0, (int) (12 * d), 0); name = new TextView(this); name.setTextSize(18); name.setSingleLine(); name.setTextColor(k.barText); dress = new TextView(this); dress.setTextSize(14); dress.setSingleLine(); dress.setTextColor(k.barText); count = new TextView(this); count.setTextSize(16); count.setTextColor(k.barText);
        top.addView(name, new LinearLayout.LayoutParams(0, -2, 1)); top.addView(dress); count.setPadding((int) (12 * d), 0, 0, 0); top.addView(count); l.addView(top, new LinearLayout.LayoutParams(-1, (int) (44 * d)));
        board = new PonyBoard(this); board.setPadding((int) (6 * d), (int) (6 * d), (int) (6 * d), (int) (6 * d)); page = new android.widget.FrameLayout(this); page.addView(board, new android.widget.FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); page.addOnLayoutChangeListener((x, a, e, f, g, h, i, j, m) -> { if (f - a != i - h || g - e != m - j) x.post(this::shape); }); l.addView(page, new LinearLayout.LayoutParams(-1, 0, 1)); strip = new LinearLayout(this); strip.setGravity(Gravity.CENTER_VERTICAL); strip.setBackground(k.titleBar()); strip.setPadding((int) (12 * d), 0, (int) (12 * d), 0); strip.setVisibility(android.view.View.GONE); what = new TextView(this); value = new TextView(this); swatch = new android.view.View(this); for (TextView t : new TextView[]{what, value}) { t.setTextSize(16); t.setSingleLine(); t.setTextColor(k.barText); }
        strip.addView(what, new LinearLayout.LayoutParams(0, -2, 1)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams((int) (18 * d), (int) (18 * d)); q.rightMargin = (int) (8 * d); strip.addView(swatch, q); strip.addView(value); l.addView(strip, new LinearLayout.LayoutParams(-1, (int) (44 * d)));
        bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l, new ViewGroup.LayoutParams(-1, -1));
        kind = Conky.kind(this, id); if (kind.equals("fetch")) art = b != null ? b.getString("art", "pony") : ConkyThemes.prefs(this).getString("art" + id, "pony"); if (kind.equals("pic") && b == null && Conky.picture(this, id) == null) ask(); all = ConkyThemes.all(this, kind); String now = b != null ? b.getString("theme") : ConkyThemes.prefs(this).getString("theme" + id, null); for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(now)) at = i;
        String was = b != null ? b.getString("style") : ConkyThemes.prefs(this).getString("style" + id, ""); for (int i = 0; i < STYLES.length; i++) if (ConkyThemes.STYLES[i].equals(was)) style = i; mine = new ConkyLook(b != null ? b.getString("mine", "") : ConkyThemes.prefs(this).getString("mine" + id, "")); show();
    }
    /** Keeps the choice in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("theme", all.get(at).id); b.putString("style", ConkyThemes.STYLES[style]); b.putString("mine", mine.lines()); b.putString("art", art); }
    /** The theme as it is now, with the style and our own changes. */
    private String text() { return mine.lines() + ConkyThemes.dressed(ConkyThemes.load(this, all.get(at).id), ConkyThemes.STYLES[style]); }
    /** Shows the theme with its name and style. */
    private void show() {
        ConkyThemes.One o = all.get(at); name.setText(o.name); count.setText("◀ " + (at + 1) + "/" + all.size() + " ▶"); fits(); dress.setText(kind.equals("fetch") ? "▲ " + tr(Fetch.ART_NAMES[art()]) + " ▼" : has("bar|ring|arc|graph") ? "▲ " + tr(STYLES[style]) + " ▼" : ""); board.setTheme(ConkyThemes.given(this, text())); board.setPicture(kind.equals("fetch") ? Fetch.picture(this, id, art) : Conky.picture(this, id)); shape(); takes = board.takesPicture();
        List<String> wrong = board.mistakes(); strip.setVisibility(changing ? android.view.View.VISIBLE : android.view.View.GONE); if (changing) changing(); else bar.set("✱", tr(R.string.menu), "OK", tr(R.string.use), takes ? "#" : null, tr(R.string.picture)); if (!wrong.isEmpty()) Toast.makeText(this, tr(R.string.mistakes, wrong.get(0)), Toast.LENGTH_LONG).show();
    }
    // ---- Customise: up and down choose what, left and right change it
    private void customise() { changing = true; row = 0; before = mine.lines(); styleBefore = style; show(); }
    /** Shows which part is being changed and what it is set to. */
    private void changing() {
        String key = keys[row]; boolean color = ConkyLook.color(key); name.setText(R.string.customise); dress.setText(""); count.setText((row + 1) + "/" + keys.length); what.setText("▲▼ " + tr(title())); value.setText("◀ " + (key.equals("style") ? tr(STYLES[style]) : mine.name(key)) + " ▶");
        String c = color ? mine.set.get(key) : null; swatch.setVisibility(c == null ? android.view.View.GONE : android.view.View.VISIBLE); if (c != null) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(android.graphics.Color.parseColor(c)); g.setStroke(2, 0x80808080); swatch.setBackground(g); }
        bar.set("✱", tr(R.string.reset), "OK", tr(R.string.done), color ? "#" : null, tr(R.string.own_color));
    }
    /** Changes the part by one step. */
    private void change(int by) { String key = keys[row]; if (key.equals("style")) dress(by); else { if (key.equals("size")) sized = true; mine.turn(key, by); show(); } }
    /** Any colour: hue, saturation, brightness and how solid it is. Every slider shows the colours it goes through. */
    private void mix() {
        String key = keys[row], was = mine.set.get(key); float d = getResources().getDisplayMetrics().density; float[] c = new float[3]; boolean ground = key.equals("ground"); int from = (was != null ? android.graphics.Color.parseColor(was) : key.equals("main") ? new PonyLook(this).accent : key.equals("text") ? 0xFFFFFFFF : 0xFF202020); android.graphics.Color.colorToHSV(from, c); String much = mine.set.get("strength"); int[] solid = {ground ? much == null ? 60 : Integer.parseInt(much) : Math.round(android.graphics.Color.alpha(from) / 2.55f)};
        int s = (int) (16 * d); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(s, s / 2, s, 0); android.graphics.drawable.GradientDrawable plate = new android.graphics.drawable.GradientDrawable(); plate.setCornerRadius(4 * d); plate.setStroke(2, 0x80808080); android.view.View show = new android.view.View(this); show.setBackground(plate); l.addView(show, new LinearLayout.LayoutParams(-1, s * 2));
        int[] n = {R.string.hue, R.string.saturation, R.string.brightness, R.string.opacity}, max = {359, 100, 100, 100}, step = {6, 4, 4, 5}; TextView[] t = new TextView[4]; android.graphics.drawable.GradientDrawable[] track = new android.graphics.drawable.GradientDrawable[4];
        Runnable paint = () -> {
            int full = android.graphics.Color.HSVToColor(c); plate.setColor(full & 0xFFFFFF | solid[0] * 255 / 100 << 24); track[3].setColors(new int[]{full & 0xFFFFFF, full}); t[3].setText(tr(n[3]) + "  " + solid[0] + " %"); int[] rainbow = new int[7]; for (int i = 0; i < 7; i++) rainbow[i] = android.graphics.Color.HSVToColor(new float[]{i * 60 % 360, 1, 1}); track[0].setColors(rainbow);
            track[1].setColors(new int[]{android.graphics.Color.HSVToColor(new float[]{c[0], 0, c[2]}), android.graphics.Color.HSVToColor(new float[]{c[0], 1, c[2]})}); track[2].setColors(new int[]{0xFF000000, android.graphics.Color.HSVToColor(new float[]{c[0], c[1], 1})});
            t[0].setText(tr(n[0]) + "  " + Math.round(c[0]) + "°"); t[1].setText(tr(n[1]) + "  " + Math.round(c[1] * 100) + " %"); t[2].setText(tr(n[2]) + "  " + Math.round(c[2] * 100) + " %"); };
        for (int i = 0; i < 4; i++) {
            int at = i; t[i] = new TextView(this); t[i].setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Small); t[i].setPadding(0, s / 2, 0, 0); l.addView(t[i]); track[i] = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0, 0}); track[i].setCornerRadius(5 * d); track[i].setStroke(1, 0x80808080);
            android.widget.SeekBar b = new android.widget.SeekBar(this); b.setProgressDrawable(new android.graphics.drawable.InsetDrawable(track[i], 0)); b.setMinHeight((int) (10 * d)); b.setMaxHeight((int) (10 * d)); b.setMax(max[i]); b.setProgress(i == 3 ? solid[0] : Math.round(i == 0 ? c[0] : c[i] * 100)); b.setKeyProgressIncrement(step[i]); b.setContentDescription(tr(n[i])); l.addView(b, new LinearLayout.LayoutParams(-1, -2));
            b.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() { @Override public void onProgressChanged(android.widget.SeekBar x, int v, boolean u) { if (at == 3) solid[0] = v; else c[at] = at == 0 ? v : v / 100f; paint.run(); } @Override public void onStartTrackingTouch(android.widget.SeekBar x) { } @Override public void onStopTrackingTouch(android.widget.SeekBar x) { } }); if (i == 0) b.requestFocus(); if (i == 3) b.setNextFocusDownId(android.R.id.button1);
        }
        paint.run(); new AlertDialog.Builder(this).setTitle(title()).setView(l).setPositiveButton(android.R.string.ok, (q, i) -> { int rgb = android.graphics.Color.HSVToColor(c) & 0xFFFFFF; if (ground) mine.set.put("strength", Integer.toString(solid[0])); mine.set.put(key, ground || solid[0] == 100 ? String.format(java.util.Locale.ROOT, "#%06x", rgb) : String.format(java.util.Locale.ROOT, "#%02x%06x", solid[0] * 255 / 100, rgb)); show(); }).setNegativeButton(android.R.string.cancel, null).show();
    }
    /** Back while changing puts everything back as it was. */
    @Override public void onBackPressed() { if (!changing) { super.onBackPressed(); return; } changing = false; mine = new ConkyLook(before); style = styleBefore; show(); }
    /** The widget in the shape it gets on the home screen. */
    private void shape() {
        String[] q = ConkyThemes.share(text()).replace("a", "").split("x"); int w = page.getWidth() * Integer.parseInt(q[0]) / 100, h = page.getHeight() * Integer.parseInt(q[1]) / 100; ViewGroup.LayoutParams p = board.getLayoutParams(); if (w > 0 && h > 0 && (p.width != w || p.height != h)) { p.width = w; p.height = h; board.setLayoutParams(p); }
        android.graphics.drawable.GradientDrawable g = null; if (changing && keys[row].equals("size")) { float d = getResources().getDisplayMetrics().density; g = new android.graphics.drawable.GradientDrawable(); g.setStroke((int) d, 0xA0808080, 6 * d, 4 * d); } board.setBackground(g);
    }
    /** The next or previous theme. */
    private void turn(int by) { at = (at + by + all.size()) % all.size(); show(); }
    /** Whether the theme has parts of these kinds. */
    private boolean has(String kinds) { return java.util.regex.Pattern.compile("(?m)^(" + kinds + ") ").matcher(ConkyThemes.load(this, all.get(at).id)).find(); }
    /** Customise shows only what changes something in this theme. */
    private void fits() {
        String was = keys[Math.min(row, keys.length - 1)]; List<String> l = new java.util.ArrayList<>(); boolean text = has("text"), bars = has("bar|ring|arc|graph");
        for (String k : ConkyLook.KEYS) if (k.equals("size") || k.equals("clear") || k.equals("corners") || (k.equals("style") ? bars : k.equals("graphs") ? has("graph") : k.equals("thick") ? bars || has("line|hand") : text || !kind.equals("pic"))) l.add(k);
        keys = l.toArray(new String[0]); row = Math.max(0, l.indexOf(was));
    }
    /** The name of the part being changed. */
    private int title() { return ConkyLook.NAMES[java.util.Arrays.asList(ConkyLook.KEYS).indexOf(keys[row])]; }
    /** Which picture Ponyfetch shows. */
    private int art() { return Math.max(0, java.util.Arrays.asList(Fetch.ARTS).indexOf(art)); }
    /** Up and down: the next picture in Ponyfetch, the next style where there are bars or rings. */
    private void dress(int by) { if (kind.equals("fetch")) { int n = Conky.own(this, id) == null ? 2 : 3; art = Fetch.ARTS[(art() + by + n) % n]; show(); return; } if (!has("bar|ring|arc|graph")) return; style = (style + by + STYLES.length) % STYLES.length; show(); }
    /** Stores the choice and puts the widget on the home screen. */
    private void use() {
        if (id == 0) { finish(); return; } if (sized) ConkyThemes.prefs(this).edit().putInt("sized" + id, ConkyThemes.prefs(this).getInt("sized" + id, 0) + 1).commit(); ConkyThemes.prefs(this).edit().putString("theme" + id, all.get(at).id).putString("style" + id, ConkyThemes.STYLES[style]).putString("mine" + id, mine.lines()).putString("art" + id, art).commit(); Conky.show(this, AppWidgetManager.getInstance(this), id); ConkyWeather.plan(this); setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish();
    }
    /** The menu. */
    private void menu() {
        List<Integer> n = new java.util.ArrayList<>(); List<Runnable> r = new java.util.ArrayList<>(); boolean pic = kind.equals("pic");
        n.add(R.string.customise); r.add(this::customise); n.add(R.string.pick_picture); r.add(this::ask); if (kind.equals("fetch")) { n.add(R.string.who); r.add(this::who); }
        if (kind.equals("conky")) { n.add(R.string.until); r.add(this::day); n.add(R.string.where); r.add(this::place); } if (!pic) { n.add(R.string.own); r.add(this::own); }
        String[] t = new String[n.size()]; for (int i = 0; i < t.length; i++) t[i] = tr(n.get(i));
        new AlertDialog.Builder(this).setTitle(pic ? R.string.pony_picture : kind.equals("fetch") ? R.string.ponyfetch : R.string.pony_conky).setItems(t, (d, i) -> r.get(i).run()).show();
    }
    /** Explains own themes and offers a copy to start from. */
    private void own() { new AlertDialog.Builder(this).setTitle(R.string.own).setMessage(tr(R.string.own_text, "PonyDroidOS/conky")).setPositiveButton(R.string.copy, (e, j) -> copy()).setNegativeButton(android.R.string.cancel, null).show(); }
    /** Asks for the name in the first line of Ponyfetch. */
    private void who() {
        android.widget.EditText e = box("pony@" + android.os.Build.MODEL.toLowerCase(java.util.Locale.ROOT), android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); e.setText(ConkyThemes.prefs(this).getString("who", "")); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(22)});
        ask(R.string.who, tr(R.string.who_text), e, () -> { ConkyThemes.prefs(this).edit().putString("who", e.getText().toString().replaceAll("\\s+", " ").trim()).commit(); Conky.showAll(this); show(); });
    }
    /** A field to type in. */
    private android.widget.EditText box(String hint, int type) { android.widget.EditText e = new android.widget.EditText(this); e.setHint(hint); e.setInputType(type); e.setSingleLine(); return e; }
    /** A window with a text, a field and OK. */
    private AlertDialog ask(int title, String text, android.widget.EditText e, Runnable ok) {
        LinearLayout l = new LinearLayout(this); int s = (int) (20 * getResources().getDisplayMetrics().density); l.setPadding(s, 0, s, 0); l.addView(e, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setMessage(text).setView(l).setPositiveButton(android.R.string.ok, (a, i) -> ok.run()).setNegativeButton(android.R.string.cancel, null).show(); e.requestFocus(); return d;
    }
    /** Eight digits in the order of the phone's language. */
    private void day() {
        StringBuilder f = new StringBuilder(); for (char c : android.text.format.DateFormat.getDateFormatOrder(this)) f.append(c == 'y' ? "yyyy" : c == 'M' ? "MM" : "dd"); String now = java.time.LocalDate.now().plusDays(30).format(java.time.format.DateTimeFormatter.ofPattern(f.toString()));
        android.widget.EditText e = box(now, android.text.InputType.TYPE_CLASS_NUMBER);
        ask(R.string.until, tr(R.string.until_text, now), e, () -> { try { java.time.LocalDate d = java.time.LocalDate.parse(e.getText().toString().replaceAll("[^0-9]", ""), java.time.format.DateTimeFormatter.ofPattern(f.toString().replace("yyyy", "uuuu")).withResolverStyle(java.time.format.ResolverStyle.STRICT)); ConkyThemes.prefs(this).edit().putString("until", d.toString()).commit(); Conky.showAll(this); show(); } catch (RuntimeException x) { Toast.makeText(this, R.string.no_day, Toast.LENGTH_LONG).show(); } });
    }
    /** Asks for a town, for the weather. Only the town is sent, to Open-Meteo. */
    private void place() {
        android.widget.EditText e = box(tr(R.string.town), android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        ask(R.string.where, tr(R.string.where_text), e, () -> { String q = e.getText().toString().trim(); if (q.isEmpty()) return; new Thread(() -> { List<ConkyWeather.Place> l; try { l = ConkyWeather.search(q); } catch (IOException | org.json.JSONException x) { l = null; } List<ConkyWeather.Place> found = l; runOnUiThread(() -> { if (isDestroyed()) return;
            if (found == null || found.isEmpty()) { Toast.makeText(this, found == null ? R.string.no_net : R.string.no_place, Toast.LENGTH_LONG).show(); return; } String[] n = new String[found.size()]; for (int i = 0; i < n.length; i++) n[i] = found.get(i).full;
            new AlertDialog.Builder(this).setTitle(R.string.where).setItems(n, (d, i) -> { ConkyWeather.place(this, found.get(i)); new Thread(() -> { boolean ok = ConkyWeather.fetch(this); runOnUiThread(() -> { Conky.showAll(this); if (isDestroyed()) return; if (!ok) Toast.makeText(this, R.string.no_net, Toast.LENGTH_LONG).show(); show(); }); }).start(); }).show(); }); }).start(); });
    }
    /** The theme on the screen as a file, to change it on a computer or in Files. */
    private void copy() {
        String t = text(); File f = ConkyThemes.folder(); boolean ok = f.isDirectory() || f.mkdirs(); File x = new File(f, "my-" + all.get(at).id.replace("/", "")); for (int i = 2; x.exists(); i++) x = new File(f, "my-" + i + "-" + all.get(at).id.replace("/", ""));
        try (OutputStream o = new FileOutputStream(x)) { o.write(t.getBytes("UTF-8")); } catch (IOException e) { ok = false; android.util.Log.w("PonyConky", "copy", e); }
        Toast.makeText(this, ok ? tr(R.string.copied, x.getName()) : tr(R.string.not_copied), Toast.LENGTH_LONG).show(); if (ok) all = ConkyThemes.all(this, kind); if (ok) for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals("/" + x.getName())) { at = i; mine = new ConkyLook(""); style = 0; } show();
    }
    /** Asks for a picture or GIF of the user's. */
    private void ask() { try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1); } catch (ActivityNotFoundException e) { Toast.makeText(this, R.string.bad_picture, Toast.LENGTH_LONG).show(); } }
    /** Keeps a copy of the picked picture, so it still works when the original is gone. */
    @Override protected void onActivityResult(int q, int r, Intent i) {
        super.onActivityResult(q, r, i); Uri u = r == RESULT_OK && i != null ? i.getData() : null; if (u == null) return;
        new Thread(() -> { String bad = keep(u); runOnUiThread(() -> { if (isDestroyed()) return; if (bad != null) Toast.makeText(this, bad, Toast.LENGTH_LONG).show(); else art = "own"; show(); }); }).start();
    }
    /** A copy of its own: GIFs as they are, photos no bigger than the widget. Null = fine. */
    private String keep(Uri u) {
        File f = ConkyThemes.picture(this, id), n = new File(getFilesDir(), "new" + id);
        try {
            byte[] head = new byte[3]; try (InputStream i = getContentResolver().openInputStream(u)) { if (i == null || i.read(head) != 3) return tr(R.string.bad_picture); }
            if (head[0] == 'G' && head[1] == 'I' && head[2] == 'F') { try (InputStream i = getContentResolver().openInputStream(u); OutputStream o = new FileOutputStream(n)) { byte[] b = new byte[16384]; int l; long all = 0; while ((l = i.read(b)) > 0) { if ((all += l) > GIF_MAX) return tr(R.string.big_gif); o.write(b, 0, l); } } }
            else { Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (d, i, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int w = i.getSize().getWidth(), h = i.getSize().getHeight(); float x = Math.min(1, 960f / Math.max(w, h)); d.setTargetSize(Math.max(1, Math.round(w * x)), Math.max(1, Math.round(h * x))); });
                try (OutputStream o = new FileOutputStream(n)) { if (!b.compress(b.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 92, o)) return tr(R.string.bad_picture); } }
            if (!n.renameTo(f)) return tr(R.string.bad_picture); ConkyThemes.prefs(this).edit().putString("picture" + id, UUID.randomUUID().toString()).commit(); return null;
        } catch (IOException | RuntimeException e) { android.util.Log.w("PonyConky", "picture", e); return tr(R.string.bad_picture); } finally { if (n.exists() && !n.delete()) android.util.Log.w("PonyConky", "left " + n); }
    }
    /** The keys: left and right, up and down, OK and the menu. */
    @Override public boolean onKeyDown(int c, KeyEvent e) {
        if (changing) switch (c) {
            case KeyEvent.KEYCODE_DPAD_LEFT: change(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: change(1); return true;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: row = (row + (c == KeyEvent.KEYCODE_DPAD_UP ? keys.length - 1 : 1)) % keys.length; changing(); shape(); return true;
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_MENU: if (e.getRepeatCount() == 0) { mine.set.clear(); style = 0; show(); } return true;
            case KeyEvent.KEYCODE_POUND: if (e.getRepeatCount() == 0 && ConkyLook.color(keys[row])) mix(); return true;
            default: break;
        }
        switch (c) {
            case KeyEvent.KEYCODE_DPAD_LEFT: turn(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: turn(1); return true;
            case KeyEvent.KEYCODE_DPAD_UP: dress(-1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: dress(1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (e.getRepeatCount() == 0) e.startTracking(); return true;
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_MENU: if (e.getRepeatCount() == 0) menu(); return true;
            case KeyEvent.KEYCODE_POUND: if (e.getRepeatCount() == 0 && takes) ask(); return true;
            default: return super.onKeyDown(c, e);
        }
    }
    /** OK counts when it is let go, so holding it can mean something else. */
    @Override public boolean onKeyUp(int c, KeyEvent e) { if ((c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER) && e.isTracking() && !e.isCanceled()) { if (changing) { changing = false; show(); } else use(); return true; } return super.onKeyUp(c, e); }
}
