package com.example.sowetomarketplace.auth;

import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {
    private static final int ITERATIONS = 120_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private final SecureRandom random = new SecureRandom();

    public static final class Hash {
        public final String saltBase64;
        public final String hashBase64;
        Hash(String saltBase64, String hashBase64) {
            this.saltBase64 = saltBase64; this.hashBase64 = hashBase64;
        }
    }

    public Hash create(String password) {
        byte[] salt = new byte[SALT_BYTES]; random.nextBytes(salt);
        return new Hash(encode(salt), encode(derive(password, salt)));
    }

    public boolean verify(String password, String saltBase64, String hashBase64) {
        try {
            byte[] expected = decode(hashBase64);
            byte[] actual = derive(password, decode(saltBase64));
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private byte[] derive(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Secure password hashing is unavailable", error);
        } finally {
            spec.clearPassword();
        }
    }
    private String encode(byte[] value) { return Base64.encodeToString(value, Base64.NO_WRAP); }
    private byte[] decode(String value) { return Base64.decode(value, Base64.NO_WRAP); }
}
