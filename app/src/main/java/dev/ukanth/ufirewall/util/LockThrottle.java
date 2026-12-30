package dev.ukanth.ufirewall.util;

/**
 * Waiting time after repeated wrong passwords or patterns. Kept outside the backed up
 * preferences, so neither a restart nor a restored backup resets it.
 */
public final class LockThrottle {

    static final int FREE_TRIES = 5;
    private static final long FIRST_WAIT_MS = 30_000;
    static final long MAX_WAIT_MS = 5 * 60_000;

    private static final String FAILURES = "lockFailures";
    private static final String RETRY_AT = "lockRetryAt";

    private LockThrottle() {
    }

    /** @return how long to wait after this many wrong tries in a row */
    static long waitAfter(int failures) {
        if (failures < FREE_TRIES) {
            return 0;
        }
        return Math.min(MAX_WAIT_MS, FIRST_WAIT_MS << Math.min(failures - FREE_TRIES, 10));
    }

    /** @return the remaining wait; a clock that was set back never extends it past the maximum */
    static long remaining(long retryAt, long now) {
        return Math.max(0, Math.min(MAX_WAIT_MS, retryAt - now));
    }

    /** @return seconds until the next try is allowed, 0 if it is allowed now */
    public static int secondsLeft() {
        return (int) ((remaining(G.sPrefs.getLong(RETRY_AT, 0), System.currentTimeMillis()) + 999) / 1000);
    }

    public static void failed(int tries) {
        int failures = G.sPrefs.getInt(FAILURES, 0) + tries;
        G.sPrefs.edit().putInt(FAILURES, failures)
                .putLong(RETRY_AT, System.currentTimeMillis() + waitAfter(failures)).commit();
    }

    public static void reset() {
        G.sPrefs.edit().remove(FAILURES).remove(RETRY_AT).apply();
    }
}
