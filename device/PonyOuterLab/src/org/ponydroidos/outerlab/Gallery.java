package org.ponydroidos.outerlab;

import static org.ponydroidos.t.Tr.*;

import android.app.Activity;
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
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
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
    static final int CLOCK = 0, CHARGE = 1;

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
    private int mPreviewPos = -1, mMarked = -1;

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
        mCat = getIntent().getIntExtra(EXTRA, CLOCK);
        setTitle(tr(mCat == CHARGE ? R.string.charging_screen_title : R.string.clock_faces));
        build();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        mLook = new org.ponydroidos.look.PonyLook(this);   // K11h: the theme's colours, was always black and red
        root.setBackgroundColor(mLook.screen());
        TextView hint = new TextView(this);
        hint.setText(tr(R.string.gallery_hint));
        hint.setTextSize(12);
        hint.setTextColor(org.ponydroidos.look.PonyLook.mix(mLook.screenText(), mLook.screen(), .25f));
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
        mPreviewPos = pos; mMarked = -1;
        final Scenes.Scene s = mItems.get(pos).make.get();
        if (s != null) with(o -> o.preview(s));
    }

    /** Uses this one. */
    private void pick(int pos) {
        if (pos < 0 || pos >= mItems.size()) return;
        if (pos != mMarked) { mMarked = pos; return; }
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

    /** Collects everything of this kind. */
    private void build() {
        mItems.clear();
        switch (mCat) {
            case CHARGE: {
                int cur = mP.getInt("chg_live", 0);
                int[] order = {0, 6, 1, 2, 3, 5};
                for (int m : order) {
                    final int mm = m;
                    String label = Lib.label(PonyFaces.LIVE[m]);
                    mItems.add(new Item(label, () -> PonyFaces.liveCharge(mP, mm, Typeface.DEFAULT), () -> {
                        pickCharge(mm);
                    }, m == cur));
                }
                break;
            }
            default: {   // CLOCK
                int cur = mP.getInt("clock", 0);
                for (int f = 0; f < PonyFaces.FACES.length; f++) {
                    final int ff = f;
                    mItems.add(new Item(Lib.label(PonyFaces.FACES[f]), () -> PonyFaces.face(mP, ff), () -> {
                        mP.edit().putInt("clock", ff).apply();
                        done(() -> with(o -> o.gotoScene(0)));
                    }, f == cur));
                }
            }
        }
    }

    /** Uses a screen for charging. */
    private void pickCharge(int m) {
        mP.edit().putInt("chg_live", m).putBoolean("chg_screen", true).apply();
        done(() -> with(OuterService::applyCharging));
    }

    /** Back leaves without picking. */
    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { mPicked = false; finish(); return true; }
        return super.onKeyDown(keyCode, e);
    }

    // ------------------------------------------------------------------ tiles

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
            lp.setStyle(Paint.Style.FILL); lp.setColor(sel ? org.ponydroidos.look.PonyLook.mix(mLook.screen(), mLook.accent, .25f) : mLook.screen()); c.drawRect(0, 0, getWidth(), getHeight(), lp);
            int pw = getWidth() - dp(16), ph = pw * Scenes.H / Scenes.W;
            if (scene != null) {
                if (scene.finished) scene = mItems.get(pos).make.get();   // events loop
                fc.drawColor(Color.BLACK);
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
            lp.setColor(sel ? mLook.screenText() : org.ponydroidos.look.PonyLook.mix(mLook.screenText(), mLook.screen(), .2f));
            lp.setTypeface(it.current ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            c.drawText(pos == mMarked ? "✓ " + it.label : it.current ? tr(R.string.gallery_in_use, it.label) : it.label, dp(10), dp(4) + ph + dp(20), lp);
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
