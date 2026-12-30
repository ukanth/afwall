package dev.ukanth.ufirewall.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.profiles.ProfileHelper;
import dev.ukanth.ufirewall.util.G;

/**
 * Panel widget: shows if the firewall is on and the active profile; a tap opens the panel of
 * {@link WidgetActionActivity} to change them.
 */
public class ToggleWidget extends AppWidgetProvider {

    // the status widget uses 0, the notifications and quick settings tiles others
    private static final int REQUEST_CODE = 12;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        show(context, manager, ids);
    }

    /**
     * Redraw every panel widget from the current state.
     */
    public static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) {
            return; // device without widgets
        }
        for (Class<?> provider : new Class<?>[]{ToggleWidget.class, ToggleWidgetOld.class}) {
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, provider));
            if (ids != null && ids.length > 0) {
                show(context, manager, ids);
            }
        }
    }

    private static void show(Context context, AppWidgetManager manager, int[] ids) {
        boolean enabled = Api.isEnabled(context);
        String description = context.getString(enabled ? R.string.active : R.string.inactive);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.panel_widget);
        views.setImageViewResource(R.id.panel_widget_icon, enabled ? R.drawable.widget_on : R.drawable.widget_off);
        if (G.enableMultiProfile()) {
            String profile = ProfileHelper.displayName(context, G.activeProfile());
            views.setTextViewText(R.id.panel_widget_profile, profile);
            views.setViewVisibility(R.id.panel_widget_profile, View.VISIBLE);
            description += ", " + profile;
        } else {
            views.setViewVisibility(R.id.panel_widget_profile, View.GONE);
        }
        views.setContentDescription(R.id.panel_widget, description);
        views.setOnClickPendingIntent(R.id.panel_widget, PendingIntent.getActivity(context, REQUEST_CODE,
                WidgetActionActivity.panelIntent(context),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        manager.updateAppWidget(ids, views);
    }
}
