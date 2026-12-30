package dev.ukanth.ufirewall.profiles;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.List;

import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.util.G;

/**
 * Profiles with their mode and number of apps; the active one is marked.
 * <p>
 * Created by ukanth on 31/7/15.
 */
public class ProfileAdapter extends ArrayAdapter<ProfileData> {

    public ProfileAdapter(List<ProfileData> profiles, Context ctx) {
        super(ctx, R.layout.profile_layout, profiles);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView != null ? convertView
                : LayoutInflater.from(getContext()).inflate(R.layout.profile_layout, parent, false);
        ProfileData profile = getItem(position);
        String id = profile.getIdentifier();
        String summary = ProfileHelper.summary(getContext(), id);
        boolean active = G.enableMultiProfile() && id.equals(G.activeProfile());
        if (active) {
            summary = getContext().getString(R.string.profile_in_force) + " · " + summary;
        } else if (G.enableMultiProfile() && id.equals(G.storedProfile())) {
            summary = getContext().getString(R.string.profile_in_use) + ", "
                    + getContext().getString(R.string.profile_not_applied) + " · " + summary;
        }
        TextView name = row.findViewById(R.id.pro_name);
        name.setText(profile.getName());
        name.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        TextView summaryView = row.findViewById(R.id.pro_summary);
        summaryView.setText(summary);
        if (G.isCustomThemeActive(getContext())) {
            name.setTextColor(G.textPrimaryColor(getContext()));
            summaryView.setTextColor(G.textSecondaryColor(getContext()));
        }
        return row;
    }
}
