package dev.ukanth.ufirewall.util;

import android.os.SystemClock;

import com.topjohnwu.superuser.Shell;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

import dev.ukanth.ufirewall.log.Log;

/**
 * Data used per app, from Android's own statistics, read with root. Not through
 * NetworkStatsManager: that needs the "Usage access" permission. The kernel files read before
 * (/proc/net/xt_qtaguid, /proc/uid_stat) don't exist any more on current Android versions.
 * <p>
 * All methods can take a while and use root: not for the main thread.
 */
public final class DataUsage {

    private static final String TAG = "AFWall.DataUsage";
    private static final long CACHE_MS = 60_000;

    /** Bytes received and sent. */
    public static final class Usage {
        public long wifi;
        public long mobile;
        /** the part of both used while the app was in the background */
        public long background;

        public long total() {
            return wifi + mobile;
        }

        void add(boolean isWifi, boolean isBackground, long bytes) {
            if (isWifi) {
                wifi += bytes;
            } else {
                mobile += bytes;
            }
            if (isBackground) {
                background += bytes;
            }
        }
    }

    private static final class Cached {
        final long time = SystemClock.elapsedRealtime();
        final Map<Integer, Usage> usage;

        Cached(Map<Integer, Usage> usage) {
            this.usage = usage;
        }
    }

    // by start of the period; one dump has all apps
    private static final Map<Long, Cached> cache = new HashMap<>();

    private DataUsage() {
    }

    /**
     * @param days 1: today, 7: today and the 6 days before, ...
     * @return what {@code uid} used, null if that can't be found out
     */
    public static synchronized Usage get(int uid, int days) {
        if (uid < 0) {
            return null; // kernel, tethering, ...: not an app
        }
        long start = startOf(days);
        Cached known = cache.get(start);
        if (known == null || SystemClock.elapsedRealtime() - known.time > CACHE_MS) {
            known = new Cached(dump(start));
            if (cache.size() > 8) {
                cache.clear(); // periods of past days
            }
            cache.put(start, known);
        }
        if (known.usage == null) {
            return null;
        }
        Usage usage = known.usage.get(uid);
        return usage != null ? usage : new Usage();
    }

    static long startOf(int days) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, 1 - days);
        return c.getTimeInMillis();
    }

    private static Map<Integer, Usage> dump(long start) {
        try {
            if (!Shell.getShell().isRoot()) {
                return null;
            }
            // --poll first: Android only updates the statistics now and then
            return NetstatsDump.parse(Shell.cmd("dumpsys netstats --poll >/dev/null 2>&1",
                    "dumpsys netstats full detail | sed -n '/^UID stats:/,/^UID tag stats:/p'")
                    .exec().getOut(), start);
        } catch (Exception e) {
            Log.e(TAG, "Unable to read the data usage", e);
            return null;
        }
    }
}
