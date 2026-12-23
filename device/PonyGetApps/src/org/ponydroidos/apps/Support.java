// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Where to support the creator: one page at the end of the first setup, later in Tweaks > Help. It asks for nothing. */
public class Support extends Page {
    static final String SETUP = "setup", ADDRESS = "https://ko-fi.com/jecka22lr"; private boolean setup;

    /** A few words, the address, and a code to scan with another phone. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); setup = getIntent().getBooleanExtra(SETUP, false); build(null); title.setText(tr(R.string.support));
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setPadding(dp(20), dp(8), dp(20), dp(8)); l.setBackgroundColor(k.screen());
        l.addView(text(tr(R.string.support_text), 16)); ImageView q = new ImageView(this); q.setImageResource(R.drawable.ic_support_qr); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(180), dp(180)); p.topMargin = p.bottomMargin = dp(14); l.addView(q, p);
        l.addView(text("ko-fi.com/jecka22lr", 17)); ((FrameLayout) lv.getParent()).addView(l, new FrameLayout.LayoutParams(-1, -1)); lv.setFocusable(false); keys();
    }
    /** A centred text. */
    private TextView text(String s, int sp) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(k.screenText()); t.setGravity(Gravity.CENTER); return t; }
    /** During the setup OK goes on; later it opens the page, as there is a browser by then. */
    @Override void keys() { if (setup) bar.set("CLR", tr(R.string.back), "OK", tr(R.string.next)); else bar.set("OK", tr(R.string.support_open)); }
    /** OK works without anything to focus. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); if (c != KeyEvent.KEYCODE_DPAD_CENTER && c != KeyEvent.KEYCODE_ENTER) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) { if (setup) hash(); else go(new Intent(Intent.ACTION_VIEW, Uri.parse(ADDRESS))); } return true;
    }
    /** Hash goes on in the setup too, like on the page before. */
    @Override void hash() { if (setup) { setResult(RESULT_OK); finish(); } }
    /** There is no list here. */
    @Override void open(int i) { }
    /** No menu here. */
    @Override void menu() { }
}
