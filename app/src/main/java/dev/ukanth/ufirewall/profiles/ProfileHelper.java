package dev.ukanth.ufirewall.profiles;

import android.content.Context;
import android.content.SharedPreferences;

import com.raizlabs.android.dbflow.config.FlowConfig;
import com.raizlabs.android.dbflow.config.FlowManager;
import com.raizlabs.android.dbflow.sql.language.SQLite;
import com.raizlabs.android.dbflow.structure.database.DatabaseWrapper;
import com.raizlabs.android.dbflow.structure.database.transaction.ITransaction;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.log.Log;
import dev.ukanth.ufirewall.service.RootCommand;
import dev.ukanth.ufirewall.util.AppRuleHelper;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.UidListParser;

/**
 * Created by ukanth on 31/7/15.
 */
public class ProfileHelper {

    private static final String TAG = "AFWall";

    public static void storeProfile(final ProfileData profile, Context ctx, ProfileData parentProfile) {
        try {
            FlowManager.getDatabase(ProfilesDatabase.class).beginTransactionAsync(new ITransaction() {
                @Override
                public void execute(DatabaseWrapper databaseWrapper) {
                    profile.save(databaseWrapper);
                }
            }).build().execute();
        } catch (IllegalStateException e) {
            if (e.getMessage().contains("connection pool has been closed")) {
                //reconnect logic
                try {
                    FlowManager.init(new FlowConfig.Builder(ctx).build());
                } catch (Exception de) {
                    Log.i(TAG, "Exception while saving profile data:" + e.getLocalizedMessage());
                }
            }
            Log.i(TAG, "Exception while saving profile data:" + e.getLocalizedMessage());
        } catch (Exception e) {
            Log.i(TAG, "Exception while saving profile data:" + e.getLocalizedMessage());
        }
    }

    public static List<ProfileData> getProfiles() {

        return SQLite.select()
                .from(ProfileData.class)
                .queryList();
    }


    public static ProfileData getProfileByName(String profileName) {
        return SQLite.select()
                .from(ProfileData.class).where(ProfileData_Table.name.eq(profileName))
                .querySingle();
    }

    public static ProfileData getProfileByIdentifier(String identifier) {
        return SQLite.select()
                .from(ProfileData.class).where(ProfileData_Table.identifier.eq(identifier))
                .querySingle();
    }

    /**
     * Add a profile with its own, new identifier.
     */
    public static ProfileData create(Context ctx, String name) {
        ProfileData data = new ProfileData(name.trim(), newIdentifier(ctx, name));
        data.save();
        return data;
    }

    private static String newIdentifier(Context ctx, String name) {
        return ProfileNames.newIdentifier(name, id -> getProfileByIdentifier(id) != null
                || new File(ctx.getFilesDir().getParent(), "shared_prefs/" + id + ".xml").exists());
    }

    /**
     * Copy a profile's rules (app lists and settings, and the per-app rules) to another profile,
     * replacing what it had.
     */
    public static void copyRules(Context ctx, String fromIdentifier, String toIdentifier) {
        SharedPreferences from = ctx.getSharedPreferences(fromIdentifier, Context.MODE_PRIVATE);
        SharedPreferences.Editor to = ctx.getSharedPreferences(toIdentifier, Context.MODE_PRIVATE).edit().clear();
        Api.copySharedPreferences(from, to);
        AppRuleHelper.copyRulesToProfile(fromIdentifier, toIdentifier);
    }

    /**
     * Rename a profile; the identifier (used by its rules, backups and Tasker actions) stays.
     */
    public static void rename(String identifier, String name) {
        if (Api.DEFAULT_PREFS_NAME.equals(identifier)) {
            G.gPrefs.edit().putString("default", name.trim()).apply();
            return;
        }
        ProfileData data = getProfileByIdentifier(identifier);
        if (data != null) {
            data.setName(name.trim());
            data.save();
        }
    }

    /**
     * @return true if the profile is selected, or its rules are the ones loaded
     */
    public static boolean isInUse(String identifier) {
        return identifier.equals(G.storedProfile()) || identifier.equals(G.appliedProfile());
    }

    /**
     * @return the profile to use instead when {@code identifier} is deleted
     */
    public static String fallbackFor(String identifier) {
        String stored = G.storedProfile();
        if (!identifier.equals(stored)) {
            return stored;
        }
        // it was only selected (e.g. to edit it): go back to the profile that is applied
        String applied = G.appliedProfile();
        return applied != null && !applied.equals(identifier) ? applied : Api.DEFAULT_PREFS_NAME;
    }

    /**
     * Delete a profile and its rules. If it is in use, {@link #fallbackFor} takes over first, and
     * its rules are applied when the deleted ones were loaded.
     */
    public static void delete(Context ctx, String identifier) {
        if (Api.DEFAULT_PREFS_NAME.equals(identifier)) {
            return;
        }
        ProfileData data = getProfileByIdentifier(identifier);
        String applied = G.appliedProfile();
        boolean loaded = identifier.equals(applied) || (applied == null && identifier.equals(G.storedProfile()));
        if (identifier.equals(G.storedProfile())) {
            G.storedProfile(fallbackFor(identifier));
            G.reloadProfile();
        }
        if (data != null) {
            data.delete();
        }
        // also empties the copy that is cached in memory
        ctx.getSharedPreferences(identifier, Context.MODE_PRIVATE).edit().clear().commit();
        G.clearSharedPreferences(ctx, identifier);
        AppRuleHelper.deleteRulesForProfile(identifier);
        if (loaded) {
            G.appliedProfile(null);
            Api.setRulesUpToDate(false);
            if (Api.isEnabled(ctx)) {
                Api.applySavedIptablesRules(ctx.getApplicationContext(), true, new RootCommand()
                        .setSuccessToast(R.string.rules_applied)
                        .setFailureToast(R.string.error_apply));
            }
        }
    }

    /**
     * Older versions made the identifier from the name without checking it: it could be impossible
     * as a file name (AFWall+ crashed when the profile was selected), or the same as that of
     * another profile, so that both shared one set of rules. Such profiles get their own
     * identifier and a copy of the rules they showed; all others are left alone.
     */
    public static void repairProfiles(Context ctx) {
        try {
            boolean changed = false;
            Set<String> seen = new HashSet<>();
            seen.add(Api.DEFAULT_PREFS_NAME);
            for (ProfileData data : getProfiles()) {
                String old = data.getIdentifier();
                boolean usable = ProfileNames.isUsable(old);
                if (usable && seen.add(old)) {
                    continue;
                }
                String identifier = newIdentifier(ctx, data.getName());
                if (usable) {
                    copyRules(ctx, old, identifier);
                } else if (old != null && old.isEmpty()) {
                    Api.copySharedPreferences(ctx.getSharedPreferences(old, Context.MODE_PRIVATE),
                            ctx.getSharedPreferences(identifier, Context.MODE_PRIVATE).edit());
                }
                if (data.getName() == null || data.getName().trim().isEmpty()) {
                    data.setName(identifier);
                }
                data.setIdentifier(identifier);
                data.save();
                seen.add(identifier);
                if (!usable && old != null && old.equals(G.storedProfile())) {
                    G.storedProfile(identifier);
                }
                changed = true;
                Log.i(TAG, "Gave profile " + data.getName() + " its own identifier");
            }
            if (changed) {
                G.reloadPrefs();
            }
        } catch (Exception e) {
            Log.e(TAG, "Unable to check the profiles", e);
        }
    }

    /**
     * @return names of all profiles, except the one with this identifier (may be null)
     */
    public static List<String> namesExcept(Context ctx, String identifier) {
        List<String> names = new ArrayList<>();
        if (!Api.DEFAULT_PREFS_NAME.equals(identifier)) {
            names.add(displayName(ctx, Api.DEFAULT_PREFS_NAME));
        }
        for (ProfileData data : getProfiles()) {
            if (!data.getIdentifier().equals(identifier)) {
                names.add(data.getName());
            }
        }
        return names;
    }

    /**
     * @return all profiles, the default one first
     */
    public static List<ProfileData> getAll(Context ctx) {
        List<ProfileData> all = new ArrayList<>();
        all.add(new ProfileData(displayName(ctx, Api.DEFAULT_PREFS_NAME), Api.DEFAULT_PREFS_NAME));
        all.addAll(getProfiles());
        return all;
    }

    /**
     * @return the mode and the number of selected apps, e.g. "Allow selected (18)"
     */
    public static String summary(Context ctx, String identifier) {
        SharedPreferences prefs = ctx.getSharedPreferences(identifier, Context.MODE_PRIVATE);
        Set<Integer> apps = new HashSet<>();
        for (String key : new String[]{Api.PREF_WIFI_PKG_UIDS, Api.PREF_3G_PKG_UIDS, Api.PREF_ROAMING_PKG_UIDS,
                Api.PREF_VPN_PKG_UIDS, Api.PREF_TETHER_PKG_UIDS, Api.PREF_LAN_PKG_UIDS, Api.PREF_TOR_PKG_UIDS}) {
            apps.addAll(UidListParser.parse(prefs.getString(key, "")));
        }
        boolean whitelist = Api.MODE_WHITELIST.equals(prefs.getString(Api.PREF_MODE, Api.MODE_WHITELIST));
        return ctx.getString(whitelist ? R.string.mode_whitelist : R.string.mode_blacklist) + " (" + apps.size() + ")";
    }

    private static final String LEGACY_PROFILE_PREFIX = "AFWallProfile";
    // comma-separated custom profile names of the old profile model
    private static final String LEGACY_ADDITIONAL_PROFILES = "plusprofiles";

    /**
     * Move the profiles of the old model (fixed Profile 1-3, custom names kept in the "profile1..3"
     * preferences, plus the "plusprofiles" list) into the profile database, once. The rules stay
     * in their preference files, which are keyed by the identifier, so they are not touched.
     * Profiles that are already in the database are skipped, so it is safe to run again after a
     * partial failure.
     * <p>
     * Profile 1-3 always existed in the old model; they are only carried over when they may be in
     * use, so a new install doesn't start with three empty profiles.
     */
    public static void migrateProfiles(Context ctx) {
        if (G.isProfileMigrated()) {
            return;
        }
        try {
            for (int i = 1; i <= 3; i++) {
                String identifier = LEGACY_PROFILE_PREFIX + i;
                boolean hasRules = new File(ctx.getFilesDir().getParent(), "shared_prefs/" + identifier + ".xml").exists();
                boolean renamed = !G.gPrefs.getString("profile" + i, "").trim().isEmpty();
                if (G.enableMultiProfile() || hasRules || renamed) {
                    ensureProfile(ctx, identifier);
                }
            }
            String additional = G.gPrefs.getString(LEGACY_ADDITIONAL_PROFILES, "");
            for (String name : additional.split("\\s*,\\s*")) {
                if (!name.trim().isEmpty()) {
                    ensureProfile(ctx, name.trim());
                }
            }
            G.isProfileMigrated(true);
            Log.i(TAG, "Profiles migrated to the profile database");
        } catch (Exception e) {
            Log.e(TAG, "Profile migration failed; will retry on next start", e);
        }
    }

    /**
     * Make sure a profile with this identifier exists. A missing one is created with its old-model
     * name: the custom name of Profile 1-3, otherwise the identifier itself.
     */
    public static void ensureProfile(Context ctx, String identifier) {
        if (getProfileByIdentifier(identifier) != null) {
            return;
        }
        String name = identifier;
        if (identifier.startsWith(LEGACY_PROFILE_PREFIX)) {
            String suffix = identifier.substring(LEGACY_PROFILE_PREFIX.length());
            int resId = 0;
            switch (suffix) {
                case "1":
                    resId = R.string.profile1;
                    break;
                case "2":
                    resId = R.string.profile2;
                    break;
                case "3":
                    resId = R.string.profile3;
                    break;
            }
            if (resId != 0) {
                name = G.gPrefs.getString("profile" + suffix, "");
                if (name.trim().isEmpty()) {
                    name = ctx.getString(resId);
                }
            }
        }
        new ProfileData(name, identifier).save();
    }

    /**
     * @return the name to show for a profile identifier ("AFWallPrefs" is the default profile)
     */
    public static String displayName(Context ctx, String identifier) {
        if (identifier == null || Api.DEFAULT_PREFS_NAME.equals(identifier)) {
            String name = G.gPrefs.getString("default", "");
            return name == null || name.trim().isEmpty() ? ctx.getString(R.string.defaultProfile) : name;
        }
        try {
            ProfileData data = getProfileByIdentifier(identifier);
            if (data != null && data.getName() != null) {
                return data.getName();
            }
        } catch (Exception e) {
            Log.w(TAG, "Unable to read profile " + identifier + ": " + e.getMessage());
        }
        return identifier;
    }

    /**
     * @return identifier of the profile named {@code name}. If there is none it is created, with
     * {@code preferredIdentifier} when that is free (so a restore keeps the identifiers), otherwise
     * with a new one. Null if {@code name} is empty.
     */
    public static String ensureProfile(String name, String preferredIdentifier) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        ProfileData data = getProfileByName(name);
        if (data != null) {
            return data.getIdentifier();
        }
        String identifier = ProfileNames.isUsable(preferredIdentifier)
                && !Api.DEFAULT_PREFS_NAME.equals(preferredIdentifier)
                && getProfileByIdentifier(preferredIdentifier) == null
                ? preferredIdentifier : newIdentifier(G.getContext(), name);
        new ProfileData(name, identifier).save();
        return identifier;
    }

    /**
     * @return identifier of the profile with this name, created (like a profile added by the user)
     * if it doesn't exist
     */
    public static String ensureProfileNamed(String name) {
        ProfileData data = getProfileByName(name);
        if (data == null) {
            data = create(G.getContext(), name);
        }
        return data.getIdentifier();
    }
}
