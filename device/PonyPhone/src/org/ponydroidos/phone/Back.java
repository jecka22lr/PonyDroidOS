// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.telecom.TelecomManager;

/** The buttons under a missed call: both mean it has been seen. */
public class Back extends Activity {
    /** Calls back from the notification: takes the notification away, then calls. Shows nothing itself. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Uri u = getIntent().getData(); Missed.clear(this); new Thread(() -> { try { Calls.seen(getApplicationContext()); } catch (RuntimeException ignored) { } }).start(); try { getSystemService(TelecomManager.class).cancelMissedCallsNotification(); } catch (RuntimeException ignored) { }
        if (b == null && u != null) { if ("tel".equals(u.getScheme())) Dial.call(this, u.getSchemeSpecificPart()); else try { startActivity(new Intent(Intent.ACTION_SENDTO, u)); } catch (ActivityNotFoundException ignored) { } } finish();
    }
}
