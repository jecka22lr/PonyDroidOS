// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Lyrics for a song: a .lrc file beside it, what we kept, or the song's own tags. The internet only when asked. */
final class Words {
    /** Only functions, nothing to make. */
    private Words() { }
    /** Where lyrics from the internet are kept, one file per song. */
    private static File kept(Context c, Library.Song s) { File d = new File(c.getFilesDir(), "lyrics"); d.mkdirs(); return new File(d, Integer.toHexString(s.path.hashCode()) + "_" + s.length + ".lrc"); }
    /** Reads a text file; null when there is none or it is far too big for lyrics. */
    private static String file(File f) { try { if (!f.isFile() || f.length() > 1 << 20) return null; byte[] b = Files.readAllBytes(f.toPath()); String s = new String(b, b.length > 1 && (b[0] & 255) == 255 && (b[1] & 255) == 254 ? StandardCharsets.UTF_16 : StandardCharsets.UTF_8); s = s.replace("\ufeff", ""); return s.trim().isEmpty() ? null : s; } catch (IOException | RuntimeException e) { return null; } }
    /** Looks for lyrics: beside the song, in the song, then those we kept. */
    static String find(Context c, Library.Song s, Tags t) {
        if (!s.path.isEmpty()) { int d = s.path.lastIndexOf('.'); String b = d < 0 ? s.path : s.path.substring(0, d); for (String e : new String[]{".lrc", ".LRC", ".txt"}) { String x = file(new File(b + e)); if (x != null) return x; } String k = file(kept(c, s)); if (k != null) return k; } return t == null ? null : t.lyrics;
    }
    /** Asks lrclib.net, a free collection anybody can add to. It gets title, artist, album and length, nothing else. */
    static String fetch(Context c, Library.Song s) throws IOException {
        String q = "track_name=" + enc(s.title) + "&artist_name=" + enc(s.artist) + (s.album.isEmpty() ? "" : "&album_name=" + enc(s.album)) + "&duration=" + s.length / 1000; String w = pick(get("https://lrclib.net/api/get?" + q)); if (w == null) { String l = get("https://lrclib.net/api/search?track_name=" + enc(s.title) + "&artist_name=" + enc(s.artist)); if (l != null) try { org.json.JSONArray a = new org.json.JSONArray(l); for (int i = 0; i < a.length() && w == null; i++) if (Math.abs(a.getJSONObject(i).optDouble("duration") - s.length / 1000.0) < 4) w = pick(a.getJSONObject(i).toString()); } catch (org.json.JSONException e) { throw new IOException(e); } }
        if (w != null) try (FileOutputStream o = new FileOutputStream(kept(c, s))) { o.write(w.getBytes(StandardCharsets.UTF_8)); } return w;
    }
    /** Throws away the lyrics we kept. */
    static void drop(Context c, Library.Song s) { kept(c, s).delete(); }
    /** Whether the lyrics are the ones we fetched. */
    static boolean ours(Context c, Library.Song s) { return kept(c, s).isFile(); }
    /** Makes a word fit for a web address. */
    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }
    /** Takes the lyrics out of the answer, those with times first. */
    private static String pick(String j) throws IOException { if (j == null) return null; try { org.json.JSONObject o = new org.json.JSONObject(j); for (String k : new String[]{"syncedLyrics", "plainLyrics"}) if (!o.isNull(k) && !o.getString(k).trim().isEmpty()) return o.getString(k); return null; } catch (org.json.JSONException e) { throw new IOException(e); } }
    /** Fetches a page, or null when it isn't there. */
    private static String get(String u) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection(); h.setConnectTimeout(10000); h.setReadTimeout(15000); h.setRequestProperty("User-Agent", "PonyMusic");
        try { if (h.getResponseCode() == 404) return null; if (h.getResponseCode() != 200) throw new IOException("http " + h.getResponseCode()); java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); try (InputStream i = h.getInputStream()) { byte[] b = new byte[8192]; int n; while ((n = i.read(b)) > 0 && o.size() < 2 << 20) o.write(b, 0, n); } return o.toString("UTF-8"); } finally { h.disconnect(); }
    }
}
