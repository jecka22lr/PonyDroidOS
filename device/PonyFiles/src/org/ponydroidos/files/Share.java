// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hands single files to other apps: only those that were opened or shared from here, for as long as this app lives. */
public class Share extends ContentProvider {
    private static final Map<String, File> out = new HashMap<>();
    /** An address for a file that says nothing about where it is. The same file always gets the same one. */
    static Uri uri(Context c, File f) {
        synchronized (out) {
            for (Map.Entry<String, File> e : out.entrySet()) if (e.getValue().equals(f)) return make(e.getKey(), f);
            String k = UUID.randomUUID().toString(); out.put(k, f); return make(k, f);
        }
    }
    /** Puts the address together; the name is at the end because some apps read it from there. */
    private static Uri make(String k, File f) { return new Uri.Builder().scheme("content").authority("org.ponydroidos.files.share").appendPath(k).appendPath(f.getName()).build(); }
    /** The file behind an address, only if we gave that address out. */
    private static File file(Uri u) { synchronized (out) { return u.getPathSegments().isEmpty() ? null : out.get(u.getPathSegments().get(0)); } }

    /** Nothing to prepare. */
    @Override public boolean onCreate() { return true; }
    /** The kind of file. */
    @Override public String getType(Uri u) { File f = file(u); return f == null ? null : Node.mime(f.getName()); }
    /** Opens the file for the app that got it. */
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        File f = file(u); if (f == null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }
    /** Name and size, which is all that other apps may ask. */
    @Override public Cursor query(Uri u, String[] cols, String s, String[] a, String o) {
        File f = file(u); if (f == null) return null;
        if (cols == null) cols = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1); Object[] r = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) r[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? f.getName() : OpenableColumns.SIZE.equals(cols[i]) ? f.length() : "_data".equals(cols[i]) ? null : null;
        c.addRow(r); return c;
    }
    /** Not offered. */
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    /** Not offered. */
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    /** Not offered. */
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
