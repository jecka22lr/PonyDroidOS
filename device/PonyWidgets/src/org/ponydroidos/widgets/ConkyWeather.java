// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.widgets;

import static org.ponydroidos.t.Tr.tr;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The weather from Open-Meteo, every three hours and only while a widget shows it. The place is typed in, the phone's position is never used. */
public final class ConkyWeather extends JobService {
    private static final int JOB = 1; private static final long EVERY = 3 * 3600000L, OLD = 12 * 3600000L;
    /** A town and where it is. */
    static final class Place { String name, full; double lat, lon; }

    /** Fetches the weather now and then, but only when a widget shows it. */
    static void plan(Context c) {
        boolean want = ConkyThemes.prefs(c).contains("lat"); if (want) { want = false; for (int id : Conky.all(c)) want |= ConkyThemes.of(c, id).contains("{weather"); } JobScheduler j = c.getSystemService(JobScheduler.class);
        if (!want) j.cancel(JOB); else if (j.getPendingJob(JOB) == null) j.schedule(new JobInfo.Builder(JOB, new ComponentName(c, ConkyWeather.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(EVERY).build());
    }
    /** Time to fetch it. */
    @Override public boolean onStartJob(JobParameters p) { new Thread(() -> { boolean ok = fetch(this); Conky.showAll(this); jobFinished(p, false); if (!ok) android.util.Log.i("PonyConky", "no weather this time"); }).start(); return true; }
    /** Android wants us to stop: the next time will do. */
    @Override public boolean onStopJob(JobParameters p) { return false; }

    /** Fetches a page and reads it. Says nothing about this phone or who asks. */
    private static JSONObject get(String url) throws IOException, JSONException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection(); h.setConnectTimeout(10000); h.setReadTimeout(10000); h.setRequestProperty("User-Agent", "Mozilla/5.0");
        try (InputStream i = h.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = i.read(b)) > 0 && o.size() < 262144) o.write(b, 0, n); return new JSONObject(o.toString("UTF-8")); } finally { h.disconnect(); }
    }
    /** Looks up towns by name. */
    static List<Place> search(String q) throws IOException, JSONException {
        List<Place> l = new ArrayList<>(); JSONArray a = get("https://geocoding-api.open-meteo.com/v1/search?count=8&language=" + Locale.getDefault().getLanguage() + "&name=" + URLEncoder.encode(q, "UTF-8")).optJSONArray("results");
        for (int i = 0; a != null && i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Place p = new Place(); p.name = o.getString("name"); p.full = p.name; for (String k : new String[]{"admin1", "country"}) if (!o.optString(k).isEmpty() && !o.optString(k).equals(p.name)) p.full += ", " + o.optString(k); p.lat = o.getDouble("latitude"); p.lon = o.getDouble("longitude"); l.add(p); } return l;
    }
    /** Keeps the town, rounded to about a kilometre. */
    static void place(Context c, Place p) { ConkyThemes.prefs(c).edit().putString("place", p.name).putString("lat", String.format(Locale.ROOT, "%.2f", p.lat)).putString("lon", String.format(Locale.ROOT, "%.2f", p.lon)).remove("weather_at").commit(); plan(c); }
    /** Fetches the weather. False when it didn't work. */
    static boolean fetch(Context c) {
        SharedPreferences s = ConkyThemes.prefs(c); String lat = s.getString("lat", null), lon = s.getString("lon", null); if (lat == null) return false;
        try { JSONObject o = get("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon + "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1" + (Locale.getDefault().getCountry().equals("US") ? "&temperature_unit=fahrenheit" : "")), n = o.getJSONObject("current"), d = o.getJSONObject("daily");
            s.edit().putInt("weather_now", (int) Math.round(n.getDouble("temperature_2m"))).putInt("weather_code", n.getInt("weather_code")).putInt("weather_high", (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(0))).putInt("weather_low", (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(0))).putLong("weather_at", System.currentTimeMillis()).commit(); return true;
        } catch (IOException | JSONException e) { android.util.Log.w("PonyConky", "weather: " + e.getClass().getSimpleName()); return false; }
    }
    /** For the end of a theme. Weather from half a day ago is not shown as today's. */
    static String lines(Context c) {
        SharedPreferences s = ConkyThemes.prefs(c); boolean ok = Math.abs(System.currentTimeMillis() - s.getLong("weather_at", 0)) < OLD; String none = "–";
        return "\nset place " + s.getString("place", none) + "\nset weather " + (ok ? s.getInt("weather_now", 0) + "°" : none) + "\nset weather_sky " + (ok ? tr(sky(s.getInt("weather_code", 0))) : none) + "\nset weather_high " + (ok ? s.getInt("weather_high", 0) + "°" : none) + "\nset weather_low " + (ok ? s.getInt("weather_low", 0) + "°" : none);
    }
    /** The WMO's numbers. */
    private static int sky(int n) { return n == 0 ? R.string.sky_clear : n <= 2 ? R.string.sky_partly : n == 3 ? R.string.sky_cloudy : n < 50 ? R.string.sky_fog : n < 58 ? R.string.sky_drizzle : n < 70 ? R.string.sky_rain : n < 80 ? R.string.sky_snow : n < 83 ? R.string.sky_showers : n < 90 ? R.string.sky_snow : R.string.sky_storm; }
}
