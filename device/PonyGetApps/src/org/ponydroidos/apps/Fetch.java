// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.apps;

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
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Fetches the picked apps from F-Droid one after the other, checks who signed them, installs them. Goes on while the setup does. */
public class Fetch extends Service {
    static final int WAIT = 0, LOAD = 1, INSTALL = 2, DONE = 3, BAD = 4;
    /** How far an app is: waiting, loading, installing, done or failed, and why. */
    static final class State { final int step, percent; final String why; State(int s, int p, String w) { step = s; percent = p; why = w; } }
    static final Map<String, State> states = new ConcurrentHashMap<>(); static final CopyOnWriteArrayList<Runnable> watchers = new CopyOnWriteArrayList<>();
    private static final ArrayDeque<App> queue = new ArrayDeque<>(); private static boolean busy; private volatile int last; private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final String FROM = "https://f-droid.org/", DID = "org.ponydroidos.apps.DID"; private static final long MOST = 400L << 20;

    /** Puts apps in the queue. Those already on their way are skipped. */
    static void start(Context c, List<App> l) { synchronized (queue) { for (App a : l) { State s = states.get(a.id); if (s != null && s.step <= INSTALL) continue; queue.add(a); states.put(a.id, new State(WAIT, 0, null)); } } c.startForegroundService(new Intent(c, Fetch.class)); tell(); }
    private static void tell() { ui.post(() -> { for (Runnable r : watchers) r.run(); }); }
    /** Remembers how far an app is, and tells the screen and the notification. */
    private void set(App a, int step, int percent, String why) { states.put(a.id, new State(step, percent, why)); if (step <= INSTALL) getSystemService(NotificationManager.class).notify(1, note(a.name, step == LOAD ? percent : -1)); tell(); }

    /** Nobody connects to this service. */
    @Override public IBinder onBind(Intent i) { return null; }
    /** Starts working through the queue, one app at a time. */
    @Override public int onStartCommand(Intent i, int f, int n) {
        last = n;         getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("get", tr(R.string.app_name), NotificationManager.IMPORTANCE_LOW)); startForeground(1, note(tr(R.string.app_name), -1));
        synchronized (queue) { if (!busy) { busy = true; new Thread(this::work, "fetch").start(); } } return START_NOT_STICKY;
    }
    /** The notification with the bar. */
    private Notification note(String what, int percent) { return new Notification.Builder(this, "get").setSmallIcon(R.drawable.ic_get).setContentTitle(what).setProgress(100, Math.max(0, percent), percent < 0).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE)).build(); }

    /** The phone may be closed meanwhile, it must not fall asleep over it. */
    private void work() { android.os.PowerManager.WakeLock w = getSystemService(android.os.PowerManager.class).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "PonyGetApps:fetch"); w.setReferenceCounted(false); w.acquire(60 * 60000L); try { all(); } finally { w.release(); } }
    /** Goes on until the queue is empty, then ends the service. */
    private void all() {
        while (true) {
            App a; synchronized (queue) { a = queue.poll(); if (a == null) { busy = false; ui.post(() -> { synchronized (queue) { if (!busy && stopSelfResult(last)) stopForeground(true); } }); return; } }
            File f = new File(getCacheDir(), "get.apk");
            try { one(a, f); set(a, DONE, 100, null); }
            catch (Trouble e) { set(a, BAD, 0, e.getMessage()); }
            catch (IOException | JSONException | RuntimeException e) { android.util.Log.w("PonyGetApps", a.id, e); set(a, BAD, 0, tr(e instanceof IOException ? R.string.no_connection : R.string.went_wrong)); }
            catch (InterruptedException e) { set(a, BAD, 0, tr(R.string.went_wrong)); }
            finally { f.delete(); }
        }
    }
    /** Something went wrong that the user should read about. */
    private static final class Trouble extends Exception { Trouble(String s) { super(s); } }

    /** Opens a page at F-Droid. Says nothing about this phone or who asks. */
    private static HttpURLConnection open(String path) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(FROM + path).openConnection(); h.setConnectTimeout(15000); h.setReadTimeout(30000); h.setRequestProperty("User-Agent", "Mozilla/5.0"); int n = h.getResponseCode();
        if (n != 200) { h.disconnect(); throw new IOException("answer " + n); } return h;
    }
    /** Fetches one app and checks it before it is installed. */
    private void one(App a, File f) throws Trouble, IOException, JSONException, InterruptedException {
        set(a, LOAD, 0, null); HttpURLConnection h = open("api/v1/packages/" + a.id); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[65536]; int n;
        try (InputStream i = h.getInputStream()) { while ((n = i.read(x)) > 0 && b.size() < 1 << 20) b.write(x, 0, n); } finally { h.disconnect(); }
        long code = new JSONObject(b.toString("UTF-8")).getLong("suggestedVersionCode") + a.add; PackageManager pm = getPackageManager();
        try { if (pm.getPackageInfo(a.id, 0).getLongVersionCode() >= code) return; } catch (PackageManager.NameNotFoundException e) { /* new here */ }

        h = open("repo/" + a.id + "_" + code + ".apk"); long size = h.getContentLengthLong(), got = 0; int shown = 0;
        try (InputStream i = h.getInputStream(); OutputStream o = new FileOutputStream(f)) {
            if (size > MOST) throw new Trouble(tr(R.string.went_wrong)); if (Math.max(size, a.mb * 1048576L) * 3 > getCacheDir().getUsableSpace()) throw new Trouble(tr(R.string.no_room));
            while ((n = i.read(x)) > 0) { got += n; if (got > MOST) throw new Trouble(tr(R.string.went_wrong)); o.write(x, 0, n); int p = size > 0 ? (int) (got * 100 / size) : 0; if (p > shown) { shown = p; set(a, LOAD, p, null); } }
        } finally { h.disconnect(); }
        if (size > 0 && got != size) throw new IOException("cut off");

        PackageInfo i = pm.getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (i == null || !a.id.equals(i.packageName) || i.getLongVersionCode() != code || !signed(i, a.signer)) throw new Trouble(tr(R.string.not_genuine)); if (i.applicationInfo.minSdkVersion > android.os.Build.VERSION.SDK_INT) throw new Trouble(tr(R.string.too_new));
        set(a, INSTALL, 100, null); install(a, f);
    }
    /** Whether the app was signed by the maker we know. If not, it isn't installed. */
    private static boolean signed(PackageInfo i, String want) {
        if (i.signingInfo == null || i.signingInfo.hasMultipleSigners()) return false; Signature[] s = i.signingInfo.getApkContentsSigners(); if (s == null || s.length != 1) return false;
        try { StringBuilder b = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())) b.append(String.format("%02x", x)); return want.contentEquals(b); } catch (java.security.NoSuchAlgorithmException e) { return false; }
    }
    /** 32 bit where the app has both: it needs less memory. */
    private static String small(File f) throws IOException { try (ZipFile z = new ZipFile(f)) { for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) if (e.nextElement().getName().startsWith("lib/armeabi-v7a/")) return "armeabi-v7a"; } return null; }

    /** Hands the app to Android and waits for the answer. */
    private void install(App a, File f) throws Trouble, IOException, InterruptedException {
        PackageInstaller in = getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); p.setAppPackageName(a.id); p.abiOverride = small(f);
        int id = in.createSession(p); SynchronousQueue<String> answer = new SynchronousQueue<>(); String act = DID + id;
        BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); if (s != PackageInstaller.STATUS_SUCCESS) android.util.Log.w("PonyGetApps", a.id + ": " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); String w = s == PackageInstaller.STATUS_SUCCESS ? "" : tr(s == PackageInstaller.STATUS_FAILURE_STORAGE ? R.string.no_room : s == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ? R.string.too_new : s == PackageInstaller.STATUS_FAILURE_CONFLICT ? R.string.other_one : R.string.went_wrong); new Thread(() -> { try { answer.offer(w, 5, TimeUnit.SECONDS); } catch (InterruptedException e) { /* nobody waits */ } }).start(); } };
        registerReceiver(r, new IntentFilter(act));
        try (PackageInstaller.Session s = in.openSession(id)) {
            try (InputStream i = new FileInputStream(f); OutputStream o = s.openWrite("base.apk", 0, f.length())) { byte[] x = new byte[65536]; int n; while ((n = i.read(x)) > 0) o.write(x, 0, n); s.fsync(o); }
            s.commit(PendingIntent.getBroadcast(this, id, new Intent(act).setPackage(getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender()); String w = answer.poll(5, TimeUnit.MINUTES); if (w == null || !w.isEmpty()) throw new Trouble(w == null ? tr(R.string.went_wrong) : w);
        } finally { unregisterReceiver(r); }
    }
}
