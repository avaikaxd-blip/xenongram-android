package org.xenongram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;

/**
 * Persistent configuration store for Xenongram Android.
 * Design controls (accent color, glass transparency, glass glow) are user-configurable;
 * RAM/animation optimizations and TON rent checking run silently under the hood.
 */
public final class XenongramConfig {

    private static final String PREFS_NAME = "xenongram_config";

    public static final int DEFAULT_ACCENT = 0xFF2DAEE0;
    public static final int DEFAULT_OPACITY_PCT = 66;
    public static final int DEFAULT_GLOW_PCT = 105;

    public static final int[] ACCENT_PRESETS = new int[] {
            0xFF2DAEE0, // Кристалл
            0xFFD62240, // Малиновый
            0xFF3B82F6, // Лазурь
            0xFF8B5CF6, // Аметист
            0xFF10B981, // Изумруд
            0xFFF59E0B, // Янтарь
            0xFFEC4899, // Кварц
            0xFF94A3B8  // Серебро
    };

    public static final String[] ACCENT_NAMES = new String[] {
            "Кристалл",
            "Малиновый",
            "Лазурь",
            "Аметист",
            "Изумруд",
            "Янтарь",
            "Кварц",
            "Серебро"
    };

    private static volatile boolean initialized = false;
    private static volatile boolean liquidGlassEnabled = true;
    private static volatile boolean glassBubblesEnabled = true;
    private static volatile int accentColor = DEFAULT_ACCENT;
    private static volatile int glassOpacityPercent = DEFAULT_OPACITY_PCT; // 15..85
    private static volatile int glassGlowPercent = DEFAULT_GLOW_PCT;       // 35..160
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
        glassOpacityPercent = Math.max(15, Math.min(85, prefs.getInt("glass_opacity", DEFAULT_OPACITY_PCT)));
        glassGlowPercent = Math.max(35, Math.min(160, prefs.getInt("glass_glow", DEFAULT_GLOW_PCT)));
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
        int opaque = color | 0xFF000000;
        if (accentColor == opaque) {
            return;
        }
        accentColor = opaque;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt("accent_color", opaque).apply();
        }
    }

    public static int getGlassOpacityPercent() {
        ensureLoaded();
        return glassOpacityPercent;
    }

    public static void setGlassOpacityPercent(int pct) {
        ensureLoaded();
        int clamped = Math.max(15, Math.min(85, pct));
        if (glassOpacityPercent == clamped) {
            return;
        }
        glassOpacityPercent = clamped;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt("glass_opacity", clamped).apply();
        }
    }

    public static int getGlassGlowPercent() {
        ensureLoaded();
        return glassGlowPercent;
    }

    public static void setGlassGlowPercent(int pct) {
        ensureLoaded();
        int clamped = Math.max(35, Math.min(160, pct));
        if (glassGlowPercent == clamped) {
            return;
        }
        glassGlowPercent = clamped;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt("glass_glow", clamped).apply();
        }
    }

    public static void resetDesignDefaults() {
        ensureLoaded();
        accentColor = DEFAULT_ACCENT;
        glassOpacityPercent = DEFAULT_OPACITY_PCT;
        glassGlowPercent = DEFAULT_GLOW_PCT;
        liquidGlassEnabled = true;
        glassBubblesEnabled = true;
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit()
                    .putInt("accent_color", accentColor)
                    .putInt("glass_opacity", glassOpacityPercent)
                    .putInt("glass_glow", glassGlowPercent)
                    .putBoolean("liquid_glass_enabled", true)
                    .putBoolean("glass_bubbles_enabled", true)
                    .apply();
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
