// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import org.ponydroidos.look.T9;
import android.os.Handler;
import android.view.ContextThemeWrapper;
import android.widget.ListView;
import android.widget.TextView;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

/** The system starts Phone without a screen while a home screen shows, so the first digit finds it ready. What the first screen needs is loaded then. */
public class PhoneApp extends org.ponydroidos.look.LookApp {
    static boolean shown;
    /** A moment after the start, when it wasn't for a screen, everything is made ready. */
    @Override public void onCreate() { super.onCreate(); new Handler(getMainLooper()).postDelayed(this::warm, 500); }
    /** Loads what the first screen needs, so it opens at once when a number is typed. */
    private void warm() {
        if (shown) return;
        try { ContextThemeWrapper c = new ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_DayNight); PonyLook k = new PonyLook(c); k.titleBar(); k.selector(); new KeyBar(c); new ListView(c); new TextView(c); Class.forName(Main.class.getName()); Class.forName(Calls.class.getName()); Class.forName(T9.class.getName()); }
        catch (ClassNotFoundException | RuntimeException e) { android.util.Log.w("PonyPhone", "warm", e); }
    }
}
