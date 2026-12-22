package org.ponydroidos.update;

import static org.ponydroidos.t.Tr.*;


import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/** One check against GitHub's latest release of the PonyDroidOS repo. A release is "newer" when it was published more
 *  than an hour after this build was made. Only the release's name, date, notes and its first asset's link are kept. */
final class Check {
    static final String DEFAULT_REPO = "jecka22lr/PonyDroidOS";
    static final String CHANNEL = "updates";

    /** What we remember between looks. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("update", Context.MODE_PRIVATE); }

    /** Returns null when it worked, else what went wrong. */
    static String run(Context c, boolean notify) {
        SharedPreferences p = prefs(c);
        String repo = p.getString("repo", DEFAULT_REPO);
        if (repo != null) repo = repo.trim();
        if (repo == null || !repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) return tr(R.string.bad_release_source);
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL("https://api.github.com/repos/" + repo + "/releases/latest").openConnection();
            h.setConnectTimeout(10000); h.setReadTimeout(15000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("User-Agent", "PonyDroidOS-updater");
            int code = h.getResponseCode();
            p.edit().putLong("checked", System.currentTimeMillis()).apply();
            if (code == 404) { p.edit().remove("name").apply(); return tr(R.string.no_releases_yet); }
            if (code != 200) return tr(R.string.github_answered, code);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream()))) { for (String l; (l = r.readLine()) != null; ) sb.append(l).append('\n'); }
            JSONObject o = new JSONObject(sb.toString());
            String name = o.optString("name", o.optString("tag_name", "")), when = o.optString("published_at", "");
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT); f.setTimeZone(TimeZone.getTimeZone("UTC"));
            long published = when.isEmpty() ? 0 : f.parse(when).getTime();
            String url = o.optString("html_url", "");
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null && assets.length() > 0) url = assets.getJSONObject(0).optString("browser_download_url", url);
            boolean newer = published > Build.TIME + 3600_000L;
            boolean wasKnown = name.equals(p.getString("name", ""));
            p.edit().putString("name", name).putLong("published", published).putString("notes", o.optString("body", ""))
                    .putString("url", url).putString("page", o.optString("html_url", "")).putBoolean("newer", newer).apply();
            if (newer && notify && !wasKnown) notifyNew(c, name);
            return null;
        } catch (Throwable t) { return tr(R.string.couldnt_reach_github, t.getClass().getSimpleName()); }
        finally { if (h != null) h.disconnect(); }
    }

    /** Says that there is a new build. */
    static void notifyNew(Context c, String name) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, tr(R.string.system_updates), NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, UpdateActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(1, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_update)
                .setContentTitle(tr(R.string.ponydroidos_update_available)).setContentText(tr(R.string.see_whats_new, name))
                .setContentIntent(pi).setAutoCancel(true).build());
    }
}
