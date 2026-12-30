package dev.ukanth.ufirewall.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.widget.CompoundButtonCompat;

import dev.ukanth.ufirewall.Api;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.log.Log;

public final class ThemeHelper {

    private ThemeHelper() {}

    public static void applyTheme(Activity activity) {
        apply(activity);
    }

    public static void apply(Activity activity) {
        if (activity == null) return;
        activity.setTheme(G.getSelectedThemeStyle(activity));
        try {
            applyCustomColors(activity);
        } catch (Exception e) {
            Log.e(G.TAG, "Unable to apply custom theme colors", e);
            Api.toast(activity, activity.getText(R.string.theme_apply_error), Toast.LENGTH_LONG);
        }
    }

    public static Drawable defaultAndroidIcon(Context context) {
        if (context == null) return null;
        Drawable drawable = ContextCompat.getDrawable(context, R.drawable.ic_unknown);
        if (drawable == null) return null;
        drawable = DrawableCompat.wrap(drawable.mutate());
        DrawableCompat.setTint(drawable, G.defaultIconColor(context));
        return drawable;
    }

    private static void applyCustomColors(Activity activity) {
        Window window = activity.getWindow();
        if (window == null) return;

        applySystemBars(activity, window);

        if (!G.isCustomThemeActive(activity)) return;

        View content = window.getDecorView().findViewById(android.R.id.content);
        if (content instanceof ViewGroup) {
            ViewGroup root = (ViewGroup) content;
            if (root.getChildCount() > 0) {
                root.getChildAt(0).setBackgroundColor(G.backgroundColor(activity));
            } else {
                root.setBackgroundColor(G.backgroundColor(activity));
            }
            applyToChildren(root, activity);
        }
        Log.i(G.TAG, "Applied custom theme colors");
    }

    private static void applySystemBars(Context context, Window window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            int systemBarColor = G.primaryDarkColor(context);
            window.setStatusBarColor(systemBarColor);
            window.setNavigationBarColor(systemBarColor);
        }
    }

    private static void applyToChildren(ViewGroup parent, Context context) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            applyToView(child, context);
            if (child instanceof ViewGroup) {
                applyToChildren((ViewGroup) child, context);
            }
        }
    }

    private static void applyToView(View view, Context context) {
        if (view instanceof Toolbar) {
            Toolbar toolbar = (Toolbar) view;
            toolbar.setBackgroundColor(G.primaryColor(context));
            toolbar.setTitleTextColor(G.textPrimaryColor(context));
            toolbar.setSubtitleTextColor(G.textSecondaryColor(context));
        } else if (view instanceof CardView) {
            ((CardView) view).setCardBackgroundColor(G.backgroundColor(context));
        } else if (view instanceof ListView) {
            view.setBackgroundColor(G.backgroundColor(context));
        } else if (view instanceof TextView) {
            ((TextView) view).setTextColor(G.textPrimaryColor(context));
        }

        if (view instanceof CompoundButton) {
            CompoundButtonCompat.setButtonTintList((CompoundButton) view, controlTint(context));
        }
    }

    /** The e-paper theme: black and white only. */
    public static boolean isHighContrast(Context context) {
        return "LHC".equals(G.getEffectiveSelectedTheme(context)) && !G.isCustomThemeActive(context);
    }

    private static boolean isLight(Context context) {
        return ColorUtils.calculateLuminance(G.backgroundColor(context)) > 0.5;
    }

    private static int pick(Context context, int light, int dark) {
        return isHighContrast(context) ? Color.BLACK : isLight(context) ? light : dark;
    }

    /** Background of a card, a little off the screen's background. */
    public static int cardColor(Context context) {
        return isHighContrast(context) ? Color.WHITE
                : ColorUtils.blendARGB(G.backgroundColor(context), G.textPrimaryColor(context), 0.06f);
    }

    public static int allowedColor(Context context) {
        return pick(context, 0xFF2E7D32, 0xFF81C784);
    }

    public static int blockedColor(Context context) {
        return pick(context, 0xFFC62828, 0xFFFFAB91);
    }

    public static int wifiColor(Context context) {
        return pick(context, 0xFF1565C0, 0xFF90CAF9);
    }

    public static int mobileColor(Context context) {
        return isHighContrast(context) ? Color.GRAY : pick(context, 0xFFEF6C00, 0xFFFFD740);
    }

    /** Text that can be tapped: the accent color, unless it can't be read on the card. */
    public static int linkColor(Context context) {
        int accent = ColorUtils.setAlphaComponent(G.accentColor(context), 255);
        return ColorUtils.calculateContrast(accent, cardColor(context)) >= 3
                ? accent : G.textPrimaryColor(context);
    }

    static ColorStateList controlTint(Context context) {
        return new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{
                        G.accentColor(context),
                        G.textSecondaryColor(context)
                });
    }
}
