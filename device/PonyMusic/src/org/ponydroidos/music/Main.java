// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import org.ponydroidos.look.T9;
import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Every list of the app: the first screen, albums, artists, folders, playlists and the songs in them. */
public class Main extends Page {
    private static final int READ = 1, WRITE = 2;
    /** One row: a song, a group of songs, or a way to another list. */
    private static final class Row { String name, sub, icon; Library.Song cover; List<Library.Song> songs; Library.Song song; String kind, key; long list = -1; }
    private String kind, key, name; private List<Row> all = new ArrayList<>(), items = new ArrayList<>(); private final StringBuilder typed = new StringBuilder(); private final Rows rows = new Rows(); private volatile int turn; private boolean loaded, moving; private int from; private long saving = -1; private Library.Song lit;
    private final Runnable again = this::load, now = () -> { if (!java.util.Objects.equals(lit, Player.song)) { lit = Player.song; if ("home".equals(kind)) load(); else rows.notifyDataSetChanged(); } else if ("queue".equals(kind) && !moving) load(); else rows.notifyDataSetChanged(); };
    private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean s) { Library.forget(); main.removeCallbacks(again); main.postDelayed(again, 1500); } };

    /** Shows one list; which one is in "kind". Every list is this same screen. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); Intent i = getIntent(); kind = i.getStringExtra("kind"); if (kind == null) kind = "home"; key = i.getStringExtra("key"); name = i.getStringExtra("name"); title.setText(name == null ? tr(R.string.app_name) : name); keys(); if (b != null) saving = b.getLong("saving", -1);
        if (b == null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) { Uri u = i.getData(); io.execute(() -> { Library.Song s = Library.single(this, u); ui(() -> { Player.play(this, Collections.singletonList(s), 0, false); startActivity(new Intent(this, Now.class)); finish(); }); }); return; }
        getContentResolver().registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, watch); if ("home".equals(kind)) Player.restore(this);
    }
    /** Remembers which list is being saved while another app asks for the place. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putLong("saving", saving); }
    /** Listens to the player while on the screen. */
    @Override protected void onStart() { super.onStart(); if (kind == null) return; Player.watchers.add(now); lit = Player.song; load(); }
    /** Stops listening. */
    @Override protected void onStop() { super.onStop(); Player.watchers.remove(now); }
    /** Stops watching for new songs. */
    @Override protected void onDestroy() { getContentResolver().unregisterContentObserver(watch); main.removeCallbacks(again); super.onDestroy(); }

    // ---- what is in it

    /** A row that leads to another list. */
    private Row row(String name, String sub, String icon, String kind) { Row r = new Row(); r.name = name; r.sub = sub; r.icon = icon; r.kind = kind; return r; }
    /** A row with a song. */
    private static Row row(Library.Song s) { Row r = new Row(); r.song = s; r.cover = s; r.name = s.title; r.sub = s.artist.isEmpty() ? s.album : s.artist; return r; }
    /** "12 songs", in the right plural. */
    private String count(int n) { return trn(R.plurals.songs, n, n); }
    /** Reads what belongs in this list. */
    private List<Row> read() {
        List<Row> l = new ArrayList<>(); List<Library.Song> s = null;
        switch (kind) {
            case "home": {
                Library.Song p = Player.song; if (p != null) { Row r = row(p.title, p.artist.isEmpty() ? tr(R.string.now_playing) : p.artist, null, "now"); r.cover = p; l.add(r); } int n = Library.songs(this).size(); if (n == 0) return l;
                l.add(row(tr(R.string.shuffle_all), count(n), "again", "mix")); l.add(row(tr(R.string.songs), null, "sound", "songs")); l.add(row(tr(R.string.albums), null, "music", "albums")); l.add(row(tr(R.string.artists), null, "person", "artists")); l.add(row(tr(R.string.playlists), null, "note", "lists")); l.add(row(tr(R.string.favourites), null, "mark", "fav")); l.add(row(tr(R.string.folders), null, "folder", "folders")); l.add(row(tr(R.string.recent), null, "card", "recent")); l.add(row(tr(R.string.most), null, "eye", "most")); l.add(row(tr(R.string.last), null, "clock", "last")); return l;
            }
            case "songs": s = Library.songs(this); break; case "fav": s = Library.at(this, Library.favourites(this)); break; case "most": s = Library.at(this, Library.most(this)); break; case "last": s = Library.at(this, Library.last(this)); break; case "queue": s = Player.queue; break;
            case "recent": s = new ArrayList<>(Library.songs(this)); s.sort((a, b) -> Long.compare(b.added, a.added)); if (s.size() > 100) s = s.subList(0, 100); break;
            case "albums": case "artists": case "folders": { int by = kind.equals("albums") ? Library.ALBUM : kind.equals("artists") ? Library.ARTIST : Library.FOLDER; for (Map.Entry<String, List<Library.Song>> e : Library.groups(this, by).entrySet()) { Library.Song f = e.getValue().get(0); String n = Library.name(f, by); Row r = row(n.isEmpty() ? tr(R.string.unknown) : n, by == Library.ALBUM && !f.artist.isEmpty() ? f.artist : count(e.getValue().size()), by == Library.ALBUM ? null : by == Library.ARTIST ? "person" : "folder", "group" + by); if (by == Library.ALBUM) r.cover = f; r.key = e.getKey(); r.songs = e.getValue(); l.add(r); } return l; }
            case "group0": case "group1": case "group2": s = Library.groups(this, kind.charAt(5) - '0').get(key); break;
            case "lists": for (Map.Entry<Long, String> e : Library.lists(this).entrySet()) { Row r = row(e.getValue(), null, "note", "list"); r.list = e.getKey(); r.key = "" + e.getKey(); r.songs = Library.at(this, Library.listPaths(this, r.list)); r.sub = count(r.songs.size()); l.add(r); } return l;
            case "list": s = Library.at(this, Library.listPaths(this, Long.parseLong(key))); break;
        }
        if (s != null) for (Library.Song x : new ArrayList<>(s)) l.add(row(x)); return l;
    }
    /** Reads it away from the screen. A newer call makes this one worthless ("turn"). */
    private void load() {
        int t = ++turn; bg(() -> { if (t != turn) return; List<Row> l; try { l = read(); } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "read", e); ui(() -> say(tr(R.string.cannot_read))); return; } ui(() -> { if (t != turn || moving) return; boolean first = !loaded; loaded = true; all = l; show(first); }); });
    }
    /** Shows the list, or only what fits the typed numbers. */
    private void show(boolean first) {
        String t = typed.toString(); int p = lv.getSelectedItemPosition(); if (t.isEmpty()) items = all; else { List<Row> a = new ArrayList<>(), b = new ArrayList<>(), c = new ArrayList<>(); for (Row r : all) { int[] at = T9.find(r.name, t); if (at != null) (at[0] == 0 ? a : b).add(r); else if (r.sub != null && T9.find(r.sub, t) != null) c.add(r); } a.addAll(b); a.addAll(c); items = a; }
        rows.notifyDataSetChanged(); say(!items.isEmpty() ? "" : !t.isEmpty() ? tr(R.string.not_found) : tr(kind.equals("lists") ? R.string.no_lists : kind.equals("home") || kind.equals("songs") ? R.string.no_songs : R.string.nothing));
        if (!items.isEmpty()) { lv.setSelection(first && kind.equals("queue") ? Math.max(0, Math.min(Player.index, items.size() - 1)) : first || !t.isEmpty() ? 0 : Math.max(0, Math.min(p, items.size() - 1))); lv.requestFocus(); }
        long ms = 0; int n = 0; for (Row r : all) if (r.song != null) { ms += r.song.length; n++; } String s = !t.isEmpty() ? tr(R.string.searching, t) : n > 0 ? count(n) + " · " + DateUtils.formatElapsedTime(ms / 1000) : null; sub.setVisibility(s == null ? View.GONE : View.VISIBLE); sub.setText(s); keys(); ui(this::keys);
    }
    /** The highlighted row, or null. */
    private Row at() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }

    /** Turns songs and lists into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. Covers come in later. */
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Main.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(10), dp(4), dp(10), dp(4)); l.setMinimumHeight(dp(52)); l.addView(new ImageView(Main.this), new LinearLayout.LayoutParams(dp(36), dp(36))); LinearLayout t = new LinearLayout(Main.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0); for (int n = 0; n < 2; n++) { TextView x = new TextView(Main.this); x.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) x.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); x.setSingleLine(); x.setEllipsize(TextUtils.TruncateAt.END); t.addView(x); } l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); TextView x = new TextView(Main.this); x.setTextSize(12); x.setPadding(dp(6), 0, 0, 0); l.addView(x); TextView no = new TextView(Main.this); no.setTextSize(14); no.setTypeface(Typeface.DEFAULT_BOLD); no.setTextColor(k.text); no.setGravity(Gravity.CENTER); no.setIncludeFontPadding(false); no.setBackground(k.number()); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(19), dp(19)); q.setMarginEnd(dp(9)); l.addView(no, 0, q); }
            Row r = items.get(i); TextView no = (TextView) l.getChildAt(0); ImageView p = (ImageView) l.getChildAt(1); LinearLayout t = (LinearLayout) l.getChildAt(2); int n = number(r); no.setVisibility(n > 0 && n < 10 ? View.VISIBLE : kind.equals("home") ? View.INVISIBLE : View.GONE); no.setText(String.valueOf(n)); TextView a = (TextView) t.getChildAt(0), b = (TextView) t.getChildAt(1), e = (TextView) l.getChildAt(3); boolean on = r.song != null && (kind.equals("queue") ? i == Player.index && typed.length() == 0 : r.song.equals(Player.song));
            if (r.cover != null) { p.setImageBitmap(cover(r.cover, dp(36), rows::notifyDataSetChanged)); } else { p.setImageBitmap(picture(r.icon)); }
            a.setText((moving && i == lv.getSelectedItemPosition() ? "↕ " : on ? (Player.playing ? "▶ " : "❚❚ ") : "") + r.name); a.setTextColor(k.text); b.setText(r.sub); b.setTextColor(k.soft()); b.setVisibility(TextUtils.isEmpty(r.sub) ? View.GONE : View.VISIBLE); e.setTextColor(k.soft()); e.setText(r.song != null && r.song.length > 0 ? DateUtils.formatElapsedTime(r.song.length / 1000) : ""); return l;
        }
    }

    // ---- keys

    /** Says at the bottom what the keys do. */
    @Override void keys() {
        if (moving) { bar.set("▲▼", tr(R.string.move), "OK", tr(R.string.done)); return; } Row r = at(); bar.set(typed.length() > 0 ? "CLR" : "✱", tr(typed.length() > 0 ? R.string.erase : R.string.menu), r == null ? null : "OK", tr(r != null && (r.song != null || "mix".equals(r.kind)) ? R.string.play : R.string.open), Player.song == null ? null : "#", tr(R.string.now_short));
    }
    /** While a song is being moved, up and down move the song itself. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (moving) {
            int c = e.getKeyCode(), i = lv.getSelectedItemPosition(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN; if (c == KeyEvent.KEYCODE_DPAD_UP || c == KeyEvent.KEYCODE_DPAD_DOWN) { int j = i + (c == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1); if (down && j >= 0 && j < items.size()) { Collections.swap(items, i, j); rows.notifyDataSetChanged(); lv.setSelection(j); } return true; }
            if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_BACK) { if (!down) { moving = false; if (kind.equals("queue")) Player.move(this, from, i); else write(items); keys(); rows.notifyDataSetChanged(); } return true; } if (c != KeyEvent.KEYCODE_ENDCALL) return true;
        } return super.dispatchKeyEvent(e);
    }
    /** The number that opens a row of the first screen; 0 = none. */
    private int number(Row r) { return !kind.equals("home") || r.kind.equals("now") ? 0 : items.indexOf(r) + ("now".equals(items.get(0).kind) ? 0 : 1); }
    private final Map<String, android.graphics.Bitmap> pictures = new java.util.HashMap<>();
    private android.graphics.Bitmap picture(String n) { return pictures.computeIfAbsent(n, x -> k.picture("l_" + x + ".webp")); }
    /** Typing searches in this list; on the first screen a number opens its row. */
    @Override boolean digit(char c) { if (kind.equals("home")) { for (Row r : items) if (number(r) == c - '0' && c > '0') { open(items.indexOf(r)); break; } return true; } typed.append(c); show(false); return true; }
    /** Back takes off the last digit first. */
    @Override public void onBackPressed() { if (typed.length() > 0) { typed.setLength(typed.length() - 1); show(false); } else super.onBackPressed(); }
    /** Hash goes to the player. */
    @Override void hash() { if (Player.song != null) startActivity(new Intent(this, Now.class)); }
    /** OK: play from this song on, or open the list. */
    @Override void open(int i) {
        Row r = items.get(i); if (r.song != null) { if (kind.equals("queue")) Player.jump(this, all.indexOf(r)); else { List<Library.Song> l = songs(all); Player.play(this, l, all.indexOf(r), false); startActivity(new Intent(this, Now.class)); } return; }
        if (r.kind.equals("now")) hash(); else if (r.kind.equals("mix")) bg(() -> { List<Library.Song> l = Library.songs(this); ui(() -> { Player.play(this, l, -1, true); startActivity(new Intent(this, Now.class)); }); }); else startActivity(new Intent(this, Main.class).putExtra("kind", r.kind).putExtra("key", r.key).putExtra("name", r.name));
    }
    /** The songs among the rows. */
    private static List<Library.Song> songs(List<Row> l) { List<Library.Song> s = new ArrayList<>(); for (Row r : l) if (r.song != null) s.add(r.song); return s; }
    /** Stores the list as it is on the screen. */
    private void write(List<Row> l) { List<String> p = new ArrayList<>(); for (Row r : l) p.add(r.song.path); long id = Long.parseLong(key); bg(() -> { Library.write(this, id, p); ui(this::load); }); }

    /** The star menu. */
    @Override void menu() {
        Row r = at(); Menu m = new Menu(); List<Library.Song> s = r == null ? null : r.song != null ? Collections.singletonList(r.song) : r.songs; boolean list = kind.equals("list"), q = kind.equals("queue"); int i = lv.getSelectedItemPosition();
        if (s != null && !s.isEmpty()) {
            if (r.songs != null) m.add(R.string.play, () -> Player.play(this, s, 0, false)).add(R.string.shuffle, () -> Player.play(this, s, -1, true)); if (!q) m.add(R.string.play_next, () -> { Player.add(this, s, true); toast(tr(R.string.added)); }).add(R.string.play_later, () -> { Player.add(this, s, false); toast(tr(R.string.added)); }); m.add(R.string.to_list, () -> pick(this, s));
            if (r.song != null) { Library.Song x = r.song; m.add(R.string.fav_switch, () -> bg(() -> { boolean on = !Library.favourite(this, x); Library.favourite(this, x, on); ui(() -> { toast(tr(on ? R.string.fav_on : R.string.fav_off)); if (kind.equals("fav")) load(); }); })); if (!kind.equals("group0") && !x.album.isEmpty()) m.add(R.string.album, () -> startActivity(new Intent(this, Main.class).putExtra("kind", "group0").putExtra("key", "" + x.albumId).putExtra("name", x.album))); if (!kind.equals("group1") && !x.artist.isEmpty()) m.add(R.string.artist, () -> startActivity(new Intent(this, Main.class).putExtra("kind", "group1").putExtra("key", x.artist).putExtra("name", x.artist))); }
        }
        if ((list || q) && r != null && typed.length() == 0) { if (items.size() > 1) m.add(R.string.move, () -> { moving = true; from = i; items = all = new ArrayList<>(all); rows.notifyDataSetChanged(); lv.setSelection(i); keys(); }); m.add(R.string.take_out, () -> { if (q) Player.remove(this, i); else { List<Row> l = new ArrayList<>(all); l.remove(i); write(l); } }); }
        if (r != null && r.list >= 0) { long id = r.list; m.add(R.string.rename, () -> ask(this, tr(R.string.rename), r.name, n -> bg(() -> { Library.rename(this, id, n); ui(this::load); }))).add(R.string.to_file, () -> { saving = id; result(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/x-mpegurl").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, r.name + ".m3u8"), WRITE); }).add(R.string.delete, () -> sure(r.name, tr(R.string.delete_list), R.string.delete, () -> bg(() -> { Library.remove(this, id); ui(this::load); }))); }
        if (kind.equals("lists")) m.add(R.string.new_list, () -> ask(this, tr(R.string.new_list), "", n -> bg(() -> { Library.create(this, n); ui(this::load); }))).add(R.string.from_file, () -> result(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), READ));
        if (kind.equals("most") || kind.equals("last")) m.add(R.string.forget_plays, () -> sure(tr(R.string.forget_plays), tr(R.string.forget_plays_text), R.string.delete, () -> bg(() -> { Library.forgetPlays(this); ui(this::load); })));
        if (q) m.add(R.string.queue_to_list, () -> pick(this, Player.queue)).add(R.string.empty_queue, () -> { Player.empty(this); main.postDelayed(this::finish, 200); }); if (all.size() > 1 && all.get(0).song != null && !q) m.add(R.string.shuffle_these, () -> { Player.play(this, songs(all), -1, true); hash(); });
        if (r != null && r.song != null && !r.song.path.isEmpty()) m.add(R.string.delete_file, () -> sure(r.name, tr(R.string.delete_file_text), R.string.delete, () -> bg(() -> { boolean ok; try { ok = getContentResolver().delete(r.song.uri(), null, null) > 0; } catch (RuntimeException e) { ok = false; } if (ok) { Library.moved(this, r.song.path); Library.forget(); } boolean o = ok; ui(() -> { if (!o) toast(tr(R.string.cannot_delete)); load(); }); })));
        m.add(R.string.equalizer, () -> startActivity(new Intent(this, Eq.class))).add(R.string.settings, () -> startActivity(new Intent(this, Settings.class))).show(r == null ? title.getText().toString() : r.name);
    }

    // ---- questions other screens ask too

    /** What to do with the typed name. */
    interface Text { void done(String s); }
    /** Asks for a name. */
    static void ask(Page a, String title, String old, Text r) { EditText t = new EditText(a); t.setSingleLine(); t.setText(old); t.setSelection(old.length()); AlertDialog x = new AlertDialog.Builder(a).setTitle(title).setView(t).setPositiveButton(android.R.string.ok, (y, i) -> { String s = t.getText().toString().trim(); if (!s.isEmpty()) r.done(s); }).setNegativeButton(android.R.string.cancel, null).create(); t.setOnEditorActionListener((v, i, e) -> { x.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; }); x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE); x.show(); t.requestFocus(); }
    /** Asks which list to add songs to. */
    static void pick(Page a, List<Library.Song> s) { a.bg(() -> { Map<Long, String> l = Library.lists(a); a.ui(() -> { Page.Menu m = a.new Menu(); m.add(R.string.new_list, () -> ask(a, tr(R.string.new_list), "", n -> a.bg(() -> { Library.add(a, Library.create(a, n), s); a.ui(() -> a.toast(tr(R.string.added))); }))); for (Map.Entry<Long, String> e : l.entrySet()) m.add(e.getValue(), () -> a.bg(() -> { Library.add(a, e.getKey(), s); a.ui(() -> a.toast(tr(R.string.added))); })); m.show(tr(R.string.to_list)); }); }); }
    /** Asks another app for a file. */
    private void result(Intent i, int code) { try { startActivityForResult(i, code); } catch (android.content.ActivityNotFoundException e) { toast(tr(R.string.no_app)); } }
    /** The file for saving a list, or for reading one. */
    @Override protected void onActivityResult(int q, int r, Intent d) {
        super.onActivityResult(q, r, d); Uri u = d == null ? null : d.getData(); if (r != RESULT_OK || u == null) return; long id = saving;
        bg(() -> { try {
            if (q == WRITE) { try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) { o.write(Library.m3u(this, id).getBytes("UTF-8")); } ui(() -> toast(tr(R.string.saved))); return; }
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); try (InputStream i = getContentResolver().openInputStream(u)) { byte[] x = new byte[8192]; int n; while ((n = i.read(x)) > 0 && b.size() < 4 << 20) b.write(x, 0, n); } List<String> l = Library.fromM3u(this, b.toString("UTF-8")); String n = null; try (android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (c != null && c.moveToFirst()) n = c.getString(0); }
            if (l.isEmpty()) { ui(() -> toast(tr(R.string.nothing_found_in))); return; } Library.write(this, Library.create(this, n == null ? tr(R.string.new_list) : n.replaceAll("\\.[^.]*$", "")), l); ui(() -> { toast(count(l.size())); load(); });
        } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMusic", "file", e); ui(() -> toast(tr(R.string.file_trouble))); } });
    }
}
