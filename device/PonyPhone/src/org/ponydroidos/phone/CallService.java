// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;
import android.telecom.TelecomManager;

/** What Telecom tells about calls. It binds to this for every call but emergency ones: those, and a failure of ours, get the call screen of AOSP's Dialer. */
public class CallService extends InCallService {
    private static final int ONGOING = 3;
    /** While there are calls. */
    static CallService on;
    /** The screen, while it shows. */
    static Runnable screen;
    /** The call that ended last, and digits a number still wants to send. */
    static Call.Details ended; static String waiting;

    private final Call.Callback watch = new Call.Callback() {
        @Override public void onStateChanged(Call c, int state) { changed(); }
        @Override public void onDetailsChanged(Call c, Call.Details d) { changed(); }
        @Override public void onConferenceableCallsChanged(Call c, java.util.List<Call> l) { changed(); }
        @Override public void onPostDialWait(Call c, String rest) { waiting = rest; changed(); }
    };

    @Override public void onCallAdded(Call c) { on = this; ended = null; waiting = null; c.registerCallback(watch); if (c.getParent() == null) startActivity(open()); changed(); }
    @Override public void onCallRemoved(Call c) { c.unregisterCallback(watch); ended = c.getDetails(); waiting = null; changed(); }
    @Override public void onCallAudioStateChanged(CallAudioState s) { changed(); }
    @Override public void onBringToForeground(boolean keypad) { startActivity(open()); }
    @Override public boolean onUnbind(Intent i) { on = null; changed(); getSystemService(NotificationManager.class).cancel(ONGOING); return super.onUnbind(i); }

    private Intent open() { return new Intent(this, CallScreen.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION); }
    private void changed() { if (screen != null) screen.run(); note(); }

    /** The call in one of these states, conferences instead of their members. */
    Call in(int... states) { for (int s : states) for (Call c : getCalls()) if (c.getState() == s && c.getParent() == null) return c; return null; }
    Call ringing() { return in(Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING); }
    /** The call one talks in, or is about to. */
    Call current() { return in(Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT, Call.STATE_PULLING_CALL, Call.STATE_HOLDING, Call.STATE_DISCONNECTING); }

    /** The way back to the screen. */
    private void note() {
        NotificationManager m = getSystemService(NotificationManager.class); Call c = on == null ? null : current(); if (c == null) { m.cancel(ONGOING); return; }
        m.createNotificationChannel(new NotificationChannel("call", tr(R.string.in_call), NotificationManager.IMPORTANCE_LOW));
        long since = c.getDetails().getConnectTimeMillis(); Notification.Builder b = new Notification.Builder(this, "call").setSmallIcon(R.drawable.ic_phone).setContentTitle(tr(R.string.in_call)).setOngoing(true).setCategory(Notification.CATEGORY_CALL).setContentIntent(PendingIntent.getActivity(this, 2, open(), PendingIntent.FLAG_UPDATE_CURRENT));
        if (since > 0) b.setWhen(since).setShowWhen(true).setUsesChronometer(true); m.notify(ONGOING, b.build());
    }
    /** The number of a call, empty when it is hidden. */
    static String number(Call.Details d) { return d.getHandle() == null || d.getHandlePresentation() != TelecomManager.PRESENTATION_ALLOWED ? "" : d.getHandle().getSchemeSpecificPart(); }
}
