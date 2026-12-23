package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * PonyDroidOS K7a: pick outer-screen looks from live previews, Mi Band style.
 * Each tile is the real 128x36 picture; the tile you're on also plays on the outer screen.
 * OK picks it, Back leaves everything as it was. The first tile is always Custom.
 */
public class Gallery extends Activity {
    static final String EXTRA = "cat";
    static final int CLOCK = 0, FONT = 1, CHARGE = 2, PLUG_IN = 3, PLUG_OUT = 4, TRANSITION = 5;
    static final String[] TITLES = {tr(R.string.clock_faces), tr(R.string.fonts), tr(R.string.charging_screen_title), tr(R.string.plug_in), tr(R.string.unplug), tr(R.string.screen_changes)};

    /** One thing to pick, with its preview. */
    static final class Item {
        final String label; final Supplier<Scenes.Scene> make; final Runnable pick; final boolean current;
        /** A thing with its name, preview, what picking does, and whether it is in use. */
        Item(String label, Supplier<Scenes.Scene> make, Runnable pick, boolean current) {
            this.label = label; this.make = make; this.pick = pick; this.current = current;
        }
    }

    private SharedPreferences mP;
    /** The theme's colours. */
    private org.ponydroidos.look.PonyLook mLook;
    private int mCat;
    private final List<Item> mItems = new ArrayList<>();
    private ListView mList;
    private final Handler mH = new Handler(Looper.getMainLooper());
    private boolean mPicked;
    private int mPreviewPos = -1;

    /** Screen pixels for a size that is the same on every screen. */
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /** Does something with the service, if it runs. */
    private static void with(java.util.function.Consumer<OuterService> f) {
        OuterService s = OuterService.instance;
        if (s != null) f.accept(s);
    }

    /** Shows everything of one kind, moving as it will on the outer screen. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        mP = Lib.prefs(this);
        Lib.loadFonts();
        mCat = getIntent().getIntExtra(EXTRA, CLOCK);
        setTitle(TITLES[Math.max(0, Math.min(TITLES.length - 1, mCat))]);
        build();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        mLook = new org.ponydroidos.look.PonyLook(this);   // K11h: the theme's colours, was always black and red
        root.setBackgroundColor(mLook.screen());
        TextView hint = new TextView(this);
        hint.setText(tr(R.string.gallery_hint));
        hint.setTextSize(12);
        hint.setTextColor(org.ponydroidos.look.Flip.mix(mLook.screenText(), mLook.screen(), .25f));
        hint.setPadding(dp(8), dp(6), dp(8), dp(4));
        root.addView(hint);
        mList = new ListView(this);
        mList.setDivider(null);
        mList.setItemsCanFocus(false);
        mList.setAdapter(new Tiles());
        mList.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> av, View v, int pos, long id) { preview(pos); }
            @Override public void onNothingSelected(AdapterView<?> av) { }
        });
        mList.setOnItemClickListener((av, v, pos, id) -> pick(pos));
        root.addView(mList, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        int cur = 0;
        for (int i = 0; i < mItems.size(); i++) if (mItems.get(i).current) { cur = i; break; }
        final int start = cur;
        mList.post(() -> { mList.requestFocus(); mList.setSelection(start); preview(start); });

        if (!mP.getBoolean("gal_note_seen", false)) {
            new AlertDialog.Builder(this)
                    .setTitle(tr(R.string.gallery_flip))
                    .setMessage(tr(R.string.gallery_flip_text))
                    .setPositiveButton(tr(R.string.gallery_got_it), (d, w) -> mP.edit().putBoolean("gal_note_seen", true).apply())
                    .show();
        }
    }

    /** Starts moving the previews. */
    @Override protected void onResume() { super.onResume(); mH.post(mTick); }
    /** Stops them, and puts the outer screen back when nothing was picked. */
    @Override protected void onPause() {
        mH.removeCallbacks(mTick);
        if (!mPicked) with(OuterService::endPreview);
        mPreviewPos = -1;
        super.onPause();
    }

    /** About 15 frames a second for the tiles on screen. */
    private final Runnable mTick = new Runnable() {
        @Override public void run() {
            if (mList != null) for (int i = 0; i < mList.getChildCount(); i++) mList.getChildAt(i).invalidate();
            mH.postDelayed(this, 66);
        }
    };

    /** Shows the highlighted one on the outer screen too. */
    private void preview(int pos) {
        if (pos < 0 || pos >= mItems.size() || pos == mPreviewPos) return;
        mPreviewPos = pos;
        final Scenes.Scene s = mItems.get(pos).make.get();
        if (s != null) with(o -> o.preview(s));
    }

    /** Uses this one. */
    private void pick(int pos) {
        if (pos < 0 || pos >= mItems.size()) return;
        mPicked = true;
        mItems.get(pos).pick.run();
    }

    /** Called by picks that are done: apply on the outer screen and leave. */
    private void done(Runnable apply) {
        with(OuterService::endPreview);
        if (apply != null) with(o -> apply.run());
        finish();
    }

    // ------------------------------------------------------------------ the categories

    /** The font the user picked. */
    private Typeface userFont() { return Lib.font(mP.getString("font", "Default")); }

    /** Collects everything of this kind. */
    private void build() {
        mItems.clear();
        switch (mCat) {
            case FONT: {
                String cur = mP.getString("font", "Default");
                boolean own = mP.getBoolean("face_own_font", true);
                mItems.add(new Item(tr(R.string.gallery_own_font), () -> new Scenes.Text("Put .ttf files in\\nthe Fonts folder", Typeface.DEFAULT, 11),
                        () -> {
                            mPicked = false;
                            new AlertDialog.Builder(this).setTitle(tr(R.string.gallery_own_font_title))
                                    .setMessage(tr(R.string.gallery_own_font_text))
                                    .setPositiveButton("OK", null).show();
                        }, false));
                // K7b: faces can keep the font they were designed with, or all use yours
                final int face = mP.getInt("clock_face", 0);
                mItems.add(new Item(tr(R.string.gallery_face_font), () -> PonyFaces.face(face == 0 ? 1 : face, userFont(), true),
                        () -> { mP.edit().putBoolean("face_own_font", true).apply(); done(() -> with(OuterService::applyScene)); },
                        own && face != 0));
                List<String> names = new ArrayList<>();
                for (String n : PonyFaces.BUNDLED) if (Lib.fontNames.contains(n)) names.add(n);
                for (String n : Lib.fontNames) if (!names.contains(n)) names.add(n);
                for (String n : names) {
                    final Typeface tf = Lib.font(n);
                    mItems.add(new Item(n.replaceAll("\\.(ttf|otf|TTF|OTF)$", ""),
                            () -> face == 0 ? new Scenes.Clock(tf) : PonyFaces.face(face, tf, false),
                            () -> {
                                mP.edit().putString("font", n).putBoolean("face_own_font", false).apply();
                                done(() -> with(OuterService::applyScene));
                            }, n.equals(cur) && (!own || face == 0)));
                }
                break;
            }
            case CHARGE: {
                int cur = mP.getInt("chg_live", 0);
                int[] order = {4, 0, 6, 1, 2, 3, 5};
                for (int m : order) {
                    final int mm = m;
                    String label = m == 4 ? tr(R.string.gallery_custom) : Lib.label(PonyFaces.LIVE[m]);
                    mItems.add(new Item(label, () -> PonyFaces.liveCharge(mP, mm, userFont()), () -> {
                        if (mm == 4) { askText("chg_live_custom", "Charging!", () -> pickCharge(4)); return; }
                        if (mm == 2) { askMinimal(() -> pickCharge(2)); return; }
                        pickCharge(mm);
                    }, m == cur));
                }
                break;
            }
            case PLUG_IN: case PLUG_OUT: {
                final boolean in = mCat == PLUG_IN;
                final String key = in ? "chg_in_mode" : "chg_out_mode", ck = in ? "chg_in_custom" : "chg_out_custom";
                int mode = mP.getInt(key, 0);
                String custom = mP.getString(ck, in ? "Charging!" : "Unplugged");
                boolean isAndroin = custom.trim().toLowerCase().startsWith("androin");
                mItems.add(new Item(tr(R.string.gallery_custom), () -> plugCustom(custom.startsWith("androin") ? (in ? "Charging!" : "Unplugged") : custom),
                        () -> askText(ck, in ? "Charging!" : "Unplugged", () -> pickPlug(key, 1)), mode == 1 && !isAndroin));
                mItems.add(new Item(in ? tr(R.string.gallery_water_in) : tr(R.string.gallery_water_out), () -> new PonyWater.Water(in ? 1 : 2, 1500,
                        mP.getInt("chg_dir", 0) == 0, mP.getBoolean("chg_outline", true), userFont()),
                        () -> pickPlug(key, 0), mode == 0));
                mItems.add(new Item(in ? tr(R.string.gallery_waves_in) : tr(R.string.gallery_waves_out), () -> new PonyScenes.Fluid(in ? 1 : 2, 1500,
                        mP.getInt("chg_dir", 0) == 0, mP.getBoolean("chg_outline", true), mP.getBoolean("chg_fade", false), userFont()),
                        () -> pickPlug(key, 3), mode == 3));
                mItems.add(new Item("androin", () -> plugCustom("androin"),
                        () -> { mP.edit().putString(ck, "androin").apply(); pickPlug(key, 1); }, mode == 1 && isAndroin && !custom.trim().endsWith("fast")));
                mItems.add(new Item("androin fast", () -> plugCustom("androin fast"),
                        () -> { mP.edit().putString(ck, "androin fast").apply(); pickPlug(key, 1); }, mode == 1 && custom.trim().endsWith("fast")));
                mItems.add(new Item(tr(R.string.gallery_nothing), () -> new Scenes.Text("(nothing)", Typeface.DEFAULT, 12),
                        () -> pickPlug(key, 2), mode == 2));
                break;
            }
            case TRANSITION: {
                int cur = mP.getInt("tr_mode", 1);
                for (int i = 0; i < PonyScenes.TRANSITIONS.length; i++) {
                    final int m = i;
                    mItems.add(new Item(Lib.label(PonyScenes.TRANSITIONS[i]), () -> new TransitionDemo(m, userFont()),
                            () -> { mP.edit().putInt("tr_mode", m).apply(); done(() -> with(OuterService::applyTransition)); },
                            i == cur));
                }
                break;
            }
            default: {   // CLOCK
                int cur = mP.getInt("clock_face", 0);
                mItems.add(new Item(tr(R.string.gallery_classic), () -> new Scenes.Clock(userFont()), () -> {
                    mP.edit().putInt("clock_face", 0).apply();
                    with(o -> o.gotoScene(0));
                    with(OuterService::endPreview);
                    startActivity(new Intent(this, Gallery.class).putExtra(EXTRA, FONT));
                    finish();
                }, cur == 0));
                for (int f = 1; f < PonyFaces.FACES.length; f++) {
                    final int ff = f;
                    final boolean ownF = mP.getBoolean("face_own_font", true);
                    mItems.add(new Item(Lib.label(PonyFaces.FACES[f]), () -> PonyFaces.face(ff, userFont(), ownF), () -> {
                        mP.edit().putInt("clock_face", ff).apply();
                        done(() -> with(o -> o.gotoScene(0)));
                    }, f == cur));
                }
            }
        }
    }

    /** A preview of the user's own text or picture. */
    private Scenes.Scene plugCustom(String v) {
        return PonyScenes.custom(v, userFont(), mP.getInt("size", 14), 2500);
    }

    /** Uses a screen for charging. */
    private void pickCharge(int m) {
        mP.edit().putInt("chg_live", m).putBoolean("chg_screen", true).apply();
        done(() -> with(OuterService::applyCharging));
    }

    /** Uses a scene for plugging in or out. */
    private void pickPlug(String key, int m) {
        mP.edit().putInt(key, m).apply();
        done(null);
    }

    /** Asks for a text. */
    private void askText(String key, String def, Runnable then) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setText(mP.getString(key, def));
        e.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this).setTitle(tr(R.string.gallery_text_or_file))
                .setView(e)
                .setPositiveButton(tr(R.string.gallery_use), (d, w) -> { mP.edit().putString(key, e.getText().toString()).apply(); then.run(); })
                .setNegativeButton(getString(android.R.string.cancel), (d, w) -> mPicked = false)
                .setOnCancelListener(d -> mPicked = false)
                .show();
    }

    /** Asks which numbers to show while charging. */
    private void askMinimal(Runnable then) {
        int mask = mP.getInt("chg_min_items", PonyFaces.I_PCT | PonyFaces.I_CLOCK);
        boolean[] on = new boolean[PonyFaces.CHG_ITEMS.length];
        for (int i = 0; i < on.length; i++) on[i] = (mask & (1 << i)) != 0;
        new AlertDialog.Builder(this).setTitle(tr(R.string.gallery_minimal))
                .setMultiChoiceItems(Lib.labels(PonyFaces.CHG_ITEMS), on, (d, i, c) -> on[i] = c)
                .setPositiveButton(tr(R.string.gallery_use), (d, w) -> {
                    int m = 0;
                    for (int i = 0; i < on.length; i++) if (on[i]) m |= 1 << i;
                    mP.edit().putInt("chg_min_items", m == 0 ? PonyFaces.I_PCT : m).apply();
                    then.run();
                })
                .setNegativeButton(getString(android.R.string.cancel), (d, w) -> mPicked = false)
                .setOnCancelListener(d -> mPicked = false)
                .show();
    }

    /** Back leaves without picking. */
    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { mPicked = false; finish(); return true; }
        return super.onKeyDown(keyCode, e);
    }

    // ------------------------------------------------------------------ tiles

    /** Alternates two screens with a transition, so the tile shows what the change looks like. */
    static final class TransitionDemo extends Scenes.Scene {
        final int mode;
        final Scenes.Scene a, b;
        final Bitmap ba = Bitmap.createBitmap(Scenes.W, Scenes.H, Bitmap.Config.ARGB_8888);
        final Bitmap bb = Bitmap.createBitmap(Scenes.W, Scenes.H, Bitmap.Config.ARGB_8888);
        final Canvas ca = new Canvas(ba), cb = new Canvas(bb);
        final int[] ta = new int[Scenes.W * Scenes.H], tb = new int[Scenes.W * Scenes.H];
        /** Shows how one screen makes place for another. */
        TransitionDemo(int mode, Typeface tf) { this.mode = mode; a = new Scenes.Clock(tf); b = new Scenes.Text("Hello!", tf, 18); }
        @Override void draw(Canvas c, Paint p, long ms) {
            long cyc = ms % 3000;
            boolean toB = (ms / 3000) % 2 == 0;
            ca.drawColor(Color.BLACK); a.render(ca, p, ms);
            cb.drawColor(Color.BLACK); b.render(cb, p, ms);
            Bitmap from = toB ? ba : bb, to = toB ? bb : ba;
            if (cyc < 2000 || mode == 0) { c.drawBitmap(cyc < 2000 ? from : to, 0, 0, null); return; }
            float k = Math.min(1f, (cyc - 2000) / 400f);
            if (k >= 1f) { c.drawBitmap(to, 0, 0, null); return; }
            PonyScenes.transition(mode, from, to, k, c, ta, tb);
        }
    }

    /** One tile: the scene drawn into a 128x36 picture, scaled up with crisp pixels, label underneath. */
    final class Tile extends View {
        Scenes.Scene scene; int pos = -1;
        final Bitmap frame = Bitmap.createBitmap(Scenes.W, Scenes.H, Bitmap.Config.ARGB_8888);
        final Canvas fc = new Canvas(frame);
        final Paint sp = new Paint(), up = new Paint(), lp = new Paint();
        final Rect src = new Rect(0, 0, Scenes.W, Scenes.H), dst = new Rect();
        /** One preview. */
        Tile() {
            super(Gallery.this);
            up.setFilterBitmap(false);
            lp.setAntiAlias(true);
            lp.setTextSize(dp(13));
        }
        /** Which thing it shows. */
        void bind(int p) {
            if (p != pos) { pos = p; scene = mItems.get(p).make.get(); }
        }
        /** As wide as the list, in the shape of the outer screen. */
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            int pw = width - dp(16);
            setMeasuredDimension(width, pw * Scenes.H / Scenes.W + dp(34));
        }
        /** Draws the preview and its name. */
        @Override protected void onDraw(Canvas c) {
            boolean sel = mList.getSelectedItemPosition() == pos && mList.hasFocus();
            c.drawColor(sel ? org.ponydroidos.look.Flip.mix(mLook.screen(), mLook.accent, .25f) : mLook.screen());
            int pw = getWidth() - dp(16), ph = pw * Scenes.H / Scenes.W;
            if (scene != null) {
                if (scene.finished) scene = mItems.get(pos).make.get();   // events loop
                fc.drawColor(Color.BLACK);
                Scenes.st = Scenes.general;
                try { scene.render(fc, sp, SystemClock.uptimeMillis()); } catch (RuntimeException ignored) { }
            }
            dst.set(dp(8), dp(4), dp(8) + pw, dp(4) + ph);
            c.drawBitmap(frame, src, dst, up);
            if (sel) {
                lp.setStyle(Paint.Style.STROKE);
                lp.setStrokeWidth(dp(2));
                lp.setColor(mLook.accent);
                c.drawRect(dst.left - dp(2), dst.top - dp(2), dst.right + dp(2), dst.bottom + dp(2), lp);
                lp.setStyle(Paint.Style.FILL);
            }
            Item it = mItems.get(pos);
            lp.setColor(sel ? mLook.screenText() : org.ponydroidos.look.Flip.mix(mLook.screenText(), mLook.screen(), .2f));
            lp.setTypeface(it.current ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            c.drawText((it.current ? tr(R.string.gallery_in_use, it.label) : it.label), dp(10), dp(4) + ph + dp(20), lp);
        }
    }

    /** Turns the things into rows. */
    final class Tiles extends BaseAdapter {
        @Override public int getCount() { return mItems.size(); }
        @Override public Object getItem(int p) { return mItems.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int p, View v, ViewGroup parent) {
            Tile t = v instanceof Tile ? (Tile) v : new Tile();
            t.bind(p);
            return t;
        }
    }
}
