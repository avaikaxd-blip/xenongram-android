package org.xenongram;

import android.graphics.Bitmap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Xenongram Android — Native Rust Core (xenongram_core v0.2) JNI bindings
 * with safe pure-Java fallbacks.
 */
public final class XenongramNative {

    private static volatile boolean loaded = false;
    private static volatile boolean triedLoad = false;

    private static final String[] MARKETAPP_CODE_HASHES = new String[] {
            "f7bc366e0fa8d92dce6b3b1d180531df0c06ee15a9606d51a16af4f1273b3540",
            "702cbc3cf73ecf602818743a4bdf4dbf657e7b06fd3e0a5844f0564c8d024ecc",
            "090aeb5cc76bdd66f4d7500ffe2792d3c5bebb33e844794d2880b95f13295e80",
            "bb10167a2387dde4502dfd3b26aa02de9b7e411b0d3d0e8732438a42601dd3ce"
    };

    private static final int[][] BANNED_NICK_RGB = new int[][] {
            {0x2A, 0xAB, 0xEE}, {0x22, 0x9E, 0xD9}, {0x64, 0xB5, 0xF6},
            {0xE1, 0x70, 0x76}, {0xFA, 0xA7, 0x74}, {0xA6, 0x95, 0xE7},
            {0x7B, 0xC8, 0x62}, {0x6E, 0xC9, 0xCB}, {0x65, 0xAA, 0xDD},
            {0xEE, 0x7A, 0xAE}
    };

    private XenongramNative() {}

    public static synchronized void ensureLoaded() {
        if (triedLoad) {
            return;
        }
        triedLoad = true;
        try {
            System.loadLibrary("xenongram");
            loaded = nativeSelfTest();
        } catch (Throwable ignored) {
            loaded = false;
        }
    }

    public static boolean isLoaded() {
        ensureLoaded();
        return loaded;
    }

    public static String tonNftIndexHex(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        ensureLoaded();
        if (loaded) {
            try {
                String res = nativeTonNftIndexHex(input);
                if (res != null && res.startsWith("0x")) {
                    return res;
                }
            } catch (Throwable ignored) {}
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(66);
            sb.append("0x");
            for (byte b : digest) {
                sb.append(String.format(Locale.US, "%02x", b & 0xFF));
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean tonIsMarketappCodeHash(String codeHashHex) {
        if (codeHashHex == null || codeHashHex.isEmpty()) {
            return false;
        }
        String norm = codeHashHex.trim().toLowerCase(Locale.US);
        if (norm.startsWith("0x")) {
            norm = norm.substring(2);
        }
        for (String h : MARKETAPP_CODE_HASHES) {
            if (h.equals(norm)) {
                return true;
            }
        }
        return false;
    }

    public static double measureLuminance(Bitmap bmp) {
        if (bmp == null || bmp.isRecycled()) {
            return 24.0;
        }
        try {
            Bitmap tiny = Bitmap.createScaledBitmap(bmp, 16, 16, true);
            int w = tiny.getWidth();
            int h = tiny.getHeight();
            int[] px = new int[w * h];
            tiny.getPixels(px, 0, w, 0, 0, w, h);
            double sum = 0.0;
            double weight = 0.0;
            for (int c : px) {
                double a = ((c >>> 24) & 0xFF) / 255.0;
                if (a <= 0.05) continue;
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                sum += (0.2126 * r + 0.7152 * g + 0.0722 * b) * a;
                weight += a;
            }
            return weight > 0.01 ? (sum / weight) : 24.0;
        } catch (Throwable ignored) {
            return 24.0;
        }
    }

    public static boolean tonIsMarketappCodeHex(String codeHex) {
        if (codeHex == null || codeHex.isEmpty()) {
            return false;
        }
        if (tonIsMarketappCodeHash(codeHex)) {
            return true;
        }
        ensureLoaded();
        if (loaded) {
            try {
                return nativeTonIsMarketappCodeHex(codeHex);
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public static long[] tonParseMarketappRentBoc(String dataHex, String nftAddr) {
        if (dataHex == null || nftAddr == null) {
            return null;
        }
        ensureLoaded();
        if (loaded) {
            try {
                return nativeTonParseMarketappRentBoc(dataHex, nftAddr);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    public static boolean boxBlurBitmap(Bitmap bitmap, int radius, int passes) {
        if (bitmap == null || bitmap.isRecycled()) {
            return false;
        }
        ensureLoaded();
        if (loaded) {
            try {
                return nativeBoxBlurBitmap(bitmap, radius, passes);
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public static byte[] compressRgba(byte[] rgba) {
        if (rgba == null || rgba.length == 0) {
            return null;
        }
        ensureLoaded();
        if (loaded) {
            try {
                return nativeCompressRgba(rgba);
            } catch (Throwable ignored) {}
        }
        return rgba;
    }

    public static byte[] decompressRgba(byte[] compressed, int expectedLen) {
        if (compressed == null || compressed.length == 0) {
            return null;
        }
        ensureLoaded();
        if (loaded) {
            try {
                byte[] dec = nativeDecompressRgba(compressed, expectedLen);
                if (dec != null) {
                    return dec;
                }
            } catch (Throwable ignored) {}
        }
        return compressed.length == expectedLen ? compressed : null;
    }

    public static boolean isBannedNickRgb(int r, int g, int b) {
        ensureLoaded();
        if (loaded) {
            try {
                return nativeIsBannedNickRgb(r, g, b);
            } catch (Throwable ignored) {}
        }
        for (int[] p : BANNED_NICK_RGB) {
            int dr = r - p[0];
            int dg = g - p[1];
            int db = b - p[2];
            if (dr * dr + dg * dg + db * db <= 28 * 28) {
                return true;
            }
        }
        return false;
    }

    public static void animSetInactive(boolean inactive) {
        if (loaded) {
            try {
                nativeAnimSetInactive(inactive);
            } catch (Throwable ignored) {}
        }
    }

    public static void animNotifyScroll(long nowMs) {
        if (loaded) {
            try {
                nativeAnimNotifyScroll(nowMs);
            } catch (Throwable ignored) {}
        }
    }

    public static int animLottiePaceMs(int activeCount, long nowMs) {
        if (loaded) {
            try {
                return nativeAnimLottiePaceMs(activeCount, nowMs);
            } catch (Throwable ignored) {}
        }
        return 0;
    }

    public static long processRssKb() {
        ensureLoaded();
        if (loaded) {
            try {
                long kb = nativeProcessRssKb();
                if (kb > 0) {
                    return kb;
                }
            } catch (Throwable ignored) {}
        }
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / 1024L;
    }

    public static long processAnonKb() {
        ensureLoaded();
        if (loaded) {
            try {
                long kb = nativeProcessAnonKb();
                if (kb > 0) {
                    return kb;
                }
            } catch (Throwable ignored) {}
        }
        return processRssKb();
    }

    public static void releaseScratch() {
        if (loaded) {
            try {
                nativeReleaseScratch();
            } catch (Throwable ignored) {}
        }
    }

    private static native boolean nativeSelfTest();
    private static native String nativeTonNftIndexHex(String input);
    private static native boolean nativeTonIsMarketappCodeHex(String codeHex);
    private static native long[] nativeTonParseMarketappRentBoc(String dataHex, String nftAddr);
    private static native boolean nativeBoxBlurBitmap(Bitmap bitmap, int radius, int passes);
    private static native byte[] nativeCompressRgba(byte[] rgba);
    private static native byte[] nativeDecompressRgba(byte[] compressed, int expectedLen);
    private static native boolean nativeIsBannedNickRgb(int r, int g, int b);
    private static native void nativeAnimSetInactive(boolean inactive);
    private static native void nativeAnimNotifyScroll(long nowMs);
    private static native int nativeAnimLottiePaceMs(int activeCount, long nowMs);
    private static native long nativeProcessRssKb();
    private static native long nativeProcessAnonKb();
    private static native void nativeReleaseScratch();
}
