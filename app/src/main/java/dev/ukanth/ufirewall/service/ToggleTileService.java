package dev.ukanth.ufirewall.service;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.quicksettings.Tile;

import androidx.annotation.RequiresApi;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.log.Log;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.util.FirewallActions;
import dev.ukanth.ufirewall.util.G;
import dev.ukanth.ufirewall.util.SecurityUtil;
import dev.ukanth.ufirewall.util.TapAgain;
import dev.ukanth.ufirewall.widget.WidgetActionActivity;

@RequiresApi(api = Build.VERSION_CODES.N)
public class ToggleTileService extends BaseTileService {

    private static final int REQUEST_CODE = 10;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable redraw = this::showState;
    private final TapAgain tapAgain = new TapAgain();

    /**
     * Ask the system to redraw the tile (it calls onStartListening) after the state changed.
     */
    public static void requestRefresh(Context ctx) {
        try {
            requestListeningState(ctx, new ComponentName(ctx, ToggleTileService.class));
        } catch (Exception e) {
            Log.w(G.TAG, "Unable to refresh the quick settings tile: " + e.getMessage());
        }
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        showState();
    }

    @Override
    public void onStopListening() {
        handler.removeCallbacks(redraw);
        tapAgain.reset(); // quick settings closed
        super.onStopListening();
    }

    private void showState() {
        handler.removeCallbacks(redraw);
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean enabled = Api.isEnabled(this);
        boolean busy = Api.isApplyInProgress() || Api.isDisableInProgress();
        boolean waiting = !busy && enabled && tapAgain.isWaiting(SystemClock.elapsedRealtime());
        String label = getString(R.string.app_name).trim();
        String subtitle = stateText(enabled);
        String oldLabel = getString(enabled ? R.string.active : R.string.inactive); // no subtitle there
        if (busy) {
            label = oldLabel = getString(R.string.notif_applying);
            handler.postDelayed(redraw, 500);
        } else if (waiting) {
            // the compact quick settings row only shows the label, and little of a long one
            label = getString(R.string.tile_disable);
            subtitle = oldLabel = getString(R.string.tile_tap_again);
            handler.postDelayed(redraw, TapAgain.WINDOW_MS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setLabel(label);
            tile.setSubtitle(subtitle);
        } else {
            tile.setLabel(oldLabel);
        }
        // small tiles have no text: the icon changes too
        tile.setIcon(Icon.createWithResource(this, waiting ? R.drawable.notification_warn
                : enabled ? R.drawable.notification : R.drawable.notification_error));
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    private String stateText(boolean enabled) {
        if (!enabled) {
            return getString(R.string.off);
        }
        String on = getString(R.string.tile_on);
        return G.enableMultiProfile() ? on + " · " + ProfileHelper.displayName(this, G.activeProfile()) : on;
    }

    @Override
    public void onClick() {
        super.onClick();
        final boolean enable = !Api.isEnabled(this);
        if (Api.isDisableInProgress() || (enable && Api.isApplyInProgress())) {
            return; // already on its way
        }
        boolean confirm = !enable && G.enableConfirm();
        // quick settings are reachable on the lock screen: don't change the firewall there
        boolean phoneLocked = isLocked();
        if (SecurityUtil.activeLock(this) != SecurityUtil.Lock.NONE || (confirm && phoneLocked)) {
            // the app lock needs a screen; so does the confirmation here, because unlocking closes
            // quick settings before a second tap
            launch(REQUEST_CODE, WidgetActionActivity.toggleIntent(this));
        } else if (phoneLocked) {
            unlockAndRun(() -> setEnabled(enable));
        } else if (confirm && !tapAgain.tap(SystemClock.elapsedRealtime())) {
            showState();
        } else {
            setEnabled(enable);
        }
    }

    private void setEnabled(boolean enable) {
        FirewallActions.setEnabled(this, enable, true, ok -> {
            // the tile may no longer be listening: have it redrawn from the real state
            requestRefresh(getApplicationContext());
        });
        showState();
    }
}
