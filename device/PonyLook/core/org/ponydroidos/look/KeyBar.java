// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.look;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

/** What the keys do on this screen. It shows nothing itself: the names go to the system's key guide in the window's title (PonyKeys in the system reads them there). */
public final class KeyBar extends View {
    private CharSequence[] now = {}; private String pointer = "";
    /** Made in code. */
    public KeyBar(Context c) { this(c, null); }
    /** From a layout. */
    public KeyBar(Context c, AttributeSet a) { super(c, a); setVisibility(GONE); }
    /** An empty view would take all the room there is. */
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(0, 0); }

    /** Key and job in turns: "OK", "Play", "#", "Stop". A null key has no job. The menu goes left and back goes right, as on Kyocera's phones. */
    public void set(CharSequence... s) { now = s; tell(); }
    /** Whether this screen wants the pointer; without it the system decides. */
    public void pointer(boolean on) { pointer = on ? "1" : "0"; tell(); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(this::tell); }

    private void tell() { tell(this, now, pointer); }
    /** For a screen that is one single view. */
    public static void name(View v, CharSequence... now) { v.post(() -> tell(v, now, "")); }
    private static void tell(View v, CharSequence[] now, String pointer) {
        View root = v.getRootView(); ViewGroup.LayoutParams l = root.getLayoutParams(); if (!v.isAttachedToWindow() || !(l instanceof WindowManager.LayoutParams)) return;
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) l; String was = p.getTitle().toString(), is = was.split("\t", 2)[0] + names(now, pointer); if (is.equals(was)) return;
        p.setTitle(is); v.getContext().getSystemService(WindowManager.class).updateViewLayout(root, p);
    }

    /** "F1" to "F4" are the keys themselves: there the system does the job they have on the standby screen. Upper left, upper right, lower left, lower right, OK, pointer. */
    private static String names(CharSequence[] now, String pointer) {
        String[] at = new String[4]; String ok = "";
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i + 1 < now.length; i += 2) {
            if (now[i] == null || now[i + 1] == null) continue; String key = now[i].toString(), job = now[i + 1].toString().replace('\t', ' ');
            if (key.equals("OK")) { ok = job; continue; }
            int c = code(key), to = key.equals("✱") || key.equals("▶") ? 0 : key.equals("CLR") ? 1 : key.matches("F[1-4]") ? key.charAt(1) - '1' : -1; if (c == 0 || (to < 0) != (pass == 1)) continue;
            if (to < 0) for (int t : new int[]{1, 3, 0, 2}) if (to < 0 && at[t] == null) to = t;
            at[to] = c + ":" + job;
        }
        StringBuilder b = new StringBuilder(); boolean pages = at[3] == null;   // ▲ and ▼ only as a pair
        for (int i = 0; i < 4; i++) b.append('\t').append(at[i] != null ? at[i] : i == 1 || i > 1 && pages ? "" : "0:");
        return b.append('\t').append(ok).append('\t').append(pointer).toString();
    }
    private static int code(String key) {
        switch (key) { case "✱": return 17; case "#": return 18; case "CLR": return 4; case "◀": return 21; case "▶": return 22; case "▲": return 19; case "F1": case "F2": case "F3": case "F4": return 130 + key.charAt(1) - '0'; default: return key.length() == 1 && Character.isDigit(key.charAt(0)) ? 7 + key.charAt(0) - '0' : 0; }
    }
}
