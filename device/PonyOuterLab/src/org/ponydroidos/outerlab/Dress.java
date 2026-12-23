// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.outerlab;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import org.ponydroidos.look.Flip;
import org.ponydroidos.look.PonyLook;

/** K11h: gives the buttons, fields, lists and rows of Outer Lab's settings the applied theme's shapes. Today's Android keeps its own. */
final class Dress {
    /** Dresses a view and everything in it. Running it again on the same views does no harm. */
    static void up(View v) {
        PonyLook l = new PonyLook(v.getContext());
        if (l.era()) up(v, l);
    }

    /** One view, by what it is. */
    private static void up(View v, PonyLook l) {
        if (v instanceof SeekBar && l.flip != null) return;   // the framework draws it, the knob shows where the d-pad is
        if (v instanceof CompoundButton || v instanceof SeekBar) back(v, l.selector());
        else if (v instanceof Button) {
            back(v, l.plates(PonyLook.BUTTON));
            ((Button) v).setTextColor(l.plateText(PonyLook.BUTTON));
            ((Button) v).setAllCaps(l.capitals());
            v.setStateListAnimator(null);   // the shadow of Android's own button
        } else if (v instanceof EditText) {
            back(v, l.plates(PonyLook.FIELD));
            v.setPadding(px(v, 12), px(v, 9), px(v, 12), px(v, 9));
            ((EditText) v).setTextColor(l.plateText(PonyLook.FIELD));
        } else if (v instanceof Spinner) {
            back(v, l.plates(PonyLook.FIELD));
            v.setPadding(px(v, 6), px(v, 9), px(v, 6), px(v, 9));
            return;   // its text is coloured by choice()
        } else if (v instanceof AbsListView) { ((AbsListView) v).setSelector(l.selector()); return; }
        else if ("pony_row".equals(v.getTag())) back(v, l.selector());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) up(((ViewGroup) v).getChildAt(i), l);
    }

    /** The chosen entry of a closed list, with an arrow that says there is more. */
    static void choice(TextView t) {
        PonyLook l = new PonyLook(t.getContext());
        if (!l.era()) return;
        t.setTextColor(l.plateText(PonyLook.FIELD));
        if (!t.getText().toString().endsWith("\u25BE")) t.append("  \u25BE");
    }

    /** Behind the picture of the outer screen: a dark hole in the Flipped theme, plain dark in all others. */
    static void screen(View v) {
        PonyLook l = new PonyLook(v.getContext());
        if (l.flip == null) { v.setBackgroundColor(0xff101018); return; }
        v.setBackground(new Flip.Plate(l.flip, Flip.WELL, false, px(v, 8), 1, 0));
        v.setPadding(px(v, 8), px(v, 6), px(v, 8), px(v, 6));
    }

    /** A new background that leaves the room around the content as it was. */
    private static void back(View v, android.graphics.drawable.Drawable d) {
        int a = v.getPaddingLeft(), b = v.getPaddingTop(), c = v.getPaddingRight(), e = v.getPaddingBottom();
        v.setBackground(d); v.setPadding(a, b, c, e);
    }

    /** Screen pixels for a size that is the same on every screen. */
    private static int px(View v, int dp) { return Math.round(dp * v.getResources().getDisplayMetrics().density); }
}
