package org.ponydroidos.outerlab;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracks the current/last media session (needs the notification listener grant).
 * Last track is kept in prefs so the mode still has something after a reboot.
 */
final class NowPlaying {
    /** Told when the song, or playing itself, changed. */
    interface Listener { void onChanged(boolean playingChanged); }

    static volatile String title = "", artist = "", album = "", albumArtist = "", app = "";
    static volatile boolean playing;
    /** Lyrics from the session extras (Sonarium: lyrics.lrc, lyrics.plain, lyrics.offset_ms). */
    static volatile String lyricsLrc = "", lyricsPlain = "";
    static volatile long lyricsOffset, duration;
    private static volatile long sPos, sPosAt;
    private static volatile float sSpeed;

    /** Current playback position (ms), extrapolated from the last PlaybackState. */
    static long position() {
        long p = sPos;
        if (playing && sPosAt > 0) p += (long) ((android.os.SystemClock.elapsedRealtime() - sPosAt) * sSpeed);
        return Math.max(0, p);
    }

    /** Whether the song has lyrics. */
    static boolean hasLyrics() { return !lyricsLrc.isEmpty() || !lyricsPlain.isEmpty(); }

    private final Context mCtx;
    private final Listener mL;
    private final Handler mH = new Handler(Looper.getMainLooper());
    private final List<MediaController> mControllers = new ArrayList<>();
    private final SharedPreferences mPrefs;
    private MediaSessionManager mMsm;
    String error = "";

    /** Remembers the last song, so it can be shown after a restart. */
    NowPlaying(Context c, Listener l) {
        mCtx = c;
        mL = l;
        mPrefs = c.getSharedPreferences("nowplaying", Context.MODE_PRIVATE);
        title = mPrefs.getString("title", "");
        artist = mPrefs.getString("artist", "");
        album = mPrefs.getString("album", "");
        albumArtist = mPrefs.getString("albumArtist", "");
        app = mPrefs.getString("app", "");
    }

    private final MediaSessionManager.OnActiveSessionsChangedListener mSessions = this::bind;

    /** Starts following the music apps. */
    void start() {
        try {
            mMsm = mCtx.getSystemService(MediaSessionManager.class);
            ComponentName cn = new ComponentName(mCtx, OuterNotifListener.class);
            mMsm.addOnActiveSessionsChangedListener(mSessions, cn, mH);
            bind(mMsm.getActiveSessions(cn));
        } catch (SecurityException e) {
            error = "no notification access";
        }
    }

    /** Stops following them. */
    void stop() {
        if (mMsm != null) mMsm.removeOnActiveSessionsChangedListener(mSessions);
        for (MediaController c : mControllers) c.unregisterCallback(mCb);
        mControllers.clear();
    }

    /** Follows these players instead of the ones before. */
    private void bind(List<MediaController> list) {
        for (MediaController c : mControllers) c.unregisterCallback(mCb);
        mControllers.clear();
        if (list != null) for (MediaController c : list) {
            c.registerCallback(mCb, mH);
            mControllers.add(c);
        }
        refresh();
    }

    private final MediaController.Callback mCb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { refresh(); }
        @Override public void onMetadataChanged(MediaMetadata m) { refresh(); }
        @Override public void onSessionDestroyed() { refresh(); }
        @Override public void onExtrasChanged(android.os.Bundle b) { refresh(); }
    };

    private final Runnable mTestEnd = this::endTest;

    /** Ends the pretend song from the settings. */
    private void endTest() {
        sTest = false;
        playing = false;
        mL.onChanged(true);
    }
    private static volatile boolean sTest;

    /** Fake 40 s track with synced lyrics, for trying Now playing / Lyrics without a player. */
    void startTest() {
        StringBuilder lrc = new StringBuilder("[ti:not a real track just a test]\n");
        String[] words = {"♪ intro ♪", "This is not a real track", "it is just a test",
                "for the outer screen", "line five scrolls on by because it is a rather long line of lyrics",
                "almost done now", "the end"};
        for (int i = 0; i < words.length; i++) lrc.append(String.format(java.util.Locale.ROOT, "[00:%02d.00]%s\n", i * 5 + 1, words[i]));
        title = "not a real track just a test";
        artist = "PonyDroidOS";
        album = "Outer Lab";
        albumArtist = "PonyDroidOS";
        app = "test";
        duration = 40_000;
        lyricsLrc = lrc.toString();
        lyricsPlain = "";
        lyricsOffset = 0;
        sPos = 0;
        sPosAt = android.os.SystemClock.elapsedRealtime();
        sSpeed = 1f;
        sTest = true;
        boolean was = playing;
        playing = true;
        mH.removeCallbacks(mTestEnd);
        mH.postDelayed(mTestEnd, 40_000);
        mL.onChanged(!was);
    }

    /** Prefer a playing session; otherwise keep the last known track. */
    private void refresh() {
        if (sTest) return;   // a test track owns the fields until it ends
        MediaController pick = null;
        for (MediaController c : mControllers) {
            PlaybackState s = c.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { pick = c; break; }
        }
        boolean was = playing;
        playing = pick != null;
        if (pick != null && pick.getMetadata() != null) {
            MediaMetadata m = pick.getMetadata();
            title = str(m, MediaMetadata.METADATA_KEY_TITLE);
            artist = str(m, MediaMetadata.METADATA_KEY_ARTIST);
            album = str(m, MediaMetadata.METADATA_KEY_ALBUM);
            albumArtist = str(m, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            if (albumArtist.isEmpty()) albumArtist = artist;
            app = pick.getPackageName();
            duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            mPrefs.edit().putString("title", title).putString("artist", artist).putString("album", album)
                    .putString("albumArtist", albumArtist).putString("app", app).apply();
        }
        MediaController src = pick;
        if (src == null) for (MediaController c : mControllers) if (app.equals(c.getPackageName())) { src = c; break; }
        if (src != null) {
            PlaybackState s = src.getPlaybackState();
            if (s != null) {
                sPos = s.getPosition();
                sPosAt = s.getLastPositionUpdateTime();
                sSpeed = s.getPlaybackSpeed() == 0 ? 1f : s.getPlaybackSpeed();
            }
            android.os.Bundle x = null;
            try { x = src.getExtras(); } catch (RuntimeException ignored) { }
            lyricsLrc = x == null ? "" : str(x.get("lyrics.lrc"));
            lyricsPlain = x == null ? "" : str(x.get("lyrics.plain"));
            Object o = x == null ? null : x.get("lyrics.offset_ms");
            long off = 0;
            if (o instanceof Number) off = ((Number) o).longValue();
            else if (o != null) try { off = Long.parseLong(o.toString().trim()); } catch (NumberFormatException ignored) { }
            lyricsOffset = off;
        }
        mL.onChanged(was != playing);
    }

    /** A text, "" instead of nothing. */
    private static String str(Object o) { return o == null ? "" : o.toString(); }

    /** A text about the song, "" when it has none. */
    private static String str(MediaMetadata m, String k) {
        CharSequence v = m.getText(k);
        return v == null ? "" : v.toString();
    }

    /** {title} {artist} {album} {albumartist} {app}; empty separators collapse. */
    static String expand(String tpl) {
        String s = tpl.replace("{title}", title).replace("{artist}", artist).replace("{album}", album)
                .replace("{albumartist}", albumArtist).replace("{app}", app);
        s = s.trim();
        while (s.startsWith("·") || s.startsWith("-")) s = s.substring(1).trim();
        while (s.endsWith("·") || s.endsWith("-")) s = s.substring(0, s.length() - 1).trim();
        return s;
    }
}
