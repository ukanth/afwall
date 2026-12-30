package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AppLockTest {

    @Test
    public void asksAgainAfterTheTimeAway() {
        assertFalse(AppLock.expired(-1, 10_000_000, 1)); // never left
        assertFalse(AppLock.expired(1000, 1000 + 59_999, 1));
        assertTrue(AppLock.expired(1000, 1000 + 60_000, 1));
        assertFalse(AppLock.expired(1000, 1000 + 299_999, 5));
        assertTrue(AppLock.expired(1000, 1000 + 300_000, 5));
    }

    @Test
    public void waitGrowsAfterRepeatedWrongTries() {
        assertEquals(0, LockThrottle.waitAfter(4));
        assertEquals(30_000, LockThrottle.waitAfter(5));
        assertEquals(60_000, LockThrottle.waitAfter(6));
        assertEquals(LockThrottle.MAX_WAIT_MS, LockThrottle.waitAfter(1000));
    }

    @Test
    public void clockChangesNeverExtendTheWait() {
        assertEquals(20_000, LockThrottle.remaining(50_000, 30_000));
        assertEquals(0, LockThrottle.remaining(50_000, 60_000));
        assertEquals(LockThrottle.MAX_WAIT_MS, LockThrottle.remaining(Long.MAX_VALUE / 2, 0));
    }

    @Test
    public void passwordHash() {
        String hash = PasswordHash.create("pä;ss & w0rd");
        assertTrue(PasswordHash.isHash(hash));
        assertFalse(hash.contains("w0rd"));
        assertTrue(PasswordHash.matches("pä;ss & w0rd", hash));
        assertFalse(PasswordHash.matches("pass & w0rd", hash));
        assertFalse(PasswordHash.matches("", hash));
        assertNotEquals(hash, PasswordHash.create("pä;ss & w0rd")); // salted
    }

    @Test
    public void damagedHashNeverMatches() {
        for (String s : new String[]{null, "", "test", "PBKDF2:", "PBKDF2:SHA256:x:00:00",
                "PBKDF2:SHA256:1000::", "PBKDF2:NONE:1000:00:00", "PBKDF2:SHA256:1000:zz:zz"}) {
            assertFalse(String.valueOf(s), PasswordHash.matches("test", s));
        }
    }
}
