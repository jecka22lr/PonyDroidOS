// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** What Android doesn't tell about a song: how loud it is, and the lyrics inside the file. mp3, flac, ogg, opus, m4a. */
final class Tags {
    /** In dB, NaN = not in the file. */
    float track = Float.NaN, album = Float.NaN; String lyrics;
    private static final int MOST = 4 << 20;

    /** Finds out by the first bytes what kind of file it is and reads what Android's own list doesn't have: loudness and lyrics. */
    static Tags read(File f) {
        Tags t = new Tags();
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            byte[] h = new byte[12]; if (r.length() < 32) return t; r.readFully(h); String s = new String(h, StandardCharsets.ISO_8859_1);
            if (s.startsWith("ID3")) { long end = t.id3(r); r.seek(end); byte[] m = new byte[4]; if (r.length() > end + 8) { r.readFully(m); if (new String(m, StandardCharsets.ISO_8859_1).equals("fLaC")) t.flac(r, end + 4); } }
            else if (s.startsWith("fLaC")) t.flac(r, 4); else if (s.startsWith("OggS")) t.ogg(r); else if (s.startsWith("ftyp", 4)) t.mp4(r, 0, r.length(), "");
        } catch (IOException | RuntimeException e) { /* a broken file: what was found so far has to do */ }
        if (t.lyrics != null && t.lyrics.trim().isEmpty()) t.lyrics = null; return t;
    }
    /** Keeps a tag if it is one we use. */
    private void put(String key, String v) {
        String k = key.toLowerCase(java.util.Locale.ROOT).trim();
        if (k.startsWith("lyrics-")) k = "lyrics";
        switch (k) {
            case "replaygain_track_gain": track = db(v); break; case "replaygain_album_gain": album = db(v); break;
            // Opus counts from a level 5 dB lower, in steps of 1/256
            case "r128_track_gain": track = r128(v); break; case "r128_album_gain": album = r128(v); break;
            case "lyrics": case "unsyncedlyrics": case "syncedlyrics": if (lyrics == null || Lrc.timed(v) && !Lrc.timed(lyrics)) lyrics = v; break;
        }
    }
    /** A loudness in decibels; anything beyond 60 is nonsense and doesn't count. */
    private static float db(String s) { try { float f = Float.parseFloat(s.trim().replaceAll("(?i)\\s*db.*", "").replace(',', '.')); return Math.abs(f) > 60 ? Float.NaN : f; } catch (NumberFormatException e) { return Float.NaN; } }
    /** Opus files write their loudness in 256ths, measured against a level 5 dB lower. */
    private static float r128(String s) { try { return Integer.parseInt(s.trim()) / 256f + 5; } catch (NumberFormatException e) { return Float.NaN; } }

    // ---- mp3

    /** A number of n bytes, biggest byte first. */
    private static int be(byte[] b, int o, int n) { int x = 0; for (int i = 0; i < n; i++) x = x << 8 | b[o + i] & 255; return x; }
    /** A number with seven bits in each byte, as mp3 tags have them. */
    private static int safe(byte[] b, int o) { return (b[o] & 127) << 21 | (b[o + 1] & 127) << 14 | (b[o + 2] & 127) << 7 | b[o + 3] & 127; }
    /** The tag at the start of an mp3. Returns where the music begins. */
    private long id3(RandomAccessFile r) throws IOException {
        r.seek(0); byte[] h = new byte[10]; r.readFully(h); int ver = h[3], flags = h[5], size = safe(h, 6); long end = 10L + size + ((flags & 16) != 0 ? 10 : 0), at = 10; boolean uns = (flags & 128) != 0;
        if (ver < 2 || ver > 4) return end; if ((flags & 64) != 0 && ver > 2) { byte[] x = new byte[4]; r.readFully(x); at += ver == 4 ? safe(x, 0) : be(x, 0, 4) + 4; }
        int head = ver == 2 ? 6 : 10; byte[] f = new byte[head];
        while (at + head < 10L + size) {
            r.seek(at); r.readFully(f); if (f[0] == 0) break; String id = new String(f, 0, ver == 2 ? 3 : 4, StandardCharsets.ISO_8859_1); int n = ver == 2 ? be(f, 3, 3) : ver == 4 ? safe(f, 4) : be(f, 4, 4); if (n < 0 || at + head + n > end) break;
            boolean text = id.equals("TXXX") || id.equals("TXX"), words = id.equals("USLT") || id.equals("ULT");
            if ((text || words) && n > 4 && n < MOST) { byte[] b = new byte[n]; r.readFully(b); int skip = 0; if (ver == 4 && (f[9] & 1) != 0) skip = 4; if (uns || ver == 4 && (f[9] & 2) != 0) b = plain(b); if (skip > 0) b = Arrays.copyOfRange(b, skip, b.length); frame(b, words); }
            at += head + n;
        }
        return end;
    }
    /** Undoes the zero bytes that keep old players from mistaking the tag for sound. */
    private static byte[] plain(byte[] b) { ByteArrayOutputStream o = new ByteArrayOutputStream(b.length); for (int i = 0; i < b.length; i++) { o.write(b[i]); if ((b[i] & 255) == 255 && i + 1 < b.length && b[i + 1] == 0) i++; } return o.toByteArray(); }
    /** One text from an mp3 tag: a name and its value, or lyrics with their language in front. */
    private void frame(byte[] b, boolean words) {
        int e = b[0], at = words ? 4 : 1, w = e == 1 || e == 2 ? 2 : 1, z = at; while (z + w <= b.length && !(b[z] == 0 && (w == 1 || b[z + 1] == 0))) z += w; if (z + w > b.length) return;
        Charset c = e == 0 ? StandardCharsets.ISO_8859_1 : e == 1 ? StandardCharsets.UTF_16 : e == 2 ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_8;
        String k = new String(b, at, z - at, c), v = new String(b, z + w, b.length - z - w, c); int n = v.indexOf(0); if (n >= 0) v = v.substring(0, n); put(words ? "lyrics" : k, v);
    }

    // ---- flac, ogg, opus

    /** Goes through the blocks at the start of a FLAC file. */
    private void flac(RandomAccessFile r, long at) throws IOException {
        byte[] h = new byte[4];
        while (true) { r.seek(at); r.readFully(h); int n = be(h, 1, 3), type = h[0] & 127; if (type == 4 && n < MOST) { byte[] b = new byte[n]; r.readFully(b); comments(b, 0); return; } if ((h[0] & 128) != 0 || type == 127) return; at += 4 + n; }
    }
    /** A number of four bytes, smallest byte first. */
    private static int le(byte[] b, int o) { return b[o] & 255 | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24; }
    /** A picture among them may be cut off, everything before it still counts. */
    private void comments(byte[] b, int o) {
        o += 4 + le(b, o); int n = le(b, o); o += 4;
        for (int i = 0; i < n && o + 4 <= b.length; i++) { int l = le(b, o); o += 4; if (l < 0 || l > b.length - o) return; int e = o; while (e < o + l && b[e] != '=') e++; if (e < o + l && e - o < 40) put(new String(b, o, e - o, StandardCharsets.US_ASCII), new String(b, e + 1, o + l - e - 1, StandardCharsets.UTF_8)); o += l; }
    }
    /** Finds the tags of an Ogg or Opus file. */
    private void ogg(RandomAccessFile r) throws IOException {
        // the second packet of the stream, put together from its pages
        long at = 0; int packet = 0; ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] h = new byte[27];
        done: while (at + 27 < r.length() && o.size() < MOST) {
            r.seek(at); r.readFully(h); if (h[0] != 'O' || h[1] != 'g') return; byte[] seg = new byte[h[26] & 255]; r.readFully(seg); int n = 0; for (byte s : seg) n += s & 255; byte[] b = new byte[n]; r.readFully(b); int p = 0;
            for (byte s : seg) { int l = s & 255; if (packet == 1) o.write(b, p, l); p += l; if (l < 255 && ++packet == 2) break done; } at += 27 + seg.length + n;
        }
        byte[] b = o.toByteArray(); if (b.length < 16) return; String s = new String(b, 0, 8, StandardCharsets.ISO_8859_1); if (s.equals("OpusTags")) comments(b, 8); else if (s.startsWith("vorbis", 1)) comments(b, 7); else if ((b[0] & 127) == 4) comments(b, 4);
    }

    // ---- m4a

    /** Goes through the boxes of an m4a file, which can have boxes in them. */
    private void mp4(RandomAccessFile r, long at, long end, String in) throws IOException {
        byte[] h = new byte[8]; String mean = null;
        while (at + 8 <= end) {
            r.seek(at); r.readFully(h); long n = be(h, 0, 4) & 0xFFFFFFFFL, head = 8; String id = new String(h, 4, 4, StandardCharsets.ISO_8859_1); if (n == 1) { n = r.readLong(); head = 16; } else if (n == 0) n = end - at; if (n < head || at + n > end) return;
            if (id.equals("moov") || id.equals("udta") || id.equals("ilst")) mp4(r, at + head, at + n, id); else if (id.equals("meta")) mp4(r, at + head + 4, at + n, id);
            else if (in.equals("ilst") && (id.equals("\u00a9lyr") || id.equals("----"))) mp4(r, at + head, at + n, id);
            else if (in.equals("----") && id.equals("name") && n < 200) { byte[] b = new byte[(int) (n - 12)]; r.seek(at + 12); r.readFully(b); mean = new String(b, StandardCharsets.UTF_8); }
            else if (id.equals("data") && n > 16 && n < MOST && (in.equals("\u00a9lyr") || mean != null)) { byte[] b = new byte[(int) (n - 16)]; r.seek(at + 16); r.readFully(b); put(in.equals("----") ? mean : "lyrics", new String(b, StandardCharsets.UTF_8)); }
            at += n;
        }
    }
}
