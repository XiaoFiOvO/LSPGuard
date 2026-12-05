package com.xiaofiovo.lspguard.container.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;

import java.util.Locale;

/**
 * Runtime accent color for the module UI. Android resources cannot be recolored at runtime, so
 * every accent-bearing view asks this class for its color after inflation.
 */
public final class ThemeManager {

    public static final String MODE_DEFAULT = "default";
    public static final String MODE_PRESET = "preset";
    public static final String MODE_CUSTOM = "custom";

    public static final int DEFAULT_COLOR = 0xFF1A73E8;

    public static final int[] PRESET_COLORS = {
        0xFF1A73E8, // blue
        0xFF188038, // green
        0xFF00796B, // teal
        0xFF7B1FA2, // purple
        0xFFC2185B, // pink
        0xFFE8710A, // orange
        0xFFD93025, // red
        0xFF3949AB  // indigo
    };

    private static final int[] PRESET_NAMES = {
        R.string.color_blue,
        R.string.color_green,
        R.string.color_teal,
        R.string.color_purple,
        R.string.color_pink,
        R.string.color_orange,
        R.string.color_red,
        R.string.color_indigo
    };

    private static boolean sNight;
    private static float sDensity;

    private static String sMode = MODE_DEFAULT;
    private static int sSeed = DEFAULT_COLOR;

    private static int sPrimary = DEFAULT_COLOR;
    private static int sOnPrimary = Color.WHITE;
    private static int sPrimaryContainer = 0xFFE8F0FE;
    private static int sOnPrimaryContainer = 0xFF174EA6;
    private static int sSurface;
    private static int sSurfaceVariant;
    private static int sOnSurface;
    private static int sOnSurfaceVariant;
    private static int sOutline;
    private static int sError;

    private ThemeManager() {
    }

    public static void init(Context context) {
        Resources res = context.getResources();
        sNight = (res.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
        sDensity = res.getDisplayMetrics().density;
        sSurface = res.getColor(R.color.surface);
        sSurfaceVariant = res.getColor(R.color.surface_variant);
        sOnSurface = res.getColor(R.color.on_surface);
        sOnSurfaceVariant = res.getColor(R.color.on_surface_variant);
        sOutline = res.getColor(R.color.outline);
        sError = res.getColor(R.color.error);

        SharedPreferences prefs = prefs(context);
        sMode = prefs.getString("color_mode", MODE_DEFAULT);
        sSeed = prefs.getInt("color_value", DEFAULT_COLOR);
        if (!MODE_CUSTOM.equals(sMode) && !MODE_PRESET.equals(sMode)) {
            sMode = MODE_DEFAULT;
        }
        computePalette();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    public static void saveColor(Context context, String mode, int color) {
        prefs(context).edit()
            .putString("color_mode", mode)
            .putInt("color_value", color)
            .apply();
    }

    private static void computePalette() {
        int seed = MODE_DEFAULT.equals(sMode) ? DEFAULT_COLOR : sSeed;
        int primary = ensureContrast(seed, sNight);
        sPrimary = primary;
        sOnPrimary = luminance(primary) > 0.48 ? 0xFF202124 : Color.WHITE;
        int surface = sNight ? 0xFF121212 : Color.WHITE;
        sPrimaryContainer = blend(primary, surface, sNight ? 0.74f : 0.86f);
        sOnPrimaryContainer = sNight
            ? blend(primary, Color.WHITE, 0.55f)
            : blend(primary, Color.BLACK, 0.42f);
    }

    private static int ensureContrast(int color, boolean night) {
        int result = color;
        double lum = luminance(result);
        if (night) {
            for (int i = 0; i < 16 && lum < 0.34; i++) {
                result = blend(result, Color.WHITE, 0.10f);
                lum = luminance(result);
            }
            for (int i = 0; i < 16 && lum > 0.76; i++) {
                result = blend(result, Color.BLACK, 0.08f);
                lum = luminance(result);
            }
        } else {
            for (int i = 0; i < 16 && lum > 0.18; i++) {
                result = blend(result, Color.BLACK, 0.10f);
                lum = luminance(result);
            }
            for (int i = 0; i < 16 && lum < 0.10; i++) {
                result = blend(result, Color.WHITE, 0.10f);
                lum = luminance(result);
            }
        }
        return result;
    }

    private static int blend(int from, int to, float ratio) {
        float inverse = 1f - ratio;
        int r = (int) (Color.red(from) * inverse + Color.red(to) * ratio);
        int g = (int) (Color.green(from) * inverse + Color.green(to) * ratio);
        int b = (int) (Color.blue(from) * inverse + Color.blue(to) * ratio);
        return Color.rgb(r, g, b);
    }

    private static double luminance(int color) {
        double r = channel(Color.red(color) / 255.0);
        double g = channel(Color.green(color) / 255.0);
        double b = channel(Color.blue(color) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(double value) {
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    public static boolean isNight() {
        return sNight;
    }

    public static int primary() {
        return sPrimary;
    }

    public static int onPrimary() {
        return sOnPrimary;
    }

    public static int primaryContainer() {
        return sPrimaryContainer;
    }

    public static int onPrimaryContainer() {
        return sOnPrimaryContainer;
    }

    public static int surface() {
        return sSurface;
    }

    public static int surfaceVariant() {
        return sSurfaceVariant;
    }

    public static int onSurface() {
        return sOnSurface;
    }

    public static int onSurfaceVariant() {
        return sOnSurfaceVariant;
    }

    public static int outline() {
        return sOutline;
    }

    public static int error() {
        return sError;
    }

    public static String colorMode() {
        return sMode;
    }

    public static int colorSeed() {
        return MODE_DEFAULT.equals(sMode) ? DEFAULT_COLOR : sSeed;
    }

    public static String colorLabel(Context context) {
        if (MODE_CUSTOM.equals(sMode)) {
            return String.format(Locale.US, "#%06X", 0xFFFFFF & sSeed);
        }
        if (MODE_PRESET.equals(sMode)) {
            for (int i = 0; i < PRESET_COLORS.length; i++) {
                if (PRESET_COLORS[i] == sSeed) {
                    return context.getString(PRESET_NAMES[i]);
                }
            }
        }
        return context.getString(R.string.color_default_name);
    }

    public static GradientDrawable navPill(boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(selected ? sPrimaryContainer : Color.TRANSPARENT);
        drawable.setCornerRadius(dp(16));
        return drawable;
    }

    public static GradientDrawable chip(boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(selected ? sPrimaryContainer : Color.TRANSPARENT);
        drawable.setCornerRadius(dp(8));
        drawable.setStroke(Math.max(1, Math.round(dp(1))), selected ? sPrimaryContainer : sOutline);
        return drawable;
    }

    public static GradientDrawable swatch(int color, boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        drawable.setStroke(Math.max(1, Math.round(dp(selected ? 3 : 1))),
            selected ? sPrimary : sOutline);
        return drawable;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    public static void applySwitch(Switch view) {
        int[][] states = new int[][]{
            new int[]{android.R.attr.state_checked},
            new int[]{}
        };
        view.setThumbTintList(new ColorStateList(states,
            new int[]{Color.WHITE, sOnSurfaceVariant}));
        view.setTrackTintList(new ColorStateList(states,
            new int[]{sPrimary, sOutline}));
    }

    public static void applyPrimaryButton(TextView view) {
        view.setBackgroundTintList(ColorStateList.valueOf(sPrimary));
        view.setTextColor(sOnPrimary);
    }

    public static void applyTonalButton(TextView view) {
        view.setBackgroundTintList(ColorStateList.valueOf(sPrimaryContainer));
        view.setTextColor(sOnPrimaryContainer);
    }

    public static void applyChip(TextView view, boolean selected) {
        view.setBackground(chip(selected));
        view.setTextColor(selected ? sOnPrimaryContainer : sOnSurfaceVariant);
    }

    public static void applyPrimaryText(TextView view) {
        view.setTextColor(sPrimary);
    }

    public static void applyPrimaryIcon(ImageView view) {
        view.setImageTintList(ColorStateList.valueOf(sPrimary));
    }

    public static void applyNavItem(android.view.View pill, ImageView icon, TextView label,
                                    boolean selected) {
        pill.setBackground(navPill(selected));
        int color = selected ? sPrimary : sOnSurfaceVariant;
        icon.setImageTintList(ColorStateList.valueOf(color));
        label.setTextColor(color);
    }

    public static void applyWatchTab(TextView tab, boolean selected) {
        tab.setBackground(chip(selected));
        tab.setTextColor(selected ? sPrimary : sOnSurfaceVariant);
    }

    public static int dp(float value) {
        return (int) (value * sDensity + 0.5f);
    }
}
