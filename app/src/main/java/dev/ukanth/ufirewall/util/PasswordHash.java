package dev.ukanth.ufirewall.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Salted, one-way hash of the app lock password: {@code PBKDF2:<digest>:<iterations>:<salt>:<hash>}
 */
public final class PasswordHash {

    private static final String PREFIX = "PBKDF2:";
    private static final int ITERATIONS = 120000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;

    private PasswordHash() {
    }

    public static boolean isHash(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    /**
     * @return the hash to store, or null if it could not be computed
     */
    public static String create(String password) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        // SHA256 needs Android 8
        for (String digest : new String[]{"SHA256", "SHA1"}) {
            try {
                return PREFIX + digest + ":" + ITERATIONS + ":" + hex(salt) + ":"
                        + hex(derive(password, digest, ITERATIONS, salt));
            } catch (GeneralSecurityException ignored) {
            }
        }
        return null;
    }

    public static boolean matches(String password, String stored) {
        if (password == null || !isHash(stored)) {
            return false;
        }
        String[] p = stored.split(":");
        if (p.length != 5) {
            return false;
        }
        try {
            byte[] actual = derive(password, p[1], Integer.parseInt(p[2]), unhex(p[3]));
            return MessageDigest.isEqual(actual, unhex(p[4]));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] derive(String password, String digest, int iterations, byte[] salt)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS);
        return SecretKeyFactory.getInstance("PBKDF2WithHmac" + digest).generateSecret(spec).getEncoded();
    }

    private static String hex(byte[] bytes) {
        StringBuilder b = new StringBuilder();
        for (byte x : bytes) {
            b.append(Character.forDigit((x >> 4) & 0xf, 16)).append(Character.forDigit(x & 0xf, 16));
        }
        return b.toString();
    }

    private static byte[] unhex(String s) {
        if (s.isEmpty() || s.length() % 2 != 0) {
            throw new IllegalArgumentException("bad hex");
        }
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        }
        return out;
    }
}
