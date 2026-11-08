package com.example.sowetomarketplace.auth;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

import java.nio.charset.StandardCharsets;
import java.security.Provider;
import java.security.Security;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

public class Pbkdf2Sha256Test {
    private static Provider sharedConscrypt;
    private static int sharedConscryptPosition;

    @BeforeClass public static void isolateHostCryptoProviders() {
        // Robolectric leaves Conscrypt first in the shared JVM. Its certificate verifier
        // cannot initialize JDK 25's JCE JarVerifier. These pure JVM vectors use host JCE.
        sharedConscrypt = null;
        Provider[] providers = Security.getProviders();
        for (int index = 0; index < providers.length; index++) {
            if ("Conscrypt".equals(providers[index].getName())) {
                sharedConscrypt = providers[index];
                sharedConscryptPosition = index + 1;
                Security.removeProvider(sharedConscrypt.getName());
                break;
            }
        }
    }

    @AfterClass public static void restoreSharedCryptoProviders() {
        if (sharedConscrypt != null) {
            Security.insertProviderAt(sharedConscrypt, sharedConscryptPosition);
            sharedConscrypt = null;
        }
    }

    @Test public void matchesIndependentSha256Vectors() throws Exception {
        assertVector("password", "salt", 1, 32,
                "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b");
        assertVector("password", "salt", 2, 32,
                "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43");
        assertVector("password", "salt", 4096, 32,
                "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a");
    }

    @Test public void encodesUnicodePasswordAsUtf8() throws Exception {
        assertVector("Pässwörd 🔒", "Sält 🧂", 4096, 32,
                "1b9700f46d2b571ca7d3fba795b193cd177d82af345d6a793375f472c9a9c79a");
    }

    @Test public void supportsEmptyPasswordAndEmbeddedNulls() throws Exception {
        assertVector("", "salt", 2, 32,
                "62384466264daadc4144018c6bd864648272b34da8980d31521ffcce92ae003b");
        assertVector("pass\0word", "sa\0lt", 4096, 32,
                "89b69d0516f829893c696226650a86878c029ac13ee276509d5ae58b6466a724");
    }

    @Test public void derivesMultipleBlocksAndTruncatesFinalBlock() throws Exception {
        assertVector("password", "salt", 2, 64,
                "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43"
                + "830651afcb5c862f0b249bd031f7a67520d136470f5ec271ece91c07773253d9");
        assertVector("password", "salt", 2, 17,
                "ae4d0c95af6b46d32d0adff928f06dd02a");
        assertVector("passwordPASSWORDpassword", "saltSALTsaltSALTsaltSALTsaltSALTsalt", 4096, 40,
                "348c89dbcbd32b2f32d814b8116e84cf2b17347ebc1800181c4e2a1fb8dd53e1"
                + "c635518c7dac47e9");
    }

    @Test public void matchesNativeFactoryAtApplicationWorkFactor() throws Exception {
        assertMatchesNative("StrongPassword123!".toCharArray(), 120_000);
        assertMatchesNative("Pässwörd 🔒".toCharArray(), 120_000);
        assertMatchesNative(new char[0], 120_000);
    }

    @Test public void preservesCallerInputs() throws Exception {
        char[] password = "Pässwörd 🔒".toCharArray();
        byte[] salt = "salt".getBytes(StandardCharsets.UTF_8);
        char[] originalPassword = password.clone();
        byte[] originalSalt = salt.clone();
        Pbkdf2Sha256.derive(password, salt, 2, 32);
        assertArrayEquals(originalPassword, password);
        assertArrayEquals(originalSalt, salt);
    }

    @Test public void rejectsInvalidInputs() {
        char[] password = "password".toCharArray();
        byte[] salt = {1};
        assertThrows(IllegalArgumentException.class,
                () -> Pbkdf2Sha256.derive(null, salt, 1, 32));
        assertThrows(IllegalArgumentException.class,
                () -> Pbkdf2Sha256.derive(password, null, 1, 32));
        assertThrows(IllegalArgumentException.class,
                () -> Pbkdf2Sha256.derive(password, new byte[0], 1, 32));
        for (int invalid : new int[]{0, -1}) {
            assertThrows(IllegalArgumentException.class,
                    () -> Pbkdf2Sha256.derive(password, salt, invalid, 32));
            assertThrows(IllegalArgumentException.class,
                    () -> Pbkdf2Sha256.derive(password, salt, 1, invalid));
        }
    }

    // Expected bytes were generated independently with Python hashlib.pbkdf2_hmac.
    private static void assertVector(String password, String salt, int iterations,
                                     int keyBytes, String expectedHex) throws Exception {
        char[] chars = password.toCharArray();
        byte[] saltBytes = salt.getBytes(StandardCharsets.UTF_8);
        byte[] actual = Pbkdf2Sha256.derive(chars, saltBytes, iterations, keyBytes);
        assertArrayEquals(hex(expectedHex), actual);
        PBEKeySpec spec = new PBEKeySpec(chars, saltBytes, iterations, keyBytes * 8);
        try {
            assertArrayEquals(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded(), actual);
        } finally {
            spec.clearPassword();
            Arrays.fill(chars, '\0');
        }
    }

    private static void assertMatchesNative(char[] password, int iterations) throws Exception {
        byte[] salt = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            assertArrayEquals(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded(),
                    Pbkdf2Sha256.derive(password, salt, iterations, 32));
        } finally {
            spec.clearPassword();
            Arrays.fill(password, '\0');
        }
    }

    private static byte[] hex(String value) {
        byte[] result = new byte[value.length() / 2];
        for (int index = 0; index < result.length; index++) {
            result[index] = (byte) Integer.parseInt(value.substring(index * 2, index * 2 + 2), 16);
        }
        return result;
    }
}
