package org.ponydroidos.update;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Makes sure the daily check is scheduled after a boot (or a flash). */
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { CheckJob.schedule(c); }
}
