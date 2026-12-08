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
 * Reclaims decoded bitmap/image caches on chat switch, backgrounding, or memory pressure.
 */
public final class XenongramRamOptimizer {

    private static volatile boolean initialized = false;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long CHAT_SWITCH_TRIM_DELAY_MS = 6000L;

    private static final Runnable CHAT_SWITCH_TRIM = () -> trimNow(false);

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
                        trimNow(level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW);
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
        MAIN.removeCallbacks(CHAT_SWITCH_TRIM);
        MAIN.postDelayed(CHAT_SWITCH_TRIM, CHAT_SWITCH_TRIM_DELAY_MS);
    }

    public static long trimNow(boolean aggressive) {
        long beforeKb = XenongramNative.processRssKb();
        try {
            ImageLoader.getInstance().clearMemory();
        } catch (Throwable ignored) {}
        XenongramNative.releaseScratch();
        if (aggressive) {
            try {
                System.gc();
            } catch (Throwable ignored) {}
        }
        long afterKb = XenongramNative.processRssKb();
        return Math.max(0L, beforeKb - afterKb);
    }

    public static String formatMemorySummary() {
        long rssMb = Math.max(1L, XenongramNative.processRssKb() / 1024L);
        long anonMb = Math.max(1L, XenongramNative.processAnonKb() / 1024L);
        Runtime rt = Runtime.getRuntime();
        long javaMb = Math.max(1L, (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L));
        return "RSS: " + rssMb + " MB · Heap: " + anonMb + " MB · JVM: " + javaMb + " MB";
    }
}
