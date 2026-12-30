package dev.ukanth.ufirewall.util;

import android.content.Context;
import android.util.Log;

/**
 * Stores and checks the app lock password. New passwords are hashed; the reversible formats of
 * older versions (AES, DES, plain text) are still accepted and replaced at the next unlock.
 */
public class SecurePasswordManager {
    private static final String TAG = "SecurePasswordManager";
    private static final String MASTER_KEY = "AFW@LL_P@SSWORD_PR0T3CTI0N";

    /**
     * @return true if the password was stored
     */
    public static boolean storePassword(String password) {
        if (password == null || password.isEmpty()) {
            return false;
        }
        String hash = PasswordHash.create(password);
        if (hash == null) {
            Log.e(TAG, "Unable to hash the password");
            return false;
        }
        G.profile_pwd(hash);
        G.isEnc(true);
        G.gPrefs.edit().remove("secure_enc").apply();
        return true;
    }

    public static boolean verifyPassword(Context context, String entered) {
        String stored = G.profile_pwd();
        if (entered == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (PasswordHash.isHash(stored)) {
            return PasswordHash.matches(entered, stored);
        }
        // 4.0.0 to 5.0.0 converted plain text passwords without setting isEnc()
        boolean encrypted = G.isEnc()
                || (stored.startsWith("AES:") && G.gPrefs.getBoolean("secure_enc", false));
        String old = encrypted ? SecureCrypto.decryptSecure(context, MASTER_KEY, stored) : stored;
        if (!entered.equals(old)) {
            return false;
        }
        storePassword(entered);
        return true;
    }

    public static void clearPassword() {
        G.profile_pwd("");
        G.isEnc(false);
        G.gPrefs.edit().remove("secure_enc").apply();
    }
}
