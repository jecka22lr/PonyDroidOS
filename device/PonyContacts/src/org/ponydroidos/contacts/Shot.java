// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.contacts;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** The one file the camera may write a contact's picture to. */
public class Shot extends ContentProvider {
    static final Uri URI = Uri.parse("content://org.ponydroidos.contacts.shot/picture.jpg");
    /** Where the camera puts the picture. */
    static File file(Context c) { return new File(c.getCacheDir(), "picture.jpg"); }
    /** Nothing to prepare. */
    @Override public boolean onCreate() { return true; }
    /** Lets the camera write that one file and nothing else. */
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException { if (!URI.equals(u)) throw new FileNotFoundException(); return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.parseMode(mode)); }
    /** Always a photo. */
    @Override public String getType(Uri u) { return "image/jpeg"; }
    /** Not offered. */
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    /** Not offered. */
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    /** Not offered. */
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    /** Not offered. */
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
