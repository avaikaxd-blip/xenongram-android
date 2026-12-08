package org.xenongram;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;

import org.telegram.messenger.AndroidUtilities;

/**
 * Xenongram Hyper-Crystal Obsidian Liquid Glass rendering helpers for Android.
 * Paints translucent specular glass rims and caustic top highlights along exact
 * bubble vector paths (including tails) and dialog cards.
 */
public final class XenongramTheme {

    private static final Paint RIM_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint SHEEN_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF TMP_BOUNDS = new RectF();

    static {
        RIM_PAINT.setStyle(Paint.Style.STROKE);
        SHEEN_PAINT.setStyle(Paint.Style.FILL);
    }

    private XenongramTheme() {}

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha)) & 0xFF) << 24);
    }

    public static int mixColors(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int a = Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * ratio);
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.argb(a, r, g, b);
    }

    public static int brightAccent() {
        return mixColors(XenongramConfig.getAccentColor(), Color.WHITE, 0.36f);
    }

    public static int deepAccent() {
        return mixColors(XenongramConfig.getAccentColor(), 0xFF0A0A12, 0.58f);
    }

    public static float glassAlphaFactor() {
        int pct = XenongramConfig.getGlassOpacityPercent(); // 15..85
        return Math.max(0.22f, Math.min(0.92f, pct / 100f));
    }

    /**
     * Paints Xenongram Hyper-Crystal Liquid Glass internal caustic sheen + diagonal
     * Fresnel specular border onto a Telegram MessageDrawable's vector path (with tail!).
     */
    public static void drawLiquidGlassBubbleOverlay(
            Canvas canvas,
            Path path,
            Rect bounds,
            boolean isOut,
            boolean isSelected) {
        if (!XenongramConfig.isLiquidGlassEnabled()
                || !XenongramConfig.isGlassBubblesEnabled()
                || path == null
                || bounds == null
                || bounds.width() < 16
                || bounds.height() < 16) {
            return;
        }

        path.computeBounds(TMP_BOUNDS, true);
        if (TMP_BOUNDS.width() < 12f || TMP_BOUNDS.height() < 12f) {
            return;
        }

        int accent = XenongramConfig.getAccentColor();
        int bright = brightAccent();
        float tallFactor = TMP_BOUNDS.height() > AndroidUtilities.dp(260) ? 0.72f : 1.0f;
        float glassScale = 0.65f + glassAlphaFactor() * 0.45f;

        int saveCount = canvas.save();
        try {
            canvas.clipPath(path);

            // Subtle upper caustic sheen (never harsh on tall long-description bubbles)
            float sheenH = Math.min(AndroidUtilities.dp(34), TMP_BOUNDS.height() * 0.28f);
            SHEEN_PAINT.setShader(new LinearGradient(
                    TMP_BOUNDS.left, TMP_BOUNDS.top,
                    TMP_BOUNDS.left, TMP_BOUNDS.top + sheenH,
                    new int[] {
                            Color.argb(Math.round((isOut ? 34 : 20) * tallFactor * glassScale), 255, 255, 255),
                            Color.argb(Math.round((isOut ? 11 : 6) * tallFactor * glassScale), 255, 255, 255),
                            0x00FFFFFF
                    },
                    new float[] { 0f, 0.5f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_BOUNDS.left, TMP_BOUNDS.top, TMP_BOUNDS.right, TMP_BOUNDS.top + sheenH, SHEEN_PAINT);

            // Lower jewel accent refraction bounce
            float bounceH = Math.min(AndroidUtilities.dp(26), TMP_BOUNDS.height() * 0.30f);
            SHEEN_PAINT.setShader(new LinearGradient(
                    TMP_BOUNDS.left, TMP_BOUNDS.bottom - bounceH,
                    isOut ? TMP_BOUNDS.right : TMP_BOUNDS.left, TMP_BOUNDS.bottom,
                    new int[] {
                            withAlpha(accent, 0),
                            withAlpha(bright, Math.round((isOut ? 36 : 18) * glassScale))
                    },
                    null,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_BOUNDS.left, TMP_BOUNDS.bottom - bounceH, TMP_BOUNDS.right, TMP_BOUNDS.bottom, SHEEN_PAINT);
            SHEEN_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(saveCount);
        }

        // Diagonal Fresnel optical rim strictly following bubble + tail path
        int cStart;
        int cMid;
        int cEnd;
        if (isSelected) {
            cStart = withAlpha(bright, 210);
            cMid = withAlpha(accent, 160);
            cEnd = withAlpha(accent, 145);
        } else if (isOut) {
            cStart = Color.argb(Math.round(132 * tallFactor), 255, 255, 255);
            cMid = withAlpha(bright, 92);
            cEnd = withAlpha(accent, 78);
        } else {
            cStart = Color.argb(Math.round(82 * tallFactor), 255, 255, 255);
            cMid = Color.argb(26, 255, 255, 255);
            cEnd = withAlpha(bright, 64);
        }

        RIM_PAINT.setStrokeWidth(Math.max(1.2f, AndroidUtilities.dpf2(1.05f)));
        RIM_PAINT.setShader(new LinearGradient(
                TMP_BOUNDS.left, TMP_BOUNDS.top,
                TMP_BOUNDS.right, TMP_BOUNDS.bottom,
                new int[] { cStart, cMid, cEnd },
                new float[] { 0f, 0.42f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(path, RIM_PAINT);
        RIM_PAINT.setShader(null);
    }

    /**
     * Creates a Liquid Glass obsidian rounded card drawable for Xenongram Studio,
     * Rent Checker cards, Fake SMS dialog, and Profile Studio.
     */
    public static GradientDrawable createGlassCardDrawable(float radiusDp, int accentBorderColor, boolean accentFill) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                accentFill
                        ? new int[] {
                                mixColors(0xE8161622, XenongramConfig.getAccentColor(), 0.28f),
                                mixColors(0xF00B0B13, deepAccent(), 0.32f)
                        }
                        : new int[] {
                                0xE6161624,
                                0xF00C0C14
                        });
        d.setCornerRadius(AndroidUtilities.dp(radiusDp));
        int stroke = accentBorderColor != 0
                ? accentBorderColor
                : withAlpha(brightAccent(), 110);
        d.setStroke(Math.max(1, AndroidUtilities.dp(1)), stroke);
        return d;
    }

    public static GradientDrawable createAccentPillDrawable(float radiusDp) {
        int acc = XenongramConfig.getAccentColor();
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] {
                        brightAccent(),
                        acc,
                        deepAccent()
                });
        d.setCornerRadius(AndroidUtilities.dp(radiusDp));
        d.setStroke(Math.max(1, AndroidUtilities.dp(1)), 0x55FFFFFF);
        return d;
    }
}
