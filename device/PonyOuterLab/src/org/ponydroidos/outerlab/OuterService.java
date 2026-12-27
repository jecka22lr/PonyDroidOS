package org.ponydroidos.outerlab;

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
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Owns the outer panel, side LED and side key. Starts at boot, keeps running with
 * the Lab closed; every setting lives in prefs ("outer") so it survives reboots.
 */
public class OuterService extends Service implements SideKey.Listener {
    static volatile OuterService instance;
    private static final String CHANNEL = "outer";

    final Engine engine = new Engine();
    private SideKey mKey;
    private NowPlaying mNow;
    private PowerManager.WakeLock mWake;
    // PonyDroidOS K5b: OuterLab:render is held only while something moves with the lid closed
    private PowerManager.WakeLock mTick, mEvLock;
    private android.app.AlarmManager mAlarm;
    private PendingIntent mTickPi;
    private boolean mTickSet, mIdlePending;
    private volatile boolean mTickWant;
    private String mWakeWhy = "-";
    private static final String TICK = "org.ponydroidos.outerlab.TICK";
    // PonyDroidOS K5c
    private static final String LEDOFF = "org.ponydroidos.outerlab.LEDOFF";
    private boolean mTorch;
    // PonyDroidOS K5e
    private static final String BTOFF = "org.ponydroidos.outerlab.BTOFF";
    private PendingIntent mBtPi;
    private boolean mCharging, mChargeShown, mPlugKnown, mDeclined;
    private final java.util.Set<String> mAcl = new java.util.HashSet<>();
    private SharedPreferences mP;
    /** Our settings. */
    SharedPreferences prefs() { return mP; }   // K8l: the launcher
    Applets.Nav mNav;
    /** The launcher, made when it is first used. */
    Applets.Nav nav() { if (mNav == null) mNav = new Applets.Nav(this, mH); return mNav; }
    /** The launcher takes the side key unless a call or a notification is on screen. */
    boolean launcherKey() { return mNav != null && mNav.active() && engine.overlay() == null && !engine.showingQueued(); }
    private final Handler mH = new Handler(Looper.getMainLooper());

    // K8x: PonyDroidOS camera viewfinder on the outer screen
    static final String VF_FRAME = "org.ponydroidos.outerlab.VIEWFINDER";

;
    /** Switches the torch, for the launcher. */
    void torchToggle() { toggleTorch(); }   // K9i: the launcher's Torch
    /** Whether the torch is on. */
    boolean torchOn() { return mTorch; }

    /** K9a: a new outer screen picture from the camera's gallery: saved, put in the rotation, shown now. */
    private final BroadcastReceiver mPicRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            byte[] g = i.getByteArrayExtra("gray");
            if (g == null || g.length != Scenes.W * Scenes.H) return;
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "picture.gray"))) { o.write(g); }
            catch (Throwable e) { log("picture: " + e); return; }
            java.util.List<Integer> on = Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT));
            if (!on.contains(Lib.PICTURE)) { on.add(Lib.PICTURE); mP.edit().putString("rot_on", Lib.csv(on)).apply(); }
            gotoScene(Lib.PICTURE);
            log("picture: new");
        }
    };

    /** K8z: with the camera's viewfinder up and the lid closed, the side key belongs to the camera. */
    private boolean camKey(String k) {
        if (mVf == null || mLid != 1) return false;
        sendBroadcast(new Intent("org.ponydroidos.camera.KEY").setPackage("org.ponydroidos.camera").putExtra("key", k)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND), "org.ponydroidos.permission.OUTER_FRAMES");
        log("side key -> camera " + k);
        return true;
    }

    /** K8z: the launcher's Photo / Video: wake the phone (its main screen stays dark), open the camera. */
    void cameraLaunch(boolean video) {
        try { android.provider.Settings.Global.putInt(getContentResolver(), "pony_lid_camera", 1); } catch (Throwable ignored) { }
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            pm.getClass().getMethod("wakeUp", long.class, int.class, String.class).invoke(pm, android.os.SystemClock.uptimeMillis(), 9 /* WAKE_REASON_LID, K9y: the lid reason passes our own rule */, "outerlab:camera");
        } catch (Throwable e) { log("camera wake: " + e); }
        try {
            startActivity(new Intent().setClassName("org.ponydroidos.camera", "net.sourceforge.opencamera.MainActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("pony_lid", mLid == 1).putExtra("pony_video", video));
        } catch (Throwable e) { log("camera start: " + e); }
        mH.postDelayed(() -> { if (mNav != null && mNav.active()) mNav.close(); }, 2500);   // the viewfinder takes over
    }
    private Viewfinder mVf;
    private long mVfEndedAt;   // K9i: frames still queued after "end" must not bring the viewfinder back
    private final Runnable mVfEnd = () -> {
        if (engine.overlay() instanceof Viewfinder) engine.setOverlay(null);   // K9i: any viewfinder, even a stale one
        mVf = null;
        mVfEndedAt = android.os.SystemClock.uptimeMillis();
        applyScene();
        engine.wake();   // draw the normal screen now (a paused engine kept the last camera frame on the panel)
        log("viewfinder off");
    };
    private final BroadcastReceiver mVfRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getBooleanExtra("end", false)) { mH.removeCallbacks(mVfEnd); mH.post(mVfEnd); return; }
            byte[] g = i.getByteArrayExtra("gray");
            int w = i.getIntExtra("w", 0), h = i.getIntExtra("h", 0);
            if (g == null || w * h != g.length || w == 0) return;
            if (engine.overlay() != null && engine.overlay() != mVf) return;   // a call keeps the screen
            if (mVf == null && android.os.SystemClock.uptimeMillis() - mVfEndedAt < 800) return;   // K9i: a late frame after "end"
            if (mVf == null) {
                mVf = new Viewfinder();
                engine.setOverlay(mVf);
                applyFlags(true);
                log("viewfinder on");
            }
            mVf.mirror = mLid == 0;   // lid open: the outer screen faces the subject, so it's a mirror
            mVf.setFrame(g, w, h);
            touch();
            engine.wake();
            mH.removeCallbacks(mVfEnd);
            mH.postDelayed(mVfEnd, 1500);
        }
    };
    private boolean mScreenOn = true;
    /** Real lid switch (SW_LID on gpio-keys): -1 unknown until the first event, 0 open, 1 closed. */
    private int mLid = -1;

    /** Lid open? Uses the real switch once it has reported, the main screen state before that. */
    private boolean lidOpen() { return mLid >= 0 ? mLid == 0 : mScreenOn; }
    private int mPresses;
    private long mWakeUntil;

    /** Just after waking up, the key only wakes and does nothing else. */
    private boolean waking() { return android.os.SystemClock.uptimeMillis() < mWakeUntil; }
    private int mScene;
    final List<String> log = new ArrayList<>();
    volatile Runnable onLog;

    /** Starts the service; Android keeps it running. */
    static void start(Context c) {
        try { c.startService(new Intent(c, OuterService.class)); }   // persistent: no foreground needed
        catch (IllegalStateException e) { c.startForegroundService(new Intent(c, OuterService.class)); }
    }

    @Override public IBinder onBind(Intent i) { return null; }

    /** Gets everything ready: screen, key, light, and what we listen to. */
    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        // PonyDroidOS: persistent system app (oom -800) only needs this if it ever is not persistent
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_PERSISTENT) == 0) {
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, org.ponydroidos.t.Tr.tr(R.string.outer_screen), NotificationManager.IMPORTANCE_MIN));
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, LabActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_fx_fg)
                .setContentTitle(org.ponydroidos.t.Tr.tr(R.string.outer_screen_running))
                .setContentIntent(pi)
                .setOngoing(true)
                .build());
        }

        mP = Lib.prefs(this);
        vpnDnsStart();
        mWake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OuterLab:render");
        mWake.setReferenceCounted(false);
        mTick = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OuterLab:tick");
        mTick.setReferenceCounted(false);
        mEvLock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OuterLab:key");
        mEvLock.setReferenceCounted(false);
        SideKey.evLock = mEvLock;
        mAlarm = getSystemService(android.app.AlarmManager.class);
        mTickPi = PendingIntent.getBroadcast(this, 7, new Intent(TICK).setPackage(getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        registerReceiver(mTickRx, new IntentFilter(TICK));
        // K5e: Bluetooth auto-off, charging screens
        mBtPi = PendingIntent.getBroadcast(this, 9, new Intent(BTOFF).setPackage(getPackageName()),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        registerReceiver(mBtOffRx, new IntentFilter(BTOFF));
        IntentFilter ponyBt = new IntentFilter(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED);
        ponyBt.addAction(android.bluetooth.BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        ponyBt.addAction(android.bluetooth.BluetoothAdapter.ACTION_DISCOVERY_STARTED);
        ponyBt.addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED);
        ponyBt.addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED);
        ponyBt.addAction(android.bluetooth.BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        registerReceiver(mBtRx, ponyBt);
        IntentFilter ponyChg = new IntentFilter(Intent.ACTION_POWER_CONNECTED);
        ponyChg.addAction(Intent.ACTION_POWER_DISCONNECTED);
        registerReceiver(mChgRx, ponyChg);
        registerReceiver(mBattRx, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        // K8x: PonyDroidOS camera viewfinder frames (signature permission: only our ROM-signed camera sends them)
        registerReceiver(mVfRx, new IntentFilter(VF_FRAME), "org.ponydroidos.permission.OUTER_FRAMES", mH);
        registerReceiver(mPicRx, new IntentFilter("org.ponydroidos.outerlab.PICTURE"), "org.ponydroidos.permission.OUTER_FRAMES", mH);   // K9a
        hpInit();   // K6d
        applyTransition();
        btCheck();
        try {
            getSystemService(android.hardware.camera2.CameraManager.class).registerTorchCallback(
                    new android.hardware.camera2.CameraManager.TorchCallback() {
                        @Override public void onTorchModeChanged(String id, boolean on) { mTorch = on; }
                    }, mH);
        } catch (RuntimeException e) { log("torch: " + e.getMessage()); }
        engine.onBusy = () -> { if (Looper.myLooper() == Looper.getMainLooper()) updateWake(); else mH.post(this::updateWake); };
        engine.onFrame = () -> { if (mTickWant) { mTickWant = false; mTick.release(); } };
        if (!mP.getBoolean("simple", false)) {   // the long settings page is gone: what only it could change goes back to normal
            SharedPreferences.Editor e = mP.edit().putBoolean("simple", true);
            for (String k : mP.getAll().keySet()) if (k.matches(Lib.GONE)) e.remove(k);
            if (mP.getInt("idle_mode", 3) == 2) e.remove("idle_mode");
            if (mP.getInt("chg_live", 0) == 4) e.remove("chg_live");
            e.apply();
        }
        mKey = new SideKey(this);
        mKey.start();
        fmpRefresh();   // K8q
        log("side key: " + mKey.device);

        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(mScreenRx, f);

        OuterNotifListener.sink = (icon, app, title, body) -> mH.post(() -> {
            if (!mP.getBoolean("real_notifs", true)) return;
            log("notif: " + app + " / " + title);
            showNotification(icon, app, title, body);
        });

        mNow = new NowPlaying(this, changed -> {
            boolean music = mScene == Lib.NOW_PLAYING || mScene == Lib.LYRICS;
            if (changed && NowPlaying.playing && mP.getBoolean("np_jump", true)) {
                int want = NowPlaying.hasLyrics() ? Lib.LYRICS : Lib.NOW_PLAYING;
                if (mScene != want) { gotoScene(want); log("music started -> " + Lib.SCENES[want]); }
            } else if (changed && !NowPlaying.playing) {   // K8d: paused, hide after the set time
                mPausedAt = android.os.SystemClock.elapsedRealtime();
                npHideRefresh();
            } else if (mScene == Lib.NOW_PLAYING && NowPlaying.playing && NowPlaying.hasLyrics()
                    && mP.getBoolean("np_jump", true) && !mLyrSwitched) {
                mLyrSwitched = true;   // lyrics arrived a moment after the track: switch once per track
                gotoScene(Lib.LYRICS);
            }
            if (!NowPlaying.playing) mLyrSwitched = false;
            else mH.removeCallbacks(mNpHide);   // K8d
        });
        mNow.start();
        if (!mNow.error.isEmpty()) log("now playing: " + mNow.error);
        startCallWatch();
        applySideKeyTiming();
        applyPower();

        engine.onSceneChange = () -> mH.post(() -> { applyFlags(); updateWake(); });
        mScene = mP.getInt("scene", 0); if (!Lib.ORDER.contains(mScene)) mScene = 0;
        sayClock();
        if (mP.getBoolean("outer_running", true)) startOuter();
        applyStealth();
        { android.content.IntentFilter ponyF = new android.content.IntentFilter(Intent.ACTION_POWER_DISCONNECTED);
          ponyF.addAction(Intent.ACTION_POWER_CONNECTED); ponyF.addAction(Intent.ACTION_USER_PRESENT);
          registerReceiver(mPonyPowerRx, ponyF); }   // PonyDroidOS K2c
        motion = new PonyMotion(this, mP);   // PonyDroidOS K7e
        touch();
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "org.ponydroidos.outerlab.STEALTH_TOGGLE".equals(i.getAction())) {
            mP.edit().putBoolean("stealth", !mP.getBoolean("stealth", false)).apply();
            applyStealth();
        }
        return START_STICKY;
    }

    private final android.content.BroadcastReceiver mPonyPowerRx = new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context c, Intent i) {
            android.content.ContentResolver cr = getContentResolver();
            String a = i.getAction(), key;
            if (Intent.ACTION_USER_PRESENT.equals(a)) {
                if (android.provider.Settings.System.getInt(cr, "lockscreen_sounds_enabled", 1) == 0) return;
                key = "pony_unlock_sound";
            } else {
                if (android.provider.Settings.Secure.getInt(cr, "charging_sounds_enabled", 1) == 0) return;
                key = Intent.ACTION_POWER_CONNECTED.equals(a) ? "pony_plug_sound" : "pony_unplug_sound";
            }
            String v = android.provider.Settings.System.getString(cr, key);
            if (v == null) return;   // Android plays its own
            if (v.startsWith("/")) playSound(v);
        }
    };

    /** PonyDroidOS K2c: own volume (pony_fx_volume), own stream (pony_fx_stream), own mute rule (pony_fx_mute).
     *  Same logic as Tweaks' Fx.play; keep them in step. */
    private void playSound(String path) {
        android.content.ContentResolver cr = getContentResolver();
        int vol = android.provider.Settings.System.getInt(cr, "pony_fx_volume", 100);
        if (vol <= 0) return;
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        String mute = android.provider.Settings.System.getString(cr, "pony_fx_mute");
        if (mute == null) mute = "silent";
        if (am != null) {
            int rm = am.getRingerMode();
            if (rm == android.media.AudioManager.RINGER_MODE_SILENT && !"never".equals(mute)) return;
            if (rm == android.media.AudioManager.RINGER_MODE_VIBRATE && "vibrate".equals(mute)) return;
        }
        if (path == null || path.isEmpty()) return;   // K6d: "off"
        if (!new java.io.File(path).canRead()) { log("sound missing: " + path); return; }
        String st = android.provider.Settings.System.getString(cr, "pony_fx_stream");
        int usage = "alarm".equals(st) ? android.media.AudioAttributes.USAGE_ALARM   // K4d: media default
                : "ring".equals(st) ? android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
                : android.media.AudioAttributes.USAGE_MEDIA;
        float v = (vol / 100f) * (vol / 100f);
        android.media.MediaPlayer mp = new android.media.MediaPlayer();
        try {
            mp.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(usage)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mp.setDataSource(path);
            mp.setVolume(v, v);
            mp.setOnCompletionListener(android.media.MediaPlayer::release);
            mp.setOnErrorListener((m, what, extra) -> { m.release(); return true; });
            mp.setOnPreparedListener(android.media.MediaPlayer::start);
            mp.prepareAsync();
        } catch (Exception e) {
            mp.release();
            log("sound: " + e.getMessage());
        }
    }

    /** Stealth: outer screen and light stay dark, with calls or notifications let through if wanted. */
    void applyStealth() {
        boolean on = mP.getBoolean("stealth", false), was = OuterDisplay.stealth;
        OuterDisplay.stealth = on;
        if (on != was) {   // PonyDroidOS K6j: nothing hidden comes back when stealth ends
            engine.dropNotifs();
            if (!on) OuterNotifListener.seenBefore = System.currentTimeMillis();
        }
        if (on) {
            engine.display.setPower(engine.overlay() != null && !OuterDisplay.hidden());
        } else if (was) {
            if (!(mIdle && mP.getInt("idle_mode", 3) == 3)) engine.display.setPower(true);
            engine.wake();
        }
        log("stealth " + (on ? "on" : "off"));
        updateWake();
    }

    // Private DNS server out of the way while a VPN is up, so the VPN's own (split) DNS works. Off unless switched on in Tweaks.
    private static final String K_VPN_SPLIT = "pony_vpn_split_dns";
    private android.net.ConnectivityManager mVpnCm;
    private final java.util.HashSet<android.net.Network> mVpns = new java.util.HashSet<>();
    private final android.net.ConnectivityManager.NetworkCallback mVpnCb = new android.net.ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(android.net.Network n) { mVpns.add(n); vpnDns(); }
        @Override public void onLost(android.net.Network n) { mVpns.remove(n); vpnDns(); }
    };
    private final android.database.ContentObserver mVpnDnsObs = new android.database.ContentObserver(mH) {
        @Override public void onChange(boolean self) { vpnDns(); }
    };

    /** Starts looking for a VPN. */
    private void vpnDnsStart() {
        try {
            getContentResolver().registerContentObserver(android.provider.Settings.System.getUriFor(K_VPN_SPLIT), false, mVpnDnsObs);
            mVpnCm = getSystemService(android.net.ConnectivityManager.class);
            // K10l: a plain request only matches networks that are NOT a VPN, so clear those defaults
            mVpnCm.registerNetworkCallback(new android.net.NetworkRequest.Builder().clearCapabilities()
                    .addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN).build(), mVpnCb, mH);
        } catch (Throwable e) { log("vpn dns: " + e); }
        mH.postDelayed(this::vpnDns, 3000);   // K10l: the phone went off with a VPN up and none came back: restore
    }

    /** Stops that and puts the server back. */
    private void vpnDnsStop() {
        try { mVpnCm.unregisterNetworkCallback(mVpnCb); } catch (Throwable ignored) { }
        try { getContentResolver().unregisterContentObserver(mVpnDnsObs); } catch (Throwable ignored) { }
        mVpns.clear(); vpnDns();
    }

    /** Switches the private DNS server off while a VPN is up, and back on after. */
    private void vpnDns() {
        try {
            android.content.ContentResolver cr = getContentResolver();
            boolean want = !mVpns.isEmpty() && android.provider.Settings.System.getInt(cr, K_VPN_SPLIT, 0) == 1;
            boolean saved = mP.getBoolean("vpn_dns_saved", false);
            String mode = android.provider.Settings.Global.getString(cr, "private_dns_mode");
            if (want && !saved && "hostname".equals(mode)) {   // K10l: Automatic doesn't get in a VPN's way, only a fixed server does
                mP.edit().putBoolean("vpn_dns_saved", true).commit();
                android.provider.Settings.Global.putString(cr, "private_dns_mode", "off");   // the server name stays in its own setting
                log("vpn dns: private DNS off while the VPN is up");
            } else if (!want && saved) {
                if ("off".equals(mode)) android.provider.Settings.Global.putString(cr, "private_dns_mode", "hostname");   // else: changed by hand meanwhile
                mP.edit().remove("vpn_dns_saved").apply();
                log("vpn dns: private DNS back");
            }
        } catch (Throwable e) { log("vpn dns: " + e); }
    }

    /** Lets go of everything. */
    @Override
    public void onDestroy() {
        try { unregisterReceiver(mVfRx); } catch (IllegalArgumentException ignored) { }   // K8x
        try { unregisterReceiver(mPicRx); } catch (IllegalArgumentException ignored) { }   // K9a
        instance = null;
        OuterNotifListener.sink = null;
        unregisterReceiver(mScreenRx);
        try { unregisterReceiver(mPonyPowerRx); } catch (IllegalArgumentException ignored) { }
        if (mNav != null) mNav.shutdown();   // K8o: an open applet lets go of its sensor / visualizer / sounds
        fmpStop("stopping"); if (mFmpRx != null) { try { unregisterReceiver(mFmpRx); } catch (IllegalArgumentException ignored) { } mFmpRx = null; }   // K8q
        mH.removeCallbacksAndMessages(null);
        if (mHpCb != null) getSystemService(android.media.AudioManager.class).unregisterAudioDeviceCallback(mHpCb);   // K6d
        vpnDnsStop();
        mNow.stop();
        stopCallWatch();
        mKey.stop();
        engine.stop();
        engine.display.power(false);
        engine.display.close();
        if (mWake.isHeld()) mWake.release();
        cancelTick();
        SideKey.evLock = null;
        try { unregisterReceiver(mTickRx); } catch (IllegalArgumentException ignored) { }
        for (BroadcastReceiver r : new BroadcastReceiver[] {mBtOffRx, mBtRx, mChgRx, mBattRx}) {   // K5e
            try { unregisterReceiver(r); } catch (IllegalArgumentException ignored) { }
        }
        if (mBtPi != null) mAlarm.cancel(mBtPi);
        super.onDestroy();
    }

    private final BroadcastReceiver mScreenRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            mScreenOn = Intent.ACTION_SCREEN_ON.equals(i.getAction());
            log("main screen " + (mScreenOn ? "ON" : "OFF"));
            applyFlags();
            touch();
        }
    };

    private boolean mLyrSwitched;

    // PonyDroidOS K8d: paused music leaves the rotation after a user-set time (Never, right away, 1-30 min)
    private long mPausedAt;
    private static final long[] NP_HIDE_MS = {-1, 0, 60_000, 300_000, 900_000, 1_800_000};
    /** After how long a paused song goes away. */
    long npHideMs() {
        int i = mP.getInt("np_hide_min", mP.getBoolean("np_hide", false) ? 1 : 3);
        return NP_HIDE_MS[Math.max(0, Math.min(NP_HIDE_MS.length - 1, i))];
    }
    /** Whether it has. */
    boolean npHidden() {
        long ms = npHideMs();
        return !NowPlaying.playing && ms >= 0 && android.os.SystemClock.elapsedRealtime() - mPausedAt >= ms;
    }
    private final Runnable mNpHide = () -> {
        boolean music = mScene == Lib.NOW_PLAYING || mScene == Lib.LYRICS;
        if (music && npHidden()) { log("paused music hidden"); nextInRotation(); }
    };
    /** Plans when it goes away. */
    void npHideRefresh() {
        mH.removeCallbacks(mNpHide);
        long ms = npHideMs();
        if (!NowPlaying.playing && ms >= 0) mH.postDelayed(mNpHide, Math.max(0, mPausedAt + ms - android.os.SystemClock.elapsedRealtime()));
    }

    // ------------------------------------------------------------ brightness

    private int mLastBright = -2;

    /** Whether it is night, for the darker screen. */
    private boolean night() {
        if (!mP.getBoolean("night_dim", false)) return false;
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        int from = 22, to = 7;
        return from == to || (from < to ? h >= from && h < to : h >= from || h < to);
    }

    /** Day or night brightness to the kernel node; checked every minute for the night switch. */
    private volatile boolean mTorchPanel;   // K9x: torch: the panel at full brightness, night or not
    /** The torch wants the panel at full brightness. */
    void torchPanel(boolean on) { mTorchPanel = on; applyBrightness(); }
    /** How long ago the last key in the launcher was. */
    long launcherIdleMs() { return mNav == null ? Long.MAX_VALUE : android.os.SystemClock.uptimeMillis() - mNav.lastKey; }

    /** Sets the brightness for now. */
    void applyBrightness() {
        int b = mTorchPanel ? 255 : Math.max(1, night() ? 20 : mP.getInt("panel_bright", 86));
        if (b == mLastBright) return;
        mLastBright = b;
        OuterDisplay.brightness = b;
        if (!OuterDisplay.brightnessAvailable()) { log("brightness: kernel node missing"); return; }
        OuterDisplay.applyBrightness();
        log("brightness " + b + (night() ? " (night)" : ""));
    }

    /** Sets it even if it seems to be right. */
    void forceBrightness() { mLastBright = -2; applyBrightness(); }

    private final Runnable mBrightTick = new Runnable() {
        @Override public void run() { applyBrightness(); if (engine.running()) mH.postDelayed(this, 60_000); }
    };

    // ------------------------------------------------------------ outer screen

    /** Outer screen on. */
    void startOuter() {
        applyFlags();
        if (mChargeShown) engine.setResting(liveFluid()); else applyScene();   // K5e
        engine.start();
        if (!engine.running()) { log("start failed: " + engine.display.lastError); return; }
        mP.edit().putBoolean("outer_running", true).apply();
        mH.removeCallbacks(mBrightTick);
        mH.postDelayed(mBrightTick, 60_000);

        updateWake();
        log("outer started");
    }

    /** Turns the picture the right way up. */
    void applyFlags() { applyFlags(false); }

    /** force = also apply a pending flip (mode changes). Orientation-free scenes keep their flip until then. */
    void applyFlags(boolean force) {
        OuterDisplay d = engine.display;
        boolean want = lidOpen();
        if (force || !engine.current().orientationFree()) d.flip180 = want;
        if (!mIdle) engine.targetFps = 30;
    }

    /** The clock's name, for the row in Settings. */
    private void sayClock() { try { android.provider.Settings.System.putString(getContentResolver(), "pony_outer_clock", PonyFaces.FACES[Math.max(0, Math.min(PonyFaces.FACES.length - 1, mP.getInt("clock", 0)))]); } catch (RuntimeException e) { log("clock name: " + e); } }

    /** Something was changed on the settings page. */
    void settingChanged(String key) {
        switch (key) {
            case "clock": case "own_words": applyScene(); sayClock(); break;
            case "rot_on": if (!inRotation(mScene)) nextInRotation(); break;
            case "panel_bright": case "night_dim": forceBrightness(); break;
            case "idle_mode": touch(); break;
            case "stealth": applyStealth(); break;
            case "chg_screen": applyCharging(); break;
            case "fmp_word": fmpRefresh(); break;
            default:   // read when it is needed
        }
    }

    /** The screen that is shown. */
    int scene() { return mScene; }

    /** Shows the chosen screen. */
    void applyScene() {
        if (mNav != null && mNav.active()) { engine.setResting(mNav.top()); return; }   // K8l: the launcher stays up
        Typeface tf = Typeface.DEFAULT;
        int speed = 40;
        Scenes.Scene s;
        switch (mScene) {
            case 3: s = new Scenes.Ball(); break;
            case 4: s = new Scenes.Stars(); break;
            case Lib.NOW_PLAYING:
                s = new Scenes.NowPlayingScene(Lib.npTemplates(), tf, speed);
                break;
            case Lib.LYRICS:
            {
                Scenes.Lyrics l = new Scenes.Lyrics(tf, speed, true, 0,
                        Lib.npTemplates());
                l.size1 = 16;
                l.size2 = 12;
                l.sizeOne = 22;
                s = l;
                break;
            }
            case Lib.PICTURE: s = new PictureScene(this); break;   // K9a
            case Lib.NOTIFS:
                s = notifList(tf, speed);
                break;
            default: s = PonyFaces.face(mP);
        }
        engine.setResting(s);
    }

    /** Goes to a screen. */
    void gotoScene(int id) {
        mScene = id;
        mP.edit().putInt("scene", id).apply();
        if (mIdle) exitIdle(false);
        applyScene();
        log("scene -> " + Lib.SCENES[id]);
        // show the new mode first, then turn it the right way up
        mH.removeCallbacks(mFlipLater);
        mH.postDelayed(mFlipLater, 350);

        touch();
    }

    private final Runnable mFlipLater = () -> applyFlags(true);

    // ------------------------------------------------------------ PonyDroidOS K5e: transitions, charging, call ended, BT

    /** How one screen makes place for another. */
    void applyTransition() {
    }

    /** The screen shown while charging. */
    private Scenes.Scene liveFluid() {   // K7a: the charging screen picked in the gallery
        Scenes.Scene s = PonyFaces.liveCharge(mP, mP.getInt("chg_live", 0), Typeface.DEFAULT);
        return s;
    }

    /** What is shown when plugged in or out, or null. */
    private Scenes.Scene plugScene(boolean in) {
        return new PonyWater.Water(in ? 1 : 2, 4000, true, true, Typeface.DEFAULT);
    }

    /** What is shown after a call, or null. */
    private Scenes.Scene callEndedScene(String title, String bottom) {
        return new PonyScenes.CallEnded(title, bottom, Typeface.DEFAULT, 3000);
    }

    /** Shows something for a while. */
    private void showEvent(Scenes.Scene s) {
        if (s == null) return;
        if (!engine.running()) startOuter();
        touch();
        engine.enqueue(s);
    }

    /** Charging screen on while plugged in (if wanted), the normal screen otherwise. */
    void applyCharging() {
        boolean want = mCharging && mP.getBoolean("chg_screen", true);
        if (want) { mChargeShown = true; if (!mIdle && engine.running()) engine.setResting(liveFluid()); }
        else if (mChargeShown) { mChargeShown = false; if (!mIdle && engine.running()) applyScene(); }
    }

    /** The charger was plugged in or out. */
    private void onPlug(boolean in) {
        mCharging = in;
        PonyScenes.charging = in;
        if (!in && mChargeShown) { mChargeShown = false; applyScene(); }
        Scenes.Scene old = engine.dropPlug();   // K5g: a quick plug / unplug cuts the running animation short
        Scenes.Scene next = plugScene(in);
        showEvent(next);
        applyCharging();
        log(in ? "plugged in" : "unplugged");
    }

    private final BroadcastReceiver mChgRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { onPlug(Intent.ACTION_POWER_CONNECTED.equals(i.getAction())); }
    };

    private final BroadcastReceiver mBattRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int l = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
            int sc = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
            if (l >= 0 && sc > 0) PonyScenes.level = l * 100 / sc;
            PonyScenes.voltageMv = i.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 0);
            boolean plugged = i.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0;
            PonyScenes.charging = plugged;
            android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);   // K7a
            if (bm != null) {
                int ua = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (ua != Integer.MIN_VALUE) PonyScenes.currentMa = Math.abs(ua) > 5000 ? ua / 1000 : ua;
                // Only the charging screen shows time to full; don't ask the health HAL while on battery
                PonyFaces.fullMs = plugged ? bm.computeChargeTimeRemaining() : -1;
            }
            if (!mPlugKnown) { mPlugKnown = true; mCharging = plugged; applyCharging(); }
        }
    };

    /** Bluetooth auto-off: on, but nothing connected, pairing or searching for N minutes -> off. */
    void btCheck() {
        if (mAlarm == null || mBtPi == null) return;
        mAlarm.cancel(mBtPi);
        android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled() || btBusy(a)) return;
        mAlarm.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                android.os.SystemClock.elapsedRealtime() + 10 * 60_000L, mBtPi);
    }

    /** Whether Bluetooth is being used. */
    private boolean btBusy(android.bluetooth.BluetoothAdapter a) {
        if (!mAcl.isEmpty() || a.isDiscovering()) return true;
        for (int prof : new int[] {android.bluetooth.BluetoothProfile.A2DP, android.bluetooth.BluetoothProfile.HEADSET,
                4 /* HID host */, android.bluetooth.BluetoothProfile.HEARING_AID}) {
            try { if (a.getProfileConnectionState(prof) == android.bluetooth.BluetoothProfile.STATE_CONNECTED) return true; }
            catch (RuntimeException ignored) { }
        }
        return false;
    }

    private final BroadcastReceiver mBtRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String act = i.getAction();
            android.bluetooth.BluetoothDevice d = i.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
            if (android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED.equals(act) && d != null) mAcl.add(d.getAddress());
            else if (android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(act) && d != null) mAcl.remove(d.getAddress());
            else if (android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED.equals(act)) mAcl.clear();
            btCheck();
        }
    };

    private final BroadcastReceiver mBtOffRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            if (a == null || !a.isEnabled()) return;
            if (btBusy(a)) { btCheck(); return; }
            log("bluetooth off: nothing connected for " + 10 + " min");
            a.disable();
        }
    };

    // ------------------------------------------------------------ PonyDroidOS K7a: gallery previews

    private boolean mPreviewing;

    /** The gallery's selected tile, live on the outer screen (wakes it even with the lid open). */
    void preview(Scenes.Scene s) {
        mPreviewing = true;
        if (!engine.running()) startOuter();
        touch();
        mH.removeCallbacks(mIdleRun);
        engine.paused = false;
        if (!engine.display.powered()) { engine.display.setPower(true); }
        engine.setResting(s);
    }

    /** Leaving the gallery: the normal screen, and the lid / stealth rules for the panel, come back. */
    void endPreview() {
        if (!mPreviewing) return;
        mPreviewing = false;
        if (mChargeShown) engine.setResting(liveFluid()); else applyScene();
        applyPower();
        if (OuterDisplay.hidden()) { engine.display.setPower(false); }
        touch();
    }

;

    // ------------------------------------------------------------ PonyDroidOS K6d: headphones

    static volatile boolean mediaSpeaker;
    private final java.util.HashSet<Integer> mHpIds = new java.util.HashSet<>();
    private android.media.AudioDeviceCallback mHpCb;

    /** Whether it is something with headphones. */
    static boolean isHp(android.media.AudioDeviceInfo d) {
        if (!d.isSink()) return false;
        switch (d.getType()) {
            case android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET:
            case android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
            case android.media.AudioDeviceInfo.TYPE_USB_HEADSET:
            case android.media.AudioDeviceInfo.TYPE_USB_DEVICE:
            case android.media.AudioDeviceInfo.TYPE_LINE_ANALOG:
                return true;
        }
        return false;
    }

    /** Media to the speaker while headphones stay in (AudioSystem.setForceUse FOR_MEDIA, FORCE_SPEAKER / NONE). */
    static void setMediaSpeaker(boolean on) {
        try {
            Class.forName("android.media.AudioSystem").getMethod("setForceUse", int.class, int.class)
                    .invoke(null, 1 /* FOR_MEDIA */, on ? 1 /* FORCE_SPEAKER */ : 0 /* FORCE_NONE */);
            mediaSpeaker = on;
        } catch (Exception e) {
            OuterService s = instance;
            if (s != null) s.log("media speaker: " + e);
        }
    }

    /** Which ones are in already when we start. */
    private void hpInit() {
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        for (android.media.AudioDeviceInfo d : am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS))
            if (isHp(d)) mHpIds.add(d.getId());
        if (mHpIds.isEmpty()) hpKeyTones(false);   // put key tones back if we rebooted with headphones in
        mHpCb = new android.media.AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(android.media.AudioDeviceInfo[] ds) {
                for (android.media.AudioDeviceInfo d : ds) if (isHp(d) && mHpIds.add(d.getId())) hpPlug(d, true);
            }
            @Override public void onAudioDevicesRemoved(android.media.AudioDeviceInfo[] ds) {
                for (android.media.AudioDeviceInfo d : ds) if (mHpIds.remove(d.getId())) hpPlug(d, false);
            }
        };
        am.registerAudioDeviceCallback(mHpCb, mH);
    }

    /** Headphones went in or out: card, sound and key tones. */
    private void hpPlug(android.media.AudioDeviceInfo d, boolean in) {
        android.content.ContentResolver cr = getContentResolver();
        String label = hpLabel(d);
        log((in ? "headphones in: " : "headphones out: ") + label);
        if (in && mHpIds.size() > 1) return;    // a DAC shows up more than once; act on the first
        if (!in && !mHpIds.isEmpty()) return;
        if (!in && mediaSpeaker) setMediaSpeaker(false);
        if (d.getType() == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
                || d.getType() == android.media.AudioDeviceInfo.TYPE_USB_DEVICE) {   // K6g
            if (in) mH.postDelayed(this::dacNudge, 1200);
            else sysprop("sys.ponydroidos.dac_ok", "0");
        }
        hpKeyTones(in);
        if (in)
            android.widget.Toast.makeText(this, label, android.widget.Toast.LENGTH_LONG).show();
        if (android.provider.Settings.Secure.getInt(cr, "charging_sounds_enabled", 1) != 0)
            mH.postDelayed(() -> playSound(hpSound(in)), 350);   // routing settles first, so it plays where you listen
    }

    // ------------------------------------------------------------ PonyDroidOS K6g: bit-perfect DAC volume

    /** Sets a system property. */
    static void sysprop(String k, String v) {
        try { Class.forName("android.os.SystemProperties").getMethod("set", String.class, String.class).invoke(null, k, v); }
        catch (Exception e) { OuterService s = instance; if (s != null) s.log("setprop " + k + ": " + e); }
    }

    /** Makes the audio service re-apply media volume to the DAC (a step away and back). */
    void dacNudge() {
        final android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        final int s = android.media.AudioManager.STREAM_MUSIC;
        final int v = am.getStreamVolume(s), mx = am.getStreamMaxVolume(s);
        if (v <= 0) return;
        am.setStreamVolume(s, v < mx ? v + 1 : v - 1, 0);
        mH.postDelayed(() -> am.setStreamVolume(s, v, 0), 800);
    }

    /** "USB audio: CX31993 384Khz HIFI AUDIO" + "up to 192 kHz, 16-bit", or "Headphones" / "Headset". */
    private static String hpLabel(android.media.AudioDeviceInfo d) {
        int t = d.getType();
        if (t != android.media.AudioDeviceInfo.TYPE_USB_HEADSET && t != android.media.AudioDeviceInfo.TYPE_USB_DEVICE)
            return t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ? "Headset connected" : "Headphones connected";
        String n = String.valueOf(d.getProductName()).replaceFirst("^USB-Audio - ", "").trim();
        int rate = 0, bits = 0;
        for (int r : d.getSampleRates()) rate = Math.max(rate, r);
        for (int e : d.getEncodings()) {
            int b = e == android.media.AudioFormat.ENCODING_PCM_16BIT ? 16
                    : e == 21 /* PCM_24BIT_PACKED */ ? 24
                    : e == 22 /* PCM_32BIT */ || e == android.media.AudioFormat.ENCODING_PCM_FLOAT ? 32 : 0;
            bits = Math.max(bits, b);
        }
        String spec = rate > 0 ? "\nup to " + (rate % 1000 == 0 ? String.valueOf(rate / 1000) : String.format(Locale.US, "%.1f", rate / 1000f))
                + " kHz" + (bits > 0 ? ", " + bits + "-bit" : "") : "";
        return "USB audio: " + (n.isEmpty() || "null".equals(n) ? "DAC" : n) + spec;
    }

    /** Same sounds as plugging in the charger (Tweaks picks them). */
    private String hpSound(boolean in) {
        android.content.ContentResolver cr = getContentResolver();
        String v = android.provider.Settings.System.getString(cr, in ? "pony_plug_sound" : "pony_unplug_sound");
        if (in && (v == null || "android".equals(v))) v = android.provider.Settings.Global.getString(cr, "charging_started_sound");
        return v != null && v.startsWith("/") ? v : "";
    }

    /** Key and touch tones off while headphones are in; the old values come back when they're out. */
    private void hpKeyTones(boolean in) {
        android.content.ContentResolver cr = getContentResolver();
        if (in && !mP.contains("hp_saved_fx")) {
            mP.edit().putInt("hp_saved_fx", android.provider.Settings.System.getInt(cr, "sound_effects_enabled", 1))
                    .putInt("hp_saved_dtmf", android.provider.Settings.System.getInt(cr, "dtmf_tone", 1)).commit();
            android.provider.Settings.System.putInt(cr, "sound_effects_enabled", 0);
            android.provider.Settings.System.putInt(cr, "dtmf_tone", 0);
        } else if (!in && mP.contains("hp_saved_fx")) {
            android.provider.Settings.System.putInt(cr, "sound_effects_enabled", mP.getInt("hp_saved_fx", 1));
            android.provider.Settings.System.putInt(cr, "dtmf_tone", mP.getInt("hp_saved_dtmf", 1));
            mP.edit().remove("hp_saved_fx").remove("hp_saved_dtmf").commit();
        }
    }

    // ------------------------------------------------------------ PonyDroidOS K5c: lid-open side key

    /** Switches the torch. */
    private void toggleTorch() {
        try {
            android.hardware.camera2.CameraManager cm = getSystemService(android.hardware.camera2.CameraManager.class);
            for (String id : cm.getCameraIdList()) {
                Boolean f = cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (f != null && f) { cm.setTorchMode(id, !mTorch); log("torch " + (mTorch ? "off" : "on")); return; }
            }
            log("torch: this phone has no flash");
        } catch (Exception e) { log("torch: " + e.getMessage()); }
    }

    // ------------------------------------------------------------ PonyDroidOS K5b: let the phone sleep

    /** Hold the CPU only while something on the panel moves with the lid closed, a notification or call
     *  plays, the idle countdown runs, or an LED effect runs. The OLED keeps its last frame by itself,
     *  so a still panel needs nothing; a still clock gets one alarm wake-up a minute. */
    void updateWake() {
        if (mAlarm == null) return;
        boolean lidClosed = !lidOpen();
        boolean show = engine.running() && engine.display.powered() && !OuterDisplay.hidden() && !engine.blackout;
        // K10c: a queued card only moves (and ends) while the panel draws; paused with the lid open it waited, CPU held, until the lid closed
        boolean busy = engine.running() && (engine.overlay() != null
                || ((engine.queued() > 0 || engine.showingQueued()) && show && !engine.paused));
        boolean moving = !engine.paused && !(engine.slowStill && engine.current().still());
        String why = "";
        if (busy) why = "notification/call";
        else if (show && lidClosed && mIdlePending) why = "idle countdown";
        else if (show && lidClosed && moving) why = "animation (" + Lib.SCENES[Math.max(0, Math.min(Lib.SCENES.length - 1, mScene))] + ")";
        boolean hold = !why.isEmpty();
        if (hold) { if (!mWake.isHeld()) mWake.acquire(); }
        else if (mWake.isHeld()) mWake.release();
        if (!why.equals(mWakeWhy)) { mWakeWhy = why; log(hold ? "cpu held: " + why : "cpu free to sleep"); }
        if (!hold && show && lidClosed) scheduleTick(); else cancelTick();
        engine.bgCores = lidClosed;
    }

    /** Next minute boundary: wake, draw one frame (the clock), sleep again. */
    private void scheduleTick() {
        if (mTickSet) return;
        long now = System.currentTimeMillis();
        mAlarm.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, now - now % 60_000 + 60_250, mTickPi);
        mTickSet = true;
    }

    /** Cancels the next wake-up for the clock. */
    private void cancelTick() {
        if (!mTickSet) return;
        mAlarm.cancel(mTickPi);
        mTickSet = false;
    }

    private final BroadcastReceiver mTickRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            mTickSet = false;
            mTick.acquire(1000);   // released after the next frame is pushed, at most 1 s
            mTickWant = true;
            applyBrightness();
            engine.wake();
            updateWake();
        }
    };

    // ------------------------------------------------------------ resting (idle) screen

    private boolean mIdle;
    private final Runnable mIdleRun = this::enterIdle;

    /** Any activity: leave idle and restart the countdown. */
    void touch() {
        if (mIdle) exitIdle(true);
        mH.removeCallbacks(mIdleRun);
        mIdlePending = false;
        int mode = mP.getInt("idle_mode", 3);
        if (mode != 0 && engine.running()) {
            mH.postDelayed(mIdleRun, 10 * 1000L);
            mIdlePending = true;   // K5b: keep the CPU up until the countdown has run
        }
        updateWake();
    }

    /** Nothing happened for a while: goes to the resting screen. */
    private void enterIdle() {
        int mode = mP.getInt("idle_mode", 3);
        if (mode == 0 || mIdle || !engine.running()) return;
        if (mNav != null && mNav.active()) {   // K8l: an open applet stays up for 3 min after the last key
            if ((mNav.appletScene instanceof Applets.Busy && ((Applets.Busy) mNav.appletScene).busy())   // K8q: recording
                    || (mNav.appletScene != null && android.os.SystemClock.uptimeMillis() - mNav.lastKey < 180_000)) {
                mH.postDelayed(mIdleRun, 10_000); return;
            }
            mNav.close();
        }
        mIdlePending = false;
        // K8o: never rest during a call (the call card is the overlay), any more than over a queued notification
        if (engine.overlay() != null || engine.showingQueued() || engine.queued() > 0) { mIdlePending = true; mH.postDelayed(mIdleRun, 5000); return; }
        mIdle = true;
        if (mode == 3) {
            engine.display.setPower(false);
        } else {
            engine.setResting(PonyFaces.face(mP));
            engine.targetFps = 2;
            mH.post(() -> applyFlags(true));
        }
        log("resting screen");
        updateWake();
    }

    /** Leaves the resting screen. */
    private void exitIdle(boolean restoreScene) {
        mIdle = false;
        if (!engine.display.powered()) { engine.display.setPower(true); }
        engine.wake();
        engine.targetFps = 30;
        if (restoreScene) { if (mChargeShown) engine.setResting(liveFluid()); else applyScene();   // K5e
            mH.post(() -> applyFlags(true)); }
        log("awake");
        updateWake();
    }

    // ------------------------------------------------------------ rotation

    /** Whether a screen is part of the round. */
    boolean inRotation(int id) { return Lib.ints(mP.getString("rot_on", Lib.DEFAULT_ROT)).contains(id); }

    /** Whether it has something to show now; without music there is no point in the lyrics. */
    private boolean eligible(int id) {
        if (!inRotation(id)) return false;
        boolean music = id == Lib.NOW_PLAYING || id == Lib.LYRICS;
        if (music && npHidden()) return false;   // K8d
        if (id == Lib.LYRICS && !NowPlaying.hasLyrics()) return false;
        return true;
    }

    /** The next screen. */
    void nextInRotation() {
        if (mNav != null && mNav.active()) return;   // K8l: no auto-advance under the launcher
        if (mChargeShown && !mIdle) { mChargeShown = false; applyScene(); log("charging screen left"); return; }   // K5e
        List<Integer> o = Lib.ORDER;
        int cur = o.indexOf(mScene);
        for (int i = 1; i <= o.size(); i++) {
            int id = o.get((cur + i + o.size()) % o.size());
            if (eligible(id)) {
                if (id != mScene) gotoScene(id);
                break;
            }
        }

    }

    // ------------------------------------------------------------ notifications

    private final Scenes.NotifSource mNotifSrc = new Scenes.NotifSource() {
        @Override public List<Scenes.NotifItem> snapshot() { return OuterNotifListener.snapshot(); }
        @Override public void dismiss(String key) { OuterNotifListener.dismiss(key); log("dismissed " + key); }
    };

    /** The list of notifications as a screen. */
    private Scenes.Scene notifList(Typeface tf, int speed) {
        Scenes.Scene end = new Scenes.Text("That's all!", tf, 14);
        Scenes.NotifList l = new Scenes.NotifList(mNotifSrc, tf, Scenes.Intro.values()[0],
                Scenes.Layout.values()[0], true, speed,
                end, 3 * 1000L, 1 == 1,
                "No notifications");
        l.onDone = () -> mH.post(() -> { if (mScene == Lib.NOTIFS) nextInRotation(); });
        if (!OuterNotifListener.connected) log("notifications mode: listener not connected");
        return l;
    }

    /** Shows a notification. */
    void showNotification(Drawable icon, String app, String title, String body) {
        if (OuterDisplay.stealth) return;   // K6j: hidden now = not replayed later
        if (!engine.running()) startOuter();
        touch();
        Scenes.Intro intro = Scenes.Intro.values()[0];
        Scenes.Layout layout = Scenes.Layout.values()[0];
        Scenes.Notification n = new Scenes.Notification(icon, app, title, body, Typeface.DEFAULT, intro, layout,
                true, 40);
        engine.enqueue(n);
    }

    // ------------------------------------------------------------ calls

    private android.telephony.TelephonyManager mTm;
    private Scenes.CallCard mCall;
    private long mRingAt;
    private boolean mLidClosedDuringRing;

    @SuppressWarnings("deprecation")
    private final android.telephony.PhoneStateListener mCallL = new android.telephony.PhoneStateListener() {
        @Override public void onCallStateChanged(int state, String number) { onCallState(state, number); }
    };

    /** Starts following calls. */
    @SuppressWarnings("deprecation")
    private void startCallWatch() {
        try {
            mTm = getSystemService(android.telephony.TelephonyManager.class);
            mTm.listen(mCallL, android.telephony.PhoneStateListener.LISTEN_CALL_STATE);
        } catch (RuntimeException e) {
            log("calls: " + e.getMessage());
        }
    }

    /** Stops following calls. */
    @SuppressWarnings("deprecation")
    private void stopCallWatch() {
        if (mTm != null) try { mTm.listen(mCallL, android.telephony.PhoneStateListener.LISTEN_NONE); } catch (RuntimeException ignored) { }
        engine.setOverlay(null);
    }

    /** A call rings, begins or ends. */
    private void onCallState(int state, String number) {
        if (!mP.getBoolean("call_card", true)) { engine.setOverlay(null); mCall = null; return; }
        switch (state) {
            case android.telephony.TelephonyManager.CALL_STATE_RINGING: {
                if (mCall == null || !mCall.ringing) {
                    mCall = new Scenes.CallCard(Typeface.DEFAULT, 40);
                    mRingAt = android.os.SystemClock.uptimeMillis();
                    mLidClosedDuringRing = !lidOpen();
                }
                if (number != null && !number.isEmpty()) {
                    mCall.number = number;
                    mCall.who = contactName(number);
                }
                if (!engine.running()) startOuter();
                if (mIdle) exitIdle(true);
                if (!engine.display.powered()) engine.display.setPower(true);
                engine.setOverlay(mCall);
                mH.post(() -> applyFlags(true));
                touch();   // K8o: a call is activity: the resting countdown starts over
                log("call: ringing " + (mCall.who.isEmpty() ? mCall.number : mCall.who));
                break;
            }
            case android.telephony.TelephonyManager.CALL_STATE_OFFHOOK:
                if (mCall != null) {
                    mCall.ringing = false;
                    if (mCall.answeredAt < 0) mCall.answeredAt = android.os.SystemClock.elapsedRealtime();
                    engine.setOverlay(mCall);
                    touch();   // K8o
                }
                log("call: off hook");
                break;
            default: {
                Scenes.Scene ended = null;   // K5e: call ended / missed / declined animation
                if (mCall != null) {
                    log("call: ended");
                    if (mCall.answeredAt >= 0) {
                        long sec = (android.os.SystemClock.elapsedRealtime() - mCall.answeredAt) / 1000;
                        ended = callEndedScene("Call ended", String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60));
                    } else {
                        String w = mCall.who.isEmpty() ? mCall.number : mCall.who;
                        ended = callEndedScene(mDeclined ? "Declined" : "Missed call", w.isEmpty() ? "Unknown" : w);
                    }
                }
                mDeclined = false;
                mCall = null;
                engine.setOverlay(null);
                touch();
                if (ended != null) engine.enqueue(ended);
            }
        }
    }

    /** The name that goes with a number. */
    private String contactName(String number) {
        android.database.Cursor c = null;
        try {
            android.net.Uri u = android.net.Uri.withAppendedPath(
                    android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(number));
            c = getContentResolver().query(u, new String[] {android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME},
                    null, null, null);
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException e) {
            log("contacts: " + e.getMessage());
        } finally {
            if (c != null) c.close();
        }
        return "";
    }

    /** Whether a call is ringing. */
    private boolean ringing() { return mCall != null && mCall.ringing; }

    /** PonyDroidOS K5c: side key tap while ringing silences (harmless if accidental), not in the first moments. */
    private boolean callTap() {
        if (!ringing()) return false;
        long since = android.os.SystemClock.uptimeMillis() - mRingAt;
        if (since < 1500) { log("call: tap ignored (" + since + " ms in)"); return true; }
            try { getSystemService(android.telecom.TelecomManager.class).silenceRinger(); mCall.silenced = true; log("call: silenced"); }
            catch (RuntimeException e) { log("silence: " + e.getMessage()); }
        return true;
    }

    /** Side key hold while ringing: decline. */
    private boolean callHold() {
        if (!ringing()) return false;
        declineCall();
        return true;
    }

    /** Opening the lid on a call you saw on the outer screen answers it. */
    private void callLid(boolean open) {
        // PonyDroidOS K5d3: closing the lid on an ongoing call hangs up (not on speaker or a headset)
        if (!open && !ringing() && mP.getBoolean("lid_end_call", true)) {
            try {
                android.telecom.TelecomManager tm = getSystemService(android.telecom.TelecomManager.class);
                android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
                @SuppressWarnings("deprecation")
                boolean handsFree = am.isSpeakerphoneOn() || am.isBluetoothScoOn() || am.isWiredHeadsetOn();
                if (tm.isInCall() && !handsFree) { declineCall(); log("call: ended by closing the lid"); }
                else if (tm.isInCall()) log("call: lid closed, kept (speaker/headset)");
            } catch (RuntimeException e) { log("lid end: " + e.getMessage()); }
            return;
        }
        if (!ringing()) return;
        if (!open) { mLidClosedDuringRing = true; return; }
        if (!mLidClosedDuringRing || !mP.getBoolean("lid_answer", true)) return;
        try {
            getSystemService(android.telecom.TelecomManager.class).acceptRingingCall();
            log("call: answered by opening the lid");
        } catch (RuntimeException e) {
            log("answer: " + e.getMessage());
        }
    }

    /** Refuses the call. */
    @SuppressWarnings("deprecation")
    private void declineCall() {
        mDeclined = true;   // K5e
        boolean ok = false;
        try { ok = getSystemService(android.telecom.TelecomManager.class).endCall(); }
        catch (RuntimeException e) { log("endCall: " + e.getMessage()); }
        if (!ok) ok = injectKey(android.view.KeyEvent.KEYCODE_ENDCALL);   // same as pressing End
        log("call: declined" + (ok ? "" : " (failed)"));
    }

    /** System-uid key injection (End key fallback for declining). */
    private boolean injectKey(int code) {
        try {
            Object im = android.hardware.input.InputManager.class.getMethod("getInstance").invoke(null);
            java.lang.reflect.Method inj = im.getClass().getMethod("injectInputEvent", android.view.InputEvent.class, int.class);
            long t = android.os.SystemClock.uptimeMillis();
            for (int action : new int[] {android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP}) {
                android.view.KeyEvent ev = new android.view.KeyEvent(t, t, action, code, 0);
                inj.invoke(im, ev, 0);
            }
            return true;
        } catch (Exception e) {
            log("inject: " + e);
            return false;
        }
    }

    // ------------------------------------------------------------ side key

    @Override public void onRaw(boolean down) {
        if (down) {
            if (mIdle) mWakeUntil = android.os.SystemClock.uptimeMillis() + 900;   // waking press does nothing else
            touch();
        }
        if (mNav != null) { if (down && launcherKey() && !waking() && !sideKeyBlocked()) mNav.press(); else mNav.release(); }   // K10v
        mPresses += down ? 1 : 0;
        log("key " + (down ? "DOWN" : "UP") + " (#" + mPresses + ")");
    }

    /** Power use: pause rendering while the lid is open, 1 fps for still screens (both options, on by default). */
    void applyPower() {
        engine.slowStill = true;
        boolean pause = mLid == 0;   // K8l: on by default (battery)
        if (pause != engine.paused) log(pause ? "lid open: outer rendering paused" : "outer rendering resumed");
        engine.paused = pause;
        engine.wake();
        updateWake();
    }

    /** How long a hold and how quick a double tap has to be. */
    void applySideKeyTiming() {
        SideKey.doubleMs = 350;
        SideKey.holdMs = 600;
    }

    /** With the lid open the side key does nothing (it's easy to squeeze while holding the phone). */
    private boolean sideKeyBlocked() {
        if (lidOpen() && 0 != 1) { log("side key ignored: lid open"); return true; }   // K5c
        return false;
    }

    // ------------------------------------------------------------ K8q: Find my phone (ring by text)
    private BroadcastReceiver mFmpRx;
    private android.media.MediaPlayer mFmpPlayer;
    private int mFmpVol = -1;
    private Scenes.Scene mFmpScene;

    /** Listens for texts only while ring-by-text is armed and a word (4+ letters) is set. Only the phone's own
     *  telephony can send the broadcast (BROADCAST_SMS), so no app can set it off. */
    void fmpRefresh() {
        boolean want = mP.getBoolean("fmp_armed", false) && mP.getString("fmp_word", "").trim().length() >= 4;
        if (want && mFmpRx == null) {
            mFmpRx = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    String word = mP.getString("fmp_word", "").trim().toLowerCase(Locale.ROOT);
                    if (word.length() < 4) return;
                    try {
                        for (android.telephony.SmsMessage m : android.provider.Telephony.Sms.Intents.getMessagesFromIntent(i)) {
                            String b = m.getMessageBody();
                            if (b != null && b.toLowerCase(Locale.ROOT).contains(word)) { fmpRing(); return; }
                        }
                    } catch (RuntimeException e) { log("find my phone: " + e.getMessage()); }
                }
            };
            registerReceiver(mFmpRx, new IntentFilter("android.provider.Telephony.SMS_RECEIVED"),
                    "android.permission.BROADCAST_SMS", mH);
            log("find my phone: listening for the word");
        } else if (!want && mFmpRx != null) {
            try { unregisterReceiver(mFmpRx); } catch (IllegalArgumentException ignored) { }
            mFmpRx = null;
            log("find my phone: off");
        }
    }

    /** Full-volume alarm sound (even on silent), HERE I AM on the outer screen, for 2 min at most. */
    void fmpRing() {
        if (mFmpPlayer != null) return;
        try {
            android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
            mFmpVol = am.getStreamVolume(android.media.AudioManager.STREAM_ALARM);
            am.setStreamVolume(android.media.AudioManager.STREAM_ALARM, am.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM), 0);
            android.net.Uri u = android.media.RingtoneManager.getActualDefaultRingtoneUri(this, android.media.RingtoneManager.TYPE_ALARM);
            if (u == null) u = android.media.RingtoneManager.getActualDefaultRingtoneUri(this, android.media.RingtoneManager.TYPE_RINGTONE);
            if (u == null) throw new IllegalStateException("no alarm or ringtone set");
            mFmpPlayer = new android.media.MediaPlayer();
            mFmpPlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mFmpPlayer.setDataSource(this, u);
            mFmpPlayer.setLooping(true);
            mFmpPlayer.prepare();
            mFmpPlayer.start();
        } catch (Throwable e) {
            log("find my phone: " + e);
            try { if (mFmpPlayer != null) mFmpPlayer.release(); } catch (Throwable ignored) { }
            mFmpPlayer = null;
        }
        if (!engine.running()) startOuter();
        if (mIdle) exitIdle(false);
        if (!engine.display.powered()) engine.display.setPower(true);
        mFmpScene = new Applets2.HereScene();
        if (engine.overlay() == null) engine.setOverlay(mFmpScene);   // a call keeps the screen
        mH.removeCallbacks(mFmpTimeout);
        mH.postDelayed(mFmpTimeout, 120_000);
        log("find my phone: ringing");
    }

    private final Runnable mFmpTimeout = () -> fmpStop("2 min");

    /** @return true if it was ringing (the key press that stopped it does nothing else). */
    boolean fmpStop(String why) {
        if (mFmpPlayer == null && mFmpScene == null) return false;
        mH.removeCallbacks(mFmpTimeout);
        try { if (mFmpPlayer != null) { mFmpPlayer.stop(); mFmpPlayer.release(); } } catch (Throwable ignored) { }
        mFmpPlayer = null;
        try { if (mFmpVol >= 0) getSystemService(android.media.AudioManager.class).setStreamVolume(android.media.AudioManager.STREAM_ALARM, mFmpVol, 0); }
        catch (Throwable ignored) { }
        mFmpVol = -1;
        if (engine.overlay() == mFmpScene) engine.setOverlay(null);
        mFmpScene = null;
        touch();
        log("find my phone: stopped (" + why + ")");
        return true;
    }

    @Override public void onTap() {
        if (fmpStop("side key")) return;
        if (camKey("tap")) return;   // K8z   // K8q: Find my phone
        if (waking()) return;
        if (sideKeyBlocked()) return;
        if (callTap()) return;
        if (launcherKey()) { mNav.tap(); log("TAP -> launcher " + mNav.top().name()); return; }   // K8l
        Scenes.Scene cur = engine.current();
        engine.tap();
        log("TAP -> " + (cur.ownsTap() ? cur.name() : "speed x" + cur.speedMul));
    }

    @Override public void onDoubleTap() {
        if (fmpStop("side key")) return;   // K8q
        if (camKey("double")) return;   // K8z
        if (waking() || sideKeyBlocked()) return;
        if (mNav != null && mNav.active()) return;   // K8l: no double tap in the launcher
        if (engine.overlay() != null) return;   // calls: only tap and hold mean anything
        Scenes.Scene cur = engine.current();
        if (engine.showingQueued() || cur.ownsDoubleTap()) {
            engine.doubleTap();
            log("DOUBLE TAP -> " + cur.name());
            return;
        }
        nextInRotation();
        log("DOUBLE TAP -> next");
    }

    /** K10v: the key was let go in the launcher. It may be gone by now (lid opened): then nothing happens. */
    @Override public void onHeld(long ms) {
        if (launcherKey() && mFmpPlayer == null && mFmpScene == null && !waking() && !sideKeyBlocked()) { mNav.hold(mNav.isFar(ms)); log("HELD " + ms + " -> launcher"); }
        else if (engine.overlay() != null || mFmpPlayer != null || mFmpScene != null) onHold();
    }

    @Override public void onHold() {
        if (fmpStop("side key")) return;   // K8q
        if (camKey("hold")) return;   // K8z
        if (waking() || sideKeyBlocked()) return;
        if (callHold()) return;
        if (launcherKey()) { mNav.hold(false); log("HOLD -> launcher"); return; }   // K8l
        nav().open();
        log("HOLD -> menu");
    }

    @Override public void onOther(int type, int code, int value) {
        if (type == 5 && code == 0) {            // EV_SW / SW_LID: 1 = closed
            mLid = value != 0 ? 1 : 0;
            log("lid " + (mLid == 1 ? "CLOSED" : "OPEN"));
            if (mLid == 0) fmpStop("lid opened");   // K8q: found it
            if (mLid == 0 && mNav != null && mNav.active()) mNav.close();   // K8l: opening the lid closes the launcher
            callLid(mLid == 0);
            applyPower();
            applyFlags();
            touch();
            if (motion != null) motion.onLid(mLid == 0);   // K7e: deep standby
            return;
        }
        log(String.format(Locale.ROOT, "gpio-keys type %d code %d (0x%x) value %d", type, code, code, value));
    }

    // ------------------------------------------------------------ PonyDroidOS K7e: for PonyMotion

    PonyMotion motion;
    /** Whether the lid is closed. */
    boolean pmLidClosed() { return !lidOpen(); }
    /** Whether there is a call. */
    boolean pmInCall() {
        try { return getSystemService(android.telecom.TelecomManager.class).isInCall(); }
        catch (RuntimeException e) { return false; }
    }

    // ------------------------------------------------------------ log

    private final SimpleDateFormat mTs = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);

    /** Writes a line in our log. */
    void log(String s) {
        android.util.Log.i("OuterLab", s);   // PonyDroidOS K5c2
        synchronized (log) {
            log.add(0, mTs.format(new Date()) + " " + s);
            while (log.size() > 12) log.remove(log.size() - 1);
        }
        Runnable r = onLog;
        if (r != null) r.run();
    }
}
