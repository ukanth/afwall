package dev.ukanth.ufirewall.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;

import java.util.List;
import java.util.HashSet;
import java.util.Set;

import com.raizlabs.android.dbflow.config.FlowManager;
import com.raizlabs.android.dbflow.sql.language.SQLite;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.Api.PackageInfoData;
import dev.ukanth.ufirewall.MainActivity;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.activity.AppDetailActivity;
import dev.ukanth.ufirewall.activity.AppRulesActivity;
import dev.ukanth.ufirewall.log.Log;
import dev.ukanth.ufirewall.log.LogData;
import dev.ukanth.ufirewall.log.LogDatabase;
import dev.ukanth.ufirewall.log.LogData_Table;
import dev.ukanth.ufirewall.util.AppRuleHelper;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.DataUsageParser;
import dev.ukanth.ufirewall.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import androidx.core.content.ContextCompat;
import androidx.core.widget.CompoundButtonCompat;

public class AppListArrayAdapter extends ArrayAdapter<PackageInfoData> {

    public static final String TAG = "AFWall";
    private final Context context;
    private final List<PackageInfoData> listApps;

    private final Activity activity;

    private boolean useOld = false;
    private Set<Integer> expandedPositions = new HashSet<>();

    //final int color = G.sysColor();
    //final int defaultColor = Color.WHITE;

    // asks ConnectivityService (a binder call), so once per list instead of for every row
    private final boolean mobileSupported;

    // uids that have log entries, read off the UI thread: counting a big log table for every row
    // froze the list (#1524). Shared so a new list (filter switch) starts with the last result.
    private static volatile Set<Integer> uidsWithLogs = java.util.Collections.emptySet();

    public AppListArrayAdapter(MainActivity activity, Context context, List<PackageInfoData> apps, boolean useOld) {
        super(context, R.layout.main_list_old, apps);
        this.useOld = true;
        this.activity = activity;
        this.context = context;
        this.listApps = apps;
        this.mobileSupported = Api.isMobileNetworkSupported(context);
        refreshUidsWithLogs();
    }

    public AppListArrayAdapter(MainActivity activity, Context context, List<PackageInfoData> apps) {
        super(context, R.layout.main_list, apps);
        this.activity = activity;
        this.context = context;
        this.listApps = apps;
        this.mobileSupported = Api.isMobileNetworkSupported(context);
        refreshUidsWithLogs();
    }

    private void refreshUidsWithLogs() {
        final Set<Integer>[] loaded = new Set[1];
        AppIcons.load(() -> {
            Set<Integer> uids = new HashSet<>();
            try (android.database.Cursor c = FlowManager.getDatabase(LogDatabase.class).getWritableDatabase()
                    .rawQuery("SELECT DISTINCT `uid` FROM `LogData`", null)) {
                while (c.moveToNext()) {
                    uids.add(c.getInt(0));
                }
            }
            loaded[0] = uids;
        }, () -> {
            if (!loaded[0].equals(uidsWithLogs)) {
                uidsWithLogs = loaded[0];
                notifyDataSetChanged();
            }
        });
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

        final int id = holder.app.uid;
        final View finalConvertView = convertView;
        final int finalPosition = position;
        holder.icon.setOnClickListener(v -> toggleExpansion(finalConvertView, finalPosition));
        holder.text.setOnClickListener(v -> toggleExpansion(finalConvertView, finalPosition));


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

        setupExpandableView(holder, convertView, position);
        addEventListenter(holder);

        return convertView;
    }

    private void toggleExpansion(View convertView, int position) {
        AppStateHolder holder = (AppStateHolder) convertView.getTag();
        if (expandedPositions.contains(position)) {
            expandedPositions.remove(position);
            holder.expandedOptions.setVisibility(View.GONE);
        } else {
            expandedPositions.add(position);
            holder.expandedOptions.setVisibility(View.VISIBLE);
            updateLogStatistics(holder);
            updateDataUsageStats(holder);
        }
    }

    private void setupExpandableView(AppStateHolder holder, View convertView, int position) {
        holder.expandedOptions = convertView.findViewById(R.id.expanded_options);
        holder.actionToggleLog = convertView.findViewById(R.id.action_toggle_log);
        holder.actionOpenApp = convertView.findViewById(R.id.action_open_app);
        holder.actionViewLogs = convertView.findViewById(R.id.action_view_logs);
        holder.actionDirectRules = convertView.findViewById(R.id.action_direct_rules);
        holder.blockedCount = convertView.findViewById(R.id.blocked_count);
        holder.lastActivity = convertView.findViewById(R.id.last_activity);
        holder.lastBlockedDestination = convertView.findViewById(R.id.last_blocked_destination);
        holder.dataUsage = convertView.findViewById(R.id.data_usage);

        if (expandedPositions.contains(position)) {
            holder.expandedOptions.setVisibility(View.VISIBLE);
            updateLogStatistics(holder);
            updateDataUsageStats(holder);
        } else {
            holder.expandedOptions.setVisibility(View.GONE);
        }

        updateLogNotificationIcon(holder);
        updateLogsIconVisibility(holder);
        applyThemeColors(holder);

        holder.actionToggleLog.setOnClickListener(v -> {
            Log.d(TAG, "Notification toggle clicked for UID: " + holder.app.uid);
            toggleLogNotification(holder);
        });
        holder.actionOpenApp.setOnClickListener(v -> {
            Log.d(TAG, "Open app settings clicked for: " + holder.app.pkgName);
            openAppSettings(holder);
        });
        holder.actionViewLogs.setOnClickListener(v -> {
            Log.d(TAG, "View logs clicked for UID: " + holder.app.uid);
            openFirewallLogs(holder);
        });
        if (holder.actionDirectRules != null) {
            holder.actionDirectRules.setVisibility(G.enableCustomRules()
                    && AppRuleHelper.supportsUid(holder.app.uid) ? View.VISIBLE : View.GONE);
            holder.actionDirectRules.setOnClickListener(v -> {
                Log.d(TAG, "Direct rules clicked for UID: " + holder.app.uid);
                openDirectRules(holder);
            });
        }
    }

    private void updateLogNotificationIcon(AppStateHolder holder) {
        try {
            // cached by G after the first lookup, and kept current by G.updateLogNotification
            boolean isDisabled = !G.canShow(holder.app.uid);

            holder.actionToggleLog.setImageResource(
                isDisabled ? R.drawable.ic_notifications_off_black_24dp 
                           : R.drawable.ic_notifications_on_black_24dp
            );
        } catch (Exception e) {
            Log.e(TAG, "Error updating notification icon", e);
            holder.actionToggleLog.setImageResource(R.drawable.ic_notifications_on_black_24dp);
        }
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

    private void applyThemeColors(AppStateHolder holder) {
        int iconColor = G.userColor(context);
        int textColor = G.userColor(context);

        // Apply color filter to icons using setColorFilter on ImageView, not the Drawable
        // This preserves click functionality
        holder.actionToggleLog.setColorFilter(iconColor, PorterDuff.Mode.SRC_IN);
        holder.actionOpenApp.setColorFilter(iconColor, PorterDuff.Mode.SRC_IN);
        holder.actionViewLogs.setColorFilter(iconColor, PorterDuff.Mode.SRC_IN);
        if (holder.actionDirectRules != null) {
            holder.actionDirectRules.setColorFilter(iconColor, PorterDuff.Mode.SRC_IN);
        }

        // Apply text colors
        if (holder.blockedCount != null) {
            holder.blockedCount.setTextColor(textColor);
        }
        if (holder.lastActivity != null) {
            holder.lastActivity.setTextColor(textColor);
        }
        if (holder.lastBlockedDestination != null) {
            holder.lastBlockedDestination.setTextColor(textColor);
        }
        if (holder.dataUsage != null) {
            holder.dataUsage.setTextColor(textColor);
        }
    }

    private void toggleLogNotification(AppStateHolder holder) {
        try {
            // the cached state: the database write of a previous toggle may not have finished yet
            boolean currentlyDisabled = !G.canShow(holder.app.uid);

            // Toggle: if currently disabled, enable (false); if currently enabled, disable (true)
            boolean newDisabledState = !currentlyDisabled;

            Log.d(TAG, "Toggling log notification for UID " + holder.app.uid + 
                  ": currently disabled=" + currentlyDisabled + ", new disabled state=" + newDisabledState);

            G.updateLogNotification(holder.app.uid, newDisabledState);
            updateLogNotificationIcon(holder);
            applyThemeColors(holder);
        } catch (Exception e) {
            Log.e(TAG, "Error toggling log notification", e);
        }
    }

    private void openAppSettings(AppStateHolder holder) {
        if (!holder.app.pkgName.startsWith("dev.afwall.special.")) {
            Api.showInstalledAppDetails(context, holder.app.pkgName);
        }
    }

    private void updateLogsIconVisibility(AppStateHolder holder) {
        holder.actionViewLogs.setVisibility(uidsWithLogs.contains(holder.app.uid) ? View.VISIBLE : View.GONE);
    }

    private void openFirewallLogs(AppStateHolder holder) {
        try {
            Intent intent = new Intent(context, dev.ukanth.ufirewall.activity.LogDetailActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("DATA", holder.app.uid);
            context.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Error opening firewall logs", e);
        }
    }

    private void updateLogStatistics(AppStateHolder holder) {
        try {
            int uid = holder.app.uid;
            
            // Get blocked count
            long blockedCountValue = SQLite.selectCountOf()
                    .from(LogData.class)
                    .where(LogData_Table.uid.eq(uid))
                    .count();

            holder.blockedCount.setText(context.getString(R.string.app_blocked_count, String.valueOf(blockedCountValue)));

            // Get most recent log entry
            LogData lastLogEntry = SQLite.select()
                    .from(LogData.class)
                    .where(LogData_Table.uid.eq(uid))
                    .orderBy(LogData_Table.timestamp, false)
                    .querySingle();

            if (lastLogEntry != null) {
                // Format last activity time
                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault());
                String formattedTime = sdf.format(new Date(lastLogEntry.getTimestamp()));
                holder.lastActivity.setText(context.getString(R.string.app_last_activity, formattedTime));

                // Show last blocked destination
                String destination = lastLogEntry.getDst();
                if (destination != null && !destination.isEmpty()) {
                    String hostname = lastLogEntry.getHostname();
                    String displayDestination = hostname != null && !hostname.isEmpty() ? 
                            hostname : destination;
                    holder.lastBlockedDestination.setText(context.getString(R.string.app_last_blocked, displayDestination));
                } else {
                    holder.lastBlockedDestination.setText(R.string.app_last_blocked_none);
                }
            } else {
                holder.lastActivity.setText(R.string.app_last_activity_none);
                holder.lastBlockedDestination.setText(R.string.app_last_blocked_none);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error updating log statistics", e);
            holder.blockedCount.setText(R.string.app_blocked_none);
            holder.lastActivity.setText(R.string.app_last_activity_none);
            holder.lastBlockedDestination.setText(R.string.app_last_blocked_none);
        }
    }

    private void updateDataUsageStats(AppStateHolder holder) {
        // Run in background thread to avoid blocking UI
        new Thread(() -> {
            try {
                DataUsageParser.DataUsageStats stats = DataUsageParser.getDataUsageForUID(holder.app.uid);
                String dataUsageText = DataUsageParser.formatWifiMobileUsage(stats);
                
                // Update UI on main thread
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (holder.dataUsage != null) {
                            holder.dataUsage.setText(dataUsageText != null
                                    ? context.getString(R.string.app_data_usage, dataUsageText)
                                    : context.getString(R.string.app_data_none));
                        }
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Error updating data usage stats", e);
                if (activity != null) {
                    activity.runOnUiThread(() -> {
                        if (holder.dataUsage != null) {
                            holder.dataUsage.setText(R.string.app_data_unavailable);
                        }
                    });
                }
            }
        }).start();
    }

    private void openDirectRules(AppStateHolder holder) {
        Intent intent = new Intent(context, AppRulesActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(AppRulesActivity.EXTRA_UID, holder.app.uid);
        intent.putExtra(AppRulesActivity.EXTRA_PACKAGE, holder.app.pkgName);
        intent.putExtra(AppRulesActivity.EXTRA_LABEL, holder.app.toString().trim());
        context.startActivity(intent);
    }

    private void StartAppDetailActivityIntent(View v, AppStateHolder holder, Integer id) {
        Intent intent = new Intent(context, AppDetailActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra("package", holder.app.pkgName);
        intent.putExtra("appid", id);
        context.startActivity(intent);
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
        private ImageView actionDirectRules;
        private TextView text;
        private ImageView icon;
        private PackageInfoData app;
        private LinearLayout expandedOptions;
        private ImageView actionToggleLog;
        private ImageView actionOpenApp;
        private ImageView actionViewLogs;
        private TextView blockedCount;
        private TextView lastActivity;
        private TextView lastBlockedDestination;
        private TextView dataUsage;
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
