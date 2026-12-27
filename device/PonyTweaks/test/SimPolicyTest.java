// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
// On a computer: javac -d out src/org/ponydroidos/tweaks/SimPolicy.java test/SimPolicyTest.java && java -cp out org.ponydroidos.tweaks.SimPolicyTest cert.der key.der
package org.ponydroidos.tweaks;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;

/** Signs an answer with a key of its own and sees that only that one, for that phone, is taken. */
public final class SimPolicyTest {
    public static void main(String[] a) throws Exception {
        byte[] cert = Files.readAllBytes(Paths.get(a[0])); String imei = "123456789012347";
        PrivateKey mine = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(Paths.get(a[1]))));
        PublicKey pub = CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert)).getPublicKey();
        byte[] q = SimPolicy.question(imei); check(q.length == 1340 && q[0] == 0x10 && q[3] == 34, "question");
        ByteBuffer f = ByteBuffer.wrap(SimPolicy.fill()); byte[] lock = new byte[f.getShort()]; f.get(lock);
        int end = SimPolicy.signedEnd(lock); check(end + 16 + 1 + (lock[end + 16] & 255) == lock.length, "layout " + end);
        byte[] head = new byte[14]; head[0] = 2;
        byte[] version = ByteBuffer.allocate(7 + cert.length).putShort((short) 1).putShort((short) 0).putShort((short) cert.length).put(cert).put((byte) 1).array();
        MessageDigest h = MessageDigest.getInstance("SHA-256"); byte[] v = h.digest(version);
        ByteArrayOutputStream d = new ByteArrayOutputStream(); d.write(lock, 20, end - 20); d.write(imei.substring(0, 14).getBytes()); d.write(head);
        byte[] l = h.digest(d.toByteArray()); ByteArrayOutputStream both = new ByteArrayOutputStream(); both.write(v); both.write(l);
        Signature s = Signature.getInstance("SHA256withRSA"); s.initSign(mine); s.update(both.toByteArray()); byte[] sign = s.sign();
        int seal = 14 + version.length + 2 + sign.length;
        byte[] answer = ByteBuffer.allocate(9 + 2 + 2 + lock.length + 2 + seal).put(new byte[7]).putShort((short) 2).put("OK".getBytes())
                .putShort((short) lock.length).put(lock).putShort((short) seal).put(head).put(version).putShort((short) sign.length).put(sign).array();
        byte[] p = SimPolicy.policy(answer, imei, pub, pub);
        check(p.length == lock.length + 2 && Arrays.equals(Arrays.copyOfRange(p, 2, p.length), lock) && SimPolicy.words(answer).equals("OK"), "good answer");
        refuse(answer, "123456789012399".replace("99", "47").replace("1234567890", "1234567891"), pub, pub, "another phone");
        refuse(answer, imei, SimPolicy.key(SimPolicy.SIGNER), pub, "another signer"); refuse(answer, imei, pub, SimPolicy.key(SimPolicy.ROOT), "another certificate");
        byte[] bad = answer.clone(); bad[9 + 2 + 2 + 100] ^= 1; refuse(bad, imei, pub, pub, "changed lock");
        for (int n = 0; n < answer.length; n += 7) refuse(Arrays.copyOf(answer, n), imei, pub, pub, "cut at " + n);
        System.out.println("SimPolicy: all good");
    }
    private static void refuse(byte[] x, String imei, PublicKey s, PublicKey r, String what) {
        try { SimPolicy.policy(x, imei, s, r); } catch (GeneralSecurityException e) { return; }
        throw new AssertionError("taken: " + what);
    }
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}
