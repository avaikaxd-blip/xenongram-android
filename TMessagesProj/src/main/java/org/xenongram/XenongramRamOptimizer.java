package org.xenongram;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.Looper;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ImageLoader;

/**
 * Xenongram Android RAM & Animation Optimizer backed by native Rust xenongram_core.
 * Never clears live ImageLoader bitmaps while a chat is open or opening;
 * reclaims scratch buffers on chat switch and trims image cache only when backgrounded.
 */
public final class XenongramRamOptimizer {

    private static volatile boolean initialized = false;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long CHAT_SWITCH_SCRATCH_DELAY_MS = 4000L;

    private static final Runnable CHAT_SWITCH_SCRATCH_TRIM = () -> {
        try {
            XenongramNative.releaseScratch();
        } catch (Throwable ignored) {}
    };

    private XenongramRamOptimizer() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        XenongramNative.ensureLoaded();
        XenongramConfig.ensureLoaded();

        Context ctx = ApplicationLoader.applicationContext;
        if (ctx != null) {
            ctx.registerComponentCallbacks(new ComponentCallbacks2() {
                @Override
                public void onTrimMemory(int level) {
                    if (!XenongramConfig.isRamOptimizerEnabled()) {
                        return;
                    }
                    if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                        XenongramNative.animSetInactive(true);
                        trimNow(level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL);
                    }
                }

                @Override
                public void onConfigurationChanged(Configuration newConfig) {}

                @Override
                public void onLowMemory() {
                    if (XenongramConfig.isRamOptimizerEnabled()) {
                        trimNow(true);
                    }
                }
            });
        }
    }

    public static void notifyForeground() {
        XenongramNative.animSetInactive(false);
    }

    public static void notifyChatSwitched() {
        if (!XenongramConfig.isRamOptimizerEnabled()) {
            return;
        }
        MAIN.removeCallbacks(CHAT_SWITCH_SCRATCH_TRIM);
        MAIN.postDelayed(CHAT_SWITCH_SCRATCH_TRIM, CHAT_SWITCH_SCRATCH_DELAY_MS);
    }

    public static long trimNow(boolean clearImageCache) {
        long beforeKb = XenongramNative.processRssKb();
        try {
            XenongramNative.releaseScratch();
        } catch (Throwable ignored) {}
        if (clearImageCache) {
            try {
                ImageLoader.getInstance().clearMemory();
            } catch (Throwable ignored) {}
        }
        long afterKb = XenongramNative.processRssKb();
        return Math.max(0L, beforeKb - afterKb);
    }
}
