/**
 * A place to store globals
 * <p>
 * Copyright (C) 2013 Kevin Cernekee
 * Copyright (C) 2016 Umakanthan Chandran
 * <p>
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * <p>
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 * @author Kevin Cernekee
 * @version 1.0
 */

package dev.ukanth.ufirewall.util;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.sqlite.SQLiteCantOpenDatabaseException;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.TextUtils;

import com.raizlabs.android.dbflow.config.FlowConfig;
import com.raizlabs.android.dbflow.config.FlowManager;
import com.raizlabs.android.dbflow.sql.language.SQLite;

import dev.ukanth.ufirewall.MainActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.BuildConfig;
import dev.ukanth.ufirewall.InterfaceTracker;
import dev.ukanth.ufirewall.MainActivity;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.log.Log;
import dev.ukanth.ufirewall.log.LogPreference;
import dev.ukanth.ufirewall.log.LogPreferenceDB;
import dev.ukanth.ufirewall.log.LogPreference_Table;
import dev.ukanth.ufirewall.preferences.DefaultConnectionPref;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.profiles.ProfileNames;
import dev.ukanth.ufirewall.preferences.DefaultConnectionPrefDB;
import dev.ukanth.ufirewall.widget.ToggleWidget;

public class G extends Application implements Application.ActivityLifecycleCallbacks{

    private static G instance;

    private static boolean enabledPrivateLink = false;

    private static boolean isActivityVisible;
    
    private static Thread.UncaughtExceptionHandler defaultExceptionHandler;

    static {
        com.topjohnwu.superuser.Shell.setDefaultBuilder(com.topjohnwu.superuser.Shell.Builder.create()
                .setFlags(com.topjohnwu.superuser.Shell.FLAG_REDIRECT_STDERR)
                .setTimeout(30) // 30 second timeout for shell operations
        );
    }

    public static G getInstance() {
        return instance;
    }

    public static Context getContext() {
        return instance;
    }

    public static final String TAG = "AFWall";

    private static final String HAS_ROOT = "hasRoot";
    private static final String FIX_START_LEAK = "fixLeak";
    private static final String DISABLE_TASKER_TOAST = "disableTaskerToast";
    private static final String ALLOW_TASKER_CONTROL = "allowTaskerControl";
    public static final String TASKER_ACCEPT_UNSIGNED = "taskerAcceptUnsigned";
    private static final String TASKER_UNSIGNED_SEEN = "taskerUnsignedSeen";
    private static final String REG_DO = "ipurchaseddonatekey";
    private static final String ENABLE_ROAM = "enableRoam";
    private static final String ENABLE_VPN = "enableVPN";
    private static final String ENABLE_TETHER = "enableTether";
    private static final String ENABLE_LAN = "enableLAN";
    private static final String ENABLE_TOR = "enableTor";
    private static final String ENABLE_IPV6 = "enableIPv6";
    private static final String CONTROL_IPV6 = "controlIPv6";
    private static final String SELECTED_FILTER = "selectedFilter";
    //private static final String BLOCK_IPV6 = "blockIPv6";
    private static final String ENABLE_INBOUND = "enableInbound";
    private static final String ENABLE_LOG_SERVICE = "enableLogService";
    private static final String ENABLE_ADMIN = "enableAdmin";
    private static final String DUAL_APPS = "supportDualApps";
    private static final String ENABLE_DEVICE_CHECK = "enableDeviceCheck";
    private static final String ENABLE_CONFIRM = "enableConfirm";
    private static final String ENABLE_MULTI_PROFILE = "enableMultiProfile";
    private static final String SHOW_UID = "showUid";
    private static final String NOTIFY_INSTALL = "notifyAppInstall";
    private static final String DISABLE_ICONS = "disableIcons";
    private static final String IPTABLES_PATH = "ipt_path";
    private static final String IPTABLES_BUILTIN_FAILED = "ipt_builtin_failed";
    private static final String PROTECTION_OPTION = "passSetting";
    private static final String BUSYBOX_PATH = "bb_path";
    private static final String TOAST_POS = "toast_pos";
    //private static final String LOG_DMESG = "logDmesg";
    private static final String SORT_BY = "sort";
    public static final String LAST_STORED_PROFILE = "storedProfile";
    private static final String STARTUP_DELAY = "addStartupDelay";
    private static final String STARTUP_DELAY_LEGACY = "addDelayStart";
    private static final String SYSTEM_APP_COLOR = "sysColor";

    private static final String PRIMARY_COLOR = "primaryColor";
    private static final String PRIMARY_DARK_COLOR = "primaryDarkColor";
    private static final String ACCENT_COLOR = "accentColor";
    private static final String BACKGROUND_COLOR = "backgroundColor";
    private static final String TEXT_PRIMARY_COLOR = "textPrimaryColor";
    private static final String TEXT_SECONDARY_COLOR = "textSecondaryColor";
    private static final String USER_APP_COLOR = "userColor";
    private static final String DEFAULT_ICON_COLOR = "defaultIconColor";
    private static final String CUSTOM_THEME_COLORS = "customThemeColors";
    private static final String CUSTOM_THEME_SEED_THEME = "customThemeSeedTheme";

    private static final String ENABLE_CUSTOM_RULES = "enableCustomRules";

    private static final String ACTIVE_RULES = "activeRules";
    private static final String ADD_DELAY = "addDelay";

    private static final String ACTIVE_NOTIFICATION = "activeNotification";
    private static final String PROFILE_SWITCH = "applyOnSwitchProfiles";
    private static final String LOG_TARGET = "logTarget";
    private static final String LOG_TARGETS = "logTargets";
    private static final String SHOW_HOST = "showHostName";
    private static final String APP_VERSION = "appVersion";
    private static final String MULTI_USER = "multiUser";
    private static final String MULTI_USER_ID = "multiUserId";
    private static final String IS_MIGRATED = "isMigrated";
    private static final String SHOW_PACKAGE_NAME = "showPackageName";
    private static final String SHOW_FILTER = "showFilter";
    private static final String PATTERN_MAX_TRY = "patternMax";
    private static final String PATTERN_STEALTH = "stealthMode";
    private static final String LOCK_TIMEOUT = "lockTimeout";
    private static final String BLOCK_SCREENSHOTS = "blockScreenshots";
    private static final String ISKINGDETECT = "kingDetect";
    private static final String PWD_ENCRYPT = "pwdEncrypt";
    private static final String PROFILE_PWD = "profilePwd";
    private static final String FINGERPRINT_ENABLED = "fingerprintEnabled";
    private static final String CUSTOM_DELAY_SECONDS = "customDelay";
    private static final String NOTIFICATION_PRIORITY = "notification_priority";
    private static final String MOVED_BACKUPS_TO_DOWNLOADS = "backupsMovedToDownloads";

    private static final String SHOW_ALL_APPS = "showAllApps";

    private static final String THEME = "theme";
    private static final String FASTER_RULES = "fasterApplyRules";

    private static boolean privateDns = false;
    //private static final String QUICK_RULES = "quickApply";
    /**
     * FIXME
     **/
    private static final String AFWALL_STATUS = "AFWallStatus";
    public static final String APPLIED_PROFILE = "appliedProfile"; // in AFWallStatus: not backed up
    //private static final String BLOCKED_NOTIFICATION = "block_filter_app";
    /* Profiles */
    //private static final String PROFILES = "profiles_json";
    private static final String PROFILES_MIGRATED = "profilesmigrated";

    //ippreference
    private static final String IP4_INPUT = "input_chain";
    private static final String IP4_OUTPUT = "output_chain";
    private static final String IP4_FWD = "forward_chain";

    private static final String IP6_INPUT = "input_chain_v6";
    private static final String IP6_OUTPUT = "output_chain_v6";
    private static final String IP6_FWD = "forward_chain_v6";

    private static final String INITPATH = "initPath";

    public static Context ctx;
    public static SharedPreferences gPrefs;
    public static SharedPreferences pPrefs;
    public static SharedPreferences sPrefs;

    public static Set<String> storedPid() {
        return gPrefs.getStringSet("storedPid", null);
    }

    public static void storedPid(Set store) {
        gPrefs.edit().putStringSet("storedPid", store).commit();
    }

    public static boolean supportDual() {
        return gPrefs.getBoolean(DUAL_APPS, hasOtherProfiles());
    }

    private static Boolean hasOtherProfiles;

    /**
     * Default of "dual apps support": on when the device has a work profile / clone profile, so
     * those apps are listed without having to find the setting. Only applies until the user sets it.
     */
    private static boolean hasOtherProfiles() {
        if (hasOtherProfiles == null) {
            boolean found = false;
            try {
                android.os.UserManager um = (android.os.UserManager) ctx.getSystemService(Context.USER_SERVICE);
                found = um != null && um.getUserProfiles().size() > 1;
            } catch (Exception e) {
                Log.w(TAG, "Unable to list user profiles: " + e.getMessage());
            }
            hasOtherProfiles = found;
        }
        return hasOtherProfiles;
    }

    public static boolean supportDual(boolean val) {
        gPrefs.edit().putBoolean(DUAL_APPS, val).commit();
        return val;
    }


    public static boolean isFaster() {
        return gPrefs.getBoolean(FASTER_RULES, false);
    }

    public static boolean isFaster(boolean val) {
        gPrefs.edit().putBoolean(FASTER_RULES, val).commit();
        return val;
    }




    public static boolean hasMovedBackupsToDownloads() {
        return gPrefs.getBoolean(MOVED_BACKUPS_TO_DOWNLOADS, false);
    }

    public static boolean hasMovedBackupsToDownloads(boolean val) {
        gPrefs.edit().putBoolean(MOVED_BACKUPS_TO_DOWNLOADS, val).apply();
        return val;
    }


    public static boolean showAllApps() {
        return gPrefs.getBoolean(SHOW_ALL_APPS, false);
    }

    public static boolean showAllApps(boolean val) {
        gPrefs.edit().putBoolean(SHOW_ALL_APPS, val).commit();
        return val;
    }


   /* public static boolean showQuickButton() {
        return gPrefs.getBoolean(QUICK_RULES, false);
    }*/

    public static boolean ipv4Input() {
        return gPrefs.getBoolean(IP4_INPUT, true);
    }

    public static boolean ipv4Input(boolean val) {
        gPrefs.edit().putBoolean(IP4_INPUT, val).commit();
        return val;
    }

    public static boolean ipv4Fwd() {
        return gPrefs.getBoolean(IP4_FWD, true);
    }

    public static boolean ipv4Fwd(boolean val) {
        gPrefs.edit().putBoolean(IP4_FWD, val).commit();
        return val;
    }

    public static boolean ipv4Output() {
        return gPrefs.getBoolean(IP4_OUTPUT, true);
    }

    public static boolean ipv4Output(boolean val) {
        gPrefs.edit().putBoolean(IP4_OUTPUT, val).commit();
        return val;
    }

    public static boolean ipv6Fwd() {
        return gPrefs.getBoolean(IP6_FWD, true);
    }

    public static boolean ipv6Fwd(boolean val) {
        gPrefs.edit().putBoolean(IP6_FWD, val).commit();
        return val;
    }

    public static boolean ipv6Input() {
        return gPrefs.getBoolean(IP6_INPUT, true);
    }

    public static boolean ipv6Input(boolean val) {
        gPrefs.edit().putBoolean(IP6_INPUT, val).commit();
        return val;
    }

    public static boolean ipv6Output() {
        return gPrefs.getBoolean(IP6_OUTPUT, true);
    }

    public static boolean ipv6Output(boolean val) {
        gPrefs.edit().putBoolean(IP6_OUTPUT, val).commit();
        return val;
    }


    public static boolean isEnc() {
        return gPrefs.getBoolean(PWD_ENCRYPT, false);
    }

    public static boolean isEnc(boolean val) {
        gPrefs.edit().putBoolean(PWD_ENCRYPT, val).commit();
        return val;
    }

    /**
     * @return the boot script directory, or null if none (or not a usable path) is set
     */
    public static String initPath() {
        String path = gPrefs.getString(INITPATH, null);
        return RootFiles.isSafePath(path) ? path : null;
    }

    public static String initPath(String val) {
        gPrefs.edit().putString(INITPATH, val).commit();
        return val;
    }


    public static String getSelectedTheme() {
        return gPrefs.getString(THEME, "D");
    }

    public static String getSelectedTheme(String val) {
        String theme = normalizeTheme(val);
        SharedPreferences.Editor editor = gPrefs.edit().putString(THEME, theme);
        seedCustomThemeColors(editor, theme);
        editor.commit();
        return theme;
    }

    private static void seedCustomThemeColors(SharedPreferences.Editor editor, String theme) {
        editor.putInt(SYSTEM_APP_COLOR, defaultSystemAppColor(theme))
                .putInt(PRIMARY_COLOR, defaultPrimaryColor(theme))
                .putInt(PRIMARY_DARK_COLOR, defaultPrimaryDarkColor(theme))
                .putInt(ACCENT_COLOR, defaultAccentColor(theme))
                .putInt(BACKGROUND_COLOR, defaultBackgroundColor(theme))
                .putInt(TEXT_PRIMARY_COLOR, defaultTextPrimaryColor(theme))
                .putInt(TEXT_SECONDARY_COLOR, defaultTextSecondaryColor(theme))
                .putInt(USER_APP_COLOR, defaultUserAppColor(theme))
                .putInt(DEFAULT_ICON_COLOR, defaultAndroidIconColor(theme))
                .putString(CUSTOM_THEME_SEED_THEME, normalizeTheme(theme));
    }

    public static void seedCustomThemeColorsFromSelectedThemeIfNeeded() {
        String theme = normalizeTheme(getSelectedTheme());
        if (!theme.equals(gPrefs.getString(CUSTOM_THEME_SEED_THEME, ""))) {
            SharedPreferences.Editor editor = gPrefs.edit();
            seedCustomThemeColors(editor, theme);
            editor.commit();
        }
    }

    public static String normalizeTheme(String val) {
        if ("L".equals(val) || "LHC".equals(val) || "B".equals(val) || "A".equals(val)
                || "O".equals(val) || "F".equals(val) || "S".equals(val) || "P".equals(val)) {
            return val;
        }
        return "D";
    }

    public static boolean isThemeDonorRequired(String val) {
        return !"D".equals(normalizeTheme(val));
    }

    public static boolean canUseDonorFeatures(Context context) {
        return isDonate() || (context != null && isDoKey(context));
    }

    public static boolean isThemeAvailable(String val, Context context) {
        return !isThemeDonorRequired(val) || canUseDonorFeatures(context);
    }

    public static String getEffectiveSelectedTheme(Context context) {
        String theme = normalizeTheme(getSelectedTheme());
        return isThemeAvailable(theme, context) ? theme : "D";
    }

    public static boolean customThemeColorsEnabled(boolean val) {
        gPrefs.edit().putBoolean(CUSTOM_THEME_COLORS, val).commit();
        return val;
    }

    public static boolean customThemeColorsEnabled() {
        return gPrefs.getBoolean(CUSTOM_THEME_COLORS, false);
    }

    public static boolean isCustomThemeActive(Context context) {
        return customThemeColorsEnabled() && canUseDonorFeatures(context);
    }

    public static int getSelectedThemeStyle(Context context) {
        switch (getEffectiveSelectedTheme(context)) {
            case "L":   return R.style.AppLightTheme;
            case "LHC": return R.style.AppLightHighContrastTheme;
            case "B":   return R.style.AppBlackTheme;
            case "A":   return R.style.AppAmberTheme;
            case "O":   return R.style.AppOceanTheme;
            case "F":   return R.style.AppForestTheme;
            case "S":   return R.style.AppSlateTheme;
            case "P":   return R.style.AppPlumTheme;
            case "D":
            default:    return R.style.AppDarkTheme;
        }
    }

    public static String profile_pwd() {
        return gPrefs.getString(PROFILE_PWD, "");
    }

    public static String profile_pwd(String val) {
        gPrefs.edit().putString(PROFILE_PWD, val).commit();
        return val;
    }

    public static int getNotificationPriority() {
        try {
            return Integer.parseInt(gPrefs.getString(NOTIFICATION_PRIORITY, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }


    public static Boolean isFingerprintEnabled() {
        return gPrefs.getBoolean(FINGERPRINT_ENABLED, false);
    }

    public static Boolean isFingerprintEnabled(Boolean val) {
        gPrefs.edit().putBoolean(FINGERPRINT_ENABLED, val).commit();
        return val;
    }

    public static boolean isProfileMigrated() {
        return gPrefs.getBoolean(PROFILES_MIGRATED, false);
    }

    public static boolean isProfileMigrated(boolean val) {
        gPrefs.edit().putBoolean(PROFILES_MIGRATED, val).commit();
        return val;
    }

  /*  public static boolean isXposedDM() {
        return gPrefs.getBoolean(XPOSED_FIX_DM_LEAK, false);
    }

    public static boolean isXposedDM(boolean val) {
        gPrefs.edit().putBoolean(XPOSED_FIX_DM_LEAK, val).commit();
        return val;
    }*/

    public static boolean hasRoot() {
        return gPrefs.getBoolean(HAS_ROOT, false);
    }

    public static boolean hasRoot(boolean val) {
        gPrefs.edit().putBoolean(HAS_ROOT, val).commit();
        return val;
    }

    public static boolean activeNotification() {
        return gPrefs.getBoolean(ACTIVE_NOTIFICATION, true);
    }

    public static boolean activeNotification(boolean val) {
        gPrefs.edit().putBoolean(ACTIVE_NOTIFICATION, val).commit();
        return val;
    }


    public static boolean fixLeak() {
        return gPrefs.getBoolean(FIX_START_LEAK, false);
    }

    public static boolean disableTaskerToast() {
        return gPrefs.getBoolean(DISABLE_TASKER_TOAST, false);
    }

    /**
     * The off switch for Tasker/Locale actions; on by default so existing setups keep working.
     */
    public static boolean allowTaskerControl() {
        return gPrefs.getBoolean(ALLOW_TASKER_CONTROL, true);
    }

    /**
     * Run Tasker/Locale actions saved before 5.1.0, which aren't signed (so any app could send
     * them). On for updates, so existing setups keep working while they are saved again; off for
     * new installs, which have no such actions. Decided once and stored.
     */
    public static boolean taskerAcceptUnsigned(Context ctx) {
        if (!gPrefs.contains(TASKER_ACCEPT_UNSIGNED)) {
            boolean update = false;
            try {
                android.content.pm.PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                update = info.firstInstallTime != info.lastUpdateTime;
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            }
            gPrefs.edit().putBoolean(TASKER_ACCEPT_UNSIGNED, update).apply();
            return update;
        }
        return gPrefs.getBoolean(TASKER_ACCEPT_UNSIGNED, false);
    }

    /**
     * An unsigned Tasker/Locale action has reached AFWall+ (run or ignored): only then is the
     * "Allow unprotected actions" setting shown.
     */
    public static boolean taskerUnsignedSeen() {
        return gPrefs.getBoolean(TASKER_UNSIGNED_SEEN, false);
    }

    public static void taskerUnsignedSeen(boolean seen) {
        if (seen != taskerUnsignedSeen()) {
            gPrefs.edit().putBoolean(TASKER_UNSIGNED_SEEN, seen).apply();
        }
    }

    public static boolean enableIPv6() {
        return gPrefs.getBoolean(ENABLE_IPV6, true);
    }

    public static boolean enableIPv6(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_IPV6, val).commit();
        return val;
    }

    public static boolean controlIPv6() {
        return gPrefs.getBoolean(CONTROL_IPV6, false);
    }



   /* public static boolean blockIPv6() {
        return gPrefs.getBoolean(BLOCK_IPV6, false);
    }

    public static boolean blockIPv6(boolean val) {
        gPrefs.edit().putBoolean(BLOCK_IPV6, val).commit();
        return val;
    }*/

    public static boolean enableInbound() {
        return gPrefs.getBoolean(ENABLE_INBOUND, false);
    }

    public static boolean enableLogService() {
        return gPrefs.getBoolean(ENABLE_LOG_SERVICE, false);
    }

    public static boolean enableLogService(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_LOG_SERVICE, val).commit();
        return val;
    }

    /**
     * Read an int preference that may also be stored as a string: the setting screen stores an int,
     * but older versions and old backup imports wrote a string, and getInt() would throw on that.
     */
    private static int readInt(String key, int defaultValue) {
        Object value = gPrefs.getAll().get(key);
        if (value instanceof Integer) {
            return (Integer) value;
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    public static boolean enableAdmin() {
        return gPrefs.getBoolean(ENABLE_ADMIN, false);
    }

    public static boolean enableAdmin(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_ADMIN, val).commit();
        return val;
    }

    public static boolean showHost() {
        return gPrefs.getBoolean(SHOW_HOST, false);
    }

    public static boolean showHost(boolean val) {
        gPrefs.edit().putBoolean(SHOW_HOST, val).commit();
        return val;
    }


    public static boolean enableDeviceCheck() {
        return gPrefs.getBoolean(ENABLE_DEVICE_CHECK, false);
    }

    public static boolean enableDeviceCheck(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_DEVICE_CHECK, val).commit();
        return val;
    }

    public static boolean enableConfirm() {
        return gPrefs.getBoolean(ENABLE_CONFIRM, false);
    }

    public static boolean enableMultiProfile() {
        return gPrefs.getBoolean(ENABLE_MULTI_PROFILE, false);
    }

    public static boolean enableMultiProfile(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_MULTI_PROFILE, val).commit();
        return val;
    }

    public static boolean showUid() {
        return gPrefs.getBoolean(SHOW_UID, false);
    }

    public static boolean showUid(boolean val) {
        gPrefs.edit().putBoolean(SHOW_UID, val).commit();
        return val;
    }

    public static boolean showPackageName() {
        return gPrefs.getBoolean(SHOW_PACKAGE_NAME, false);
    }

    public static boolean showPackageName(boolean val) {
        gPrefs.edit().putBoolean(SHOW_PACKAGE_NAME, val).commit();
        return val;
    }

    public static boolean showFilter() {
        return gPrefs.getBoolean(SHOW_FILTER, false);
    }

    public static boolean showFilter(boolean val) {
        gPrefs.edit().putBoolean(SHOW_FILTER, val).commit();
        return val;
    }


    public static boolean kingDetected() {
        return gPrefs.getBoolean(ISKINGDETECT, false);
    }

    public static boolean kingDetected(boolean val) {
        gPrefs.edit().putBoolean(ISKINGDETECT, val).commit();
        return val;
    }

    public static boolean disableIcons() {
        return gPrefs.getBoolean(DISABLE_ICONS, false);
    }

    public static String ip_path() {
        return gPrefs.getString(IPTABLES_PATH, "system");
    }

    public static String ip_path(String val) {
        gPrefs.edit().putString(IPTABLES_PATH, val).commit();
        return val;
    }
    
    public static boolean isBuiltinIptablesFailed() {
        return gPrefs.getBoolean(IPTABLES_BUILTIN_FAILED, false);
    }
    
    public static void setBuiltinIptablesFailed(boolean failed) {
        gPrefs.edit().putBoolean(IPTABLES_BUILTIN_FAILED, failed).commit();
    }


    public static String bb_path() {
        return gPrefs.getString(BUSYBOX_PATH, "builtin");
    }

    public static String bb_path(String val) {
        gPrefs.edit().putString(BUSYBOX_PATH, val).commit();
        return val;
    }

    public static String toast_pos() {
        return gPrefs.getString(TOAST_POS, "bottom");
    }


    /*public static String logDmsg() {
        return gPrefs.getString(LOG_DMESG, "OS");
    }

    public static String logDmsg(String val) {
        gPrefs.edit().putString(LOG_DMESG, val).commit();
        return val;
    }*/

    public static String sortBy() {
        return gPrefs.getString(SORT_BY, "s0");
    }

    public static void sortBy(String sort) {
        gPrefs.edit().putString(SORT_BY, sort).commit();
    }

    public static String storedProfile() {
        return gPrefs.getString(LAST_STORED_PROFILE, "AFWallPrefs");
    }

    public static String storedProfile(String val) {
        gPrefs.edit().putString(LAST_STORED_PROFILE, val).commit();
        return val;
    }

    public static int userColor() {
        return userColor(ctx);
    }

    public static int userColor(Context context) {
        if (isCustomThemeActive(context)) {
            return gPrefs.getInt(USER_APP_COLOR, defaultUserAppColor(getEffectiveSelectedTheme(context)));
        }
        return defaultUserAppColor(getEffectiveSelectedTheme(context));
    }

    public static int sysColor() {
        return sysColor(ctx);
    }

    public static int sysColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return gPrefs.getInt(SYSTEM_APP_COLOR, defaultSystemAppColor(theme));
    }

    public static int primaryColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(PRIMARY_COLOR, defaultPrimaryColor(theme))
                : defaultPrimaryColor(theme);
    }

    public static int primaryDarkColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(PRIMARY_DARK_COLOR, defaultPrimaryDarkColor(theme))
                : defaultPrimaryDarkColor(theme);
    }

    public static int accentColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(ACCENT_COLOR, defaultAccentColor(theme))
                : defaultAccentColor(theme);
    }

    public static int backgroundColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(BACKGROUND_COLOR, defaultBackgroundColor(theme))
                : defaultBackgroundColor(theme);
    }

    public static int textPrimaryColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(TEXT_PRIMARY_COLOR, defaultTextPrimaryColor(theme))
                : defaultTextPrimaryColor(theme);
    }

    public static int textSecondaryColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(TEXT_SECONDARY_COLOR, defaultTextSecondaryColor(theme))
                : defaultTextSecondaryColor(theme);
    }

    public static int defaultIconColor() {
        return defaultIconColor(ctx);
    }

    public static int defaultIconColor(Context context) {
        String theme = getEffectiveSelectedTheme(context);
        return isCustomThemeActive(context)
                ? gPrefs.getInt(DEFAULT_ICON_COLOR, defaultAndroidIconColor(theme))
                : defaultAndroidIconColor(theme);
    }

    private static int defaultUserAppColor(String theme) {
        return isLightTheme(theme) ? Color.parseColor("#000000") : Color.parseColor("#FFFFFF");
    }

    private static int defaultSystemAppColor(String theme) {
        switch (normalizeTheme(theme)) {
            case "L":
            case "LHC": return Color.parseColor("#000000");
            case "B":   return Color.parseColor("#FDDF6C");
            case "A":   return Color.parseColor("#FFCA28");
            case "O":   return Color.parseColor("#4FC3F7");
            case "F":   return Color.parseColor("#81C784");
            case "S":   return Color.parseColor("#90A4AE");
            case "P":   return Color.parseColor("#CE93D8");
            case "D":
            default:    return Color.parseColor("#0F9D58");
        }
    }

    private static int defaultPrimaryColor(String theme) {
        switch (normalizeTheme(theme)) {
            case "A":   return Color.parseColor("#FFB300");
            case "O":   return Color.parseColor("#0277BD");
            case "F":   return Color.parseColor("#2E7D32");
            case "S":   return Color.parseColor("#455A64");
            case "P":   return Color.parseColor("#6A1B9A");
            case "LHC": return Color.parseColor("#FFFFFF");
            default:    return Color.parseColor("#259B24");
        }
    }

    private static int defaultPrimaryDarkColor(String theme) {
        switch (normalizeTheme(theme)) {
            case "A":   return Color.parseColor("#FF8F00");
            case "O":   return Color.parseColor("#01579B");
            case "F":   return Color.parseColor("#1B5E20");
            case "S":   return Color.parseColor("#263238");
            case "P":   return Color.parseColor("#4A148C");
            case "LHC": return Color.parseColor("#FFFFFF");
            default:    return Color.parseColor("#0A7E07");
        }
    }

    private static int defaultAccentColor(String theme) {
        switch (normalizeTheme(theme)) {
            case "L":
            case "LHC": return Color.parseColor("#000000");
            case "B":   return Color.parseColor("#FDDF6C");
            case "A":
            case "O":   return Color.parseColor("#00ACC1");
            case "F":   return Color.parseColor("#C0CA33");
            case "S":   return Color.parseColor("#FFB300");
            case "P":   return Color.parseColor("#FF7043");
            case "D":
            default:    return Color.parseColor("#FFD740");
        }
    }

    private static int defaultBackgroundColor(String theme) {
        switch (normalizeTheme(theme)) {
            case "L":
            case "LHC": return Color.parseColor("#FFFFFF");
            case "B":   return Color.parseColor("#000000");
            case "A":   return Color.parseColor("#2B2415");
            case "O":   return Color.parseColor("#102A43");
            case "F":   return Color.parseColor("#17251B");
            case "S":   return Color.parseColor("#1F2428");
            case "P":   return Color.parseColor("#241B2F");
            case "D":
            default:    return Color.parseColor("#313131");
        }
    }

    private static int defaultTextPrimaryColor(String theme) {
        return isLightTheme(theme) ? Color.parseColor("#000000") : Color.parseColor("#FFFFFF");
    }

    private static int defaultTextSecondaryColor(String theme) {
        return isLightTheme(theme) ? Color.parseColor("#000000") : Color.parseColor("#FFFFFF");
    }

    private static int defaultAndroidIconColor(String theme) {
        return defaultSystemAppColor(theme);
    }

    private static boolean isLightTheme(String theme) {
        String t = normalizeTheme(theme);
        return "L".equals(t) || "LHC".equals(t);
    }

    public static boolean activeRules() {
        return gPrefs.getBoolean(ACTIVE_RULES, true);
    }

    public static boolean addDelay() {
        //default enable add delay for Q
        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.R){
            return gPrefs.getBoolean(ADD_DELAY, true);
        }
        return gPrefs.getBoolean(ADD_DELAY, false);
    }

    public static boolean startupDelay() {
        // the setting was saved as "addStartupDelay" but read from "addDelayStart", so it never
        // took effect; honour both
        return gPrefs.getBoolean(STARTUP_DELAY, false) || gPrefs.getBoolean(STARTUP_DELAY_LEGACY, false);
    }

    public static void startupDelay(boolean val) {
        gPrefs.edit().putBoolean(STARTUP_DELAY, val).remove(STARTUP_DELAY_LEGACY).commit();
    }

    public static boolean isBootProcessActive() {
        return BootRuleManager.isBootInProgress();
    }

    /** @return minutes away from the app after which the app lock is asked again (1 to 5) */
    public static int lockTimeoutMinutes() {
        try {
            return Math.max(1, Math.min(5, Integer.parseInt(gPrefs.getString(LOCK_TIMEOUT, "1"))));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public static boolean blockScreenshots() {
        return gPrefs.getBoolean(BLOCK_SCREENSHOTS, false);
    }

    public static boolean enableStealthPattern() {
        return gPrefs.getBoolean(PATTERN_STEALTH, false);
    }

    public static int getMaxPatternTry() {
        try {
            return Integer.parseInt(gPrefs.getString(PATTERN_MAX_TRY, "3"));
        } catch (NumberFormatException e) {
            return 3;
        }
    }

    public static boolean isMultiUser() {
        return gPrefs.getBoolean(MULTI_USER, false);
    }

    public static void setMultiUserId(int val) {
        gPrefs.edit().putLong(MULTI_USER_ID, val).commit();
    }

    public static Long getMultiUserId() {
        return gPrefs.getLong(MULTI_USER_ID, 0);
    }

    /**
     * @return identifier of the profile whose rules were loaded last, or null if unknown. Differs
     * from {@link #storedProfile()} after switching without applying.
     */
    public static String appliedProfile() {
        return sPrefs.getString(APPLIED_PROFILE, null);
    }

    public static void appliedProfile(String identifier) {
        if (!java.util.Objects.equals(identifier, appliedProfile())) {
            sPrefs.edit().putString(APPLIED_PROFILE, identifier).commit();
            ToggleWidget.refresh(ctx);
        }
    }

    /**
     * @return true if another profile is selected than the one whose rules are in force
     */
    public static boolean isProfileNotApplied() {
        String applied = appliedProfile();
        return enableMultiProfile() && applied != null && !applied.equals(storedProfile()) && Api.isEnabled(ctx);
    }

    /**
     * @return the profile in force: the applied one while the firewall is on, else the selected one
     */
    public static String activeProfile() {
        return isProfileNotApplied() ? appliedProfile() : storedProfile();
    }

    public static boolean applyOnSwitchProfiles() {
        return gPrefs.getBoolean(PROFILE_SWITCH, false);
    }

    public static String logTargets() {
        return gPrefs.getString(LOG_TARGETS, null);
    }

    public static String logTargets(String val) {
        gPrefs.edit().putString(LOG_TARGETS, val).commit();
        return val;
    }

    public static String logTarget() {
        return gPrefs.getString(LOG_TARGET, "").trim();
    }

    public static String logTarget(String val) {
        gPrefs.edit().putString(LOG_TARGET, val).commit();
        return val;
    }


    public static void saveSelectedFilter(int i) {
        gPrefs.edit().putInt(SELECTED_FILTER, i).commit();
    }

    public static int selectedFilter() {
        return gPrefs.getInt(SELECTED_FILTER, 99);
    }



    public static int appVersion() {
        return gPrefs.getInt(APP_VERSION, 0);
    }

    public static int appVersion(int val) {
        gPrefs.edit().putInt(APP_VERSION, val).commit();
        return val;
    }

    public static boolean isMigrated() {
        return gPrefs.getBoolean(IS_MIGRATED, false);
    }

    public static boolean isMigrated(boolean val) {
        gPrefs.edit().putBoolean(IS_MIGRATED, val).commit();
        return val;
    }


    public static int ruleTextSize() {
        return gPrefs.getInt("ruleTextSize", 32);
    }

    public static int ruleTextSize(int val) {
        gPrefs.edit().putInt("ruleTextSize", val).commit();
        return val;
    }

    public static boolean oldLogView(boolean val) {
        gPrefs.edit().putBoolean("oldLogView", val).commit();
        return val;
    }

    public static boolean oldLogView() {
        return gPrefs.getBoolean("oldLogView", false);
    }

    public static boolean isDo(boolean val) {
        gPrefs.edit().putBoolean(REG_DO, val).commit();
        return val;
    }

    public static boolean enableCustomRules() {
        return gPrefs.getBoolean(ENABLE_CUSTOM_RULES, true);
    }

    public static boolean enableCustomRules(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_CUSTOM_RULES, val).commit();
        return val;
    }

    public static boolean enableRoam() {
        return gPrefs.getBoolean(ENABLE_ROAM, false);
    }

    public static boolean enableRoam(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_ROAM, val).commit();
        return val;
    }

    public static boolean enableVPN() {
        return gPrefs.getBoolean(ENABLE_VPN, false);
    }

    public static boolean enableVPN(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_VPN, val).commit();
        return val;
    }

    public static boolean enableTether() {
        return gPrefs.getBoolean(ENABLE_TETHER, false);
    }

    public static boolean enableTether(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_TETHER, val).commit();
        return val;
    }

    public static boolean enableLAN() {
        return gPrefs.getBoolean(ENABLE_LAN, true);
    }

    public static boolean enableLAN(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_LAN, val).commit();
        return val;
    }

    public static boolean enableTor() {
        return gPrefs.getBoolean(ENABLE_TOR, false);
    }

    public static boolean enableTor(boolean val) {
        gPrefs.edit().putBoolean(ENABLE_TOR, val).commit();
        return val;
    }

    private static Boolean ownerModuleAvailable = null;

    public static boolean hasOwnerModule() {
        if (ownerModuleAvailable == null) {
            // Test if owner module is available by attempting a simple command
            // This will be cached for the lifetime of the application
            try {
                String testCmd = "iptables -t filter -N afwall_owner_test 2>/dev/null; iptables -A afwall_owner_test -m owner --uid-owner 0 -j RETURN 2>/dev/null; iptables -F afwall_owner_test 2>/dev/null; iptables -X afwall_owner_test 2>/dev/null";
                // For now, assume owner module is available - this will be tested at runtime
                ownerModuleAvailable = true;
            } catch (Exception e) {
                ownerModuleAvailable = false;
            }
        }
        return ownerModuleAvailable;
    }

    public static void resetOwnerModuleCheck() {
        ownerModuleAvailable = null;
    }

    public static boolean hasDonateBuild() {
        return BuildConfig.APPLICATION_ID.equals("dev.ukanth.ufirewall.donate");
    }

    public static boolean hasDonateKey(Context ctx) {
        try {
            ctx.getPackageManager().getApplicationInfo("dev.ukanth.ufirewall.donatekey", 0);
            return true;
        } catch (PackageManager.NameNotFoundException | NullPointerException e) {
            return false;
        }
    }

    public static boolean isDonate() {
        return hasDonateBuild();
    }

    public static boolean isDoKey(Context ctx) {
        if (!gPrefs.getBoolean(REG_DO, false)) {
            try {
                ApplicationInfo app = ctx.getPackageManager().getApplicationInfo("dev.ukanth.ufirewall.donatekey", 0);
                if (app != null) {
                    gPrefs.edit().putBoolean(REG_DO, true).commit();
                }
            } catch (PackageManager.NameNotFoundException | NullPointerException e) {
                gPrefs.edit().putBoolean(REG_DO, false).commit();
            }
        }
        return gPrefs.getBoolean(REG_DO, false);
    }


    public static int getCustomDelay() {
        return readInt(CUSTOM_DELAY_SECONDS, 5) * 1000;
    }

    public static int getNetworkDebounceDelay() {
        return gPrefs.getInt("networkDebounceDelay", 2);
    }

    //new protection list
    public static String protectionLevel() {
        if (gPrefs.getString(PROTECTION_OPTION, "p0").equals("Disable")) {
            gPrefs.edit().putString(PROTECTION_OPTION, "p0").commit();
        }
        return gPrefs.getString(PROTECTION_OPTION, "p0");
    }

    /*public static void setBlockedNotifyApps(List<Integer> list) {
        String listString = list.toString();
        listString = listString.substring(1, listString.length() - 1);
        gPrefs.edit().putString(BLOCKED_NOTIFICATION, listString).commit();
    }*/


    public static void storeBlockedApps(List<Integer> list) {
        // store to DB
        for (Integer uid : list) {
            LogPreference preference = new LogPreference();
            preference.setUid(uid);
            preference.setTimestamp(System.currentTimeMillis());
            preference.setDisable(true);
            logMuteCache.put(uid, true);
            FlowManager.getDatabase(LogPreferenceDB.class).beginTransactionAsync(databaseWrapper -> preference.save(databaseWrapper)).build().execute();
        }
    }

    // Default connections for new apps. The table's key ("uid") is the connection column; it
    // used to be the bare column (0-6) for both modes, so saving one mode overwrote the other.
    // Each mode now has its own key range; rows of the old form are still read for the mode they
    // were saved in, until that mode is saved again.
    private static final int DEFAULT_CONNECTION_KEY_BASE = 1000;

    private static int defaultConnectionKey(int modeType, int column) {
        return DEFAULT_CONNECTION_KEY_BASE + modeType * 100 + column;
    }

    /**
     * @param list1     connection columns selected by default
     * @param list2     the other columns
     * @param modeType  0 = allow-list mode, 1 = block-list mode
     */
    public static void storeDefaultConnection(List<Integer> list1, List<Integer> list2, int modeType) {
        for (DefaultConnectionPref legacy : SQLite.select().from(DefaultConnectionPref.class).queryList()) {
            if (legacy.getUid() < DEFAULT_CONNECTION_KEY_BASE && legacy.getModeType() == modeType) {
                legacy.delete(); // replaced by this mode's own rows
            }
        }
        for (Integer column : list1) {
            saveDefaultConnection(modeType, column, true);
        }
        for (Integer column : list2) {
            saveDefaultConnection(modeType, column, false);
        }
    }

    private static void saveDefaultConnection(int modeType, int column, boolean state) {
        DefaultConnectionPref preference = new DefaultConnectionPref();
        preference.setUid(defaultConnectionKey(modeType, column));
        preference.setState(state);
        preference.setModeType(modeType);
        preference.save();
    }

    /**
     * @return connection columns selected by default for new apps in {@code modeType}
     */
    public static List<Integer> readDefaultConnection(int modeType) {
        List<Integer> current = new ArrayList<>();
        List<Integer> legacy = new ArrayList<>();
        boolean hasCurrent = false;
        for (DefaultConnectionPref pref : SQLite.select().from(DefaultConnectionPref.class).queryList()) {
            if (pref.getModeType() != modeType) {
                continue;
            }
            if (pref.getUid() >= DEFAULT_CONNECTION_KEY_BASE) {
                hasCurrent = true;
                if (pref.isState()) {
                    current.add(pref.getUid() % 100);
                }
            } else if (pref.isState()) {
                legacy.add(pref.getUid());
            }
        }
        return hasCurrent ? current : legacy;
    }

    public static List<Integer> readBlockedApps() {
        List<LogPreference> list = SQLite.select()
                .from(LogPreference.class)
                .queryList();
        List<Integer> listSelected = new ArrayList<>();
        for (LogPreference pref : list) {
            if (pref.isDisable()) {
                listSelected.add(pref.getUid());
            }
        }
        return listSelected;
    }

   /* public static List<String> getBlockedNotifyApps() {
        String blockedApps = gPrefs.getString(BLOCKED_NOTIFICATION, null);
        List<String> data = new ArrayList<String>();
        if (blockedApps != null) {
            for (String id : blockedApps.split(",")) {
                data.add(id.trim());
            }
        }
        return data;
    }*/

    /*public static List<Integer> getBlockedNotifyList() {
        List<Integer> data = new ArrayList<Integer>();
        try {
            String blockedApps = gPrefs.getString(BLOCKED_NOTIFICATION, null);
            if (blockedApps != null) {
                String[] list = blockedApps.split(",");
                if (list.length > 0) {
                    for (String s : list) {
                        if (s != null && s.trim().length() > 0) {
                            try {
                                if (android.text.TextUtils.isDigitsOnly(s.trim())) {
                                    data.add(Integer.parseInt(s.trim()));
                                }
                            } catch (Exception e) {
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
        }
        return data;
    }*/





    @Override
    public void onCreate() {
        instance = this;
        //Shell.setFlags(Shell.ROOT_SHELL);
        //Shell.setFlags(Shell.FLAG_REDIRECT_STDERR);
        //Shell.verboseLogging(BuildConfig.DEBUG);
        
        // Store the default exception handler before replacing it
        defaultExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
        
        // Set up global exception handler for uncaught library crashes
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable throwable) {
                // Check if this is the SuperUser library crash we're trying to prevent
                if (throwable instanceof java.util.concurrent.RejectedExecutionException &&
                    thread.getName().startsWith("pool-")) {
                    Log.w(TAG, "Caught SuperUser library RejectedExecutionException during app shutdown, ignoring to prevent crash");
                    return; // Silently ignore this specific crash
                }
                
                // Check for ExecutionException with InterruptedIOException
                if (throwable instanceof java.util.concurrent.ExecutionException &&
                    throwable.getCause() instanceof java.io.InterruptedIOException) {
                    Log.w(TAG, "Caught SuperUser library ExecutionException with InterruptedIOException during app shutdown, ignoring to prevent crash");
                    return; // Silently ignore this specific crash
                }
                
                // For all other exceptions, use the default handler
                if (defaultExceptionHandler != null) {
                    defaultExceptionHandler.uncaughtException(thread, throwable);
                }
            }
        });
        
        registerActivityLifecycleCallbacks(this);
        super.onCreate();
        AppLock.init(this);
        try {
            FlowManager.init(new FlowConfig.Builder(this)
                    .openDatabasesOnInit(true).build());
        } catch (SQLiteCantOpenDatabaseException e) {
            Log.i(TAG, "unable to open database - exception");
        }
        ctx = this.getApplicationContext();
        reloadPrefs();
        ProfileHelper.migrateProfiles(ctx);
        ProfileHelper.repairProfiles(ctx);

        //registerNetworkObserver();
    }


    public static void reloadPrefs() {
        gPrefs = PreferenceManager.getDefaultSharedPreferences(ctx);

        String profileName = Api.DEFAULT_PREFS_NAME;
        //int pos = storedPosition();
        //int profileCount = getProfileCount();
        if (enableMultiProfile()) {
            profileName = storedProfile();
        }
        if (!ProfileNames.isUsable(profileName)) {
            // made by an older version; ProfileHelper.repairProfiles() gives it a new one
            profileName = Api.DEFAULT_PREFS_NAME;
        }

        Log.i(Api.TAG, "Selected Profile: " + profileName);
        Api.PREFS_NAME = profileName;

        pPrefs = ctx.getSharedPreferences(profileName, Context.MODE_PRIVATE);
        sPrefs = ctx.getSharedPreferences(AFWALL_STATUS/* sic */, Context.MODE_PRIVATE);
    }

    public static void reloadProfile() {
        reloadPrefs();
        Api.applications = null;
    }

    public static boolean setProfile(boolean newEnableMultiProfile, String profileName) {
        enableMultiProfile(newEnableMultiProfile);
        storedProfile(profileName);
        reloadProfile();
        ToggleWidget.refresh(ctx);
        return true;
    }

    public static boolean clearSharedPreferences(Context ctx, String preferenceName) {
        File dir = new File(ctx.getFilesDir().getParent() + "/shared_prefs/");
        String[] children = dir.list();
        for (int i = 0; i < children.length; i++) {
            // clear each of the prefrances
            if (children[i].replace(".xml", "").equals(preferenceName)) {
                return new File(dir, children[i]).delete();
            }
        }
        return true;
    }

    public static void updateLogNotification(int uid, boolean isChecked) {
        //update logic here
        LogPreference preference = new LogPreference();
        preference.setUid(uid);
        preference.setTimestamp(System.currentTimeMillis());
        preference.setDisable(isChecked);
        logMuteCache.put(uid, isChecked);
        FlowManager.getDatabase(LogPreferenceDB.class).beginTransactionAsync(databaseWrapper -> preference.save(databaseWrapper)).build().execute();
    }

    /** Notifications about blocked connections of one app on or off. */
    public static void setBlockedAlerts(Context context, int uid, boolean on) {
        updateLogNotification(uid, !on);
        if (!on) {
            // like the notification's "Mute" action
            Notifications.forgetBlocked(context, uid);
        }
    }

    // uid -> log notifications muted; canShow() is called for every logged packet
    private static final java.util.concurrent.ConcurrentHashMap<Integer, Boolean> logMuteCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Forget cached mute states after LogPreference rows were written elsewhere (e.g. an import).
     */
    public static void clearLogMuteCache() {
        logMuteCache.clear();
    }

    /**
     * Notifications for blocked connections (while the log service runs); on by default, as before
     * the setting existed.
     */
    public static boolean notifyBlocked() {
        return gPrefs.getBoolean("notifyBlocked", true);
    }

    /*public static void isNotificationMigrated(boolean b) {
        gPrefs.edit().putBoolean("NewDBNotification", b).commit();
        gPrefs.edit().putString(BLOCKED_NOTIFICATION, "").commit();
    }*/

    public static boolean isNotificationMigrated() {
        return gPrefs.getBoolean("NewDBNotification", false);
    }

    public static boolean canShow(int uid) {
        Boolean muted = logMuteCache.get(uid);
        if (muted == null) {
            LogPreference logPreference = SQLite.select()
                    .from(LogPreference.class)
                    .where(LogPreference_Table.uid.eq(uid)).querySingle();
            muted = logPreference != null && logPreference.isDisable();
            logMuteCache.put(uid, muted);
        }
        return !muted;
    }

    public static boolean isActivityVisible() {
        return activityVisible;
    }

    public static void activityResumed() {
        activityVisible = true;
    }

    public static void activityPaused() {
        activityVisible = false;
    }

    private static boolean activityVisible;


    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {

    }

    @Override
    public void onActivityStarted(Activity activity) {
        AppLock.onStarted(activity);
    }

    @Override
    public void onActivityResumed(Activity activity) {
        if (activity instanceof MainActivity) {
            isActivityVisible = true;
        }
        AppLock.onResumed(activity);
    }

    @Override
    public void onActivityPaused(Activity activity) {
        AppLock.onPaused(activity);
        if (activity instanceof MainActivity) {
            isActivityVisible = false;
            cleanupShellInstances();
        }
    }

    @Override
    public void onActivityStopped(Activity activity) {
        AppLock.onStopped(activity);
        ToggleWidget.refresh(this); // profiles may have been renamed or turned on or off
        if (activity instanceof MainActivity) {
            isActivityVisible = false;
        }

    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(Activity activity) { }


    private static Pattern VALID_IPV4_PATTERN = null;
    private static Pattern VALID_IPV6_PATTERN = null;
    private static final String ipv4Pattern = "(([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])";
    private static final String ipv6Pattern = "^(((?=(?>.*?::)(?!.*::)))(::)?([0-9A-F]{1,4}::?){0,5}"
            + "|([0-9A-F]{1,4}:){6})(\\2([0-9A-F]{1,4}(::?|$)){0,2}|((25[0-5]"
            + "|(2[0-4]|1\\d|[1-9])?\\d)(\\.|$)){4}|[0-9A-F]{1,4}:[0-9A-F]{1,"
            + "4})(?<![^:]:|\\.)\\z";

    static {
        try {
            VALID_IPV4_PATTERN = Pattern.compile(ipv4Pattern, Pattern.CASE_INSENSITIVE);
            VALID_IPV6_PATTERN = Pattern.compile(ipv6Pattern, Pattern.CASE_INSENSITIVE);
        } catch (PatternSyntaxException e) {
            //logger.severe("Unable to compile pattern", e);
        }
    }

    public static boolean isIp4Address(String ipAddress) {
        Matcher m1 = G.VALID_IPV4_PATTERN.matcher(ipAddress);
        return m1.matches();
    }

    public static boolean isIp6Address(String ipAddress) {
        Matcher m2 = G.VALID_IPV6_PATTERN.matcher(ipAddress);
        return m2.matches();
    }

    public static boolean getPrivateDnsStatus() {
        return privateDns;
    }

    private static ConnectivityManager.NetworkCallback callback = null;
    private static final Object VPN_NETWORK_LOCK = new Object();
    private static final Set<Network> vpnNetworks = new HashSet<>();

    public static  void registerPrivateLink() {
        if(!enabledPrivateLink) {
            ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if(callback == null) {
                callback = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onLinkPropertiesChanged(Network network, LinkProperties linkProperties) {
                        super.onLinkPropertiesChanged(network, linkProperties);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            boolean privateDnsActive = linkProperties.isPrivateDnsActive();
                            if(privateDnsActive != privateDns) {
                                Log.i(Api.TAG, "Private DNS status changed: " + privateDnsActive);
                                privateDns = privateDnsActive;
                                scheduleNetworkCallbackApply("Private DNS changed", true);
                            }
                        }
                    }

                    @Override
                    public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {
                        super.onCapabilitiesChanged(network, networkCapabilities);
                        boolean isVpn = networkCapabilities != null
                                && networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                        boolean wasVpn = updateTrackedVpnNetwork(network, isVpn);
                        if (isVpn || wasVpn) {
                            scheduleNetworkCallbackApply(isVpn
                                    ? "VPN network capabilities changed"
                                    : "VPN network capabilities removed", false);
                        }
                    }

                    @Override
                    public void onLost(Network network) {
                        super.onLost(network);
                        if (removeTrackedVpnNetwork(network)) {
                            scheduleNetworkCallbackApply("VPN network lost", false);
                        } else {
                            Log.d(Api.TAG, "Non-VPN network lost; no VPN rule refresh needed");
                        }
                    }
                };
            }
            cm.registerNetworkCallback(new NetworkRequest.Builder().build(), callback);
            enabledPrivateLink = true;
        } else{
            Log.i(TAG, "Private link has registered already");
        }
    }

    private static boolean updateTrackedVpnNetwork(Network network, boolean isVpn) {
        if (network == null) {
            return false;
        }
        synchronized (VPN_NETWORK_LOCK) {
            boolean wasVpn = vpnNetworks.contains(network);
            if (isVpn) {
                vpnNetworks.add(network);
            } else {
                vpnNetworks.remove(network);
            }
            return wasVpn;
        }
    }

    private static boolean removeTrackedVpnNetwork(Network network) {
        if (network == null) {
            return false;
        }
        synchronized (VPN_NETWORK_LOCK) {
            return vpnNetworks.remove(network);
        }
    }

    private static void scheduleNetworkCallbackApply(String reason, boolean force) {
        Context context = getContext();
        if (context == null || !Api.isEnabled(context) || !activeRules()) {
            Log.d(TAG, reason + ": firewall inactive, not scheduling rule apply");
            return;
        }
        if (!force && !enableVPN()) {
            Log.d(TAG, reason + ": VPN control is disabled, not scheduling rule apply");
            return;
        }
        Log.i(Api.TAG, reason + ", scheduling network rule refresh");
        // VPN connect/disconnect is not delivered through the legacy connectivity broadcast on all devices.
        Api.noteNetworkChange();
        NetworkChangeDebouncer.scheduleNetworkChange(context, InterfaceTracker.CONNECTIVITY_CHANGE);
    }

    @Override
    public void onTerminate() {
        try {
            com.topjohnwu.superuser.Shell.getCachedShell().close();
        } catch (Exception e) {
        }
        super.onTerminate();
    }

    @Override
    public void onLowMemory() {
        try {
            com.topjohnwu.superuser.Shell.getCachedShell().close();
        } catch (Exception e) {
        }
        super.onLowMemory();
    }

    private static void cleanupShellInstances() {
        new Thread(() -> {
            try {
                com.topjohnwu.superuser.Shell shell = com.topjohnwu.superuser.Shell.getCachedShell();
                if (shell != null && !shell.isAlive()) {
                    shell.close();
                }
                Thread.sleep(100);
            } catch (Exception e) {
            }
        }).start();
    }
}
