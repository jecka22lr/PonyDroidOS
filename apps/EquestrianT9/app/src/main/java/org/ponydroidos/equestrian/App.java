// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.equestrian;

import org.ponydroidos.look.PonyLook;

/** Dresses the settings in the theme; has to be known before the first screen is made. */
public class App extends android.app.Application {
	@Override public void onCreate() { super.onCreate(); PonyLook.install(this); }
}
