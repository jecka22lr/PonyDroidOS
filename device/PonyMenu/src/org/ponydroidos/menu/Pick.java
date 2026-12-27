// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.menu;

import static org.ponydroidos.t.Tr.*;

import android.app.Activity;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.WindowManagerGlobal;
import android.widget.LinearLayout;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyList;
import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;

/** Holding F1, F2 or F3 on the standby screen: which app the key opens. */
public class Pick extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); PonyLook k = new PonyLook(this); int n = Math.max(1, Math.min(3, getIntent().getIntExtra("key", 1))); String key = "pony_lock_f" + n, now = Settings.System.getString(getContentResolver(), key);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setFitsSystemWindows(true); getWindow().setStatusBarColor(k.bg);
        l.addView(k.heading(this, tr(R.string.pick_app, "F" + n)));
        PonyList list = new PonyList(this, k, true); l.addView(list, new LinearLayout.LayoutParams(-1, 0, 1)); KeyBar bar = new KeyBar(this); bar.set("OK", tr(R.string.put_here), "CLR", tr(R.string.back)); l.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        List<Apps.Item> all = new ArrayList<>(); Apps.Item[] menu = Apps.menu(this); for (int i = 0; i < menu.length; i++) if (i != Apps.TOOLS && menu[i].open != null) all.add(menu[i]); all.addAll(Apps.tools(this, menu));
        List<PonyList.Row> rows = new ArrayList<>(); int at = 0;
        for (Apps.Item i : all) {
            android.content.ComponentName c = i.open.getComponent() != null ? i.open.getComponent() : i.open.resolveActivity(getPackageManager()); if (c == null) continue; String id = c.flattenToString(); boolean on = id.equals(now); if (on) at = rows.size();
            rows.add(new PonyList.Row(i.name, null, () -> k.picture("l_" + (i.art != null ? i.art : PonyLook.art(i.app.getApplicationInfo(), c.getClassName())) + ".webp"), () -> { Settings.System.putString(getContentResolver(), key, id); standby(); }).on(on));
        }
        list.set(rows); setContentView(l); list.setSelection(at); list.requestFocus();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_BACK && e.getKeyCode() != KeyEvent.KEYCODE_DEL) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) standby(); return true;
    }
    /** Back to where the key was held. */
    private void standby() { finish(); try { WindowManagerGlobal.getWindowManagerService().lockNow(null); } catch (android.os.RemoteException | RuntimeException e) { android.util.Log.w("PonyMenu", "standby", e); } }
}
