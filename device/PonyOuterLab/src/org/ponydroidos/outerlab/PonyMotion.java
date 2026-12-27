package org.ponydroidos.outerlab;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;

/**
 * PonyDroidOS K7e: deep standby.
 *     After the lid has been closed a while, Wi-Fi and Bluetooth go off; opening the lid
 *     brings back exactly the ones we turned off. Never while music plays, a call is up or Bluetooth audio is connected.
 */
final class PonyMotion {
    static final String DS = "org.ponydroidos.outerlab.DEEP_STANDBY";

    private final OuterService svc;
    private final SharedPreferences p;
    private final AlarmManager alarm;
    private final PendingIntent dsPi;

    /** Off until it is switched on. */
    PonyMotion(OuterService s, SharedPreferences prefs) {
        svc = s; p = prefs;
        alarm = s.getSystemService(AlarmManager.class);
        dsPi = PendingIntent.getBroadcast(s, 11, new Intent(DS).setPackage(s.getPackageName()),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        s.registerReceiver(dsRx, new IntentFilter(DS));
        if (!lidKnownClosed()) restoreRadios("service start");
    }

    /** Whether the lid is closed. */
    private boolean lidKnownClosed() { return svc.pmLidClosed(); }

    // ---------------------------------------------------------------- deep standby

    /** Lid change: closing starts the countdown, opening cancels it and brings back what we turned off. */
    void onLid(boolean open) {
        alarm.cancel(dsPi);
        if (open) { restoreRadios("lid open"); return; }
        if (!p.getBoolean("ds_on", false)) return;
        long at = System.currentTimeMillis() + 30 * 60_000L;
        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, dsPi);
        svc.log("deep standby in 30 min");
    }

    private final BroadcastReceiver dsRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { enterStandby(); }
    };

    /** After a while with the lid closed: switches off the radios that were chosen, unless they are in use. */
    private void enterStandby() {
        if (!svc.pmLidClosed() || !p.getBoolean("ds_on", false)) return;
        if (NowPlaying.playing || svc.pmInCall() || btAudio()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 10 * 60_000L, dsPi);
            svc.log("deep standby: busy (music, call or BT audio), retry in 10 min");
            return;
        }
        SharedPreferences.Editor ed = p.edit();
        StringBuilder off = new StringBuilder();
        try {
            android.net.wifi.WifiManager wm = svc.getSystemService(android.net.wifi.WifiManager.class);
            if (wm != null && wm.isWifiEnabled() && wm.setWifiEnabled(false)) {
                ed.putBoolean("ds_r_wifi", true); off.append(" wifi");
            }
        } catch (RuntimeException e) { svc.log("deep standby wifi: " + e.getMessage()); }
        try {
            android.bluetooth.BluetoothAdapter ba = bt();
            if (ba != null && ba.isEnabled() && ba.disable()) {
                ed.putBoolean("ds_r_bt", true); off.append(" bt");
            }
        } catch (RuntimeException e) { svc.log("deep standby bt: " + e.getMessage()); }
        ed.apply();
        svc.log("deep standby: off" + (off.length() == 0 ? " (nothing to turn off)" : off));
    }

    /** Switches on again what we switched off, and only that. */
    private void restoreRadios(String why) {
        boolean w = p.getBoolean("ds_r_wifi", false), b = p.getBoolean("ds_r_bt", false);
        if (!w && !b) return;
        try { if (w) svc.getSystemService(android.net.wifi.WifiManager.class).setWifiEnabled(true); }
        catch (RuntimeException e) { svc.log("restore wifi: " + e.getMessage()); }
        try { android.bluetooth.BluetoothAdapter ba = bt(); if (b && ba != null) ba.enable(); }
        catch (RuntimeException e) { svc.log("restore bt: " + e.getMessage()); }
        p.edit().remove("ds_r_wifi").remove("ds_r_bt").apply();
        svc.log("deep standby: radios back (" + why + ")");
    }

    /** Bluetooth, or null. */
    private android.bluetooth.BluetoothAdapter bt() {
        android.bluetooth.BluetoothManager bm = svc.getSystemService(android.bluetooth.BluetoothManager.class);
        return bm == null ? null : bm.getAdapter();
    }

    /** Whether Bluetooth is playing sound. */
    private boolean btAudio() {
        try {
            android.bluetooth.BluetoothAdapter ba = bt();
            if (ba == null || !ba.isEnabled()) return false;
            return ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.A2DP) == android.bluetooth.BluetoothProfile.STATE_CONNECTED
                    || ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.HEADSET) == android.bluetooth.BluetoothProfile.STATE_CONNECTED;
        } catch (RuntimeException e) { return false; }
    }
}
