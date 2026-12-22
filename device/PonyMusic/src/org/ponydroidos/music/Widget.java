// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.RemoteViews;

import org.ponydroidos.look.PonyLook;

/** What is playing, on the home screen. Drawn when something changes, never on a timer. */
public class Widget extends AppWidgetProvider {
    /** Draws the widget away from the main thread. */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PendingResult r = goAsync(); Context a = c.getApplicationContext();
        new Thread(() -> { try { if (Player.song == null) Player.recall(a); draw(a); } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "widget", e); } finally { r.finish(); } }).start();
    }
    /** Not on the main thread, it may read a cover. */
    static void draw(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c); ComponentName me = new ComponentName(c, Widget.class); if (m == null || m.getAppWidgetIds(me).length == 0) return;
        PonyLook k = new PonyLook(new ContextThemeWrapper(c, android.R.style.Theme_DeviceDefault_DayNight)); Library.Song s = Player.song; RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setInt(R.id.back, "setColorFilter", k.bg); v.setInt(R.id.back, "setImageAlpha", 225); v.setTextViewText(R.id.name, s == null ? tr(R.string.app_name) : s.title); v.setTextViewText(R.id.who, s == null ? tr(R.string.nothing_playing) : s.artist); v.setTextColor(R.id.name, k.text); v.setTextColor(R.id.who, k.dim);
        Bitmap b = s == null || s.id < 0 ? null : Library.art(c, s, 160); if (b != null) { v.setImageViewBitmap(R.id.pic, b); v.setInt(R.id.pic, "setColorFilter", 0); } else { v.setImageViewResource(R.id.pic, R.drawable.ic_note); v.setInt(R.id.pic, "setColorFilter", k.accent); }
        v.setImageViewResource(R.id.play, Player.playing ? R.drawable.ic_pause : R.drawable.ic_play); v.setContentDescription(R.id.play, tr(Player.playing ? R.string.pause : R.string.play)); v.setContentDescription(R.id.prev, tr(R.string.previous)); v.setContentDescription(R.id.next, tr(R.string.next)); v.setInt(R.id.play, "setColorFilter", k.accent); v.setInt(R.id.prev, "setColorFilter", k.text); v.setInt(R.id.next, "setColorFilter", k.text);
        v.setViewVisibility(R.id.keys, s == null ? View.GONE : View.VISIBLE); v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 7, new Intent(c, s == null ? Main.class : Now.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT)); key(c, v, R.id.prev, "prev"); key(c, v, R.id.play, "play"); key(c, v, R.id.next, "next");
        m.updateAppWidget(me, v);
    }
    /** What a key on the widget does. */
    private static void key(Context c, RemoteViews v, int id, String what) { v.setOnClickPendingIntent(id, PendingIntent.getForegroundService(c, what.hashCode(), new Intent(c, Player.class).putExtra("do", what), PendingIntent.FLAG_UPDATE_CURRENT)); }
}
