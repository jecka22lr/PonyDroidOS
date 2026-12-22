package org.ponydroidos.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.util.Log;
import android.widget.RemoteViews;

import java.util.Locale;

/** PonyDroidOS (K9y): the widgets of older Androids. The layout is named after the class. Nothing here keeps running: the home screen
 *  draws the clocks, SystemUI draws the power buttons (statusbar/PonyPower). */
public abstract class EraWidget extends AppWidgetProvider {
    /** The layout has the name of the class. */
    int layout(Context c) { return c.getResources().getIdentifier(getClass().getSimpleName().toLowerCase(Locale.ROOT), "layout", c.getPackageName()); }

    /** A clock; OK opens the alarms. */
    public abstract static class Clock extends EraWidget {
        /** Draws it. Android moves the hands by itself. */
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), layout(c));
            Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(ids, v);
        }
    }

    /** A search bar; OK opens our search. */
    public abstract static class Search extends EraWidget {
        /** Draws it. */
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), layout(c));
            Intent i = new Intent(c, SearchActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(ids, v);
        }
    }

    /** Only says which widgets exist; SystemUI fills them in and listens to the buttons. */
    public abstract static class Power extends EraWidget {
        static final String KEY = "pony_power_widgets";   // "1.6 ids;2.3 ids;4.0 ids", commas between ids

        /** Added or the phone started: tell the system. */
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { publish(c); }
        /** One was removed. */
        @Override public void onDeleted(Context c, int[] ids) { publish(c); }
        /** The last one was removed. */
        @Override public void onDisabled(Context c) { publish(c); }

        /** Writes down which power bars there are, for the part of the system that draws them. */
        private static void publish(Context c) {
            StringBuilder s = new StringBuilder();
            for (Class<?> k : new Class<?>[]{Power16.class, Power23.class, Power40.class}) {
                if (k != Power16.class) s.append(';');
                int n = 0;
                for (int id : AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, k))) s.append(n++ > 0 ? "," : "").append(id);
            }
            try { Settings.Secure.putString(c.getContentResolver(), KEY, s.toString()); }
            catch (SecurityException e) { Log.w("PonyPower", "can't tell SystemUI: " + e.getMessage()); }
        }
    }
}
