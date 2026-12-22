// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/** Something in the phone's own storage or on the memory card. */
final class Local extends Node {
    final File f;
    /** Reads size, time and kind right away. A link counts as what it points to, but is remembered as a link. */
    Local(File f) {
        this.f = f; name = f.getName().isEmpty() ? f.getPath() : f.getName();
        try {
            BasicFileAttributes a = Files.readAttributes(f.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            link = a.isSymbolicLink();
            if (link) a = Files.readAttributes(f.toPath(), BasicFileAttributes.class);
            dir = a.isDirectory(); size = dir ? -1 : a.size(); time = a.lastModifiedTime().toMillis();
        } catch (IOException | RuntimeException e) { dir = f.isDirectory(); }
    }
    /** Also true for a link that leads nowhere, which File.exists() would miss. */
    static boolean exists(File f) { return Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS); }

    /** What is in the folder; null from Android means no access or no folder. */
    @Override List<Node> list() throws IOException {
        String[] n = f.list();
        if (n == null) throw new IOException(f.exists() ? "EACCES" : "ENOENT");
        List<Node> l = new ArrayList<>(n.length);
        for (String s : n) l.add(new Local(new File(f, s)));
        return l;
    }
    /** Opens the file for reading. */
    @Override InputStream in() throws IOException { return new FileInputStream(f); }
    /** Makes a new file. O_EXCL: fails when the name is taken, so nothing ever gets overwritten here. */
    @Override OutputStream create(String n) throws IOException {
        File t = new File(f, n);
        try { return new FileOutputStream(Os.open(t.getPath(), OsConstants.O_WRONLY | OsConstants.O_CREAT | OsConstants.O_EXCL, 0660)) {
            /** Makes sure everything is really on the storage before the file counts as done. */
            @Override public void close() throws IOException { try { getFD().sync(); } catch (IOException ignored) { } java.io.FileDescriptor d = getFD(); super.close(); try { if (d.valid()) Os.close(d); } catch (ErrnoException ignored) { } }
        }; }
        catch (ErrnoException e) { throw new IOException(OsConstants.errnoName(e.errno), e); }
    }
    /** Makes a folder in here. */
    @Override Node mkdir(String n) throws IOException {
        File t = new File(f, n);
        if (!t.mkdir()) throw new IOException(exists(t) ? "EEXIST" : "EACCES");
        return new Local(t);
    }
    /** Deletes a file or an empty folder, and says why when that fails (File.delete() doesn't). */
    @Override void remove() throws IOException {
        try { Os.remove(f.getPath()); } catch (ErrnoException e) { throw new IOException(OsConstants.errnoName(e.errno), e); }
    }
    /** Gives it another name, but never the name of something that is there. */
    @Override Node rename(String to) throws IOException {
        File t = new File(f.getParentFile(), to);
        // The storage doesn't tell upper and lower case apart: photo.jpg to Photo.jpg is the same file, not a clash
        if (exists(t) && !to.equalsIgnoreCase(name)) throw new IOException("EEXIST");
        move(f, t);
        return new Local(t);
    }
    /** Only inside one storage. The caller has made sure the name is free. */
    static void move(File a, File b) throws IOException {
        try { Os.rename(a.getPath(), b.getPath()); } catch (ErrnoException e) { throw new IOException(OsConstants.errnoName(e.errno), e); }
    }
    /** The folder it is in. */
    @Override Node parent() { File p = f.getParentFile(); return p == null ? null : new Local(p); }
    /** The file with this name in here, or null. */
    @Override Node child(String n) { File t = new File(f, n); return exists(t) ? new Local(t) : null; }
    /** Where it is, written out. */
    @Override String path() { return f.getPath(); }
    /** Whether Android lets us change it. */
    @Override boolean canWrite() { return f.canWrite(); }
    /** Free bytes on this storage. */
    @Override long free() { return f.getUsableSpace(); }
    /** Keeps the old date on copies. */
    @Override void setTime(long t) { if (t > 0) f.setLastModified(t); }
}
