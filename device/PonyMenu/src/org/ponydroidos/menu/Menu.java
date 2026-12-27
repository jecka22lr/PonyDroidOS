// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.menu;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManagerGlobal;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.PonyList;
import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The home screen: twelve cells that never change, one for each key. Tools is a list of all other apps.
 * Keys work on release and only when they were also pressed here, so a key from the screen before can't open anything.
 */
public class Menu extends Activity {
    private static final String TAG = "PonyMenu", KEYS = "123456789*0#";
    private static final int[] CODES = {KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_6,
            KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_POUND};
    private static final int CENTRE = 4, REST = 30000;

    private final Handler mMain = new Handler(Looper.getMainLooper()); private final ExecutorService mWork = Executors.newSingleThreadExecutor();
    private final Cell[] mCells = new Cell[12]; private Apps.Item[] mMenu; private List<Apps.Item> mApps = new ArrayList<>();
    private LinearLayout mGrid, mPage; private PonyList mList; private TextView mBar, mTitle, mPageNo; private PonyLook mLook; private String mTheme; private LauncherApps mLaunch;
    private boolean mTools, mTop, mLong, mStarted; private int mAt = CENTRE, mDown;
    private org.ponydroidos.look.KeyBar mKeys; private final Runnable mStop = this::still;

    private final LauncherApps.Callback mChanges = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(null);
        PonyLook look = mLook = new PonyLook(this); mTheme = PonyLook.worn(this); int bar = getResources().getDimensionPixelSize(getResources().getIdentifier("status_bar_height", "dimen", "android"));
        Bitmap back = look.picture("back.jpg", hard()); getWindow().setBackgroundDrawable(back == null ? new ColorDrawable(look.bg) : new BitmapDrawable(getResources(), back));
        FrameLayout all = new FrameLayout(this);
        mGrid = new LinearLayout(this); mGrid.setOrientation(LinearLayout.VERTICAL); mGrid.setGravity(Gravity.CENTER); mGrid.setPadding(0, bar, 0, 0); all.addView(mGrid, -1, -1);
        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(this); mGrid.addView(row, new LinearLayout.LayoutParams(-1, Cell.TILE));
            for (int k = 0; k < 3; k++) {
                int at = r * 3 + k; Cell c = mCells[at] = new Cell(this, look, KEYS.substring(at, at + 1), at); row.addView(c, new LinearLayout.LayoutParams(0, -1, 1));
                c.setOnFocusChangeListener((v, on) -> { if (on) { mAt = at; awake(); } });
                c.setOnClickListener(v -> press(at)); c.setOnLongClickListener(v -> { options(); return true; });   // screen readers; the keys come through dispatchKeyEvent
            }
        }
        mPage = new LinearLayout(this); mPage.setOrientation(LinearLayout.VERTICAL); mPage.setPadding(0, bar, 0, 0); mPage.setBackground(look.wash(this)); all.addView(mPage, -1, -1);
        mTitle = text(19); mTitle.setText(tr(R.string.tools)); mTitle.setTextColor(look.barText); mTitle.setGravity(Gravity.CENTER_VERTICAL); mTitle.setPadding(dp(11), 0, dp(11), 0); LinearLayout head = new LinearLayout(this); head.setBackground(look.titleBar()); mPageNo = text(15); mPageNo.setTextColor(look.barText); mPageNo.setGravity(Gravity.CENTER_VERTICAL); mPageNo.setPadding(0, 0, dp(10), 0); head.addView(mTitle, new LinearLayout.LayoutParams(0, -1, 1)); head.addView(mPageNo, -2, -1); mPage.addView(head, -1, dp(34));
        mList = new PonyList(this, look, true); mList.turned(() -> mPageNo.setText(mList.page())); mPage.addView(mList, new LinearLayout.LayoutParams(-1, 0, 1));
        mBar = text(18); mBar.setGravity(Gravity.CENTER); mBar.setTextColor(look.onPlate(PonyLook.TILE, false, true)); mBar.setText(tr(R.string.notifications)); mBar.setBackground(look.plate(PonyLook.TILE, false, true)); all.addView(mBar, -1, bar + dp(6)); setContentView(all);
        mMenu = Apps.menu(this); mLaunch = getSystemService(LauncherApps.class); mLaunch.registerCallback(mChanges, mMain);
        mKeys = new org.ponydroidos.look.KeyBar(this); all.addView(mKeys, new FrameLayout.LayoutParams(0, 0));
        cells(); show(getIntent().getBooleanExtra("tools", false)); rests(); reload();
    }

    private int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private TextView text(float sp) { TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(mLook.text); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END); return t; }

    @Override protected void onDestroy() { mLaunch.unregisterCallback(mChanges); mWork.shutdownNow(); super.onDestroy(); }
    @Override protected void onStart() {
        super.onStart(); mStarted = true;
        // A new phone: our own first steps, until they were finished once. They do without Android's setup wizard
        if (Settings.Global.getInt(getContentResolver(), "pony_setup_done", 0) == 0) try { startActivity(new Intent().setClassName("org.ponydroidos.apps", "org.ponydroidos.apps.Start")); return; } catch (RuntimeException e) { android.util.Log.w("PonyMenu", "no first steps", e); }
        if (!PonyLook.worn(this).equals(mTheme)) recreate(); else awake();
    }
    @Override protected void onStop() { super.onStop(); mStarted = false; mDown = 0; still(); }
    /** The menu key, or OK on the standby screen: always the same picture, whatever was open before. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); mAt = CENTRE; show(i.getBooleanExtra("tools", false)); }

    // ---- what is on the screen

    /** What the d-pad is on, or null. */
    private Apps.Item item() { return !mTools ? mMenu[mAt] : mApps.isEmpty() ? null : mApps.get(Math.max(0, mList.getSelectedItemPosition())); }

    private void cells() { for (int k = 0; k < 12; k++) mCells[k].show(mMenu[k], k == Apps.TOOLS); }

    /** The menu, or the list behind Tools. */
    private void show(boolean tools) {
        mTools = tools; mGrid.setVisibility(tools ? View.GONE : View.VISIBLE); mPage.setVisibility(tools ? View.VISIBLE : View.GONE); top(false);
        getWindow().setStatusBarColor(tools ? mLook.bg : 0); View all = (View) mGrid.getParent();
        all.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | (!tools && mLook.word("darkMarks") != null ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0));
        // in the menu the four keys do what they do on the standby screen, as on Kyocera's
        if (tools) mKeys.set("OK", tr(R.string.open), "CLR", tr(R.string.back)); else mKeys.set("F1", tr(R.string.contacts), "F2", tr(R.string.camera), "F3", tr(R.string.messages), "F4", tr(R.string.browser), "OK", tr(R.string.open));
        if (tools) { mList.setSelection(0); mList.requestFocus(); } else mCells[mAt].requestFocus();
    }

    /** A key was pressed: the pictures move on, until nobody has touched anything for a while. */
    private void awake() {
        mMain.removeCallbacks(mStop);
        // Android's own animation setting is off on this phone to save time, so the menu has one of its own
        if (!mStarted || mTools || mLook.word("still") != null) { still(); return; }
        for (Cell c : mCells) c.play(); mMain.postDelayed(mStop, REST);
    }
    private void still() { mMain.removeCallbacks(mStop); for (Cell c : mCells) c.stop(); }

    /** The d-pad on the top bar, where OK opens the notifications. */
    private void top(boolean on) { mTop = on; mBar.setVisibility(on ? View.VISIBLE : View.GONE); for (Cell c : mCells) c.pale(on); mList.setAlpha(on ? .5f : 1); awake(); }

    /** Tools: all with a picture of the theme in one size, never an app's own. */
    private void rows() {
        List<PonyList.Row> l = new ArrayList<>();
        for (Apps.Item i : mApps) l.add(new PonyList.Row(i.name, null, () -> mLook.picture("l_" + PonyLook.art(i.app.getApplicationInfo(), i.app.getComponentName().getClassName()) + ".webp"), () -> open(i)));
        mList.set(l);
    }

    // ---- pictures

    private static BitmapFactory.Options hard() { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.HARDWARE; o.inScaled = false; return o; }

    /** Two pictures for each cell and one strip for the mark: everything else is drawn from them. */
    private void rests() {
        work(() -> { Bitmap b = mLook.picture("focus.webp", hard()); mMain.post(() -> { for (Cell c : mCells) c.mark(b); }); });
        for (int k = 0; k < 12; k++) {
            int at = k;
            work(() -> {
                Bitmap a = mLook.picture(mMenu[at].art + ".webp", hard()), b = mLook.picture(mMenu[at].art + "_on.webp", hard()), own = a != null ? a : own(mMenu[at]);
                mMain.post(() -> mCells[at].picture(own, b == null ? own : b));
            });
        }
    }
    /** Without a theme on the phone: the app's own icon. */
    private Bitmap own(Apps.Item i) { try { return draw(getPackageManager().getActivityIcon(component(i)), Cell.SIZE, 0); } catch (PackageManager.NameNotFoundException | RuntimeException e) { return null; } }
    private static Bitmap draw(Drawable d, int s, int in) { Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); d.setBounds(in, in, s - in, s - in); d.draw(new Canvas(b)); return b; }

    /** One after the other, off the main thread. A broken icon or app may never take the home screen with it. */
    private void work(Runnable r) {
        if (mWork.isShutdown()) return;
        mWork.execute(() -> { try { r.run(); } catch (RuntimeException | OutOfMemoryError e) { Log.w(TAG, "left out", e); } });
    }

    private void reload() {
        work(() -> {
            Apps.Item[] menu = Apps.menu(this); List<Apps.Item> apps = Apps.tools(this, menu);
            mMain.post(() -> { if (isDestroyed()) return; mMenu = menu; mApps = apps; rows(); cells(); });
        });
    }

    // ---- keys

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        awake(); int k = e.getKeyCode(), digit = -1; if (!mTools) for (int i = 0; i < 12; i++) if (CODES[i] == k) digit = i;
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER, back = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DEL;
        if (k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (mTop) { if (down) top(false); return true; }
            if (mTools && (k != KeyEvent.KEYCODE_DPAD_UP || mList.getSelectedItemPosition() > 0)) return super.dispatchKeyEvent(e);
            if (down) move(k); return true;
        }
        if (!ok && !back && digit < 0) return super.dispatchKeyEvent(e);
        if (down) {
            if (e.getRepeatCount() == 0) { mDown = k; mLong = false; }
            else if (ok && !mLong && mDown == k && e.isLongPress() && !mTop) { mLong = true; options(); }
            return true;
        }
        boolean here = mDown == k && !mLong && !e.isCanceled(); mDown = 0;
        if (!here) return true;
        if (back) back(); else if (digit >= 0) press(digit); else if (mTop) { top(false); getSystemService(StatusBarManager.class).expandNotificationsPanel(); }
        else if (mTools) { if (item() != null) open(item()); } else press(mAt);
        return true;
    }

    /** Up from the first row reaches the top bar; the other edges go round. */
    private void move(int k) {
        int row = mAt / 3, col = mAt % 3;
        if (k == KeyEvent.KEYCODE_DPAD_UP) { if (mTools || row == 0) { top(true); return; } row--; }
        else if (k == KeyEvent.KEYCODE_DPAD_DOWN) row = (row + 1) % 4; else col = (col + (k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 2)) % 3;
        mCells[row * 3 + col].requestFocus();
    }

    private void press(int at) {
        if (mTop) top(false);
        mCells[at].requestFocus(); if (at == Apps.TOOLS) show(true); else open(mMenu[at]);
    }

    private void open(Apps.Item i) {
        if (i.open != null) start(new Intent(i.open), i); else if (i.off) info(i); else start(new Intent().setClassName("org.ponydroidos.apps", "org.ponydroidos.apps.Main"), i);
    }

    private void start(Intent i, Apps.Item of) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)); }
        catch (RuntimeException e) { Log.w(TAG, of.name, e); Toast.makeText(this, tr(R.string.cannot_open, of.name), Toast.LENGTH_SHORT).show(); }
    }

    private void info(Apps.Item i) { start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + (i.pkg != null ? i.pkg : component(i).getPackageName()))), i); }

    /** Tools, menu, standby. With a PIN the menu is the last step: going on would ask for it. */
    private void back() {
        if (mTop) { top(false); return; }
        if (mTools) { mAt = Apps.TOOLS; show(false); return; }
        if (getSystemService(KeyguardManager.class).isKeyguardSecure()) { mCells[CENTRE].requestFocus(); return; }
        try { WindowManagerGlobal.getWindowManagerService().lockNow(null); } catch (android.os.RemoteException | RuntimeException e) { Log.w(TAG, "standby", e); }
    }

    // ---- options

    /** The screen an item opens. */
    private ComponentName component(Apps.Item i) { return i.open.getComponent() != null ? i.open.getComponent() : i.open.resolveActivity(getPackageManager()); }

    private void options() {
        Apps.Item i = item(); if (i == null || i.open == null) return;
        List<String> rows = new ArrayList<>(); List<Runnable> does = new ArrayList<>();
        for (int f = 1; f <= 3; f++) {
            int n = f; String now = on(f); rows.add(now == null ? tr(R.string.put_on_empty, "F" + f) : tr(R.string.put_on, "F" + f, now));
            does.add(() -> { Settings.System.putString(getContentResolver(), "pony_lock_f" + n, component(i).flattenToString()); Toast.makeText(this, tr(R.string.put_done, i.name, "F" + n), Toast.LENGTH_SHORT).show(); });
        }
        rows.add(tr(R.string.app_info)); does.add(() -> info(i));
        if (i.own()) { rows.add(tr(R.string.uninstall)); does.add(() -> start(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + i.pkg)), i)); }
        new AlertDialog.Builder(this).setTitle(i.name).setItems(rows.toArray(new String[0]), (d, at) -> does.get(at).run()).show();
    }

    /** The app on an F key of the standby screen, null if none was chosen. */
    private String on(int f) {
        String s = Settings.System.getString(getContentResolver(), "pony_lock_f" + f); if (s == null) return null;
        try { ComponentName n = ComponentName.unflattenFromString(s); PackageManager pm = getPackageManager(); return (n != null ? pm.getActivityInfo(n, 0).loadLabel(pm) : pm.getApplicationInfo(s, 0).loadLabel(pm)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }
}
