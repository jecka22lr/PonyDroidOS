// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.widget.RemoteViews;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** K10w: a picture on the home screen. A small copy is kept, so it stays when the original is gone. OK opens the original. */
public abstract class Photo extends EraWidget {
    private static final int MOST = 400;
    /** Where the picture of a widget is kept. */
    private static File file(Context c, int id) { return new File(c.getFilesDir(), "photo" + id + ".jpg"); }

    /** Draws them. */
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) draw(c, m, id, layout(c)); }
    /** Removed: forget the picture. */
    @Override public void onDeleted(Context c, int[] ids) { for (int id : ids) { file(c, id).delete(); c.getSharedPreferences("photos", 0).edit().remove("" + id).apply(); } }

    /** Draws one. */
    static void draw(Context c, AppWidgetManager m, int id, int layout) {
        Bitmap b = BitmapFactory.decodeFile(file(c, id).getPath()); if (b == null) return;   // still being set up
        RemoteViews v = new RemoteViews(c.getPackageName(), layout); v.setImageViewBitmap(R.id.root, b); String u = c.getSharedPreferences("photos", 0).getString("" + id, "");
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(u), "image/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)); m.updateAppWidget(id, v);
    }
    /** Not on the main thread. */
    static void keep(Context c, int id, Uri u) throws IOException {
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), u), (d, info, s) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int w = info.getSize().getWidth(), h = info.getSize().getHeight(); float f = Math.min(1, MOST / (float) Math.max(w, h)); d.setTargetSize(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f))); });
        try (OutputStream o = new FileOutputStream(file(c, id))) { b.compress(Bitmap.CompressFormat.JPEG, 90, o); } c.getSharedPreferences("photos", 0).edit().putString("" + id, u.toString()).commit();
    }
}
