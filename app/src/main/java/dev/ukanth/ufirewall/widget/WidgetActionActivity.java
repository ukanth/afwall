package dev.ukanth.ufirewall.widget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.appcompat.widget.SwitchCompat;

import com.afollestad.materialdialogs.MaterialDialog;

import java.util.ArrayList;
import java.util.List;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.MainActivity;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.profiles.ProfileData;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.util.FirewallActions;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.Notifications;
import dev.ukanth.ufirewall.util.SecurityUtil;

/**
 * Firewall actions started outside the app (status widget, quick settings tile, notification
 * actions), after the same checks as in the app: the "confirm before disabling" setting and the
 * app lock. Shows nothing unless there is something to ask.
 * <ul>
 * <li>toggle: enable / disable the firewall</li>
 * <li>profile: pick a profile to switch to</li>
 * <li>panel: firewall switch and profiles in one popup</li>
 * <li>app: allow or block a (newly installed) app</li>
 * </ul>
 * Not exported: only our own PendingIntents can start it (the toggle used to be an exported
 * broadcast that any app could send).
 */
public class WidgetActionActivity extends Activity {

    public static final String EXTRA_ACTION = "dev.ukanth.ufirewall.widget.ACTION";
    public static final String ACTION_TOGGLE = "toggle";
    public static final String ACTION_PROFILE = "profile";
    public static final String ACTION_APP = "app";
    public static final String ACTION_PANEL = "panel";
    private static final String EXTRA_UID = "uid";
    private static final String EXTRA_PACKAGE = "package";
    private static final String EXTRA_LABEL = "label";
    private static final String EXTRA_ALLOW = "allow";

    private SecurityUtil security;

    public static Intent toggleIntent(Context ctx) {
        return base(ctx, ACTION_TOGGLE);
    }

    public static Intent profileIntent(Context ctx) {
        return base(ctx, ACTION_PROFILE);
    }

    public static Intent panelIntent(Context ctx) {
        return base(ctx, ACTION_PANEL);
    }

    public static Intent appRuleIntent(Context ctx, int uid, String pkg, String label, boolean allow) {
        return base(ctx, ACTION_APP)
                .putExtra(EXTRA_UID, uid)
                .putExtra(EXTRA_PACKAGE, pkg)
                .putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_ALLOW, allow);
    }

    private static Intent base(Context ctx, String action) {
        return new Intent(ctx, WidgetActionActivity.class)
                .putExtra(EXTRA_ACTION, action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            // recreated (e.g. rotated) while asking: the prompt is gone, let the user tap again
            finish();
            return;
        }
        security = new SecurityUtil(this);
        String action = getIntent().getStringExtra(EXTRA_ACTION);
        if (ACTION_PROFILE.equals(action)) {
            pickProfile();
        } else if (ACTION_PANEL.equals(action)) {
            showPanel();
        } else if (ACTION_APP.equals(action)) {
            final Intent in = getIntent();
            checkLockThenRun(() -> setAppAccess(in.getIntExtra(EXTRA_UID, -1), in.getStringExtra(EXTRA_PACKAGE),
                    in.getStringExtra(EXTRA_LABEL), in.getBooleanExtra(EXTRA_ALLOW, false)));
        } else {
            toggle();
        }
    }

    /** in the app's theme; this activity itself has to stay transparent */
    private MaterialDialog.Builder dialog() {
        return new MaterialDialog.Builder(new ContextThemeWrapper(this, G.getSelectedThemeStyle(this)));
    }

    // ---- panel ----

    private void showPanel() {
        MaterialDialog dialog = dialog()
                .title(R.string.app_name)
                .iconRes(Api.isEnabled(this) ? R.drawable.widget_on : R.drawable.widget_off)
                .maxIconSizeRes(R.dimen.panel_icon_size)
                .customView(R.layout.panel_view, true)
                .negativeText(R.string.close)
                .neutralText(R.string.panel_open_app)
                .onNegative((d, which) -> finish())
                .onNeutral((d, which) -> {
                    startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    finish();
                })
                .cancelListener(d -> finish())
                .build();
        View view = dialog.getCustomView();

        SwitchCompat firewall = view.findViewById(R.id.panel_firewall);
        firewall.setText(Api.isEnabled(this) ? R.string.active : R.string.inactive);
        firewall.setChecked(Api.isEnabled(this));
        firewall.setOnCheckedChangeListener((button, checked) -> {
            dialog.dismiss();
            toggle();
        });

        RadioGroup group = view.findViewById(R.id.panel_profiles);
        if (G.enableMultiProfile()) {
            List<String> names = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            listProfiles(names, ids);
            for (int i = 0; i < ids.size(); i++) {
                RadioButton button = new RadioButton(group.getContext());
                button.setId(View.generateViewId());
                button.setText(names.get(i));
                button.setMinHeight(getResources().getDimensionPixelSize(R.dimen.panel_row_height));
                group.addView(button, new RadioGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                String identifier = ids.get(i);
                if (identifier.equals(G.storedProfile())) {
                    group.check(button.getId());
                }
                button.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (identifier.equals(G.storedProfile())) {
                        finish();
                    } else {
                        switchProfile(identifier);
                    }
                });
            }
        } else {
            view.findViewById(R.id.panel_profile_title).setVisibility(View.GONE);
            group.setVisibility(View.GONE);
        }
        dialog.show();
    }

    // ---- enable / disable ----

    private void toggle() {
        final boolean enable = !Api.isEnabled(this);
        // the app lock is a confirmation too: don't ask twice
        if (!enable && G.enableConfirm() && SecurityUtil.activeLock(this) == SecurityUtil.Lock.NONE) {
            dialog()
                    .title(R.string.confirmMsg)
                    .cancelable(false)
                    .positiveText(R.string.Yes)
                    .negativeText(R.string.No)
                    .onPositive((dialog, which) -> {
                        dialog.dismiss();
                        checkLockThenRun(() -> setEnabled(false));
                    })
                    .onNegative((dialog, which) -> {
                        dialog.dismiss();
                        finish();
                    })
                    .show();
        } else {
            checkLockThenRun(() -> setEnabled(enable));
        }
    }

    private void setEnabled(boolean enable) {
        final Context app = getApplicationContext();
        StatusWidget.showPending(app, enable);
        FirewallActions.setEnabled(app, enable, true, ok -> StatusWidget.showResult(app, ok));
    }

    // ---- profile switch ----

    private void pickProfile() {
        final List<String> names = new ArrayList<>();
        final List<String> ids = new ArrayList<>();
        listProfiles(names, ids);
        // mark the active profile
        int current = ids.indexOf(G.storedProfile());
        if (current >= 0) {
            names.set(current, names.get(current) + " ✓");
        }
        dialog()
                .title(R.string.notif_action_profile)
                .items(names)
                .itemsCallback((dialog, view, which, text) -> switchProfile(ids.get(which)))
                .negativeText(R.string.Cancel)
                .onNegative((dialog, which) -> finish())
                .cancelListener(dialog -> finish())
                .show();
    }

    private void listProfiles(List<String> names, List<String> ids) {
        names.add(ProfileHelper.displayName(this, Api.DEFAULT_PREFS_NAME));
        ids.add(Api.DEFAULT_PREFS_NAME);
        for (ProfileData data : ProfileHelper.getProfiles()) {
            names.add(data.getName());
            ids.add(data.getIdentifier());
        }
    }

    private void switchProfile(String identifier) {
        checkLockThenRun(() -> {
            FirewallActions.switchProfile(getApplicationContext(), identifier, true, null);
            Notifications.refreshStatus(getApplicationContext());
        });
    }

    // ---- allow / block an app ----

    private void setAppAccess(int uid, String pkg, String label, boolean allow) {
        if (uid < 0) {
            return;
        }
        Context app = getApplicationContext();
        FirewallActions.setAppAccess(app, uid, allow);
        Notifications.cancelNewApp(app, uid, pkg);
        Api.toast(app, getString(allow ? R.string.notif_app_allowed : R.string.notif_app_blocked,
                label != null ? label : pkg));
    }

    private void checkLockThenRun(Runnable action) {
        security.passCheck(allowed -> {
            if (allowed) {
                action.run();
            }
            finish();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (security != null) {
            security.handleActivityResult(requestCode, resultCode);
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, 0);
    }
}
