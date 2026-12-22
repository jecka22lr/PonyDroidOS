// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Telephony;
import android.provider.Telephony.Mms;
import android.provider.Telephony.Sms;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.text.TextUtils;

import com.google.android.mms.MmsException;
import com.google.android.mms.pdu.*;

/** Messages coming in. */
public class In extends BroadcastReceiver {
    /** Something came in. Works on a thread of its own, as reading and storing take a moment. */
    @Override public void onReceive(Context c, Intent i) {
        PendingResult r = goAsync(); String a = i.getAction() == null ? "" : i.getAction();
        new Thread(() -> {
            try {
                if (a.equals(Telephony.Sms.Intents.SMS_DELIVER_ACTION)) sms(c, i); else if (a.equals(Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION)) push(c, i.getByteArrayExtra("data")); else { Store.stuck(c); Note.show(c, Note.ALL); }
            } catch (RuntimeException e) { android.util.Log.e("PonyMessages", "in", e); } finally { r.finish(); }
        }).start();
    }
    /** Puts the parts of an SMS together. */
    private static void sms(Context c, Intent i) {
        SmsMessage[] m = Telephony.Sms.Intents.getMessagesFromIntent(i); if (m == null || m.length == 0 || m[0] == null) return; StringBuilder b = new StringBuilder(); for (SmsMessage x : m) if (x != null && x.getDisplayMessageBody() != null) b.append(x.getDisplayMessageBody());
        SmsMessage s = m[0]; keep(c, s.getDisplayOriginatingAddress(), b.toString().replace('\f', '\n'), s.getTimestampMillis(), s.isReplace(), s.getProtocolIdentifier(), s.getServiceCenterAddress(), i.getIntExtra("subscription", SmsManager.getDefaultSmsSubscriptionId()));
    }
    /** Stores a message and shows it. From a blocked number it is stored without a sound. */
    static void keep(Context c, String from, String text, long sent, boolean replace, int protocol, String center, int sub) {
        if (TextUtils.isEmpty(from)) from = "Unknown sender"; boolean no = Store.blocked(c, from); long t, now = System.currentTimeMillis(); try { t = Store.thread(c, java.util.Collections.singletonList(from)); } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "no conversation for it", e); t = -1; }   // the storage finds one itself then: never lose a message
        ContentValues v = new ContentValues(); v.put("address", from); v.put("body", text); v.put("date", now); v.put("date_sent", sent); v.put("protocol", protocol); v.put("service_center", center); v.put("read", no || t >= 0 && Talk.shown == t ? 1 : 0); v.put("seen", no || t >= 0 && Talk.shown == t ? 1 : 0); if (t >= 0) v.put("thread_id", t); v.put("type", Sms.MESSAGE_TYPE_INBOX); v.put("sub_id", sub);
        // the operator's "replace the last one of this kind", for weather and the like
        if (replace) try (Cursor q = c.getContentResolver().query(Sms.Inbox.CONTENT_URI, new String[]{"_id"}, "address=? AND protocol=?", new String[]{from, String.valueOf(protocol)}, "date DESC")) { if (q != null && q.moveToFirst()) { c.getContentResolver().update(ContentUris.withAppendedId(Sms.CONTENT_URI, q.getLong(0)), v, null, null); if (!no) Note.show(c, t); return; } }
        android.net.Uri u = c.getContentResolver().insert(Sms.Inbox.CONTENT_URI, v); if (t < 0 && u != null) t = Out.thread(c, u); if (!no) Note.show(c, t);
    }
    /** An MMS is waiting at the provider: store that, and fetch it when that is allowed. */
    private static void push(Context c, byte[] d) {
        GenericPdu p = d == null ? null : new PduParser(d, Post.config().getBoolean(SmsManager.MMS_CONFIG_SUPPORT_MMS_CONTENT_DISPOSITION, true)).parse(); if (!(p instanceof NotificationInd)) return;     // reports are of no use to us
        NotificationInd n = (NotificationInd) p; byte[] where = n.getContentLocation(), tr = n.getTransactionId(); if (where == null) return;
        // some operators leave the end of the address to be added
        if (Post.config().getBoolean(SmsManager.MMS_CONFIG_APPEND_TRANSACTION_ID, false) && tr != null && where[where.length - 1] == '=') { byte[] w = java.util.Arrays.copyOf(where, where.length + tr.length); System.arraycopy(tr, 0, w, where.length, tr.length); n.setContentLocation(w); }
        String url = new String(n.getContentLocation()), from = n.getFrom() == null ? "" : n.getFrom().getString();
        // announced again because it wasn't fetched yet
        try (Cursor q = c.getContentResolver().query(Mms.CONTENT_URI, new String[]{"_id"}, "m_type=130 AND ct_l=?", new String[]{url}, null)) { if (q != null && q.moveToFirst()) return; }
        try {
            boolean no = Store.blocked(c, from); Uri u = PduPersister.getPduPersister(c).persist(n, Mms.Inbox.CONTENT_URI, true, false, null); ContentValues v = new ContentValues(); v.put("date", System.currentTimeMillis() / 1000); v.put("read", no ? 1 : 0); v.put("seen", no ? 1 : 0); v.put("st", Post.STATE_WAITING); c.getContentResolver().update(u, v, null, null);
            if (no) return; if (Post.auto(c)) Post.fetch(c, ContentUris.parseId(u)); else Note.show(c, Out.thread(c, u));
        } catch (MmsException e) { android.util.Log.w("PonyMessages", "push", e); }
    }
}
