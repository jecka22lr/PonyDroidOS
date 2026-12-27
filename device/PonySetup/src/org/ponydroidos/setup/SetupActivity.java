// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.setup;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.Toast;

import org.ponydroidos.look.PonyFace;
import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Settings > Themes, Wallpaper and Lock screen clock, a grid of pictures: OK puts one on, CLR goes back. */
public class SetupActivity extends Activity {
    /** Says which list; without it, themes. */
    static final String WALLPAPER = "wallpaper", CLOCK = "clock";
    private static final String MINE = "/data/ponythemes/", GALLERY = "org.ponydroidos.camera", FOLDER = "pony_theme_folder", FROM = ".from";
    private static final int PICK = 1, PHOTO = 2, MOST_FILES = 400, MOST_BYTES = 12 << 20;
    private static boolean sBusy;

    /** One row. Without an id it is the last one, for people's own. */
    private static final class Row { final String id, name, sum; Row(String id, String name, String sum) { this.id = id; this.name = name; this.sum = sum; } }

    private final List<Row> rows = new ArrayList<>(); private Photos photos; private PonyLook k; private boolean walls, clocks, photo; private static Runnable sNext; private static String sDoing; private Bitmap behind; private String worn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); worn = PonyLook.worn(this); walls = getIntent().getBooleanExtra(WALLPAPER, false); clocks = getIntent().getBooleanExtra(CLOCK, false); k = new PonyLook(this); setTitle(heading());
        load();
        photos = new Photos(); setContentView(photos); photos.requestFocus();
        for (int i = 0; i < rows.size(); i++) if (on(rows.get(i))) photos.setSelection(i);
    }
    /** The folder with people's own themes is looked through every time this screen comes up. */
    @Override protected void onStart() { super.onStart(); photo = walls && Look.own(this); photos.invalidateViews(); if (!walls && !clocks) look(); }
    private String heading() { return tr(clocks ? R.string.clock : walls ? R.string.wallpaper : R.string.themes); }

    private void refresh() { load(); photos.changed(); }
    private void load() {
        rows.clear(); photo = walls && Look.own(this);
        if (clocks) {
            try { for (String s : Files.readAllLines(new File(PonyFace.PLACE + "names.txt").toPath())) { String[] p = s.split("\t"); if (p.length == 2) rows.add(new Row(p[0], p[1], null)); } } catch (IOException e) { Log.w(Look.TAG, "clocks", e); }
            rows.add(new Row(PonyFace.PLAIN, tr(R.string.plain), null)); if (new File(PonyFace.FONT).exists()) rows.add(new Row(PonyFace.OWN, tr(R.string.own_font), null)); return;
        }
        if (walls) try { for (String s : Files.readAllLines(new File(Look.WALLS + "names.txt").toPath())) { String[] p = s.split("\t"); if (p.length == 3) rows.add(new Row(p[0], p[1], p[2])); } } catch (IOException e) { Log.w(Look.TAG, "names", e); }
        if (walls) {   // the themes' own pictures, which have no names
            String[] all = new File(Look.WALLS).list(); if (all != null) { java.util.Arrays.sort(all); for (String f : all) if (f.endsWith(".jpg")) { String id = f.substring(0, f.length() - 4); if (rows.stream().noneMatch(r -> id.equals(r.id))) rows.add(new Row(id, new PonyLook(this, id).word("name"), null)); } }
        } else for (String s : Look.themes()) { PonyLook t = new PonyLook(this, s); rows.add(new Row(s, t.word("name"), t.word("by"))); }
        rows.add(walls ? new Row(null, tr(R.string.own_photo), null) : new Row(null, tr(R.string.theme_folder), folderName()));
    }

    /** Whether this one is on now. */
    private boolean on(Row r) { return clocks ? r.id.equals(PonyFace.chosen(this)) : walls ? photo ? r.id == null : r.id != null && r.id.equals(Sys.sysStr(this, "pony_wall")) : r.id != null && r.id.equals(PonyLook.theme(this)); }

    private void choose(Row r) {
        if (isDestroyed()) return;
        if (clocks) { if (!on(r)) { Sys.sysStrPut(this, PonyFace.KEY, r.id); photos.changed(); } return; }
        if (sBusy) { Row later = r; if (r.id == null || !r.id.equals(sDoing)) sNext = () -> choose(later); return; }   // done after what is going on; the same one pressed twice counts once
        if (r.id == null) {
            try {
                if (walls) startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PHOTO);
                else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK);
            } catch (RuntimeException e) { Log.w(Look.TAG, "own", e); say(tr(R.string.could_not)); }
            return;
        }
        if (on(r) && walls) return;
        if (on(r)) { String last = Sys.sysStr(this, "pony_theme_last"), id = Look.OFF.equals(r.id) ? Look.themes().contains(last) ? last : Look.FIRST : Look.OFF; for (Row x : rows) if (id.equals(x.id)) r = x; }   // OK on what is on switches themes off, and on again
        String id = r.id; sDoing = id; say(Look.OFF.equals(id) ? tr(R.string.switching_off) : tr(R.string.putting_on, r.name));
        work(() -> { boolean ok = walls ? Look.wallpaper(this, id) : Look.putOn(this, id); return ok ? null : tr(R.string.could_not); });
    }

    /** Away from the screen; gives a text when something went wrong. */
    private void work(java.util.function.Supplier<String> s) {
        sBusy = true;
        new Thread(() -> { String wrong; try { wrong = s.get(); } catch (RuntimeException e) { Log.e(Look.TAG, "work", e); wrong = tr(R.string.could_not); }
            String t = wrong; runOnUiThread(() -> { sBusy = false; sDoing = null; if (t != null) say(t); if (next() || isDestroyed()) return; if (!walls && !PonyLook.theme(this).isEmpty() && t == null) recreate(); else refresh(); }); }, "themes").start();
    }
    /** What was pressed meanwhile; the screen is made again when that is done. */
    private static boolean next() { Runnable n = sNext; sNext = null; if (n != null) n.run(); return sBusy; }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---- the folder with people's own themes: each is a zip or a folder with theme.txt and pictures

    @Override protected void onActivityResult(int req, int res, Intent i) {
        super.onActivityResult(req, res, i); if (res != RESULT_OK || i == null || i.getData() == null) return;
        if (req == PHOTO) try { startActivity(new Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(i.getData(), "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage(GALLERY)); } catch (RuntimeException e) { Log.w(Look.TAG, "photo", e); say(tr(R.string.could_not)); }
        if (req != PICK) return;
        Sys.sysStrPut(this, FOLDER, i.getData().toString()); refresh(); look();
    }
    private Uri folder() { String s = Sys.sysStr(this, FOLDER); return TextUtils.isEmpty(s) ? Look.folder(this) : Uri.parse(s); }
    private String folderName() { String s = Sys.sysStr(this, FOLDER); if (TextUtils.isEmpty(s)) return "Themes"; s = DocumentsContract.getTreeDocumentId(Uri.parse(s)); return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf(':')) + 1); }

    /** Something in that folder. */
    private static final class Doc { String id, name; boolean dir; String stamp; }
    private List<Doc> inside(Uri tree, String id) throws IOException {
        List<Doc> l = new ArrayList<>();
        try (Cursor c = getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), new String[]{Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE}, null, null, null)) {
            if (c == null) throw new IOException("can't be read"); while (c.moveToNext()) { Doc d = new Doc(); d.id = c.getString(0); d.name = c.getString(1); d.dir = Document.MIME_TYPE_DIR.equals(c.getString(2)); d.stamp = d.name + c.getLong(3) + "/" + c.getLong(4); l.add(d); }
        }
        return l;
    }

    /** Brings in what is new or changed there and takes away what is gone. A folder that can't be read, as when the memory card is out, changes nothing. */
    private void look() {
        if (sBusy) return; sBusy = true;
        new Thread(() -> {
            Uri tree = folder(); boolean changed = false;
            try {
                if (tree == null) throw new IOException("no folder");
                java.util.Set<String> there = new java.util.HashSet<>();
                for (Doc d : inside(tree, DocumentsContract.getTreeDocumentId(tree))) {
                    if (!d.dir && !d.name.toLowerCase(Locale.ROOT).endsWith(".zip")) continue;
                    try {
                        List<Doc> all = d.dir ? inside(tree, d.id) : null; if (all != null) { boolean theme = false; StringBuilder s = new StringBuilder(d.name); for (Doc x : all) { theme |= x.name.equals("theme.txt"); s.append(x.stamp); } if (!theme) continue; d.stamp = Integer.toHexString(s.toString().hashCode()) + all.size(); }
                        String id = "my_" + d.name.toLowerCase(Locale.ROOT).replaceAll("\\.zip$", "").replaceAll("[^a-z0-9]+", "_"); if (!there.add(id)) continue;
                        File old = new File(MINE + id, FROM); if (old.exists() && new String(Files.readAllBytes(old.toPath()), StandardCharsets.UTF_8).equals(d.stamp)) continue;
                        bring(tree, d, all, new File(MINE + id)); changed = true;
                    } catch (IOException | RuntimeException e) { Log.w(Look.TAG, d.name, e); runOnUiThread(() -> say(d.name + ": " + tr(R.string.not_a_theme))); }
                }
                String[] mine = new File(MINE).list((x, n) -> n.startsWith("my_"));
                if (mine != null) for (String id : mine) if (!there.contains(id)) { if (id.equals(PonyLook.theme(this)) && !Look.putOn(this, Look.FIRST)) continue; clear(new File(MINE + id)); changed = true; }
            } catch (IOException | RuntimeException e) { Log.w(Look.TAG, "folder", e); }
            boolean c = changed; runOnUiThread(() -> { sBusy = false; if (next() || isDestroyed()) return; if (!PonyLook.worn(this).equals(worn)) recreate(); else if (c) refresh(); });
        }, "theme folder").start();
    }

    /** Copies into a folder beside the real one first, so a broken theme never replaces a good one. */
    private void bring(Uri tree, Doc d, List<Doc> all, File to) throws IOException {
        File part = new File(MINE + ".part"); clear(part); if (!part.mkdirs()) throw new IOException("no folder"); open(part, true);
        try {
            int[] left = {MOST_FILES, MOST_BYTES};
            if (all == null) try (InputStream in = getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, d.id))) { unpack(in, part, left); }
            else for (Doc x : all) if (!x.dir) try (InputStream in = getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, x.id))) { put(in, x.name, part, left); }
            java.util.Properties p = new java.util.Properties(); try (java.io.Reader r = new java.io.FileReader(new File(part, "theme.txt"))) { p.load(r); }
            if (TextUtils.isEmpty(p.getProperty("name"))) throw new IOException("no name");
            Files.write(new File(part, FROM).toPath(), d.stamp.getBytes(StandardCharsets.UTF_8)); clear(to); if (!part.renameTo(to)) throw new IOException("rename");
        } finally { clear(part); }
    }
    static void unpack(InputStream from, File to, int[] left) throws IOException {
        try (ZipInputStream z = new ZipInputStream(from, StandardCharsets.UTF_8)) { for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (!e.isDirectory()) put(z, e.getName().substring(e.getName().lastIndexOf('/') + 1), to, left); }
    }
    /** Only flat names, only pictures and the text, and never more than a theme needs. */
    private static void put(InputStream from, String name, File to, int[] left) throws IOException {
        if (!name.matches("theme\\.txt|[a-z0-9_]+\\.(webp|jpg)")) return; if (--left[0] < 0) throw new IOException("too many files");
        File f = new File(to, name); byte[] b = new byte[16384]; try (FileOutputStream o = new FileOutputStream(f)) { for (int r; (r = from.read(b)) > 0; ) { if ((left[1] -= r) < 0) throw new IOException("too big"); o.write(b, 0, r); } } open(f, false);
    }
    /** Every app reads the theme, only we write it. */
    private static void open(File f, boolean dir) { f.setReadable(true, false); if (dir) f.setExecutable(true, false); }
    private static void clear(File dir) { File[] l = dir.listFiles(); if (l != null) for (File f : l) f.delete(); dir.delete(); }

    // ---- the grid

    /** Three beside each other. A theme shows its menu and its name; the title bar tells which one the d-pad is on. The last cell is for people's own. */
    private final class Photos extends GridView {
        final int gap = Math.round(3 * getResources().getDisplayMetrics().density);
        Photos() {
            super(SetupActivity.this); setNumColumns(clocks ? 1 : 3); setBackgroundColor(k.bg); setSelector(new android.graphics.drawable.ColorDrawable(0)); setOnItemClickListener((p, v, i, id) -> choose(rows.get(i)));
            setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int i, long id) { Row r = rows.get(i); setTitle(r.id == null ? r.name : heading() + "  " + (i + 1) + "/" + (clocks ? rows.size() : rows.size() - 1)); }
                @Override public void onNothingSelected(android.widget.AdapterView<?> p) { }
            });
            setAdapter(new BaseAdapter() {
                @Override public int getCount() { return rows.size(); }
                @Override public Object getItem(int i) { return rows.get(i); }
                @Override public long getItemId(int i) { return i; }
                @Override public View getView(int i, View old, ViewGroup p) { Photo v = old == null ? new Photo() : (Photo) old; v.of(rows.get(i)); return v; }
            });
        }
        void changed() { ((BaseAdapter) getAdapter()).notifyDataSetChanged(); }
        private final class Photo extends ImageView {
            private Row r; private boolean set; private int bar, ink; private final android.text.TextPaint tp = new android.text.TextPaint(); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            Photo() { super(SetupActivity.this); setScaleType(ScaleType.CENTER_CROP); setCropToPadding(true); setPadding(gap, gap, gap, gap); }
            void of(Row r) {
                set = on(r); setContentDescription(r.name); if (r == this.r) { invalidate(); return; } this.r = r;
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2; o.inPreferredConfig = Bitmap.Config.RGB_565; bar = k.section(); ink = k.text;
                setImageBitmap(r.id == null ? null : clocks ? clock(r.id) : walls ? BitmapFactory.decodeFile(Look.WALLS + r.id + ".jpg", o) : menu(new PonyLook(SetupActivity.this, r.id), o));
            }
            /** The wallpaper's lower part with this clock on it, as the lock screen shows it. */
            private Bitmap clock(String id) {
                if (behind == null) { behind = Bitmap.createBitmap(480, 192, Bitmap.Config.RGB_565); android.graphics.drawable.Drawable d = null; try { d = android.app.WallpaperManager.getInstance(SetupActivity.this).getDrawable(); } catch (RuntimeException e) { Log.w(Look.TAG, "wallpaper", e); } if (d != null) { d.setBounds(0, -542, 480, 312); d.draw(new Canvas(behind)); } }
                Bitmap b = behind.copy(Bitmap.Config.RGB_565, true); new PonyFace(SetupActivity.this, id).draw(SetupActivity.this, new Canvas(b), 1.5f, 170, k.colour("lock", 0xFFFFFFFF)); return b;
            }
            /** Four of a theme's icons on its own background. */
            private Bitmap menu(PonyLook t, BitmapFactory.Options o) {
                bar = t.colour("bar", 0xE6EAF0) | 0xFF000000; ink = t.barText; o.inMutable = true; Bitmap b = t.picture("back.jpg", o); if (b == null) { b = Bitmap.createBitmap(240, 427, Bitmap.Config.RGB_565); b.eraseColor(t.bg); }
                Canvas c = new Canvas(b); int n = 0; for (String s : new String[]{"mail", "phone", "music", "cam"}) { Bitmap i = t.picture(s + ".webp"); if (i != null) c.drawBitmap(i, 18 + n % 2 * 108, b.getHeight() / 2 - 126 + n / 2 * 100, null); n++; } return b;
            }
            @Override protected void onMeasure(int w, int h) { int x = MeasureSpec.getSize(w); setMeasuredDimension(x, clocks ? x * 2 / 5 : x * 4 / 3); }
            @Override public void setSelected(boolean s) { super.setSelected(s); invalidate(); }
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c); float w = getWidth(), h = getHeight(), g = gap;
                if (r.id == null) { p.setStyle(Paint.Style.FILL); p.setColor(k.section()); c.drawRect(g, g, w - g, h - g, p); p.setColor(k.text); c.drawRect(w / 2 - 8 * g, h / 2 - g, w / 2 + 8 * g, h / 2 + g, p); c.drawRect(w / 2 - g, h / 2 - 8 * g, w / 2 + g, h / 2 + 8 * g, p); }
                if (!walls && !clocks && r.name != null) { p.setStyle(Paint.Style.FILL); p.setColor(bar); c.drawRect(g, h - 9 * g, w - g, h - g, p); p.setColor(ink); tp.set(p); tp.setTextSize(6 * g); float room = w - (set ? 13 : 5) * g, is = tp.measureText(r.name); if (is > room) tp.setTextSize(6 * g * room / is); c.drawText(r.name, 2.5f * g, h - 5 * g - (tp.ascent() + tp.descent()) / 2, tp); }
                if (set) { p.setStyle(Paint.Style.FILL); p.setColor(k.accent); c.drawRect(w - 9 * g, h - 9 * g, w - g, h - g, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(g); p.setColor(PonyLook.on(k.accent)); c.drawLine(w - 7.5f * g, h - 5 * g, w - 5.7f * g, h - 3 * g, p); c.drawLine(w - 5.7f * g, h - 3 * g, w - 2.5f * g, h - 7 * g, p); }
                if (isSelected()) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * g); p.setColor(k.accent); c.drawRect(g, g, w - g, h - g, p); p.setStrokeWidth(g / 2); p.setColor(0xFFFFFFFF); c.drawRect(2 * g, 2 * g, w - 2 * g, h - 2 * g, p); }
            }
        }
    }
}
