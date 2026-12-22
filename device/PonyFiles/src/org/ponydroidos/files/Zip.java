// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Looking into a .zip without unpacking it. Read only. */
final class Zip extends Node {
    private final ZipFile z; final Node file; private final Zip up; private ZipEntry e; private final TreeMap<String, Zip> kids = new TreeMap<>();
    /** A file or folder inside a zip. Looking only: nothing in here can be changed. */
    private Zip(ZipFile z, Node file, Zip up, String name, boolean dir) { this.z = z; this.file = file; this.up = up; this.name = name; this.dir = dir; }

    /** Opens a zip and sorts what is in it into folders. */
    static Zip open(Local l) throws IOException {
        ZipFile z;
        try { z = new ZipFile(new File(l.path())); } catch (IllegalArgumentException x) { z = new ZipFile(new File(l.path()), java.nio.charset.Charset.forName("Shift_JIS")); }   // names written by old Japanese Windows
        Zip root = new Zip(z, l, null, l.name, true); root.time = l.time;
        for (Enumeration<? extends ZipEntry> i = z.entries(); i.hasMoreElements(); ) {
            ZipEntry e = i.nextElement(); String[] p = parts(e.getName()); if (p == null) continue;
            Zip at = root;
            for (int k = 0; k < p.length; k++) {
                boolean last = k == p.length - 1; Zip n = at.kids.get(p[k]);
                if (n == null) { n = new Zip(z, l, at, p[k], !last || e.isDirectory()); n.time = e.getTime(); at.kids.put(p[k], n); }
                if (last && !e.isDirectory() && !n.dir) { n.e = e; n.size = e.getSize(); }
                at = n;
            }
        }
        return root;
    }
    /** The path inside an archive, or null when it tries to leave the folder it is unpacked to. */
    static String[] parts(String n) {
        List<String> l = new ArrayList<>();
        for (String s : n.replace('\\', '/').split("/")) {
            if (s.isEmpty() || s.equals(".")) continue;
            if (s.equals("..") || s.indexOf('\0') >= 0) return null;
            l.add(s);
        }
        return l.isEmpty() ? null : l.toArray(new String[0]);
    }
    /** Lets go of the zip file. */
    void close() { try { z.close(); } catch (IOException ignored) { } }
    /** The error for everything that would change the zip. */
    private static IOException no() { return new IOException("EROFS"); }
    /** What is in this folder of the zip. */
    @Override List<Node> list() { return new ArrayList<>(kids.values()); }
    /** Unpacks one file while it is being read. */
    @Override InputStream in() throws IOException { if (e == null) throw new IOException("ENOENT"); return z.getInputStream(e); }
    /** Not possible in a zip. */
    @Override OutputStream create(String n) throws IOException { throw no(); }
    /** Not possible in a zip. */
    @Override Node mkdir(String n) throws IOException { throw no(); }
    /** Not possible in a zip. */
    @Override void remove() throws IOException { throw no(); }
    /** Not possible in a zip. */
    @Override Node rename(String to) throws IOException { throw no(); }
    /** From the top of the zip, back goes to the folder the zip is in. */
    @Override Node parent() { return up == null ? file.parent() : up; }
    /** The file with this name in here, or null. */
    @Override Node child(String n) { return kids.get(n); }
    /** The zip's own path, a "!", then the way inside. */
    @Override String path() { return up == null ? file.path() + "!" : up.path() + "/" + name; }
    /** Never. */
    @Override boolean canWrite() { return false; }
}
