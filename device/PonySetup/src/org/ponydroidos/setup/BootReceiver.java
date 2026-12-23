package org.ponydroidos.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** Phones that already have a default launcher never see the first-run home, so open Kisekae once after boot. */
public class BootReceiver extends BroadcastReceiver {
    /** K8h, once: lock icon off and a status bar size pair on. */
    static void k8hDefaults(Context c) {
        try {
            if (Settings.Global.getInt(c.getContentResolver(), "pony_k8h_defaults", 0) == 1) {
                Looks.applySbSize(c, Sys.overlays(), Settings.System.getString(c.getContentResolver(), "pony_sb_size") == null
                        ? "standard" : Settings.System.getString(c.getContentResolver(), "pony_sb_size"));
                return;
            }
            Settings.System.putInt(c.getContentResolver(), "lockscreen_lock_icon", 0);
            Looks.applySbSize(c, Sys.overlays(), "standard");
            Settings.System.putString(c.getContentResolver(), "pony_sb_size", "standard");
            Settings.Global.putInt(c.getContentResolver(), "pony_k8h_defaults", 1);
        } catch (Throwable ignored) { }
    }

    /** After every start: puts back what Android doesn't keep by itself, and opens Kisekae the first time. */
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        k8hDefaults(c);
        if (Looks.wantsFirstLook(c)) {   // K11g: a new phone, its theme isn't drawn yet
            final PendingResult wait = goAsync();
            final Context app = c.getApplicationContext();
            final java.util.concurrent.atomic.AtomicBoolean over = new java.util.concurrent.atomic.AtomicBoolean();
            final Runnable end = () -> { if (over.compareAndSet(false, true)) wait.finish(); };
            new Thread(() -> { try { new Looks(app).firstLook(); } finally { end.run(); } }, "first look").start();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(end, 8000);   // Android allows 10 s; the drawing goes on
        }
        try { Looks.applyControls(c); } catch (Throwable ignored) { }   // K9z: the first start after the update
        if (Settings.Global.getInt(c.getContentResolver(), SetupActivity.DONE, 0) == 1) {
            SetupActivity.disableFirstRun(c);
            return;
        }
        if (Settings.Secure.getInt(c.getContentResolver(), "user_setup_complete", 0) != 1) return;   // the setup wizard is still to come
        try {
            c.startActivity(new Intent(c, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) { }
    }
}
