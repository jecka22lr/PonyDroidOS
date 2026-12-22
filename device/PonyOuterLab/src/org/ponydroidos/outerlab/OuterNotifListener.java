package org.ponydroidos.outerlab;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Feeds real notifications into the lab (grant with cmd notification allow_listener). */
public class OuterNotifListener extends NotificationListenerService {
    /** Gets each new notification. */
    interface Sink { void onPosted(Drawable icon, String app, String title, String body); }
    static volatile Sink sink;
    static volatile boolean connected;
    static volatile OuterNotifListener instance;
    static volatile long seenBefore;   // PonyDroidOS K6j: posted before this = already seen (stealth ended)

    /** Android connected us to the notifications. */
    @Override public void onListenerConnected() { connected = true; instance = this; }
    /** Android disconnected us. */
    @Override public void onListenerDisconnected() { connected = false; instance = null; }

    /** Active notifications worth showing on the outer screen, newest first. */
    static java.util.List<Scenes.NotifItem> snapshot() {
        java.util.List<Scenes.NotifItem> out = new java.util.ArrayList<>();
        OuterNotifListener l = instance;
        if (l == null) return out;
        StatusBarNotification[] all;
        try { all = l.getActiveNotifications(); } catch (RuntimeException e) { return out; }
        if (all == null) return out;
        java.util.Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
        for (StatusBarNotification sbn : all) {
            if (!l.wanted(sbn) || sbn.getPostTime() < seenBefore) continue;   // K6j
            Scenes.NotifItem it = l.item(sbn);
            if (it != null) out.add(it);
        }
        return out;
    }

    /** PonyDroidOS K7d: {unread notifications other than missed calls, missed calls}. */
    static int[] counts() {
        int[] k = {0, 0};
        OuterNotifListener l = instance;
        if (l == null) return k;
        StatusBarNotification[] all;
        try { all = l.getActiveNotifications(); } catch (RuntimeException e) { return k; }
        if (all == null) return k;
        for (StatusBarNotification sbn : all) {
            if (!l.wanted(sbn) || sbn.getPostTime() < seenBefore) continue;
            if ("missed_call".equals(sbn.getNotification().category)) k[1]++;
            else k[0]++;
        }
        return k;
    }

    /** Dismisses a notification. */
    static void dismiss(String key) {
        OuterNotifListener l = instance;
        if (l != null) try { l.cancelNotification(key); } catch (RuntimeException ignored) { }
    }

    /** Leaves out what isn't news: running things, our own, and headings of groups. */
    boolean wanted(StatusBarNotification sbn) {
        return !sbn.isOngoing() && !getPackageName().equals(sbn.getPackageName())
                && (sbn.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0;
    }

    /** Takes what we show out of a notification. */
    Scenes.NotifItem item(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        Bundle x = n.extras;
        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (text == null) text = x.getCharSequence(Notification.EXTRA_TEXT);
        String app = sbn.getPackageName();
        Drawable icon = null;
        try {
            PackageManager pm = getPackageManager();
            app = pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)).toString();
            Icon small = n.getSmallIcon();
            if (small != null) icon = small.loadDrawable(createPackageContext(sbn.getPackageName(), 0));
            if (icon != null) { icon = icon.mutate(); icon.setTint(android.graphics.Color.WHITE); }
        } catch (Exception ignored) { }
        return new Scenes.NotifItem(icon, app, title == null ? "" : title.toString(),
                text == null ? "" : text.toString().replace('\n', ' '), sbn.getKey());
    }

    /** A new notification: pass it on. */
    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        Sink s = sink;
        if (s == null || !wanted(sbn)) return;
        Scenes.NotifItem it = item(sbn);
        s.onPosted(it.icon, it.app, it.title, it.body);
    }
}
