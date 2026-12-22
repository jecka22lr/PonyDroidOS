// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Telephony.Mms;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;

import com.google.android.mms.MmsException;
import com.google.android.mms.pdu.GenericPdu;
import com.google.android.mms.pdu.PduHeaders;
import com.google.android.mms.pdu.PduParser;
import com.google.android.mms.pdu.SendConf;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** How sending and fetching went, and the buttons of the notifications. */
public class Out extends BroadcastReceiver {
    /** The conversation a message is in. */
    static long thread(Context c, Uri u) { try (Cursor q = c.getContentResolver().query(u, new String[]{"thread_id"}, null, null, null)) { return q != null && q.moveToFirst() ? q.getLong(0) : -1; } }
    /** What became of a message we sent or fetched. */
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction() == null ? "" : i.getAction(); int code = getResultCode(); Uri u = i.getData(); PendingResult r = goAsync();
        new Thread(() -> {
            String n = i.getStringExtra("file"); File f = n == null ? null : Parts.file(c, n);
            try {
                switch (a) {
                    case Post.SENT: { boolean ok = code == Activity.RESULT_OK; if (ok && i.getIntExtra("n", 1) == 0) break; Post.box(c, u, ok, ok ? 0 : code); if (!ok) Note.failed(c, thread(c, u)); break; }
                    case Post.DELIVERED: { byte[] d = i.getByteArrayExtra("pdu"); SmsMessage m = d == null ? null : SmsMessage.createFromPdu(d, i.getStringExtra("format")); if (m != null) { ContentValues v = new ContentValues(); v.put("status", m.getStatus()); v.put("date_sent", System.currentTimeMillis()); c.getContentResolver().update(u, v, null, null); } break; }
                    case Post.MMS_SENT: {
                        byte[] d = i.getByteArrayExtra(SmsManager.EXTRA_MMS_DATA); GenericPdu p = d == null ? null : new PduParser(d, true).parse(); boolean ok = code == Activity.RESULT_OK && (!(p instanceof SendConf) || ((SendConf) p).getResponseStatus() == PduHeaders.RESPONSE_STATUS_OK);
                        if (ok) { ContentValues v = new ContentValues(); v.put("msg_box", Mms.MESSAGE_BOX_SENT); if (p instanceof SendConf && ((SendConf) p).getMessageId() != null) v.put("m_id", com.google.android.mms.pdu.PduPersister.toIsoString(((SendConf) p).getMessageId())); c.getContentResolver().update(u, v, null, null); } else { android.util.Log.w("PonyMessages", "picture message not sent: " + code + " " + i.getIntExtra(SmsManager.EXTRA_MMS_HTTP_STATUS, 0)); Post.failed(c, u); Note.failed(c, thread(c, u)); }
                        break;
                    }
                    case Post.FETCHED: {
                        long t = thread(c, u); try { if (code != Activity.RESULT_OK) throw new IOException("code " + code); long x = Post.fetched(c, u, Files.readAllBytes(f.toPath())); if (x >= 0) t = x; }
                        catch (IOException | MmsException e) { android.util.Log.w("PonyMessages", "fetched", e); int h = i.getIntExtra(SmsManager.EXTRA_MMS_HTTP_STATUS, 0); Post.state(c, u, h == 404 || h == 410 ? Post.STATE_EXPIRED : Post.STATE_FAILED); }
                        Note.show(c, t); break;
                    }
                    case "read": Store.read(c, i.getLongExtra("thread", -1)); Note.show(c, -1); break;
                    case "copy": c.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText(null, i.getStringExtra("code"))); Store.read(c, i.getLongExtra("thread", -1)); Note.show(c, -1); break;
                }
            } catch (RuntimeException e) { android.util.Log.e("PonyMessages", "out", e); } finally { if (f != null) f.delete(); r.finish(); }
        }).start();
    }
}
