package org.xenongram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;

/**
 * Persistent Xenongram Android settings & storage directory helper.
 */
public final class XenongramConfig {

    private static final String PREFS_NAME = "xenongram_config";

    public static final int DEFAULT_ACCENT = 0xFFFF244C; // Hyper-Crimson
    public static final int[] ACCENT_PRESETS = new int[] {
            0xFFFF244C, // Hyper-Crimson
            0xFF38BDF8, // Obsidian Cyan
            0xFFA855F7, // Royal Violet
            0xFF10B981, // Neon Emerald
            0xFFF59E0B, // Amber Gold
            0xFFF472B6, // Rose Quartz
            0xFFE2E8F0  // Pure Ice
    };
    public static final String[] ACCENT_NAMES = new String[] {
            "Hyper Crimson",
            "Obsidian Cyan",
            "Royal Violet",
            "Neon Emerald",
            "Amber Gold",
            "Rose Quartz",
            "Pure Ice"
    };

    private static volatile boolean initialized = false;
    private static volatile boolean liquidGlassEnabled = true;
    private static volatile boolean glassBubblesEnabled = true;
    private static volatile int accentColor = DEFAULT_ACCENT;
    private static volatile int glassOpacityPercent = 66; // 15..85
    private static volatile boolean ramOptimizerEnabled = true;
    private static volatile boolean smoothAnimGovernor = true;
    private static volatile boolean rentCheckerEnabled = true;

    private XenongramConfig() {}

    public static synchronized void ensureLoaded() {
        if (initialized) {
            return;
        }
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) {
            return;
        }
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        liquidGlassEnabled = prefs.getBoolean("liquid_glass_enabled", true);
        glassBubblesEnabled = prefs.getBoolean("glass_bubbles_enabled", true);
        accentColor = prefs.getInt("accent_color", DEFAULT_ACCENT);
        glassOpacityPercent = Math.max(15, Math.min(85, prefs.getInt("glass_opacity", 66)));
        ramOptimizerEnabled = prefs.getBoolean("ram_optimizer_enabled", true);
        smoothAnimGovernor = prefs.getBoolean("smooth_anim_governor", true);
        rentCheckerEnabled = prefs.getBoolean("rent_checker_enabled", true);
        initialized = true;
    }

    private static SharedPreferences prefs() {
        Context ctx = ApplicationLoader.applicationContext;
        return ctx != null ? ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) : null;
    }

    public static File getDataDir() {
        File base = ApplicationLoader.getFilesDirFixed();
        File dir = new File(base, "xenongram");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static boolean isLiquidGlassEnabled() {
        ensureLoaded();
        return liquidGlassEnabled;
    }

    public static void setLiquidGlassEnabled(boolean enabled) {
        ensureLoaded();
        liquidGlassEnabled = enabled;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean("liquid_glass_enabled", enabled).apply();
        }
    }

    public static boolean isGlassBubblesEnabled() {
        ensureLoaded();
        return glassBubblesEnabled;
    }

    public static void setGlassBubblesEnabled(boolean enabled) {
        ensureLoaded();
        glassBubblesEnabled = enabled;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean("glass_bubbles_enabled", enabled).apply();
        }
    }

    public static int getAccentColor() {
        ensureLoaded();
        return accentColor;
    }

    public static void setAccentColor(int color) {
        ensureLoaded();
        accentColor = color;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt("accent_color", color).apply();
        }
    }

    public static int getGlassOpacityPercent() {
        ensureLoaded();
        return glassOpacityPercent;
    }

    public static void setGlassOpacityPercent(int pct) {
        ensureLoaded();
        glassOpacityPercent = Math.max(15, Math.min(85, pct));
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt("glass_opacity", glassOpacityPercent).apply();
        }
    }

    public static boolean isRamOptimizerEnabled() {
        ensureLoaded();
        return ramOptimizerEnabled;
    }

    public static void setRamOptimizerEnabled(boolean enabled) {
        ensureLoaded();
        ramOptimizerEnabled = enabled;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean("ram_optimizer_enabled", enabled).apply();
        }
    }

    public static boolean isSmoothAnimGovernorEnabled() {
        ensureLoaded();
        return smoothAnimGovernor;
    }

    public static void setSmoothAnimGovernorEnabled(boolean enabled) {
        ensureLoaded();
        smoothAnimGovernor = enabled;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean("smooth_anim_governor", enabled).apply();
        }
    }

    public static boolean isRentCheckerEnabled() {
        ensureLoaded();
        return rentCheckerEnabled;
    }

    public static void setRentCheckerEnabled(boolean enabled) {
        ensureLoaded();
        rentCheckerEnabled = enabled;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean("rent_checker_enabled", enabled).apply();
        }
    }
}
