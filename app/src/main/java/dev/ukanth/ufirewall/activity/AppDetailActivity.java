package dev.ukanth.ufirewall.activity;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.Api.PackageInfoData;
import dev.ukanth.ufirewall.MainActivity;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.customrules.CustomRule;
import dev.ukanth.ufirewall.log.LogHistory;
import dev.ukanth.ufirewall.log.LogHistoryBuckets;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.service.LogService;
import dev.ukanth.ufirewall.service.RootCommand;
import dev.ukanth.ufirewall.util.AppIcons;
import dev.ukanth.ufirewall.util.AppInsight;
import dev.ukanth.ufirewall.util.AppRuleHelper;
import dev.ukanth.ufirewall.util.BarsView;
import dev.ukanth.ufirewall.util.DataUsage;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.ThemeHelper;

/**
 * One app of the main list: its access per network, data used, blocked connections and direct
 * rules. The access switches change the main list's selection, like its check boxes; it is saved
 * or applied there.
 */
public class AppDetailActivity extends AppCompatActivity {

    public static final String EXTRA_UID = "uid";

    private static final int MAX_TARGETS = 5;

    private static final int LAN = 0;
    private static final int WIFI = 1;
    private static final int MOBILE = 2;
    private static final int ROAMING = 3;
    private static final int VPN = 4;
    private static final int TETHER = 5;
    private static final int TOR = 6;

    private PackageInfoData app;
    // the entry "any app", which decides for all apps where it is selected
    private PackageInfoData anyApp;
    private String profile;
    private int usageDays = 30;
    private int usageRequest;
    // null: not loaded yet
    private Runnable showUsageAgain;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeHelper.applyTheme(this);
        setContentView(R.layout.app_detail);
        setTitle(R.string.app_details_title);
        Toolbar toolbar = findViewById(R.id.app_toolbar);
        setSupportActionBar(toolbar);
        ThemeHelper.apply(this);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setHomeButtonEnabled(true);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        int uid = getIntent().getIntExtra(EXTRA_UID, Integer.MIN_VALUE);
        app = find(uid);
        if (app == null) {
            finish(); // the process was restarted meanwhile: the app list has to load first
            return;
        }
        anyApp = uid == Api.SPECIAL_UID_ANY ? null : find(Api.SPECIAL_UID_ANY);
        profile = G.storedProfile();

        styleCards();
        showHeader();
        setUpUsagePeriod();
        setUpAlerts();

        findViewById(R.id.app_open_log).setOnClickListener(v ->
                startActivity(new Intent(this, LogDetailActivity.class).putExtra("DATA", app.uid)));
        findViewById(R.id.app_rules_open).setOnClickListener(v -> openRules(null));
        findViewById(R.id.app_log_on).setOnClickListener(v -> turnOnLog());
        View settings = findViewById(R.id.app_settings);
        settings.setVisibility(isSpecial() ? View.GONE : View.VISIBLE);
        settings.setOnClickListener(v -> Api.showInstalledAppDetails(this, app.pkgName));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (app == null || isFinishing()) {
            return;
        }
        if (!isCurrent()) {
            finish();
            return;
        }
        showAccess();
        showRules();
        showAlerts();
        refresh();
    }

    private static PackageInfoData find(int uid) {
        List<PackageInfoData> apps = Api.applications;
        if (apps != null) {
            synchronized (apps) {
                for (PackageInfoData data : apps) {
                    if (data != null && data.uid == uid) {
                        return data;
                    }
                }
            }
        }
        return null;
    }

    /** @return false if the profile was switched or the app list loaded again (tile, widget) */
    private boolean isCurrent() {
        return TextUtils.equals(profile, G.storedProfile()) && find(app.uid) == app;
    }

    private boolean isSpecial() {
        return app.pkgName == null || app.pkgName.startsWith("dev.afwall.special.");
    }

    // ---- looks ----

    private void styleCards() {
        int[] cards = {R.id.card_shared, R.id.card_access, R.id.card_usage, R.id.card_blocked,
                R.id.card_rules, R.id.card_more};
        for (int id : cards) {
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dp(10));
            background.setColor(ThemeHelper.cardColor(this));
            if (ThemeHelper.isHighContrast(this)) {
                background.setStroke((int) dp(1), G.textPrimaryColor(this));
            }
            findViewById(id).setBackground(background);
        }
        for (int id : new int[]{R.id.app_open_log, R.id.app_rules_open}) {
            ((TextView) findViewById(id)).setTextColor(ThemeHelper.linkColor(this));
        }
        ((TextView) findViewById(R.id.app_settings)).setCompoundDrawableTintList(
                ColorStateList.valueOf(G.textPrimaryColor(this)));
        for (int id : new int[]{R.id.app_usage_wifi_bar, R.id.app_usage_wifi_key}) {
            findViewById(id).setBackgroundColor(ThemeHelper.wifiColor(this));
        }
        for (int id : new int[]{R.id.app_usage_mobile_bar, R.id.app_usage_mobile_key}) {
            findViewById(id).setBackgroundColor(ThemeHelper.mobileColor(this));
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private void setText(int id, CharSequence text) {
        ((TextView) findViewById(id)).setText(text);
    }

    /** @param text null: hidden */
    private void setNote(int id, CharSequence text) {
        TextView view = findViewById(id);
        view.setText(text);
        view.setVisibility(text != null ? View.VISIBLE : View.GONE);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    // ---- header ----

    private void showHeader() {
        AppIcons.showAsBackground(this, app.uid, findViewById(R.id.app_icon));
        List<String> names = new ArrayList<>(app.names);
        setText(R.id.app_title, names.isEmpty() ? app.pkgName : names.get(0));
        setNote(R.id.app_package, isSpecial() ? null : app.pkgName);
        String uidText = G.enableMultiProfile()
                ? getString(R.string.app_details_uid_profile, app.uid, ProfileHelper.displayName(this, profile))
                : getString(R.string.app_details_uid, app.uid);
        setNote(R.id.app_uid, app.uid >= 0 || G.enableMultiProfile() ? uidText : null);
        if (names.size() > 1) {
            show(R.id.card_shared, true);
            setText(R.id.app_shared, getString(R.string.app_shared_text,
                    TextUtils.join(", ", names.subList(1, names.size()))));
        }
    }

    // ---- access ----

    private List<Integer> columns() {
        List<Integer> columns = new ArrayList<>();
        if (G.enableLAN()) {
            columns.add(LAN);
        }
        columns.add(WIFI);
        if (Api.isMobileNetworkSupported(this)) {
            columns.add(MOBILE);
        }
        if (G.enableRoam()) {
            columns.add(ROAMING);
        }
        if (G.enableVPN()) {
            columns.add(VPN);
        }
        if (G.enableTether()) {
            columns.add(TETHER);
        }
        if (G.enableTor()) {
            columns.add(TOR);
        }
        return columns;
    }

    private static boolean isSelected(PackageInfoData data, int column) {
        switch (column) {
            case LAN: return data.selected_lan;
            case WIFI: return data.selected_wifi;
            case MOBILE: return data.selected_3g;
            case ROAMING: return data.selected_roam;
            case VPN: return data.selected_vpn;
            case TETHER: return data.selected_tether;
            default: return data.selected_tor;
        }
    }

    private static void select(PackageInfoData data, int column, boolean selected) {
        switch (column) {
            case LAN: data.selected_lan = selected; break;
            case WIFI: data.selected_wifi = selected; break;
            case MOBILE: data.selected_3g = selected; break;
            case ROAMING: data.selected_roam = selected; break;
            case VPN: data.selected_vpn = selected; break;
            case TETHER: data.selected_tether = selected; break;
            default: data.selected_tor = selected; break;
        }
    }

    private static int columnName(int column) {
        switch (column) {
            case LAN: return R.string.lan;
            case WIFI: return R.string.wifi;
            case MOBILE: return R.string.mobile_data;
            case ROAMING: return R.string.help_roaming;
            case VPN: return R.string.vpn;
            case TETHER: return R.string.tether;
            default: return R.string.tor;
        }
    }

    private static int columnIcon(int column) {
        switch (column) {
            case LAN: return R.drawable.ic_lan;
            case WIFI: return R.drawable.ic_wifi;
            case MOBILE: return R.drawable.ic_mobiledata;
            case ROAMING: return R.drawable.ic_roam;
            case VPN: return R.drawable.ic_vpn;
            case TETHER: return R.drawable.ic_tether;
            default: return R.drawable.ic_tor;
        }
    }

    /** In the block list mode, a selected app is blocked. */
    private static boolean isAllowList() {
        return Api.MODE_WHITELIST.equals(G.pPrefs.getString(Api.PREF_MODE, Api.MODE_WHITELIST));
    }

    private boolean decidedByAnyApp(int column) {
        return anyApp != null && isSelected(anyApp, column);
    }

    private boolean isBlockedEverywhere() {
        for (int column : columns()) {
            if ((isSelected(app, column) || decidedByAnyApp(column)) == isAllowList()) {
                return false;
            }
        }
        return true;
    }

    private void showAccess() {
        LinearLayout list = findViewById(R.id.app_access);
        list.removeAllViews();
        for (int column : columns()) {
            View row = LayoutInflater.from(this).inflate(R.layout.app_detail_access, list, false);
            ImageView icon = row.findViewById(R.id.access_icon);
            icon.setImageResource(columnIcon(column));
            icon.setImageTintList(ColorStateList.valueOf(G.textPrimaryColor(this)));
            TextView name = row.findViewById(R.id.access_name);
            name.setText(columnName(column));
            name.setTextColor(G.textPrimaryColor(this));
            TextView state = row.findViewById(R.id.access_state);
            SwitchCompat toggle = row.findViewById(R.id.access_switch);
            toggle.setContentDescription(getString(columnName(column)));
            toggle.setChecked(isSelected(app, column) == isAllowList());
            showState(state, column);
            toggle.setOnCheckedChangeListener((button, allowed) -> {
                if (!isCurrent()) {
                    finish();
                    return;
                }
                select(app, column, allowed == isAllowList());
                MainActivity.addToQueue(app);
                showState(state, column);
                showAccessNote();
                if (showUsageAgain != null) {
                    showUsageAgain.run(); // its text depends on the access
                }
            });
            row.setOnClickListener(v -> toggle.toggle());
            list.addView(row);
        }
        showAccessNote();
    }

    private void showState(TextView state, int column) {
        boolean any = decidedByAnyApp(column);
        boolean allowed = (any || isSelected(app, column)) == isAllowList();
        state.setText(any
                ? (allowed ? R.string.app_access_any_allowed : R.string.app_access_any_blocked)
                : (allowed ? R.string.app_access_allowed : R.string.app_access_blocked));
        state.setTextColor(allowed ? ThemeHelper.allowedColor(this) : ThemeHelper.blockedColor(this));
    }

    private void showAccessNote() {
        setNote(R.id.app_access_note, MainActivity.dirty ? getString(R.string.app_access_not_applied)
                : !Api.isEnabled(this) ? getString(R.string.app_access_firewall_off) : null);
    }

    // ---- data used and blocked connections ----

    private void setUpUsagePeriod() {
        show(R.id.card_usage, app.uid >= 0);
        ((RadioGroup) findViewById(R.id.app_usage_period)).setOnCheckedChangeListener((group, id) -> {
            usageDays = id == R.id.app_usage_today ? 1 : id == R.id.app_usage_7 ? 7 : 30;
            int request = ++usageRequest;
            AppInsight.loadUsage(app.uid, usageDays, insight -> {
                if (request == usageRequest && !isDestroyed()) {
                    showUsage(insight.usage);
                }
            });
        });
        show(R.id.app_usage_split, false);
        setText(R.id.app_usage_note, getString(R.string.app_usage_loading));
    }

    private void refresh() {
        int request = ++usageRequest;
        AppInsight.load(this, app.uid, usageDays, insight -> {
            if (isDestroyed()) {
                return;
            }
            if (request == usageRequest) {
                showUsage(insight.usage);
            }
            showBlocked(insight.blocked);
        });
    }

    private void showUsage(DataUsage.Usage usage) {
        showUsageAgain = () -> showUsage(usage);
        boolean some = usage != null && usage.total() > 0;
        setNote(R.id.app_usage_total, usage == null ? null : Formatter.formatFileSize(this, usage.total()));
        show(R.id.app_usage_split, some);
        if (some) {
            setText(R.id.app_usage_wifi, Formatter.formatFileSize(this, usage.wifi));
            setText(R.id.app_usage_mobile, Formatter.formatFileSize(this, usage.mobile));
            setSplit(findViewById(R.id.app_usage_wifi_bar), findViewById(R.id.app_usage_mobile_bar), usage);
            setText(R.id.app_usage_note, getString(R.string.app_usage_background,
                    Formatter.formatFileSize(this, usage.background)));
        } else {
            setText(R.id.app_usage_note, getString(usage == null ? R.string.app_usage_unavailable
                    : isBlockedEverywhere() ? R.string.app_usage_none_blocked : R.string.app_usage_none));
        }
    }

    /** Widths of the Wi-Fi and mobile parts of a bar. */
    public static void setSplit(View wifi, View mobile, DataUsage.Usage usage) {
        float share = usage != null && usage.total() > 0 ? (float) usage.wifi / usage.total() : 0;
        float rest = usage != null && usage.total() > 0 ? 1 - share : 0;
        ((LinearLayout.LayoutParams) wifi.getLayoutParams()).weight = share;
        ((LinearLayout.LayoutParams) mobile.getLayoutParams()).weight = rest;
        wifi.requestLayout();
        mobile.requestLayout();
    }

    private void showBlocked(LogHistory.Summary blocked) {
        boolean logging = G.enableLogService();
        boolean some = blocked.total > 0;
        BarsView bars = findViewById(R.id.app_blocked_bars);
        bars.setVisibility(some ? View.VISIBLE : View.GONE);
        if (some) {
            String[] days = new String[blocked.days.length];
            List<String> spoken = new ArrayList<>();
            SimpleDateFormat weekday = new SimpleDateFormat("EEE", Locale.getDefault());
            for (int i = 0; i < days.length; i++) {
                days[i] = weekday.format(new Date(blocked.dayStarts[i]));
                spoken.add(getString(R.string.app_blocked_day, days[i], blocked.days[i]));
            }
            bars.show(blocked.days, days, ThemeHelper.blockedColor(this), G.textPrimaryColor(this));
            bars.setContentDescription(TextUtils.join(", ", spoken));
        }
        showTargets(blocked);
        setNote(R.id.app_blocked_note, !logging ? getString(R.string.app_blocked_log_off)
                : LogHistory.get(this).days() <= 0 ? getString(R.string.app_blocked_history_off)
                : !some ? getString(R.string.app_blocked_nothing) : null);
        show(R.id.app_log_on, !logging);
    }

    private void showTargets(LogHistory.Summary blocked) {
        LinearLayout list = findViewById(R.id.app_blocked_targets);
        list.removeAllViews();
        for (LogHistory.Target target : blocked.targets.subList(0, Math.min(MAX_TARGETS, blocked.targets.size()))) {
            View row = LayoutInflater.from(this).inflate(R.layout.app_detail_target, list, false);
            colorTexts(row);
            ((TextView) row.findViewById(R.id.target_address)).setText(target.address);
            ((TextView) row.findViewById(R.id.target_detail)).setText(AppInsight.describe(this, target));
            ((TextView) row.findViewById(R.id.target_count)).setText(String.valueOf(target.count));
            TextView add = row.findViewById(R.id.target_add_rule);
            add.setTextColor(ThemeHelper.linkColor(this));
            add.setVisibility(canHaveRules() && AppRuleHelper.isValidDestination(target.address)
                    ? View.VISIBLE : View.GONE);
            add.setContentDescription(getString(R.string.direct_rules_add_rule) + ", " + target.address);
            add.setOnClickListener(v -> openRules(target));
            list.addView(row);
        }
    }

    private void colorTexts(View view) {
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(G.textPrimaryColor(this));
        } else if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                colorTexts(((ViewGroup) view).getChildAt(i));
            }
        }
    }

    /** Like the setting in Preferences. */
    private void turnOnLog() {
        if (G.logTarget().isEmpty()) {
            Api.toast(this, getString(R.string.log_service_select));
            return;
        }
        G.enableLogService(true);
        Context ctx = getApplicationContext();
        Api.toast(this, getString(R.string.log_service_start));
        Api.updateLogRules(ctx, new RootCommand().setCallback(new RootCommand.Callback() {
            @Override
            public void cbFunc(RootCommand state) {
                LogService.ensureRunning(ctx);
            }
        }));
        showAlerts();
        refresh();
    }

    // ---- direct rules ----

    private boolean canHaveRules() {
        return G.enableCustomRules() && AppRuleHelper.supportsUid(app.uid);
    }

    private void showRules() {
        show(R.id.card_rules, canHaveRules());
        if (!canHaveRules()) {
            return;
        }
        LinearLayout list = findViewById(R.id.app_rules);
        list.removeAllViews();
        List<CustomRule> rules = AppRuleHelper.getRulesForUid(app.uid);
        for (CustomRule rule : rules) {
            AppRuleHelper.ParsedRule parsed = AppRuleHelper.parseRuleName(rule.getName());
            if (parsed == null) {
                continue;
            }
            String text = getString(parsed.isBlock() ? R.string.direct_rules_block : R.string.direct_rules_allow)
                    + " · " + AppRulesActivity.summary(this, parsed)
                    + " · " + AppRulesActivity.networkLabel(this, parsed.network);
            if (!rule.isActive()) {
                text += " · " + getString(R.string.app_rule_off);
            }
            addRuleText(list, text);
        }
        if (list.getChildCount() == 0) {
            addRuleText(list, getString(R.string.app_rules_none));
        }
        setText(R.id.app_rules_open, getString(rules.isEmpty()
                ? R.string.direct_rules_add_rule : R.string.app_rules_manage));
    }

    private void addRuleText(LinearLayout list, String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(G.textPrimaryColor(this));
        view.setPadding(0, 0, 0, (int) dp(8));
        list.addView(view);
    }

    /** @param target fill in a rule for it; null: only open the rules */
    private void openRules(LogHistory.Target target) {
        Intent intent = new Intent(this, AppRulesActivity.class)
                .putExtra(AppRulesActivity.EXTRA_UID, app.uid)
                .putExtra(AppRulesActivity.EXTRA_PACKAGE, app.pkgName)
                .putExtra(AppRulesActivity.EXTRA_LABEL, app.toString().trim());
        if (target != null) {
            intent.putExtra(AppRulesActivity.EXTRA_DESTINATION, target.address);
            boolean tcp = target.proto == LogHistoryBuckets.PROTO_TCP;
            if (tcp || target.proto == LogHistoryBuckets.PROTO_UDP) {
                intent.putExtra(AppRulesActivity.EXTRA_PROTOCOL, tcp ? "tcp" : "udp");
                if (target.port > 0) {
                    intent.putExtra(AppRulesActivity.EXTRA_PORT, String.valueOf(target.port));
                }
            }
        }
        startActivity(intent);
    }

    // ---- notifications ----

    private void setUpAlerts() {
        SwitchCompat alerts = findViewById(R.id.app_alerts);
        findViewById(R.id.app_alerts_row).setOnClickListener(v -> {
            if (alerts.isEnabled()) {
                alerts.toggle();
            }
        });
    }

    private final CompoundButton.OnCheckedChangeListener alertsListener =
            (button, on) -> G.setBlockedAlerts(getApplicationContext(), app.uid, on);

    private void showAlerts() {
        SwitchCompat alerts = findViewById(R.id.app_alerts);
        alerts.setOnCheckedChangeListener(null);
        alerts.setChecked(G.canShow(app.uid));
        alerts.setOnCheckedChangeListener(alertsListener);
        boolean logging = G.enableLogService();
        alerts.setEnabled(logging && G.notifyBlocked());
        setNote(R.id.app_alerts_note, !logging ? getString(R.string.app_alerts_needs_log)
                : !G.notifyBlocked() ? getString(R.string.app_alerts_all_off) : null);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
