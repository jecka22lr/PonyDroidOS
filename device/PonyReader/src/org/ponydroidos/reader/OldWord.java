// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;

/** Word's format from before 2007: only its text. Written from Microsoft's published description ([MS-CFB], [MS-DOC]). */
final class OldWord {
    private final ByteBuffer d; private final int size; private final int[] fat;
    /** A .doc file from before 2007 is a small file system of its own; this reads its table of contents. */
    private OldWord(byte[] b) throws IOException {
        d = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); if (b.length < 512) throw new IOException("BROKEN"); int sh = d.getShort(30); if (sh != 9 && sh != 12) throw new IOException("BROKEN"); size = 1 << sh;
        int n = d.getInt(44); if (n < 1 || n > b.length / size + 1) throw new IOException("BROKEN"); int per = size / 4; fat = new int[Math.min(n * per, b.length / size + 1)]; int s = d.getInt(68), k = 0;
        for (int i = 0; i < 109 && k < n; i++, k++) fatPart(k, d.getInt(76 + i * 4));
        for (int guard = 0; k < n && s >= 0 && guard++ < n; ) { int o = at(s); for (int i = 0; i < per - 1 && k < n; i++, k++) fatPart(k, d.getInt(o + i * 4)); s = d.getInt(o + size - 4); }
    }
    /** Where a sector is in the file. Refuses to leave the file, as broken ones would. */
    private int at(int s) throws IOException { long o = ((long) s + 1) * size; if (s < 0 || o >= d.capacity()) throw new IOException("BROKEN"); return (int) o; }
    /** Reads one part of the table that says which sector follows which. */
    private void fatPart(int k, int s) throws IOException { int o = at(s), per = size / 4; for (int i = 0; i < per && k * per + i < fat.length && o + i * 4 + 4 <= d.capacity(); i++) fat[k * per + i] = d.getInt(o + i * 4); }
    /** Collects the sectors that belong together. "guard" ends it when a broken file goes round in circles. */
    private byte[] chain(int s, long len) throws IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); int guard = 0;
        while (s >= 0 && o.size() < len && guard++ <= fat.length) { int a = at(s); o.write(d.array(), a, (int) Math.min(Math.min(size, d.capacity() - a), len - o.size())); s = s < fat.length ? fat[s] : -1; }
        return o.toByteArray();
    }
    /** Finds a named file in there; very small ones are kept in a different way. */
    private byte[] stream(String name) throws IOException {
        byte[] dir = chain(d.getInt(48), 1 << 20); ByteBuffer b = ByteBuffer.wrap(dir).order(ByteOrder.LITTLE_ENDIAN); byte[] mini = null; int[] mfat = null;
        for (int i = 0; i + 128 <= dir.length; i += 128) {
            int l = b.getShort(i + 64); if (l < 2 || l > 64 || !new String(dir, i, l - 2, "UTF-16LE").equals(name) || dir[i + 66] != 2) continue;
            int s = b.getInt(i + 116); long len = b.getInt(i + 120) & 0xFFFFFFFFL; if (len > Load.MOST) throw new IOException("TOO_BIG");
            if (len >= d.getInt(56)) return chain(s, len);
            byte[] f = chain(d.getInt(60), Load.MOST); mfat = new int[f.length / 4]; ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(mfat); mini = chain(b.getInt(116), Load.MOST);
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); int guard = 0; while (s >= 0 && o.size() < len && guard++ <= mfat.length && (s + 1) * 64 <= mini.length + 63) { o.write(mini, s * 64, (int) Math.min(Math.min(64, mini.length - s * 64), len - o.size())); s = s < mfat.length ? mfat[s] : -1; }
            return o.toByteArray();
        }
        return null;
    }
    /** Reads the text and its paragraphs. The text is in pieces, listed in a table. */
    static void read(byte[] file, Load.Out out) throws IOException {
        OldWord w = new OldWord(file); byte[] doc = w.stream("WordDocument"); if (doc == null) throw new IOException("UNKNOWN");       // an old Excel or PowerPoint file
        ByteBuffer d = ByteBuffer.wrap(doc).order(ByteOrder.LITTLE_ENDIAN); if (d.getShort(0) != (short) 0xA5EC) throw new IOException("UNKNOWN"); int flags = d.getShort(10); if ((flags & 0x100) != 0) throw new IOException("LOCKED");
        byte[] tab = w.stream((flags & 0x200) != 0 ? "1Table" : "0Table"); if (tab == null) throw new IOException("BROKEN"); ByteBuffer t = ByteBuffer.wrap(tab).order(ByteOrder.LITTLE_ENDIAN);
        int main = d.getInt(76), p = d.getInt(418), end = p + d.getInt(422); while (p < end && tab[p] == 1) p += 3 + t.getShort(p + 1); if (p >= end || tab[p] != 2) throw new IOException("BROKEN");
        int len = t.getInt(p + 1), n = (len - 4) / 12; p += 5; StringBuilder s = new StringBuilder(); if (n < 0 || p + len > tab.length) throw new IOException("BROKEN");
        for (int i = 0; i < n; i++) {
            int a = t.getInt(p + i * 4), b = Math.min(main, t.getInt(p + i * 4 + 4)), fc = t.getInt(p + (n + 1) * 4 + i * 8 + 2); if (b <= a) continue; boolean one = (fc & 0x40000000) != 0; fc &= 0x3FFFFFFF; if (one) fc /= 2; int bytes = (b - a) * (one ? 1 : 2);
            if (fc < 0 || fc + (long) bytes > doc.length) throw new IOException("BROKEN"); s.append(new String(doc, fc, bytes, one ? Charset.forName("windows-1252") : Charset.forName("UTF-16LE")));
        }
        StringBuilder q = new StringBuilder(); int field = 0; boolean shown = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 0x13) { field++; shown = false; } else if (c == 0x14) shown = true; else if (c == 0x15) { field = Math.max(0, field - 1); shown = true; }       // fields: the code is hidden, the result shown
            else if (!shown && c != '\r') continue;
            else if (c == '\r' || c == 0x0C) { out.add(new Block(q.toString())); q.setLength(0); } else if (c == 7) q.append('\t'); else if (c == 0x0B) q.append('\n'); else if (c == 0x1E) q.append('-'); else if (c >= ' ' || c == '\t') q.append(c);
        }
        if (q.length() > 0) out.add(new Block(q.toString()));
    }
}
