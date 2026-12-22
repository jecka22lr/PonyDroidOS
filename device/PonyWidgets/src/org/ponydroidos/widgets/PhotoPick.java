// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.io.IOException;

/** K10w: asks for the picture when a photo widget is put on the home screen. */
public class PhotoPick extends Activity {
    private int id;
    /** Asks for a picture when the widget is added. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0); setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); if (id == 0) { finish(); return; } if (b != null) return;
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1); } catch (ActivityNotFoundException e) { finish(); }
    }
    /** Keeps a small copy of the picked picture. */
    @Override protected void onActivityResult(int q, int r, Intent i) {
        Uri u = r == RESULT_OK && i != null ? i.getData() : null; if (u == null) { finish(); return; }
        try { getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (SecurityException e) { android.util.Log.w("PonyWidgets", "no lasting access, the copy stays"); }
        new Thread(() -> {
            boolean ok = false; try { Photo.keep(this, id, u); AppWidgetManager m = AppWidgetManager.getInstance(this); android.appwidget.AppWidgetProviderInfo p = m.getAppWidgetInfo(id); if (p != null) { Photo.draw(this, m, id, p.initialLayout); ok = true; } } catch (IOException | RuntimeException e) { android.util.Log.w("PonyWidgets", "photo", e); }
            boolean y = ok; runOnUiThread(() -> { if (y) setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); else Toast.makeText(this, org.ponydroidos.t.Tr.tr(R.string.photo_cannot), Toast.LENGTH_LONG).show(); finish(); });
        }).start();
    }
}
