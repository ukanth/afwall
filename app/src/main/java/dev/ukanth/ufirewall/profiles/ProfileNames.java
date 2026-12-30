package dev.ukanth.ufirewall.profiles;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Names and identifiers of profiles. The name is free text; the identifier is the name of the
 * preference file with the profile's rules and part of the names of its direct rules
 * ("direct-rule:&lt;identifier&gt;:&lt;uid&gt;: ..."), so it can't be.
 * <p>
 * Kept free of Android dependencies so it can be unit tested.
 */
public final class ProfileNames {

    // preference files that aren't profiles made by the user
    private static final Set<String> RESERVED = new HashSet<>(Arrays.asList("AFWallPrefs", "AFWallStatus"));

    /** Tells which identifiers are in use. */
    public interface Taken {
        boolean isTaken(String identifier);
    }

    private ProfileNames() {
    }

    /**
     * @return false for an identifier that can't be a preference file name (older versions made
     * them from names like "Home/Work"; opening such a file throws)
     */
    public static boolean isUsable(String identifier) {
        return identifier != null && !identifier.trim().isEmpty()
                && identifier.indexOf('/') < 0 && identifier.indexOf('\0') < 0;
    }

    /**
     * @return a free identifier for a new profile called {@code name}
     */
    public static String newIdentifier(String name, Taken taken) {
        String base = name == null ? "" : name.replaceAll("[^A-Za-z0-9_-]", "");
        if (base.length() > 40) {
            base = base.substring(0, 40);
        }
        // only digits would read as the UID of a direct rule without a profile
        if (!base.matches(".*[A-Za-z].*")) {
            base = "profile" + base;
        }
        String identifier = base;
        for (int i = 2; RESERVED.contains(identifier) || taken.isTaken(identifier); i++) {
            identifier = base + "_" + i;
        }
        return identifier;
    }

    /**
     * @return true if {@code name} is one of {@code others}, ignoring case and spaces around it
     */
    public static boolean isDuplicate(String name, Collection<String> others) {
        for (String other : others) {
            if (other != null && other.trim().equalsIgnoreCase(name.trim())) {
                return true;
            }
        }
        return false;
    }
}
