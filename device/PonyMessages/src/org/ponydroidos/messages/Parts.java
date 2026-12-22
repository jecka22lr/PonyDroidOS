// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** Hands picture messages to the phone's service and takes them back, and gives the camera a file to write to. */
public class Parts extends ContentProvider {
    private static final String BASE = "content://org.ponydroidos.messages.parts/";
    /** Where messages wait to be sent or read. */
    static File dir(Context c) { File d = new File(c.getCacheDir(), "mms"); d.mkdirs(); return d; }
    /** A new file there; files older than a day are cleaned up. */
    static File fresh(Context c) { for (File f : dir(c).listFiles()) if (f.lastModified() < System.currentTimeMillis() - 86400000L) f.delete(); return new File(dir(c), java.util.UUID.randomUUID() + ".pdu"); }
    /** A file there. Only the last part of the name counts, so nobody can ask for another place. */
    static File file(Context c, String name) { return new File(dir(c), new File(name).getName()); }
    /** Its address, for Android. */
    static Uri uri(File f) { return Uri.parse(BASE + f.getName()); }
    /** Nothing to prepare. */
    @Override public boolean onCreate() { return true; }
    /** Opens one of these files. */
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException { return ParcelFileDescriptor.open(file(getContext(), u.getLastPathSegment()), ParcelFileDescriptor.parseMode(mode)); }
    /** The kind of file. */
    @Override public String getType(Uri u) { return u.getPath().endsWith(".jpg") ? "image/jpeg" : "application/octet-stream"; }
    /** Not offered. */
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    /** Not offered. */
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    /** Not offered. */
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    /** Not offered. */
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
