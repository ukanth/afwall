package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class InternetGrantsTest {

    // "dumpsys package packages" (Android 16): a shared-UID package has no grants of its own
    private static final List<String> PACKAGES = Arrays.asList(
            "Packages:",
            "  Package [com.google.android.syncadapters.calendar] (b5315a7):",
            "    appId=10170",
            "    sharedUser=SharedUserSetting{9f68cad com.google.android.calendar.uid.shared/10170}",
            "  Package [com.example.browser] (1a2b3c4):",
            "    appId=10250",
            "    install permissions:",
            "      android.permission.INTERNET: granted=true",
            "  Package [com.example.offline] (5d6e7f8):",
            "    appId=10251",
            "    install permissions:",
            "      android.permission.VIBRATE: granted=true");

    // "dumpsys package shared-users"
    private static final List<String> SHARED_USERS = Arrays.asList(
            "  SharedUser [android.uid.nfc] (7d6a8e7):",
            "    appId=1027",
            "    install permissions:",
            "      android.permission.INTERNET: granted=true",
            "  SharedUser [com.google.android.calendar.uid.shared] (9f68cad):",
            "    appId=10170",
            "    Packages",
            "      PackageSetting{b5315a7 com.google.android.syncadapters.calendar/10170}",
            "    install permissions:",
            "      android.permission.USE_CREDENTIALS: granted=true",
            "      android.permission.INTERNET: granted=true",
            "  SharedUser [com.example.nonet.shared] (1111111):",
            "    appId=10300",
            "    install permissions:",
            "      android.permission.VIBRATE: granted=true");

    @Test
    public void sharedUidPackageHoldsInternetOfItsSharedUser() {
        InternetGrants g = InternetGrants.parse(PACKAGES, SHARED_USERS);
        assertNotNull(g);
        assertTrue(g.holds("com.google.android.syncadapters.calendar", 10170));
        // the same app in a work profile / Private Space
        assertTrue(g.holds("com.google.android.syncadapters.calendar", 1010170));
    }

    @Test
    public void android11SharedUserHasUserIdInsteadOfAppId() {
        // "dumpsys package shared-users" on Android 11 (Xiaomi, MIUI 12)
        List<String> shared = Arrays.asList(
                "  SharedUser [com.google.android.calendar.uid.shared] (12ae692):",
                "    userId=10132",
                "    Packages",
                "      PackageSetting{91b48da com.google.android.syncadapters.calendar/10132}",
                "    install permissions:",
                "      android.permission.INTERNET: granted=true");
        InternetGrants g = InternetGrants.parse(PACKAGES, shared);
        assertTrue(g.holds("com.google.android.syncadapters.calendar", 10132));
    }

    @Test
    public void packageGrants() {
        InternetGrants g = InternetGrants.parse(PACKAGES, SHARED_USERS);
        assertTrue(g.holds("com.example.browser", 10250));
        assertFalse(g.holds("com.example.offline", 10251));
        assertFalse(g.holds("com.example.nonet", 10300));
    }

    @Test
    public void withoutSharedUsersOnlyPackageGrants() {
        InternetGrants g = InternetGrants.parse(PACKAGES, null);
        assertTrue(g.holds("com.example.browser", 10250));
        assertFalse(g.holds("com.google.android.syncadapters.calendar", 10170));
    }

    @Test
    public void unknownWhenNothingGranted() {
        assertNull(InternetGrants.parse(Collections.emptyList(), Collections.emptyList()));
        assertNull(InternetGrants.parse(null, null));
    }
}
