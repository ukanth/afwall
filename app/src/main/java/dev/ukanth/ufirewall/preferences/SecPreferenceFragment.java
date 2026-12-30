package dev.ukanth.ufirewall.preferences;

import static android.content.Context.FINGERPRINT_SERVICE;
import static android.content.Context.KEYGUARD_SERVICE;
import static haibison.android.lockpattern.LockPatternActivity.ACTION_CREATE_PATTERN;
import static haibison.android.lockpattern.LockPatternActivity.EXTRA_PATTERN;

import android.Manifest;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.content.pm.PackageManager;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Build;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceFragment;
import android.preference.SwitchPreference;
import android.text.InputType;
import android.util.Log;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import com.afollestad.materialdialogs.DialogAction;
import com.afollestad.materialdialogs.MaterialDialog;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.admin.AdminDeviceReceiver;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.LockThrottle;
import dev.ukanth.ufirewall.util.SecurePasswordManager;
import haibison.android.lockpattern.LockPatternActivity;
import haibison.android.lockpattern.utils.AlpSettings;

public class SecPreferenceFragment extends PreferenceFragment implements
        OnSharedPreferenceChangeListener {

    private SwitchPreference enableAdminPref;
    private CheckBoxPreference enableDeviceCheckPref;

    private static final int REQ_CREATE_PATTERN = 9877;

    private static final int REQUEST_CODE_ENABLE_ADMIN = 10237; // identifies

    private ComponentName deviceAdmin;
    private DevicePolicyManager mDPM;

    //private String passOption = "p0";

    public void setupEnableAdmin(Preference pref) {
        if (pref == null) {
            return;
        }
        enableAdminPref = (SwitchPreference) pref;
        // query the actual device admin status from the system
        enableAdminPref.setChecked(mDPM.isAdminActive(deviceAdmin));
    }

    @SuppressLint("NewApi")
    @Override
    public void onCreate(Bundle savedInstanceState) {
        // update settings with actual device admin setting
        mDPM = (DevicePolicyManager) this.getActivity().getSystemService(
                Context.DEVICE_POLICY_SERVICE);
        deviceAdmin = new ComponentName(this.getActivity()
                .getApplicationContext(), AdminDeviceReceiver.class);
        super.onCreate(savedInstanceState);

        // Load the preferences from an XML resource
        addPreferencesFromResource(R.xml.security_preferences);


        //backward compatibility
        preSelectListForBackward();

        setupDeviceSecurityCheck(findPreference("enableDeviceCheck"));
        setupEnableAdmin(findPreference("enableAdmin"));

        findPreference("passSetting").setOnPreferenceChangeListener((pref, value) -> {
            changeLock((String) value);
            return false; // saved by lockChanged()
        });
        enableDeviceCheckPref.setOnPreferenceChangeListener((pref, value) -> {
            confirmLock(() -> {
                if ((Boolean) value) {
                    lockChanged("p0"); // replaces the other locks
                }
                enableDeviceCheckPref.setChecked((Boolean) value);
            });
            return false;
        });
        updatePatternFeatures();

        // Hide Fingerprint option if device not support it.
        if (!canUserFingerPrint() && !G.protectionLevel().equals("p3")) {
            ListPreference itemList = (ListPreference) findPreference("passSetting");
            itemList.setEntries(new String[]{
                    getString(R.string.pref_none),
                    getString(R.string.pref_password),
                    getString(R.string.pref_pattern),
            });
            itemList.setEntryValues(new String[]{
                    "p0", "p1", "p2"
            });
        }
    }

    private void setupDeviceSecurityCheck(Preference pref) {
        PreferenceCategory mCategory = (PreferenceCategory) findPreference("securitySetting");
        enableDeviceCheckPref = (CheckBoxPreference) pref;
        if (Build.VERSION.SDK_INT >= 21) {
            //only for donate version
            if ((G.isDoKey(getActivity()) || G.isDonate())) {
                Context context = getActivity();
                if (context != null) {
                    KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(KEYGUARD_SERVICE);
                    //enable only when keyguard has set
                    if (keyguardManager.isKeyguardSecure()) {
                        enableDeviceCheckPref.setEnabled(true);
                    } else {
                        // keeps its value: in use again once the phone has a screen lock
                        enableDeviceCheckPref.setEnabled(false);
                    }
                }
            } else {
                enableDeviceCheckPref.setEnabled(false);
                enableDeviceCheckPref.setChecked(false);
            }
        } else {
            //remove this option for older devices
            mCategory.removePreference(enableDeviceCheckPref);
        }
    }


    private void preSelectListForBackward() {

        final ListPreference itemList = (ListPreference) findPreference("passSetting");
        //remove other option
        if (Build.VERSION.SDK_INT < 21) {
            itemList.setEntries(itemList.getEntries());
            itemList.setEntryValues(itemList.getEntryValues());
        }
        if (itemList != null) {
            switch (G.protectionLevel()) {
                case "p0":
                    itemList.setValueIndex(0);
                    break;
                case "p1":
                    itemList.setValueIndex(1);
                    break;
                case "p2":
                    itemList.setValueIndex(2);
                    break;
                case "p3":
                    itemList.setValueIndex(3);
                    break;
                case "Disable":
                    itemList.setValueIndex(0);
                    break;
                default:
                    itemList.setValueIndex(0);
                    break;
            }
        }
    }


    /**
     * Another lock was picked. The current one is asked first, and stays on until the new one has
     * been set up: cancelling at any point changes nothing.
     */
    private void changeLock(String level) {
        if (level.equals("p0") && G.protectionLevel().equals("p0")) {
            return;
        }
        confirmLock(() -> {
            switch (level) {
                case "p0":
                    lockChanged("p0");
                    break;
                case "p1":
                    showPasswordActivity();
                    break;
                case "p2":
                    showPatternActivity();
                    break;
                case "p3":
                    checkFingerprintDeviceSupport();
                    break;
            }
        });
    }

    private void confirmLock(Runnable confirmed) {
        ((PreferencesActivity) getActivity()).confirmLock(allowed -> {
            if (allowed && isAdded()) {
                confirmed.run();
            }
        });
    }

    /**
     * Switch to a lock that is ready to use, and drop what was saved for the others.
     */
    private void lockChanged(String level) {
        if (!level.equals("p1")) {
            SecurePasswordManager.clearPassword();
        }
        if (!level.equals("p2")) {
            G.sPrefs.edit().putString("LockPassword", "").apply();
        }
        G.isFingerprintEnabled(level.equals("p3"));
        if (!level.equals("p0")) {
            enableDeviceCheckPref.setChecked(false);
        }
        ((ListPreference) findPreference("passSetting")).setValue(level);
        LockThrottle.reset();
        updatePatternFeatures();
    }

    private void updatePatternFeatures() {
        boolean pattern = G.protectionLevel().equals("p2");
        findPreference("patternMax").setEnabled(pattern);
        findPreference("stealthMode").setEnabled(pattern);
    }

    /**
     * Display Password dialog
     */
    private void showPasswordActivity() {

        final MaterialDialog.Builder builder = new MaterialDialog.Builder(getActivity());
        //you should edit this to fit your needs
        builder.title(getString(R.string.pass_titleset));

        final EditText firstPass = new EditText(getActivity());
        firstPass.setHint(getString(R.string.enterpass));//optional
        final EditText secondPass = new EditText(getActivity());
        secondPass.setHint(getString(R.string.reenterpass));//optional

        //in my example i use TYPE_CLASS_NUMBER for input only numbers
        firstPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secondPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout lay = new LinearLayout(getActivity());
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.addView(firstPass);
        lay.addView(secondPass);
        builder.customView(lay, false);
        builder.autoDismiss(false);
        builder.positiveText(R.string.set_password);
        builder.negativeText(R.string.Cancel);


        builder.onPositive(new MaterialDialog.SingleButtonCallback() {
            @Override
            public void onClick(@NonNull MaterialDialog dialog, @NonNull DialogAction which) {
                //get the two inputs
                String password = firstPass.getText().toString();
                if (password.isEmpty()) {
                    Api.toast(getActivity(), getString(R.string.lock_password_required));
                } else if (!password.equals(secondPass.getText().toString())) {
                    Api.toast(getActivity(), getString(R.string.settings_pwd_not_equal));
                } else {
                    if (SecurePasswordManager.storePassword(password)) {
                        lockChanged("p1");
                        Api.toast(getActivity(), getString(R.string.passdefined));
                    } else {
                        Api.toast(getActivity(), getString(R.string.lock_not_saved));
                    }
                    dialog.dismiss();
                }
            }
        });

        builder.onNegative((dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void showPatternActivity() {
        Intent intent = new Intent(ACTION_CREATE_PATTERN, null, getActivity(), LockPatternActivity.class);
        startActivityForResult(intent, REQ_CREATE_PATTERN);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences,
                                          String key) {

        if (key.equals("enableAdmin")) {
            boolean value = G.enableAdmin();
            if (value) {
                Log.d("Device Admin Active ?", mDPM.isAdminActive(deviceAdmin) + "");
                if (!mDPM.isAdminActive(deviceAdmin)) {
                    // Launch the activity to have the user enable our admin.
                    Intent intent = new Intent(
                            DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                    intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                            deviceAdmin);
                    intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            getString(R.string.device_admin_desc));
                    startActivityForResult(intent, REQUEST_CODE_ENABLE_ADMIN);
                }
            } else {
                if (mDPM.isAdminActive(deviceAdmin)) {
                    mDPM.removeActiveAdmin(deviceAdmin);
                    Api.toast(this.getActivity().getApplicationContext(),
                            getString(R.string.device_admin_disabled), Toast.LENGTH_LONG);
                }
            }
        }
        if (key.equals("stealthMode")) {
            AlpSettings.Display.setStealthMode(this.getActivity().getApplicationContext(),
                    G.enableStealthPattern());
        }
    }


    @TargetApi(Build.VERSION_CODES.M)
    private boolean canUserFingerPrint() {
        try {
            Context context = getActivity();
            if (context == null) {
                return false;
            }
            KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(KEYGUARD_SERVICE);
            FingerprintManager fingerprintManager = (FingerprintManager) context.getSystemService(FINGERPRINT_SERVICE);

            return fingerprintManager.isHardwareDetected() &&
                    ActivityCompat.checkSelfPermission(context, Manifest.permission.USE_FINGERPRINT) == PackageManager.PERMISSION_GRANTED &&
                    fingerprintManager.hasEnrolledFingerprints() &&
                    keyguardManager.isKeyguardSecure();
        } catch (Exception e) {
            return false;
        }

    }

    @TargetApi(Build.VERSION_CODES.M)
    private void checkFingerprintDeviceSupport() {
        // Initializing both Android Keyguard Manager and Fingerprint Manager
        Context context = getActivity();
        if (context == null) {
            return;
        }
        KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(KEYGUARD_SERVICE);
        FingerprintManager fingerprintManager = (FingerprintManager) context.getSystemService(FINGERPRINT_SERVICE);

        // Check whether the device has a Fingerprint sensor.
        if (!fingerprintManager.isHardwareDetected()) {
            Api.toast(context, getString(R.string.device_with_no_fingerprint_sensor));
        } else {
            // Checks whether fingerprint permission is set on manifest
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.USE_FINGERPRINT) != PackageManager.PERMISSION_GRANTED) {
                Api.toast(context, getString(R.string.fingerprint_permission_manifest_missing));
            } else {
                // Check whether at least one fingerprint is registered
                if (!fingerprintManager.hasEnrolledFingerprints()) {
                    Api.toast(context, getString(R.string.register_at_least_one_fingerprint));
                } else {
                    // Checks whether lock screen security is enabled or not
                    if (!keyguardManager.isKeyguardSecure()) {
                        Api.toast(context, getString(R.string.lock_screen_not_enabled));
                    } else {
                        lockChanged("p3");
                        Api.toast(context, getString(R.string.fingerprint_enabled_successfully));
                        return;
                    }
                }
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        getPreferenceManager().getSharedPreferences()
                .registerOnSharedPreferenceChangeListener(this);

    }

    @Override
    public void onPause() {
        getPreferenceManager().getSharedPreferences()
                .unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        enableAdminPref = null;
        enableDeviceCheckPref = null;
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (!isAdded()) return;
        setupEnableAdmin(findPreference("enableAdmin"));
        switch (requestCode) {
            case REQ_CREATE_PATTERN: {
                handleCreatePatternResult(resultCode, data);
                break;
            }
        }
    }

    private void handleCreatePatternResult(int resultCode, Intent data) {
        char[] pattern = resultCode == Activity.RESULT_OK && data != null
                ? data.getCharArrayExtra(EXTRA_PATTERN) : null;
        if (pattern != null && pattern.length > 0) {
            G.sPrefs.edit().putString("LockPassword", new String(pattern)).apply();
            lockChanged("p2");
        }
    }
}
