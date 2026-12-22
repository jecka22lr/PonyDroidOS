// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

/** Hands the theme to the home screen, which draws it by itself from then on (android.widget.PonyBoard). */
public final class Conky extends AppWidgetProvider {
    /** The widget is on a home screen, or the phone was started. */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) show(c, m, id); ConkyWeather.plan(c); }
    /** The last one is gone, so the weather isn't needed any more. */
    @Override public void onDisabled(Context c) { ConkyWeather.plan(c); }
    /** All our widgets. */
    static int[] all(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new android.content.ComponentName(c, Conky.class)); }
    /** Draws all of them. */
    static void showAll(Context c) { for (int id : all(c)) show(c, AppWidgetManager.getInstance(c), id); }
    /** A widget was removed: forget its settings and picture. */
    @Override public void onDeleted(Context c, int[] ids) { for (int id : ids) { ConkyThemes.prefs(c).edit().remove("theme" + id).remove("style" + id).remove("mine" + id).remove("sized" + id).remove("picture" + id).apply(); if (!ConkyThemes.picture(c, id).delete()) android.util.Log.d("PonyConky", "had no picture"); } }
    /** The address of a widget's picture. It changes with the picture, or the old one would stay on the screen. */
    static Uri picture(Context c, int id) { String k = ConkyThemes.prefs(c).getString("picture" + id, null); return k == null ? null : Uri.parse("content://org.ponydroidos.widgets.conky/" + id + "/" + k); }
    static void show(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.conky); String t = ConkyThemes.of(c, id); int again = ConkyThemes.prefs(c).getInt("sized" + id, 0); v.setCharSequence(R.id.board, "setTheme", t); v.setCharSequence(R.id.board, "setShare", ConkyThemes.share(t) + (again > 0 ? "#" + again : "")); v.setUri(R.id.board, "setPicture", picture(c, id));
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, id, new Intent(c, ConkyPick.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)); m.updateAppWidget(id, v);
    }
}
