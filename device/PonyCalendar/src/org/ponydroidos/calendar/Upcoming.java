// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.calendar;

import static org.ponydroidos.t.Tr.tr;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.util.ArrayList;

/** The home screen widget: today's date and the next events, as many as fit. Redrawn when the calendar changes, when a shown
 *  event ends and at midnight, nothing in between. */
public class Upcoming extends AppWidgetProvider {
    private static final String TURN = "org.ponydroidos.calendar.WIDGET";
    private static final int DAYS = 30, MAX = 8;

    /** The widget has to be drawn: something changed, or a new day began. */
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(a) || AppWidgetManager.ACTION_APPWIDGET_ENABLED.equals(a)) return;
        if (AppWidgetManager.ACTION_APPWIDGET_DISABLED.equals(a)) { c.getSystemService(AlarmManager.class).cancel(turn(c)); return; }
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Upcoming.class));
        if (ids.length == 0) return;
        PendingResult r = goAsync();
        new Thread(() -> {
            try { draw(c.getApplicationContext(), m, ids); }
            catch (RuntimeException e) { Log.w("PonyCalendar", "widget", e); }
            finally { r.finish(); }
        }, "PonyCalendarWidget").start();
    }

    /** For changes only our own app knows about, such as a hidden calendar. */
    static void refresh(Context c) { c.sendBroadcast(new Intent(c, Upcoming.class).setAction(TURN)); }

    /** Wakes us up when what is shown gets out of date. */
    private static PendingIntent turn(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Upcoming.class).setAction(TURN), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Draws the widget and asks to be woken for the next change. */
    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        long now = System.currentTimeMillis(), next = Cal.startOf(LocalDate.now().plusDays(1));
        int today = Cal.julian(LocalDate.now()), accent = Cal.accent(new ContextThemeWrapper(c, android.R.style.Theme_DeviceDefault));
        ArrayList<Cal.Inst> l = new ArrayList<>();
        for (Cal.Inst e : Cal.load(c, today, today + DAYS)) {
            if (e.allDay ? e.endDay < today : e.end <= now) continue;
            if (l.size() == MAX) break;
            l.add(e);
            if (!e.allDay && e.end < next) next = e.end;
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            Bundle o = m.getAppWidgetOptions(id);
            int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            int fit = h <= 0 ? 3 : Math.max(1, Math.min(MAX, (h - 50) / 36));
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.upcoming);
            v.setTextViewText(R.id.day, Cal.dayTitle(c, LocalDate.now()));
            v.setTextColor(R.id.day, accent);
            v.removeAllViews(R.id.events);
            for (int k = 0; k < Math.min(fit, l.size()); k++) {
                Cal.Inst e = l.get(k);
                RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.upcoming_row);
                row.setInt(R.id.bar, "setBackgroundColor", e.color);
                row.setTextViewText(R.id.title, e.title());
                row.setTextViewText(R.id.when, when(c, e, today));
                v.addView(R.id.events, row);
            }
            v.setViewVisibility(R.id.none, l.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
            v.setTextViewText(R.id.none, tr(R.string.widget_empty));
            v.setOnClickPendingIntent(R.id.root, open);
            m.updateAppWidget(id, v);
        }
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, next + 1000, turn(c));   // no wakeup: only seen with the screen on
    }

    /** When something is, as short as possible. */
    private static String when(Context c, Cal.Inst e, int today) {
        String t = e.allDay ? tr(R.string.all_day) : Cal.time(c, e.begin);
        if (e.startDay <= today) return t;
        return DateUtils.formatDateTime(c, Cal.startOf(Cal.date(e.startDay)) + 12 * 3600_000L,
                DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_NO_YEAR | DateUtils.FORMAT_ABBREV_ALL) + ", " + t;
    }
}
