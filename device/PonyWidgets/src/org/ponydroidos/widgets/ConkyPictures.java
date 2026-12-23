// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.FileNotFoundException;
import java.util.List;

/** Gives a widget's picture to the home screen. Only who was told its long random name gets it. */
public final class ConkyPictures extends ContentProvider {
    /** Nothing to prepare. */
    @Override public boolean onCreate() { return true; }
    /** Hands a widget's picture to the home screen, only for reading. */
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        List<String> p = u.getPathSegments(); if ("r".equals(mode) && p.size() == 2 && p.get(0).equals("art")) return ParcelFileDescriptor.open(Fetch.file(getContext(), p.get(1)), ParcelFileDescriptor.MODE_READ_ONLY); int id; try { id = Integer.parseInt(p.get(0)); } catch (RuntimeException e) { throw new FileNotFoundException(); }
        if (!"r".equals(mode) || p.size() != 2 || !p.get(1).equals(ConkyThemes.prefs(getContext()).getString("picture" + id, null))) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(ConkyThemes.picture(getContext(), id), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    /** Not offered. */
    @Override public Cursor query(Uri u, String[] a, String b, String[] c, String d) { return null; }
    /** Always a picture. */
    @Override public String getType(Uri u) { return "image/*"; }
    /** Not offered. */
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    /** Not offered. */
    @Override public int delete(Uri u, String a, String[] b) { return 0; }
    /** Not offered. */
    @Override public int update(Uri u, ContentValues v, String a, String[] b) { return 0; }
}
