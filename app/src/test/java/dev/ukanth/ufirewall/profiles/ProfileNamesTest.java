package dev.ukanth.ufirewall.profiles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import dev.ukanth.ufirewall.util.AppRuleHelper;

public class ProfileNamesTest {

    private final Set<String> taken = new HashSet<>();

    private String id(String name) {
        String id = ProfileNames.newIdentifier(name, taken::contains);
        assertTrue(taken.add(id));
        return id;
    }

    @Test
    public void ordinaryNamesKeepTheirIdentifier() {
        assertEquals("Work", id("Work"));
        assertEquals("MyHome", id("My Home"));
    }

    @Test
    public void sameIdentifierIsNeverGivenTwice() {
        assertEquals("MyWork", id("My Work"));
        assertEquals("MyWork_2", id("MyWork"));
        assertEquals("MyWork_3", id("My  Work"));
    }

    @Test
    public void reservedFilesAreNotUsed() {
        assertEquals("AFWallPrefs_2", id("AFWallPrefs"));
        assertEquals("AFWallStatus_2", id("AFWall Status"));
    }

    @Test
    public void everyIdentifierIsAValidFileAndRuleName() {
        for (String name : new String[]{"Home/Work", "../x", "a:b", "2026", "", null, "工作", "🏠", "dst=1.2.3.4"}) {
            String id = id(name);
            assertTrue(id, ProfileNames.isUsable(id));
            AppRuleHelper.ParsedRule rule = AppRuleHelper.parseRuleName(AppRuleHelper.buildRuleName(
                    id, 10123, AppRuleHelper.ACTION_ALLOW, AppRuleHelper.NETWORK_ALL, "1.1.1.1", "tcp", "53"));
            assertEquals(id, rule.profile);
            assertEquals(10123, rule.uid);
        }
    }

    @Test
    public void unusableIdentifiers() {
        assertFalse(ProfileNames.isUsable("Home/Work"));
        assertFalse(ProfileNames.isUsable(""));
        assertFalse(ProfileNames.isUsable(null));
        assertTrue(ProfileNames.isUsable("AFWallProfile1"));
        assertTrue(ProfileNames.isUsable("a:b")); // existing ones keep working
    }

    @Test
    public void duplicateNames() {
        assertTrue(ProfileNames.isDuplicate(" work ", Arrays.asList("Default", "Work")));
        assertFalse(ProfileNames.isDuplicate("Work 2", Arrays.asList("Default", "Work", null)));
    }
}
