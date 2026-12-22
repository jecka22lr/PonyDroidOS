// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.music;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Plays. Everything happens on its own thread, the screens read what is volatile and send requests. Goes away when it has nothing to do. */
public class Player extends Service {
    static final int OFF = 0, ALL = 1, ONE = 2;
    // ---- what the screens may read
    static volatile Library.Song song; static volatile boolean playing, shuffle; static volatile int index = -1, repeat; static volatile List<Library.Song> queue = Collections.emptyList(); static volatile Lrc words; static volatile long sleepAt;
    private static volatile long pos, posAt; static final CopyOnWriteArrayList<Runnable> watchers = new CopyOnWriteArrayList<>(); private static final Handler ui = new Handler(Looper.getMainLooper());
    /** Where the song is now. Reckoned from the clock, so nobody has to keep asking the player. */
    static long position() { return playing ? pos + SystemClock.elapsedRealtime() - posAt : pos; }
    private static void tell() { ui.post(() -> { for (Runnable r : watchers) r.run(); }); }

    // ---- requests
    private interface Job { void run(Player p) throws IOException; }
    private static volatile Player it; private static final List<Job> early = new ArrayList<>();
    private static void ask(Context c, Job j) { synchronized (early) { Player p = it; if (p != null) { p.h.post(() -> p.run(j)); return; } early.add(j); } c.startForegroundService(new Intent(c, Player.class)); }
    /** Plays these songs from this one on. */
    static void play(Context c, List<Library.Song> l, int i, boolean mixed) { List<Library.Song> x = new ArrayList<>(l); ask(c, p -> { shuffle = mixed; p.original = new ArrayList<>(x); if (mixed) { Library.Song first = i < 0 ? null : x.get(i); Collections.shuffle(x); if (first != null) { x.remove(first); x.add(0, first); } } queue = x; p.start(mixed || i < 0 ? 0 : i, true, 0); }); }
    /** Play or pause. */
    static void toggle(Context c) { ask(c, p -> { if (playing) p.pause(false); else p.resume(); }); }
    /** The next song. */
    static void next(Context c) { ask(c, p -> p.skip(1, true)); }
    /** Back to the start of the song, or to the one before when it has only just begun. */
    static void previous(Context c) { ask(c, p -> { if (position() > 4000) p.seek(0); else p.skip(-1, true); }); }
    /** Goes to a place in the song. */
    static void seekTo(Context c, long ms) { ask(c, p -> p.seek(ms)); }
    /** Goes to a song in the queue. */
    static void jump(Context c, int i) { ask(c, p -> p.start(i, true, 0)); }
    /** Repeat: off, everything, or this song. */
    static void repeat(Context c, int r) { ask(c, p -> { repeat = r; p.prepareNext(); p.save(); tell(); }); }
    /** Mixes what is in the queue, or puts it back in order. The playing song goes on. */
    static void shuffle(Context c, boolean on) { ask(c, p -> { if (on == shuffle || queue.isEmpty()) return; shuffle = on; List<Library.Song> l; if (on) { p.original = new ArrayList<>(queue); l = new ArrayList<>(queue); l.remove(index); Collections.shuffle(l); l.add(0, song); index = 0; } else { l = new ArrayList<>(p.original); index = Math.max(0, l.indexOf(song)); } queue = l; p.prepareNext(); p.save(); tell(); }); }
    /** Puts songs in the queue: right after this one, or at the end. */
    static void add(Context c, List<Library.Song> l, boolean soon) { List<Library.Song> x = new ArrayList<>(l); if (queue.isEmpty()) { play(c, x, 0, false); return; } ask(c, p -> { List<Library.Song> q = new ArrayList<>(queue); q.addAll(soon ? index + 1 : q.size(), x); p.original.addAll(x); queue = q; p.prepareNext(); p.save(); tell(); }); }
    /** Takes a song out of the queue. */
    static void remove(Context c, int i) { ask(c, p -> { List<Library.Song> q = new ArrayList<>(queue); if (i < 0 || i >= q.size()) return; p.original.remove(q.remove(i)); queue = q; if (q.isEmpty()) { p.clear(); return; } if (i < index) index--; else if (i == index) { p.start(Math.min(i, q.size() - 1), playing, 0); return; } p.prepareNext(); p.save(); tell(); }); }
    /** Moves a song within the queue. */
    static void move(Context c, int from, int to) { ask(c, p -> { List<Library.Song> q = new ArrayList<>(queue); if (from < 0 || to < 0 || from >= q.size() || to >= q.size()) return; q.add(to, q.remove(from)); if (index == from) index = to; else if (from < index && to >= index) index--; else if (from > index && to <= index) index++; queue = q; p.prepareNext(); p.save(); tell(); }); }
    /** Stops after a number of minutes; 0 = don't. */
    static void sleep(Context c, int minutes) { ask(c, p -> { p.h.removeCallbacks(p.nap); sleepAt = minutes == 0 ? 0 : SystemClock.elapsedRealtime() + minutes * 60000L; if (minutes > 0) p.h.postDelayed(p.nap, minutes * 60000L); tell(); }); }
    /** The sound settings were changed. */
    static void sound(Context c) { if (it != null) ask(c, Player::effects); }
    /** Lyrics were found meanwhile. */
    static void lyrics(Context c, Library.Song s, String w) { ask(c, p -> { if (s.equals(song)) p.lyrics(w); }); }
    /** Stops everything. */
    static void stop(Context c) { if (it != null) ask(c, Player::quit); }
    /** After a restart: the queue as it was, not playing. */
    static void restore(Context c) { if (it == null && queue.isEmpty() && Library.prefs(c).contains("q")) new Thread(() -> { try { read(c); tell(); } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "restore", e); } }).start(); }

    /** As restore, for a background thread that needs it now. */
    static void recall(Context c) { if (it == null && queue.isEmpty() && Library.prefs(c).contains("q")) read(c); }
    /** Empties the queue. */
    static void empty(Context c) { ask(c, Player::clear); }

    // ---- the service

    private HandlerThread thread; private Handler h; private MediaPlayer cur, next; private int nextIndex = -1, id; private MediaSession session; private AudioManager audio; private AudioFocusRequest focus; private boolean hasFocus, resume, noisy, front, counted; private volatile boolean gone; private Equalizer eq; private BassBoost bass; private List<Library.Song> original = new ArrayList<>(); private float gain = 1; private int broken;
    private final Runnable nap = () -> { sleepAt = 0; pause(false); tell(); }, leave = () -> { if (!playing) quit(); };
    private void run(Job j) { try { j.run(this); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMusic", "player", e); } }

    /** Nobody connects to this service. */
    @Override public IBinder onBind(Intent i) { return null; }
    /** Gets ready. The player works on a thread of its own, so the screen never waits for it. */
    @Override public void onCreate() {
        super.onCreate(); getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("play", tr(R.string.playing), NotificationManager.IMPORTANCE_LOW)); startForeground(1, note(null)); front = true;
        thread = new HandlerThread("music", android.os.Process.THREAD_PRIORITY_AUDIO); thread.start(); h = new Handler(thread.getLooper()); audio = getSystemService(AudioManager.class); id = audio.generateAudioSessionId();
        session = new MediaSession(this, "PonyMusic"); session.setFlags(3); session.setSessionActivity(open()); session.setMediaButtonReceiver(PendingIntent.getForegroundService(this, 0, new Intent(Intent.ACTION_MEDIA_BUTTON, null, this, Player.class), 0));
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); } @Override public void onPause() { pause(false); } @Override public void onStop() { pause(false); } @Override public void onSkipToNext() { run(p -> p.skip(1, true)); } @Override public void onSkipToPrevious() { run(p -> { if (position() > 4000) p.seek(0); else p.skip(-1, true); }); } @Override public void onSeekTo(long ms) { seek(ms); }
            @Override public void onSkipToQueueItem(long i) { run(p -> p.start((int) i, true, 0)); } @Override public void onFastForward() { seek(position() + 10000); } @Override public void onRewind() { seek(position() - 10000); }
        }, h);
        registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), null, h); h.post(this::effects); h.postDelayed(leave, 10 * 60000);
        h.post(() -> { if (queue.isEmpty()) run(p -> read(p)); original = new ArrayList<>(queue); }); synchronized (early) { it = this; for (Job j : early) h.post(() -> run(j)); early.clear(); }
    }
    /** A key on the notification, the widget or a headset. */
    @Override public int onStartCommand(Intent i, int f, int n) {
        if (!front) { startForeground(1, note(song)); front = true; }
        KeyEvent e = i == null || !Intent.ACTION_MEDIA_BUTTON.equals(i.getAction()) ? null : i.getParcelableExtra(Intent.EXTRA_KEY_EVENT); if (e != null) session.getController().dispatchMediaButtonEvent(e);
        String a = i == null ? null : i.getStringExtra("do"); if (a != null) h.post(() -> run(p -> { if (a.equals("next")) p.skip(1, true); else if (a.equals("prev")) p.skip(-1, true); else if (a.equals("off")) p.quit(); else if (playing) p.pause(false); else p.resume(); }));
        h.post(this::show); return START_NOT_STICKY;
    }
    /** The app was swept away: stop, unless music is playing. */
    @Override public void onTaskRemoved(Intent i) { h.post(() -> { if (!playing) quit(); }); }
    /** Lets go of everything. */
    @Override public void onDestroy() {
        synchronized (early) { it = null; } unregisterReceiver(unplugged); getSystemService(NotificationManager.class).cancel(1); playing = false; Handler x = h; x.removeCallbacksAndMessages(null);
        x.post(() -> { free(cur); free(next); cur = next = null; if (eq != null) eq.release(); if (bass != null) bass.release(); if (hasFocus) audio.abandonAudioFocusRequest(focus); session.release(); thread.quitSafely(); }); sleepAt = 0; tell(); super.onDestroy();
    }
    /** Stops and forgets the queue. */
    private void clear() { pause(false); free(cur); free(next); cur = next = null; nextIndex = -1; queue = Collections.emptyList(); original = new ArrayList<>(); song = null; words = null; index = -1; pos = 0; quit(); show(); tell(); }
    /** Stops the service; the queue is stored first. */
    private void quit() { save(); if (playing) pause(false); gone = true; stopForeground(true); front = false; getSystemService(NotificationManager.class).cancel(1); stopSelf(); }
    private final BroadcastReceiver unplugged = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { pause(false); } };

    // ---- playing

    /** Lets go of a player. */
    private static void free(MediaPlayer m) { if (m != null) { m.setOnCompletionListener(null); m.setOnErrorListener(null); m.release(); } }
    /** Makes a song ready to play. */
    private MediaPlayer ready(Library.Song s, float vol) throws IOException {
        MediaPlayer m = new MediaPlayer(); try { m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()); m.setAudioSessionId(id); m.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK); m.setDataSource(this, s.uri()); m.prepare(); m.setVolume(vol, vol); m.setOnCompletionListener(this::ended); m.setOnErrorListener((x, a, b) -> { h.post(() -> { if (x == cur) bad(playing); else if (x == next) { free(next); next = null; } }); return true; }); return m; } catch (IOException | RuntimeException e) { m.release(); throw e; }
    }
    private Tags tags; private Library.Song tagsOf;
    /** What is written in the file about the song, read once. */
    private Tags tags(Library.Song s) { if (!s.equals(tagsOf) || tags == null) { tags = s.path.isEmpty() ? new Tags() : Tags.read(new File(s.path)); tagsOf = s; } return tags; }
    /** 0 = off, 1 = every song alike, 2 = keep the differences within an album. Only ever turns down, so nothing can distort.
     *  A song that doesn't say how loud it is goes down a little, but only once there are songs that do: else there is nothing to match. */
    private float level(Library.Song s) { int m = Library.prefs(this).getInt("level", 1); if (m == 0) return 1; Tags t = tags(s); float g = m == 2 && !Float.isNaN(t.album) || Float.isNaN(t.track) ? t.album : t.track; if (Float.isNaN(g)) { if (!Library.prefs(this).getBoolean("levels", false)) return 1; g = -6; } else if (!Library.prefs(this).getBoolean("levels", false)) Library.prefs(this).edit().putBoolean("levels", true).apply(); return (float) Math.min(1, Math.pow(10, g / 20)); }

    /** Starts a song of the queue, or only gets it ready. */
    private void start(int i, boolean go, long at) {
        List<Library.Song> q = queue; if (i < 0 || i >= q.size()) return; count(false); free(cur); free(next); cur = next = null; nextIndex = -1; index = i; song = q.get(i); counted = false; playing = false; pos = at; posAt = SystemClock.elapsedRealtime();
        try { gain = level(song); cur = ready(song, gain); if (at > 0) cur.seekTo(at, MediaPlayer.SEEK_CLOSEST); if (song.length <= 0) song.length = cur.getDuration(); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMusic", "start", e); bad(go); return; }
        lyrics(Words.find(this, song, tags(song))); meta(); if (go) resume(); else { state(); show(); } prepareNext(); save(); tell();
    }
    /** A song that won't play is passed over, but not a whole list of them. */
    private void bad(boolean go) { playing = false; free(cur); cur = null; Library.Song s = song; if (s != null) ui.post(() -> android.widget.Toast.makeText(this, tr(R.string.cannot_play, s.title), android.widget.Toast.LENGTH_SHORT).show()); if (go && ++broken < Math.min(5, queue.size())) h.postDelayed(() -> skip(1, true), 600); else { broken = 0; state(); show(); tell(); } }
    /** Plays on. With an empty queue it mixes all songs, so the play key always does something. */
    private void resume() {
        h.removeCallbacks(leave); if (cur == null) { if (queue.isEmpty()) { List<Library.Song> l = new ArrayList<>(Library.songs(this)); if (l.isEmpty()) { quit(); return; } Collections.shuffle(l); original = new ArrayList<>(l); queue = l; shuffle = true; index = 0; pos = 0; } start(Math.max(0, index), true, pos); return; }
        if (!hasFocus) { if (focus == null) focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setOnAudioFocusChangeListener(this::focus, h).build(); if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { state(); show(); tell(); return; } hasFocus = true; }
        resume = false; cur.start(); broken = 0; playing = true; mark(); session.setActive(true); state(); show(); tell();
    }
    /** Pauses. "backSoon" means something else needs the sound for a moment, like a call. */
    private void pause(boolean backSoon) { if (cur != null && playing) { mark(); cur.pause(); } playing = false; resume = backSoon; if (!backSoon && hasFocus) { audio.abandonAudioFocusRequest(focus); hasFocus = false; } state(); show(); save(); tell(); h.removeCallbacks(leave); h.postDelayed(leave, 10 * 60000); }
    /** Another app wants the sound, or gives it back. */
    private void focus(int f) { if (f == AudioManager.AUDIOFOCUS_LOSS) { hasFocus = false; pause(false); } else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) { if (playing) pause(true); } else if (f == AudioManager.AUDIOFOCUS_GAIN && resume) resume(); }
    /** Goes to a place in the song. */
    private void seek(long ms) { if (song == null) return; long t = Math.max(0, song.length > 0 ? Math.min(ms, song.length - 500) : ms); count(false); if (cur != null) cur.seekTo(t, MediaPlayer.SEEK_CLOSEST); pos = Math.max(0, t); posAt = SystemClock.elapsedRealtime(); state(); tell(); }
    /** Notes where the song is. */
    private void mark() { if (cur != null) { pos = cur.getCurrentPosition(); posAt = SystemClock.elapsedRealtime(); } }
    /** The song that comes after or before this one, -1 when there is none. */
    private int after(int by, boolean asked) { int n = queue.size(), i = index + by; if (n == 0) return -1; if (repeat == ONE && !asked) return index; return i >= 0 && i < n ? i : repeat == ALL || asked && by < 0 ? (i + n) % n : -1; }
    /** Goes on by so many songs. */
    private void skip(int by, boolean asked) { int i = after(by, asked); if (i < 0) { count(false); pos = 0; if (cur != null) cur.seekTo(0); pause(false); return; } start(i, true, 0); }
    /** The song is over. When the next one was ready it is playing already, without a gap. */
    private void ended(MediaPlayer m) {
        if (m != cur) return; count(true); if (next == null) { int i = after(1, false); if (i < 0) { index = 0; if (!queue.isEmpty()) start(0, false, 0); pause(false); } else start(i, true, 0); return; }
        // the next one is already sounding, no gap
        free(cur); cur = next; next = null; index = nextIndex; song = queue.get(index); counted = false; playing = true; mark(); lyrics(Words.find(this, song, tags(song))); meta(); state(); show(); prepareNext(); save(); tell();
    }
    /** Gets the next song ready, so it can follow without a gap. */
    private void prepareNext() {
        if (cur == null) return; try { cur.setNextMediaPlayer(null); } catch (RuntimeException ignored) { } free(next); next = null; nextIndex = after(1, false); if (nextIndex < 0) return; int i = nextIndex; h.removeCallbacksAndMessages(this);
        // a little later, so that skipping quickly doesn't open every file on the way
        h.postAtTime(() -> { if (cur == null || i != nextIndex || i >= queue.size()) return; try { Library.Song s = queue.get(i); MediaPlayer m = ready(s, level(s)); next = m; cur.setNextMediaPlayer(m); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMusic", "next", e); free(next); next = null; } }, this, SystemClock.uptimeMillis() + 1500);
    }
    /** Heard to at least the half counts as played. */
    private void count(boolean whole) { Library.Song s = song; if (s == null || counted || !whole && (s.length <= 0 || position() < s.length / 2)) return; counted = true; Library.played(this, s); }

    // ---- sound

    /** Sets the equalizer and bass. Off means they don't exist at all, which saves power. */
    private void effects() {
        SharedPreferences p = Library.prefs(this); boolean on = p.getBoolean("eq", false);
        try { if (on && eq == null) { eq = new Equalizer(0, id); bass = new BassBoost(0, id); } if (eq != null) { String[] v = p.getString("bands", "").split(","); short[] r = eq.getBandLevelRange(); for (short i = 0; i < eq.getNumberOfBands(); i++) { int l = i < v.length && !v[i].isEmpty() ? Integer.parseInt(v[i]) : 0; eq.setBandLevel(i, (short) Math.max(r[0], Math.min(r[1], l))); } eq.setEnabled(on); int b = p.getInt("bass", 0); if (bass.getStrengthSupported() && b > 0) bass.setStrength((short) b); bass.setEnabled(on && b > 0); } } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "effects", e); }
        if (cur != null && song != null) { gain = level(song); cur.setVolume(gain, gain); } if (cur != null) prepareNext();
    }

    // ---- what others see

    /** Tells the outer screen which lyrics belong to the song. */
    private void lyrics(String w) { words = w == null ? null : new Lrc(w); Bundle b = new Bundle(); if (words != null) { b.putString(words.timed ? "lyrics.lrc" : "lyrics.plain", w.length() > 60000 ? w.substring(0, 60000) : w); b.putLong("lyrics.offset_ms", words.offset); } session.setExtras(b); tell(); }
    private Bitmap art;
    /** Tells Android what is playing. */
    private void meta() {
        Library.Song s = song; art = Library.art(this, s, 256); MediaMetadata.Builder b = new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, s.title).putString(MediaMetadata.METADATA_KEY_ARTIST, s.artist).putString(MediaMetadata.METADATA_KEY_ALBUM, s.album).putLong(MediaMetadata.METADATA_KEY_DURATION, s.length).putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER, s.track % 1000); if (art != null) b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art); session.setMetadata(b.build());
    }
    /** Tells Android whether it is playing and which keys work. */
    private void state() { session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND).setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, position(), playing ? 1 : 0).build()); }
    /** A press on the notification opens the player. */
    private PendingIntent open() { return PendingIntent.getActivity(this, 0, new Intent(this, Now.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT); }
    /** A key on the notification. */
    private Notification.Action button(int icon, int name, String what) { return new Notification.Action.Builder(Icon.createWithResource(this, icon), tr(name), PendingIntent.getForegroundService(this, what.hashCode(), new Intent(this, Player.class).putExtra("do", what), PendingIntent.FLAG_UPDATE_CURRENT)).build(); }
    /** The notification. */
    private Notification note(Library.Song s) {
        Notification.Builder b = new Notification.Builder(this, "play").setSmallIcon(R.drawable.ic_note).setContentTitle(s == null ? tr(R.string.app_name) : s.title).setContentText(s == null ? "" : s.artist).setSubText(s == null ? null : s.album).setShowWhen(false).setContentIntent(open()).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_TRANSPORT).setDeleteIntent(PendingIntent.getForegroundService(this, 9, new Intent(this, Player.class).putExtra("do", "off"), 0));
        if (s != null) { b.addAction(button(R.drawable.ic_prev, R.string.previous, "prev")).addAction(button(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? R.string.pause : R.string.play, "toggle")).addAction(button(R.drawable.ic_next, R.string.next, "next")).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2)); if (art != null) b.setLargeIcon(art); } return b.build();
    }
    /** Brings the notification up to date; paused, it can be swept away. */
    private void show() { if (gone) return; if (playing) { startForeground(1, note(song)); front = true; } else { if (front) stopForeground(song == null); front = false; if (song != null) getSystemService(NotificationManager.class).notify(1, note(song)); } h.post(() -> { try { Widget.draw(this); } catch (RuntimeException e) { android.util.Log.w("PonyMusic", "widget", e); } }); }

    // ---- remembering

    /** Stores the queue and the place in the song. At most 2000 songs, those around this one. */
    private void save() { StringBuilder b = new StringBuilder(); List<Library.Song> q = queue; if (q.size() > 2000) { int f = Math.max(0, Math.min(index - 200, q.size() - 2000)); q = q.subList(f, f + 2000); b.setLength(0); } for (Library.Song s : q) if (s.id >= 0) b.append(b.length() == 0 ? "" : ",").append(s.id); Library.Song s = song; Library.prefs(this).edit().putString("q", b.toString()).putLong("at", s == null ? -1 : s.id).putLong("pos", position()).putInt("repeat", repeat).putBoolean("shuffle", shuffle).apply(); }
    /** Reads the stored queue. */
    private static synchronized void read(Context c) {
        if (!queue.isEmpty()) return; SharedPreferences p = Library.prefs(c); java.util.Map<Long, Library.Song> m = new java.util.HashMap<>(); for (Library.Song s : Library.songs(c)) m.put(s.id, s); List<Library.Song> l = new ArrayList<>(); for (String x : p.getString("q", "").split(",")) if (!x.isEmpty()) { Library.Song s = m.get(Long.parseLong(x)); if (s != null) l.add(s); } if (l.isEmpty()) return;
        Library.Song s = m.get(p.getLong("at", -1)); int i = s == null ? 0 : Math.max(0, l.indexOf(s)); repeat = p.getInt("repeat", 0); shuffle = p.getBoolean("shuffle", false); queue = l; index = i; song = l.get(i); pos = l.get(i).equals(s) ? p.getLong("pos", 0) : 0; posAt = SystemClock.elapsedRealtime();
    }
}
