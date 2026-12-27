// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.reader;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shows a document another app hands over. It has no permissions of its own: nothing but that one file. */
public class Reader extends Activity {
    private PonyLook k; private float d, size; private SharedPreferences sp; private TextView title, where, note; private FrameLayout body; private KeyBar bar; private ListView lv; private Pdf pdf; private File file; private String name = "", mark = "";
    private final List<Block> all = new ArrayList<>(); private final Rows rows = new Rows(); private final Handler main = new Handler(Looper.getMainLooper()); private volatile boolean gone; private float side; private int back = -1; private String find = "";
    private final android.util.LruCache<String, Bitmap> pics = new android.util.LruCache<String, Bitmap>(6 << 20) { @Override protected int sizeOf(String s, Bitmap b) { return b.getByteCount(); } };
    private float[] columns = new float[0];
    /** Screen pixels for a size that is the same on every screen. */
    private int dp(float x) { return Math.round(x * d); }

    /** Builds the screen, then copies and reads the file away from it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); k = new PonyLook(this); d = getResources().getDisplayMetrics().density; sp = getSharedPreferences("reader", 0); size = sp.getFloat("size", 16);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); LinearLayout head = new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL); head.setBackground(k.titleBar()); head.setPadding(dp(11), dp(3), dp(11), dp(4)); head.setMinimumHeight(dp(34));
        title = new TextView(this); title.setTextSize(19); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); title.setTextColor(k.barText); title.setSingleLine(); title.setEllipsize(TextUtils.TruncateAt.MIDDLE); head.addView(title, new LinearLayout.LayoutParams(0, -2, 1)); where = new TextView(this); where.setTextSize(14); where.setTextColor(k.barText); where.setPadding(dp(8), 0, 0, 0); head.addView(where);
        l.addView(head, new LinearLayout.LayoutParams(-1, -2)); body = new FrameLayout(this); l.addView(body, new LinearLayout.LayoutParams(-1, 0, 1)); note = new TextView(this); note.setTextSize(16); note.setTextColor(k.dim); note.setGravity(Gravity.CENTER); note.setPadding(dp(20), 0, dp(20), 0); note.setText(tr(R.string.loading)); body.addView(note, new FrameLayout.LayoutParams(-1, -1));
        bar = new KeyBar(this); bar.setVisibility(View.GONE); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l);
        Uri u = getIntent().getData(); if (u == null) u = getIntent().getParcelableExtra(Intent.EXTRA_STREAM); if (u == null || !"content".equals(u.getScheme())) { note.setText(tr(R.string.cant)); return; }
        Uri x = u; new Thread(() -> fetch(x)).start();
    }
    /** A copy to work on: what other apps hand over can often be read only once, from front to back. */
    private void fetch(Uri u) {
        try {
            String n = u.getLastPathSegment() == null ? "" : u.getLastPathSegment(); try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (c != null && c.moveToFirst() && c.getString(0) != null) n = c.getString(0); } catch (RuntimeException ignored) { }
            String s = n; main.post(() -> { name = s; title.setText(s); }); File[] old = getCacheDir().listFiles(); if (old != null) for (File f : old) if (f.getName().startsWith("doc") && System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
            File f = File.createTempFile("doc", null, getCacheDir()); file = f; long size = 0; if (gone) { f.delete(); return; }
            try (InputStream i = getContentResolver().openInputStream(u); FileOutputStream o = new FileOutputStream(f)) { if (i == null) throw new IOException("GONE"); byte[] b = new byte[65536]; int q; while ((q = i.read(b)) > 0 && !gone) { o.write(b, 0, q); size += q; if (size > 300L << 20) throw new IOException("TOO_BIG"); } }
            if (gone) { f.delete(); return; } String mime = getIntent().getType(), kind = Load.kind(f, n, mime); mark = "at:" + n + ":" + size;
            if (kind.equals(Load.PDF)) { main.post(() -> { if (!gone) pdf(f); }); return; }
            List<Block> some = new ArrayList<>(); long[] last = {System.currentTimeMillis()}; boolean[] first = {true};
            new Load(f, b -> { if (gone) throw new IOException("GONE"); if (b.empty() && !b.code) return; if (b.sheet) measure(b); some.add(b); if (some.size() >= (first[0] ? 40 : 400) || System.currentTimeMillis() - last[0] > 1500) { send(some); first[0] = false; last[0] = System.currentTimeMillis(); } }).run(kind);
            send(some); main.post(() -> { done = true; if (all.isEmpty()) note.setText(tr(R.string.empty)); at(); });
        } catch (IOException | RuntimeException | OutOfMemoryError e) { if (gone) return; String m = String.valueOf(e.getMessage()); main.post(() -> { if (all.isEmpty()) { note.setVisibility(View.VISIBLE); note.setText(tr(m.contains("TOO_BIG") || e instanceof OutOfMemoryError ? R.string.too_big : m.contains("LOCKED") ? R.string.locked : m.contains("UNKNOWN") ? R.string.cant : e instanceof SecurityException || e instanceof java.io.FileNotFoundException || m.contains("GONE") ? R.string.no_way : R.string.broken)); } else toast(tr(R.string.rest_broken)); }); }
    }
    private boolean done;
    /** New pieces for the list. Once enough are in, it jumps to where the reader stopped last time. */
    private void send(List<Block> l) {
        List<Block> x = new ArrayList<>(l); l.clear(); float[] w = columns.clone();
        main.post(() -> { if (gone || x.isEmpty()) return; shownColumns = w; all.addAll(x); if (lv == null) list(); rows.notifyDataSetChanged(); if (back >= 0 && all.size() > back) { lv.setSelection(back); back = -1; } at(); });
    }
    private float[] shownColumns = new float[0];
    /** In letters, so a sheet's columns stand under each other. */
    private void measure(Block b) { if (b.cells.length > columns.length) columns = java.util.Arrays.copyOf(columns, b.cells.length); for (int i = 0; i < b.cells.length; i++) columns[i] = Math.min(22, Math.max(columns[i], b.cells[i].length() + 1.5f)); }

    /** The list of paragraphs; made only for what isn't a PDF. */
    private void list() {
        note.setVisibility(View.GONE); lv = new ListView(this) { @Override public boolean isInTouchMode() { return true; } };   // otherwise it only jumps to rows that can be selected, and none can
        lv.setAdapter(rows); lv.setDivider(null); lv.setSelector(new android.graphics.drawable.ColorDrawable(0)); lv.setPadding(0, dp(6), 0, dp(10)); lv.setClipToPadding(false); lv.setFocusable(false); lv.setVerticalScrollBarEnabled(true); body.addView(lv, 0, new FrameLayout.LayoutParams(-1, -1)); back = sp.getInt(mark, -1); keys();
        lv.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() { @Override public void onScrollStateChanged(android.widget.AbsListView v, int s) { } @Override public void onScroll(android.widget.AbsListView v, int a, int n, int t) { at(); } });
    }
    /** Shows a PDF, at the page from last time. */
    private void pdf(File f) {
        try { pdf = new Pdf(this, f, (p, n) -> where.setText(tr(R.string.of, p, n))); note.setVisibility(View.GONE); body.addView(pdf, 0, new FrameLayout.LayoutParams(-1, -1)); pdf.requestFocus(); pdf.go(sp.getInt(mark, 0), false); keys(); }
        catch (IOException e) { note.setText(tr("LOCKED".equals(e.getMessage()) ? R.string.locked : R.string.broken)); }
    }
    /** How far down we are, in percent. */
    private void at() { if (lv == null || all.isEmpty()) return; int n = lv.getLastVisiblePosition(); where.setText(done && !lv.canScrollList(1) ? "100 %" : Math.max(0, lv.getFirstVisiblePosition()) * 100 / Math.max(1, all.size()) + (done ? " %" : " %…")); }
    /** Says at the bottom what the keys do. */
    private void keys() { bar.set("✱", tr(R.string.menu), "#", tr(pdf != null ? R.string.page : R.string.find)); }
    /** A short message. */
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    /** Remembers the place in this file. Only a number of files are kept. */
    @Override protected void onPause() {
        super.onPause(); int p = pdf != null ? pdf.page : lv != null ? lv.getFirstVisiblePosition() : -1; if (p < 0 || mark.isEmpty()) return;
        SharedPreferences.Editor e = sp.edit(); int n = 0; if (!sp.contains(mark)) for (String s : sp.getAll().keySet()) if (s.startsWith("at:") && ++n > 40) { e.remove(s); }
        e.putInt(mark, p).apply();
    }
    /** Closes everything and deletes our copy. */
    @Override protected void onDestroy() { gone = true; if (pdf != null) pdf.close(); if (file != null) file.delete(); super.onDestroy(); }

    // ---- keys

    /** Scrolling, sizes, pages and searching, all with keys. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (pdf == null && lv == null || c == KeyEvent.KEYCODE_BACK || !(c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_POUND || c >= KeyEvent.KEYCODE_DPAD_UP && c <= KeyEvent.KEYCODE_DPAD_CENTER)) return super.dispatchKeyEvent(e);
        if (c >= KeyEvent.KEYCODE_DPAD_UP && c <= KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_2 || c == KeyEvent.KEYCODE_8 || c == KeyEvent.KEYCODE_4 || c == KeyEvent.KEYCODE_6) {
            if (!down) return true; int y = c == KeyEvent.KEYCODE_DPAD_UP || c == KeyEvent.KEYCODE_2 ? -1 : c == KeyEvent.KEYCODE_DPAD_DOWN || c == KeyEvent.KEYCODE_8 || c == KeyEvent.KEYCODE_DPAD_CENTER ? 1 : 0, x = c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_4 ? -1 : y == 0 ? 1 : 0;
            if (pdf != null) { if (y != 0) pdf.scroll(y); else pdf.side(x); } else if (y != 0) lv.scrollListBy(Math.round(y * lv.getHeight() * (c == KeyEvent.KEYCODE_DPAD_CENTER ? .85f : .22f))); else side(x);
            return true;
        }
        if (down || e.isCanceled()) return true;
        switch (c) {
            case KeyEvent.KEYCODE_1: size(-1); break; case KeyEvent.KEYCODE_3: size(1); break; case KeyEvent.KEYCODE_STAR: menu(); break; case KeyEvent.KEYCODE_POUND: ask(); break; case KeyEvent.KEYCODE_9: next(1); break; case KeyEvent.KEYCODE_7: next(-1); break;
            case KeyEvent.KEYCODE_0: if (pdf != null) pdf.go(0, false); else lv.setSelection(0); break;
        }
        return true;
    }
    /** Sheets go sideways, texts a page on. */
    private void side(int x) {
        boolean sheet = false; for (int i = lv.getFirstVisiblePosition(); i <= lv.getLastVisiblePosition() && i < all.size(); i++) if (i >= 0) sheet |= all.get(i).sheet;
        if (!sheet) { lv.scrollListBy(Math.round(x * lv.getHeight() * .9f)); return; }
        float w = 0; for (float f : shownColumns) w += f; w = w * letter() - lv.getWidth(); side = Math.max(0, Math.min(Math.max(0, w), side + x * lv.getWidth() * .5f)); for (int i = 0; i < lv.getChildCount(); i++) lv.getChildAt(i).invalidate(); for (int i = 0; i < lv.getChildCount(); i++) if (lv.getChildAt(i) instanceof SheetRow) lv.getChildAt(i).invalidate();
    }
    /** About the width of one letter; the columns of a sheet are counted in these. */
    private float letter() { return size * .56f * getResources().getDisplayMetrics().scaledDensity; }
    /** Bigger or smaller letters; the paragraph on top stays on top. */
    private void size(int x) { if (pdf != null) { pdf.zoom(x); return; } float s = Math.max(11, Math.min(30, size + x * 2)); if (s == size) return; int p = lv.getFirstVisiblePosition(); size = s; sp.edit().putFloat("size", s).apply(); lv.setAdapter(rows); lv.setSelection(p); }
    /** Asks for a word to find, or for a page number in a PDF. */
    private void ask() {
        EditText e = new EditText(this); e.setSingleLine(); e.setInputType(pdf != null ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); FrameLayout f = new FrameLayout(this); f.setPadding(dp(18), dp(8), dp(18), 0); f.addView(e);
        AlertDialog x = new AlertDialog.Builder(this).setTitle(pdf != null ? tr(R.string.go_page, pdf.pages) : tr(R.string.find)).setView(f).setPositiveButton(android.R.string.ok, (a, w) -> { String s = e.getText().toString().trim(); if (s.isEmpty()) return; if (pdf != null) { try { pdf.go(Integer.parseInt(s) - 1, false); } catch (NumberFormatException ignored) { } } else { find = s.toLowerCase(Locale.getDefault()); next(1); keys(); } }).setNegativeButton(android.R.string.cancel, null).create();
        x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE); x.show();
        e.setOnEditorActionListener((v, i, q) -> { if (q == null || q.getAction() == KeyEvent.ACTION_DOWN) x.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; });
    }
    private int hit = -1;
    /** The next or previous place with the word, seen from what is on the screen. */
    private void next(int dir) {
        if (pdf != null || find.isEmpty()) return; int n = all.size(), from = hit >= lv.getFirstVisiblePosition() && hit <= lv.getLastVisiblePosition() ? hit + dir : dir > 0 ? lv.getFirstVisiblePosition() : lv.getFirstVisiblePosition() - 1;
        for (int i = from; i >= 0 && i < n; i += dir) if (has(all.get(i))) { hit = i; rows.notifyDataSetChanged(); lv.setSelectionFromTop(i, dp(20)); return; }
        toast(tr(R.string.no_more));
    }
    /** Whether the word is in this piece. */
    private boolean has(Block b) { if (b.cells != null) { for (CharSequence c : b.cells) if (c.toString().toLowerCase(Locale.getDefault()).contains(find)) return true; return false; } return b.text.toString().toLowerCase(Locale.getDefault()).contains(find); }
    /** The star menu. */
    private void menu() {
        List<String> s = new ArrayList<>(); List<Runnable> a = new ArrayList<>();
        s.add(tr(pdf != null ? R.string.page : R.string.find)); a.add(this::ask); if (!find.isEmpty()) { s.add(tr(R.string.find_next)); a.add(() -> next(1)); s.add(tr(R.string.find_before)); a.add(() -> next(-1)); }
        List<Integer> h = new ArrayList<>(); for (int i = 0; i < all.size() && h.size() < 400; i++) if (all.get(i).head > 0 && all.get(i).head < 4) h.add(i);
        if (h.size() > 1) { s.add(tr(R.string.contents)); a.add(() -> { String[] n = new String[h.size()]; for (int i = 0; i < n.length; i++) { Block b = all.get(h.get(i)); n[i] = new String(new char[(b.head - 1) * 3]).replace('\0', ' ') + b.text; } new AlertDialog.Builder(this).setTitle(tr(R.string.contents)).setItems(n, (x, i) -> lv.setSelection(h.get(i))).show(); }); }
        s.add(tr(R.string.to_start)); a.add(() -> { if (pdf != null) pdf.go(0, false); else lv.setSelection(0); }); s.add(tr(R.string.to_end)); a.add(() -> { if (pdf != null) pdf.go(pdf.pages - 1, false); else lv.setSelection(all.size() - 1); });
        s.add(tr(R.string.keys)); a.add(() -> new AlertDialog.Builder(this).setTitle(tr(R.string.keys)).setMessage(tr(pdf != null ? R.string.help_pdf : R.string.help)).setPositiveButton(android.R.string.ok, null).show());
        new AlertDialog.Builder(this).setTitle(name).setItems(s.toArray(new String[0]), (x, i) -> a.get(i).run()).show();
    }

    // ---- the text

    /** Turns pieces into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return all.size(); }
        @Override public Object getItem(int i) { return all.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 5; }
        /** Rows can't be picked, the list only scrolls. */
        @Override public boolean areAllItemsEnabled() { return false; }
        /** Rows can't be picked, the list only scrolls. */
        @Override public boolean isEnabled(int i) { return false; }
        @Override public int getItemViewType(int i) { Block b = all.get(i); return b.sheet ? 1 : b.cells != null ? 2 : b.image != null ? 3 : b.line ? 4 : 0; }
        /** Fills a row: sheet, table, picture, line or text. */
        @Override public View getView(int i, View v, ViewGroup g) {
            Block b = all.get(i); int t = getItemViewType(i), hl = i == hit && !find.isEmpty() ? k.accent & 0xFFFFFF | 0x55000000 : 0;
            if (t == 1) { SheetRow r = v == null ? new SheetRow(Reader.this) : (SheetRow) v; r.set(b, hl); return r; }
            if (t == 2) {
                LinearLayout l = new LinearLayout(Reader.this); l.setPadding(dp(10), 0, dp(10), 0); l.setBackgroundColor(hl);
                for (CharSequence c : b.cells) { TextView x = text(size - 2); x.setText(c); x.setPadding(dp(5), dp(4), dp(5), dp(4)); android.graphics.drawable.GradientDrawable e = new android.graphics.drawable.GradientDrawable(); e.setStroke(1, k.dim); x.setBackground(e); l.addView(x, new LinearLayout.LayoutParams(0, -1, 1)); } return l;
            }
            if (t == 3) { ImageView p = v == null ? new ImageView(Reader.this) : (ImageView) v; p.setAdjustViewBounds(true); p.setScaleType(ImageView.ScaleType.FIT_CENTER); p.setPadding(dp(10), dp(6), dp(10), dp(6)); picture(p, b.image); return p; }
            if (t == 4) { FrameLayout f = new FrameLayout(Reader.this); View x = new View(Reader.this); x.setBackgroundColor(k.dim); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-1, Math.max(1, dp(1))); q.setMargins(dp(14), dp(12), dp(14), dp(12)); f.addView(x, q); return f; }
            LinearLayout l = (LinearLayout) v; if (l == null) { l = new LinearLayout(Reader.this); TextView x = text(size); x.setGravity(Gravity.END); l.addView(x); l.addView(text(size), new LinearLayout.LayoutParams(0, -2, 1)); }
            TextView u = (TextView) l.getChildAt(0), x = (TextView) l.getChildAt(1); float s = size * (b.head == 0 ? 1 : b.head == 1 ? 1.5f : b.head == 2 ? 1.3f : b.head == 3 ? 1.15f : 1.05f); x.setTextSize(s); u.setTextSize(s); x.setText(b.text); x.setTextColor(b.head > 0 && b.head < 3 ? k.accent : b.quote ? k.dim : k.text); x.setTypeface(b.code ? Typeface.MONOSPACE : Typeface.DEFAULT, b.head > 0 ? Typeface.BOLD : Typeface.NORMAL);
            u.setText(b.bullet == null ? "" : b.bullet + " "); u.setVisibility(b.bullet == null ? View.GONE : View.VISIBLE); int in = dp(12) + dp(14) * Math.max(0, Math.min(6, b.indent) - (b.bullet != null ? 1 : 0)) + (b.quote ? dp(14) : 0); boolean plain = b.code && b.text.toString().indexOf('\n') < 0; l.setPadding(in, plain ? 0 : dp(b.head > 0 ? 12 : 4), dp(12), plain ? 0 : dp(4)); l.setBackgroundColor(hl); return l;
        }
    }
    /** A text in the colour of the theme. */
    private TextView text(float s) { TextView t = new TextView(this); t.setTextSize(s); t.setTextColor(k.text); t.setTextIsSelectable(false); return t; }
    /** Loads a picture away from the screen, no bigger than needed. */
    private void picture(ImageView v, String n) {
        v.setTag(n); Bitmap b = pics.get(n); v.setImageBitmap(b); v.setMinimumHeight(b == null ? dp(60) : 0); if (b != null) return;
        new Thread(() -> { Bitmap x = null; byte[] q = Load.picture(file, n); if (q != null) try { BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(q, 0, q.length, o); o.inSampleSize = 1; while (o.outWidth / o.inSampleSize > 960 || o.outHeight / o.inSampleSize > 1700) o.inSampleSize *= 2; o.inJustDecodeBounds = false; o.inPreferredConfig = Bitmap.Config.RGB_565; x = BitmapFactory.decodeByteArray(q, 0, q.length, o); } catch (RuntimeException | OutOfMemoryError ignored) { }
            Bitmap y = x; main.post(() -> { if (gone) return; if (y != null) pics.put(n, y); if (n.equals(v.getTag())) { v.setImageBitmap(y); v.setMinimumHeight(0); } }); }).start();
    }
    /** One line of a sheet. All of them move sideways together, the row number stays. */
    private final class SheetRow extends View {
        private final TextPaint p = new TextPaint(TextPaint.ANTI_ALIAS_FLAG); private Block b; private int hl;
        /** A row of a sheet, drawn by hand: hundreds of small text fields would be far too slow. */
        SheetRow(Context c) { super(c); }
        /** Gives it other cells and says whether it is highlighted. */
        void set(Block b, int hl) { this.b = b; this.hl = hl; p.setTextSize(size * getResources().getDisplayMetrics().scaledDensity); requestLayout(); invalidate(); }
        /** As wide as the screen, as tall as the letters need. */
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(p.getTextSize() * 1.7f)); }
        /** Draws the cells; the row number stays in place while the rest moves sideways. */
        @Override protected void onDraw(Canvas c) {
            p.setColor(hl); c.drawRect(0, 0, getWidth(), getHeight(), p); float u = letter(), h = getHeight(), y = h / 2 - (p.ascent() + p.descent()) / 2, first = columns(0) * u, x = first - side; c.save(); c.clipRect(first, 0, getWidth(), h);
            for (int i = 1; i < b.cells.length && x < getWidth(); i++) { float w = columns(i) * u; if (x + w > first) { p.setColor(k.text); c.drawText(TextUtils.ellipsize(b.cells[i], p, w - u, TextUtils.TruncateAt.END).toString(), x + u / 2, y, p); p.setColor(k.dim & 0xFFFFFF | 0x50000000); c.drawRect(x, 0, x + 1, h, p); } x += w; }
            c.restore(); p.setColor(k.dim); c.drawText(b.cells[0].toString(), u / 2, y, p); p.setColor(k.dim & 0xFFFFFF | 0x50000000); c.drawRect(0, h - 1, getWidth(), h, p);
        }
        /** How wide a column is, in letters. */
        private float columns(int i) { return i < shownColumns.length ? shownColumns[i] : 6; }
    }
}
