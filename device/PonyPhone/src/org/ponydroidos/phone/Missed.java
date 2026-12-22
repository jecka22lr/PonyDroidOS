// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.phone;

import static org.ponydroidos.t.Tr.tr;
import static org.ponydroidos.t.Tr.trn;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.CallLog;
import android.telephony.TelephonyManager;
import android.text.format.DateUtils;

import java.util.List;

/** Notifications: calls that were missed, and voicemail waiting at the operator. Telecom and the phone service say when. */
public class Missed extends BroadcastReceiver {
    private static final int MISSED = 1, VOICEMAIL = 2;
    /** Takes the notification away. */
    static void clear(Context c) { c.getSystemService(NotificationManager.class).cancel(MISSED); }
    /** Android tells about a missed call or a voicemail. */
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction() == null ? "" : i.getAction(); if (TelephonyManager.ACTION_SHOW_VOICEMAIL_NOTIFICATION.equals(a)) { voicemail(c, i); return; } int n = i.getIntExtra("android.telecom.extra.NOTIFICATION_COUNT", -1); PendingResult r = goAsync();
        new Thread(() -> { try { if (a.equals("seen")) Calls.seen(c); else if (n == 0) clear(c); else show(c); } catch (RuntimeException e) { android.util.Log.e("PonyPhone", "missed", e); } finally { r.finish(); } }).start();
    }
    /** What both notifications have in common. */
    private static Notification.Builder start(Context c, String id, int name, int importance) { c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(id, tr(name), importance)); return new Notification.Builder(c, id); }
    /** Shows the missed calls with keys for calling back and writing. */
    private static void show(Context c) {
        Calls.forgetNames();   // nobody watches the contacts while no screen is open
        List<Calls.Call> l = Calls.read(c, "type=" + CallLog.Calls.MISSED_TYPE + " AND new=1", null, 30); if (l.isEmpty()) { clear(c); return; } Calls.Call last = l.get(0); Calls.Who w = Calls.who(c, last.number); String head = l.size() == 1 ? tr(R.string.missed_call) : trn(R.plurals.missed_calls, l.size(), l.size());
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, Main.class).setAction("missed").putExtra("missed", l.size() > 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT), gone = PendingIntent.getBroadcast(c, 0, new Intent("seen", null, c, Missed.class), PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = start(c, "missed", R.string.missed_calls, NotificationManager.IMPORTANCE_DEFAULT).setSmallIcon(R.drawable.ic_missed).setContentTitle(head).setContentText(w.shown()).setWhen(last.date).setShowWhen(true).setContentIntent(open).setDeleteIntent(gone).setAutoCancel(true).setOnlyAlertOnce(false).setCategory(Notification.CATEGORY_CALL).setVisibility(Notification.VISIBILITY_PRIVATE);
        b.setPublicVersion(new Notification.Builder(c, "missed").setSmallIcon(R.drawable.ic_missed).setContentTitle(head).setWhen(last.date).setShowWhen(true).build());
        if (l.size() > 1) { Notification.InboxStyle s = new Notification.InboxStyle(); int n = 0; for (Calls.Call x : l) if (n++ < 6) s.addLine(DateUtils.formatDateTime(c, x.date, DateUtils.FORMAT_SHOW_TIME) + "  " + Calls.who(c, x.number).shown()); b.setStyle(s); }
        else if (!last.number.isEmpty()) { Uri u = Uri.fromParts("tel", last.number, null); b.addAction(new Notification.Action.Builder(null, tr(R.string.call_back), PendingIntent.getActivity(c, 1, new Intent(c, Back.class).setData(u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT)).build()).addAction(new Notification.Action.Builder(null, tr(R.string.message), PendingIntent.getActivity(c, 2, new Intent(c, Back.class).setData(Uri.fromParts("smsto", last.number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT)).build()); }
        c.getSystemService(NotificationManager.class).notify(MISSED, b.build());
    }
    /** Shows that there is voicemail. */
    private static void voicemail(Context c, Intent i) {
        int n = i.getIntExtra(TelephonyManager.EXTRA_NOTIFICATION_COUNT, 1); NotificationManager m = c.getSystemService(NotificationManager.class); if (n == 0) { m.cancel(VOICEMAIL); return; }
        PendingIntent call = i.getParcelableExtra(TelephonyManager.EXTRA_CALL_VOICEMAIL_INTENT), set = i.getParcelableExtra(TelephonyManager.EXTRA_LAUNCH_VOICEMAIL_SETTINGS_INTENT); String number = i.getStringExtra(TelephonyManager.EXTRA_VOICEMAIL_NUMBER);
        m.notify(VOICEMAIL, start(c, "voicemail", R.string.voicemail, NotificationManager.IMPORTANCE_DEFAULT).setSmallIcon(R.drawable.ic_voicemail).setContentTitle(n > 1 ? trn(R.plurals.voicemails, n, n) : tr(R.string.new_voicemail)).setContentText(call == null ? tr(R.string.no_voicemail) : number == null ? "" : Calls.nice(number)).setContentIntent(call != null ? call : set).setOnlyAlertOnce(true).build());
    }
}
