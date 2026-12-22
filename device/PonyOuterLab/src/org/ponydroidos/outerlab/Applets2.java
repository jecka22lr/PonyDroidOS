/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.outerlab;

import android.content.ContentValues;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** PonyDroidOS K8q: Recorder, Weather and Find my phone. */
final class Applets2 {
    static final int W = Scenes.W, H = Scenes.H;
    /** The small font. */
    static Typeface small() { return Lib.font("Silkscreen.ttf"); }

    // ================================================================ Recorder
    /** Voice recorder. Tap = pause / resume, hold = stop and save (to Recordings). Privacy mode: RECORDING once,
     *  then the panel stays dark; a tap shows the state for a moment. */
    static final class Recorder extends Launcher.Applet {
        /** The voice recorder. */
        Recorder() { super("recorder", "Recorder", "ボイスレコーダー"); }
        @Override String info() { return "Tap pause, hold save"; }
        @Override Scenes.Scene open(OuterService svc) { return new RecScene(svc); }
    }

    /** Recording. In privacy mode it says so once, then the screen goes dark. */
    static final class RecScene extends Scenes.Scene implements Applets.Closer, Applets.Busy {
        final OuterService svc; final boolean privacy;
        MediaRecorder mr; Uri uri; ParcelFileDescriptor pfd;
        String error; boolean paused;
        long startMs = -1, pausedTotal, pausedAt, lastMs, peekUntil = -1, privacyFrom = -1;
        final float[] levels = new float[40]; int li;

        /** Opens a file and starts recording. */
        RecScene(OuterService svc) {
            this.svc = svc;
            privacy = svc.prefs().getBoolean("rec_privacy", false);
            try {
                String name = "Pony-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".m4a";
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                uri = place(svc, v);   // K8r: microSD first, internal storage if there's no card
                pfd = svc.getContentResolver().openFileDescriptor(uri, "w");
                mr = new MediaRecorder();
                mr.setAudioSource(MediaRecorder.AudioSource.MIC);
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                mr.setAudioEncodingBitRate(96_000);
                mr.setAudioSamplingRate(44_100);
                mr.setOutputFile(pfd.getFileDescriptor());
                mr.prepare();
                mr.start();
                svc.log("recorder: " + name);
            } catch (Throwable e) {
                error = "CAN'T RECORD";
                svc.log("recorder: " + e);
                release(false);
            }
        }

        /** K8r: where a recording goes. The microSD card when one is in (and "rec_sd" is on, the default), else
         *  internal storage. Android 11 only takes audio under Music/, Podcasts/ and the like, so Recordings/ is
         *  tried first (it works on later releases and with storage-manager rights) and Music/Recordings/ after it. */
        static Uri place(OuterService svc, ContentValues v) {
            java.util.ArrayList<String> vols = new java.util.ArrayList<>();
            if (svc.prefs().getBoolean("rec_sd", true)) {
                try {
                    android.os.storage.StorageManager sm = svc.getSystemService(android.os.storage.StorageManager.class);
                    for (android.os.storage.StorageVolume sv : sm.getStorageVolumes())
                        if (sv.isRemovable() && android.os.Environment.MEDIA_MOUNTED.equals(sv.getState()) && sv.getMediaStoreVolumeName() != null)
                            vols.add(sv.getMediaStoreVolumeName());
                } catch (Throwable e) { svc.log("recorder: no card list: " + e); }
            }
            vols.add(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Throwable last = null;
            for (String vol : vols) {
                for (String dir : new String[]{"Recordings/", "Music/Recordings/"}) {
                    try {
                        v.put(MediaStore.MediaColumns.RELATIVE_PATH, dir);
                        Uri u = svc.getContentResolver().insert(MediaStore.Audio.Media.getContentUri(vol), v);
                        if (u != null) { svc.log("recorder: " + vol + "/" + dir); return u; }
                    } catch (Throwable e) { last = e; }
                }
            }
            throw new IllegalStateException("nowhere to save: " + last);
        }

        /** While it records, the resting screen stays away (it would close the launcher and stop it). */
        @Override public boolean busy() { return mr != null; }
        @Override boolean ownsTap() { return true; }
        @Override int fps() { return 15; }

        @Override void onTap() {
            if (mr == null) return;
            try {
                if (paused) { mr.resume(); pausedTotal += lastMs - pausedAt; }
                else { mr.pause(); pausedAt = lastMs; }
                paused = !paused;
            } catch (Throwable ignored) { }
            peekUntil = lastMs + 2000;
        }

        @Override public void close() { release(true); }

        /** Stops and closes everything, and keeps or deletes the file. */
        void release(boolean keep) {
            try { if (mr != null) { mr.stop(); } } catch (Throwable e) { keep = false; }
            try { if (mr != null) mr.release(); } catch (Throwable ignored) { }
            mr = null;
            try { if (pfd != null) pfd.close(); } catch (Throwable ignored) { }
            pfd = null;
            if (uri != null) {
                try {
                    if (keep) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                        svc.getContentResolver().update(uri, v, null, null);
                        svc.log("recorder: saved");
                    } else svc.getContentResolver().delete(uri, null, null);
                } catch (Throwable ignored) { }
                uri = null;
            }
        }

        /** Shows the time, or why it doesn't work. */
        @Override void draw(Canvas c, Paint p, long ms) {
            lastMs = ms;
            if (startMs < 0) { startMs = ms; privacyFrom = ms + 2500; }
            if (error != null) { Scenes.text(p, small(), 10); c.drawText(error, 4, 22, p); return; }
            long t = (paused ? pausedAt : ms) - startMs - pausedTotal;
            if (privacy && ms >= privacyFrom && ms > peekUntil) return;   // dark: nothing lit
            if (privacy && ms < privacyFrom) {   // RECORDING once, in a frame
                p.reset(); p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
                c.drawRect(2, 2, W - 2, H - 2, p);
                Scenes.text(p, small(), 10);
                String s = "RECORDING";
                c.drawText(s, (W - p.measureText(s)) / 2f, 22, p);
                return;
            }
            // REC dot (blinks while recording, solid when paused), the time, and the level meter
            p.reset(); p.setColor(Color.WHITE);
            if (paused || (ms / 500) % 2 == 0) c.drawCircle(7, 7, 5, p);
            Scenes.text(p, small(), 10);
            c.drawText(paused ? "PAUSE" : "REC", 15, 11, p);
            Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 14);
            String tm = String.format(Locale.ROOT, "%02d:%02d", t / 60000, t / 1000 % 60);
            c.drawText(tm, W - p.measureText(tm) - 2, 15, p);
            int amp = 0;
            try { if (mr != null && !paused) amp = mr.getMaxAmplitude(); } catch (Throwable ignored) { }
            levels[li = (li + 1) % levels.length] = paused ? 0 : (float) Math.min(1, Math.log10(1 + amp) / 4.5);
            p.setColor(Color.WHITE);
            for (int k = 0; k < levels.length; k++) {
                float v = levels[(li + 1 + k) % levels.length];
                float h = Math.max(1, v * 14);
                c.drawRect(4 + k * 3, 27 - h / 2, 6 + k * 3, 27 + h / 2, p);
            }
        }
    }

    // ================================================================ Weather
    /** Weather where you are, fetched only when the card opens (Open-Meteo, no account; position rounded to
     *  about 1 km). Shows the last result at once. Tap = fetch again. */
    static final class Weather extends Launcher.Applet {
        /** The weather. */
        Weather() { super("weather", "Weather", "天気"); }
        @Override Scenes.Scene open(OuterService svc) { return new WeatherScene(svc); }
    }

    /** The weather card. It fetches when it is opened or tapped, never by itself. */
    static final class WeatherScene extends Scenes.Scene {
        final OuterService svc;
        volatile String status = "";
        volatile boolean fetching;

        WeatherScene(OuterService svc) { this.svc = svc; fetch(); }

        @Override boolean ownsTap() { return true; }
        @Override void onTap() { fetch(); }
        @Override int fps() { return fetching ? 8 : 0; }
        @Override boolean still() { return !fetching; }

        /** Fetches in the background. */
        void fetch() {
            if (fetching) return;
            fetching = true;
            status = "UPDATING...";
            new Thread(() -> {
                try { load(); } catch (Throwable e) { status = "NO CONNECTION"; }
                finally { fetching = false; }
            }, "outer-weather").start();
        }

        /** Asks where we are, then the weather there. The place is rounded, so nobody learns where exactly. */
        void load() throws Exception {
            LocationManager lm = svc.getSystemService(LocationManager.class);
            Location best = null;
            for (String prov : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                try {
                    Location l = lm.getLastKnownLocation(prov);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (Throwable ignored) { }
            }
            SharedPreferences p = svc.prefs();
            double lat, lon;
            if (best != null) { lat = best.getLatitude(); lon = best.getLongitude(); p.edit().putString("wx_where", lat + "," + lon).apply(); }
            else {
                String w = p.getString("wx_where", "");
                if (w.isEmpty()) { status = "NO LOCATION YET"; return; }
                lat = Double.parseDouble(w.split(",")[0]); lon = Double.parseDouble(w.split(",")[1]);
            }
            String url = String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                    + "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1", lat, lon);
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                for (String l; (l = r.readLine()) != null; ) sb.append(l);
            } finally { c.disconnect(); }
            org.json.JSONObject j = new org.json.JSONObject(sb.toString());
            org.json.JSONObject cur = j.getJSONObject("current"), d = j.getJSONObject("daily");
            p.edit().putFloat("wx_t", (float) cur.getDouble("temperature_2m"))
                    .putInt("wx_code", cur.getInt("weather_code"))
                    .putFloat("wx_hi", (float) d.getJSONArray("temperature_2m_max").getDouble(0))
                    .putFloat("wx_lo", (float) d.getJSONArray("temperature_2m_min").getDouble(0))
                    .putLong("wx_at", System.currentTimeMillis()).apply();
            status = "";
        }

        /** WMO weather codes, as Open-Meteo sends them. */
        static String kind(int code) {
            if (code == 0) return "CLEAR";
            if (code <= 2) return "PARTLY CLOUDY";
            if (code == 3) return "CLOUDY";
            if (code == 45 || code == 48) return "FOG";
            if (code >= 51 && code <= 67) return "RAIN";
            if (code >= 71 && code <= 77) return "SNOW";
            if (code >= 80 && code <= 82) return "SHOWERS";
            if (code >= 85 && code <= 86) return "SNOW SHOWERS";
            if (code >= 95) return "STORM";
            return "";
        }

        /** Draws the icon for a weather code. */
        static void icon(Canvas c, Paint p, int code, float x, float y) {
            p.reset(); p.setColor(Color.WHITE); p.setStyle(Paint.Style.FILL);
            String k = kind(code);
            if (k.equals("CLEAR")) {
                c.drawCircle(x + 12, y + 12, 6, p);
                p.setStrokeWidth(2);
                for (int a = 0; a < 8; a++) {
                    double r = a * Math.PI / 4;
                    c.drawLine(x + 12 + (float) Math.cos(r) * 9, y + 12 + (float) Math.sin(r) * 9,
                            x + 12 + (float) Math.cos(r) * 12, y + 12 + (float) Math.sin(r) * 12, p);
                }
                return;
            }
            if (k.equals("PARTLY CLOUDY")) c.drawCircle(x + 16, y + 8, 6, p);
            p.setColor(Color.BLACK); c.drawRoundRect(new RectF(x + 1, y + 9, x + 23, y + 20), 5, 5, p);
            p.setColor(Color.WHITE);
            c.drawRoundRect(new RectF(x + 2, y + 10, x + 22, y + 19), 5, 5, p);
            c.drawCircle(x + 9, y + 10, 5, p);
            c.drawCircle(x + 15, y + 9, 6, p);
            if (k.contains("RAIN") || k.contains("SHOWERS") && !k.contains("SNOW")) for (int i = 0; i < 4; i++) c.drawRect(x + 4 + i * 5, y + 22, x + 5 + i * 5, y + 25, p);
            if (k.contains("SNOW")) for (int i = 0; i < 4; i++) c.drawRect(x + 4 + i * 5, y + 22, x + 6 + i * 5, y + 24, p);
            if (k.equals("STORM")) { p.setStrokeWidth(2); c.drawLine(x + 13, y + 20, x + 10, y + 25, p); c.drawLine(x + 10, y + 25, x + 14, y + 25, p); }
            if (k.equals("FOG")) for (int i = 0; i < 3; i++) c.drawRect(x + 2, y + 21 + i * 2, x + 22, y + 22 + i * 2, p);
        }

        /** Shows the last weather and how old it is. */
        @Override void draw(Canvas c, Paint p, long ms) {
            SharedPreferences sp = svc.prefs();
            long at = sp.getLong("wx_at", 0);
            if (at == 0) {
                Scenes.text(p, small(), 10);
                String s = status.isEmpty() ? "NO DATA" : status;
                c.drawText(s, (W - p.measureText(s)) / 2f, 22, p);
                return;
            }
            int code = sp.getInt("wx_code", 0);
            icon(c, p, code, 2, 4);
            Scenes.text(p, Lib.font("DSEG7-Classic.ttf"), 16);
            String t = Math.round(sp.getFloat("wx_t", 0)) + "";
            c.drawText(t, 30, 20, p);
            float tw = p.measureText(t);
            Scenes.text(p, small(), 8);
            c.drawText("o", 31 + tw, 10, p);
            String hl = Math.round(sp.getFloat("wx_hi", 0)) + " / " + Math.round(sp.getFloat("wx_lo", 0));
            c.drawText(hl, W - p.measureText(hl) - 2, 10, p);
            String k = kind(code);
            c.drawText(k, W - p.measureText(k) - 2, 21, p);
            String foot = !status.isEmpty() ? status
                    : "AT " + new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(at));
            c.drawText(foot, W - p.measureText(foot) - 2, 33, p);
        }
    }

    // ================================================================ Find my phone
    /** "If found, please call": your name and number. Tap arms / disarms ring-by-text, if a secret word is set
     *  (Outer Lab > Find my phone): a text with that word rings at full volume, even on silent. */
    static final class FindPhone extends Launcher.Applet {
        /** Whose phone this is, for whoever finds it. */
        FindPhone() { super("findphone", "Find my phone", "持ち主"); }
        @Override Scenes.Scene open(OuterService svc) {
            return new Scenes.Scene() {
                float scroll; long last = -1;
                @Override boolean ownsTap() { return true; }
                @Override void onTap() {
                    SharedPreferences p = svc.prefs();
                    if (p.getString("fmp_word", "").trim().length() < 4) return;
                    p.edit().putBoolean("fmp_armed", !p.getBoolean("fmp_armed", false)).apply();
                    svc.fmpRefresh();
                }
                @Override int fps() { return 20; }
                @Override void draw(Canvas c, Paint p, long ms) {
                    SharedPreferences sp = svc.prefs();
                    String name = sp.getString("fmp_name", ""), number = sp.getString("fmp_number", "");
                    Scenes.text(p, small(), 8);
                    c.drawText("IF FOUND, PLEASE CALL", 2, 8, p);
                    String who = (name.isEmpty() && number.isEmpty()) ? "SET IT IN OUTER LAB" : (name + "  " + number).trim();
                    Scenes.text(p, Typeface.DEFAULT_BOLD, 13);
                    float w = p.measureText(who);
                    float dt = last < 0 ? 0 : Math.min(100, ms - last); last = ms;
                    if (w <= W - 4) c.drawText(who, (W - w) / 2f, 22, p);
                    else {
                        scroll = (scroll + dt * 0.03f) % (w + 30);
                        c.drawText(who, 2 - scroll, 22, p);
                        c.drawText(who, 2 - scroll + w + 30, 22, p);
                    }
                    Scenes.text(p, small(), 8);
                    boolean word = sp.getString("fmp_word", "").trim().length() >= 4;
                    String foot = !word ? "NO RING WORD SET" : sp.getBoolean("fmp_armed", false) ? "RING BY TEXT: ON" : "RING BY TEXT: OFF";
                    c.drawText(foot, (W - p.measureText(foot)) / 2f, 34, p);
                }
            };
        }
    }

    /** What the outer screen shows while the phone rings for Find my phone. */
    static final class HereScene extends Scenes.Scene {
        @Override int fps() { return 10; }
        @Override boolean ownsTap() { return true; }
        @Override void draw(Canvas c, Paint p, long ms) {
            boolean on = (ms / 300) % 2 == 0;
            p.reset(); p.setColor(Color.WHITE);
            if (on) c.drawRect(0, 0, W, H, p);
            Scenes.text(p, small(), 12).setColor(on ? Color.BLACK : Color.WHITE);
            String s = "HERE I AM!";
            c.drawText(s, (W - p.measureText(s)) / 2f, 23, p);
        }
    }

    // ================================================================ Torch (K9i, Jecka Dec 20: a launcher entry)
    /** The flash LED: on when opened, tap toggles it, leaving the applet turns it off. */
    static final class TorchApplet extends Launcher.Applet {
        /** The torch. */
        TorchApplet() { super("torch", "Torch", "ライト"); }
        @Override String info() { return "Tap: on / off"; }
        @Override Scenes.Scene open(final OuterService s) {
            svc = s;
            lit = true;
            if (!s.torchOn()) s.torchToggle();
            s.torchPanel(true);
            return new TorchScene(s);
        }
        boolean lit;

        /** K9x: torch: a white panel at full brightness next to the camera light. */
        final class TorchScene extends Scenes.Scene implements Applets.Busy {
            final OuterService s; long hintUntil = android.os.SystemClock.uptimeMillis() + 1500;
            /** Shows whether it is on. */
            TorchScene(OuterService s) { this.s = s; }
                // stays on 15 min after the last key, then the launcher closes as usual and the light goes off
                @Override public boolean busy() { return lit && svc.launcherIdleMs() < 15 * 60_000; }
                @Override int fps() { return 4; }
                @Override boolean still() { return lit && android.os.SystemClock.uptimeMillis() > hintUntil + 500; }
                @Override boolean orientationFree() { return false; }
                @Override void draw(android.graphics.Canvas c, android.graphics.Paint p, long ms) {
                    boolean on = lit;
                    if (on) {
                        c.drawColor(android.graphics.Color.WHITE);
                        if (android.os.SystemClock.uptimeMillis() < hintUntil) {
                            Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
                            p.setColor(android.graphics.Color.BLACK);
                            c.drawText("TAP: OFF", (Scenes.W - p.measureText("TAP: OFF")) / 2f, 22, p);
                        }
                        return;
                    }
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 10);
                    String t = on ? "TORCH ON" : "TORCH OFF";
                    c.drawText(t, (Scenes.W - p.measureText(t)) / 2f, 16, p);
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 8);
                    String h = "TAP: " + (on ? "OFF" : "ON");
                    c.drawText(h, (Scenes.W - p.measureText(h)) / 2f, 30, p);
                }
                @Override void onTap() {
                    lit = !lit;
                    if (s.torchOn() != lit) s.torchToggle();
                    s.torchPanel(lit);
                }
                @Override boolean ownsTap() { return true; }
                @Override boolean ownsDoubleTap() { return true; }
        }
        /** Leaving switches the torch off. */
        @Override void close() {
            lit = false;
            if (svc == null) return;
            svc.torchPanel(false);
            if (svc.torchOn()) svc.torchToggle();
        }
    }

    // ================================================================ Photo / Video (K8z)
    /** K8z: opens the camera with the lid closed: the phone wakes (its main screen stays dark), the outer screen
     *  becomes the viewfinder, the side key shoots (tap), records (hold) and leaves (double tap). */
    static final class CameraApplet extends Launcher.Applet {
        final boolean video;
        /** Opens the camera for a photo or video. */
        CameraApplet(boolean video) { super(video ? "video" : "camera", video ? "Video" : "Photo", video ? "ビデオ" : "カメラ"); this.video = video; }
        @Override String info() { return video ? "Hold to record" : "Tap to shoot"; }
        @Override Scenes.Scene open(OuterService svc) {
            svc.cameraLaunch(video);
            return new Scenes.Scene() {
                @Override void draw(android.graphics.Canvas c, android.graphics.Paint p, long ms) {
                    Scenes.text(p, Lib.font("Silkscreen.ttf"), 10);
                    String t = "OPENING CAMERA" + "...".substring(0, (int) (ms / 300 % 4));
                    c.drawText(t, (Scenes.W - p.measureText("OPENING CAMERA...")) / 2f, 22, p);
                }
            };
        }
    }
}
