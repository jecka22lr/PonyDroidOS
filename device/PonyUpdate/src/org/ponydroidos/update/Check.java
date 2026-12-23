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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One check of the releases of the PonyDroidOS repo on GitHub, prereleases included (their "latest" address leaves those out).
 *  The ROM's zip has its build time in the name (release/pack.sh), and a release is "newer" when that is later than this build.
 *  Without one, the date it was published counts, an hour or more after this build. Only the name, date, notes and link are kept. */
final class Check {
    static final String DEFAULT_REPO = "jecka22lr/PonyDroidOS";
    static final String CHANNEL = "updates";
    /** The build time in seconds, at the end of the zip's name. */
    private static final Pattern BUILT = Pattern.compile("-(\\d{10})\\.zip$");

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
            h = (HttpURLConnection) new URL("https://api.github.com/repos/" + repo + "/releases?per_page=10").openConnection();
            h.setConnectTimeout(10000); h.setReadTimeout(15000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("User-Agent", "PonyDroidOS-updater");
            int code = h.getResponseCode();
            p.edit().putLong("checked", System.currentTimeMillis()).apply();
            if (code == 404) { p.edit().remove("name").apply(); return tr(R.string.no_releases_yet); }
            if (code != 200) return tr(R.string.github_answered, code);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream()))) { for (String l; (l = r.readLine()) != null; ) sb.append(l).append('\n'); }
            JSONObject o = newest(new JSONArray(sb.toString()));
            if (o == null) { p.edit().remove("name").apply(); return tr(R.string.no_releases_yet); }
            String name = o.isNull("name") ? "" : o.optString("name", ""); if (name.isEmpty()) name = o.optString("tag_name", "");
            long published = published(o), built = 0;
            String url = o.optString("html_url", "");
            JSONArray assets = o.optJSONArray("assets");
            for (int i = 0; assets != null && i < assets.length(); i++) {   // the ROM itself, not its checksum
                JSONObject a = assets.getJSONObject(i); String file = a.optString("name", "");
                if (!file.endsWith(".zip")) continue;
                url = a.optString("browser_download_url", url);
                Matcher m = BUILT.matcher(file); if (m.find()) built = Long.parseLong(m.group(1)) * 1000;
                break;
            }
            boolean newer = built > 0 ? built > Build.TIME : published > Build.TIME + 3600_000L;
            boolean wasKnown = name.equals(p.getString("name", ""));
            p.edit().putString("name", name).putLong("published", published).putString("notes", o.optString("body", ""))
                    .putString("url", url).putString("page", o.optString("html_url", "")).putBoolean("newer", newer).apply();
            if (newer && notify && !wasKnown) notifyNew(c, name);
            return null;
        } catch (Throwable t) { return tr(R.string.couldnt_reach_github, t.getClass().getSimpleName()); }
        finally { if (h != null) h.disconnect(); }
    }

    /** The release that was published last, or null. Drafts don't count. */
    private static JSONObject newest(JSONArray all) throws Exception {
        JSONObject best = null;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            if (!o.optBoolean("draft") && (best == null || published(o) > published(best))) best = o;
        }
        return best;
    }

    /** When a release was published, 0 if it doesn't say. */
    private static long published(JSONObject o) throws Exception {
        if (o.isNull("published_at")) return 0;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT); f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.parse(o.getString("published_at")).getTime();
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
