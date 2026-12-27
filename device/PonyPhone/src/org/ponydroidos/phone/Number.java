// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Every call with one number. */
public class Number extends Page {
    private String number; private Calls.Who who; private List<Calls.Call> items = new ArrayList<>(); private boolean blocked; private final Rows rows = new Rows();
    /** Everything about one number. */
    @Override protected void onCreate(Bundle b) { super.onCreate(b); build(rows); number = getIntent().getStringExtra("number"); if (number == null) number = ""; title.setText(Calls.nice(number)); keys(); }
    /** Reads it again each time, as something may have been changed elsewhere. */
    @Override protected void onResume() { super.onResume(); load(); }
    /** Reads who it is and all calls with them. */
    private void load() {
        bg(() -> {
            Calls.Who w = Calls.who(this, number); List<Calls.Call> l; boolean x; try { l = Calls.with(this, number); x = Calls.blocked(this, number); } catch (RuntimeException e) { android.util.Log.w("PonyPhone", "number", e); ui(this::finish); return; }
            ui(() -> { who = w; items = l; blocked = x; title.setText(w.shown()); String p = l.isEmpty() ? null : l.get(0).place, s = w.name != null ? Calls.nice(number) : TextUtils.isEmpty(p) ? "" : p; if (x) s = (s.isEmpty() ? "" : s + " · ") + tr(R.string.is_blocked); sub.setText(s); sub.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); rows.notifyDataSetChanged(); say(l.isEmpty() ? tr(R.string.none) : ""); lv.requestFocus(); keys(); });
        });
    }
    /** Turns the calls into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row: when, and how long. */
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Number.this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(14), dp(6), dp(12), dp(6)); for (int n = 0; n < 2; n++) { TextView t = new TextView(Number.this); t.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setTextColor(n == 0 ? android.content.res.ColorStateList.valueOf(k.text) : k.soft()); l.addView(t); } }
            Calls.Call c = items.get(i); ((TextView) l.getChildAt(0)).setText(DateUtils.formatDateTime(Number.this, c.date, DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL | DateUtils.FORMAT_SHOW_TIME));
            ((TextView) l.getChildAt(1)).setText(Main.mark(c.type) + "  " + Main.kind(c.type) + (c.length > 0 ? " · " + DateUtils.formatElapsedTime(c.length) : c.type == CallLog.Calls.OUTGOING_TYPE ? " · " + tr(R.string.no_answer) : "")); return l;
        }
    }
    /** Says at the bottom what the keys do. */
    @Override void keys() { bar.set("✱", tr(R.string.menu), number == null || number.isEmpty() ? null : "OK", tr(R.string.call), number == null || number.isEmpty() ? null : "#", tr(R.string.message)); }
    /** OK calls too. */
    @Override void open(int i) { green(); }
    /** The green key calls. */
    @Override void green() { if (!number.isEmpty()) call(number); }
    /** Hash starts a message. */
    @Override void hash() { if (!number.isEmpty()) go(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))); }
    /** The star menu. */
    @Override void menu() {
        if (who == null) return; Menu m = new Menu(); int i = lv.getSelectedItemPosition(); Calls.Call c = i >= 0 && i < items.size() ? items.get(i) : null;
        if (!number.isEmpty()) {
            m.add(R.string.call, this::green).add(R.string.message, this::hash); if (who.name != null) m.add(R.string.contact, () -> go(new Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.getLookupUri(who.id, who.key)))); else m.add(R.string.save_number, () -> go(new Intent(Intent.ACTION_INSERT_OR_EDIT).setType("vnd.android.cursor.item/contact").putExtra("phone", number)));
            m.add(R.string.edit_number, () -> startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null), this, Main.class))).add(R.string.copy, () -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(null, number)); toast(tr(R.string.copied)); });
            if (blocked) m.add(R.string.unblock, () -> bg(() -> { Calls.block(this, number, false); ui(this::load); })); else m.add(R.string.block, () -> sure(who.shown(), tr(R.string.block_sure), R.string.block, () -> bg(() -> { try { Calls.block(this, number, true); } catch (RuntimeException e) { ui(() -> toast(tr(R.string.cannot_block))); } ui(this::load); })));
        }
        if (c != null) m.add(R.string.forget_one, () -> bg(() -> { List<Calls.Call> l = new ArrayList<>(); l.add(c); Calls.delete(this, l); ui(this::load); })); if (items.size() > 1) m.add(R.string.forget_all, () -> { List<Calls.Call> l = items; sure(who.shown(), tr(R.string.forget_sure), R.string.delete, () -> bg(() -> { Calls.delete(this, l); ui(this::finish); })); }); m.show(who.shown());
    }
}
