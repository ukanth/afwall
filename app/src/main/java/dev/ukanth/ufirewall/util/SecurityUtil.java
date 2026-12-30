package dev.ukanth.ufirewall.util;

import static haibison.android.lockpattern.LockPatternActivity.ACTION_COMPARE_PATTERN;
import static haibison.android.lockpattern.LockPatternActivity.EXTRA_PATTERN;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.text.InputType;
import android.util.Log;

import com.afollestad.materialdialogs.MaterialDialog;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import haibison.android.lockpattern.LockPatternActivity;

/**
 * Asks for the app lock and reports the result.
 * <p>
 * Created by ukanth on 17/3/18.
 */
public class SecurityUtil {

    private static final int REQ_ENTER_PATTERN = 9755;
    private static final int LOCK_VERIFICATION = 1212;

    public enum Lock {NONE, DEVICE, PASSWORD, PATTERN, FINGERPRINT}

    private final Context context;
    private final Activity activity;
    private Callback callback;

    public SecurityUtil(Activity activity) {
        this.activity = activity;
        this.context = activity.getApplicationContext();
    }

    /**
     * Result of {@link #passCheck(Callback)}.
     */
    public interface Callback {
        void onResult(boolean allowed);
    }

    /**
     * @return the lock to ask for. The device and fingerprint locks rely on the screen lock of the
     * phone: without one, AFWall+ is open too
     */
    public static Lock activeLock(Context ctx) {
        if (G.enableDeviceCheck() && (G.isDoKey(ctx) || G.isDonate())) {
            return isKeyguardSecure(ctx) ? Lock.DEVICE : Lock.NONE;
        }
        switch (G.protectionLevel()) {
            case "p1":
                return G.profile_pwd().length() > 0 ? Lock.PASSWORD : Lock.NONE;
            case "p2":
                return pattern().length() > 0 ? Lock.PATTERN : Lock.NONE;
            case "p3":
                return isKeyguardSecure(ctx) ? Lock.FINGERPRINT : Lock.NONE;
            default:
                return Lock.NONE;
        }
    }

    private static boolean isKeyguardSecure(Context ctx) {
        KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
        return km != null && km.isKeyguardSecure();
    }

    private static String pattern() {
        return G.sPrefs.getString("LockPassword", "");
    }

    /**
     * Check the app lock, then report the result; cancelling reports false.
     * <p>
     * The activity must pass its onActivityResult() calls to {@link #handleActivityResult}.
     */
    public void passCheck(Callback callback) {
        Lock lock = activeLock(context);
        this.callback = callback;
        switch (lock) {
            case DEVICE:
                requestDeviceCredential();
                break;
            case PASSWORD:
                requestPassword();
                break;
            case PATTERN:
                requestPattern();
                break;
            case FINGERPRINT:
                requestFingerprint();
                break;
            default:
                report(true);
        }
    }

    /**
     * @return true if the result belonged to the check started by {@link #passCheck(Callback)}
     */
    public boolean handleActivityResult(int requestCode, int resultCode) {
        if (callback == null || (requestCode != LOCK_VERIFICATION && requestCode != REQ_ENTER_PATTERN)) {
            return false;
        }
        boolean allowed = resultCode == Activity.RESULT_OK;
        if (requestCode == REQ_ENTER_PATTERN) {
            if (allowed) {
                LockThrottle.reset();
            } else if (resultCode == LockPatternActivity.RESULT_FAILED) {
                LockThrottle.failed(G.getMaxPatternTry());
            }
        }
        report(allowed);
        return true;
    }

    private void report(boolean allowed) {
        Callback cb = callback;
        callback = null;
        if (cb != null) {
            cb.onResult(allowed);
        }
    }

    @SuppressWarnings("deprecation")
    private void requestDeviceCredential() {
        KeyguardManager km = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        Intent confirm = km.createConfirmDeviceCredentialIntent(null, null);
        if (confirm == null) {
            report(true); // no screen lock on the phone
            return;
        }
        try {
            activity.startActivityForResult(confirm, LOCK_VERIFICATION);
        } catch (ActivityNotFoundException e) {
            Log.e(G.TAG, "No screen to confirm the screen lock", e);
            report(false);
        }
    }

    private void requestFingerprint() {
        FingerprintUtil.FingerprintDialog dialog = new FingerprintUtil.FingerprintDialog(activity);
        dialog.setOnFingerprintSuccess(() -> report(true));
        dialog.setOnFingerprintFailureListener(() -> report(false));
        // no fingerprint enrolled, sensor missing or blocked: the phone's PIN / pattern / password
        dialog.setOnFingerprintUnavailable(this::requestDeviceCredential);
        dialog.show();
    }

    private void requestPattern() {
        if (isThrottled()) {
            report(false);
            return;
        }
        Intent intent = new Intent(ACTION_COMPARE_PATTERN, null, context, LockPatternActivity.class);
        intent.putExtra(EXTRA_PATTERN, pattern().toCharArray());
        activity.startActivityForResult(intent, REQ_ENTER_PATTERN);
    }

    private void requestPassword() {
        new MaterialDialog.Builder(activity).cancelable(false)
                .title(R.string.pass_titleget).autoDismiss(false)
                .inputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                .positiveText(R.string.submit)
                .negativeText(R.string.Cancel)
                .onNegative((dialog, which) -> {
                    dialog.dismiss();
                    report(false);
                })
                .input(R.string.enterpass, R.string.password_empty, (dialog, input) -> {
                    if (isThrottled()) {
                        return;
                    }
                    // compared as typed: any character may be part of a password
                    if (SecurePasswordManager.verifyPassword(context, input.toString())) {
                        LockThrottle.reset();
                        dialog.dismiss();
                        report(true);
                    } else {
                        LockThrottle.failed(1);
                        if (!isThrottled()) {
                            Api.toast(activity, context.getString(R.string.wrong_password));
                        }
                    }
                }).show();
    }

    /** @return true, after telling the user, if the next try is not allowed yet */
    private boolean isThrottled() {
        int seconds = LockThrottle.secondsLeft();
        if (seconds > 0) {
            Api.toast(activity, context.getString(R.string.lock_try_later, seconds));
        }
        return seconds > 0;
    }
}
