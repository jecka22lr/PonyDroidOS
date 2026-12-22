// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Root;
import android.text.format.Formatter;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Where things can be: the first screen's rows. */
final class Place {
    /** Opens a place only when it is picked, as looking may take a while. */
    interface Opener { Node open() throws IOException; }
    static final String STORAGE = "com.android.externalstorage.documents";
    final String title, sub; final int icon; final Opener open;
    /** Another app to pick from, instead of a folder. */
    ResolveInfo app;
    /** A folder the person put here. */
    String favourite;
    /** A row on the first page: the phone, a card, a favourite or another app. */
    Place(String title, String sub, int icon, Opener open) { this.title = title; this.sub = sub; this.icon = icon; this.open = open; }

    /** The folder a storage is in. */
    static File dir(StorageVolume v) { return v.getDirectory(); }
    /** The phone's storage and the cards that are in. */
    private static List<StorageVolume> volumes(Context c) {
        List<StorageVolume> l = new ArrayList<>();
        for (StorageVolume v : c.getSystemService(StorageManager.class).getStorageVolumes()) if (Environment.MEDIA_MOUNTED.equals(v.getState()) && dir(v) != null) l.add(v);
        return l;
    }
    /** The top of a storage: there is nothing above it to go to. */
    static boolean top(Context c, Node n) {
        if (n instanceof Local) for (StorageVolume v : volumes(c)) if (dir(v).equals(((Local) n).f)) return true;
        return false;
    }
    /** Where a file is, in the words of the first screen: "Phone / Music". */
    static String say(Context c, Node n) {
        if (n instanceof Local) for (StorageVolume v : volumes(c)) {
            String d = dir(v).getPath(), p = n.path();
            if (p.equals(d) || p.startsWith(d + "/")) return (v.isPrimary() ? tr(R.string.phone) : v.getDescription(c)) + p.substring(d.length()).replace("/", " / ");
        }
        if (n instanceof Zip) { Node f = ((Zip) n).file; return say(c, f) + n.path().substring(f.path().length() + 1).replace("/", " / "); }
        if (!(n instanceof Doc)) return n.path().replace("!", "");
        String s = n.name; for (Node p = n.parent(); p != null; p = p.parent()) s = p.name + " / " + s; return s;
    }

    // ---- Android's own names for files, which the picker hands out

    /** The address other apps know a file by, for apps that ask us to pick one. */
    static Uri uri(Context c, Local n) {
        for (StorageVolume v : volumes(c)) {
            String d = dir(v).getPath(), p = n.path();
            if (!p.equals(d) && !p.startsWith(d + "/")) continue;
            String id = v.isPrimary() ? "primary" : v.getUuid(); if (id == null) return null;
            return DocumentsContract.buildDocumentUri(STORAGE, id + ":" + (p.length() > d.length() ? p.substring(d.length() + 1) : ""));
        }
        return null;
    }
    /** The other way round: from such an address to the file. */
    static Node node(Context c, Uri u) throws IOException {
        if (u == null) return null;
        String id = u.getPath() != null && u.getPath().startsWith("/root/") ? DocumentsContract.getRootId(u) + ":" : DocumentsContract.isTreeUri(u) && !u.getPath().contains("/document/") ? DocumentsContract.getTreeDocumentId(u) : DocumentsContract.getDocumentId(u);
        if (!STORAGE.equals(u.getAuthority())) {
            if (!u.getPath().startsWith("/root/")) return Doc.open(c, DocumentsContract.buildDocumentUri(u.getAuthority(), id));
            for (Place p : others(c, false)) if (p.favourite != null && p.favourite.equals(u.toString())) return p.open.open();
            return null;
        }
        int i = id.indexOf(':'); if (i < 0) return null;
        for (StorageVolume v : volumes(c)) if (id.substring(0, i).equals(v.isPrimary() ? "primary" : v.getUuid())) {
            File top = dir(v).getCanonicalFile(), f = new File(top, id.substring(i + 1)).getCanonicalFile();
            return (f.getPath() + "/").startsWith(top.getPath() + "/") && f.exists() ? new Local(f) : null;
        }
        return null;
    }

    // ---- the rows

    /** Slow: asks other apps. */
    static List<Object> all(Context c, boolean picking, boolean root, java.util.Collection<String> favourites) {
        List<Object> l = new ArrayList<>();
        for (StorageVolume v : volumes(c)) {
            File d = dir(v);
            l.add(new Place(v.isPrimary() ? tr(R.string.phone) : v.getDescription(c), tr(R.string.free_of, Formatter.formatShortFileSize(c, d.getUsableSpace()), Formatter.formatShortFileSize(c, d.getTotalSpace())),
                    v.isPrimary() ? R.drawable.ic_phone : R.drawable.ic_card, () -> new Local(d)));
        }
        for (String s : favourites) { File f = new File(s); if (f.isDirectory()) { Place p = new Place(f.getName(), say(c, new Local(f)), R.drawable.ic_star, () -> new Local(f)); p.favourite = s; l.add(p); } }
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        l.add(new Place(tr(R.string.downloads), "", R.drawable.ic_download, () -> { dl.mkdirs(); return new Local(dl); }));
        l.addAll(others(c, true));
        if (root && !picking) l.add(new Place(tr(R.string.whole_phone), tr(org.ponydroidos.files.Root.mayWrite ? R.string.whole_phone_write : R.string.whole_phone_look), R.drawable.ic_root, () -> new org.ponydroidos.files.Root("/")));
        return l;
    }

    /** Other apps that offer files, cloud storage for example. */
    private static List<Place> others(Context c, boolean show) {
        List<Place> l = new ArrayList<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentContentProviders(new Intent(DocumentsContract.PROVIDER_INTERFACE), 0)) {
            ProviderInfo p = r.providerInfo; String a = p.authority;
            if (a == null || !p.exported || !p.grantUriPermissions || !android.Manifest.permission.MANAGE_DOCUMENTS.equals(p.readPermission)) continue;
            if (a.equals(STORAGE) || a.equals("com.android.providers.downloads.documents") || a.equals("com.android.documentsui.archives")) continue;   // those are here already
            try (Cursor q = c.getContentResolver().query(DocumentsContract.buildRootsUri(a), new String[]{Root.COLUMN_ROOT_ID, Root.COLUMN_TITLE, Root.COLUMN_SUMMARY, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_FLAGS}, null, null, null)) {
                while (q != null && q.moveToNext()) {
                    if ((q.getInt(4) & Root.FLAG_EMPTY) != 0 && show) continue;
                    String doc = q.getString(3), title = q.getString(1); boolean media = a.equals("com.android.providers.media.documents");
                    if (doc == null || title == null) continue;
                    int icon = !media ? R.drawable.ic_app : doc.startsWith("image") ? R.drawable.ic_image : doc.startsWith("video") ? R.drawable.ic_video : doc.startsWith("audio") ? R.drawable.ic_audio : R.drawable.ic_text;
                    Place x = new Place(title, q.getString(2) == null ? "" : q.getString(2), icon, () -> { Doc d = Doc.open(c, DocumentsContract.buildDocumentUri(a, doc)); d.name = title; return d; });
                    if (!show) x.favourite = DocumentsContract.buildRootUri(a, q.getString(0)).toString();
                    l.add(x);
                }
            } catch (RuntimeException ignored) { }   // that app's problem, the others still show
        }
        return l;
    }
}
