// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.atomic.AtomicBoolean;

/** Gives a phone without a theme we know the first one. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        PendingResult wait = goAsync(); Context app = c.getApplicationContext(); AtomicBoolean over = new AtomicBoolean(); Runnable end = () -> { if (over.compareAndSet(false, true)) wait.finish(); };
        new Thread(() -> { try { Look.standby(app); if (Look.wanted(app)) Look.first(app); else Look.guide(app, new org.ponydroidos.look.PonyLook(app)); Look.folder(app); } finally { end.run(); } }, "first look").start();
        new Handler(Looper.getMainLooper()).postDelayed(end, 8000);   // Android allows 10 s; the work goes on
    }
}
