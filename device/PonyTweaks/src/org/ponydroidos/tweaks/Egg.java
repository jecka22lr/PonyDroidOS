package org.ponydroidos.tweaks;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** jedi eurokrem brate. Left/right flips pages, up/down scrolls the bible, OK asks God again, Back leaves. */
public class Egg extends Activity {
    private static final int[] IMG = {R.drawable.egg_vinjak, R.drawable.egg_eurokrem, R.drawable.egg_bensedin};
    private static final String[] CAP = {"jedi vinjak brate", "jedi eurokrem brate", "jedi bensedin brate",
            "THE COCKBREAKER bible", "GOD SAYS"};
    // TempleOS-ish palette for the oracle
    private static final int[] TOS = {0xFF0000AA, 0xFF00AA00, 0xFF00AAAA, 0xFFAA0000, 0xFFAA00AA,
            0xFFAA5500, 0xFF5555FF, 0xFF55FF55, 0xFFFF5555, 0xFFFF55FF};
    private final java.util.Random mRnd = new java.util.Random();
    private String[] mWords;
    private int mPage;
    private LinearLayout mRoot;
    private ScrollView mScroll;

    /** You found it. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        mRoot = new LinearLayout(this);
        mRoot.setOrientation(LinearLayout.VERTICAL);
        mRoot.setBackgroundColor(Color.BLACK);
        setContentView(mRoot);
        show();
    }

    /** Shows a page. */
    private void show() {
        mRoot.removeAllViews();
        mRoot.setBackgroundColor(Color.BLACK);
        mScroll = null;
        TextView title = new TextView(this);
        title.setText(CAP[mPage]);
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(16, 16, 16, 8);
        mRoot.addView(title);
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        if (mPage < IMG.length) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(IMG[mPage]);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mRoot.addView(iv, fill);
        } else if (mPage == CAP.length - 1) {
            mRoot.setBackgroundColor(Color.WHITE);
            title.setTextColor(0xFF0000AA);
            TextView god = new TextView(this);
            god.setGravity(Gravity.CENTER);
            god.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            god.setTextSize(22);
            god.setPadding(16, 16, 16, 16);
            god.setText(oracle());
            mRoot.addView(god, fill);
        } else {
            mScroll = new ScrollView(this);
            mScroll.setFocusable(true);
            TextView tv = new TextView(this);
            tv.setText(readBible());
            tv.setTextColor(0xFFE0E0E0);
            tv.setTypeface(Typeface.MONOSPACE);
            tv.setTextSize(13);
            tv.setPadding(16, 8, 16, 16);
            mScroll.addView(tv);
            mRoot.addView(mScroll, fill);
        }
        TextView hint = new TextView(this);
        hint.setText("◀ " + (mPage + 1) + " / " + CAP.length + " ▶");
        hint.setTextColor(0xFF888888);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(8, 4, 8, 12);
        mRoot.addView(hint);
    }

    /** Five random words from the bible, each in a random TempleOS colour. */
    private CharSequence oracle() {
        if (mWords == null) {
            java.util.ArrayList<String> w = new java.util.ArrayList<>();
            for (String t : readBible().split("\\s+")) {
                String c = t.replaceAll("^[^A-Za-z0-9$%]+|[^A-Za-z0-9$%']+$", "");
                if (c.length() >= 2) w.add(c);
            }
            mWords = w.toArray(new String[0]);
        }
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("God says...\n\n");
        sb.setSpan(new android.text.style.ForegroundColorSpan(0xFF0000AA), 0, sb.length(), 0);
        for (int i = 0; i < 5 && mWords.length > 0; i++) {
            int start = sb.length();
            sb.append(mWords[mRnd.nextInt(mWords.length)]).append(i < 4 ? "\n" : "");
            sb.setSpan(new android.text.style.ForegroundColorSpan(TOS[mRnd.nextInt(TOS.length)]), start, sb.length(), 0);
        }
        return sb;
    }

    /** Reads the text. */
    private String readBible() {
        try (InputStream in = getResources().openRawResource(R.raw.egg_cockbreaker)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "the bible is lost";
        }
    }

    /** The keys: scroll, and on to the next page. */
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (mPage == CAP.length - 1 && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) { show(); return true; }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) { mPage = (mPage + 1) % CAP.length; show(); return true; }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) { mPage = (mPage + CAP.length - 1) % CAP.length; show(); return true; }
        if (mScroll != null && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) { mScroll.smoothScrollBy(0, mScroll.getHeight() / 3); return true; }
        if (mScroll != null && keyCode == KeyEvent.KEYCODE_DPAD_UP) { mScroll.smoothScrollBy(0, -mScroll.getHeight() / 3); return true; }
        return super.onKeyDown(keyCode, event);
    }
}
