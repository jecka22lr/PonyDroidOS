// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

/** Who the keys 2 to 9 call when held. */
public class Speed extends Page {
    private int key; private final String[] who = new String[10]; private final BaseAdapter rows = new BaseAdapter() {
        @Override public int getCount() { return 9; }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row: the key and who is behind it. */
        @Override public View getView(int i, View v, ViewGroup g) { TextView t = (TextView) v; if (t == null) { t = new TextView(Speed.this); t.setTextSize(17.5f); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setTextColor(k.text); t.setPadding(dp(16), dp(11), dp(12), dp(11)); t.setSingleLine(); } String n = i == 0 ? tr(R.string.voicemail) : who[i + 1]; t.setText((i + 1) + "   " + (n == null ? "–" : n)); return t; }
    };
    /** Shows the nine keys. Key 1 is always the voicemail. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); build(rows); title.setText(tr(R.string.speed)); sub.setText(tr(R.string.speed_sum)); sub.setVisibility(View.VISIBLE); key = b != null ? b.getInt("key") : getIntent().getIntExtra("key", 0); lv.requestFocus(); load(); keys(); if (b == null && key > 1) { lv.setSelection(key - 1); pick(); } }
    /** Remembers which key is being set while the contacts are open. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("key", key); }
    /** Reads who is behind the keys. */
    private void load() { bg(() -> { String[] n = new String[10]; for (int i = 2; i < 10; i++) { String x = Calls.prefs(this).getString("speed_" + i, null); if (x != null) { Calls.Who w = Calls.who(this, x); n[i] = w.shown(); } } ui(() -> { System.arraycopy(n, 0, who, 0, 10); rows.notifyDataSetChanged(); keys(); }); }); }
    /** Picks a number from the contacts. */
    private void pick() { try { startActivityForResult(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI), 1); } catch (android.content.ActivityNotFoundException e) { toast(tr(R.string.no_app)); } }
    /** Says at the bottom what the keys do. */
    @Override void keys() { int i = lv.getSelectedItemPosition(); bar.set(i > 0 && who[i + 1] != null ? "✱" : null, tr(R.string.remove), i > 0 ? "OK" : null, tr(R.string.choose)); }
    /** OK picks somebody for this key. */
    @Override void open(int i) { if (i == 0) return; key = i + 1; pick(); }
    /** Star empties the key. */
    @Override void menu() { int i = lv.getSelectedItemPosition(); if (i > 0 && who[i + 1] != null) { Calls.prefs(this).edit().remove("speed_" + (i + 1)).apply(); load(); } }
    /** Stores the picked number. */
    @Override protected void onActivityResult(int q, int r, Intent d) {
        super.onActivityResult(q, r, d); if (r != RESULT_OK || d == null || d.getData() == null || key < 2) return; int n = key; bg(() -> { try (Cursor c = getContentResolver().query(d.getData(), new String[]{Phone.NUMBER}, null, null, null)) { if (c != null && c.moveToFirst()) { Calls.prefs(this).edit().putString("speed_" + n, c.getString(0)).apply(); ui(this::load); } } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "speed", e); } });
    }
}
