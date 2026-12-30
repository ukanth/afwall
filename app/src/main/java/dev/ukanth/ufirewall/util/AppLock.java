package dev.ukanth.ufirewall.util;

import android.app.Activity;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;

import java.lang.ref.WeakReference;

import dev.ukanth.ufirewall.activity.LockActivity;
import dev.ukanth.ufirewall.plugin.LocaleEdit;
import dev.ukanth.ufirewall.widget.ToggleWidgetActivity;
import dev.ukanth.ufirewall.widget.ToggleWidgetOldActivity;
import dev.ukanth.ufirewall.widget.WidgetActionActivity;
import haibison.android.lockpattern.LockPatternActivity;

/**
 * Decides when the app lock is asked, for all of the app's screens: at the first start, after the
 * screen turned off, and after being away for the time set in Security. A locked screen stays
 * hidden behind {@link LockActivity}. Main thread only.
 */
public final class AppLock {

    private static boolean unlocked;
    private static int started;
    private static long leftAt = -1;
    private static long pausedAt;
    private static WeakReference<Activity> resumed = new WeakReference<>(null);

    private AppLock() {
    }

    /** @return true if the time away from the app ends the unlocked state */
    static boolean expired(long leftAt, long now, int minutes) {
        return leftAt >= 0 && now - leftAt >= minutes * 60_000L;
    }

    static void init(Application app) {
        // system broadcast, only delivered to receivers registered at runtime
        app.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                unlocked = false;
                // already on again before this arrived: the screen in front has been resumed
                Activity front = resumed.get();
                PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                if (front != null && pm.isInteractive()) {
                    check(front);
                }
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    public static boolean isUnlocked() {
        return unlocked;
    }

    public static void unlock() {
        unlocked = true;
    }

    /** Screens that ask for the lock themselves, for each action (widgets, tile, Tasker). */
    private static boolean asksItself(Activity a) {
        return a instanceof WidgetActionActivity || a instanceof ToggleWidgetActivity
                || a instanceof ToggleWidgetOldActivity || a instanceof LocaleEdit;
    }

    static void onStarted(Activity a) {
        if (asksItself(a)) {
            return;
        }
        if (started++ == 0) {
            if (expired(leftAt, SystemClock.elapsedRealtime(), G.lockTimeoutMinutes())) {
                unlocked = false;
            }
            leftAt = -1;
        }
    }

    static void onStopped(Activity a) {
        if (!asksItself(a) && --started == 0) {
            leftAt = pausedAt; // Android can report the stop many seconds later
        }
    }

    static void onResumed(Activity a) {
        if (asksItself(a) || a instanceof LockActivity || a instanceof LockPatternActivity) {
            return;
        }
        resumed = new WeakReference<>(a);
        check(a);
    }

    static void onPaused(Activity a) {
        if (!asksItself(a)) {
            pausedAt = SystemClock.elapsedRealtime();
        }
        if (resumed.get() == a) {
            resumed.clear();
        }
    }

    private static void check(Activity a) {
        boolean locked = SecurityUtil.activeLock(a) != SecurityUtil.Lock.NONE;
        if (!locked) {
            // a lock set up from here on applies from the next time
            unlocked = true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            a.setRecentsScreenshotEnabled(!locked);
        }
        if (G.blockScreenshots()) {
            a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        a.getWindow().getDecorView().setVisibility(unlocked ? View.VISIBLE : View.INVISIBLE);
        if (!unlocked) {
            a.startActivity(new Intent(a, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        }
    }
}
