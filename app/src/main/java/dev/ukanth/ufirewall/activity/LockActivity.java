package dev.ukanth.ufirewall.activity;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import dev.ukanth.ufirewall.util.AppLock;
import dev.ukanth.ufirewall.util.SecurityUtil;
import dev.ukanth.ufirewall.util.ThemeHelper;

/**
 * Covers the app while it is locked and asks for the app lock. Not unlocking closes the app.
 */
public class LockActivity extends AppCompatActivity {

    private SecurityUtil security;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishAffinity();
            }
        });
        security = new SecurityUtil(this);
        security.passCheck(allowed -> {
            if (allowed) {
                AppLock.unlock();
                finish();
            } else {
                finishAffinity();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // unlocked meanwhile in another screen, e.g. one opened from a notification
        if (AppLock.isUnlocked()) {
            finish();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        security.handleActivityResult(requestCode, resultCode);
    }
}
