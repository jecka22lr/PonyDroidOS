// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

import static org.ponydroidos.t.Tr.tr;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Stores to fetch, and the few things that make sense on this phone. A page of the first setup, later in Settings > Apps. */
public class Main extends Page {
    private static final String ADS = "dns.adguard-dns.com"; private List<App> apps; private final Set<String> on = new TreeSet<>(); private boolean setup; private final Rows rows = new Rows(); private final Runnable changed = () -> { rows.notifyDataSetChanged(); keys(); };

    /** Shows the list; as part of the first start it has a "next" key. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); build(rows); setup = "org.lineageos.settings.device.SUW_SETTINGS".equals(getIntent().getAction()); apps = App.all(this); if (b != null) on.addAll(b.getStringArrayList("on"));
        title.setText(tr(R.string.app_name)); sub.setText(tr(R.string.sub)); sub.setSingleLine(false); sub.setMaxLines(3); sub.setVisibility(View.VISIBLE); rows.notifyDataSetChanged(); lv.setSelection(0); lv.requestFocus(); keys();
    }
    /** Keeps the ticks in case Android closes us. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putStringArrayList("on", new ArrayList<>(on)); }
    @Override protected void onStart() { super.onStart(); Fetch.watchers.add(changed); changed.run(); }
    /** Stops listening; the fetching goes on. */
    @Override protected void onStop() { super.onStop(); Fetch.watchers.remove(changed); }

    /** Whether ads are blocked: that is only a private DNS server, no app. */
    private boolean ads() { return "hostname".equals(Settings.Global.getString(getContentResolver(), "private_dns_mode")) && ADS.equals(Settings.Global.getString(getContentResolver(), "private_dns_specifier")); }
    private void dns(boolean yes) { if (yes) Settings.Global.putString(getContentResolver(), "private_dns_specifier", ADS); Settings.Global.putString(getContentResolver(), "private_dns_mode", yes ? "hostname" : "opportunistic"); changed.run(); }
    /** Turns apps into rows, with the ad blocker as the last one. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return apps == null ? 0 : apps.size() + 1; }
        @Override public Object getItem(int i) { return i; }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. */
        @Override public View getView(int i, View v, ViewGroup g) {
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Main.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(12), dp(6), dp(12), dp(6)); l.setMinimumHeight(dp(52)); TextView t = new TextView(Main.this); t.setTextSize(22); l.addView(t, new LinearLayout.LayoutParams(dp(32), -2)); LinearLayout m = new LinearLayout(Main.this); m.setOrientation(LinearLayout.VERTICAL); for (int n = 0; n < 2; n++) { TextView x = new TextView(Main.this); x.setTextSize(n == 0 ? 17.5f : 13); if (n == 0) x.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); m.addView(x); } l.addView(m, new LinearLayout.LayoutParams(0, -2, 1)); t = new TextView(Main.this); t.setTextSize(12); t.setPadding(dp(8), 0, 0, 0); l.addView(t); }
            TextView box = (TextView) l.getChildAt(0), end = (TextView) l.getChildAt(2); LinearLayout m = (LinearLayout) l.getChildAt(1); TextView a = (TextView) m.getChildAt(0), b = (TextView) m.getChildAt(1); box.setTextColor(k.text); a.setTextColor(k.text); b.setTextColor(k.soft()); end.setTextColor(k.soft());
            if (i == apps.size()) { box.setText(ads() ? "☑" : "☐"); a.setText(tr(R.string.ads)); b.setText(tr(R.string.ads_what)); end.setText(""); return l; }
            App p = apps.get(i); Fetch.State s = Fetch.states.get(p.id); boolean here = App.installed(Main.this, p.id); a.setText(p.name); b.setText(s != null && s.step == Fetch.BAD ? s.why : p.what);
            if (s != null && s.step <= Fetch.INSTALL) { box.setText("↓"); end.setText(s.step == Fetch.LOAD ? s.percent + " %" : tr(s.step == Fetch.WAIT ? R.string.waiting : R.string.installing)); } else { box.setText(here ? "✓" : on.contains(p.id) ? "☑" : "☐"); end.setText(here ? tr(R.string.here) : p.mb + " MB"); } return l;
        }
    }
    /** How many are still on their way. */
    private int busy() { int n = 0; for (Fetch.State s : Fetch.states.values()) if (s.step <= Fetch.INSTALL) n++; return n; }
    /** The ticked apps that aren't on the phone yet. */
    private List<App> picked() { List<App> l = new ArrayList<>(); for (App a : apps) if (on.contains(a.id) && !App.installed(this, a.id)) l.add(a); return l; }

    /** Says at the bottom what the keys do. */
    @Override void keys() { if (apps == null) return; int n = picked().size(); bar.set(setup ? "CLR" : null, tr(R.string.back), "OK", tr(R.string.tick), n > 0 || setup ? "#" : null, n > 0 ? tr(R.string.get, n) : tr(R.string.next)); }
    /** OK ticks an app, opens one that is installed, or switches the ad blocker. */
    @Override void open(int i) {
        if (i == apps.size()) { if (ads()) dns(false); else sure(tr(R.string.ads), tr(R.string.ads_text), R.string.turn_on, () -> dns(true)); return; }
        App a = apps.get(i); if (App.installed(this, a.id)) { if (!setup) { android.content.Intent s = getPackageManager().getLaunchIntentForPackage(a.id); if (s != null) go(s); } return; } Fetch.State s = Fetch.states.get(a.id); if (s != null && s.step <= Fetch.INSTALL) return; if (!on.remove(a.id)) on.add(a.id); changed.run();
    }
    /** No menu here. */
    @Override void menu() { }
    /** Hash fetches what is ticked, and asks first when that costs mobile data. */
    @Override void hash() {
        List<App> l = picked(); if (l.isEmpty()) { if (setup) next(); return; } ConnectivityManager c = getSystemService(ConnectivityManager.class); Network w = c.getActiveNetwork(); NetworkCapabilities q = w == null ? null : c.getNetworkCapabilities(w); int mb = 0; for (App a : l) mb += a.mb;
        if (q == null || !q.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) { if (setup) sure(tr(R.string.offline), tr(R.string.offline_text), R.string.next, this::next); else toast(tr(R.string.offline)); return; }
        Runnable go = () -> { on.clear(); Fetch.start(this, l); if (setup) { toast(tr(R.string.goes_on)); next(); } }; if (q.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) go.run(); else sure(tr(R.string.metered), tr(R.string.metered_text, mb), R.string.download, go);
    }
    /** On to the support page, the last one here. */
    private void next() { startActivityForResult(new android.content.Intent(this, Support.class).putExtra(Support.SETUP, true), 1); }
    /** The support page was passed: on to the next step of the first start. Back from it stays here. */
    @Override protected void onActivityResult(int q, int r, android.content.Intent i) { if (q == 1 && r == RESULT_OK) { setResult(RESULT_OK); finish(); } }
}
