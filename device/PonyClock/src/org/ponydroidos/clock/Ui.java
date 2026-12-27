// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.clock;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

/** Small helpers for the screens, all coloured by the theme: its accent marks the focus, never a fixed colour. */
final class Ui {
    final Context c;
    final int accent, text, dim, bg;
    final float density;
    final PonyLook look;

    /** The colours and sizes that all pages share. */
    Ui(Context c) {
        this.c = c;
        TypedArray a = c.obtainStyledAttributes(new int[]{android.R.attr.colorAccent, android.R.attr.textColorPrimary,
                android.R.attr.textColorSecondary, android.R.attr.colorBackground});
        accent = a.getColor(0, 0xFF607D8B); text = a.getColor(1, 0xFF000000); dim = a.getColor(2, 0xFF808080); bg = a.getColor(3, 0xFFFFFFFF);
        a.recycle();
        look = new PonyLook(c);
        density = c.getResources().getDisplayMetrics().density;
    }

    /** Screen pixels for a size that is the same on every screen. */
    int dp(float x) { return Math.round(x * density); }

    /** The row the d-pad is on, as the applied theme marks it. */
    Drawable focus() { return look.selector(); }

    /** A text of this size and colour. */
    TextView text(float sp, int color) {
        TextView t = new TextView(c);
        t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    /** The same for a time, in the figures of a display. */
    TextView figures(float sp, int color) { TextView t = new org.ponydroidos.look.PonyDigits(c); t.setTextSize(sp); t.setTextColor(color); return t; }
    /** A large time on a display of its own. */
    TextView display(LinearLayout l, float sp) {
        TextView t = figures(sp, look.barText); t.setGravity(android.view.Gravity.CENTER); t.setBackground(look.display()); t.setPadding(dp(10), dp(12), dp(10), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(dp(10), dp(10), dp(10), dp(4)); l.addView(t, p); return t;
    }
    /** The name on a row, as in every list of ours. */
    TextView name() { TextView t = text(17, text); t.setTextSize(17.5f); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); return t; }
    /** A key and what it does, for keys(). */
    static String[] key(String key, String what) { return new String[]{key, what}; }
    /** The bar with the key names. */
    KeyBar keyBar() { return new KeyBar(c); }
    /** Up to three keys: left, middle, right. null leaves a place empty. */
    static void keys(KeyBar bar, String[] a, String[] b, String[] d) {
        String[] n = {null, null};
        if (a == null) a = n; if (b == null) b = n; if (d == null) d = n;
        bar.set(a[0], a[1], b[0], b[1], d[0], d[1]);
    }

    /** A focusable row with a title and a line under it, for the editor. */
    LinearLayout row(String title) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(16), dp(9), dp(16), dp(9));
        r.setFocusable(true); r.setClickable(true); r.setBackground(focus());
        r.setDefaultFocusHighlightEnabled(false);
        TextView t = name(); t.setText(title); r.addView(t);
        TextView s = text(13, dim); s.setSingleLine(); s.setEllipsize(android.text.TextUtils.TruncateAt.END); r.addView(s);
        return r;
    }
    /** Changes the small text of a row. */
    static void summary(View row, CharSequence s) { ((TextView) ((LinearLayout) row).getChildAt(1)).setText(s); }
}
