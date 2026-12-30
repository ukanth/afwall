package dev.ukanth.ufirewall.service;

import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;

import androidx.annotation.RequiresApi;

import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.widget.WidgetActionActivity;

/**
 * Quick settings tile that shows the active profile; a tap opens the profile picker, which asks
 * for the app lock. Unavailable while profiles are turned off.
 */
@RequiresApi(api = Build.VERSION_CODES.N)
public class ProfileTileService extends BaseTileService {

    private static final int REQUEST_CODE = 11;

    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean profiles = G.enableMultiProfile();
        // the compact quick settings row only shows the label
        tile.setLabel(profiles ? ProfileHelper.displayName(this, G.activeProfile())
                : getString(R.string.tile_profile_label));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(getString(profiles ? R.string.tile_profile_label : R.string.off));
        }
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_menu_profile));
        tile.setState(profiles ? Tile.STATE_ACTIVE : Tile.STATE_UNAVAILABLE);
        tile.updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (G.enableMultiProfile()) {
            launch(REQUEST_CODE, WidgetActionActivity.profileIntent(this));
        }
    }
}
