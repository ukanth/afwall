package dev.ukanth.ufirewall.util;

/**
 * Confirmation by a second tap on the same button. Times are from a clock that never goes back.
 */
public final class TapAgain {

    /** how long the second tap is waited for */
    public static final long WINDOW_MS = 5000;
    /** a faster second tap is an accidental double tap */
    static final long MIN_GAP_MS = 400;

    private long firstTap = -1;

    /** @return true if this tap confirms the previous one */
    public boolean tap(long now) {
        if (!isWaiting(now)) {
            firstTap = now;
            return false;
        }
        if (now - firstTap < MIN_GAP_MS) {
            return false;
        }
        reset();
        return true;
    }

    public boolean isWaiting(long now) {
        return firstTap >= 0 && now - firstTap < WINDOW_MS;
    }

    public void reset() {
        firstTap = -1;
    }
}
