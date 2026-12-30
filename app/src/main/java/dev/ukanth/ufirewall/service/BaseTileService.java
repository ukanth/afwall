package dev.ukanth.ufirewall.service;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;

/**
 * What the quick settings tiles share.
 */
@RequiresApi(api = Build.VERSION_CODES.N)
abstract class BaseTileService extends TileService {

    /**
     * Close quick settings and open a screen. On the lock screen Android asks to unlock first;
     * don't call this from unlockAndRun(), the lock screen is still closing then and the request
     * gets lost (Android 16).
     *
     * @param requestCode different for each tile: the intents only differ in their extras, so
     *                    with the same code one would replace the other (the status widget uses 0)
     */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    void launch(int requestCode, Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, requestCode, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
