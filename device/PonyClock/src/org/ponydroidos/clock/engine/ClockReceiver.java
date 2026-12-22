// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock.engine;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Timer ends and the buttons of the timer and stopwatch notifications. Not exported: only our own PendingIntents reach it. */
public final class ClockReceiver extends BroadcastReceiver {
    /** A timer ended, a button in a notification was pressed, or the phone started. */
    @Override public void onReceive(Context c, Intent i) {
        Prefs.init(c);
        String a = i.getAction();
        int id = i.getIntExtra(Timers.EXTRA_ID, -1);
        if (a == null) return;
        switch (a) {
            case Timers.ACTION_EXPIRED: Timers.expire(c, id); break;
            case Timers.ACTION_TOGGLE: Timers.toggle(c, id); break;
            case Timers.ACTION_RESET: Timers.reset(c, id); break;
            case Timers.ACTION_MINUTE: Timers.addMinute(c, id); break;
            case Timers.ACTION_STOP_ALL: Timers.stopAllExpired(c); break;
            case Stopwatch.ACTION_TOGGLE: Stopwatch.toggle(c); break;
            case Stopwatch.ACTION_LAP: Stopwatch.lap(c); break;
            case Stopwatch.ACTION_RESET: Stopwatch.reset(c); break;
        }
        c.sendBroadcast(new Intent(org.ponydroidos.clock.Clock.ACTION_CHANGED).setPackage(c.getPackageName()));
    }
}
