// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telecom.VideoProfile;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.ponydroidos.look.KeyBar;
import org.ponydroidos.look.PonyList;
import org.ponydroidos.look.PonyLook;

import java.util.ArrayList;
import java.util.List;

/** The screen of a call: who it is, how long it lasts, and what can be done. Digits are tones, left and right the volume, the green key answers. */
public class CallScreen extends Activity {
    private static final int[] ROUTES = {CallAudioState.ROUTE_EARPIECE, CallAudioState.ROUTE_WIRED_HEADSET, CallAudioState.ROUTE_BLUETOOTH, CallAudioState.ROUTE_SPEAKER};
    private static final int[] ROUTE_NAMES = {R.string.r_ear, R.string.r_head, R.string.r_bt, R.string.r_speaker};

    private PonyLook k; private float d; private TextView state, name, number, time; private ImageView face; private PonyList list; private KeyBar bar; private AudioManager audio;
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable look = this::show, over = this::finish, clock = this::clock;
    private Call shown; private Calls.Who who; private String tones = "", mode = ""; private char tone; private int down; private AlertDialog ask;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); setShowWhenLocked(true); setTurnScreenOn(true); k = new PonyLook(this); d = getResources().getDisplayMetrics().density; audio = getSystemService(AudioManager.class); setVolumeControlStream(AudioManager.STREAM_VOICE_CALL);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setFitsSystemWindows(true); getWindow().setBackgroundDrawable(k.wash(this)); getWindow().setStatusBarColor(k.bg);
        state = text(l, 19, k.barText, 34); state.setBackground(k.titleBar()); state.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout w = new LinearLayout(this); w.setGravity(Gravity.CENTER_VERTICAL); w.setPadding(dp(11), dp(12), dp(4), dp(12)); face = new ImageView(this); w.addView(face, new LinearLayout.LayoutParams(dp(72), dp(72)));
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); name = text(t, 24, k.text, 0); name.setSingleLine(false); name.setMaxLines(2); number = text(t, 16, k.dim, 0); w.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(w);
        time = new org.ponydroidos.look.PonyDigits(this); time.setTextSize(36); time.setTextColor(k.barText); time.setGravity(Gravity.CENTER); time.setBackground(k.display()); time.setPadding(0, dp(7), 0, dp(7)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(dp(10), 0, dp(10), dp(8)); l.addView(time, p);
        list = new PonyList(this, k, false); l.addView(list, new LinearLayout.LayoutParams(-1, 0, 1)); bar = new KeyBar(this); l.addView(bar, new LinearLayout.LayoutParams(-1, -2)); setContentView(l); list.requestFocus();
    }
    private int dp(float x) { return Math.round(x * d); }
    private TextView text(LinearLayout l, float size, int colour, int high) {
        TextView t = new TextView(this); t.setTextSize(size); t.setTextColor(colour); t.setTypeface(Typeface.DEFAULT_BOLD); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setPadding(dp(11), 0, dp(11), 0); l.addView(t, new LinearLayout.LayoutParams(-1, high == 0 ? -2 : dp(high))); return t;
    }
    @Override protected void onStart() { super.onStart(); CallService.screen = look; show(); }
    @Override protected void onStop() { if (CallService.screen == look) CallService.screen = null; h.removeCallbacks(clock); quiet(); super.onStop(); }
    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); if (ask != null) ask.dismiss(); super.onDestroy(); }

    // ---- what is shown

    private void show() {
        CallService s = CallService.on; Call ring = s == null ? null : s.ringing(), c = ring != null ? ring : s == null ? null : s.current(); if (c == null) { ended(); return; }
        h.removeCallbacks(over); if (c != shown) { shown = c; tones = ""; who = null; person(c); }
        if (who != null) name(c);
        List<PonyList.Row> l = new ArrayList<>(); String m; Call held = s.in(Call.STATE_HOLDING); int st = c.getState();
        if (ring != null) {
            m = "ring"; l.add(row(s.in(Call.STATE_ACTIVE) == null ? R.string.answer : R.string.answer_hold, null, "phone", this::answer)); l.add(row(R.string.silence, null, "manner", this::silence)); l.add(row(R.string.decline, null, "hang", () -> c.reject(false, null)));
            if (c.getCannedTextResponses() != null && !c.getCannedTextResponses().isEmpty()) l.add(row(R.string.decline_text, null, "mail", () -> reply(c)));
        } else if (st == Call.STATE_SELECT_PHONE_ACCOUNT) { m = "sim"; accounts(c, l); }
        else {
            m = "call"; CallAudioState a = s.getCallAudioState(); boolean up = st == Call.STATE_ACTIVE || st == Call.STATE_HOLDING;
            if (CallService.waiting != null) { m = "wait"; l.add(row(R.string.send_tones, CallService.waiting, "phone", () -> { CallService.waiting = null; c.postDialContinue(true); show(); })); }
            if (a != null) { l.add(row(R.string.sound, route(a), "music", () -> next(s))); l.add(row(R.string.mute, onOff(a.isMuted()), "mic", () -> s.setMuted(!s.getCallAudioState().isMuted()))); }
            l.add(row(R.string.volume, "◀ " + audio.getStreamVolume(AudioManager.STREAM_VOICE_CALL) + " ▶", "sound", () -> volume(audio.getStreamVolume(AudioManager.STREAM_VOICE_CALL) < audio.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL) ? 1 : 0)));
            if (up && held != null && s.in(Call.STATE_ACTIVE) != null) {
                l.add(row(R.string.swap, null, "arrow", held::unhold)); if (!c.getConferenceableCalls().isEmpty()) l.add(row(R.string.join, null, "person", () -> c.conference(c.getConferenceableCalls().get(0)))); else if (c.getDetails().can(Call.Details.CAPABILITY_MERGE_CONFERENCE)) l.add(row(R.string.join, null, "person", c::mergeConference));
            } else if (up) {
                if (c.getDetails().can(Call.Details.CAPABILITY_HOLD)) l.add(row(R.string.hold, onOff(st == Call.STATE_HOLDING), "hold", () -> { if (c.getState() == Call.STATE_HOLDING) c.unhold(); else c.hold(); }));
                l.add(row(R.string.add_call, null, "book", () -> startActivity(new Intent(this, Main.class))));
            }
            l.add(row(R.string.end_call, null, "hang", c::disconnect));
        }
        boolean other = !m.equals(mode); mode = m; list.set(l); if (other) list.setSelection(0);
        bar.set("OK", tr(R.string.choose), "CLR", tr(ring != null ? R.string.silence : R.string.standby));
        if (ring != null) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        clock();
    }
    private PonyList.Row row(int name, String value, String art, Runnable go) { return new PonyList.Row(tr(name), value, () -> k.picture("l_" + art + ".webp"), go); }
    private String onOff(boolean on) { return tr(on ? R.string.on : R.string.off); }

    /** The title: what the call is doing, or how long it lasts. */
    private void clock() {
        h.removeCallbacks(clock); if (shown == null || CallService.on == null) return; int st = shown.getState(); long since = shown.getDetails().getConnectTimeMillis(); boolean up = st == Call.STATE_ACTIVE && since > 0;
        time.setVisibility(up ? View.VISIBLE : View.GONE); if (up) time.setText(DateUtils.formatElapsedTime(Math.max(0, System.currentTimeMillis() - since) / 1000));
        state.setText(tr(st == Call.STATE_RINGING || st == Call.STATE_SIMULATED_RINGING ? R.string.incoming : st == Call.STATE_HOLDING ? R.string.on_hold : st == Call.STATE_DISCONNECTING ? R.string.ended : st == Call.STATE_SELECT_PHONE_ACCOUNT ? R.string.which_sim : st == Call.STATE_ACTIVE ? R.string.in_call : R.string.calling));
        if (up) h.postDelayed(clock, 1000 - (System.currentTimeMillis() - since) % 1000);
    }
    /** The last call is over: says why for a moment. */
    private void ended() {
        h.removeCallbacks(clock); quiet(); if (ask != null) ask.dismiss(); Call.Details e = CallService.ended; shown = null; list.set(new ArrayList<>()); mode = ""; String why = null;
        if (e != null && e.getDisconnectCause() != null) { DisconnectCause c = e.getDisconnectCause(); if (c.getCode() == DisconnectCause.ERROR || c.getCode() == DisconnectCause.BUSY || c.getCode() == DisconnectCause.RESTRICTED) why = TextUtils.isEmpty(c.getDescription()) ? TextUtils.isEmpty(c.getLabel()) ? null : c.getLabel().toString() : c.getDescription().toString(); }
        state.setText(tr(R.string.ended)); if (why != null) number.setText(why); number.setSingleLine(why == null); h.removeCallbacks(over); if (e == null) finish(); else h.postDelayed(over, why == null ? 1200 : 4000);
    }

    /** Who it is: the contacts are asked away from the screen. */
    private void person(Call c) {
        Call.Details i = c.getDetails(); String n = CallService.number(i); name.setText(Calls.nice(n)); number.setText(""); number.setSingleLine(); face.setImageBitmap(k.picture("l_person.webp"));
        new Thread(() -> {
            Calls.Who w; Bitmap p = null;
            try { w = Calls.who(getApplicationContext(), n); if (w.pic != null) try (java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(w.pic))) { p = BitmapFactory.decodeStream(in); } catch (java.io.IOException e) { android.util.Log.w("PonyPhone", "face", e); } }
            catch (RuntimeException e) { android.util.Log.w("PonyPhone", "who", e); return; }
            final Calls.Who found = w; final Bitmap pic = p; h.post(() -> { if (c != shown || isDestroyed()) return; who = found; if (pic != null) face.setImageBitmap(pic); name(c); });
        }).start();
    }
    private void name(Call c) {
        Call.Details i = c.getDetails(); boolean many = i.hasProperty(Call.Details.PROPERTY_CONFERENCE); String net = i.getCallerDisplayName();
        name.setText(many ? tr(R.string.conference) : who.name == null && !TextUtils.isEmpty(net) ? net : who.shown()); number.setText(!tones.isEmpty() ? tones : many || name.getText().toString().equals(Calls.nice(who.number)) ? "" : Calls.nice(who.number));
    }

    // ---- what can be done

    private void answer() { Call c = CallService.on == null ? null : CallService.on.ringing(); if (c != null) c.answer(VideoProfile.STATE_AUDIO_ONLY); }
    private void silence() { getSystemService(TelecomManager.class).silenceRinger(); }
    private void reply(Call c) {
        List<String> t = c.getCannedTextResponses(); ask = new AlertDialog.Builder(this).setTitle(tr(R.string.decline_text)).setItems(t.toArray(new String[0]), (x, i) -> { if (c.getState() == Call.STATE_RINGING) c.reject(true, t.get(i)); }).show();
    }
    private void accounts(Call c, List<PonyList.Row> l) {
        TelecomManager t = getSystemService(TelecomManager.class);
        for (PhoneAccountHandle a : t.getCallCapablePhoneAccounts()) { CharSequence n = t.getPhoneAccount(a) == null ? a.getId() : t.getPhoneAccount(a).getLabel(); l.add(new PonyList.Row(n, null, () -> k.picture("l_phone.webp"), () -> c.phoneAccountSelected(a, false))); }
        l.add(row(R.string.end_call, null, "hang", c::disconnect));
    }
    private String route(CallAudioState a) { for (int i = 0; i < ROUTES.length; i++) if (a.getRoute() == ROUTES[i]) return tr(ROUTE_NAMES[i]); return ""; }
    /** The next way to hear the call that is there. */
    private void next(CallService s) {
        CallAudioState a = s.getCallAudioState(); int at = 0; while (at < ROUTES.length && ROUTES[at] != a.getRoute()) at++;
        for (int i = 1; i <= ROUTES.length; i++) { int r = ROUTES[(at + i) % ROUTES.length]; if ((a.getSupportedRouteMask() & r) != 0) { s.setAudioRoute(r); return; } }
    }
    /** 0: from the loudest back to the quietest, for OK. */
    private void volume(int by) { if (by == 0) audio.setStreamVolume(AudioManager.STREAM_VOICE_CALL, audio.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL), 0); else audio.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, by < 0 ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_RAISE, 0); show(); }
    private void quiet() { if (tone != 0 && shown != null) shown.stopDtmfTone(); tone = 0; }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean press = e.getAction() == KeyEvent.ACTION_DOWN, first = press && e.getRepeatCount() == 0, active = shown != null && shown.getState() == Call.STATE_ACTIVE;
        char t = c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9 ? (char) ('0' + c - KeyEvent.KEYCODE_0) : c == KeyEvent.KEYCODE_STAR ? '*' : c == KeyEvent.KEYCODE_POUND ? '#' : 0;
        if (t != 0) { if (first && active) { quiet(); tone = t; shown.playDtmfTone(t); tones += t; number.setText(tones); } else if (!press && t == tone) quiet(); return true; }
        if (c == KeyEvent.KEYCODE_CALL || c == KeyEvent.KEYCODE_BACK) {
            if (first) down = c; if (press || down != c) return true; down = 0; CallService s = CallService.on; boolean ring = s != null && s.ringing() != null;
            if (c == KeyEvent.KEYCODE_BACK) { if (ring) silence(); else moveTaskToBack(true); }
            else if (ring) answer(); else if (s != null && s.in(Call.STATE_HOLDING) != null) s.in(Call.STATE_HOLDING).unhold();
            return true;
        }
        if ((c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT) && mode.equals("call")) { if (press) volume(c == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1); return true; }
        return super.dispatchKeyEvent(e);
    }
}
