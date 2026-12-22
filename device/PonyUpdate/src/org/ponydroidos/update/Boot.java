package org.ponydroidos.update;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Makes sure the daily check is scheduled after a boot (or a flash). */
public class Boot extends BroadcastReceiver {
    /** After a start: make sure the daily look is planned. */
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) CheckJob.schedule(c);
    }
}
