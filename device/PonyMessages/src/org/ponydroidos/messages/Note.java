// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.text.TextUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One notification per conversation with something unread. */
final class Note {
    /** Only functions, nothing to make. */
    private Note() { }
    private static final String CHANNEL = "messages", FAILED = "failed";
    /** The two kinds of notifications: new messages, and messages that weren't sent. */
    static void channels(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class); NotificationChannel a = new NotificationChannel(CHANNEL, tr(R.string.channel_new), NotificationManager.IMPORTANCE_HIGH); a.enableLights(true); a.enableVibration(true); m.createNotificationChannel(a);
        m.createNotificationChannel(new NotificationChannel(FAILED, tr(R.string.channel_failed), NotificationManager.IMPORTANCE_DEFAULT));
    }
    private static final Pattern WORD = Pattern.compile("(?i)code|codi|c[oó]d|pin\\b|passwor|otp|tan\\b|verif|認証|確認|コード|暗証"), CODE = Pattern.compile("(?<![\\d.,/+-])(?:[A-Z]{1,3}-)?(\\d{4,8}|\\d{3}[ -]\\d{3})(?![\\d.,:/-]*\\d)");
    /** The number in "Your code is 123456", or null. */
    static String code(String s) { if (s == null || !WORD.matcher(s).find()) return null; Matcher m = CODE.matcher(s); return m.find() ? m.group(1).replaceAll("[ -]", "") : null; }
    /** A message in one line. */
    static String line(Store.Msg m) { if (m.waiting) return tr(R.string.picture_waiting); String s = m.text == null ? "" : m.text; if (!m.bits.isEmpty()) s = "[" + Talk.kind(m.bits.get(0).type) + "] " + s; return s.trim().isEmpty() && m.subject != null ? m.subject : s; }

    static final long QUIET = -1, ALL = -2;
    /** Brings the notifications in line with what is unread. loud = the conversation something new came into. QUIET only touches those
     *  that are up, or one swiped away would come back because another was read. ALL is for after a restart. */
    static synchronized void show(Context c, long loud) {
        channels(c); NotificationManager nm = c.getSystemService(NotificationManager.class); Set<Integer> keep = new HashSet<>(); Set<Long> fresh = new HashSet<>(); Set<Integer> up = new HashSet<>(); for (android.service.notification.StatusBarNotification n : nm.getActiveNotifications()) if (n.getTag() == null) up.add(n.getId());
        for (Uri u : new Uri[]{android.provider.Telephony.Sms.CONTENT_URI, android.provider.Telephony.Mms.CONTENT_URI}) try (android.database.Cursor q = c.getContentResolver().query(u, new String[]{"thread_id"}, "read=0 AND " + (u.toString().contains("mms") ? "msg_box=1 AND m_type IN (130,132)" : "type=1"), null, "date DESC LIMIT 200")) { while (q != null && q.moveToNext()) fresh.add(q.getLong(0)); }
        for (long t : fresh) {
            keep.add((int) t); if (Store.muted(c, t) || t == Talk.shown) continue; if (loud >= 0 ? t != loud : loud == QUIET && !up.contains((int) t)) continue;
            List<Store.Msg> l = Store.messages(c, t, 12); List<String> who = Store.numbers(c, t); if (l.isEmpty()) continue; boolean many = who.size() > 1;
            Notification.MessagingStyle s = new Notification.MessagingStyle(new Person.Builder().setName(tr(R.string.me)).build()).setGroupConversation(many); if (many) { java.util.ArrayList<String> n = new java.util.ArrayList<>(); for (String x : who) n.add(Store.who(c, x).shown()); s.setConversationTitle(TextUtils.join(", ", n)); }
            Store.Msg last = null; for (Store.Msg m : l) if (!m.mine && m.unread) { last = m; Store.Who w = Store.who(c, m.from); s.addMessage(line(m), m.date, new Person.Builder().setName(w.shown()).setKey(w.number).build()); } if (last == null) continue;
            Uri u = Uri.parse("thread:" + t); PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, Talk.class).setData(u).putExtra("thread", t).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_note).setStyle(s).setContentIntent(open).setAutoCancel(true).setWhen(last.date).setShowWhen(true).setCategory(Notification.CATEGORY_MESSAGE).setOnlyAlertOnce(t != loud).setLocalOnly(false).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_note).setContentTitle(tr(R.string.app_name)).setContentText(tr(R.string.new_message)).build());
            String code = code(last.text); if (code != null) b.addAction(new Notification.Action.Builder((Icon) null, tr(R.string.copy_code, code), PendingIntent.getBroadcast(c, 0, new Intent("copy", u, c, Out.class).putExtra("thread", t).putExtra("code", code), PendingIntent.FLAG_UPDATE_CURRENT)).build());
            b.addAction(new Notification.Action.Builder((Icon) null, tr(R.string.mark_read), PendingIntent.getBroadcast(c, 0, new Intent("read", u, c, Out.class).putExtra("thread", t), PendingIntent.FLAG_UPDATE_CURRENT)).build()); nm.notify((int) t, b.build());
        }
        for (android.service.notification.StatusBarNotification n : nm.getActiveNotifications()) if (n.getTag() == null && !keep.contains(n.getId())) nm.cancel(n.getId());
    }
    /** Says that a message wasn't sent, unless its conversation is on the screen. */
    static void failed(Context c, long t) {
        if (t == Talk.shown) return; channels(c); PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, Talk.class).setData(Uri.parse("thread:" + t)).putExtra("thread", t).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT);
        c.getSystemService(NotificationManager.class).notify("failed", (int) t, new Notification.Builder(c, FAILED).setSmallIcon(R.drawable.ic_note).setContentTitle(tr(R.string.not_sent)).setContentText(tr(R.string.not_sent_text)).setContentIntent(open).setAutoCancel(true).build());
    }
}
