// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
package org.ponydroidos.tweaks;

import java.io.ByteArrayInputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

/** The two messages of KDDI's SIM lock service, as Kyocera's "SIM card status" sends and checks them (docs/SIM-LOCK.md). */
final class SimPolicy {
    /** The key every answer is signed with, and the key of the certificate inside it. */
    static final String SIGNER = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA46IZKRbmsuZ4wRQS43cTyXiJILvRdQnHv5qiiWxRZ9PAKs0Q6/8x2OFZNztY40YUOi+KRoA56eAPkYgwTgfH7IaRm/Jpup0xE5xWR9xRo6"
            + "ZNpccQBB5Xt87vK4qHakew/yfIOmW2GNm9CRHRRPiaGrAVZM86P1F4G8TQAAOJSEguoJAi44zDcdSwFyL1O98YtItbj3dMiUBos+XbPHQq8c1PVDTjRkEI81t+RHuzNdWp923wOQM4fnTbI4zlAV5e"
            + "/W95jOMsEzxkOvUbiEG7LVyQFghglc4VTcgUr1sD6beoyors+l2CRlg3NVNy/XF8uYY+oxb5Ye5lNyKg+7VlrwIDAQAB";
    static final String ROOT = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAr6Vegq/CSmH47zhbYaKmg5b3tUB3dMiIM5KVk7Z1dkk5RJm+Xcok6KNgaiBU988ZUr79SeW3aTK+PUbJS8Q1Xp5gZQCf6E2DsGwZfj9Pgo"
            + "i9AafjsxgJPkTUsZwzs3a6jumXW6wFb7wOsYQcmQuhLs3YkQ99qPPFTLY4PF46KPjB48+4gBt50vlsg/k7oKN8iF3qT0SjY3ggo2hYPMiSCnnXciBuz8CqtmQXGFPmts62FiKGEmpCDk3pUY0jWoI9"
            + "/XjH8D1qUdi6246+swOpWE3lJDSpYoaL09xcGqYV8eH6PE9Upi+y4WvG1OLNRmnNTqGSBGJlwCUbf/F799swhQIDAQAB";
    /** Fills the question up to the size of an answer. */
    private static final String FILL = "eNpjjGDAApgYWLmYgDQXA3ZZXDIMxv4B8Z4utkpmpmamStZAjp+jr6utkreLi6eCV4CSdZC/f4inn3u8o4+Pf7grUKGBkjWSdisGYQMDQwND3WgDQyNjE1MzcwvLWC2gBI+JiYEpRBjM54fykZTgdR"
            + "h1ZdCBCDZB5lNMDJzst9T5GUSZZBiY9zAwMm1l2swwCkbB0AJMjCM+DABckBz4";

    /** The question: may this phone be used with every SIM? */
    static byte[] question(String imei) {
        if (!imei.matches("[0-9]{15}")) throw new IllegalArgumentException("IMEI");
        byte[] fill = fill();
        return ByteBuffer.allocate(22 + fill.length).put((byte) 0x10).putShort((short) (22 + fill.length)).put((byte) 34)
                .put((imei + "0").getBytes(StandardCharsets.US_ASCII)).putShort((short) 0).put(fill).array();
    }

    static byte[] fill() {
        try (java.io.InputStream in = new java.util.zip.InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(FILL)))) {
            byte[] b = new byte[1318]; new java.io.DataInputStream(in).readFully(b); return b;
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    /** What the server says in words, empty when it says nothing. */
    static String words(byte[] answer) {
        try { ByteBuffer b = ByteBuffer.wrap(answer, 7, answer.length - 7); return new String(take(b, b.getShort() & 0xFFFF), StandardCharsets.UTF_8).trim(); }
        catch (RuntimeException e) { return ""; }
    }

    /** The part for the modem, with its length in front. Throws unless KDDI signed it for this phone. */
    static byte[] policy(byte[] answer, String imei, PublicKey signer, PublicKey root) throws GeneralSecurityException {
        try {
            ByteBuffer b = ByteBuffer.wrap(answer, 7, answer.length - 7);
            take(b, b.getShort() & 0xFFFF);
            byte[] lock = take(b, b.getShort() & 0xFFFF), seal = take(b, b.getShort() & 0xFFFF);
            ByteBuffer s = ByteBuffer.wrap(seal);
            byte[] head = take(s, 14);
            s.position(18); byte[] cert = take(s, s.getShort() & 0xFFFF);
            s.get(); byte[] version = Arrays.copyOfRange(seal, 14, s.position());
            byte[] sign = take(s, s.getShort() & 0xFFFF);
            if (!Arrays.equals(CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert)).getPublicKey().getEncoded(), root.getEncoded()))
                throw new GeneralSecurityException("certificate");
            MessageDigest h = MessageDigest.getInstance("SHA-256");
            byte[] first = h.digest(version);
            h.update(lock, 20, signedEnd(lock) - 20); h.update(imei.substring(0, 14).getBytes(StandardCharsets.US_ASCII));
            byte[] second = h.digest(head);
            h.update(first); byte[] all = h.digest(second);
            Signature v = Signature.getInstance("NONEwithRSA"); v.initVerify(signer);
            v.update(new byte[]{0x30, 0x31, 0x30, 0x0d, 0x06, 0x09, 0x60, (byte) 0x86, 0x48, 0x01, 0x65, 0x03, 0x04, 0x02, 0x01, 0x05, 0x00, 0x04, 0x20});   // SHA-256
            v.update(all);
            if (!v.verify(sign)) throw new GeneralSecurityException("signature");
            return ByteBuffer.allocate(2 + lock.length).putShort((short) lock.length).put(lock).array();
        } catch (BufferUnderflowException | IndexOutOfBoundsException | IllegalArgumentException e) { throw new GeneralSecurityException("answer", e); }
    }

    /** The signature covers the lock from byte 20 up to here; 16 bytes and one more field follow. */
    static int signedEnd(byte[] lock) {
        ByteBuffer b = ByteBuffer.wrap(lock);
        take(b, 49); take(b, b.get() & 0xFF); take(b, 25); take(b, b.get() & 0xFF);
        for (int i = 0; i < 3; i++) take(b, b.getShort() & 0xFFFF);   // operator and two more
        take(b, 4);
        for (int i = 0; i < 4; i++) take(b, b.getShort() & 0xFFFF);   // network, subset, provider, company
        for (int i = 0; i < 4; i++) { take(b, 25); take(b, b.get() & 0xFF); }
        return b.position();
    }

    private static byte[] take(ByteBuffer b, int n) { byte[] x = new byte[n]; b.get(x); return x; }

    static PublicKey key(String base64) throws GeneralSecurityException {
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(base64)));
    }
}
