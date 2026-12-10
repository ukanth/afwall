package dev.ukanth.ufirewall.util;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which packages hold INTERNET, from root "dumpsys package". A package with a shared UID
 * (android:sharedUserId, e.g. the Google Calendar Sync Adapter) has no grants in "dumpsys package
 * packages": they are listed under its shared user in "dumpsys package shared-users" (#1526).
 */
public final class InternetGrants {

    /** grep pattern for "dumpsys package packages" */
    public static final String PACKAGES_GREP = "'^  Package \\[|android.permission.INTERNET: granted=true'";
    /** grep pattern for "dumpsys package shared-users" */
    public static final String SHARED_USERS_GREP = "'^  SharedUser \\[|^    (appId|userId)=|android.permission.INTERNET: granted=true'";

    private static final String GRANTED = "android.permission.INTERNET: granted=true";
    private static final Pattern PACKAGE_LINE = Pattern.compile("^  Package \\[([^\\]]+)\\]");
    private static final Pattern SHARED_USER_LINE = Pattern.compile("^  SharedUser \\[");
    // "appId=" on newer Android, "userId=" on Android 11 and older
    private static final Pattern APP_ID_LINE = Pattern.compile("^    (?:appId|userId)=(\\d+)");

    private final Set<String> packages;
    private final Set<Integer> sharedAppIds;

    private InternetGrants(Set<String> packages, Set<Integer> sharedAppIds) {
        this.packages = packages;
        this.sharedAppIds = sharedAppIds;
    }

    /**
     * @param packagesOut    "dumpsys package packages" (grepped with {@link #PACKAGES_GREP} or not)
     * @param sharedUsersOut "dumpsys package shared-users" (grepped with {@link #SHARED_USERS_GREP}
     *                       or not), may be null
     * @return null if no grant was found at all (unknown: then nothing should be filtered out)
     */
    public static InternetGrants parse(List<String> packagesOut, List<String> sharedUsersOut) {
        Set<String> packages = new HashSet<>();
        if (packagesOut != null) {
            String current = null;
            for (String line : packagesOut) {
                Matcher m = PACKAGE_LINE.matcher(line);
                if (m.find()) {
                    current = m.group(1);
                } else if (current != null && line.contains(GRANTED)) {
                    packages.add(current);
                }
            }
        }
        Set<Integer> sharedAppIds = new HashSet<>();
        if (sharedUsersOut != null) {
            Integer appId = null;
            for (String line : sharedUsersOut) {
                if (SHARED_USER_LINE.matcher(line).find()) {
                    appId = null;
                    continue;
                }
                Matcher m = APP_ID_LINE.matcher(line);
                if (m.find()) {
                    try {
                        appId = Integer.parseInt(m.group(1));
                    } catch (NumberFormatException e) {
                        appId = null;
                    }
                } else if (appId != null && line.contains(GRANTED)) {
                    sharedAppIds.add(appId);
                }
            }
        }
        if (packages.isEmpty() && sharedAppIds.isEmpty()) {
            return null;
        }
        return new InternetGrants(packages, sharedAppIds);
    }

    /**
     * @return whether {@code packageName} (with {@code uid}, of any user) holds INTERNET
     */
    public boolean holds(String packageName, int uid) {
        return packages.contains(packageName) || sharedAppIds.contains(uid % 100000);
    }
}
