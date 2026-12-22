package org.ponydroidos.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;

/** PonyDroidOS (K9v): the system monitor widget's provider. It only says which widgets exist (a secure setting);
 *  SystemUI, which always runs anyway, draws them every 5 s while the screen is on (statusbar/PonyMonitor). Before,
 *  every refresh started this app again (~15 MB, about twice a minute). */
public abstract class Monitor extends AppWidgetProvider {
    static final String KEY = "pony_monitor_widgets";   // "dark ids;light ids", commas between ids

    /** Added or the phone started: tell the system. */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { publish(c); }
    /** The first one was added. */
    @Override public void onEnabled(Context c) { publish(c); }
    /** One was removed. */
    @Override public void onDeleted(Context c, int[] ids) { publish(c); }
    /** The last one was removed. */
    @Override public void onDisabled(Context c) { publish(c); }

    /** Writes down which widgets there are, so the system only measures while there is one. */
    private static void publish(Context c) {
        try {
            Settings.Secure.putString(c.getContentResolver(), KEY, ids(c, MonitorDark.class) + ";" + ids(c, MonitorLight.class));
        } catch (SecurityException e) { android.util.Log.w("PonyMonitor", "can't tell SystemUI: " + e.getMessage()); }
    }

    /** The numbers of all widgets of a kind. */
    private static String ids(Context c, Class<?> k) {
        StringBuilder s = new StringBuilder();
        for (int id : AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, k))) {
            if (s.length() > 0) s.append(',');
            s.append(id);
        }
        return s.toString();
    }
}
