package dev.ukanth.ufirewall.activity;

import android.os.Bundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.Toolbar;

import com.afollestad.materialdialogs.MaterialDialog;

import java.util.ArrayList;
import java.util.List;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.profiles.ProfileAdapter;
import dev.ukanth.ufirewall.profiles.ProfileData;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.profiles.ProfileNames;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.Notifications;
import dev.ukanth.ufirewall.util.ThemeHelper;

/**
 * Add, clone, rename and delete profiles.
 * <p>
 * Created by ukanth on 31/7/15.
 */
public class ProfileActivity extends AppCompatActivity {

    /** open with the "Add profile" dialog */
    public static final String EXTRA_ADD = "add";

    private static final int MENU_ADD = 100;
    private static final int MENU_DELETE = 102;
    private static final int MENU_RENAME = 103;
    private static final int MENU_CLONE = 104;

    private final List<ProfileData> profiles = new ArrayList<>();
    private ProfileAdapter profileAdapter;

    private interface NameChosen {
        void onName(String name, boolean checked);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeHelper.applyTheme(this);
        setContentView(R.layout.profile_main);

        Toolbar toolbar = findViewById(R.id.profile_toolbar);
        setSupportActionBar(toolbar);
        setTitle(R.string.manage_profiles);

        getSupportActionBar().setHomeButtonEnabled(true);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        ListView listView = findViewById(R.id.listProfileView);
        profileAdapter = new ProfileAdapter(profiles, this);
        listView.setAdapter(profileAdapter);
        listView.setOnItemClickListener((parent, view, position, id) -> showMenu(view, profiles.get(position)));
        reload();

        if (savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_ADD, false)) {
            addProfile();
        }
    }

    private void reload() {
        profiles.clear();
        profiles.addAll(ProfileHelper.getAll(this));
        profileAdapter.notifyDataSetChanged();
        // they show the profile's name
        Notifications.refreshStatus(getApplicationContext());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, MENU_ADD, 0, getString(R.string.profile_add)).setIcon(R.drawable.plus)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_ADD) {
            addProfile();
            return true;
        } else if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showMenu(View row, ProfileData profile) {
        PopupMenu popup = new PopupMenu(this, row.findViewById(R.id.pro_menu));
        popup.getMenu().add(0, MENU_RENAME, 0, R.string.rename);
        popup.getMenu().add(0, MENU_CLONE, 1, R.string.clone);
        if (!Api.DEFAULT_PREFS_NAME.equals(profile.getIdentifier())) {
            popup.getMenu().add(0, MENU_DELETE, 2, R.string.delete);
        }
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_RENAME:
                    renameProfile(profile);
                    return true;
                case MENU_CLONE:
                    cloneProfile(profile);
                    return true;
                case MENU_DELETE:
                    deleteProfile(profile);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void addProfile() {
        // a new profile starts from the active profile's rules unless unchecked (#1443)
        final String current = G.enableMultiProfile() ? G.storedProfile() : Api.DEFAULT_PREFS_NAME;
        askName(R.string.profile_add, "", null,
                getString(R.string.profile_copy_current, ProfileHelper.displayName(this, current)), (name, copy) -> {
                    ProfileData added = ProfileHelper.create(this, name);
                    if (copy) {
                        ProfileHelper.copyRules(this, current, added.getIdentifier());
                    }
                });
    }

    private void cloneProfile(ProfileData profile) {
        if (!G.isDoKey(getApplicationContext()) && !G.isDonate()) {
            Api.donateDialog(this, true);
            return;
        }
        askName(R.string.clone, profile.getName(), null, null, (name, checked) -> ProfileHelper.copyRules(this,
                profile.getIdentifier(), ProfileHelper.create(this, name).getIdentifier()));
    }

    private void renameProfile(ProfileData profile) {
        askName(R.string.profile_rename, profile.getName(), profile.getIdentifier(), null,
                (name, checked) -> ProfileHelper.rename(profile.getIdentifier(), name));
    }

    /**
     * @param identifier the profile that is renamed (it can keep its name), or null
     * @param checkBox   text of a check box (checked), or null for none
     */
    private void askName(int title, String prefill, String identifier, String checkBox, NameChosen chosen) {
        MaterialDialog.Builder builder = new MaterialDialog.Builder(this)
                .title(title)
                .inputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
                // stays open while the name can't be used
                .autoDismiss(false)
                .negativeText(R.string.Cancel)
                .onNegative((dialog, which) -> dialog.dismiss())
                .input(getString(R.string.profile_name_empty), prefill, false, (dialog, input) -> {
                    String name = input.toString().trim();
                    if (name.isEmpty()) {
                        Api.toast(this, getString(R.string.profile_name_empty));
                    } else if (ProfileNames.isDuplicate(name, ProfileHelper.namesExcept(this, identifier))) {
                        Api.toast(this, getString(R.string.profile_duplicate));
                    } else {
                        dialog.dismiss();
                        chosen.onName(name, checkBox != null && dialog.isPromptCheckBoxChecked());
                        reload();
                    }
                });
        if (checkBox != null) {
            builder.checkBoxPrompt(checkBox, true, null);
        }
        builder.show();
    }

    private void deleteProfile(ProfileData profile) {
        String identifier = profile.getIdentifier();
        String message = getString(R.string.profile_delete_message, profile.getName());
        if (G.enableMultiProfile() && ProfileHelper.isInUse(identifier)) {
            message += "\n\n" + getString(R.string.profile_delete_in_use,
                    ProfileHelper.displayName(this, ProfileHelper.fallbackFor(identifier)));
        }
        new MaterialDialog.Builder(this)
                .title(R.string.delete)
                .content(message)
                .positiveText(R.string.delete)
                .negativeText(R.string.Cancel)
                .onPositive((dialog, which) -> {
                    ProfileHelper.delete(this, identifier);
                    reload();
                })
                .show();
    }
}
