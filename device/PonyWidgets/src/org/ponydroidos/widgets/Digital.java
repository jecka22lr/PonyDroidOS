// SPDX-License-Identifier: GPL-3.0-or-later
package org.ponydroidos.widgets;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

/** PonyDroidOS (K10q): digital clock with the date and the next alarm. The home screen moves the time and the date by itself;
 *  this only runs when the alarm, the language or the time settings change. */
public class Digital extends EraWidget {
    /** The time, language or zone changed: draw again. */
    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(i.getAction())) return;
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Digital.class));
        if (ids.length > 0) onUpdate(c, m, ids);
    }

    /** Draws it, with the date in the order of the phone's language. */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout(c));
        Locale l = Locale.getDefault();
        String day = DateFormat.getBestDateTimePattern(l, "EEEdMMM");
        v.setCharSequence(R.id.date, "setFormat12Hour", day);
        v.setCharSequence(R.id.date, "setFormat24Hour", day);
        AlarmManager.AlarmClockInfo a = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        v.setViewVisibility(R.id.alarm, a == null ? View.GONE : View.VISIBLE);
        if (a != null) v.setTextViewText(R.id.alarm, DateFormat.format(DateFormat.getBestDateTimePattern(l, DateFormat.is24HourFormat(c) ? "EHmm" : "Ehmma"), a.getTriggerTime()));
        Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);
    }
}
