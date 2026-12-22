// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Something another app offers through Android's document system. */
final class Doc extends Node {
    private static final String[] COLS = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS};
    final Context c; final Uri uri; final Doc up; String mime = ""; int flags;
    /** A file of another app, reached through Android's document system. */
    private Doc(Context c, Uri uri, Doc up) { this.c = c; this.uri = uri; this.up = up; }

    /** Looks a document up by its address. */
    static Doc open(Context c, Uri uri) throws IOException {
        Doc d = new Doc(c, uri, null);
        try (Cursor q = query(c, uri)) { if (q == null || !q.moveToFirst()) throw new IOException("ENOENT"); d.read(q); }
        return d;
    }
    /** Asks the other app; whatever goes wrong over there becomes an ordinary file error. */
    private static Cursor query(Context c, Uri u) throws IOException {
        try { return c.getContentResolver().query(u, COLS, null, null, null); }
        catch (RuntimeException e) { throw new IOException(e.getMessage() == null ? "EACCES" : e.getMessage(), e); }
    }
    /** Takes name, kind, size, time and rights from the answer. */
    private void read(Cursor q) {
        name = q.getString(1) == null ? "?" : q.getString(1); mime = q.getString(2) == null ? "" : q.getString(2); dir = DIR.equals(mime);
        size = dir || q.isNull(3) ? -1 : q.getLong(3); time = q.getLong(4); flags = q.getInt(5);
    }
    /** What is in the folder. */
    @Override List<Node> list() throws IOException {
        List<Node> l = new ArrayList<>();
        try (Cursor q = query(c, DocumentsContract.buildChildDocumentsUri(uri.getAuthority(), DocumentsContract.getDocumentId(uri)))) {
            if (q == null) throw new IOException("EACCES");
            while (q.moveToNext()) { Doc d = new Doc(c, DocumentsContract.buildDocumentUri(uri.getAuthority(), q.getString(0)), this); d.read(q); l.add(d); }
        } catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
        return l;
    }
    /** Android's way to the other apps' data. */
    private ContentResolver cr() { return c.getContentResolver(); }
    /** Opens the document for reading. */
    @Override InputStream in() throws IOException {
        try { InputStream i = cr().openInputStream(uri); if (i == null) throw new IOException("EACCES"); return i; }
        catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
    }
    /** Lets the other app make a file or folder. It may pick another name than we asked for. */
    Doc make(String type, String n) throws IOException {
        try { Uri u = DocumentsContract.createDocument(cr(), uri, type, n); if (u == null) throw new IOException("EACCES"); Doc d = open(c, u); return d; }
        catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
    }
    /** Makes a new file and opens it for writing. */
    @Override OutputStream create(String n) throws IOException {
        Doc d = make(mime(n), n);
        try { OutputStream o = cr().openOutputStream(d.uri, "w"); if (o == null) throw new IOException("EACCES"); return o; }
        catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
    }
    /** Makes a folder in here. */
    @Override Node mkdir(String n) throws IOException { return make(DIR, n); }
    /** Deletes it; the other app removes folders with everything in them. */
    @Override void remove() throws IOException {
        try { if (!DocumentsContract.deleteDocument(cr(), uri)) throw new IOException("EACCES"); } catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
    }
    /** Gives it another name. Its address can change with that, so it is looked up again. */
    @Override Node rename(String to) throws IOException {
        try { Uri u = DocumentsContract.renameDocument(cr(), uri, to); return u == null ? this : open(c, u); } catch (RuntimeException e) { throw new IOException(e.getMessage(), e); }
    }
    /** The folder we came from; the document system itself can't say. */
    @Override Node parent() { return up; }
    /** Looks for a name in here. Upper and lower case count as the same, as on a memory card. */
    @Override Node child(String n) throws IOException { for (Node x : list()) if (x.name.equalsIgnoreCase(n)) return x; return null; }
    /** Its address, as there is no path. */
    @Override String path() { return uri.toString(); }
    /** Whether the other one is this or somewhere inside it. */
    @Override boolean holds(Node o) { for (Node x = o; x != null; x = x.parent()) if (same(x)) return true; return false; }
    /** What the other app says it allows. */
    @Override boolean canWrite() { return dir ? (flags & Document.FLAG_DIR_SUPPORTS_CREATE) != 0 : (flags & (Document.FLAG_SUPPORTS_WRITE | Document.FLAG_SUPPORTS_DELETE)) != 0; }
    /** The kind the other app gives, else the one that fits the name. */
    @Override String mime() { return mime.isEmpty() ? super.mime() : mime; }
}
