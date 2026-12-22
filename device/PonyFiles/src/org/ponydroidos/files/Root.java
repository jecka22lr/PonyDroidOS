// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import java.io.BufferedReader;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The rest of the phone, for people who rooted it. Goes through their own su, so their root app asks and decides. Off unless switched on in the settings. */
final class Root extends Node {
    /** Second switch in the settings: without it, looking only. */
    static volatile boolean mayWrite;
    static String su = "su";
    /** Hardware, the modem's own data (IMEI) and the keys that lock everything: never written, whatever the switch says. */
    private static final String[] OFF_LIMITS = {"/dev", "/proc", "/sys", "/persist", "/mnt/vendor", "/firmware", "/vendor/firmware_mnt", "/data/misc/keystore", "/data/misc/vold", "/metadata"};
    /** Not even read: copying them somewhere else would hand them out. */
    private static final String[] SECRET = {"/data/misc/keystore", "/data/misc/vold", "/dev/block", "/mnt/vendor/persist", "/persist"};
    final String path;

    /** A place only root can reach. */
    Root(String path) { this.path = path; name = path.equals("/") ? "/" : path.substring(path.lastIndexOf('/') + 1); dir = true; }
    /** Whether a path is one of the listed ones or below it. */
    private static boolean in(String p, String[] l) { for (String s : l) if (p.equals(s) || p.startsWith(s + "/")) return true; return false; }
    /** Links could lead around the list, so the real place counts. */
    private static void check(String p, boolean write) throws IOException {
        if (write && !mayWrite) throw new IOException("ROOT_READ_ONLY");
        int i = p.lastIndexOf('/'); String real = i <= 0 ? p : run("cd " + q(p.substring(0, i)) + " && pwd -P").trim() + p.substring(i);
        real = real.replace("//", "/");
        if (in(real, write ? OFF_LIMITS : SECRET) || in(p, write ? OFF_LIMITS : SECRET) || write && (real.equals("/") || real.lastIndexOf('/') == 0)) throw new IOException("ROOT_OFF_LIMITS");
    }
    /** Quotes a name for the shell, whatever characters are in it. */
    static String q(String s) { return "'" + s.replace("'", "'\\''") + "'"; }
    /** Everything a command printed. */
    private static String text(InputStream i) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(i, "UTF-8")); StringBuilder b = new StringBuilder(); char[] c = new char[8192]; int n;
        while ((n = r.read(c)) > 0) b.append(c, 0, n);
        return b.toString();
    }
    static String run(String cmd) throws IOException {
        Process p = new ProcessBuilder(su, "-c", cmd).redirectErrorStream(false).start();
        try {
            p.getOutputStream().close();
            String o = text(p.getInputStream()), e = text(p.getErrorStream()); int r = p.waitFor();
            if (r != 0) throw new IOException(e.trim().isEmpty() ? "EACCES" : e.trim().split("\n")[0]);
            return o;
        } catch (InterruptedException e) { throw new IOException("EINTR"); } finally { p.destroy(); }
    }
    static boolean works() { try { return run("id -u").trim().equals("0"); } catch (IOException e) { return false; } }

    /** The path of a name in here. */
    private String at(String n) { return path.endsWith("/") ? path + n : path + "/" + n; }
    /** Lists the folder with one shell command, since starting root for each file would take ages. */
    @Override List<Node> list() throws IOException {
        check(at("x"), false);
        // One stat for all of them; the second half names the folders, links to folders included
        String o = run("cd " + q(path) + " || exit 1; ls -A >/dev/null || exit 1; stat -c '%f %s %Y %n' -- .[!.]* ..?* * 2>/dev/null; echo ///; for f in .[!.]*/ ..?*/ */; do echo \"$f\"; done; exit 0");
        String[] half = o.split("(?m)^///$", 2); Set<String> dirs = new HashSet<>();
        if (half.length > 1) for (String s : half[1].split("\n")) if (s.endsWith("/")) dirs.add(s.substring(0, s.length() - 1));
        List<Node> l = new ArrayList<>();
        for (String s : half[0].split("\n")) {
            String[] w = s.split(" ", 4);
            if (w.length < 4 || !w[0].matches("[0-9a-f]+") || !w[1].matches("\\d+")) continue;
            Root r = new Root(at(w[3])); int m = Integer.parseInt(w[0], 16) & 0xF000;
            r.link = m == 0xA000; r.dir = dirs.contains(w[3]); r.size = r.dir ? -1 : Long.parseLong(w[1]);
            try { r.time = Long.parseLong(w[2]) * 1000; } catch (NumberFormatException ignored) { }
            l.add(r);
        }
        return l;
    }
    /** Reads the file through a root shell. */
    @Override InputStream in() throws IOException {
        check(path, false);
        Process p = new ProcessBuilder(su, "-c", "cat " + q(path)).start(); p.getOutputStream().close();
        return new FilterInputStream(p.getInputStream()) {
            private boolean end;
            /** At the end of the file: did the command go well, or did it just stop early? */
            private int end(int n) throws IOException {
                if (n >= 0 || end) return n;
                end = true;
                try { if (p.waitFor() != 0) throw new IOException("EACCES"); } catch (InterruptedException e) { throw new IOException("EINTR"); }
                return n;
            }
            /** One byte. */
            @Override public int read() throws IOException { return end(super.read()); }
            /** A block of bytes. */
            @Override public int read(byte[] b, int o, int l) throws IOException { return end(super.read(b, o, l)); }
            /** Also ends the command when only a part was read. */
            @Override public void close() throws IOException { super.close(); p.destroy(); }
        };
    }
    /** Writes a new file through a root shell; "set -C" makes the shell refuse names that are taken. */
    @Override OutputStream create(String n) throws IOException {
        String t = at(n); check(t, true);
        if (child(n) != null) throw new IOException("EEXIST");
        Process p = new ProcessBuilder(su, "-c", "set -C; cat > " + q(t)).start();
        return new FilterOutputStream(p.getOutputStream()) {
            private boolean done;
            /** In blocks; the standard way would go byte by byte. */
            @Override public void write(byte[] b, int o, int l) throws IOException { out.write(b, o, l); }
            /** Waits for the command and reports when it failed. */
            @Override public void close() throws IOException {
                if (done) return;
                done = true;
                try { super.close(); if (p.waitFor() != 0) throw new IOException("EACCES"); } catch (InterruptedException e) { throw new IOException("EINTR"); }
            }
        };
    }
    @Override Node mkdir(String n) throws IOException { check(at(n), true); run("mkdir " + q(at(n))); return new Root(at(n)); }
    @Override void remove() throws IOException { check(path, true); run(dir && !link ? "rmdir " + q(path) : "rm " + q(path)); }
    /** Gives it another name, never the name of something that is there. */
    @Override Node rename(String to) throws IOException {
        Root p = (Root) parent(); String t = p.at(to);
        check(path, true); check(t, true);
        if (p.child(to) != null) throw new IOException("EEXIST");
        run("mv -n " + q(path) + " " + q(t));
        Root r = new Root(t); r.dir = dir; return r;
    }
    /** The folder it is in. */
    @Override Node parent() { if (path.equals("/")) return null; int i = path.lastIndexOf('/'); return new Root(i <= 0 ? "/" : path.substring(0, i)); }
    /** The file with this name in here, or null. */
    @Override Node child(String n) throws IOException {
        String s = run("f=" + q(at(n)) + "; if [ -d \"$f\" ]; then echo d; elif [ -e \"$f\" ] || [ -L \"$f\" ]; then echo f; fi").trim();
        if (s.isEmpty()) return null;
        Root r = new Root(at(n)); r.dir = s.equals("d"); return r;
    }
    /** Where it is, written out. */
    @Override String path() { return path; }
    /** Only when changing things as root is switched on in the settings. */
    @Override boolean canWrite() { return mayWrite; }
}
