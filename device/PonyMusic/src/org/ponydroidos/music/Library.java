// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Size;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The songs, as Android's own scanner finds them, and what we remember about them: lists, favourites, how often. Not for the screen's thread. */
final class Library {
    /** Only functions, nothing to make. */
    private Library() { }
    /** Our settings. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("music", 0); }

    /** One song. */
    static final class Song {
        long id = -1, albumId, artistId, length, added; int track; String title = "", artist = "", album = "", path = ""; Uri uri;
        /** Its address, for playing it. */
        Uri uri() { return uri != null ? uri : ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id); }
        /** The address of its cover. */
        Uri art() { return ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId); }
        /** Without an album of its own. Android then takes the folder's name, so songs that don't belong together would share one cover. */
        boolean loose() { return track == 0 && album.equals(new File(folder()).getName()); }
        /** The folder it is in. */
        String folder() { int i = path.lastIndexOf('/'); return i < 0 ? "" : path.substring(0, i); }
        /** The same song, also after the list was read again. */
        @Override public boolean equals(Object o) { return o instanceof Song && ((Song) o).id == id && ((Song) o).path.equals(path); }
        /** Goes with equals(). */
        @Override public int hashCode() { return Long.hashCode(id) + path.hashCode(); }
    }
    private static volatile List<Song> all; private static volatile Map<String, Song> byPath;
    /** Songs were added or removed: read the list again next time. */
    static void forget() { all = null; }
    /** All songs on the phone and card. Read once, then kept. */
    static synchronized List<Song> songs(Context c) {
        List<Song> l = all; if (l != null) return l; l = new ArrayList<>(); Map<String, Song> m = new HashMap<>(); String un = MediaStore.UNKNOWN_STRING, sql = "is_music!=0" + (prefs(c).getBoolean("short", false) ? "" : " AND (duration IS NULL OR duration>=15000)");
        try (Cursor q = c.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, new String[]{"_id", "title", "artist", "album", "album_id", "artist_id", "track", "duration", "_data", "date_added"}, sql, null, "title_key")) {
            while (q != null && q.moveToNext()) { Song s = new Song(); s.id = q.getLong(0); s.title = nn(q.getString(1), un); s.artist = nn(q.getString(2), un); s.album = nn(q.getString(3), un); s.albumId = q.getLong(4); s.artistId = q.getLong(5); s.track = q.getInt(6); s.length = q.getLong(7); s.path = nn(q.getString(8), un); s.added = q.getLong(9); l.add(s); m.put(s.path, s); }
        }
        byPath = m; all = l; return l;
    }
    /** "" instead of Android's word for unknown. */
    private static String nn(String s, String unknown) { return s == null || s.equals(unknown) ? "" : s; }
    /** The songs at these places, in this order. Songs that are gone are left out. */
    static List<Song> at(Context c, Collection<String> paths) { songs(c); Map<String, Song> m = byPath; List<Song> l = new ArrayList<>(); for (String p : paths) { Song s = m.get(p); if (s != null) l.add(s); } return l; }
    /** A file another app handed over. */
    static Song single(Context c, Uri u) {
        for (Song s : songs(c)) if (s.uri().equals(u) || "file".equals(u.getScheme()) && s.path.equals(u.getPath())) return s; Song s = new Song(); s.uri = u; s.title = u.getLastPathSegment() == null ? "" : u.getLastPathSegment(); if ("file".equals(u.getScheme())) s.path = u.getPath();
        android.media.MediaMetadataRetriever r = new android.media.MediaMetadataRetriever(); try { r.setDataSource(c, u); String t = r.extractMetadata(7), a = r.extractMetadata(2), b = r.extractMetadata(1), d = r.extractMetadata(9); if (t != null) s.title = t; if (a != null) s.artist = a; if (b != null) s.album = b; if (d != null) s.length = Long.parseLong(d); } catch (RuntimeException ignored) { } finally { r.release(); } return s;
    }

    static final int ALBUM = 0, ARTIST = 1, FOLDER = 2;
    /** Songs by album, artist or folder, in the order of their names. */
    static Map<String, List<Song>> groups(Context c, int by) {
        Map<String, List<Song>> m = new LinkedHashMap<>(); for (Song s : songs(c)) m.computeIfAbsent(key(s, by), k -> new ArrayList<>()).add(s); List<Map.Entry<String, List<Song>>> l = new ArrayList<>(m.entrySet()); java.text.Collator t = java.text.Collator.getInstance();
        l.sort((a, b) -> { String x = name(a.getValue().get(0), by), y = name(b.getValue().get(0), by); return x.isEmpty() != y.isEmpty() ? (x.isEmpty() ? 1 : -1) : t.compare(x, y); }); m.clear(); for (Map.Entry<String, List<Song>> e : l) { order(e.getValue(), by); m.put(e.getKey(), e.getValue()); } return m;
    }
    /** What songs of one album, artist or folder have in common. */
    static String key(Song s, int by) { return by == ALBUM ? "" + s.albumId : by == ARTIST ? s.artist : s.folder(); }
    /** The name of that album, artist or folder. */
    static String name(Song s, int by) { return by == ALBUM ? s.album : by == ARTIST ? s.artist : new File(s.folder()).getName(); }
    /** The order within an album, a folder or an artist. */
    private static void order(List<Song> l, int by) { if (by == ALBUM) l.sort((a, b) -> a.track != b.track ? Integer.compare(a.track, b.track) : a.path.compareTo(b.path)); else if (by == FOLDER) l.sort((a, b) -> a.path.compareToIgnoreCase(b.path)); else l.sort((a, b) -> { int x = a.album.compareToIgnoreCase(b.album); return x != 0 ? x : Integer.compare(a.track, b.track); }); }

    /** The cover, no bigger than needed. */
    static Bitmap art(Context c, Song s, int side) { if (s.id < 0) return inside(c, s.uri(), side); try { if (s.loose()) return c.getContentResolver().loadThumbnail(s.uri(), new Size(side, side), null); return c.getContentResolver().loadThumbnail(s.art(), new Size(side, side), null); } catch (IOException | RuntimeException e) { if (s.loose()) return null; try { return c.getContentResolver().loadThumbnail(s.uri(), new Size(side, side), null); } catch (IOException | RuntimeException f) { return null; } } }

    /** The cover inside a file that another app handed over, which Android's scanner doesn't know. */
    private static Bitmap inside(Context c, Uri u, int side) {
        android.media.MediaMetadataRetriever r = new android.media.MediaMetadataRetriever(); try { r.setDataSource(c, u); byte[] b = r.getEmbeddedPicture(); if (b == null) return null; android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true; android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o); o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / side); o.inJustDecodeBounds = false; return android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length, o); } catch (RuntimeException e) { return null; } finally { r.release(); }
    }

    // ---- what we remember. By path: Android's own numbers change when a card is read anew

    /** Our own lists, favourites and counts. Songs are kept by their path, as Android's numbers for them can change. */
    private static final class Db extends SQLiteOpenHelper {
        /** Opens it, or makes it the first time. */
        Db(Context c) { super(c, "music.db", null, 1); }
        /** The tables. */
        @Override public void onCreate(SQLiteDatabase d) { d.execSQL("CREATE TABLE lists(_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL)"); d.execSQL("CREATE TABLE items(list INTEGER,pos INTEGER,path TEXT NOT NULL)"); d.execSQL("CREATE INDEX i ON items(list,pos)"); d.execSQL("CREATE TABLE fav(path TEXT PRIMARY KEY,at INTEGER)"); d.execSQL("CREATE TABLE plays(path TEXT PRIMARY KEY,n INTEGER,last INTEGER)"); }
        /** Only one version so far. */
        @Override public void onUpgrade(SQLiteDatabase d, int a, int b) { }
    }
    private static Db db; private static synchronized SQLiteDatabase db(Context c) { if (db == null) db = new Db(c.getApplicationContext()); return db.getWritableDatabase(); }
    /** The paths a question gives back. */
    private static List<String> paths(Context c, String sql, String... a) { List<String> l = new ArrayList<>(); try (Cursor q = db(c).rawQuery(sql, a)) { while (q.moveToNext()) l.add(q.getString(0)); } return l; }

    /** The names of our lists. */
    static Map<Long, String> lists(Context c) { Map<Long, String> m = new LinkedHashMap<>(); try (Cursor q = db(c).rawQuery("SELECT _id,name FROM lists ORDER BY name COLLATE LOCALIZED", null)) { while (q.moveToNext()) m.put(q.getLong(0), q.getString(1)); } return m; }
    /** The songs of a list. */
    static List<String> listPaths(Context c, long id) { return paths(c, "SELECT path FROM items WHERE list=? ORDER BY pos", "" + id); }
    /** Makes a list. */
    static long create(Context c, String name) { ContentValues v = new ContentValues(); v.put("name", name); return db(c).insertOrThrow("lists", null, v); }
    /** Renames a list. */
    static void rename(Context c, long id, String name) { ContentValues v = new ContentValues(); v.put("name", name); db(c).update("lists", v, "_id=" + id, null); }
    /** Removes a list, not the songs. */
    static void remove(Context c, long id) { db(c).delete("items", "list=" + id, null); db(c).delete("lists", "_id=" + id, null); }
    /** Stores a list anew, all of it or nothing. */
    static void write(Context c, long id, List<String> l) { SQLiteDatabase d = db(c); d.beginTransaction(); try { d.delete("items", "list=" + id, null); ContentValues v = new ContentValues(); int i = 0; for (String p : l) { v.put("list", id); v.put("pos", i++); v.put("path", p); d.insertOrThrow("items", null, v); } d.setTransactionSuccessful(); } finally { d.endTransaction(); } }
    /** Adds songs at the end of a list. */
    static void add(Context c, long id, List<Song> l) { List<String> p = listPaths(c, id); for (Song s : l) if (!s.path.isEmpty()) p.add(s.path); write(c, id, p); }

    /** The favourites, newest first. */
    static List<String> favourites(Context c) { return paths(c, "SELECT path FROM fav ORDER BY at DESC"); }
    /** Whether a song is a favourite. */
    static boolean favourite(Context c, Song s) { return !paths(c, "SELECT path FROM fav WHERE path=?", s.path).isEmpty(); }
    /** Makes a song a favourite, or not any more. */
    static void favourite(Context c, Song s, boolean on) { if (s.path.isEmpty()) return; if (on) { ContentValues v = new ContentValues(); v.put("path", s.path); v.put("at", System.currentTimeMillis()); db(c).insertWithOnConflict("fav", null, v, SQLiteDatabase.CONFLICT_REPLACE); } else db(c).delete("fav", "path=?", new String[]{s.path}); }
    /** Counts one more time that a song was played. */
    static void played(Context c, Song s) { if (s.path.isEmpty()) return; db(c).execSQL("INSERT OR REPLACE INTO plays(path,n,last) VALUES(?1,COALESCE((SELECT n FROM plays WHERE path=?1),0)+1,?2)", new Object[]{s.path, System.currentTimeMillis()}); }
    /** The songs played most. */
    static List<String> most(Context c) { return paths(c, "SELECT path FROM plays ORDER BY n DESC,last DESC LIMIT 100"); }
    /** The songs played last. */
    static List<String> last(Context c) { return paths(c, "SELECT path FROM plays ORDER BY last DESC LIMIT 100"); }
    /** Forgets all of that. */
    static void forgetPlays(Context c) { db(c).delete("plays", null, null); }
    /** A song was deleted: take it out everywhere. */
    static void moved(Context c, String gone) { SQLiteDatabase d = db(c); String[] a = {gone}; d.delete("items", "path=?", a); d.delete("fav", "path=?", a); d.delete("plays", "path=?", a); }

    // ---- lists as files

    /** A list as a file that other players read. */
    static String m3u(Context c, long id) { StringBuilder b = new StringBuilder("#EXTM3U\n"); for (Song s : at(c, listPaths(c, id))) b.append("#EXTINF:").append(s.length / 1000).append(',').append(s.artist.isEmpty() ? "" : s.artist + " - ").append(s.title).append('\n').append(s.path).append('\n'); return b.toString(); }
    /** The songs of a list from elsewhere, found again by as much of their path as fits. */
    static List<String> fromM3u(Context c, String text) {
        Map<String, List<Song>> names = new HashMap<>(); for (Song s : songs(c)) names.computeIfAbsent(new File(s.path).getName().toLowerCase(), k -> new ArrayList<>()).add(s); List<String> l = new ArrayList<>();
        for (String x : text.replace("\ufeff", "").split("[\r\n]+")) {
            String p = x.trim().replace('\\', '/'); if (p.isEmpty() || p.startsWith("#")) continue; if (p.startsWith("file://")) p = Uri.decode(p.substring(7)); List<Song> m = names.get(new File(p).getName().toLowerCase()); if (m == null) continue; Song best = null; int most = -1; String[] a = p.toLowerCase().split("/");
            for (Song s : m) { String[] b = s.path.toLowerCase().split("/"); int n = 0; while (n < a.length && n < b.length && a[a.length - 1 - n].equals(b[b.length - 1 - n])) n++; if (n > most) { most = n; best = s; } } l.add(best.path);
        } return l;
    }
}
