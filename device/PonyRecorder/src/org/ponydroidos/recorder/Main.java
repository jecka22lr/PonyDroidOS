/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package org.ponydroidos.recorder;

import static org.ponydroidos.t.Tr.tr;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyList;
import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** The recordings, newest first. # records, OK plays, * sends, renames or deletes. */
public class Main extends Activity {
    private PonyLook k; private PonyList list; private KeyBar bar; private TextView title, none, big; private final List<File> files = new ArrayList<>(); private MediaPlayer player; private File playing;
    private final Handler main = new Handler(Looper.getMainLooper()); private final Runnable tick = this::tick;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); k = new PonyLook(this);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        title = k.heading(this, ""); l.addView(title);
        FrameLayout f = new FrameLayout(this); list = new PonyList(this, k, true); f.addView(list);
        none = new TextView(this); none.setGravity(Gravity.CENTER); none.setTextSize(16); none.setTextColor(k.dim); none.setText(tr(R.string.none)); f.addView(none);
        int m = Math.round(14 * getResources().getDisplayMetrics().density); big = new org.ponydroidos.look.PonyDigits(this); big.setGravity(Gravity.CENTER); big.setTextSize(64); big.setTextColor(k.barText); big.setBackground(k.display()); big.setPadding(m, m, m, m);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER); p.setMargins(m, m, m, m); f.addView(big, p); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l);
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.WRITE_EXTERNAL_STORAGE}, 0);
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { show(); }
    @Override protected void onResume() { super.onResume(); Tape.changed = this::show; show(); }
    @Override protected void onPause() { super.onPause(); Tape.changed = null; silence(); main.removeCallbacks(tick); }

    /** Draws the list, or the running recording. */
    private void show() {
        boolean on = Tape.since != 0;
        title.setText(tr(on ? R.string.recording : R.string.app_name));
        files.clear();
        for (File d : new File[]{Tape.folder(), new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Recordings"), new File(Environment.getExternalStorageDirectory(), "Recordings")}) {
            File[] all = d.listFiles(x -> x.isFile() && !x.getName().startsWith(".")); if (all != null) files.addAll(Arrays.asList(all));
        }
        files.sort(Comparator.comparingLong(File::lastModified).reversed());
        List<PonyList.Row> rows = new ArrayList<>();
        for (File x : files) {
            String name = x.getName(); int dot = name.lastIndexOf('.');
            rows.add(new PonyList.Row(dot > 0 ? name.substring(0, dot) : name, x.equals(playing) ? "▶" : android.text.format.Formatter.formatShortFileSize(this, x.length()), () -> k.picture("l_mic.webp"), () -> play(x)));
        }
        int at = list.getSelectedItemPosition(); list.set(rows); list.setSelection(Math.max(0, Math.min(at, files.size() - 1))); list.requestFocus();
        big.setVisibility(on ? View.VISIBLE : View.GONE); list.setVisibility(on ? View.INVISIBLE : View.VISIBLE); none.setVisibility(!on && files.isEmpty() ? View.VISIBLE : View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        main.removeCallbacks(tick);
        if (on) tick();
        keys();
    }
    private void tick() {
        if (Tape.since == 0) return;
        big.setText(DateUtils.formatElapsedTime((SystemClock.elapsedRealtime() - Tape.since) / 1000)); main.postDelayed(tick, 500);
    }
    private void keys() {
        if (Tape.since != 0) bar.set("OK", tr(R.string.save));
        else if (files.isEmpty()) bar.set("#", tr(R.string.new_short));
        else bar.set("✱", tr(R.string.menu), "OK", tr(playing != null ? R.string.stop : R.string.play), "#", tr(R.string.new_short));
    }

    private File selected() { int i = list.getSelectedItemPosition(); return i >= 0 && i < files.size() ? files.get(i) : null; }

    private void record() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 0); return; }
        silence(); startForegroundService(new Intent(this, Tape.class));
    }
    private void finishTape() {
        File f = Tape.file; Tape.end(true); stopService(new Intent(this, Tape.class));
        if (f.exists()) scan(f);
        show();
    }
    /** Tells the media store, so Music sees the change. */
    private void scan(File f) { MediaScannerConnection.scanFile(this, new String[]{f.getPath()}, null, null); }

    private void play(File f) {
        boolean again = f.equals(playing); silence();
        if (!again) {
            MediaPlayer p = new MediaPlayer();
            try { p.setDataSource(f.getPath()); p.prepare(); p.start(); player = p; playing = f; p.setOnCompletionListener(x -> { silence(); show(); }); }
            catch (IOException | RuntimeException e) { android.util.Log.w("PonyRecorder", "play", e); p.release(); }
        }
        show();
    }
    private void silence() { if (player != null) player.release(); player = null; playing = null; }

    private void menu(File f) {
        CharSequence[] what = {tr(R.string.send), tr(R.string.rename), tr(R.string.delete)};
        new AlertDialog.Builder(this).setTitle(f.getName()).setItems(what, (d, i) -> { if (i == 0) send(f); else if (i == 1) rename(f); else delete(f); }).show();
    }
    private void send(File f) {
        MediaScannerConnection.scanFile(this, new String[]{f.getPath()}, null, (path, uri) -> { if (uri != null) main.post(() ->
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("audio/*").putExtra(Intent.EXTRA_STREAM, (Uri) uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))); });
    }
    private void rename(File f) {
        String name = f.getName(); int dot = name.lastIndexOf('.'); String ext = dot > 0 ? name.substring(dot) : "";
        EditText e = new EditText(this); e.setSingleLine(); e.setText(name.substring(0, name.length() - ext.length())); e.selectAll();
        new AlertDialog.Builder(this).setTitle(tr(R.string.rename)).setView(e).setPositiveButton(android.R.string.ok, (d, i) -> {
            String s = e.getText().toString().replaceAll("[/\\\\]", " ").trim(); File to = new File(f.getParentFile(), s + ext);
            if (!s.isEmpty() && !to.exists() && f.renameTo(to)) { scan(f); scan(to); show(); }
        }).show();
    }
    private void delete(File f) {
        new AlertDialog.Builder(this).setMessage(tr(R.string.delete_q, f.getName())).setPositiveButton(tr(R.string.delete), (d, i) -> { silence(); if (f.delete()) scan(f); show(); }).setNegativeButton(android.R.string.cancel, null).show();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean on = Tape.since != 0, ok = c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER, clr = c == KeyEvent.KEYCODE_BACK || c == KeyEvent.KEYCODE_DEL;
        boolean ours = c == KeyEvent.KEYCODE_POUND || c == KeyEvent.KEYCODE_STAR || c == KeyEvent.KEYCODE_MENU || on && (ok || clr);
        if (!ours) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_UP || e.isCanceled()) return true;
        // CLR saves too: a recording is only ever thrown away from the menu
        if (on) { finishTape(); }
        else if (c == KeyEvent.KEYCODE_POUND) record();
        else if (selected() != null) menu(selected());
        return true;
    }
}
