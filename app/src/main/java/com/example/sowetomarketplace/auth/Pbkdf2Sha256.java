package com.example.sowetomarketplace.auth;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** RFC 8018 PBKDF2 for Android versions without the SHA-256 SecretKeyFactory. */
final class Pbkdf2Sha256 {
    private Pbkdf2Sha256() {}

    static byte[] derive(char[] password, byte[] salt, int iterations, int keyBytes)
            throws GeneralSecurityException {
        if (password == null || salt == null || salt.length == 0
                || salt.length > Integer.MAX_VALUE - 4 || iterations <= 0 || keyBytes <= 0) {
            throw new IllegalArgumentException("Invalid PBKDF2 parameters");
        }

        ByteBuffer encodedPassword = null;
        byte[] key = null;
        byte[] saltBlock = null;
        byte[] u = null;
        byte[] block = null;
        byte[] result = null;
        boolean complete = false;
        try {
            encodedPassword = StandardCharsets.UTF_8.encode(CharBuffer.wrap(password));
            int passwordBytes = encodedPassword.remaining();
            // SecretKeySpec rejects an empty key. HMAC pads an empty key and a single
            // zero byte to the same all-zero block, so their HMAC values are identical.
            key = new byte[Math.max(1, passwordBytes)];
            encodedPassword.get(key, 0, passwordBytes);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));

            saltBlock = Arrays.copyOf(salt, salt.length + 4);
            result = new byte[keyBytes];
            for (int offset = 0, index = 1; offset < keyBytes; index++) {
                saltBlock[salt.length] = (byte) (index >>> 24);
                saltBlock[salt.length + 1] = (byte) (index >>> 16);
                saltBlock[salt.length + 2] = (byte) (index >>> 8);
                saltBlock[salt.length + 3] = (byte) index;
                u = mac.doFinal(saltBlock);
                block = u.clone();
                for (int round = 1; round < iterations; round++) {
                    byte[] next = mac.doFinal(u);
                    Arrays.fill(u, (byte) 0);
                    u = next;
                    for (int position = 0; position < block.length; position++) {
                        block[position] ^= u[position];
                    }
                }
                int copied = Math.min(block.length, keyBytes - offset);
                System.arraycopy(block, 0, result, offset, copied);
                offset += copied;
                Arrays.fill(u, (byte) 0);
                Arrays.fill(block, (byte) 0);
                u = null;
                block = null;
            }
            complete = true;
            return result;
        } finally {
            if (encodedPassword != null && encodedPassword.hasArray()) {
                Arrays.fill(encodedPassword.array(), (byte) 0);
            }
            if (key != null) Arrays.fill(key, (byte) 0);
            if (saltBlock != null) Arrays.fill(saltBlock, (byte) 0);
            if (u != null) Arrays.fill(u, (byte) 0);
            if (block != null) Arrays.fill(block, (byte) 0);
            if (!complete && result != null) Arrays.fill(result, (byte) 0);
        }
    }
}
