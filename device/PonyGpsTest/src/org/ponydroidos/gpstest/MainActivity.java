package org.ponydroidos.gpstest;

import static org.ponydroidos.t.Tr.*;


import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * Keypad-only GPS tester for PonyDroidOS R.
 * Center/5 = restart (cold start: clears assistance data), 0 = hot restart, Back = exit.
 */
public class MainActivity extends Activity implements LocationListener {
    private LocationManager lm;
    private TextView tv;
    private final Handler h = new Handler(Looper.getMainLooper());

    private long startMs;
    private long ttffMs = -1;
    private Location last;
    private int satsSeen, satsUsed;
    private float bestCn0, avgCn0Used;
    private String constellations = "-";
    private boolean running;
    private String note = "";

    private final GnssStatus.Callback gnssCb = new GnssStatus.Callback() {
        /** The first position: this is how long it took. */
        @Override public void onFirstFix(int ttffMillis) { ttffMs = ttffMillis; }
        /** Which satellites there are, how strong, and how many are used. */
        @Override public void onSatelliteStatusChanged(GnssStatus s) {
            int n = s.getSatelliteCount(), used = 0; float best = 0, sumUsed = 0;
            int gps = 0, glo = 0, bds = 0, gal = 0, qz = 0, other = 0;
            for (int i = 0; i < n; i++) {
                float c = s.getCn0DbHz(i);
                if (c > best) best = c;
                if (s.usedInFix(i)) { used++; sumUsed += c; }
                switch (s.getConstellationType(i)) {
                    case GnssStatus.CONSTELLATION_GPS: gps++; break;
                    case GnssStatus.CONSTELLATION_GLONASS: glo++; break;
                    case GnssStatus.CONSTELLATION_BEIDOU: bds++; break;
                    case GnssStatus.CONSTELLATION_GALILEO: gal++; break;
                    case GnssStatus.CONSTELLATION_QZSS: qz++; break;
                    default: other++;
                }
            }
            satsSeen = n; satsUsed = used; bestCn0 = best;
            avgCn0Used = used > 0 ? sumUsed / used : 0;
            constellations = String.format(Locale.US, "GPS %d GLO %d BDS %d GAL %d QZS %d +%d",
                    gps, glo, bds, gal, qz, other);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() { render(); h.postDelayed(this, 1000); }
    };

    /** Builds the screen: one text, and it stays lit. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        tv = new TextView(this);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextSize(15);
        tv.setTextColor(Color.WHITE);
        tv.setBackgroundColor(Color.BLACK);
        tv.setPadding(12, 12, 12, 12);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        setContentView(sv);
        lm = getSystemService(LocationManager.class);
    }

    /** Asks for permission if needed, then starts. */
    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
            note = tr(R.string.waiting_for_location_permission);
            render();
            return;
        }
        start();
    }

    /** Allowed or not. */
    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] r) {
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) { note = ""; start(); }
        else { note = tr(R.string.location_permission_denied); render(); }
    }

    /** Off the screen: GPS off. */
    @Override protected void onPause() {
        super.onPause();
        stop();
    }

    /** Starts GPS. */
    private void start() {
        if (running) return;
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            note = tr(R.string.location_is_off_turn_it_on_in);
        }
        try {
            lm.registerGnssStatusCallback(gnssCb, h);
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
        } catch (SecurityException e) {
            note = tr(R.string.securityexception, e.getMessage());
            running = false;
            return;
        }
        running = true;
        startMs = SystemClock.elapsedRealtime();
        h.removeCallbacks(tick);
        h.post(tick);
    }

    /** Stops GPS. */
    private void stop() {
        if (!running) return;
        lm.removeUpdates(this);
        lm.unregisterGnssStatusCallback(gnssCb);
        h.removeCallbacks(tick);
        running = false;
    }

    /** Starts again; "cold" first throws away everything GPS remembered. */
    private void restart(boolean cold) {
        stop();
        if (cold) {
            try {
                lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "delete_aiding_data", null);
                note = tr(R.string.cold_start_assistance_data_cleared);
            } catch (Exception e) {
                note = tr(R.string.could_not_clear_aiding_data, e.getMessage());
            }
        } else {
            note = tr(R.string.hot_restart);
        }
        ttffMs = -1; last = null; satsSeen = satsUsed = 0; bestCn0 = avgCn0Used = 0;
        constellations = "-";
        start();
    }

    /** A new position. */
    @Override public void onLocationChanged(Location l) { last = l; }
    /** Location was switched on. */
    @Override public void onProviderEnabled(String p) { note = ""; }
    /** Location was switched off. */
    @Override public void onProviderDisabled(String p) { note = tr(R.string.location_turned_off); }

    /** The keys for starting again. */
    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_5) { restart(true); return true; }
        if (code == KeyEvent.KEYCODE_0) { restart(false); return true; }
        return super.onKeyDown(code, e);
    }

    /** Writes everything on the screen. */
    private void render() {
        StringBuilder sb = new StringBuilder();
        long secs = running ? (SystemClock.elapsedRealtime() - startMs) / 1000 : 0;
        sb.append(tr(R.string.ponydroidos_gps_test) + "\n\n");
        sb.append(String.format(Locale.US, tr(R.string.running_ds) + "\n", secs));
        sb.append("TTFF      ").append(ttffMs < 0 ? tr(R.string.no_fix_yet) : String.format(Locale.US, "%.1fs", ttffMs / 1000f)).append('\n');
        sb.append(String.format(Locale.US, tr(R.string.sats_d_seen_d_used) + "\n", satsSeen, satsUsed));
        sb.append(String.format(Locale.US, tr(R.string.c_n0_best_0f_used_avg_0f) + "\n", bestCn0, avgCn0Used));
        sb.append(constellations).append("\n\n");
        if (last != null) {
            long age = (SystemClock.elapsedRealtimeNanos() - last.getElapsedRealtimeNanos()) / 1000000000L;
            sb.append(String.format(Locale.US, tr(R.string.lat_6f) + "\n", last.getLatitude()));
            sb.append(String.format(Locale.US, tr(R.string.lon_6f) + "\n", last.getLongitude()));
            sb.append(String.format(Locale.US, tr(R.string.accuracy_0f_m) + "\n", last.getAccuracy()));
            if (last.hasAltitude()) sb.append(String.format(Locale.US, tr(R.string.altitude_0f_m) + "\n", last.getAltitude()));
            if (last.hasSpeed()) sb.append(String.format(Locale.US, tr(R.string.speed_1f_km_h) + "\n", last.getSpeed() * 3.6f));
            sb.append(String.format(Locale.US, tr(R.string.fix_age_ds) + "\n", age));
        } else {
            sb.append(tr(R.string.no_position_yet_go_outdoors_near_a) + "\n");
        }
        sb.append("\n" + tr(R.string.ok_5_cold_restart_0_hot_restart) + "\n");
        if (!note.isEmpty()) sb.append('\n').append(note).append('\n');
        tv.setText(sb.toString());
    }
}
