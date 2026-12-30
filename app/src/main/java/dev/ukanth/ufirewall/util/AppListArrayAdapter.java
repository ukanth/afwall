package dev.ukanth.ufirewall.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;


import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.Api.PackageInfoData;
import dev.ukanth.ufirewall.MainActivity;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.activity.AppDetailActivity;
import dev.ukanth.ufirewall.activity.AppRulesActivity;
import dev.ukanth.ufirewall.activity.LogDetailActivity;
import dev.ukanth.ufirewall.log.LogHistory;

import android.graphics.Color;
import android.content.res.ColorStateList;
import androidx.core.widget.CompoundButtonCompat;

public class AppListArrayAdapter extends ArrayAdapter<PackageInfoData> {

    public static final String TAG = "AFWall";
    private final Context context;
    private final List<PackageInfoData> listApps;

    private final Activity activity;

    private boolean useOld = false;

    //final int color = G.sysColor();
    //final int defaultColor = Color.WHITE;

    // asks ConnectivityService (a binder call), so once per list instead of for every row
    private final boolean mobileSupported;

    public AppListArrayAdapter(MainActivity activity, Context context, List<PackageInfoData> apps, boolean useOld) {
        super(context, R.layout.main_list_old, apps);
        this.useOld = true;
        this.activity = activity;
        this.context = context;
        this.listApps = apps;
        this.mobileSupported = Api.isMobileNetworkSupported(context);
    }

    public AppListArrayAdapter(MainActivity activity, Context context, List<PackageInfoData> apps) {
        super(context, R.layout.main_list, apps);
        this.activity = activity;
        this.context = context;
        this.listApps = apps;
        this.mobileSupported = Api.isMobileNetworkSupported(context);
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        AppStateHolder holder;
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        if (convertView == null) {
            // Inflate a new view
            if(useOld) {
                convertView = inflater.inflate(R.layout.main_list_old, parent, false);
            } else{
                convertView = inflater.inflate(R.layout.main_list, parent, false);
            }
            holder = new AppStateHolder();
            holder.box_wifi = convertView.findViewById(R.id.itemcheck_wifi);

            if (mobileSupported) {
                holder.box_3g = addSupport(convertView, true, R.id.itemcheck_3g);
            } else {
                removeSupport(convertView, R.id.itemcheck_3g);
            }

            if (G.enableRoam()) {
                holder.box_roam = addSupport(convertView, true, R.id.itemcheck_roam);
            }
            if (G.enableVPN()) {
                holder.box_vpn = addSupport(convertView, true, R.id.itemcheck_vpn);
            }
            if (G.enableTether()) {
                holder.box_tether = addSupport(convertView, true, R.id.itemcheck_tether);
            }
            if (G.enableLAN()) {
                holder.box_lan = addSupport(convertView, true, R.id.itemcheck_lan);
            }
            if (G.enableTor()) {
                holder.box_tor = addSupport(convertView, true, R.id.itemcheck_tor);
            }

            holder.text = convertView.findViewById(R.id.itemtext);
            holder.icon = convertView.findViewById(R.id.itemicon);

            if (G.disableIcons()) {
                holder.icon.setVisibility(View.GONE);
                activity.findViewById(R.id.imageHolder).setVisibility(View.GONE);
            }
            convertView.setTag(holder);
        } else {
            // Convert an existing view
            holder = (AppStateHolder) convertView.getTag();
            holder.box_wifi = convertView.findViewById(R.id.itemcheck_wifi);
            if (mobileSupported) {
                holder.box_3g = addSupport(convertView, true, R.id.itemcheck_3g);
            } else {
                removeSupport(convertView, R.id.itemcheck_3g);
            }
            if (G.enableRoam()) {
                addSupport(convertView, false, R.id.itemcheck_roam);
            }
            if (G.enableVPN()) {
                addSupport(convertView, false, R.id.itemcheck_vpn);
            }
            if (G.enableTether()) {
                addSupport(convertView, false, R.id.itemcheck_tether);
            }
            if (G.enableLAN()) {
                addSupport(convertView, false, R.id.itemcheck_lan);
            }
            if (G.enableTor()) {
                addSupport(convertView, false, R.id.itemcheck_tor);
            }

            holder.text = convertView.findViewById(R.id.itemtext);
            holder.icon = convertView.findViewById(R.id.itemicon);
            if (G.disableIcons()) {
                holder.icon.setVisibility(View.GONE);
                activity.findViewById(R.id.imageHolder).setVisibility(View.GONE);
            }
        }


        holder.app = listApps.get(position);

        holder.text.setText(holder.app.toStringForList(G.showUid(), G.showPackageName()));

        final View finalConvertView = convertView;
        holder.icon.setOnClickListener(v -> toggleExpansion(finalConvertView));
        holder.text.setOnClickListener(v -> toggleExpansion(finalConvertView));


        ApplicationInfo info = holder.app.appinfo;
        if (info != null && (info.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
            //user app
            holder.text.setTextColor(G.userColor(context));
        } else {
            //system app
            holder.text.setTextColor(G.sysColor(context));
        }

        if (!G.disableIcons()) {
            if (usesDefaultAndroidIcon(holder.app)) {
                holder.icon.setImageDrawable(specialIcon(holder.app));
            } else {
                holder.icon.setImageDrawable(holder.app.cached_icon);
                if (!holder.app.icon_loaded && info != null) {
                    loadIcon(holder.app, convertView);
                }
            }

        } else {
            holder.icon.setVisibility(View.GONE);
            activity.findViewById(R.id.imageHolder).setVisibility(View.GONE);
        }

        holder.box_wifi.setTag(holder.app);
        holder.box_wifi.setChecked(holder.app.selected_wifi);


        if (mobileSupported) {
            holder.box_3g.setTag(holder.app);
            holder.box_3g.setChecked(holder.app.selected_3g);
        }

        if (G.enableRoam()) {
            holder.box_roam = addSupport(holder.box_roam, holder.app, 0);
        }
        if (G.enableVPN()) {
            holder.box_vpn = addSupport(holder.box_vpn, holder.app, 1);
        }
        if (G.enableTether()) {
            holder.box_tether = addSupport(holder.box_tether, holder.app, 6);
        }
        if (G.enableLAN()) {
            holder.box_lan = addSupport(holder.box_lan, holder.app, 2);
        }
        if (G.enableTor()) {
            holder.box_tor = addSupport(holder.box_tor, holder.app, 3);
        }

        applyCheckboxTint(holder);

        setupExpandableView(holder, convertView);
        addEventListenter(holder);

        return convertView;
    }

    // UIDs of the open rows; not by position, which changes with the sorting and the filter
    private static final Set<Integer> expanded = new HashSet<>();

    // shown at once when a row is bound again (each tapped check box does that)
    private final Map<Integer, AppInsight> insights = new HashMap<>();

    /** Close all rows, for a new list screen. */
    public static void collapseAll() {
        expanded.clear();
    }

    private void toggleExpansion(View row) {
        AppStateHolder holder = (AppStateHolder) row.getTag();
        if (!expanded.remove(holder.app.uid)) {
            expanded.add(holder.app.uid);
            insights.remove(holder.app.uid); // current numbers for a row opened again
        }
        showQuickView(holder);
    }

    private void setupExpandableView(AppStateHolder holder, View convertView) {
        if (holder.quickView == null) {
            holder.quickView = convertView.findViewById(R.id.expanded_options);
            holder.usage = convertView.findViewById(R.id.quick_usage);
            holder.usageBar = convertView.findViewById(R.id.quick_usage_bar);
            holder.usageWifi = convertView.findViewById(R.id.quick_usage_wifi);
            holder.usageMobile = convertView.findViewById(R.id.quick_usage_mobile);
            holder.usageDetail = convertView.findViewById(R.id.quick_usage_detail);
            holder.blocked = convertView.findViewById(R.id.quick_blocked);
            holder.blockedBars = convertView.findViewById(R.id.quick_blocked_bars);
            holder.blockedDetail = convertView.findViewById(R.id.quick_blocked_detail);
            holder.last = convertView.findViewById(R.id.quick_last);
            holder.actionDetails = convertView.findViewById(R.id.action_details);
            holder.actionLog = convertView.findViewById(R.id.action_view_logs);
            holder.actionRules = convertView.findViewById(R.id.action_direct_rules);
            holder.actionAlerts = convertView.findViewById(R.id.action_toggle_log);
            applyQuickViewColors(holder, convertView);
            holder.actionDetails.setOnClickListener(v -> open(AppDetailActivity.class,
                    new Intent().putExtra(AppDetailActivity.EXTRA_UID, holder.app.uid)));
            holder.actionLog.setOnClickListener(v -> open(LogDetailActivity.class,
                    new Intent().putExtra("DATA", holder.app.uid)));
            holder.actionRules.setOnClickListener(v -> open(AppRulesActivity.class, new Intent()
                    .putExtra(AppRulesActivity.EXTRA_UID, holder.app.uid)
                    .putExtra(AppRulesActivity.EXTRA_PACKAGE, holder.app.pkgName)
                    .putExtra(AppRulesActivity.EXTRA_LABEL, holder.app.toString().trim())));
            holder.actionAlerts.setOnClickListener(v -> {
                G.setBlockedAlerts(context, holder.app.uid, !G.canShow(holder.app.uid));
                showAlertsState(holder);
            });
        }
        showQuickView(holder);
    }

    private void open(Class<? extends Activity> screen, Intent extras) {
        activity.startActivity(new Intent(activity, screen).putExtras(extras));
    }

    private void applyQuickViewColors(AppStateHolder holder, View row) {
        int textColor = G.textPrimaryColor(context);
        holder.quickView.setBackgroundColor(ThemeHelper.cardColor(context));
        TextView[] texts = {row.findViewById(R.id.quick_usage_title), holder.usage, holder.usageDetail,
                row.findViewById(R.id.quick_blocked_title), holder.blocked, holder.blockedDetail, holder.last,
                holder.actionDetails, holder.actionLog, holder.actionRules, holder.actionAlerts};
        for (TextView text : texts) {
            text.setTextColor(textColor);
            text.setCompoundDrawableTintList(ColorStateList.valueOf(textColor));
        }
        holder.usageWifi.setBackgroundColor(ThemeHelper.wifiColor(context));
        holder.usageMobile.setBackgroundColor(ThemeHelper.mobileColor(context));
    }

    private void showQuickView(AppStateHolder holder) {
        final PackageInfoData app = holder.app;
        if (!expanded.contains(app.uid)) {
            holder.quickView.setVisibility(View.GONE);
            return;
        }
        holder.quickView.setVisibility(View.VISIBLE);
        holder.actionRules.setVisibility(G.enableCustomRules() && AppRuleHelper.supportsUid(app.uid)
                ? View.VISIBLE : View.GONE);
        showAlertsState(holder);
        AppInsight known = insights.get(app.uid);
        showInsight(holder, known);
        if (known == null) {
            AppInsight.load(context, app.uid, 30, insight -> {
                insights.put(app.uid, insight);
                // the row may show another app by now
                if (holder.app == app) {
                    showInsight(holder, insight);
                }
            });
        }
    }

    private void showAlertsState(AppStateHolder holder) {
        boolean on = G.canShow(holder.app.uid);
        holder.actionAlerts.setText(on ? R.string.app_action_alerts_on : R.string.app_action_alerts_off);
        holder.actionAlerts.setCompoundDrawablesRelativeWithIntrinsicBounds(0, on
                ? R.drawable.ic_notifications_on_black_24dp : R.drawable.ic_notifications_off_black_24dp, 0, 0);
        // the new icon doesn't take over the tint
        holder.actionAlerts.setCompoundDrawableTintList(ColorStateList.valueOf(G.textPrimaryColor(context)));
    }

    /** @param insight null: still loading */
    private void showInsight(AppStateHolder holder, AppInsight insight) {
        DataUsage.Usage usage = insight != null ? insight.usage : null;
        holder.usage.setText(insight == null ? "…"
                : usage != null ? Formatter.formatFileSize(context, usage.total()) : "–");
        holder.usageBar.setVisibility(usage != null && usage.total() > 0 ? View.VISIBLE : View.INVISIBLE);
        AppDetailActivity.setSplit(holder.usageWifi, holder.usageMobile, usage);
        holder.usageDetail.setText(insight == null ? ""
                : usage != null ? context.getString(R.string.app_quick_split,
                        Formatter.formatFileSize(context, usage.wifi), Formatter.formatFileSize(context, usage.mobile))
                : context.getString(R.string.app_quick_unavailable));

        // without the log nothing is counted: a 0 would be wrong
        boolean counted = insight != null && (insight.blocked.total > 0
                || G.enableLogService() && LogHistory.get(context).days() > 0);
        holder.blocked.setText(insight == null ? "…" : counted ? String.valueOf(insight.blocked.total) : "–");
        holder.blockedBars.setVisibility(counted || insight == null ? View.VISIBLE : View.GONE);
        holder.blockedBars.show(counted ? insight.blocked.days : new int[0], null,
                ThemeHelper.blockedColor(context), 0);
        holder.blockedDetail.setVisibility(insight != null && !counted ? View.VISIBLE : View.GONE);
        holder.blockedDetail.setText(G.enableLogService()
                ? R.string.app_quick_unavailable : R.string.app_quick_log_off);

        LogHistory.Target last = insight != null ? insight.last : null;
        holder.last.setVisibility(last != null ? View.VISIBLE : View.GONE);
        if (last != null) {
            String detail = AppInsight.describe(context, last);
            holder.last.setText(context.getString(R.string.app_quick_last, AppInsight.ago(last.time),
                    detail.isEmpty() ? last.address : last.address + " · " + detail));
        }
        int rules = insight != null ? insight.rules : 0;
        holder.actionRules.setText(rules > 0 ? context.getString(R.string.app_action_rules_count, rules)
                : context.getString(R.string.app_action_rules));
    }

    /**
     * Icon of an entry without an app icon: its own for the special entries (kernel, root, ...),
     * one for Android services without an app, else the default one.
     */
    private Drawable specialIcon(Api.PackageInfoData app) {
        Drawable icon = null;
        if (app.pkgName.startsWith("dev.afwall.special.")) {
            icon = AppIcons.special(context, app.uid);
            if (icon == null && app.uid > 0 && app.uid < android.os.Process.FIRST_APPLICATION_UID) {
                icon = AppIcons.systemService(context);
            }
        }
        return icon != null ? icon : ThemeHelper.defaultAndroidIcon(context);
    }

    // apps whose icon is being loaded, so a row bound again meanwhile doesn't load it twice
    private final Set<Api.PackageInfoData> iconsLoading =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private void loadIcon(Api.PackageInfoData app, View row) {
        if (!iconsLoading.add(app)) {
            return;
        }
        final PackageManager pm = context.getPackageManager();
        AppIcons.load(() -> {
            try {
                // work profile / Private Space apps get the profile badge
                app.cached_icon = AppIcons.badge(pm, pm.getApplicationIcon(app.appinfo), app.uid);
            } catch (Exception e) {
                app.cached_icon = ThemeHelper.defaultAndroidIcon(context);
            }
            app.icon_loaded = true;
        }, () -> {
            iconsLoading.remove(app);
            Object tag = row.getTag();
            // the row may show another app by now
            if (tag instanceof AppStateHolder && ((AppStateHolder) tag).app == app) {
                ((AppStateHolder) tag).icon.setImageDrawable(app.cached_icon);
            }
        });
    }

    private boolean usesDefaultAndroidIcon(Api.PackageInfoData app) {
        // appinfo is null for packages hidden from PackageManager (found via root)
        return app.pkgName.startsWith("dev.afwall.special.")
                || app.appinfo == null || app.appinfo.icon == 0;
    }

    private void addEventListenter(final AppStateHolder holder) {
        if (holder.box_lan != null) {
            holder.box_lan.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_lan != isChecked) {
                            holder.app.selected_lan = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                            //MainActivity.addToQueue(holder.app);
                        }
                    }

                }
            });
        }

        if (holder.box_wifi != null) {
            holder.box_wifi.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_wifi != isChecked) {
                            holder.app.selected_wifi = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                            //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

        if (holder.box_3g != null) {
            holder.box_3g.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_3g != isChecked) {
                            holder.app.selected_3g = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                            //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

        if (holder.box_roam != null) {
            holder.box_roam.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_roam != isChecked) {
                            holder.app.selected_roam = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                            //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

        if (holder.box_vpn != null) {
            holder.box_vpn.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_vpn != isChecked) {
                            holder.app.selected_vpn = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                           //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

        if (holder.box_tether != null) {
            holder.box_tether.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_tether != isChecked) {
                            holder.app.selected_tether = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                            //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

        if (holder.box_tor != null) {
            holder.box_tor.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
                    if(compoundButton.isPressed()) {
                        if (holder.app.selected_tor != isChecked) {
                            holder.app.selected_tor = isChecked;
                            MainActivity.dirty = true;
                            notifyDataSetChanged();
                            //Log.i(TAG, "Application state changed: " + holder.app.pkgName);
                           //MainActivity.addToQueue(holder.app);
                        }
                    }
                }
            });
        }

    }

    private CheckBox addSupport(CheckBox check, PackageInfoData app, int flag) {
        if (check != null) {
            check.setTag(app);
            switch (flag) {
                case 0:
                    check.setChecked(app.selected_roam);
                    break;
                case 1:
                    check.setChecked(app.selected_vpn);
                    break;
                case 6:
                    check.setChecked(app.selected_tether);
                    break;
                case 2:
                    check.setChecked(app.selected_lan);
                    break;
                case 3:
                    check.setChecked(app.selected_tor);
                    break;
            }
        }
        return check;
    }

    private CheckBox addSupport(View convertView, boolean action, int id) {
        CheckBox check = convertView.findViewById(id);
        check.setVisibility(View.VISIBLE);
       /* if (action) {
            check.setOnCheckedChangeListener(this);
        }*/
        return check;
    }

    private CheckBox removeSupport(View convertView, int id) {
        CheckBox check = convertView.findViewById(id);
        check.setVisibility(View.GONE);
        return check;
    }

    private ColorStateList checkboxTint;

    /**
     * Tint the row checkboxes with the theme's control colors (unchecked: secondary text color,
     * checked: accent; pure black on the e-paper theme). The rows are inflated from the
     * application context, so they don't pick up the activity theme's control colors and were
     * left with near-invisible library defaults on dark backgrounds.
     */
    private void applyCheckboxTint(AppStateHolder holder) {
        if (checkboxTint == null) {
            // the effective theme: a donor-only theme without the key falls back to the dark one
            checkboxTint = "LHC".equals(G.getEffectiveSelectedTheme(context))
                    ? ColorStateList.valueOf(Color.BLACK) // maximum contrast on e-paper
                    : ThemeHelper.controlTint(context);
        }
        CheckBox[] boxes = {holder.box_wifi, holder.box_3g, holder.box_roam, holder.box_vpn,
                holder.box_tether, holder.box_lan, holder.box_tor};
        for (CheckBox box : boxes) {
            if (box != null) {
                CompoundButtonCompat.setButtonTintList(box, checkboxTint);
            }
        }
    }


    static class AppStateHolder {
        private CheckBox box_lan;
        private CheckBox box_wifi;
        private CheckBox box_3g;
        private CheckBox box_roam;
        private CheckBox box_vpn;
        private CheckBox box_tether;
        private CheckBox box_tor;
        private TextView text;
        private ImageView icon;
        private PackageInfoData app;
        private View quickView;
        private TextView usage;
        private View usageBar;
        private View usageWifi;
        private View usageMobile;
        private TextView usageDetail;
        private TextView blocked;
        private BarsView blockedBars;
        private TextView blockedDetail;
        private TextView last;
        private TextView actionDetails;
        private TextView actionLog;
        private TextView actionRules;
        private TextView actionAlerts;
    }

    /**
     * Called an application is check/unchecked
     */
    /*@Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        final PackageInfoData app = (PackageInfoData) buttonView.getTag();
        if (app != null) {
            switch (buttonView.getId()) {
                case R.id.itemcheck_wifi:
                    if (app.selected_wifi != isChecked) {
                        app.selected_wifi = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
                case R.id.itemcheck_3g:
                    if (app.selected_3g != isChecked) {
                        app.selected_3g = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
                case R.id.itemcheck_roam:
                    if (app.selected_roam != isChecked) {
                        app.selected_roam = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
                case R.id.itemcheck_vpn:
                    if (app.selected_vpn != isChecked) {
                        app.selected_vpn = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
                case R.id.itemcheck_lan:
                    if (app.selected_lan != isChecked) {
                        app.selected_lan = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
                case R.id.itemcheck_tor:
                    if (app.selected_tor != isChecked) {
                        app.selected_tor = isChecked;
                        MainActivity.dirty = true;
                        notifyDataSetChanged();
                    }
                    break;
            }
            if(buttonView.isPressed()) {
                Log.i(TAG, "Application state changed: " + app.pkgName);
                MainActivity.addToQueue(app);
            }
        }
    }*/

}
