// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.files;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.telephony.PhoneNumberUtils;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.MimeTypeMap;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyLook;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The places, then folders and files. The same screen is the file picker for other apps (Pick). */
public class Files extends Activity implements Work.Watcher {
    static final int BROWSE = 0, OPEN = 1, SAVE = 2, TREE = 3;
    private static final int APP = 5;
    /** What was cut or copied, until it is pasted. */
    private static List<Node> clip; private static boolean cut;

    private int mode = BROWSE; private boolean many, onlyLocal, openable; private String[] types;
    private PonyLook k; private float d; private SharedPreferences sp;
    private TextView title, where, empty; private ListView lv; private KeyBar bar; private final Rows rows = new Rows();
    /** null = the places. */
    private Node at; private String found; private boolean loading; private volatile int turn;
    private List<Object> items = new ArrayList<>(); private final Map<String, Node> marked = new LinkedHashMap<>();
    private final Map<String, String> last = new HashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor(), pics = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> thumbs = new LruCache<>(48); private final Set<String> asked = new HashSet<>();
    private AlertDialog progress; private ProgressBar meter; private TextView doing;
    private final BroadcastReceiver cards = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (at == null || at instanceof Local && !((Local) at).f.exists()) go(null); } };

    /** Off the screen's thread. Once the screen is closed there is nothing left to do it for. */
    private void bg(Runnable r) { if (!io.isShutdown()) io.execute(r); }
    private void ui(Runnable r) { main.post(() -> { if (!isDestroyed()) r.run(); }); }
    /** Screen pixels for a size that is the same on every screen. */
    private int dp(float x) { return Math.round(x * d); }
    /** Whether another app wants us to pick something. */
    private boolean picking() { return mode != BROWSE; }

    // ---- start

    /** Builds the screen and goes where the app was opened for. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Job.home = getFilesDir(); k = new PonyLook(this); d = getResources().getDisplayMetrics().density; sp = getSharedPreferences("files", 0); org.ponydroidos.files.Root.mayWrite = sp.getBoolean("root", false) && sp.getBoolean("root_write", false);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL); head.setBackground(k.titleBar()); head.setPadding(dp(11), dp(3), dp(11), dp(4)); head.setMinimumHeight(dp(34)); head.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(this); title.setTextSize(19); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); title.setTextColor(k.barText); title.setSingleLine(); title.setEllipsize(TextUtils.TruncateAt.MIDDLE); head.addView(k.sign(title));
        where = new TextView(this); where.setTextSize(13); where.setTextColor(k.barText); where.setAlpha(.75f); where.setSingleLine(); where.setEllipsize(TextUtils.TruncateAt.START); head.addView(where);
        l.addView(head, new LinearLayout.LayoutParams(-1, -2));
        android.widget.FrameLayout f = new android.widget.FrameLayout(this);
        lv = new ListView(this); lv.setAdapter(rows); lv.setSelector(k.selector()); lv.setDrawSelectorOnTop(false); lv.setDivider(new android.graphics.drawable.ColorDrawable(k.line())); lv.setDividerHeight(1); lv.setDefaultFocusHighlightEnabled(false); lv.setFastScrollEnabled(false);
        lv.setOnItemClickListener((p, v, i, id) -> open(i));
        lv.setOnItemLongClickListener((p, v, i, id) -> { lv.setSelection(i); menu(); return true; });
        lv.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** The highlight moved: colours and key names follow. */
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int i, long id) { rows.tint(); keys(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { keys(); }
        });
        f.addView(lv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        empty = new TextView(this); empty.setTextSize(16); empty.setTextColor(k.dim); empty.setGravity(Gravity.CENTER); empty.setPadding(dp(20), 0, dp(20), 0); f.addView(empty, new android.widget.FrameLayout.LayoutParams(-1, -1));
        l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l);
        String start = b == null ? null : b.getString("at");
        read(getIntent(), start == null);
        if (start != null) go(new Local(new File(start)));
    }
    /** Remembers the folder in case Android closes us in the background. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); if (at instanceof Local) b.putString("at", at.path()); }
    /** Opened again while running, for another folder or by another app. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (Intent.ACTION_MAIN.equals(i.getAction())) return; setIntent(i); read(i, true); }

    /** Works out what is wanted: just browsing, or picking a file, a folder or a name to save as. */
    private void read(Intent i, boolean go) {
        String a = i.getAction() == null ? "" : i.getAction();
        mode = a.equals(Intent.ACTION_GET_CONTENT) || a.equals(Intent.ACTION_OPEN_DOCUMENT) ? OPEN : a.equals(Intent.ACTION_CREATE_DOCUMENT) ? SAVE : a.equals(Intent.ACTION_OPEN_DOCUMENT_TREE) ? TREE : BROWSE;
        if (!(this instanceof Pick)) mode = BROWSE;
        many = mode == OPEN && i.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false); onlyLocal = i.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false); openable = i.hasCategory(Intent.CATEGORY_OPENABLE) || mode == SAVE;
        types = i.getStringArrayExtra(Intent.EXTRA_MIME_TYPES); if (types == null || types.length == 0) types = i.getType() == null ? null : new String[]{i.getType()};
        if (!go) return;
        Uri u = picking() ? i.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI) : i.getData(); String used = picking() ? sp.getString("picked", null) : null;
        if (a.equals("android.intent.action.VIEW_DOWNLOADS")) { go(new Local(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))); return; }
        if (u == null) { if (used != null && new File(used).isDirectory()) go(new Local(new File(used))); else go(null); return; }
        say(tr(R.string.loading)); bg(() -> { Node n = null; try { n = Place.node(this, u); if (n != null && !n.dir) n = n.parent(); } catch (IOException | RuntimeException ignored) { } Node x = n; ui(() -> go(x)); });
    }
    /** Listens for cards going in and out, and shows work that is still going on. */
    @Override protected void onStart() {
        super.onStart(); IntentFilter f = new IntentFilter(); f.addAction(Intent.ACTION_MEDIA_MOUNTED); f.addAction(Intent.ACTION_MEDIA_UNMOUNTED); f.addAction(Intent.ACTION_MEDIA_EJECT); f.addDataScheme("file"); registerReceiver(cards, f);
        Work.watcher = this; Job j = Work.job; if (j != null) onWork(j); else if (rows.getCount() > 0) reload();
    }
    /** Work goes on without the screen, so only its window closes. */
    @Override protected void onStop() { super.onStop(); unregisterReceiver(cards); if (Work.watcher == this) Work.watcher = null; if (progress != null) { progress.dismiss(); progress = null; } }
    /** Whatever is still being read isn't needed any more. */
    @Override protected void onDestroy() { turn++; io.shutdownNow(); pics.shutdownNow(); super.onDestroy(); }

    // ---- going places

    /** The highlighted row: a file, a place, an app or nothing. */
    private Object selected() { int i = lv.getSelectedItemPosition(); return i >= 0 && i < items.size() ? items.get(i) : null; }
    /** The highlighted row if it is a file or folder. */
    private Node node() { Object o = selected(); return o instanceof Node ? (Node) o : null; }
    /** The text in the middle of an empty list. */
    private void say(String s) { empty.setText(s); empty.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    /** Reads the folder again, unless search results are showing. */
    void reload() { if (found == null) load(at, null, null); }
    /** Goes to a folder; null is the first page. */
    private void go(Node n) { go(n, null); }
    /** Goes to a folder and highlights a name, else the one that was highlighted there last. */
    private void go(Node n, String select) { if (at != null && node() != null) last.put(at.path(), node().name); marked.clear(); found = null; load(n, select != null ? select : n == null ? null : last.get(n.path()), null); }

    /** Reads a folder, or searches it, away from the screen. A newer call makes this one worthless ("turn"). */
    private void load(Node n, String select, String search) {
        boolean same = n == null ? at == null : n.same(at); Object was = selected(); String keep = select != null ? select : same && was instanceof Node ? ((Node) was).name : null; int pos = same ? lv.getSelectedItemPosition() : 0;
        int t = ++turn; loading = true; main.postDelayed(() -> { if (loading && t == turn) { items = new ArrayList<>(); rows.notifyDataSetChanged(); say(tr(search != null ? R.string.searching : R.string.loading)); } }, 250);
        bg(() -> {
            List<Object> l = new ArrayList<>(); String bad = null;
            try {
                if (n == null) {
                    l.addAll(Place.all(this, picking(), sp.getBoolean("root", false), new TreeSet<>(sp.getStringSet("stars", Collections.emptySet()))));
                    if (mode == OPEN && Intent.ACTION_GET_CONTENT.equals(getIntent().getAction())) l.addAll(apps());
                } else if (search != null) { List<Node> f = new ArrayList<>(); search(n, search.toLowerCase(Locale.getDefault()), f, t, 0); l.addAll(sorted(f)); }
                else { List<Node> f = new ArrayList<>(); for (Node x : n.list()) if (fits(x)) f.add(x); l.addAll(sorted(f)); }
            } catch (IOException | RuntimeException e) { bad = Say.wrong(Job.why(e)); }
            String m = bad;
            ui(() -> {
                if (t != turn) return;
                loading = false; at = n; found = search; items = l; rows.notifyDataSetChanged();
                for (String p : new ArrayList<>(marked.keySet())) { boolean here = false; for (Object o : l) here |= o instanceof Node && ((Node) o).path().equals(p); if (!here) marked.remove(p); }
                int s = Math.max(0, Math.min(pos, l.size() - 1)); if (keep != null) for (int i = 0; i < l.size(); i++) if (l.get(i) instanceof Node && ((Node) l.get(i)).name.equals(keep)) s = i;
                lv.setSelection(s); lv.requestFocus(); say(m != null ? m : !l.isEmpty() ? "" : tr(search != null ? R.string.nothing_found : types != null && mode == OPEN ? R.string.nothing_fits : R.string.empty_folder));
                head(); keys(); ui(rows::tint);
            });
        });
    }
    /** The title: where we are, how many are marked, or what is to be picked. */
    private void head() {
        String w = mode == OPEN ? tr(many ? R.string.pick_files : R.string.pick_file) : mode == SAVE ? tr(R.string.pick_save) : mode == TREE ? tr(R.string.pick_folder) : null;
        title.setText(!marked.isEmpty() ? tr(R.string.marked, Say.items(marked.size())) : found != null ? tr(R.string.results, found) : at == null ? w != null ? w : tr(R.string.app_name) : at.name.isEmpty() || Place.top(this, at) ? Place.say(this, at) : at.name);
        String s = at == null ? "" : w != null ? w : Place.say(this, at); where.setText(s); where.setVisibility(s.isEmpty() || s.contentEquals(title.getText()) ? View.GONE : View.VISIBLE);
    }
    /** One folder up; false when there is nowhere to go. */
    private boolean up() {
        if (found != null) { go(at); return true; }
        if (at == null) return false;
        Node p = Place.top(this, at) ? null : at.parent(); String n = at instanceof Zip && p instanceof Local ? ((Zip) at).file.name : at.name;
        if (at instanceof Zip && p instanceof Local) ((Zip) at).close();
        if (p instanceof Local && !((Local) p).f.canRead()) p = null;
        go(p, n); return true;
    }

    // ---- what is shown

    /** Android keeps other apps' own folders out of every picker, and so do we. */
    private static boolean closed(Node n) { String p = n.path().toLowerCase(Locale.ROOT); return n instanceof Local && p.matches("/storage/(emulated/\\d+|[^/]+)/android/(data|obb)(/.*)?"); }
    /** Whether a file is shown: hidden ones, our own unfinished ones, and the kinds another app didn't ask for stay out. */
    private boolean fits(Node n) {
        if (n.name.startsWith(".pony-") && n.name.endsWith(".part")) return false;
        if (n.name.startsWith(".") && !sp.getBoolean("hidden", false)) return false;
        if (!picking()) return true;
        if (closed(n) || n instanceof Doc && openable && (((Doc) n).flags & Document.FLAG_VIRTUAL_DOCUMENT) != 0) return false;
        if (n.dir) return true;
        if (mode != OPEN) return mode == SAVE;
        return types == null || fits(n.mime());
    }
    /** Whether a kind is one the other app asked for. */
    private boolean fits(String m) {
        for (String t : types) if (t != null && (t.equals("*/*") || t.equals("*") || ClipDescription.compareMimeTypes(m, t))) return true;
        return false;
    }
    /** Puts the list in order, folders first. */
    private List<Node> sorted(List<Node> l) {
        int by = sp.getInt("sort", 0); boolean down = sp.getBoolean("down", false);
        Comparator<Node> c = by == 1 ? Comparator.comparingLong(n -> n.time) : by == 2 ? Comparator.comparingLong(n -> n.size) : (a, b) -> natural(a.name, b.name);
        if (down) c = c.reversed();
        l.sort(Comparator.<Node, Boolean>comparing(n -> !n.dir).thenComparing(c).thenComparing((a, b) -> natural(a.name, b.name))); return l;
    }
    /** "2" comes before "10". */
    static int natural(String a, String b) {
        int i = 0, j = 0, n = a.length(), m = b.length();
        while (i < n && j < m) {
            char x = a.charAt(i), y = b.charAt(j);
            if (x >= '0' && x <= '9' && y >= '0' && y <= '9') {
                int p = i, q = j; while (p < n && a.charAt(p) == '0') p++; while (q < m && b.charAt(q) == '0') q++;
                int e = p, f = q; while (e < n && a.charAt(e) >= '0' && a.charAt(e) <= '9') e++; while (f < m && b.charAt(f) >= '0' && b.charAt(f) <= '9') f++;
                if (e - p != f - q) return e - p - (f - q);
                int r = a.substring(p, e).compareTo(b.substring(q, f)); if (r != 0) return r;
                i = e; j = f; continue;
            }
            int r = Character.compare(Character.toLowerCase(x), Character.toLowerCase(y)); if (r != 0) return r;
            i++; j++;
        }
        return n - i != m - j ? (n - i) - (m - j) : a.compareTo(b);
    }
    /** Searches a folder and those in it, 500 results at most. */
    private void search(Node in, String s, List<Node> out, int t, int deep) throws IOException {
        for (Node n : in.list()) {
            if (t != turn || out.size() >= 500) return;
            if (!fits(n)) continue;
            if (n.name.toLowerCase(Locale.getDefault()).contains(s)) out.add(n);
            if (n.dir && !n.link && deep < 40) try { search(n, s, out, t, deep + 1); } catch (IOException ignored) { }
        }
    }
    /** Other apps that can also give the kind of file that is wanted. */
    private List<Object> apps() {
        List<Object> l = new ArrayList<>(); PackageManager pm = getPackageManager(); Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(getIntent().getType() == null ? "*/*" : getIntent().getType());
        for (ResolveInfo r : pm.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)) {
            if (r.activityInfo.packageName.equals(getPackageName()) || r.activityInfo.packageName.equals("com.android.documentsui") || !r.activityInfo.exported) continue;
            Place p = new Place(r.loadLabel(pm).toString(), tr(R.string.another_app), R.drawable.ic_app, null); p.app = r; l.add(p);
        }
        return l;
    }

    /** Turns files, places and apps into rows. */
    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        /** Fills a row. Pictures come in later, so scrolling stays quick. */
        @Override public View getView(int i, View v, ViewGroup g) {
            Row r;
            if (v == null) { r = new Row(); r.v.setTag(r); } else r = (Row) v.getTag();
            Object o = items.get(i); r.of = o; r.pic.setImageTintList(null); r.no.setText(String.valueOf(i + 1)); r.no.setVisibility(o instanceof Place && i < 9 ? View.VISIBLE : View.GONE);
            if (o instanceof Place) {
                Place p = (Place) o; r.name.setText(p.title); r.sub.setText(p.sub); r.mark.setVisibility(View.GONE);
                Bitmap b = p.app == null ? art(p.icon) : k.picture("l_" + PonyLook.art(p.app.activityInfo.applicationInfo, p.app.activityInfo.name) + ".webp"); Drawable a = b == null ? null : new android.graphics.drawable.BitmapDrawable(getResources(), b); r.own = a != null; if (a != null) r.pic.setImageDrawable(a); else r.pic.setImageResource(p.icon);
            } else {
                Node n = (Node) o; r.name.setText(n.name); String s = Say.line(Files.this, n); if (found != null && n.parent() != null) s = Place.say(Files.this, n.parent());
                r.sub.setText(s); r.mark.setVisibility(marked.containsKey(n.path()) ? View.VISIBLE : View.GONE);
                Bitmap b = thumb(n); if (b == null) b = art(icon(n)); r.own = b != null; if (b != null) r.pic.setImageBitmap(b); else r.pic.setImageResource(icon(n));
            }
            r.sub.setVisibility(r.sub.length() == 0 ? View.GONE : View.VISIBLE); r.tint(i == lv.getSelectedItemPosition());
            return r.v;
        }
        /** Only recolours the rows on the screen, which is much cheaper than filling them again. */
        void tint() { for (int i = 0; i < lv.getChildCount(); i++) { Object t = lv.getChildAt(i).getTag(); if (t instanceof Row) ((Row) t).tint(lv.getFirstVisiblePosition() + i == lv.getSelectedItemPosition()); } }
    }
    /** The parts of one row. */
    private final class Row {
        final LinearLayout v = new LinearLayout(Files.this); final ImageView pic = new ImageView(Files.this), mark = new ImageView(Files.this); final TextView no = new TextView(Files.this), name = new TextView(Files.this), sub = new TextView(Files.this); boolean own; Object of;
        /** Icon, name with a second line, and the tick for marked files. */
        Row() {
            v.setGravity(Gravity.CENTER_VERTICAL); v.setPadding(dp(10), dp(6), dp(10), dp(6)); v.setMinimumHeight(dp(52)); pic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            no.setTextSize(14); no.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); no.setTextColor(k.text); no.setGravity(Gravity.CENTER); no.setIncludeFontPadding(false); no.setBackground(k.number()); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(19), dp(19)); q.setMarginEnd(dp(9)); v.addView(no, q); v.addView(pic, new LinearLayout.LayoutParams(dp(36), dp(36)));
            LinearLayout t = new LinearLayout(Files.this); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(10), 0, 0, 0);
            name.setTextSize(17.5f); name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); name.setTextColor(k.text); name.setMaxLines(2); name.setEllipsize(TextUtils.TruncateAt.MIDDLE); sub.setTextSize(13); sub.setTextColor(k.soft()); sub.setSingleLine(); sub.setEllipsize(TextUtils.TruncateAt.START);
            t.addView(name); t.addView(sub); v.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); mark.setImageResource(R.drawable.ic_check); v.addView(mark, new LinearLayout.LayoutParams(dp(26), dp(26)));
        }
        /** Colours for a highlighted or a normal row, from the theme. */
        void tint(boolean on) {
            boolean f = of instanceof Place || of instanceof Node && ((Node) of).dir;
            pic.setImageTintList(own ? null : android.content.res.ColorStateList.valueOf(on ? k.text : f ? k.accent : k.dim)); mark.setImageTintList(android.content.res.ColorStateList.valueOf(on ? k.text : k.accent));
        }
    }
    private final android.util.SparseArray<Bitmap> arts = new android.util.SparseArray<>();
    /** The theme's picture in place of one of our icons, null when it has none. */
    private Bitmap art(int icon) {
        if (arts.indexOfKey(icon) < 0) arts.put(icon, k.picture("l_" + (icon == R.drawable.ic_folder ? "folder" : icon == R.drawable.ic_image ? "prints" : icon == R.drawable.ic_video ? "tv" : icon == R.drawable.ic_audio ? "music" : icon == R.drawable.ic_apk || icon == R.drawable.ic_app ? "apps"
                : icon == R.drawable.ic_archive ? "data" : icon == R.drawable.ic_text ? "note" : icon == R.drawable.ic_phone ? "chip" : icon == R.drawable.ic_card ? "card" : icon == R.drawable.ic_star ? "mark" : icon == R.drawable.ic_download ? "folder" : icon == R.drawable.ic_root ? "chip" : "pages") + ".webp"));
        return arts.get(icon);
    }
    /** The icon for a kind of file. */
    static int icon(Node n) {
        if (n.dir) return R.drawable.ic_folder;
        String m = n.mime();
        return m.startsWith("image/") ? R.drawable.ic_image : m.startsWith("video/") ? R.drawable.ic_video : m.startsWith("audio/") || m.equals("application/ogg") ? R.drawable.ic_audio : m.equals("application/vnd.android.package-archive") ? R.drawable.ic_apk
                : Job.isArchive(n.name) ? R.drawable.ic_archive : text(n) || m.startsWith("text/") || m.matches("application/(pdf|rtf|msword|epub.zip|vnd.(oasis|openxml).*)") ? R.drawable.ic_text : R.drawable.ic_file;
    }
    /** Whether our own text screen can show it; what the Reader does better goes there. */
    static boolean text(Node n) { String m = n.mime(); return m.startsWith("text/") && !m.matches("text/(html|(x-)?markdown|csv|comma-separated-values|tab-separated-values|rtf|.*calendar|.*vcard)") || n.name.toLowerCase(Locale.ROOT).matches(".*\\.(json[5lc]?|geojson|xml|ini|conf|cfg|log|prop|rc|sh|py|js|ts|css|java|kt|c|h|cpp|bp|mk|gradle|lrc|srt|vtt|sub|yml|yaml|toml|properties|sql|bat|ps1|m3u8?|pls|cue|nfo|url|desktop|patch|diff|tex|jad|svg)|\\.[a-z]+rc|license|readme|makefile|notice"); }
    /** A small picture of a photo or video, or null. */
    private Bitmap thumb(Node n) {
        if (n.dir || !sp.getBoolean("thumbs", true)) return null;
        String m = n.mime(); boolean img = m.startsWith("image/"), vid = m.startsWith("video/");
        if (!img && !vid || !(n instanceof Local) && !(n instanceof Doc && (((Doc) n).flags & Document.FLAG_SUPPORTS_THUMBNAIL) != 0)) return null;
        String key = n.path() + n.time; Bitmap b = thumbs.get(key); if (b != null || !asked.add(key)) return b;
        if (!pics.isShutdown()) pics.execute(() -> {
            boolean shown = false; for (Object o : items) if (o == n) { shown = true; break; }
            Bitmap x = null; int s = dp(36);
            if (shown) try {
                x = n instanceof Doc ? DocumentsContract.getDocumentThumbnail(getContentResolver(), ((Doc) n).uri, new Point(s, s), null) : img ? ThumbnailUtils.createImageThumbnail(((Local) n).f, new Size(s, s), null) : ThumbnailUtils.createVideoThumbnail(((Local) n).f, new Size(s, s), null);
                if (x != null && Math.max(x.getWidth(), x.getHeight()) > s * 2) { float q = (float) s / Math.max(x.getWidth(), x.getHeight()); x = Bitmap.createScaledBitmap(x, Math.max(1, Math.round(x.getWidth() * q)), Math.max(1, Math.round(x.getHeight() * q)), true); }
            } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
            Bitmap y = x; boolean retry = !shown; ui(() -> { if (retry) asked.remove(key); if (y != null) { thumbs.put(key, y); rows.notifyDataSetChanged(); } });
        });
        return null;
    }

    // ---- keys

    /** Says at the bottom what the keys do right now. */
    private void keys() {
        Node n = node(); Object o = selected(); String ok = o == null ? null : "OK", w = n == null || n.dir ? tr(R.string.open) : picking() ? tr(R.string.choose) : tr(R.string.open);
        if (n != null && !marked.isEmpty()) w = tr(picking() ? R.string.choose : R.string.mark);
        String hash = null, h = "";
        if (at != null && found == null) {
            if (mode == SAVE) { hash = at.canWrite() ? "#" : null; h = tr(R.string.save_here); }
            else if (mode == TREE) { hash = "#"; h = tr(R.string.use_folder); }
            else if (mode == BROWSE && clip != null) { hash = at.canWrite() ? "#" : null; h = tr(cut ? R.string.move_here : R.string.copy_here); }
        }
        if (hash == null && n != null && (mode == BROWSE && clip == null || many && !n.dir)) { hash = "#"; h = tr(marked.containsKey(n.path()) ? R.string.unmark : R.string.mark); }
        bar.set("✱", tr(R.string.menu), ok, w, hash, h);
    }
    private boolean held;
    /** All keys: number keys jump through the list, star opens the menu, hash marks or puts down. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, digit = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9;
        if (c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT) { if (down) lv.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, c == KeyEvent.KEYCODE_DPAD_LEFT ? KeyEvent.KEYCODE_PAGE_UP : KeyEvent.KEYCODE_PAGE_DOWN)); return true; }
        if (!digit && c != KeyEvent.KEYCODE_STAR && c != KeyEvent.KEYCODE_POUND) return super.dispatchKeyEvent(e);
        if (down || e.isCanceled()) return true;
        if (digit && c != KeyEvent.KEYCODE_0 && !items.isEmpty() && items.get(0) instanceof Place) { int i = c - KeyEvent.KEYCODE_1; if (i < items.size()) open(i); return true; }   // the places have their number before them
        if (c == KeyEvent.KEYCODE_STAR) menu(); else if (c == KeyEvent.KEYCODE_POUND) hash(); else if (c == KeyEvent.KEYCODE_1) { if (at != null) ask(); } else if (c == KeyEvent.KEYCODE_0) { if (node() != null) info(node()); } else jump((char) ('0' + c - KeyEvent.KEYCODE_0));
        return true;
    }
    /** 2 goes to the next name with A, B, C or 2, and so on. */
    private void jump(char key) {
        int n = items.size(), p = Math.max(0, lv.getSelectedItemPosition());
        for (int i = 1; i <= n; i++) {
            Object o = items.get((p + i) % n); String s = o instanceof Node ? ((Node) o).name : ((Place) o).title;
            s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD); if (s.startsWith(".") && s.length() > 1) s = s.substring(1); if (s.isEmpty()) continue;
            if (PhoneNumberUtils.convertKeypadLettersToDigits(s.substring(0, 1)).charAt(0) == key) { lv.setSelection((p + i) % n); return; }
        }
    }
    /** The hash key: save here, pick this folder, paste or mark, whichever is on. */
    private void hash() {
        Node n = node();
        if (at != null && found == null) {
            if (mode == SAVE) { if (at.canWrite()) save(); return; }
            if (mode == TREE) { tree(); return; }
            if (mode == BROWSE && clip != null) { if (at.canWrite()) paste(); return; }
        }
        if (n != null && (mode == BROWSE || many && !n.dir)) mark(n);
    }
    /** Marks or unmarks, then moves on to the next one. */
    private void mark(Node n) {
        if (marked.remove(n.path()) == null) marked.put(n.path(), n);
        int i = lv.getSelectedItemPosition(); rows.notifyDataSetChanged(); if (i + 1 < items.size()) lv.setSelection(i + 1); head(); keys();
    }
    /** Back: first unmark, then stop loading, then one folder up, then out. */
    @Override public void onBackPressed() {
        if (!marked.isEmpty()) { marked.clear(); rows.notifyDataSetChanged(); head(); keys(); return; }
        if (loading && found == null && at != null) { turn++; loading = false; }
        if (!up()) super.onBackPressed();
    }

    // ---- OK

    /** OK on a row. */
    private void open(int i) {
        if (i < 0 || i >= items.size()) return;
        Object o = items.get(i);
        if (o instanceof Place) {
            Place p = (Place) o;
            if (p.app != null) { Intent x = new Intent(getIntent()); x.setFlags(0); x.setSelector(null); x.setPackage(null); x.setComponent(new ComponentName(p.app.activityInfo.packageName, p.app.activityInfo.name)); startActivityForResult(x, APP); return; }
            int t = ++turn; bg(() -> { try { Node n = p.open.open(); ui(() -> { if (t == turn) go(n); }); } catch (IOException | RuntimeException e) { ui(() -> toast(Say.wrong(Job.why(e)))); } });
            return;
        }
        Node n = (Node) o;
        if (!marked.isEmpty() && !picking()) { mark(n); return; }
        if (n.dir) { go(n); return; }
        if (mode == OPEN) { if (marked.isEmpty()) give(Collections.singletonList(n)); else { marked.put(n.path(), n); give(new ArrayList<>(marked.values())); } return; }
        if (mode == SAVE) { save(n.name); return; }
        if (mode == TREE) return;
        if (n instanceof Local && n.name.toLowerCase(Locale.ROOT).matches(".*\\.(zip|cbz)")) {
            bg(() -> { try { Zip z = Zip.open((Local) n); ui(() -> go(z)); } catch (IOException | RuntimeException e) { ui(() -> toast(Say.wrong("BROKEN"))); } }); return;
        }
        if (n instanceof Local && Job.isArchive(n.name)) { new AlertDialog.Builder(this).setTitle(n.name).setMessage(tr(R.string.ask_unpack)).setPositiveButton(tr(R.string.unpack), (x, w) -> work(new Job(Job.UNPACK, one(n), at, null))).setNegativeButton(android.R.string.cancel, null).show(); return; }
        if (text(n)) { asText(n); return; }
        if (n instanceof Local && n.mime().equals("application/vnd.android.package-archive")) { install((Local) n); return; }
        with(n, false);
    }
    /** Opens anything as text. */
    private void asText(Node n) { Text.open = n; startActivity(new Intent(this, Text.class)); }

    /** An app that has both kinds inside: which one? The installer hears the answer and doesn't ask again. */
    private void install(Local n) {
        bg(() -> {
            boolean a = false, b = false; String now = "";
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(n.f)) {
                for (java.util.Enumeration<? extends java.util.zip.ZipEntry> e = z.entries(); e.hasMoreElements(); ) { String x = e.nextElement().getName(); if (!x.startsWith("lib/") || !x.endsWith(".so")) continue; a |= x.startsWith("lib/armeabi"); b |= x.startsWith("lib/arm64-v8a/"); }
                if (a && b) { android.content.pm.PackageInfo i = getPackageManager().getPackageArchiveInfo(n.path(), 0); if (i != null) now = String.valueOf(getPackageManager().getApplicationInfo(i.packageName, 0).nativeLibraryDir); }
            } catch (IOException | PackageManager.NameNotFoundException | RuntimeException ignored) { }      // a broken one is the installer's to refuse
            boolean both = a && b; String had = now; ui(() -> {
                Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri(n), n.mime()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); if (!both) { start(i); return; }
                String[] s = {tr(R.string.bit32), tr(R.string.bit64)}; if (had.endsWith("/arm")) s[0] += "\n" + tr(R.string.as_now); if (had.endsWith("/arm64")) s[1] += "\n" + tr(R.string.as_now);
                new AlertDialog.Builder(this).setTitle(tr(R.string.which_bit)).setItems(s, (x, w) -> start(i.putExtra("org.ponydroidos.extra.ABI", w == 0 ? "32" : "64"))).show();
            });
        });
    }
    /** Opens another app, or says that there is none for it. */
    private void start(Intent i) { try { startActivity(i); } catch (RuntimeException e) { toast(tr(R.string.no_app)); } }
    /** A list with just this one. */
    private static List<Node> one(Node n) { return new ArrayList<>(Collections.singletonList(n)); }
    /** The address to hand a file to another app. */
    private Uri uri(Node n) { return n instanceof Local ? Share.uri(this, ((Local) n).f) : n instanceof Doc ? ((Doc) n).uri : null; }
    /** Opens a file with another app, or lets the user choose which. */
    private void with(Node n, boolean choose) {
        Uri u = uri(n); if (u == null) { toast(tr(R.string.copy_first)); return; }
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, n.mime()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | (n.canWrite() ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : 0));
        try { startActivity(choose ? Intent.createChooser(i, n.name) : i); } catch (RuntimeException e) { toast(tr(R.string.no_app)); }
    }
    /** Shares files. Folders and what is inside zips can't be shared. */
    private void share(List<Node> l) {
        ArrayList<Uri> u = new ArrayList<>(); String m = null; ClipData c = null;
        for (Node n : l) { Uri x = n.dir ? null : uri(n); if (x == null) continue; u.add(x); m = m == null || m.equals(n.mime()) ? n.mime() : m.split("/")[0].equals(n.mime().split("/")[0]) ? m.split("/")[0] + "/*" : "*/*"; if (c == null) c = ClipData.newRawUri(null, x); else c.addItem(new ClipData.Item(x)); }
        if (u.isEmpty()) { toast(tr(R.string.no_folders)); return; }
        Intent i = new Intent(u.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE).setType(m).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(c);
        if (u.size() == 1) i.putExtra(Intent.EXTRA_STREAM, u.get(0)); else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, u);
        startActivity(Intent.createChooser(i, null));
    }

    // ---- menu

    /** The star menu: only what makes sense for the highlighted or marked files. */
    private void menu() {
        List<String> s = new ArrayList<>(); List<Runnable> a = new ArrayList<>(); Object o = selected(); Node n = node(); boolean w = at != null && found == null && at.canWrite();
        List<Node> l = !marked.isEmpty() ? new ArrayList<>(marked.values()) : n != null ? one(n) : new ArrayList<>(); boolean one = l.size() == 1, zip = at instanceof Zip, root = at instanceof org.ponydroidos.files.Root;
        if (mode == BROWSE && !l.isEmpty()) {
            if (one && !l.get(0).dir && !zip && !root) { s.add(tr(R.string.open_with)); a.add(() -> with(l.get(0), true)); if (!text(l.get(0))) { s.add(tr(R.string.as_text)); a.add(() -> asText(l.get(0))); } }
            if (!zip && !root) { s.add(tr(R.string.share)); a.add(() -> share(l)); }
            s.add(tr(R.string.copy)); a.add(() -> clip(l, false));
            if (!zip && writable(l)) {
                s.add(tr(R.string.move)); a.add(() -> clip(l, true));
                if (one) { s.add(tr(R.string.rename)); a.add(() -> rename(l.get(0))); }
                s.add(tr(R.string.delete)); a.add(() -> delete(l));
            }
            if (w && at instanceof Local) { s.add(tr(R.string.pack)); a.add(() -> pack(l)); }
            if (w && one && l.get(0) instanceof Local && Job.isArchive(l.get(0).name)) { s.add(tr(R.string.unpack)); a.add(() -> work(new Job(Job.UNPACK, l, at, null))); }
            if (one && l.get(0) instanceof Local && l.get(0).dir) star(s, a, l.get(0).path());
        }
        if (o instanceof Place && ((Place) o).favourite != null) star(s, a, ((Place) o).favourite);
        if (n != null) { s.add(tr(R.string.info)); a.add(() -> info(n)); }
        if (clip != null && mode == BROWSE) { s.add(tr(R.string.forget_clip, Say.items(clip.size()))); a.add(() -> { clip = null; keys(); }); }
        if (at != null) {
            if (n != null && (mode == BROWSE || many)) { s.add(tr(R.string.mark_all)); a.add(() -> { for (Object x : items) if (mode == BROWSE || !((Node) x).dir) marked.put(((Node) x).path(), (Node) x); rows.notifyDataSetChanged(); head(); keys(); }); }
            if (w) { s.add(tr(R.string.new_folder)); a.add(this::folder); if (mode == BROWSE && at instanceof Local) { s.add(tr(R.string.new_text)); a.add(this::note); } }
            s.add(tr(R.string.search)); a.add(this::ask); s.add(tr(R.string.sort)); a.add(this::sort);
        }
        s.add(tr(R.string.settings)); a.add(() -> startActivity(new Intent(this, Settings.class)));
        s.add(tr(R.string.keys)); a.add(() -> new AlertDialog.Builder(this).setTitle(tr(R.string.keys)).setMessage(tr(R.string.help)).setPositiveButton(android.R.string.ok, null).show());
        new AlertDialog.Builder(this).setTitle(l.isEmpty() || mode != BROWSE ? null : one ? l.get(0).name : tr(R.string.marked, Say.items(l.size()))).setItems(s.toArray(new String[0]), (x, i) -> a.get(i).run()).show();
    }
    /** Whether all of them can be changed. */
    private static boolean writable(List<Node> l) { for (Node n : l) if (!n.canWrite()) return false; return true; }
    /** The menu row for adding a folder to the first page or taking it off. */
    private void star(List<String> s, List<Runnable> a, String p) {
        Set<String> f = new TreeSet<>(sp.getStringSet("stars", Collections.emptySet())); boolean on = f.contains(p); s.add(tr(on ? R.string.unstar : R.string.star));
        a.add(() -> { if (on) f.remove(p); else f.add(p); sp.edit().putStringSet("stars", f).apply(); if (at == null) reload(); else toast(tr(on ? R.string.unstarred : R.string.starred)); });
    }
    /** A short message. */
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    interface Named { void run(String s); }
    /** Asks for a name. "select" is how much of it is selected, so typing leaves the ending alone. */
    private void name(int t, String now, int select, boolean check, Named then) {
        EditText e = new EditText(this); e.setSingleLine(); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); e.setText(now); e.setSelection(0, Math.max(0, Math.min(select, now.length())));
        android.widget.FrameLayout f = new android.widget.FrameLayout(this); f.setPadding(dp(18), dp(8), dp(18), 0); f.addView(e);
        AlertDialog x = new AlertDialog.Builder(this).setTitle(tr(t)).setView(f).setPositiveButton(android.R.string.ok, null).setNegativeButton(android.R.string.cancel, null).create();
        x.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE); x.show();
        e.setOnEditorActionListener((v, i, q) -> { if (q == null || q.getAction() == KeyEvent.ACTION_DOWN) x.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); return true; });
        x.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { String s = e.getText().toString().trim(); if (check ? !Node.goodName(s) || select > 0 && select < now.length() && s.equals(now.substring(select)) : s.isEmpty()) { if (check) e.setError(tr(R.string.bad_name)); return; } x.dismiss(); then.run(s); });
    }
    /** Something short that is done off the screen's thread. It gives the name to put the marker on. */
    private interface Small { String run() throws IOException; }
    /** Something quick that happens away from the screen, then the list is read again. */
    private void small(Small s) {
        bg(() -> { String n = null, bad = null; try { n = s.run(); } catch (IOException | RuntimeException e) { bad = Say.wrong(Job.why(e)); } String m = n, x = bad; ui(() -> { if (x != null) toast(x); else { marked.clear(); load(at, m, null); } }); });
    }
    /** Makes a folder. */
    private void folder() { Node t = at; name(R.string.new_folder, "", 0, true, s -> small(() -> { if (t.child(s) != null) throw new IOException("EEXIST"); return t.mkdir(s).name; })); }
    /** Makes an empty text file. */
    private void note() { Node t = at; String n = tr(R.string.note_name) + ".txt"; name(R.string.new_text, n, n.length() - 4, true, s -> small(() -> { t.create(s).close(); return s; })); }
    /** Renames; the ending stays unselected. */
    private void rename(Node n) { int i = n.dir ? -1 : n.name.lastIndexOf('.'); name(R.string.rename, n.name, i > 0 ? i : n.name.length(), true, s -> { if (!s.equals(n.name)) small(() -> n.rename(s).name); }); }
    /** Asks what to search for. */
    private void ask() { if (at != null) name(R.string.search, "", 0, false, s -> load(at, null, s)); }
    /** Lets the user pick the order. */
    private void sort() {
        String[] s = {tr(R.string.by_name), tr(R.string.by_name_down), tr(R.string.newest), tr(R.string.oldest), tr(R.string.biggest), tr(R.string.smallest)}; int by = sp.getInt("sort", 0); boolean down = sp.getBoolean("down", false);
        int now = by == 0 ? down ? 1 : 0 : by == 1 ? down ? 2 : 3 : down ? 4 : 5;
        new AlertDialog.Builder(this).setTitle(tr(R.string.sort)).setSingleChoiceItems(s, now, (x, i) -> { x.dismiss(); sp.edit().putInt("sort", i / 2).putBoolean("down", i == 1 || i == 2 || i == 4).apply(); if (found == null) reload(); else load(at, null, found); }).show();
    }
    /** Name, place, date and size; for folders it goes on counting while the window is open. */
    private void info(Node n) {
        StringBuilder s = new StringBuilder(Place.say(this, n)); if (n.time > 0) s.append("\n\n").append(DateUtils.formatDateTime(this, n.time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_YEAR | DateUtils.FORMAT_SHOW_TIME));
        if (!n.dir) { String m = MimeTypeMap.getSingleton().getExtensionFromMimeType(n.mime()); s.append("\n").append(n.size < 0 ? "?" : Formatter.formatFileSize(this, n.size)); if (m != null) s.append("  ·  ").append(n.mime()); }
        AlertDialog x = new AlertDialog.Builder(this).setTitle(n.name).setMessage(n.dir ? s + "\n" + tr(R.string.counting) : s).setPositiveButton(android.R.string.ok, null).show(); if (!n.dir) return;
        new Thread(() -> { long[] c = new long[2]; count(n, c, x); ui(() -> { if (x.isShowing()) x.setMessage(s + "\n" + Formatter.formatFileSize(this, c[0]) + "  ·  " + Say.items((int) c[1])); }); }).start();
    }
    /** Adds up a folder. Stops as soon as the window is closed. */
    private static void count(Node n, long[] c, AlertDialog x) { if (!x.isShowing()) return; try { for (Node y : n.list()) { c[1]++; if (y.dir) { if (!y.link) count(y, c, x); } else c[0] += Math.max(0, y.size); } } catch (IOException | RuntimeException ignored) { } }

    // ---- bigger work

    /** Picks files up; the hash key puts them down again. */
    private void clip(List<Node> l, boolean move) { clip = l; cut = move; marked.clear(); rows.notifyDataSetChanged(); head(); keys(); toast(tr(move ? R.string.go_move : R.string.go_copy)); }
    /** Puts down what was picked up, and asks first when names are taken. */
    private void paste() {
        Job j = new Job(cut ? Job.MOVE : Job.COPY, clip, at, null); int t = turn;
        bg(() -> {
            List<String> c; try { c = j.clashes(); } catch (IOException | RuntimeException e) { ui(() -> toast(Say.wrong(Job.why(e)))); return; }
            ui(() -> {
                if (t != turn || isFinishing()) return;
                if (c.isEmpty()) { clip = null; work(j); return; }
                String[] s = {tr(R.string.keep_both), tr(R.string.replace), tr(R.string.skip)};
                new AlertDialog.Builder(this).setTitle(c.size() == 1 ? tr(R.string.taken_one, c.get(0)) : tr(R.string.taken, Say.items(c.size()))).setItems(s, (x, i) -> { j.clash = new int[]{Job.KEEP, Job.REPLACE, Job.SKIP}[i]; clip = null; work(j); }).show();
            });
        });
    }
    /** Asks, then deletes. Says so clearly when a folder or root files are among them. */
    private void delete(List<Node> l) {
        boolean r = false; for (Node n : l) r |= n instanceof org.ponydroidos.files.Root;
        String m = tr(r ? R.string.delete_root : R.string.delete_sure); if (l.size() == 1 && l.get(0).dir) m = tr(R.string.delete_folder) + " " + m;
        new AlertDialog.Builder(this).setTitle(l.size() == 1 ? tr(R.string.delete_one, l.get(0).name) : tr(R.string.delete_many, Say.items(l.size()))).setMessage(m)
                .setPositiveButton(tr(R.string.delete), (x, w) -> { marked.clear(); work(new Job(Job.DELETE, l, null, null)); }).setNegativeButton(android.R.string.cancel, null).show();
    }
    /** Asks for a name, then packs. */
    private void pack(List<Node> l) { String n = l.size() == 1 ? l.get(0).name : at.name; int i = l.size() == 1 && !l.get(0).dir ? n.lastIndexOf('.') : -1; String s = (i > 0 ? n.substring(0, i) : n) + ".zip"; Node t = at; name(R.string.pack, s, s.length() - 4, true, x -> work(new Job(Job.PACK, l, t, x.toLowerCase(Locale.ROOT).endsWith(".zip") ? x : x + ".zip"))); }
    /** Starts the work, one at a time. */
    private void work(Job j) { if (!Work.start(this, j)) toast(tr(R.string.busy)); else onWork(j); }

    /** Keeps the window with the bar up to date, and shows the result. */
    @Override public void onWork(Job j) {
        if (j.over) {
            if (progress != null) { progress.dismiss(); progress = null; }
            marked.clear(); if (at != null) load(at, j.to != null && j.to.same(at) ? j.made : null, found); else reload();
            if (!j.failed.isEmpty()) new AlertDialog.Builder(this).setTitle(tr(R.string.not_everything_worked)).setMessage(Say.failed(j)).setPositiveButton(android.R.string.ok, null).show();
            else toast(tr(j.stop ? R.string.stopped : j.skipped > 0 ? R.string.done_skipped : R.string.done));
            return;
        }
        if (progress == null) {
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(20), dp(12), dp(20), 0); doing = new TextView(this); doing.setTextSize(15); doing.setTextColor(k.text); doing.setLines(2); doing.setEllipsize(TextUtils.TruncateAt.MIDDLE); l.addView(doing);
            meter = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); l.addView(meter, new LinearLayout.LayoutParams(-1, -2));
            progress = new AlertDialog.Builder(this).setTitle(Work.title(j)).setView(l).setCancelable(false).setNegativeButton(tr(R.string.stop), (x, w) -> j.stop = true).show();
        }
        int p = Work.percent(j); meter.setIndeterminate(p < 0); if (p >= 0) meter.setProgress(p);
        doing.setText(j.now + "\n" + (j.total > 0 ? tr(R.string.of, Formatter.formatShortFileSize(this, j.done), Formatter.formatShortFileSize(this, j.total)) : j.count > 0 ? tr(R.string.of, j.files, j.count) : ""));
    }

    // ---- answers to other apps

    /** The name of the app that wants a file. */
    private String asker() { String p = getCallingPackage(); if (p != null) try { PackageManager m = getPackageManager(); return m.getApplicationLabel(m.getApplicationInfo(p, 0)).toString(); } catch (PackageManager.NameNotFoundException ignored) { } return tr(R.string.an_app); }
    /** The Android version that app was made for: old ones expect another kind of address. */
    private int target() { String p = getCallingPackage(); if (p != null) try { return getPackageManager().getApplicationInfo(p, 0).targetSdkVersion; } catch (PackageManager.NameNotFoundException ignored) { } return 10000; }
    /** The address in the document system, which the asking app can keep. */
    private Uri doc(Node n) { return n instanceof Local ? Place.uri(this, (Local) n) : n instanceof Doc ? ((Doc) n).uri : null; }
    /** Hands the picked files to the asking app and closes. */
    private void answer(List<Uri> u, int flags) {
        if (at instanceof Local) sp.edit().putString("picked", at.path()).apply();
        Intent r = new Intent(); r.addFlags(flags); if (u.size() == 1) r.setData(u.get(0)); else { ClipData c = new ClipData(null, types == null ? new String[]{"*/*"} : types, new ClipData.Item(u.get(0))); for (int i = 1; i < u.size(); i++) c.addItem(new ClipData.Item(u.get(i))); r.setClipData(c); }
        setResult(RESULT_OK, r); finish();
    }
    private static final int RW = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION;
    /** Picks these files for the asking app. */
    private void give(List<Node> l) {
        List<Uri> u = new ArrayList<>(); for (Node n : l) { Uri x = doc(n); if (x != null) u.add(x); }
        if (u.isEmpty()) { toast(tr(R.string.err_denied)); return; }
        answer(u, Intent.ACTION_GET_CONTENT.equals(getIntent().getAction()) ? Intent.FLAG_GRANT_READ_URI_PERMISSION : RW);
    }
    /** Saving with the name the other app suggests. */
    private void save() { String t = getIntent().getStringExtra(Intent.EXTRA_TITLE); save(t == null ? "" : t); }
    /** Asks for the name, then makes the file; asks once more when it is there already. */
    private void save(String s) {
        int i = s.lastIndexOf('.'); Node t = at;
        name(R.string.save_as, s, i > 0 ? i : s.length(), true, n -> bg(() -> {
            try {
                Node old = t.child(n);
                if (old != null && old.dir) throw new IOException("EEXIST");
                if (old != null) ui(() -> new AlertDialog.Builder(this).setTitle(tr(R.string.taken_one, n)).setMessage(tr(R.string.replace_sure)).setPositiveButton(tr(R.string.replace), (x, w) -> { Uri u = doc(old); if (u != null) answer(Collections.singletonList(u), RW); }).setNegativeButton(android.R.string.cancel, null).show());
                else {
                    Uri p = doc(t); if (p == null) throw new IOException("EACCES");
                    Uri u = DocumentsContract.createDocument(getContentResolver(), p, getIntent().getType() == null || getIntent().getType().contains("*") ? Node.mime(n) : getIntent().getType(), n);
                    if (u == null) throw new IOException("EACCES"); ui(() -> answer(Collections.singletonList(u), RW));
                }
            } catch (IOException | RuntimeException e) { ui(() -> toast(Say.wrong(Job.why(e)))); }
        }));
    }
    /** The whole folder for the other app, for good. So it says plainly who gets what. */
    private void tree() {
        Uri u = doc(at); Node t = at; if (u == null) { toast(tr(R.string.err_denied)); return; }
        bg(() -> {
            boolean no; try { Doc x = Doc.open(this, u); no = target() >= 30 && (x.flags & Document.FLAG_DIR_BLOCKS_OPEN_DOCUMENT_TREE) != 0; } catch (IOException e) { no = true; }
            boolean bad = no; ui(() -> {
                if (bad) { new AlertDialog.Builder(this).setTitle(tr(R.string.not_this_folder)).setMessage(tr(R.string.not_this_folder_why)).setPositiveButton(android.R.string.ok, null).show(); return; }
                new AlertDialog.Builder(this).setTitle(tr(R.string.allow_tree, asker(), t.name.isEmpty() || Place.top(this, t) ? Place.say(this, t) : t.name)).setMessage(tr(R.string.allow_tree_what)).setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(tr(R.string.allow), (x, w) -> answer(Collections.singletonList(DocumentsContract.buildTreeDocumentUri(u.getAuthority(), DocumentsContract.getDocumentId(u))), RW | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)).show();
            });
        });
    }
    /** What another app picked for us. */
    @Override protected void onActivityResult(int q, int r, Intent i) {
        super.onActivityResult(q, r, i); if (q != APP || r != RESULT_OK || i == null) return;
        // As the old picker did: what the other app gave goes on to the one that asked
        setResult(RESULT_OK, new Intent(i).setFlags(i.getFlags() & (RW | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION))); finish();
    }
}
