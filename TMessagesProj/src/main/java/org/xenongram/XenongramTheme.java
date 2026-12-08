package org.xenongram;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.ActionBar.Theme;

/**
 * Xenongram Hyper-Crystal Obsidian Liquid Glass Engine for Android.
 * Exact visual parity with Desktop Xenongram v6/v7:
 * - Global Obsidian Dark + Dynamic Accent color override in Theme.java
 * - 6-layer Hyper-Crystal optical overlay on BlurredBackgroundDrawable (top/bottom bars, pills, popups)
 * - Unclipped Obsidian Liquid Glass cards on RecyclerListView & BitmapSectionsItemDecoration
 * - Translucent accent-glowing glass pills on ProfileActionsView
 * - Specular Fresnel rim + caustic sheen on MessageDrawable bubbles
 */
public final class XenongramTheme {

    private static final Paint FILL_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIM_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIDGE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path TMP_PATH = new Path();
    private static final RectF TMP_RECT = new RectF();
    private static final float[] TMP_RADII = new float[8];
    private static final float[] TMP_HSL = new float[3];

    static {
        FILL_PAINT.setStyle(Paint.Style.FILL);
        RIM_PAINT.setStyle(Paint.Style.STROKE);
        RIDGE_PAINT.setStyle(Paint.Style.STROKE);
        RIDGE_PAINT.setStrokeCap(Paint.Cap.ROUND);
    }

    private XenongramTheme() {}

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha)) & 0xFF) << 24);
    }

    public static int mixColors(int c1, int c2, float ratio) {
        float t = Math.max(0f, Math.min(1f, ratio));
        float inv = 1f - t;
        int a = Math.round(Color.alpha(c1) * inv + Color.alpha(c2) * t);
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * t);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * t);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * t);
        return Color.argb(a, r, g, b);
    }

    public static int accentColor() {
        return XenongramConfig.getAccentColor() | 0xFF000000;
    }

    public static int brightAccent() {
        return mixColors(accentColor(), Color.WHITE, 0.36f) | 0xFF000000;
    }

    public static int deepAccent() {
        return mixColors(accentColor(), 0xFF07090F, 0.62f) | 0xFF000000;
    }

    public static int softAccent() {
        return mixColors(accentColor(), Color.WHITE, 0.20f) | 0xFF000000;
    }

    public static float transparencyAlphaScale() {
        int pct = XenongramConfig.getGlassOpacityPercent(); // 15..85
        return Math.max(0.40f, Math.min(1.15f, 1.27f - (pct / 100f)));
    }

    public static float glowScale() {
        return Math.max(0.35f, Math.min(1.60f, XenongramConfig.getGlassGlowPercent() / 100f));
    }

    public static int scaleGlassAlpha(int nominal, int minA, int maxA) {
        int scaled = Math.round(nominal * transparencyAlphaScale());
        return Math.max(minA, Math.min(maxA, scaled));
    }

    public static int scaleGlowAlpha(int nominal) {
        int scaled = Math.round(nominal * glowScale());
        return Math.max(0, Math.min(255, scaled));
    }

    public static boolean isAccentLight() {
        int c = accentColor();
        double luma = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
        return luma > 0.72;
    }

    public static int contrastOnAccent() {
        return isAccentLight() ? 0xFF0A0D14 : 0xFFFFFFFF;
    }

    public static String formatHex(int color) {
        return String.format("#%06X", (color & 0x00FFFFFF));
    }

    /**
     * Global Xenongram Obsidian Liquid Glass color resolver called from Theme.java.
     * Recolors dark-mode surfaces into Desktop Xenongram's obsidian palette and drives
     * every Telegram UI accent dynamically from XenongramConfig.getAccentColor().
     */
    public static int resolveThemedColor(int key, int baseColor, boolean isDark) {
        if (!XenongramConfig.isLiquidGlassEnabled()) {
            return baseColor;
        }
        final int acc = accentColor();
        final int bright = brightAccent();
        final int deep = deepAccent();

        // 1. Dynamic accent overrides (works in both Dark & Light themes)
        if (key == Theme.key_chats_actionBackground
                || key == Theme.key_chats_unreadCounter
                || key == Theme.key_chats_tabUnreadActiveBackground
                || key == Theme.key_featuredStickers_addButton
                || key == Theme.key_featuredStickers_addButtonPressed
                || key == Theme.key_switchTrackChecked
                || key == Theme.key_switch2TrackChecked
                || key == Theme.key_checkboxSquareBackground
                || key == Theme.key_radioBackgroundChecked
                || key == Theme.key_fastScrollActive
                || key == Theme.key_avatar_actionBarIconBlue
                || key == Theme.key_actionBarTabLine
                || key == Theme.key_profile_tabSelectedLine) {
            return key == Theme.key_featuredStickers_addButtonPressed ? mixColors(acc, Color.BLACK, 0.16f) : acc;
        }

        if (key == Theme.key_windowBackgroundWhiteBlueText
                || key == Theme.key_windowBackgroundWhiteBlueText2
                || key == Theme.key_windowBackgroundWhiteBlueText3
                || key == Theme.key_windowBackgroundWhiteBlueText4
                || key == Theme.key_windowBackgroundWhiteBlueText5
                || key == Theme.key_windowBackgroundWhiteBlueText6
                || key == Theme.key_windowBackgroundWhiteBlueText7
                || key == Theme.key_windowBackgroundWhiteValueText
                || key == Theme.key_windowBackgroundWhiteBlueHeader
                || key == Theme.key_windowBackgroundWhiteBlueIcon
                || key == Theme.key_dialogTextBlue
                || key == Theme.key_dialogTextBlue2
                || key == Theme.key_dialogTextBlue4
                || key == Theme.key_dialogButton
                || key == Theme.key_chat_messagePanelSend
                || key == Theme.key_chat_messageLinkIn
                || key == Theme.key_chat_inLoader
                || key == Theme.key_actionBarTabActiveText
                || key == Theme.key_profile_tabSelectedText
                || key == Theme.key_chats_nameMessage
                || key == Theme.key_chats_actionMessage
                || key == Theme.key_chats_pinnedIcon
                || key == Theme.key_chats_sentCheck
                || key == Theme.key_chats_sentReadCheck
                || key == Theme.key_chat_inReplyLine
                || key == Theme.key_chat_inReplyNameText) {
            return isDark ? softAccent() : acc;
        }

        if (key == Theme.key_chat_messageLinkOut
                || key == Theme.key_chat_outSentCheck
                || key == Theme.key_chat_outSentCheckSelected
                || key == Theme.key_chat_outSentCheckRead
                || key == Theme.key_chat_outSentCheckReadSelected
                || key == Theme.key_chat_outReplyLine
                || key == Theme.key_chat_outReplyNameText
                || key == Theme.key_chat_outLoader) {
            return isDark ? bright : acc;
        }

        if (!isDark) {
            return baseColor;
        }

        // 2. Dark Mode -> Desktop Xenongram Deep Obsidian Void + Glass Surfaces
        if (key == Theme.key_windowBackgroundGray
                || key == Theme.key_windowBackgroundGrayShadow
                || key == Theme.key_actionBarDefault
                || key == Theme.key_actionBarDefaultArchived
                || key == Theme.key_chats_menuBackground) {
            return mixColors(0xFF05070B, deep, 0.08f) | 0xFF000000;
        }

        if (key == Theme.key_windowBackgroundWhite
                || key == Theme.key_dialogBackground
                || key == Theme.key_dialogBackgroundGray
                || key == Theme.key_chat_messagePanelBackground
                || key == Theme.key_chat_emojiPanelBackground
                || key == Theme.key_actionBarDefaultSubmenuBackground) {
            return mixColors(0xFF0C1018, deep, 0.12f) | 0xFF000000;
        }

        if (key == Theme.key_glass_targetMainTabs
                || key == Theme.key_glass_targetMainTopPanel) {
            return mixColors(0xFF0D121C, deep, 0.18f) | 0xFF000000;
        }

        if (key == Theme.key_divider) {
            return 0x16FFFFFF;
        }

        if (key == Theme.key_listSelector
                || key == Theme.key_dialogButtonSelector) {
            return withAlpha(bright, 26);
        }

        // Chat incoming & outgoing Hyper-Crystal bubbles
        if (key == Theme.key_chat_inBubble) {
            return mixColors(0xFF131824, deep, 0.14f) | 0xFF000000;
        }
        if (key == Theme.key_chat_inBubbleSelected) {
            return mixColors(0xFF1B2335, acc, 0.22f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubble
                || key == Theme.key_chat_outBubbleGradient1) {
            return mixColors(0xFF0E1320, acc, 0.44f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubbleGradient2
                || key == Theme.key_chat_outBubbleGradient3) {
            return mixColors(0xFF0B0F1A, deep, 0.54f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubbleSelected) {
            return mixColors(0xFF121A2B, acc, 0.56f) | 0xFF000000;
        }

        // Deep obsidian chat wallpaper gradient
        if (key == Theme.key_chat_wallpaper) {
            return mixColors(0xFF06080F, deep, 0.14f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to1) {
            return mixColors(0xFF080D18, deep, 0.24f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to2) {
            return mixColors(0xFF060912, deep, 0.18f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to3) {
            return mixColors(0xFF05070C, deep, 0.10f) | 0xFF000000;
        }

        return baseColor;
    }

    /**
     * Adjusts the alpha of native BlurredBackgroundDrawable dark glass fills
     * so Telegram's real-time GPU RenderNode blur actually shines through like Desktop Liquid Glass.
     */
    public static float getGlassPanelFillAlpha(float defaultAlpha, boolean isDark) {
        if (!XenongramConfig.isLiquidGlassEnabled() || !isDark) {
            return defaultAlpha;
        }
        // Desktop default 66% transparency -> ~0.58 fill alpha over live GPU blur
        float s = transparencyAlphaScale(); // 0.40..1.15
        return Math.max(0.32f, Math.min(0.84f, 0.88f * s));
    }

    /**
     * Desktop-parity 6-layer Hyper-Crystal Optical Glass overlay drawn onto
     * Telegram's native BlurredBackgroundDrawable (top/bottom floating bars, search pills,
     * chat header, chat composer bar, popup menus, folder tabs).
     */
    public static void drawHyperCrystalGlassOverlay(
            Canvas canvas,
            Path path,
            Rect bounds,
            float[] radii,
            float alpha) {
        if (!XenongramConfig.isLiquidGlassEnabled()
                || path == null
                || bounds == null
                || bounds.width() < 12
                || bounds.height() < 12
                || alpha <= 0.02f) {
            return;
        }

        final boolean isDark = Theme.isCurrentThemeDark();
        final int acc = accentColor();
        final int bright = brightAccent();
        final int deep = deepAccent();

        TMP_RECT.set(bounds.left + 0.5f, bounds.top + 0.5f, bounds.right - 0.5f, bounds.bottom - 0.5f);
        if (TMP_RECT.width() < 6f || TMP_RECT.height() < 6f) {
            return;
        }

        final float aMul = Math.max(0f, Math.min(1f, alpha));
        final int save = canvas.save();
        try {
            canvas.clipPath(path);

            // 1. Subtle obsidian crystal prism veil (dark mode)
            if (isDark) {
                int topVeil = withAlpha(mixColors(0xFF1A2030, deep, 0.16f), Math.round(scaleGlassAlpha(52, 18, 96) * aMul));
                int botVeil = withAlpha(mixColors(0xFF080A12, deep, 0.12f), Math.round(scaleGlassAlpha(78, 28, 128) * aMul));
                FILL_PAINT.setShader(new LinearGradient(
                        TMP_RECT.left, TMP_RECT.top,
                        TMP_RECT.left, TMP_RECT.bottom,
                        topVeil, botVeil, Shader.TileMode.CLAMP));
                canvas.drawRect(TMP_RECT, FILL_PAINT);
            }

            // 2. Curved top optical lens caustic wash
            float causticH = Math.min(AndroidUtilities.dp(36), TMP_RECT.height() * 0.52f);
            int cTop = Color.argb(Math.round((isDark ? 44 : 30) * aMul), 255, 255, 255);
            int cMid = Color.argb(Math.round((isDark ? 12 : 8) * aMul), 255, 255, 255);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.top + causticH,
                    new int[] { cTop, cMid, 0x00FFFFFF },
                    new float[] { 0f, 0.42f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.top, TMP_RECT.right, TMP_RECT.top + causticH, FILL_PAINT);

            // 3. Lower subtle accent prism refraction bounce
            float bounceH = Math.min(AndroidUtilities.dp(24), TMP_RECT.height() * 0.36f);
            int bAlpha = Math.round(scaleGlowAlpha(isDark ? 42 : 24) * aMul);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.bottom - bounceH,
                    TMP_RECT.left, TMP_RECT.bottom,
                    withAlpha(acc, 0), withAlpha(bright, bAlpha), Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.bottom - bounceH, TMP_RECT.right, TMP_RECT.bottom, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        // 4. Crisp 1dp asymmetric Fresnel specular border + top catchlight micro-ridge
        drawSpecularBorder(canvas, path, TMP_RECT, isDark ? 0.25f : 0.15f, aMul, isDark);
    }

    /**
     * Paints Desktop-parity Liquid Glass caustic sheen + razor-sharp 1dp Fresnel border
     * onto rounded Settings / Profile / Info section cards (RecyclerListView & BitmapSectionsItemDecoration).
     */
    public static void drawGlassCardRimAndCaustic(
            Canvas canvas,
            float left,
            float top,
            float right,
            float bottom,
            float topRadius,
            float bottomRadius,
            float alpha) {
        if (!XenongramConfig.isLiquidGlassEnabled()
                || !Theme.isCurrentThemeDark()
                || right - left < 16f
                || bottom - top < 16f
                || alpha <= 0.05f) {
            return;
        }

        final float aMul = Math.max(0f, Math.min(1f, alpha));
        TMP_RECT.set(left + 0.5f, top + 0.5f, right - 0.5f, bottom - 0.5f);
        float maxR = Math.min(TMP_RECT.width(), TMP_RECT.height()) * 0.5f;
        float tr = Math.min(Math.max(0f, topRadius), maxR);
        float br = Math.min(Math.max(0f, bottomRadius), maxR);

        TMP_PATH.rewind();
        if (Math.abs(tr - br) < 0.5f) {
            TMP_PATH.addRoundRect(TMP_RECT, tr, tr, Path.Direction.CW);
        } else {
            TMP_RADII[0] = TMP_RADII[1] = TMP_RADII[2] = TMP_RADII[3] = tr;
            TMP_RADII[4] = TMP_RADII[5] = TMP_RADII[6] = TMP_RADII[7] = br;
            TMP_PATH.addRoundRect(TMP_RECT, TMP_RADII, Path.Direction.CW);
        }

        // Subtle top caustic glass sheen inside the card
        final int save = canvas.save();
        try {
            canvas.clipPath(TMP_PATH);
            float sheenH = Math.min(AndroidUtilities.dp(34), TMP_RECT.height() * 0.35f);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.top + sheenH,
                    Color.argb(Math.round(20 * aMul), 255, 255, 255),
                    0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.top, TMP_RECT.right, TMP_RECT.top + sheenH, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        // Crisp asymmetric Fresnel glass border
        drawSpecularBorder(canvas, TMP_PATH, TMP_RECT, 0.08f, aMul, true);
    }

    /**
     * Paints the Desktop-parity translucent accent-tinted Hyper-Crystal Profile Action Pill
     * (Звук / Управление / Видеочат / Ещё) in ProfileActionsView.
     */
    public static void drawProfileGlassPill(Canvas canvas, RectF rect, float radius, float alpha) {
        if (rect == null || rect.width() < 8f || rect.height() < 8f || alpha <= 0.02f) {
            return;
        }
        final int acc = accentColor();
        final int bright = brightAccent();
        final int deep = deepAccent();
        final float aMul = Math.max(0f, Math.min(1f, alpha));

        TMP_RECT.set(rect.left + 0.5f, rect.top + 0.5f, rect.right - 0.5f, rect.bottom - 0.5f);
        float r = Math.min(radius, Math.min(TMP_RECT.width(), TMP_RECT.height()) * 0.5f);
        TMP_PATH.rewind();
        TMP_PATH.addRoundRect(TMP_RECT, r, r, Path.Direction.CW);

        final int save = canvas.save();
        try {
            canvas.clipPath(TMP_PATH);

            // Translucent obsidian + accent gradient body
            int cTop = withAlpha(mixColors(0xFF1A2234, acc, 0.42f), Math.round(scaleGlassAlpha(168, 96, 212) * aMul));
            int cMid = withAlpha(mixColors(0xFF101624, acc, 0.24f), Math.round(scaleGlassAlpha(176, 108, 220) * aMul));
            int cBot = withAlpha(mixColors(0xFF0A0E18, deep, 0.32f), Math.round(scaleGlassAlpha(192, 122, 232) * aMul));
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.bottom,
                    new int[] { cTop, cMid, cBot },
                    new float[] { 0f, 0.54f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT, FILL_PAINT);

            // Top radial optical specular dome
            FILL_PAINT.setShader(new RadialGradient(
                    TMP_RECT.centerX(), TMP_RECT.top,
                    Math.max(TMP_RECT.width() * 0.62f, TMP_RECT.height() * 0.85f),
                    Color.argb(Math.round(58 * aMul), 255, 255, 255),
                    0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT, FILL_PAINT);

            // Subtle lower accent refraction glow
            float bounceH = TMP_RECT.height() * 0.34f;
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.bottom - bounceH,
                    TMP_RECT.left, TMP_RECT.bottom,
                    withAlpha(acc, 0),
                    withAlpha(bright, Math.round(scaleGlowAlpha(64) * aMul)),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.bottom - bounceH, TMP_RECT.right, TMP_RECT.bottom, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        drawSpecularBorder(canvas, TMP_PATH, TMP_RECT, 0.55f, aMul, true);
    }

    /**
     * Paints Xenongram Hyper-Crystal Liquid Glass internal caustic sheen + diagonal
     * Fresnel specular border onto a Telegram MessageDrawable's vector path (including tail).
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

        path.computeBounds(TMP_RECT, true);
        if (TMP_RECT.width() < 12f || TMP_RECT.height() < 12f) {
            return;
        }

        final int acc = accentColor();
        final int bright = brightAccent();
        final float tallFactor = TMP_RECT.height() > AndroidUtilities.dp(260) ? 0.72f : 1.0f;
        final float glassScale = 0.70f + (1f - transparencyAlphaScale() * 0.35f) * 0.40f;

        final int save = canvas.save();
        try {
            canvas.clipPath(path);

            // Curved upper caustic sheen
            float sheenH = Math.min(AndroidUtilities.dp(34), TMP_RECT.height() * 0.30f);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.top + sheenH,
                    new int[] {
                            Color.argb(Math.round((isOut ? 42 : 24) * tallFactor * glassScale), 255, 255, 255),
                            Color.argb(Math.round((isOut ? 13 : 7) * tallFactor * glassScale), 255, 255, 255),
                            0x00FFFFFF
                    },
                    new float[] { 0f, 0.48f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.top, TMP_RECT.right, TMP_RECT.top + sheenH, FILL_PAINT);

            // Lower jewel accent prism refraction bounce
            float bounceH = Math.min(AndroidUtilities.dp(28), TMP_RECT.height() * 0.32f);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.bottom - bounceH,
                    isOut ? TMP_RECT.right : TMP_RECT.left, TMP_RECT.bottom,
                    withAlpha(acc, 0),
                    withAlpha(bright, scaleGlowAlpha(isOut ? 48 : 22)),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.bottom - bounceH, TMP_RECT.right, TMP_RECT.bottom, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        // Diagonal Fresnel optical rim strictly following bubble + tail path
        int cStart, cMid, cEnd;
        if (isSelected) {
            cStart = withAlpha(bright, 224);
            cMid = withAlpha(acc, 168);
            cEnd = withAlpha(acc, 152);
        } else if (isOut) {
            cStart = Color.argb(Math.round(148 * tallFactor), 255, 255, 255);
            cMid = withAlpha(bright, scaleGlowAlpha(104));
            cEnd = withAlpha(acc, scaleGlowAlpha(92));
        } else {
            cStart = Color.argb(Math.round(92 * tallFactor), 255, 255, 255);
            cMid = Color.argb(28, 255, 255, 255);
            cEnd = withAlpha(bright, scaleGlowAlpha(68));
        }

        RIM_PAINT.setStrokeWidth(Math.max(1.1f, AndroidUtilities.dpf2(1.0f)));
        RIM_PAINT.setShader(new LinearGradient(
                TMP_RECT.left, TMP_RECT.top,
                TMP_RECT.right, TMP_RECT.bottom,
                new int[] { cStart, cMid, cEnd },
                new float[] { 0f, 0.42f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(path, RIM_PAINT);
        RIM_PAINT.setShader(null);
    }

    /**
     * Exact Desktop DrawSpecularBorder port:
     * Pass 1: 1dp 4-stop asymmetric diagonal Fresnel rim (top specular -> mid accent -> side -> bottom accent reflection).
     * Pass 2: Micro top-edge optical specular catchlight inset safely inside rounded corners.
     */
    public static void drawSpecularBorder(
            Canvas canvas,
            Path path,
            RectF rect,
            float accentMix,
            float alphaMul,
            boolean isDark) {
        final int bright = brightAccent();
        final float mix = Math.max(0f, Math.min(1f, accentMix));
        final float a = Math.max(0f, Math.min(1f, alphaMul));

        int topNeutral = isDark ? Color.argb(Math.round(118 * a), 255, 255, 255) : Color.argb(Math.round(145 * a), 255, 255, 255);
        int topAccent = Color.argb(Math.round(168 * a), 255, 255, 255);
        int midNeutral = Color.argb(Math.round((isDark ? 34 : 26) * a), 255, 255, 255);
        int midAccent = withAlpha(bright, Math.round(scaleGlowAlpha(122) * a));
        int sideCol = Color.argb(Math.round((isDark ? 22 : 18) * a), 255, 255, 255);
        int botNeutral = withAlpha(bright, Math.round(scaleGlowAlpha(isDark ? 88 : 54) * a));
        int botAccent = withAlpha(bright, Math.round(scaleGlowAlpha(134) * a));

        RIM_PAINT.setStrokeWidth(Math.max(1.0f, AndroidUtilities.dpf2(0.95f)));
        RIM_PAINT.setShader(new LinearGradient(
                rect.left, rect.top,
                rect.right, rect.bottom,
                new int[] {
                        mixColors(topNeutral, topAccent, mix),
                        mixColors(midNeutral, midAccent, mix),
                        sideCol,
                        mixColors(botNeutral, botAccent, mix)
                },
                new float[] { 0f, 0.32f, 0.72f, 1f },
                Shader.TileMode.CLAMP));
        canvas.drawPath(path, RIM_PAINT);
        RIM_PAINT.setShader(null);

        // Pass 2: Top micro-catchlight ridge safely inset inside rounded corners
        float safeInset = Math.max(AndroidUtilities.dp(14), Math.min(AndroidUtilities.dp(24), rect.width() * 0.16f));
        if (rect.width() > safeInset * 2f + AndroidUtilities.dp(14) && rect.height() >= AndroidUtilities.dp(24)) {
            int save = canvas.save();
            try {
                canvas.clipPath(path);
                float x0 = rect.left + safeInset;
                float x1 = rect.right - safeInset;
                float y = rect.top + AndroidUtilities.dpf2(0.8f);
                int ridgeA = Math.round((56 + mix * 40) * a);
                int ridgePeak = Math.min(196, Math.round((ridgeA + 28) * a));
                RIDGE_PAINT.setStrokeWidth(Math.max(1.0f, AndroidUtilities.dpf2(0.9f)));
                RIDGE_PAINT.setShader(new LinearGradient(
                        x0, y, x1, y,
                        new int[] {
                                0x00FFFFFF,
                                Color.argb(ridgeA, 255, 255, 255),
                                Color.argb(ridgePeak, 255, 255, 255),
                                Color.argb(ridgeA, 255, 255, 255),
                                0x00FFFFFF
                        },
                        new float[] { 0f, 0.24f, 0.50f, 0.76f, 1f },
                        Shader.TileMode.CLAMP));
                canvas.drawLine(x0, y, x1, y, RIDGE_PAINT);
                RIDGE_PAINT.setShader(null);
            } finally {
                canvas.restoreToCount(save);
            }
        }
    }

    /**
     * Immediately propagates accent / glass changes across the entire running Telegram app
     * without requiring a restart.
     */
    public static void applyGlobalThemeLive() {
        try {
            if (XenongramConfig.isLiquidGlassEnabled()) {
                LiteMode.setAllFlags(LiteMode.getValue() | LiteMode.FLAG_LIQUID_GLASS | LiteMode.FLAG_CHAT_BLUR);
            }
        } catch (Throwable ignored) {}
        try {
            Theme.ThemeInfo active = Theme.getActiveTheme();
            if (active != null) {
                Theme.applyTheme(active, false, active.isDark());
            } else {
                Theme.applyPreviousTheme();
            }
        } catch (Throwable ignored) {
            try {
                Theme.applyPreviousTheme();
            } catch (Throwable ignored2) {}
        }
        try {
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.didSetNewTheme, false);
        } catch (Throwable ignored) {}
    }

    /** Backwards-compatible glass card drawable now backed by our true 6-layer Hyper-Crystal drawable. */
    public static Drawable createGlassCardDrawable(float radiusDp, int accentBorderColor, boolean accentFill) {
        return new XenongramUi.GlassSurfaceDrawable(
                accentFill ? XenongramUi.GlassSurfaceDrawable.TYPE_ACCENT_CARD : XenongramUi.GlassSurfaceDrawable.TYPE_CARD,
                radiusDp,
                accentBorderColor);
    }

    public static Drawable createAccentPillDrawable(float radiusDp) {
        return new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_PRIMARY_BUTTON, radiusDp, 0);
    }

    public static GradientDrawable createObsidianPageBackground() {
        int deep = deepAccent();
        return new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] {
                        mixColors(0xFF060911, deep, 0.22f) | 0xFF000000,
                        0xFF05060B,
                        mixColors(0xFF070A12, deep, 0.16f) | 0xFF000000
                });
    }
}
