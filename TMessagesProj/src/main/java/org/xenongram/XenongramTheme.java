package org.xenongram;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.SparseIntArray;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.ActionBar.Theme;

/**
 * Xenongram Hyper-Crystal Obsidian Liquid Glass Engine for Android (100% Full-App Coverage).
 *
 * - Enforces Obsidian Night mode whenever Liquid Glass is enabled (eliminating the Day/Night 50/50 split)
 * - Populates Theme.currentColors directly via applyPaletteToTable() AND hooks Theme.getColor()
 * - Provides live hardware-accelerated XenongramWallpaperDrawable (Obsidian + Dual Radial Accent Aurora Mesh)
 * - Drives 100% of BlurredBackgroundProviderImpl panels, ProfileActionsView pills, section cards, and chat bubbles
 * - Live instant fragment-stack recoloring via NotificationCenter.needSetDayNightTheme.
 */
public final class XenongramTheme {

    private static final Paint FILL_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIM_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIDGE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path TMP_PATH = new Path();
    private static final RectF TMP_RECT = new RectF();
    private static final float[] TMP_RADII = new float[8];

    private static final XenongramWallpaperDrawable CHAT_WALLPAPER = new XenongramWallpaperDrawable();

    static {
        FILL_PAINT.setStyle(Paint.Style.FILL);
        RIM_PAINT.setStyle(Paint.Style.STROKE);
        RIDGE_PAINT.setStyle(Paint.Style.STROKE);
        RIDGE_PAINT.setStrokeCap(Paint.Cap.ROUND);
    }

    private XenongramTheme() {}

    /**
     * Dynamic hardware-accelerated Chat Wallpaper matching Desktop Xenongram's xg-wallpaper:
     * Deep Obsidian Void base + top-left & bottom-right radial accent aurora clouds + subtle vignette.
     * Reads XenongramTheme.accentColor() and glowScale() dynamically on every frame.
     */
    public static final class XenongramWallpaperDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private int alpha = 255;

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) {
                return;
            }
            final int acc = accentColor();
            final int bright = brightAccent();
            final int deep = deepAccent();
            final float a = alpha / 255f;

            // 1. Deep Obsidian Diagonal Base
            int c0 = mixColors(0xFF060911, deep, 0.24f) | 0xFF000000;
            int c1 = 0xFF04060B;
            int c2 = mixColors(0xFF070B14, deep, 0.20f) | 0xFF000000;
            paint.setAlpha(alpha);
            paint.setShader(new LinearGradient(
                    b.left, b.top, b.right, b.bottom,
                    new int[] { c0, c1, c2 },
                    new float[] { 0f, 0.52f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(b, paint);

            // 2. Upper-left Accent Crystal Nebula
            float r1 = Math.max(w, h) * 0.62f;
            int a1 = Math.round(Math.min(115, scaleGlowAlpha(64)) * a);
            if (a1 > 2) {
                paint.setShader(new RadialGradient(
                        b.left + w * 0.18f,
                        b.top + h * 0.20f,
                        r1,
                        new int[] { withAlpha(acc, a1), withAlpha(deep, Math.round(a1 * 0.42f)), 0x00000000 },
                        new float[] { 0f, 0.52f, 1f },
                        Shader.TileMode.CLAMP));
                canvas.drawRect(b, paint);
            }

            // 3. Lower-right Bright Accent Refraction Aura
            float r2 = Math.max(w, h) * 0.56f;
            int a2 = Math.round(Math.min(96, scaleGlowAlpha(48)) * a);
            if (a2 > 2) {
                paint.setShader(new RadialGradient(
                        b.left + w * 0.84f,
                        b.top + h * 0.80f,
                        r2,
                        new int[] { withAlpha(bright, a2), withAlpha(acc, Math.round(a2 * 0.35f)), 0x00000000 },
                        new float[] { 0f, 0.50f, 1f },
                        Shader.TileMode.CLAMP));
                canvas.drawRect(b, paint);
            }
            paint.setShader(null);
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    public static Drawable getChatWallpaperDrawable() {
        return CHAT_WALLPAPER;
    }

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
     * Populates an entire Telegram SparseIntArray color table directly with Xenongram's
     * Obsidian Void + Dynamic Accent palette so Theme.currentColors, static Paints,
     * Drawables, ResourcesProviders, and BitmapSectionsItemDecoration are 100% synchronized.
     */
    public static void applyPaletteToTable(SparseIntArray table) {
        if (table == null || !XenongramConfig.isLiquidGlassEnabled()) {
            return;
        }
        int total = Theme.colorsCount;
        for (int key = 0; key < total; key++) {
            int base = table.get(key);
            int overridden = resolveThemedColor(key, base, true);
            if (overridden != base || table.indexOfKey(key) >= 0) {
                table.put(key, overridden);
            }
        }
    }

    /**
     * Global Xenongram Obsidian Liquid Glass color resolver.
     * Applies 100% consistently across all screens (chats, dialogs list, drawer, settings,
     * profile, headers, popups, dialogs) regardless of whether Telegram previously booted in Day or Night mode.
     */
    public static int resolveThemedColor(int key, int baseColor, boolean isDark) {
        if (!XenongramConfig.isLiquidGlassEnabled()) {
            return baseColor;
        }
        final int acc = accentColor();
        final int bright = brightAccent();
        final int soft = softAccent();
        final int deep = deepAccent();
        final int onAcc = contrastOnAccent();
        final int pressedAcc = mixColors(acc, Color.BLACK, 0.18f) | 0xFF000000;

        // 1. Primary Accent Surfaces, FABs, Badges, Switches, Checkboxes, Tabs, Progress
        if (key == Theme.key_chats_actionBackground
                || key == Theme.key_chats_unreadCounter
                || key == Theme.key_chats_tabUnreadActiveBackground
                || key == Theme.key_chats_archivePullDownBackgroundActive
                || key == Theme.key_chats_onlineCircle
                || key == Theme.key_chats_verifiedBackground
                || key == Theme.key_profile_verifiedBackground
                || key == Theme.key_profile_actionBackground
                || key == Theme.key_featuredStickers_addButton
                || key == Theme.key_switchTrackChecked
                || key == Theme.key_switch2TrackChecked
                || key == Theme.key_checkbox
                || key == Theme.key_checkboxSquareBackground
                || key == Theme.key_radioBackgroundChecked
                || key == Theme.key_progressCircle
                || key == Theme.key_fastScrollActive
                || key == Theme.key_avatar_actionBarIconBlue
                || key == Theme.key_actionBarTabLine
                || key == Theme.key_profile_tabSelectedLine
                || key == Theme.key_chat_goDownButtonCounterBackground
                || key == Theme.key_stories_circle1) {
            return acc;
        }

        if (key == Theme.key_stories_circle2) {
            return bright;
        }

        if (key == Theme.key_chats_actionPressedBackground
                || key == Theme.key_profile_actionPressedBackground
                || key == Theme.key_featuredStickers_addButtonPressed) {
            return pressedAcc;
        }

        if (key == Theme.key_chats_actionIcon
                || key == Theme.key_chats_unreadCounterText
                || key == Theme.key_checkboxCheck) {
            return onAcc;
        }

        // 2. Dynamic Accent Links, Headers, Icons, Checkmarks, Send Button, Reply Bars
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
                || key == Theme.key_chats_attachMessage
                || key == Theme.key_chats_pinnedIcon
                || key == Theme.key_chats_sentCheck
                || key == Theme.key_chats_sentReadCheck
                || key == Theme.key_chat_inReplyLine
                || key == Theme.key_chat_inReplyNameText) {
            return soft;
        }

        if (key == Theme.key_chat_messageLinkOut
                || key == Theme.key_chat_outSentCheck
                || key == Theme.key_chat_outSentCheckSelected
                || key == Theme.key_chat_outSentCheckRead
                || key == Theme.key_chat_outSentCheckReadSelected
                || key == Theme.key_chat_outReplyLine
                || key == Theme.key_chat_outReplyNameText
                || key == Theme.key_chat_outLoader) {
            return bright;
        }

        // 3. Global Non-Chat Obsidian Void & Surface Backgrounds (Dialogs, Settings, Profile, Headers, Drawer)
        final int obsidianVoid = mixColors(0xFF05070C, deep, 0.10f) | 0xFF000000;
        final int obsidianSurface = mixColors(0xFF0C1019, deep, 0.14f) | 0xFF000000;
        final int obsidianElevated = mixColors(0xFF111623, deep, 0.18f) | 0xFF000000;
        final int obsidianHeader = mixColors(0xFF080B13, deep, 0.16f) | 0xFF000000;

        if (key == Theme.key_windowBackgroundGray
                || key == Theme.key_windowBackgroundGrayShadow) {
            return obsidianVoid;
        }

        if (key == Theme.key_actionBarDefault
                || key == Theme.key_actionBarDefaultArchived
                || key == Theme.key_avatar_backgroundActionBarBlue
                || key == Theme.key_chats_menuTopBackground
                || key == Theme.key_chats_menuTopBackgroundCats
                || key == Theme.key_chat_topPanelBackground) {
            return obsidianHeader;
        }

        if (key == Theme.key_actionBarActionModeDefault
                || key == Theme.key_actionBarActionModeDefaultTop
                || key == Theme.key_chats_menuBackground
                || key == Theme.key_graySection) {
            return mixColors(0xFF090D16, deep, 0.15f) | 0xFF000000;
        }

        if (key == Theme.key_windowBackgroundWhite
                || key == Theme.key_dialogBackground
                || key == Theme.key_dialogBackgroundGray
                || key == Theme.key_chat_messagePanelBackground
                || key == Theme.key_chat_emojiPanelBackground) {
            return obsidianSurface;
        }

        if (key == Theme.key_actionBarDefaultSubmenuBackground
                || key == Theme.key_undo_background
                || key == Theme.key_chat_goDownButton
                || key == Theme.key_glass_targetMainTabs
                || key == Theme.key_glass_targetMainTopPanel) {
            return obsidianElevated;
        }

        if (key == Theme.key_chats_archivePullDownBackground
                || key == Theme.key_chats_archivePinBackground
                || key == Theme.key_chats_unreadCounterMuted
                || key == Theme.key_chats_tabUnreadUnactiveBackground) {
            return mixColors(0xFF1B2232, deep, 0.20f) | 0xFF000000;
        }

        // 4. Crisp Dark-Mode Text & Icon Legibility Guarantees (never dark-on-dark even if booted from Day theme)
        if (key == Theme.key_windowBackgroundWhiteBlackText
                || key == Theme.key_dialogTextBlack
                || key == Theme.key_chats_name
                || key == Theme.key_chats_nameArchived
                || key == Theme.key_chats_menuItemText
                || key == Theme.key_chats_menuName
                || key == Theme.key_actionBarDefaultTitle
                || key == Theme.key_actionBarDefaultIcon
                || key == Theme.key_actionBarDefaultSubmenuItem
                || key == Theme.key_profile_title
                || key == Theme.key_chat_messageTextIn
                || key == Theme.key_chat_messageTextOut
                || key == Theme.key_chat_messagePanelText) {
            return 0xFFF3F6FC;
        }

        if (key == Theme.key_windowBackgroundWhiteGrayText
                || key == Theme.key_windowBackgroundWhiteGrayText2
                || key == Theme.key_windowBackgroundWhiteGrayText3
                || key == Theme.key_windowBackgroundWhiteGrayText4
                || key == Theme.key_dialogTextGray2
                || key == Theme.key_graySectionText
                || key == Theme.key_chats_message
                || key == Theme.key_chats_messageArchived
                || key == Theme.key_chats_date
                || key == Theme.key_chats_menuPhone
                || key == Theme.key_actionBarDefaultSubtitle
                || key == Theme.key_avatar_subtitleInProfileBlue
                || key == Theme.key_actionBarTabUnactiveText
                || key == Theme.key_profile_tabText
                || key == Theme.key_chat_messagePanelHint
                || key == Theme.key_chat_inTimeText) {
            return 0xFF8C97AB;
        }

        if (key == Theme.key_chat_outTimeText) {
            return withAlpha(0xFFEAF0FF, 196);
        }

        if (key == Theme.key_windowBackgroundWhiteGrayIcon
                || key == Theme.key_dialogIcon
                || key == Theme.key_chats_menuItemIcon
                || key == Theme.key_actionBarDefaultSubmenuItemIcon
                || key == Theme.key_chat_messagePanelIcons) {
            return 0xFF98A4BA;
        }

        if (key == Theme.key_switchTrack
                || key == Theme.key_switch2Track) {
            return 0xFF283144;
        }

        if (key == Theme.key_divider
                || key == Theme.key_chat_emojiPanelShadowLine) {
            return 0x16FFFFFF;
        }

        if (key == Theme.key_listSelector
                || key == Theme.key_dialogButtonSelector
                || key == Theme.key_actionBarDefaultSelector
                || key == Theme.key_actionBarTabSelector
                || key == Theme.key_avatar_actionBarSelectorBlue) {
            return withAlpha(bright, 28);
        }

        // 5. Chat Incoming & Outgoing Hyper-Crystal Bubbles & Service Pills
        if (key == Theme.key_chat_inBubble) {
            return mixColors(0xFF121724, deep, 0.16f) | 0xFF000000;
        }
        if (key == Theme.key_chat_inBubbleSelected) {
            return mixColors(0xFF1A2235, acc, 0.24f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubble
                || key == Theme.key_chat_outBubbleGradient1) {
            return mixColors(0xFF0E1320, acc, 0.46f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubbleGradient2
                || key == Theme.key_chat_outBubbleGradient3) {
            return mixColors(0xFF0A0E19, deep, 0.56f) | 0xFF000000;
        }
        if (key == Theme.key_chat_outBubbleSelected) {
            return mixColors(0xFF131B2D, acc, 0.58f) | 0xFF000000;
        }

        if (key == Theme.key_chat_serviceBackground) {
            return withAlpha(mixColors(0xFF0D121E, deep, 0.28f), 178);
        }
        if (key == Theme.key_chat_serviceBackgroundSelected) {
            return withAlpha(mixColors(0xFF151D2F, acc, 0.34f), 204);
        }
        if (key == Theme.key_chat_serviceText
                || key == Theme.key_chat_serviceLink
                || key == Theme.key_chat_serviceIcon) {
            return 0xEEFFFFFF;
        }
        if (key == Theme.key_chat_unreadMessagesStartBackground) {
            return withAlpha(mixColors(0xFF0E1422, deep, 0.24f), 210);
        }
        if (key == Theme.key_chat_unreadMessagesStartText) {
            return soft;
        }

        // 6. Deep Obsidian + Dynamic Accent Chat Wallpaper Gradient Keys
        if (key == Theme.key_chat_wallpaper) {
            return mixColors(0xFF05080F, deep, 0.18f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to1) {
            return mixColors(0xFF080D19, acc, 0.22f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to2) {
            return mixColors(0xFF050811, deep, 0.20f) | 0xFF000000;
        }
        if (key == Theme.key_chat_wallpaper_gradient_to3) {
            return mixColors(0xFF070B15, bright, 0.14f) | 0xFF000000;
        }

        return baseColor;
    }

    /**
     * Adjusts the alpha of native BlurredBackgroundDrawable glass fills across ALL panels
     * (mainTabs, topPanel, ChatActivity top & bottom bars, popup menus, action bars, sheets)
     * so GPU RenderNode blur shines through uniformly everywhere.
     */
    public static float getGlassPanelFillAlpha(float defaultAlpha, boolean isDark) {
        if (!XenongramConfig.isLiquidGlassEnabled()) {
            return defaultAlpha;
        }
        float s = transparencyAlphaScale(); // 0.40..1.15
        return Math.max(0.32f, Math.min(0.84f, 0.86f * s));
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

            // 1. Obsidian crystal prism veil
            int topVeil = withAlpha(mixColors(0xFF1A2030, deep, 0.18f), Math.round(scaleGlassAlpha(52, 18, 96) * aMul));
            int botVeil = withAlpha(mixColors(0xFF080A12, deep, 0.14f), Math.round(scaleGlassAlpha(78, 28, 128) * aMul));
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.bottom,
                    topVeil, botVeil, Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT, FILL_PAINT);

            // 2. Curved top optical lens caustic wash
            float causticH = Math.min(AndroidUtilities.dp(36), TMP_RECT.height() * 0.52f);
            int cTop = Color.argb(Math.round(44 * aMul), 255, 255, 255);
            int cMid = Color.argb(Math.round(12 * aMul), 255, 255, 255);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.top + causticH,
                    new int[] { cTop, cMid, 0x00FFFFFF },
                    new float[] { 0f, 0.42f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.top, TMP_RECT.right, TMP_RECT.top + causticH, FILL_PAINT);

            // 3. Lower subtle accent prism refraction bounce
            float bounceH = Math.min(AndroidUtilities.dp(24), TMP_RECT.height() * 0.36f);
            int bAlpha = Math.round(scaleGlowAlpha(44) * aMul);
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
        drawSpecularBorder(canvas, path, TMP_RECT, 0.26f, aMul, true);
    }

    /**
     * Paints Desktop-parity Liquid Glass caustic sheen + razor-sharp 1dp Fresnel border
     * onto rounded Settings / Profile / Info section cards.
     * NEVER draws when both topRadius and bottomRadius are <= 0.5f (prevents square borders!).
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
                || (topRadius <= 0.5f && bottomRadius <= 0.5f)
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

        final int save = canvas.save();
        try {
            canvas.clipPath(TMP_PATH);
            float sheenH = Math.min(AndroidUtilities.dp(34), TMP_RECT.height() * 0.35f);
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.top + sheenH,
                    Color.argb(Math.round(22 * aMul), 255, 255, 255),
                    0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.top, TMP_RECT.right, TMP_RECT.top + sheenH, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        drawSpecularBorder(canvas, TMP_PATH, TMP_RECT, 0.14f, aMul, true);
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

            int cTop = withAlpha(mixColors(0xFF1A2234, acc, 0.44f), Math.round(scaleGlassAlpha(172, 98, 216) * aMul));
            int cMid = withAlpha(mixColors(0xFF101624, acc, 0.26f), Math.round(scaleGlassAlpha(180, 110, 224) * aMul));
            int cBot = withAlpha(mixColors(0xFF0A0E18, deep, 0.34f), Math.round(scaleGlassAlpha(194, 124, 234) * aMul));
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.top,
                    TMP_RECT.left, TMP_RECT.bottom,
                    new int[] { cTop, cMid, cBot },
                    new float[] { 0f, 0.54f, 1f },
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT, FILL_PAINT);

            FILL_PAINT.setShader(new RadialGradient(
                    TMP_RECT.centerX(), TMP_RECT.top,
                    Math.max(TMP_RECT.width() * 0.62f, TMP_RECT.height() * 0.85f),
                    Color.argb(Math.round(60 * aMul), 255, 255, 255),
                    0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT, FILL_PAINT);

            float bounceH = TMP_RECT.height() * 0.34f;
            FILL_PAINT.setShader(new LinearGradient(
                    TMP_RECT.left, TMP_RECT.bottom - bounceH,
                    TMP_RECT.left, TMP_RECT.bottom,
                    withAlpha(acc, 0),
                    withAlpha(bright, Math.round(scaleGlowAlpha(66) * aMul)),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(TMP_RECT.left, TMP_RECT.bottom - bounceH, TMP_RECT.right, TMP_RECT.bottom, FILL_PAINT);
            FILL_PAINT.setShader(null);
        } finally {
            canvas.restoreToCount(save);
        }

        drawSpecularBorder(canvas, TMP_PATH, TMP_RECT, 0.56f, aMul, true);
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
     * Pass 1: 1dp 4-stop asymmetric diagonal Fresnel rim.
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
     * Resolves Telegram's built-in dark theme ("Night" or "Dark Blue") so Xenongram
     * never gets stuck in Day ("Blue") mode after a fresh login.
     */
    public static Theme.ThemeInfo resolveDarkThemeInfo(Theme.ThemeInfo candidate) {
        if (!XenongramConfig.isLiquidGlassEnabled()) {
            return candidate;
        }
        if (candidate != null && candidate.isDark()) {
            return candidate;
        }
        Theme.ThemeInfo night = Theme.getTheme("Night");
        if (night == null) {
            night = Theme.getTheme("Dark Blue");
        }
        return night != null ? night : candidate;
    }

    /**
     * Immediately propagates accent / glass changes across 100% of the running Telegram app
     * (all open & background fragments in LaunchActivity's stack, chat wallpapers, paints,
     * blur drawables, and system bars) in a single frame without requiring a restart.
     */
    public static void applyGlobalThemeLive() {
        try {
            if (XenongramConfig.isLiquidGlassEnabled()) {
                Theme.selectedAutoNightType = Theme.AUTO_NIGHT_TYPE_NONE;
                LiteMode.setAllFlags(LiteMode.getValue() | LiteMode.FLAG_LIQUID_GLASS | LiteMode.FLAG_CHAT_BLUR);
            }
        } catch (Throwable ignored) {}

        Theme.ThemeInfo target = null;
        try {
            target = resolveDarkThemeInfo(Theme.getActiveTheme());
            if (target != null) {
                Theme.applyTheme(target, true, true);
            }
            Theme.refreshThemeColors(true, false);
        } catch (Throwable ignored) {}

        final Theme.ThemeInfo finalTarget = target;
        AndroidUtilities.runOnUIThread(() -> {
            try {
                CHAT_WALLPAPER.invalidateSelf();
                if (finalTarget != null) {
                    NotificationCenter.getGlobalInstance().postNotificationName(
                            NotificationCenter.needSetDayNightTheme,
                            finalTarget,
                            Boolean.TRUE,
                            null,
                            -1);
                }
                NotificationCenter.getGlobalInstance().postNotificationName(
                        NotificationCenter.didSetNewTheme, false, true, true);
                NotificationCenter.getGlobalInstance().postNotificationName(
                        NotificationCenter.didSetNewWallpapper);
            } catch (Throwable ignored) {}
        });
    }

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
                        mixColors(0xFF060911, deep, 0.24f) | 0xFF000000,
                        0xFF04060B,
                        mixColors(0xFF070B14, deep, 0.20f) | 0xFF000000
                });
    }
}
