// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** One piece of work: copy, move, delete, pack or unpack. No Android screens in here, so it can be tested on its own.
 *  Rules: nothing is overwritten unless clash says so; a moved file goes only after its copy is complete; what gets stopped leaves no half files. */
final class Job implements Runnable {
    static final int COPY = 0, MOVE = 1, DELETE = 2, PACK = 3, UNPACK = 4;
    static final int KEEP = 0, REPLACE = 1, SKIP = 2;
    /** 7-Zip looks for its library next to the name it was started with, and crDroid keeps the two apart. Two links bring them together. */
    static File home;
    /** 7-Zip looks for its library beside itself, so both get a link in our own folder. */
    static String seven() throws IOException {
        File x = new File(home, "7z"), l = new File(home, "7z.so");
        try {
            if (!Local.exists(x)) android.system.Os.symlink("/system/xbin/7z", x.getPath());
            if (!Local.exists(l)) android.system.Os.symlink("/system/lib64/lib7z.so", l.getPath());
        } catch (android.system.ErrnoException e) { throw new IOException("BROKEN", e); }
        return x.getPath();
    }
    /** Thrown when the user presses Stop. */
    static final class Stopped extends IOException { }

    final int kind; final List<Node> what; final Node to; final String name;
    int clash = KEEP;
    volatile boolean stop, over;
    volatile long done, total; volatile int files, count; volatile String now = "";
    /** "name: reason" */
    final List<String> failed = new ArrayList<>();
    int skipped;
    /** What it made in the target folder, to put the marker on. */
    volatile String made;
    private final byte[] buf = new byte[256 * 1024];

    /** One piece of work: what to do, with which files, and where to. */
    Job(int kind, List<Node> what, Node to, String name) { this.kind = kind; this.what = what; this.to = to; this.name = name; }

    /** Names that are already taken in the target. */
    List<String> clashes() throws IOException {
        List<String> l = new ArrayList<>();
        for (Node n : what) { Node t = to.child(safe(n.name)); if (t != null && !t.same(n)) l.add(n.name); }
        return l;
    }

    @Override public void run() {
        try {
            for (Node n : what) if (to != null && kind <= MOVE && n.dir && n.holds(to)) throw new IOException("INTO_ITSELF");
            if (kind == UNPACK) { unpack(); return; }
            for (Node n : what) count(n);
            if (kind != DELETE && kind != MOVE) room();
            if (kind == PACK) { pack(); return; }
            for (Node n : what) { if (kind == DELETE) delete(n); else copy(n, to, kind == MOVE); }
        } catch (Stopped e) {
            // said by the screen
        } catch (IOException | RuntimeException e) {
            failed.add(why(e));
        } finally { over = true; now = ""; }
    }
    /** Stops before starting when the space won't be enough. */
    private void room() throws IOException { long f = to.free(); if (f >= 0 && total > f) throw new IOException("ENOSPC"); }
    /** Called often, so Stop works at once. */
    private void check() throws Stopped { if (stop) throw new Stopped(); }
    /** The reason of an error in one word (EACCES, ENOSPC), which Say turns into a sentence. */
    static String why(Throwable e) { String s = e.getMessage(); return s == null ? e.getClass().getSimpleName() : s; }
    /** Whether the storage is full: then it makes no sense to try the rest. */
    private static boolean full(Throwable e) { String s = why(e); return s.contains("ENOSPC") || s.contains("No space"); }
    /** Takes out what can't be in a file name. */
    static String safe(String n) { return n.replace('/', '_').replace('\0', '_'); }

    /** Counts files and bytes first, so there is something to show a percentage of. */
    private void count(Node n) throws Stopped {
        check(); count++;
        if (!n.dir) { total += Math.max(0, n.size); return; }
        if (n.link || kind == DELETE && n instanceof Doc) return;
        try { for (Node x : n.list()) count(x); } catch (Stopped e) { throw e; } catch (IOException ignored) { }   // reported when it gets there
    }

    // ---- delete

    /** Deletes from the inside out. True when everything is gone. */
    private boolean delete(Node n) throws IOException {
        check(); now = n.name;
        try {
            boolean all = true;
            if (n.dir && !n.link && !(n instanceof Doc)) for (Node x : n.list()) all &= delete(x);   // other apps' folders go in one piece
            if (all) n.remove();
            files++; done += Math.max(0, n.size);
            return all;
        } catch (Stopped e) { throw e; } catch (IOException e) { failed.add(n.name + ": " + why(e)); return false; }
    }

    // ---- copy and move

    /** True when all of it arrived. */
    private boolean copy(Node a, Node folder, boolean move) throws IOException {
        check(); now = a.name;
        try {
            String n = safe(a.name); Node t = folder.child(n); boolean replace = false;
            if (t != null) {
                if (t.same(a)) { if (move) return true; n = Node.free(folder, n, a.dir); t = null; }
                else if (a.dir && t.dir && clash != KEEP) { /* into the folder that is there */ }
                else if (clash == SKIP) { skipped++; return false; }
                else if (clash == KEEP) { n = Node.free(folder, n, a.dir); t = null; }
                else if (a.dir != t.dir) throw new IOException("EEXIST");
                else replace = true;
            }
            if (folder == to) made = n;
            if (move && a instanceof Local && folder instanceof Local && (t == null || replace)) {
                try { Local.move(((Local) a).f, new File(((Local) folder).f, n)); files++; done += Math.max(0, a.size); return true; }
                catch (IOException e) { if (!why(e).contains("EXDEV")) throw e; }   // another storage: copy, then delete
            }
            if (a.dir) {
                if (a.link) throw new IOException("LINK");   // could lead in circles
                Node d = t != null ? t : folder.mkdir(n); boolean all = true;
                for (Node x : a.list()) all &= copy(x, d, move);
                d.setTime(a.time); files++;
                if (move && all) a.remove();
                return all;
            }
            file(a, folder, n, replace ? t : null);
            files++;
            if (move) a.remove();
            return true;
        } catch (Stopped e) { throw e; } catch (IOException e) {
            if (full(e)) throw new IOException("ENOSPC", e);   // no point in going on
            failed.add(a.name + ": " + why(e)); return false;
        }
    }

    /** Copies one file. */
    private void file(Node a, Node folder, String n, Node old) throws IOException {
        // Written under a name of its own first: what is there stays whole until the new one is complete.
        // Other apps' storage may choose names itself, so there a new file gets its real name at once.
        boolean direct = folder instanceof Doc && old == null;
        String part = direct ? n : ".pony-" + Long.toHexString(System.nanoTime()) + ".part"; long before = done; boolean ok = false;
        try {
            long got = 0; int k;
            try (InputStream i = a.in(); OutputStream o = folder.create(part)) {
                while ((k = i.read(buf)) > 0) { check(); o.write(buf, 0, k); got += k; done += k; }
            }
            if (a.size >= 0 && got < a.size) throw new IOException("SHORT");
            Node p = direct ? null : folder.child(part);
            if (p != null) {
                p.setTime(a.time);
                if (folder instanceof Local) {
                    File f = new File(((Local) folder).f, n);
                    if (old == null && Local.exists(f)) throw new IOException("EEXIST");
                    Local.move(((Local) p).f, f);
                } else { if (old != null) old.remove(); p.rename(n); }
            } else if (!direct) throw new IOException("ENOENT");
            ok = true;
        } finally {
            if (!ok) { done = before; try { Node p = folder.child(part); if (p != null && (!direct || !p.same(a))) p.remove(); } catch (IOException ignored) { } }
        }
    }

    // ---- archives

    /** Packs everything into a new zip, which gets its real name only when it is complete. */
    private void pack() throws IOException {
        String n = Node.free(to, name, false), part = ".pony-" + Long.toHexString(System.nanoTime()) + ".part"; boolean ok = false;
        try {
            try (ZipOutputStream z = new ZipOutputStream(to.create(part))) { z.setLevel(Deflater.BEST_SPEED); for (Node x : what) add(z, x, ""); }
            Node p = to.child(part); if (p == null) throw new IOException("ENOENT");
            p.rename(n); made = n; ok = true;
        } finally { if (!ok) { Node p = to.child(part); if (p != null) p.remove(); } }
    }
    /** Adds a file, or a folder with everything in it. */
    private void add(ZipOutputStream z, Node n, String at) throws IOException {
        check(); now = n.name; files++;
        if (n.dir) {
            if (n.link) { failed.add(n.name + ": LINK"); return; }
            ZipEntry e = new ZipEntry(at + n.name + "/"); e.setTime(n.time); z.putNextEntry(e); z.closeEntry();
            for (Node x : n.list()) add(z, x, at + n.name + "/");
            return;
        }
        InputStream i;
        try { i = n.in(); } catch (IOException e) { failed.add(n.name + ": " + why(e)); return; }
        try (InputStream in = new BufferedInputStream(i)) {
            ZipEntry e = new ZipEntry(at + n.name); e.setTime(n.time); z.putNextEntry(e); int k;
            while ((k = in.read(buf)) > 0) { check(); z.write(buf, 0, k); done += k; }
            z.closeEntry();
        }
    }

    /** These are all zips under another name and can be opened like folders. */
    static boolean isZip(String n) { n = n.toLowerCase(java.util.Locale.ROOT); return n.endsWith(".zip") || n.endsWith(".jar") || n.endsWith(".apk") || n.endsWith(".cbz") || n.endsWith(".epub"); }
    /** These can be unpacked. */
    static boolean isArchive(String n) { return n.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(zip|cbz|7z|rar|cbr|tar|gz|tgz|bz2|tbz2|xz|txz|iso|cab|lzh|lha)"); }

    /** Into a new folder named after the archive, so nothing gets mixed up. */
    private void unpack() throws IOException {
        Local a = (Local) what.get(0); String n = a.name; int i = n.lastIndexOf('.'); if (i > 0) n = n.substring(0, i); if (n.endsWith(".tar")) n = n.substring(0, n.length() - 4);
        n = Node.free(to, n, true); Local d = (Local) to.mkdir(n); made = n; boolean ok = false;
        try {
            if (isZip(a.name)) {
                Zip z = Zip.open(a);
                try { for (Node x : z.list()) count(x); room(); for (Node x : z.list()) copy(x, d, false); } finally { z.close(); }
            } else {
                seven(a, d);
                List<Node> l = d.list();                                  // .tar.gz and the like: the .tar was only the wrapping
                if (l.size() == 1 && !l.get(0).dir && l.get(0).name.endsWith(".tar")) { seven((Local) l.get(0), d); l.get(0).remove(); }
            }
            ok = true;
        } finally { if (!ok) { stop = false; delete(d); } }
    }
    /** Hands everything that isn't a plain zip to 7-Zip. */
    private void seven(Local a, Local d) throws IOException {
        now = a.name; total = 0;
        Process p = new ProcessBuilder(seven(), "x", "-y", "-bso0", "-bsp0", "-p", "-snl-", "-o" + d.path(), "--", a.path()).redirectErrorStream(true).start();
        try {
            p.getOutputStream().close(); StringBuilder s = new StringBuilder(); byte[] b = new byte[512];
            InputStream in = p.getInputStream();
            while (true) {
                check();
                while (in.available() > 0) { int k = in.read(b); if (k > 0 && s.length() < 4000) s.append(new String(b, 0, k)); }
                try { if (p.waitFor(150, java.util.concurrent.TimeUnit.MILLISECONDS)) break; } catch (InterruptedException e) { throw new Stopped(); }
            }
            if (p.exitValue() != 0) throw new IOException(s.toString().contains("password") ? "PASSWORD" : s.toString().contains("No space") ? "ENOSPC" : "BROKEN");
        } finally { p.destroy(); }
        links(d);
    }
    /** Links out of an unpacked archive could point anywhere, so they go. */
    private void links(Node d) throws IOException {
        for (Node x : d.list()) if (x.link) { x.remove(); failed.add(x.name + ": LINK"); } else if (x.dir) links(x);
    }
}
