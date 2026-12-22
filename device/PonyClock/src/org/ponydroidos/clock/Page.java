// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import android.view.KeyEvent;
import android.view.View;

import java.util.List;

/** One tab of the clock. Keys reach it after the screen took left, right, * and the held digits. */
abstract class Page {
    final Clock a;
    final Ui ui;
    View root;

    /** One of the four pages of the clock. */
    Page(Clock a) { this.a = a; this.ui = a.ui; }

    abstract View build();
    /** Data changed somewhere (another screen, a notification button, the time). */
    void reload() {}
    /** Called every second while the tab is up, more often when it returns a shorter wait. */
    long tick() { return 1000; }
    /** The page came on the screen. */
    void shown() {}
    /** A short press. OK, #, digits and CLR arrive here on release. */
    boolean key(int code) { return false; }
    /** Hold of OK, # or CLR. */
    boolean hold(int code) { return false; }
    /** The key line at the bottom. */
    abstract void keys();
    /** Entries of the * menu before Settings and Keys. */
    void menu(List<String> names, List<Runnable> acts) {}
    /** Text for the Keys help. */
    abstract String help();
    /** The tab gets the d-pad. */
    void focus() { root.requestFocus(); }

    /** Whether this is a number key. */
    static boolean digit(int code) { return code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9; }
}
