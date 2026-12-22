package org.ponydroidos.outerlab;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts Outer Lab after the phone started. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) OuterService.start(c);
    }
}
