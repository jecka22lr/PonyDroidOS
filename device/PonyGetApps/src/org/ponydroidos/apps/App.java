// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** One line of res/raw/apps.txt: package|name|what for|size in MB|added to the version number|SHA-256 of the signing certificate. */
final class App {
    final String id, name, what, signer; final int mb; final long add;
    /** One line of the list: package, name, what it does, size, when it was added, and the fingerprint of its maker. */
    private App(String[] f) { id = f[0]; name = f[1]; what = f[2]; mb = Integer.parseInt(f[3]); add = Long.parseLong(f[4]); signer = f[5].toLowerCase(java.util.Locale.ROOT); }

    /** An app without a fingerprint is left out: it could not be checked. */
    static List<App> all(Context c) {
        List<App> l = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getResources().openRawResource(R.raw.apps), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) { if (s.isEmpty() || s.startsWith("#")) continue; String[] f = s.split("\\|", -1); if (f.length == 6 && f[5].matches("[0-9a-fA-F]{64}") && f[0].matches("[A-Za-z0-9_.]+")) l.add(new App(f)); }
        } catch (IOException e) { throw new IllegalStateException(e); }
        return l;
    }
    /** Whether it is on the phone already. */
    static boolean installed(Context c, String id) { try { c.getPackageManager().getPackageInfo(id, 0); return true; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; } }
}
