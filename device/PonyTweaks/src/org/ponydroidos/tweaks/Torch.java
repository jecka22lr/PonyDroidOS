package org.ponydroidos.tweaks;

import static org.ponydroidos.t.Tr.*;


import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** K10c: the torch. This phone has no flash LED, so the inner screen goes white at full brightness.
 *  Opened by the Torch key action, the power-hold torch or the Torch tile; any key (or the same action again) turns it off. */
public class Torch extends Activity {
    private static final long AUTO_OFF_MS = 15 * 60 * 1000;   // a forgotten torch in a pocket
    private final Handler mHandler = new Handler();
    private boolean mSawDown;
    private long mResumedAt;   // K10e: the lock screen's stray pause

    /** The torch is a white screen at full brightness, also over the lock screen. */
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        getWindow().setAttributes(lp);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        TextView hint = new TextView(this);
        hint.setText(tr(R.string.press_any_key_to_turn_the_light));
        hint.setTextColor(0xFFBDBDBD);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setGravity(Gravity.CENTER);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        hint.setPadding(pad, pad, pad, pad);
        root.addView(hint, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);
        getWindow().getInsetsController().hide(WindowInsets.Type.statusBars());
        mHandler.postDelayed(this::finish, AUTO_OFF_MS);
    }

    /** the same key action again = off */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); finish(); }

    /** Remember that this press began here. */
    @Override public boolean onKeyDown(int k, KeyEvent e) { mSawDown = true; return true; }

    /** Any key ends it. */
    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if (mSawDown) finish();   // not the key up of the press that opened it
        return true;
    }

    /** Remember when it came on. */
    @Override protected void onResume() { super.onResume(); mResumedAt = android.os.SystemClock.uptimeMillis(); }

    /** K10e: leaving the torch turns it off, but the lock screen pauses it once right after it starts: ignore that */
    @Override protected void onPause() {
        super.onPause();
        if (android.os.SystemClock.uptimeMillis() - mResumedAt > 1000) finish();
    }

    /** Gone from the screen: the torch is over. */
    @Override protected void onStop() { super.onStop(); if (!isChangingConfigurations()) finish(); }

    /** Stops what was still planned. */
    @Override protected void onDestroy() { mHandler.removeCallbacksAndMessages(null); super.onDestroy(); }
}
