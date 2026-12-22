// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.messages;

import static org.ponydroidos.t.Tr.tr;

import android.app.PendingIntent;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Telephony.Mms;
import android.provider.Telephony.Sms;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.text.TextUtils;

import com.google.android.mms.MmsException;
import com.google.android.mms.pdu.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Sending and fetching. The phone's own service does the talking, the result comes back to Out. */
final class Post {
    /** Only functions, nothing to make. */
    private Post() { }
    static final String SENT = "sent", DELIVERED = "delivered", MMS_SENT = "mms_sent", FETCHED = "fetched", NOTHING = "nothing";
    private static int code = (int) (System.currentTimeMillis() & 0xFFFFFF);
    /** A new number, so Android doesn't take two answers for the same one. */
    private static synchronized int next() { return ++code; }
    /** Where Android reports what became of a message. */
    private static PendingIntent back(Context c, String what, Uri of, String extra, int n) { Intent i = new Intent(what, of, c, Out.class).putExtra("file", extra).putExtra("n", n); return PendingIntent.getBroadcast(c, next(), i, PendingIntent.FLAG_UPDATE_CURRENT); }
    /** What the provider allows, for example how big an MMS may be. */
    static Bundle config() { try { Bundle b = SmsManager.getDefault().getCarrierConfigValues(); return b == null ? new Bundle() : b; } catch (RuntimeException e) { return new Bundle(); } }
    /** Several people: one group they all see, or each on their own. */
    static boolean group(Context c) { return Store.prefs(c).getBoolean("group", config().getBoolean(SmsManager.MMS_CONFIG_GROUP_MMS_ENABLED, true)); }

    /** Stores an SMS for each number and sends it. */
    static void text(Context c, long thread, List<String> to, String text) {
        for (String n : to) {
            ContentValues v = new ContentValues(); v.put("address", n); v.put("body", text); v.put("date", System.currentTimeMillis()); v.put("read", 1); v.put("seen", 1); v.put("type", Sms.MESSAGE_TYPE_OUTBOX); v.put("sub_id", SmsManager.getDefaultSmsSubscriptionId());
            v.put("thread_id", to.size() == 1 ? thread : Store.thread(c, java.util.Collections.singletonList(n))); boolean rep = Store.prefs(c).getBoolean("reports", false); if (rep) v.put("status", Sms.STATUS_PENDING);
            Uri u = c.getContentResolver().insert(Sms.CONTENT_URI, v); if (u != null) out(c, u, n, text, rep);
        }
    }
    /** Hands an SMS to Android, in parts when it is long. */
    private static void out(Context c, Uri u, String to, String text, boolean report) {
        try {
            SmsManager m = SmsManager.getDefault(); ArrayList<String> p = m.divideMessage(text); ArrayList<PendingIntent> s = new ArrayList<>(), d = report ? new ArrayList<>() : null;
            for (int i = 0; i < p.size(); i++) { boolean last = i == p.size() - 1; s.add(back(c, SENT, u, null, last ? 1 : 0)); if (d != null) d.add(last ? back(c, DELIVERED, u, null, 1) : null); }
            m.sendMultipartTextMessage(to, null, p, s, d);
        } catch (RuntimeException e) { android.util.Log.w("PonyMessages", "send", e); box(c, u, false, SmsManager.RESULT_ERROR_GENERIC_FAILURE); }
    }
    /** true = sent, false = failed. A failed part is not undone by a later one that went well. */
    static void box(Context c, Uri u, boolean ok, int error) { ContentValues v = new ContentValues(); v.put("type", ok ? Sms.MESSAGE_TYPE_SENT : Sms.MESSAGE_TYPE_FAILED); v.put("error_code", error); c.getContentResolver().update(u, v, ok ? "type IN (4,6)" : null, null); }

    /** Only if it still counts as failed: OK pressed twice must not send it twice. */
    static void again(Context c, Store.Msg m, List<String> to) {
        if (!m.mms) { ContentValues v = new ContentValues(); v.put("type", Sms.MESSAGE_TYPE_OUTBOX); v.put("date", System.currentTimeMillis()); if (c.getContentResolver().update(m.uri(), v, "type=5", null) == 0) return; out(c, m.uri(), m.from == null || m.from.isEmpty() ? to.get(0) : m.from, m.text, m.status == Sms.STATUS_PENDING); return; }
        try { GenericPdu p = PduPersister.getPduPersister(c).load(m.uri()); if (!(p instanceof SendReq)) return; ContentValues v = new ContentValues(); v.put("msg_box", Mms.MESSAGE_BOX_OUTBOX); v.put("date", System.currentTimeMillis() / 1000); if (c.getContentResolver().update(m.uri(), v, "msg_box=5", null) == 0) return; out(c, m.uri(), p, null, true); }
        catch (MmsException | IOException | RuntimeException e) { android.util.Log.w("PonyMessages", "again", e); failed(c, m.uri()); }
    }

    // ---- picture messages

    /** A file that goes with a message. */
    static final class Add { Uri uri; String type, name; long size; byte[] data; }
    /** Looks up what kind of file it is, its name and size. */
    static Add look(Context c, Uri u) {
        Add a = new Add(); a.uri = u; a.type = c.getContentResolver().getType(u); a.size = -1; if (a.type == null) a.type = "application/octet-stream";
        try (android.database.Cursor q = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) { if (q != null && q.moveToFirst()) { a.name = q.getString(0); if (!q.isNull(1)) a.size = q.getLong(1); } } catch (RuntimeException ignored) { }
        if (TextUtils.isEmpty(a.name)) a.name = u.getLastPathSegment() == null ? "file" : u.getLastPathSegment(); return a;
    }
    /** The file doesn't fit in a message. */
    static class TooBig extends IOException { TooBig() { super("too big"); } }
    /** How big a message may be; 300 kB when the provider doesn't say. */
    static int max() { return config().getInt(SmsManager.MMS_CONFIG_MAX_MESSAGE_SIZE, 300 * 1024); }
    /** Fits a file into a message. Pictures are made smaller until they do. */
    static void fit(Context c, Add a, int room) throws IOException {
        Bundle b = config(); int mw = Math.max(640, b.getInt(SmsManager.MMS_CONFIG_MAX_IMAGE_WIDTH, 1024)), mh = Math.max(640, b.getInt(SmsManager.MMS_CONFIG_MAX_IMAGE_HEIGHT, 1024));
        boolean plain = a.type.equals("image/gif") || a.type.equals("image/jpeg");
        try (InputStream i = c.getContentResolver().openInputStream(a.uri)) {
            if (i == null) throw new IOException("no file"); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] x = new byte[16384]; int n; while ((n = i.read(x)) > 0 && o.size() <= room) o.write(x, 0, n);
            if (o.size() <= room && (!a.type.startsWith("image/") || plain)) { a.data = o.toByteArray(); return; }
        }
        if (!a.type.startsWith("image/")) throw new TooBig();
        for (int s = Math.max(mw, mh); s >= 160; s = s * 2 / 3) {
            int side = s; Bitmap m;
            try { m = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), a.uri), (d, info, src) -> { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int w = info.getSize().getWidth(), h = info.getSize().getHeight(), l = Math.max(w, h); if (l > side) d.setTargetSize(Math.max(1, w * side / l), Math.max(1, h * side / l)); }); } catch (OutOfMemoryError e) { continue; }
            if (m.hasAlpha()) { Bitmap w = Bitmap.createBitmap(m.getWidth(), m.getHeight(), Bitmap.Config.ARGB_8888); w.eraseColor(0xFFFFFFFF); new android.graphics.Canvas(w).drawBitmap(m, 0, 0, null); m = w; }
            for (int q = 88; q >= 48; q -= 13) { ByteArrayOutputStream o = new ByteArrayOutputStream(); m.compress(Bitmap.CompressFormat.JPEG, q, o); if (o.size() <= room) { a.data = o.toByteArray(); a.type = "image/jpeg"; a.name = a.name.replaceAll("\\.[^.]*$", "") + ".jpg"; return; } }
        }
        throw new TooBig();
    }
    /** A file name that every phone understands. */
    private static String safe(String s, int i) { String t = s.replaceAll("[^A-Za-z0-9._-]", "_"); return i + "_" + (t.length() > 40 ? t.substring(t.length() - 40) : t); }

    /** Puts an MMS together, stores it and sends it. */
    static void mms(Context c, List<String> to, String text, List<Add> add) throws IOException {
        int room = max() - 4096 - (text == null ? 0 : text.getBytes("UTF-8").length), left = add.size(); SendReq r = new SendReq(); PduBody b = new PduBody(); StringBuilder smil = new StringBuilder("<smil><head><layout><root-layout/><region id=\"Image\" fit=\"meet\" top=\"0\" left=\"0\" height=\"80%\" width=\"100%\"/><region id=\"Text\" top=\"80%\" left=\"0\" height=\"20%\" width=\"100%\"/></layout></head><body>");
        for (Add a : add) {
            fit(c, a, room / Math.max(1, left--)); room -= a.data.length; String n = safe(a.name, b.getPartsNum()); PduPart p = new PduPart(); p.setContentType(a.type.getBytes()); p.setContentLocation(n.getBytes()); p.setContentId(n.replaceAll("\\.[^.]*$", "").getBytes()); p.setName(n.getBytes()); p.setData(a.data); b.addPart(p);
            smil.append("<par dur=\"5000ms\"><").append(a.type.startsWith("image/") ? "img" : a.type.startsWith("video/") ? "video" : a.type.startsWith("audio/") ? "audio" : "ref").append(" src=\"").append(n).append(a.type.startsWith("audio/") ? "\"/></par>" : "\" region=\"Image\"/></par>");
        }
        if (!TextUtils.isEmpty(text)) { PduPart p = new PduPart(); p.setCharset(CharacterSets.UTF_8); p.setContentType("text/plain".getBytes()); p.setContentLocation("text_0.txt".getBytes()); p.setContentId("text_0".getBytes()); p.setData(text.getBytes("UTF-8")); b.addPart(p); smil.append("<par dur=\"5000ms\"><text src=\"text_0.txt\" region=\"Text\"/></par>"); }
        PduPart s = new PduPart(); s.setContentId("smil".getBytes()); s.setContentLocation("smil.xml".getBytes()); s.setContentType("application/smil".getBytes()); s.setData(smil.append("</body></smil>").toString().getBytes()); b.addPart(0, s);
        long size = 0; for (int i = 0; i < b.getPartsNum(); i++) size += b.getPart(i).getDataLength();
        EncodedStringValue[] all = EncodedStringValue.encodeStrings(to.toArray(new String[0])); r.setTo(all); r.setBody(b); r.setDate(System.currentTimeMillis() / 1000); r.setMessageSize(size); r.setMessageClass(PduHeaders.MESSAGE_CLASS_PERSONAL_STR.getBytes()); r.setExpiry(7 * 24 * 3600);
        Uri u = null;
        try {
            r.setPriority(PduHeaders.PRIORITY_NORMAL); r.setDeliveryReport(PduHeaders.VALUE_NO); r.setReadReport(PduHeaders.VALUE_NO);
            u = PduPersister.getPduPersister(c).persist(r, Mms.Outbox.CONTENT_URI, true, true, null); ContentValues v = new ContentValues(); v.put("read", 1); v.put("seen", 1); v.put("sub_id", SmsManager.getDefaultSmsSubscriptionId()); c.getContentResolver().update(u, v, null, null);
            out(c, u, r, null, true);
        } catch (MmsException | RuntimeException e) { android.util.Log.w("PonyMessages", "mms", e); if (u != null) failed(c, u); else throw new IOException(e); }
    }
    /** Marks a message as failed. */
    static void failed(Context c, Uri u) { ContentValues v = new ContentValues(); v.put("msg_box", Mms.MESSAGE_BOX_FAILED); c.getContentResolver().update(u, v, null, null); }

    /** Writes the message to a file and hands that to Android. */
    private static void out(Context c, Uri of, GenericPdu p, String url, boolean matters) throws IOException {
        byte[] d = new PduComposer(c, p).make(); if (d == null) throw new IOException("can't compose"); File f = Parts.fresh(c); try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); }
        SmsManager.getDefault().sendMultimediaMessage(c, Parts.uri(f), url, null, back(c, matters ? MMS_SENT : NOTHING, of, f.getName(), 1));
    }

    /** Fetches a picture message that is waiting at the operator. */
    static void fetch(Context c, long id) {
        Uri u = ContentUris.withAppendedId(Mms.CONTENT_URI, id); String where = null; try (android.database.Cursor q = c.getContentResolver().query(u, new String[]{"ct_l"}, null, null, null)) { if (q != null && q.moveToFirst()) where = q.getString(0); }
        if (where == null) return; state(c, u, STATE_FETCHING);
        try { File f = Parts.fresh(c); f.createNewFile(); SmsManager.getDefault().downloadMultimediaMessage(c, where, Parts.uri(f), null, back(c, FETCHED, u, f.getName(), 1)); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMessages", "fetch", e); state(c, u, STATE_FAILED); }
    }
    /** In the "st" column, as other Android message apps do: 0x81 expired, 0x83 waiting, our own two beside them. */
    static final int STATE_EXPIRED = 0x81, STATE_WAITING = 0x83, STATE_FETCHING = 0x88, STATE_FAILED = 0x87;
    /** How far fetching a message is. */
    static void state(Context c, Uri u, int s) { ContentValues v = new ContentValues(); v.put("st", s); c.getContentResolver().update(u, v, null, null); }
    /** Whether pictures may be fetched without asking; abroad only when switched on. */
    static boolean auto(Context c) { TelephonyManager t = c.getSystemService(TelephonyManager.class); return Store.prefs(c).getBoolean("auto", true) && (!t.isNetworkRoaming() || Store.prefs(c).getBoolean("roaming", false)); }

    /** What came of it. Returns the thread of the new message, or -1. */
    static long fetched(Context c, Uri ind, byte[] d) throws MmsException {
        GenericPdu p = d == null || d.length == 0 ? null : new PduParser(d, config().getBoolean(SmsManager.MMS_CONFIG_SUPPORT_MMS_CONTENT_DISPOSITION, true)).parse(); if (!(p instanceof RetrieveConf)) throw new MmsException("no message in it"); RetrieveConf r = (RetrieveConf) p;
        byte[] tr = null; String url = null; long date = System.currentTimeMillis() / 1000; int read = 0;
        try (android.database.Cursor q = c.getContentResolver().query(ind, new String[]{"tr_id", "ct_l", "date", "read"}, null, null, null)) { if (q != null && q.moveToFirst()) { tr = q.getString(0) == null ? null : PduPersister.getBytes(q.getString(0)); url = q.getString(1); date = q.getLong(2); read = q.getInt(3); } }
        Uri u = PduPersister.getPduPersister(c).persist(r, Mms.Inbox.CONTENT_URI, true, group(c), null); ContentValues v = new ContentValues(); v.put("date", date); v.put("date_sent", r.getDate()); v.put("read", read); v.put("seen", read); v.put("sub_id", SmsManager.getDefaultSmsSubscriptionId()); c.getContentResolver().update(u, v, null, null);
        c.getContentResolver().delete(ind, null, null);
        // tells the operator it arrived, or it would be announced again and again
        if (tr != null && url != null) try { AcknowledgeInd a = new AcknowledgeInd(PduHeaders.CURRENT_MMS_VERSION, tr); a.setFrom(new EncodedStringValue(PduHeaders.FROM_INSERT_ADDRESS_TOKEN_STR.getBytes())); out(c, u, a, config().getBoolean(SmsManager.MMS_CONFIG_NOTIFY_WAP_MMSC_ENABLED, false) ? url : null, false); } catch (IOException | RuntimeException e) { android.util.Log.w("PonyMessages", "ack", e); }
        try (android.database.Cursor q = c.getContentResolver().query(u, new String[]{"thread_id"}, null, null, null)) { return q != null && q.moveToFirst() ? q.getLong(0) : -1; }
    }
}
