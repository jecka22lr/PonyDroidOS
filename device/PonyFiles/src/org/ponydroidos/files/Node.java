// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import android.webkit.MimeTypeMap;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

/** A file or folder, wherever it lives. Everything here can be slow: never on the screen's thread. */
abstract class Node {
    static final String DIR = "vnd.android.document/directory";
    String name = "";
    boolean dir, link;
    /** -1 = not known. */
    long size = -1, time;

    abstract List<Node> list() throws IOException;
    abstract InputStream in() throws IOException;
    /** A new file for writing. Fails when the name is taken: nothing is ever overwritten by accident. */
    abstract OutputStream create(String name) throws IOException;
    abstract Node mkdir(String name) throws IOException;
    /** This one only. A folder has to be empty, a link goes without what it points to. */
    abstract void remove() throws IOException;
    abstract Node rename(String to) throws IOException;
    abstract Node parent();
    /** What is called that in this folder, or null. */
    abstract Node child(String name) throws IOException;
    /** The same for the same place, for comparing. */
    abstract String path();
    /** Whether something can be changed or put here. */
    boolean canWrite() { return true; }
    /** Free bytes where this is, -1 = not known. */
    long free() { return -1; }
    /** Sets the time of the last change, where the place allows it. */
    void setTime(long t) { }

    /** The kind of file, as Android names it (image/jpeg and so on). */
    String mime() { return dir ? DIR : mime(name); }
    /** The kind that belongs to a file name; Android doesn't know Markdown, so that is added here. */
    static String mime(String name) {
        int i = name.lastIndexOf('.');
        String m = i < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(i + 1).toLowerCase(Locale.ROOT));
        if (m == null && name.toLowerCase(Locale.ROOT).matches(".*\\.(md|markdown)")) m = "text/markdown";
        return m == null ? "application/octet-stream" : m;
    }
    /** Two entries for one place? */
    boolean same(Node o) { return o != null && o.path().equals(path()); }
    /** Is o this folder, or somewhere in it? */
    boolean holds(Node o) { return o != null && (o.path() + "/").startsWith(path().endsWith("/") ? path() : path() + "/"); }

    /** Names Android's storage takes everywhere, the memory card included. */
    static boolean goodName(String n) {
        if (n == null || n.trim().isEmpty() || n.equals(".") || n.equals("..") || n.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 255) return false;
        for (int i = 0; i < n.length(); i++) if (n.charAt(i) < 32 || "/\\:*?\"<>|".indexOf(n.charAt(i)) >= 0) return false;
        return true;
    }
    /** "a.txt" and "a (2).txt": a name that is still free in the folder. */
    static String free(Node folder, String name, boolean dir) throws IOException {
        if (folder.child(name) == null) return name;
        int i = dir ? -1 : name.lastIndexOf('.');
        String a = i > 0 ? name.substring(0, i) : name, b = i > 0 ? name.substring(i) : "";
        for (int n = 2; ; n++) { String s = a + " (" + n + ")" + b; if (folder.child(s) == null) return s; }
    }
}
