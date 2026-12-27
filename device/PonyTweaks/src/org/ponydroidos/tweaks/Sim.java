// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.system.Os;
import android.telephony.TelephonyManager;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Base64;
import javax.net.ssl.HttpsURLConnection;

/** "SIM card status": whether other SIM cards may be used, and Kyocera's way to ask KDDI for it. KDDI decides; nothing here gets around the lock. */
final class Sim {
    private static final String TAG = "PonySim", ASK = "vendor.ponydroidos.sim", RESULT = ASK + ".result", POLICY = "/data/vendor/ponysim/policy";

    private final Activity a; private final Preference lock, status, update;

    Sim(Activity a, PreferenceCategory p) {
        this.a = a;
        status = row(p, R.string.sim_card); lock = row(p, R.string.sim_lock); update = row(p, R.string.sim_update);
        update.setSummary(tr(R.string.sim_update_sum));
        update.setOnPreferenceClickListener(x -> {
            new AlertDialog.Builder(a).setTitle(tr(R.string.sim_update)).setMessage(tr(R.string.sim_update_ask))
                    .setPositiveButton(tr(R.string.sim_update_go), (d, w) -> ask()).setNegativeButton(tr(R.string.cancel), null).show();
            return true;
        });
    }
    private Preference row(PreferenceCategory p, int title) { Preference x = new Preference(a); x.setTitle(tr(title)); p.addPreference(x); return x; }

    /** Shows how things are; the modem answers a little later. */
    void refresh() {
        int s = a.getSystemService(TelephonyManager.class).getSimState();
        status.setSummary(tr(s == TelephonyManager.SIM_STATE_ABSENT ? R.string.sim_none : s == TelephonyManager.SIM_STATE_NETWORK_LOCKED ? R.string.sim_not_allowed
                : s == TelephonyManager.SIM_STATE_READY ? R.string.sim_allowed : R.string.sim_unknown));
        lock.setSummary("\u2026");
        new Thread(() -> {
            String[] r = modem("get").split(" ", 4);
            show(lock, r[0].equals("ok") && r.length > 2 ? tr("1".equals(r[2]) ? R.string.sim_lock_on : "2".equals(r[2]) ? R.string.sim_lock_off : R.string.sim_unknown)
                    + (r.length > 3 && !r[3].isEmpty() ? " (" + r[3] + ")" : "") : tr(R.string.sim_unknown));
        }).start();
    }
    private void show(Preference p, String s) { a.runOnUiThread(() -> p.setSummary(s)); }

    private void ask() {
        update.setEnabled(false); update.setSummary(tr(R.string.sim_update_now));
        new Thread(() -> {
            String bad = release();
            a.runOnUiThread(() -> { update.setEnabled(true); update.setSummary(bad == null ? tr(R.string.sim_update_done) : bad); });
            if (bad == null) { SystemClock.sleep(3000); a.getSystemService(PowerManager.class).reboot(null); }
        }).start();
    }

    /** Asks KDDI and hands a signed release to the modem. Null when that worked, else what went wrong. */
    private String release() {
        ConnectivityManager cm = a.getSystemService(ConnectivityManager.class); Network n = cm.getActiveNetwork();
        NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
        if (nc == null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return tr(R.string.sim_need_wifi);
        String imei = a.getSystemService(TelephonyManager.class).getImei(0);
        if (imei == null) return tr(R.string.sim_no_imei);
        byte[] answer;
        try { answer = post(n, SimPolicy.question(imei)); } catch (IOException | IllegalArgumentException e) { Log.w(TAG, "server", e); return tr(R.string.sim_no_server); }
        byte[] policy;
        try { policy = SimPolicy.policy(answer, imei, SimPolicy.key(SimPolicy.SIGNER), SimPolicy.key(SimPolicy.ROOT)); }
        catch (java.security.GeneralSecurityException e) { Log.w(TAG, "answer", e); String w = SimPolicy.words(answer); return tr(R.string.sim_refused) + (w.isEmpty() ? "" : "\n" + w); }
        try { Files.write(Paths.get(POLICY), policy); Os.chmod(POLICY, 0640); } catch (IOException | android.system.ErrnoException e) { Log.w(TAG, "file", e); return tr(R.string.sim_no_modem); }
        try { return modem("set").equals("ok") ? null : tr(R.string.sim_no_modem); } finally { new java.io.File(POLICY).delete(); }
    }

    private static byte[] post(Network n, byte[] question) throws IOException {
        HttpsURLConnection c = (HttpsURLConnection) n.openConnection(new URL("https://slcs.device.kddi.ne.jp/SIM/servlet/SimServlet/"));
        try {
            c.setConnectTimeout(10000); c.setReadTimeout(10000); c.setDoOutput(true); c.setFixedLengthStreamingMode(question.length);
            c.setRequestProperty("User-Agent", "KD-11/1000"); c.setRequestProperty("Content-Type", "application/octet-stream");
            c.setRequestProperty("Authorization", "Basic " + Base64.getEncoder().encodeToString("vdG25Syssk:".getBytes()));   // the same on every phone
            try (OutputStream o = c.getOutputStream()) { o.write(question); }
            if (c.getResponseCode() != 200) throw new IOException("status " + c.getResponseCode());
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[4096];
            try (InputStream i = c.getInputStream()) { for (int k; (k = i.read(x)) > 0 && b.size() < 65536; ) b.write(x, 0, k); }
            return b.toByteArray();
        } finally { c.disconnect(); }
    }

    /** Runs /vendor/bin/ponysim; at most one question at a time. */
    private static synchronized String modem(String what) {
        SystemProperties.set(RESULT, ""); SystemProperties.set(ASK, what);
        String r = ""; for (int i = 0; i < 120 && r.isEmpty(); i++) { SystemClock.sleep(200); r = SystemProperties.get(RESULT); }
        SystemProperties.set(ASK, ""); Log.i(TAG, what + ": " + r); return r;
    }
}
