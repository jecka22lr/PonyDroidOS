// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

/** For apps with the shared translations (Tr): their texts and the applied theme's look. */
public class LookApp extends org.ponydroidos.t.Tr {
    /** All an app needs to follow the theme. */
    @Override public void onCreate() { super.onCreate(); PonyLook.install(this); }
}
