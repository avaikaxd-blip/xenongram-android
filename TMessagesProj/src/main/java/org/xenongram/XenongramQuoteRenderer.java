package org.xenongram;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;

/**
 * Xenongram Quote Studio Renderer for Android — 100% Desktop v7 Parity.
 *
 * - All 7 exact Desktop builtin styles: Xenon, Стандарт, Гейский (animated 6-stripe Pride + Pride badge),
 *   Огонь (animated flame glow + fiery shimmer), Неон (animated cyan glow + shimmer),
 *   Золото (animated gold glow + shimmer), Светлый.
 * - Persistent user custom styles (styles/index.json + PNG) & one-off Paint backgrounds
 *   with Rust perceived-luminance adaptive contrast scrim.
 * - All 4 Desktop NickEffect modes: Theme ("По стилю"), Solid ("Один цвет"),
 *   RgbGlow ("RGB Свечение" with HSV cycle / custom glow + intensity),
 *   Multicolor ("Мультицвет" with Wave / Gradient / Pulse patterns).
 * - Multi-message chained QuoteEntry support, 4 Avatar modes (Original / Custom / Initials / Hidden),
 *   tight dynamic bubble width, and proportional 512x512 downscaling (never clips tall quotes).
 */
public final class XenongramQuoteRenderer {

    public static final int NICK_MODE_THEME = 0;
    public static final int NICK_MODE_SOLID = 1;
    public static final int NICK_MODE_RGB_GLOW = 2;
    public static final int NICK_MODE_MULTICOLOR = 3;

    public static final int PATTERN_WAVE = 0;
    public static final int PATTERN_GRADIENT = 1;
    public static final int PATTERN_PULSE = 2;

    public static final int AVATAR_ORIGINAL_OR_CUSTOM = 0;
    public static final int AVATAR_INITIALS = 1;
    public static final int AVATAR_HIDDEN = 2;

    public static final String[] NICK_MODE_NAMES = new String[] {
            "По стилю",
            "Один цвет",
            "RGB Свечение",
            "Мультицвет"
    };

    public static final String[] MULTI_PATTERN_NAMES = new String[] {
            "Волна",
            "Градиент",
            "Пульс"
    };

    private static final int[] PRIDE_COLORS = new int[] {
            0xFFE40303, 0xFFFF8C00, 0xFFFFED00,
            0xFF008026, 0xFF24408E, 0xFF732982
    };

    private static final int[] BRIGHT_RAINBOW = new int[] {
            0xFFFF6B6B, 0xFFFFB84D, 0xFFFFF066,
            0xFF6BEB8F, 0xFF6BC5FF, 0xFFD485FF
    };

    private static final double TWO_PI = Math.PI * 2.0;

    public static final class QuoteStyle {
        public String id = "xenon";
        public String name = "Xenon";
        public boolean isBuiltin = true;
        public int bgColor = 0xFF120D11;
        public int bgColorEnd = 0xFF170D13;
        public int borderColor = 0xFFC81E3A;
        public int textColor = 0xFFF5F5F5;
        public int nameColor = 0xFFFF3B5C;
        public int glowColor = 0xFFC81E3A;
        public int replyAccent = 0xFFFF3B5C;
        public int replyBg = 0xFF2A121B;
        public boolean animatedTheme = false;
        public String customPngPath = null;
    }

    public static final class NickEffect {
        public int mode = NICK_MODE_THEME;
        public int solidColor = 0xFFFF244C;
        public boolean rgbCycle = true;
        public int glowColor = 0xFFFF244C;
        public float glowIntensity = 1.0f; // 0.2..2.0
        public int[] multiColors = new int[] { 0xFFFF244C, 0xFFFFFFFF, 0xFF38BDF8, 0xFFA855F7 };
        public int multiPattern = PATTERN_WAVE;
    }

    public static final class QuoteEntry {
        public String authorName = "Xenongram";
        public String text = "";
        public Bitmap avatar = null;
        public int avatarMode = AVATAR_ORIGINAL_OR_CUSTOM;
        public int fallbackColor = 0xFFC81E3A;
        public String replyAuthor = "";
        public String replyText = "";

        public QuoteEntry copy() {
            QuoteEntry c = new QuoteEntry();
            c.authorName = authorName;
            c.text = text;
            c.avatar = avatar;
            c.avatarMode = avatarMode;
            c.fallbackColor = fallbackColor;
            c.replyAuthor = replyAuthor;
            c.replyText = replyText;
            return c;
        }
    }

    public static final class QuoteSpec {
        public String styleId = "xenon";
        public Bitmap oneOffBackground = null;
        public final NickEffect nameEffect = new NickEffect();
        public final List<QuoteEntry> entries = new ArrayList<>();
    }

    private XenongramQuoteRenderer() {}

    public static List<QuoteStyle> getBuiltinStyles() {
        List<QuoteStyle> list = new ArrayList<>(7);

        QuoteStyle xenon = new QuoteStyle();
        xenon.id = "xenon";
        xenon.name = "Xenon";
        xenon.bgColor = 0xFF120D11;
        xenon.bgColorEnd = 0xFF170D13;
        xenon.borderColor = 0xFFC81E3A;
        xenon.textColor = 0xFFF5F5F5;
        xenon.nameColor = 0xFFFF3B5C;
        xenon.glowColor = 0xFFC81E3A;
        xenon.replyAccent = 0xFFFF3B5C;
        xenon.replyBg = 0xFF2A121B;
        xenon.animatedTheme = false;
        list.add(xenon);

        QuoteStyle def = new QuoteStyle();
        def.id = "default";
        def.name = "Стандарт";
        def.bgColor = 0xFF182533;
        def.bgColorEnd = 0xFF182533;
        def.borderColor = 0xFF27394D;
        def.textColor = 0xFFF5F5F5;
        def.nameColor = 0xFF64B5F6;
        def.glowColor = 0;
        def.replyAccent = 0xFF64B5F6;
        def.replyBg = 0xFF1F3042;
        def.animatedTheme = false;
        list.add(def);

        QuoteStyle gay = new QuoteStyle();
        gay.id = "gay";
        gay.name = "Гейский";
        gay.bgColor = 0xFFE40303;
        gay.bgColorEnd = 0xFF732982;
        gay.borderColor = 0xC8FFFFFF;
        gay.textColor = 0xFFFFFFFF;
        gay.nameColor = 0xFFFFFFFF;
        gay.glowColor = 0xFFFF60B0;
        gay.replyAccent = 0xFFFFD54F;
        gay.replyBg = 0x820C0A12;
        gay.animatedTheme = true;
        list.add(gay);

        QuoteStyle fire = new QuoteStyle();
        fire.id = "fire";
        fire.name = "Огонь";
        fire.bgColor = 0xFF30100A;
        fire.bgColorEnd = 0xFF180908;
        fire.borderColor = 0xFFFF6E1E;
        fire.textColor = 0xFFFFF3EC;
        fire.nameColor = 0xFFFF8533;
        fire.glowColor = 0xFFFF6E1E;
        fire.replyAccent = 0xFFFF8533;
        fire.replyBg = 0xFF3D170F;
        fire.animatedTheme = true;
        list.add(fire);

        QuoteStyle neon = new QuoteStyle();
        neon.id = "neon";
        neon.name = "Неон";
        neon.bgColor = 0xFF0A1A28;
        neon.bgColorEnd = 0xFF06111B;
        neon.borderColor = 0xFF00EBFF;
        neon.textColor = 0xFFEBFBFF;
        neon.nameColor = 0xFF00EBFF;
        neon.glowColor = 0xFF00EBFF;
        neon.replyAccent = 0xFF00EBFF;
        neon.replyBg = 0xFF0D293D;
        neon.animatedTheme = true;
        list.add(neon);

        QuoteStyle gold = new QuoteStyle();
        gold.id = "gold";
        gold.name = "Золото";
        gold.bgColor = 0xFF2C220C;
        gold.bgColorEnd = 0xFF161107;
        gold.borderColor = 0xFFEBB937;
        gold.textColor = 0xFFFFF9E6;
        gold.nameColor = 0xFFF5CA4E;
        gold.glowColor = 0xFFEBB937;
        gold.replyAccent = 0xFFF5CA4E;
        gold.replyBg = 0xFF382B10;
        gold.animatedTheme = true;
        list.add(gold);

        QuoteStyle light = new QuoteStyle();
        light.id = "light";
        light.name = "Светлый";
        light.bgColor = 0xFFFFFFFF;
        light.bgColorEnd = 0xFFFFFFFF;
        light.borderColor = 0xFFD7DCE3;
        light.textColor = 0xFF14181F;
        light.nameColor = 0xFF1E6FEB;
        light.glowColor = 0;
        light.replyAccent = 0xFF1E6FEB;
        light.replyBg = 0xFFEEF2F7;
        light.animatedTheme = false;
        list.add(light);

        return list;
    }

    private static File stylesDir() {
        File d = new File(XenongramConfig.getDataDir(), "styles");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static synchronized List<QuoteStyle> loadStyles() {
        List<QuoteStyle> all = getBuiltinStyles();
        File idx = new File(stylesDir(), "index.json");
        if (!idx.exists()) return all;
        try (FileInputStream fis = new FileInputStream(idx)) {
            byte[] buf = new byte[(int) idx.length()];
            int n = fis.read(buf);
            if (n > 0) {
                JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    QuoteStyle s = new QuoteStyle();
                    s.id = o.optString("id", "");
                    if (s.id.isEmpty()) continue;
                    s.name = o.optString("name", "Стиль");
                    s.isBuiltin = false;
                    s.bgColor = o.optInt("bgColor", 0xFF18181E);
                    s.bgColorEnd = o.optInt("bgColorEnd", s.bgColor);
                    s.borderColor = o.optInt("borderColor", 0x99FFFFFF);
                    s.textColor = o.optInt("textColor", 0xFFF5F5F5);
                    s.nameColor = o.optInt("nameColor", 0xFF64B5F6);
                    s.replyAccent = o.optInt("replyAccent", s.nameColor);
                    s.replyBg = o.optInt("replyBg", 0x44000000);
                    String png = o.optString("png", "");
                    if (!png.isEmpty()) {
                        File pf = new File(stylesDir(), png);
                        if (pf.exists()) {
                            s.customPngPath = pf.getAbsolutePath();
                        }
                    }
                    all.add(s);
                }
            }
        } catch (Throwable ignored) {}
        return all;
    }

    public static synchronized QuoteStyle saveCustomStyle(String name, Bitmap bg) {
        if (bg == null) return resolveStyle("xenon");
        String id = "custom_" + System.currentTimeMillis();
        String cleanName = TextUtils.isEmpty(name) ? "Свой стиль" : name.trim();
        String pngFile = id + ".png";
        File outPng = new File(stylesDir(), pngFile);
        try (FileOutputStream fos = new FileOutputStream(outPng)) {
            bg.compress(Bitmap.CompressFormat.PNG, 96, fos);
        } catch (Throwable ignored) {}

        double lum = XenongramNative.measureLuminance(bg);
        boolean bright = lum >= 150.0;

        QuoteStyle s = new QuoteStyle();
        s.id = id;
        s.name = cleanName;
        s.isBuiltin = false;
        s.bgColor = bright ? 0xFFF4F6FA : 0xFF141822;
        s.bgColorEnd = s.bgColor;
        s.borderColor = bright ? 0xAA94A3B8 : 0x88FFFFFF;
        s.textColor = bright ? 0xFF12161F : 0xFFF8FAFF;
        s.nameColor = bright ? 0xFF1E6FEB : XenongramTheme.brightAccent();
        s.replyAccent = s.nameColor;
        s.replyBg = bright ? 0x26000000 : 0x55000000;
        s.customPngPath = outPng.getAbsolutePath();

        List<QuoteStyle> current = loadStyles();
        JSONArray arr = new JSONArray();
        try {
            for (QuoteStyle item : current) {
                if (item.isBuiltin) continue;
                arr.put(serializeCustomStyle(item));
            }
            arr.put(serializeCustomStyle(s));
            try (FileOutputStream fos = new FileOutputStream(new File(stylesDir(), "index.json"))) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
        return s;
    }

    public static synchronized void deleteCustomStyle(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<QuoteStyle> current = loadStyles();
        JSONArray arr = new JSONArray();
        try {
            for (QuoteStyle item : current) {
                if (item.isBuiltin) continue;
                if (id.equals(item.id)) {
                    if (item.customPngPath != null) {
                        try { new File(item.customPngPath).delete(); } catch (Throwable ignored) {}
                    }
                    continue;
                }
                arr.put(serializeCustomStyle(item));
            }
            try (FileOutputStream fos = new FileOutputStream(new File(stylesDir(), "index.json"))) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    private static JSONObject serializeCustomStyle(QuoteStyle s) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("name", s.name);
        o.put("bgColor", s.bgColor);
        o.put("bgColorEnd", s.bgColorEnd);
        o.put("borderColor", s.borderColor);
        o.put("textColor", s.textColor);
        o.put("nameColor", s.nameColor);
        o.put("replyAccent", s.replyAccent);
        o.put("replyBg", s.replyBg);
        if (s.customPngPath != null) {
            o.put("png", new File(s.customPngPath).getName());
        }
        return o;
    }

    public static QuoteStyle resolveStyle(String id) {
        List<QuoteStyle> all = loadStyles();
        if (!TextUtils.isEmpty(id)) {
            for (QuoteStyle s : all) {
                if (id.equals(s.id)) return s;
            }
        }
        return all.get(0);
    }

    public static boolean isAnimated(QuoteSpec spec) {
        if (spec == null) return false;
        QuoteStyle style = resolveStyle(spec.styleId);
        if (style.animatedTheme) return true;
        if (spec.nameEffect.mode == NICK_MODE_RGB_GLOW) return true;
        return spec.nameEffect.mode == NICK_MODE_MULTICOLOR
                && spec.nameEffect.multiColors != null
                && spec.nameEffect.multiColors.length >= 2;
    }

    private static float wrapUnit(float v) {
        float w = v % 1.0f;
        return w < 0f ? (w + 1.0f) : w;
    }

    private static int samplePaletteLoop(int[] colors, float u) {
        if (colors == null || colors.length == 0) return Color.WHITE;
        if (colors.length == 1) return colors[0];
        int n = colors.length;
        float scaled = wrapUnit(u) * n;
        int idx0 = ((int) Math.floor(scaled)) % n;
        int idx1 = (idx0 + 1) % n;
        float frac = scaled - (float) Math.floor(scaled);
        return XenongramTheme.mixColors(colors[idx0], colors[idx1], frac);
    }

    private static String extractInitials(String name) {
        if (TextUtils.isEmpty(name)) return "X";
        String clean = name.trim();
        if (clean.isEmpty()) return "X";
        String[] parts = clean.split("\\s+");
        StringBuilder sb = new StringBuilder(2);
        for (String p : parts) {
            if (p.isEmpty()) continue;
            int cp = p.codePointAt(0);
            sb.appendCodePoint(Character.toUpperCase(cp));
            if (sb.codePointCount(0, sb.length()) >= 2) break;
        }
        return sb.length() == 0 ? "X" : sb.toString();
    }

    private static final class PreparedEntry {
        QuoteEntry src;
        String authorText;
        String initials;
        float authorWidth;
        boolean showPrideBadge;
        boolean showAvatarColumn;
        String replyAuthor;
        String replyText;
        float replyHeight;
        StaticLayout replyBodyLayout;
        StaticLayout bodyLayout;
        float bodyHeight;
        RectF avatarRect;
        RectF bubbleRect;
    }

    public static Bitmap renderQuote(QuoteSpec spec, float phase) {
        if (spec == null) {
            spec = new QuoteSpec();
        }
        final QuoteStyle style = resolveStyle(spec.styleId);
        final boolean isGay = "gay".equals(style.id);

        Bitmap rawBg = spec.oneOffBackground;
        if (rawBg == null && style.customPngPath != null) {
            try {
                rawBg = BitmapFactory.decodeFile(style.customPngPath);
            } catch (Throwable ignored) {}
        }
        final boolean hasBgImage = (rawBg != null && !rawBg.isRecycled());
        final double bgLum = hasBgImage
                ? XenongramNative.measureLuminance(rawBg)
                : (0.2126 * Color.red(style.bgColor) + 0.7152 * Color.green(style.bgColor) + 0.0722 * Color.blue(style.bgColor));
        final boolean bgIsBright = hasBgImage ? (bgLum >= 145.0) : (bgLum >= 150.0);

        List<QuoteEntry> sourceEntries = spec.entries;
        if (sourceEntries.isEmpty()) {
            QuoteEntry fallback = new QuoteEntry();
            fallback.authorName = "Xenongram";
            fallback.text = " ";
            sourceEntries = new ArrayList<>(1);
            sourceEntries.add(fallback);
        }

        final float outerPad = 12f;
        final float avatarSize = 58f;
        final float avatarGap = 13f;
        final float entryGap = 10f;
        final float bubbleRadius = 22f;
        final float bubblePadX = 18f;
        final float bubblePadTop = 14f;
        final float bubblePadBot = 15f;
        final float minBubbleW = 188f;
        final float prideBadgeW = 20f;
        final float prideBadgeH = 13f;
        final float prideBadgeGap = 7f;

        TextPaint authorPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        authorPaint.setTextSize(21f);
        authorPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        TextPaint replyAuthorPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        replyAuthorPaint.setTextSize(16.5f);
        replyAuthorPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        TextPaint replyTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        replyTextPaint.setTextSize(16f);

        TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setTextSize(20.5f);

        boolean anyAvatarShown = false;
        for (QuoteEntry qe : sourceEntries) {
            if (qe != null && qe.avatarMode != AVATAR_HIDDEN) {
                anyAvatarShown = true;
                break;
            }
        }

        final float leftColumn = anyAvatarShown ? (avatarSize + avatarGap) : 0f;
        final float maxBubbleW = 512f - 2f * outerPad - leftColumn;
        final int maxTextW = Math.max(120, Math.round(maxBubbleW - 2f * bubblePadX));

        List<PreparedEntry> prepared = new ArrayList<>(sourceEntries.size());
        float maxUsedBubbleW = minBubbleW;
        float cursorY = outerPad;

        for (QuoteEntry src : sourceEntries) {
            if (src == null) continue;
            PreparedEntry pe = new PreparedEntry();
            pe.src = src;
            pe.showAvatarColumn = anyAvatarShown && (src.avatarMode != AVATAR_HIDDEN);
            String cleanAuthor = src.authorName == null ? "" : src.authorName.replace('\n', ' ').trim();
            pe.initials = extractInitials(cleanAuthor);
            pe.showPrideBadge = isGay && !cleanAuthor.isEmpty();

            float contentW = 0f;
            float innerH = bubblePadTop + bubblePadBot;

            if (!cleanAuthor.isEmpty()) {
                float badgeReserve = pe.showPrideBadge ? (prideBadgeGap + prideBadgeW) : 0f;
                CharSequence elided = TextUtils.ellipsize(cleanAuthor, authorPaint, Math.max(50f, maxTextW - badgeReserve), TextUtils.TruncateAt.END);
                pe.authorText = elided.toString();
                pe.authorWidth = authorPaint.measureText(pe.authorText);
                contentW = Math.max(contentW, pe.authorWidth + badgeReserve);
                innerH += 26f;
            } else {
                pe.authorText = "";
            }

            String ra = src.replyAuthor == null ? "" : src.replyAuthor.replace('\n', ' ').trim();
            String rt = src.replyText == null ? "" : src.replyText.replace('\n', ' ').trim();
            if (!ra.isEmpty() || !rt.isEmpty()) {
                int replyInnerMaxW = Math.max(70, maxTextW - 26);
                float rw = 0f;
                float rh = 10f;
                if (!ra.isEmpty()) {
                    pe.replyAuthor = TextUtils.ellipsize(ra, replyAuthorPaint, replyInnerMaxW, TextUtils.TruncateAt.END).toString();
                    rw = Math.max(rw, replyAuthorPaint.measureText(pe.replyAuthor));
                    rh += 20f;
                }
                if (!rt.isEmpty()) {
                    pe.replyText = rt;
                    pe.replyBodyLayout = StaticLayout.Builder
                            .obtain(rt, 0, rt.length(), replyTextPaint, replyInnerMaxW)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setMaxLines(2)
                            .setEllipsize(TextUtils.TruncateAt.END)
                            .build();
                    for (int li = 0; li < pe.replyBodyLayout.getLineCount(); li++) {
                        rw = Math.max(rw, pe.replyBodyLayout.getLineWidth(li));
                    }
                    rh += pe.replyBodyLayout.getHeight() + 2f;
                }
                pe.replyHeight = rh + 6f;
                contentW = Math.max(contentW, rw + 28f);
                if (!pe.authorText.isEmpty()) innerH += 6f;
                innerH += pe.replyHeight;
            }

            String body = TextUtils.isEmpty(src.text) ? " " : src.text.trim();
            pe.bodyLayout = StaticLayout.Builder
                    .obtain(body, 0, body.length(), bodyPaint, maxTextW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(3f, 1.0f)
                    .build();
            pe.bodyHeight = pe.bodyLayout.getHeight();
            float naturalBodyW = 0f;
            for (int li = 0; li < pe.bodyLayout.getLineCount(); li++) {
                naturalBodyW = Math.max(naturalBodyW, pe.bodyLayout.getLineWidth(li));
            }
            contentW = Math.max(contentW, naturalBodyW);
            if (pe.replyHeight > 0f) {
                innerH += 8f;
            } else if (!pe.authorText.isEmpty()) {
                innerH += 5f;
            }
            innerH += pe.bodyHeight;

            float bw = Math.max(minBubbleW, Math.min(maxBubbleW, (float) Math.ceil(contentW) + 2f * bubblePadX));
            float bh = Math.max(pe.showAvatarColumn ? avatarSize : 48f, (float) Math.ceil(innerH));
            maxUsedBubbleW = Math.max(maxUsedBubbleW, bw);

            float bx = outerPad + leftColumn;
            pe.avatarRect = new RectF(outerPad, cursorY, outerPad + avatarSize, cursorY + avatarSize);
            pe.bubbleRect = new RectF(bx, cursorY, bx + bw, cursorY + bh);

            cursorY += bh + entryGap;
            prepared.add(pe);
        }

        int logicalW = Math.max(64, Math.round(2f * outerPad + leftColumn + maxUsedBubbleW));
        int logicalH = Math.max(64, Math.round(cursorY - entryGap + outerPad));

        // Proportional auto-downscale so tall or multi-message quotes fit 512x512 cleanly without ever clipping!
        float scale = 1.0f;
        int outW = logicalW;
        int outH = logicalH;
        if (logicalW > 512 || logicalH > 512) {
            scale = Math.min(512f / logicalW, 512f / logicalH);
            outW = Math.max(2, Math.min(512, (Math.round(logicalW * scale) + 1) & ~1));
            outH = Math.max(2, Math.min(512, (Math.round(logicalH * scale) + 1) & ~1));
        } else {
            // Normalize sticker major dimension to 512px for crisp Telegram sticker rendering
            scale = Math.min(512f / logicalW, 512f / logicalH);
            if (scale > 1.0f) {
                outW = Math.max(2, Math.min(512, (Math.round(logicalW * scale) + 1) & ~1));
                outH = Math.max(2, Math.min(512, (Math.round(logicalH * scale) + 1) & ~1));
            }
        }

        Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if (Math.abs(scale - 1.0f) > 0.001f) {
            c.scale((float) outW / logicalW, (float) outH / logicalH);
        }

        final boolean needsBodyShadow = hasBgImage || isGay;
        final boolean darkBodyShadow = !bgIsBright || isGay;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Path clipPath = new Path();

        for (PreparedEntry pe : prepared) {
            if (pe.showAvatarColumn) {
                drawAvatar(c, pe, style, paint, clipPath);
            }

            // Bubble box & theme effects
            clipPath.rewind();
            clipPath.addRoundRect(pe.bubbleRect, bubbleRadius, bubbleRadius, Path.Direction.CW);
            drawStyledBubbleBox(c, pe.bubbleRect, clipPath, style, rawBg, bgLum, phase, paint);

            float textX = pe.bubbleRect.left + bubblePadX;
            float contentMaxW = pe.bubbleRect.width() - 2f * bubblePadX;
            float y = pe.bubbleRect.top + bubblePadTop;

            if (!pe.authorText.isEmpty()) {
                drawStyledAuthorName(
                        c,
                        pe.authorText,
                        authorPaint,
                        textX,
                        y,
                        pe.authorWidth,
                        style,
                        spec.nameEffect,
                        hasBgImage,
                        bgIsBright,
                        phase,
                        pe.showPrideBadge,
                        prideBadgeW,
                        prideBadgeH,
                        prideBadgeGap);
                y += 26f;
            }

            if (pe.replyHeight > 0f) {
                if (!pe.authorText.isEmpty()) y += 6f;
                RectF rRect = new RectF(textX, y, textX + contentMaxW, y + pe.replyHeight);
                int rBgCol = (hasBgImage || isGay)
                        ? (darkBodyShadow ? 0x60000000 : 0x92FFFFFF)
                        : style.replyBg;
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(null);
                paint.setColor(rBgCol);
                c.drawRoundRect(rRect, 8f, 8f, paint);

                RectF barRect = new RectF(rRect.left + 6f, rRect.top + 5f, rRect.left + 9.5f, rRect.bottom - 5f);
                paint.setColor(style.replyAccent);
                c.drawRoundRect(barRect, 2f, 2f, paint);

                float rx = barRect.right + 8f;
                float ry = rRect.top + 5f;
                if (!TextUtils.isEmpty(pe.replyAuthor)) {
                    if (needsBodyShadow && darkBodyShadow) {
                        replyAuthorPaint.setColor(0x96000000);
                        c.drawText(pe.replyAuthor, rx, ry + 15f + 1.1f, replyAuthorPaint);
                    }
                    replyAuthorPaint.setColor(style.replyAccent);
                    c.drawText(pe.replyAuthor, rx, ry + 15f, replyAuthorPaint);
                    ry += 20f;
                }
                if (pe.replyBodyLayout != null) {
                    c.save();
                    c.translate(rx, ry);
                    if (needsBodyShadow && darkBodyShadow) {
                        replyTextPaint.setColor(0x96000000);
                        c.save();
                        c.translate(0f, 1.1f);
                        pe.replyBodyLayout.draw(c);
                        c.restore();
                    }
                    replyTextPaint.setColor(XenongramTheme.withAlpha(style.textColor, 220));
                    pe.replyBodyLayout.draw(c);
                    c.restore();
                }
                y += pe.replyHeight;
            }

            if (pe.bodyLayout != null) {
                if (pe.replyHeight > 0f) {
                    y += 8f;
                } else if (!pe.authorText.isEmpty()) {
                    y += 5f;
                }
                c.save();
                c.translate(textX, y);
                if (needsBodyShadow) {
                    bodyPaint.setColor(darkBodyShadow ? 0xB4000000 : 0xA4FFFFFF);
                    c.save();
                    c.translate(0f, 1.2f);
                    pe.bodyLayout.draw(c);
                    c.restore();
                }
                bodyPaint.setColor(hasBgImage ? (bgIsBright ? 0xFF12161F : 0xFFF8FAFF) : style.textColor);
                pe.bodyLayout.draw(c);
                c.restore();
            }
        }

        return out;
    }

    private static void drawAvatar(Canvas c, PreparedEntry pe, QuoteStyle style, Paint paint, Path clipPath) {
        RectF r = pe.avatarRect;
        int save = c.save();
        try {
            clipPath.rewind();
            clipPath.addOval(r, Path.Direction.CW);
            c.clipPath(clipPath);

            Bitmap av = (pe.src.avatarMode == AVATAR_ORIGINAL_OR_CUSTOM) ? pe.src.avatar : null;
            if (av != null && !av.isRecycled()) {
                int bw = av.getWidth();
                int bh = av.getHeight();
                int side = Math.min(bw, bh);
                int sx = (bw - side) / 2;
                int sy = (bh - side) / 2;
                paint.setShader(null);
                paint.setStyle(Paint.Style.FILL);
                c.drawBitmap(av, new Rect(sx, sy, sx + side, sy + side), r, paint);
            } else {
                int base = pe.src.fallbackColor != 0 ? pe.src.fallbackColor : XenongramTheme.accentColor();
                int cTop = XenongramTheme.mixColors(base, Color.WHITE, 0.28f) | 0xFF000000;
                int cBot = XenongramTheme.mixColors(base, Color.BLACK, 0.28f) | 0xFF000000;
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                c.drawRect(r, paint);
                paint.setShader(null);

                TextPaint ip = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                ip.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
                ip.setTextSize(22f);
                ip.setTextAlign(Paint.Align.CENTER);
                Paint.FontMetrics fm = ip.getFontMetrics();
                float baseline = r.centerY() - (fm.ascent + fm.descent) * 0.5f;
                ip.setColor(0x4A000000);
                c.drawText(pe.initials, r.centerX(), baseline + 1.1f, ip);
                ip.setColor(Color.WHITE);
                c.drawText(pe.initials, r.centerX(), baseline, ip);
            }
        } finally {
            c.restoreToCount(save);
        }

        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(XenongramTheme.withAlpha(style.borderColor, 120));
        c.drawOval(r, paint);
    }

    private static void drawStyledBubbleBox(
            Canvas c,
            RectF rect,
            Path bubblePath,
            QuoteStyle style,
            Bitmap rawBg,
            double bgLum,
            float phase,
            Paint paint) {
        final boolean isGay = "gay".equals(style.id);

        // Outer border glow halo (Xenon static crimson OR animated Fire / Neon / Gold pulsing halo!)
        if (rawBg == null) {
            if ("xenon".equals(style.id)) {
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4.5f);
                paint.setColor(0x37C81E3A);
                c.drawPath(bubblePath, paint);
            } else if (style.animatedTheme && !isGay) {
                float pulse = (float) (0.5 + 0.5 * Math.sin(TWO_PI * phase));
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4.5f);
                paint.setColor(XenongramTheme.withAlpha(style.borderColor, Math.round(45 + 58 * pulse)));
                c.drawPath(bubblePath, paint);
            }
        }

        int save = c.save();
        try {
            c.clipPath(bubblePath);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);

            if (rawBg != null && !rawBg.isRecycled()) {
                // Center-crop image into bubble rect
                float scale = Math.max(rect.width() / rawBg.getWidth(), rect.height() / rawBg.getHeight());
                float dw = rawBg.getWidth() * scale;
                float dh = rawBg.getHeight() * scale;
                float dx = rect.centerX() - dw * 0.5f;
                float dy = rect.centerY() - dh * 0.5f;
                c.drawBitmap(rawBg, null, new RectF(dx, dy, dx + dw, dy + dh), paint);

                boolean bright = bgLum >= 145.0;
                if (bright) {
                    paint.setColor(Color.argb(bgLum > 195.0 ? 115 : 140, 248, 250, 253));
                } else {
                    paint.setColor(Color.argb(bgLum < 70.0 ? 75 : 108, 8, 8, 14));
                }
                c.drawRect(rect, paint);
            } else if (isGay) {
                // Exact Desktop 6-stripe oscillating Pride gradient + dark readability scrim
                float shift = (float) (Math.sin(TWO_PI * phase) * 0.14);
                paint.setShader(new LinearGradient(
                        rect.left,
                        rect.top - rect.height() * 0.14f + rect.height() * shift,
                        rect.right,
                        rect.bottom + rect.height() * 0.14f - rect.height() * shift,
                        PRIDE_COLORS,
                        null,
                        Shader.TileMode.CLAMP));
                c.drawRect(rect, paint);
                paint.setShader(null);
                paint.setColor(Color.argb(92, 10, 8, 16));
                c.drawRect(rect, paint);
            } else if (style.bgColor == style.bgColorEnd) {
                paint.setColor(style.bgColor);
                c.drawRect(rect, paint);
            } else {
                paint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        style.bgColor, style.bgColorEnd, Shader.TileMode.CLAMP));
                c.drawRect(rect, paint);
                paint.setShader(null);
            }

            // Internal ambient radial glow (Xenon edge crimson OR animated Fire / Neon / Gold orbiting sweep!)
            if (rawBg == null) {
                if ("xenon".equals(style.id)) {
                    paint.setShader(new RadialGradient(
                            rect.left + rect.width() * 0.18f, rect.top,
                            Math.max(40f, rect.width() * 0.75f),
                            0x28C81E3A, 0x00C81E3A, Shader.TileMode.CLAMP));
                    c.drawRect(rect, paint);
                    paint.setShader(null);
                } else if (style.animatedTheme && !isGay) {
                    double angle = TWO_PI * phase;
                    float pulse = (float) (0.5 + 0.5 * Math.sin(angle));
                    float cx = rect.centerX() + rect.width() * 0.32f * (float) Math.cos(angle);
                    float cy = rect.centerY() + rect.height() * 0.25f * (float) Math.sin(angle);
                    float rad = Math.max(40f, Math.max(rect.width(), rect.height()) * 0.65f);
                    int ga = Math.round(22 + 24 * pulse);
                    paint.setShader(new RadialGradient(
                            cx, cy, rad,
                            XenongramTheme.withAlpha(style.borderColor, ga),
                            XenongramTheme.withAlpha(style.borderColor, 0),
                            Shader.TileMode.CLAMP));
                    c.drawRect(rect, paint);
                    paint.setShader(null);
                }

                // Subtle top crystal caustic wash on dark styles
                if (!"light".equals(style.id)) {
                    float sh = Math.min(40f, rect.height() * 0.34f);
                    paint.setShader(new LinearGradient(
                            rect.left, rect.top, rect.left, rect.top + sh,
                            0x20FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                    c.drawRect(rect.left, rect.top, rect.right, rect.top + sh, paint);
                    paint.setShader(null);
                }
            }
        } finally {
            c.restoreToCount(save);
        }

        // Crisp inner border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        if (isGay) {
            paint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    new int[] { 0xD2FFFFFF, 0xD7FFEBA0, 0xD2FFFFFF },
                    new float[] { 0f, 0.5f, 1f },
                    Shader.TileMode.CLAMP));
        } else if (style.animatedTheme) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(TWO_PI * phase));
            paint.setShader(null);
            paint.setColor(XenongramTheme.mixColors(style.borderColor, Color.WHITE, 0.22f * pulse));
        } else {
            paint.setShader(null);
            paint.setColor(style.borderColor);
        }
        c.drawPath(bubblePath, paint);
        paint.setShader(null);
    }

    private static void drawPrideBadge(Canvas c, RectF rect) {
        int save = c.save();
        try {
            Path clip = new Path();
            clip.addRoundRect(rect, 3.2f, 3.2f, Path.Direction.CW);
            c.clipPath(clip);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            float stripeH = rect.height() / PRIDE_COLORS.length;
            for (int i = 0; i < PRIDE_COLORS.length; i++) {
                float y = rect.top + i * stripeH;
                p.setColor(PRIDE_COLORS[i]);
                c.drawRect(rect.left, y, rect.right, y + stripeH + 0.5f, p);
            }
        } finally {
            c.restoreToCount(save);
        }
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(1.0f);
        rim.setColor(0xAAFFFFFF);
        c.drawRoundRect(rect, 3.2f, 3.2f, rim);
    }

    private static void drawStyledAuthorName(
            Canvas c,
            String text,
            TextPaint basePaint,
            float x,
            float topY,
            float textW,
            QuoteStyle style,
            NickEffect effect,
            boolean hasBgImage,
            boolean bgIsBright,
            float phase,
            boolean showPrideBadge,
            float badgeW,
            float badgeH,
            float badgeGap) {
        TextPaint p = new TextPaint(basePaint);
        float baseline = topY + 20f;
        boolean isGay = "gay".equals(style.id);
        boolean needsShadow = hasBgImage || isGay;
        boolean darkBubble = !bgIsBright || isGay;

        int mode = effect != null ? effect.mode : NICK_MODE_THEME;
        switch (mode) {
            case NICK_MODE_SOLID: {
                int col = effect.solidColor != 0 ? (effect.solidColor | 0xFF000000) : style.nameColor;
                if (needsShadow) {
                    p.setColor(darkBubble ? 0xB4000000 : 0xA0FFFFFF);
                    c.drawText(text, x, baseline + 1.2f, p);
                }
                p.setColor(col);
                c.drawText(text, x, baseline, p);
                break;
            }
            case NICK_MODE_RGB_GLOW: {
                float intensity = Math.max(0.2f, Math.min(2.0f, effect.glowIntensity));
                int glow;
                float effInt = intensity;
                if (effect.rgbCycle) {
                    glow = Color.HSVToColor(new float[] { wrapUnit(phase) * 360f, 0.92f, 1.0f });
                } else {
                    glow = effect.glowColor != 0 ? (effect.glowColor | 0xFF000000) : 0xFFFF244C;
                    float pulse = (float) (0.55 + 0.45 * Math.sin(TWO_PI * phase));
                    effInt = Math.max(0.18f, Math.min(2.0f, intensity * pulse));
                }
                int core = darkBubble
                        ? XenongramTheme.mixColors(glow, Color.WHITE, 0.55f)
                        : XenongramTheme.mixColors(glow, 0xFF14161C, 0.15f);
                drawGlowShimmerText(c, text, p, x, baseline, textW, glow, core, effInt, false, core, phase);
                break;
            }
            case NICK_MODE_MULTICOLOR: {
                int[] cols = (effect.multiColors != null && effect.multiColors.length > 0)
                        ? effect.multiColors
                        : BRIGHT_RAINBOW;
                if (effect.multiPattern == PATTERN_WAVE) {
                    drawWaveText(c, text, p, x, baseline, cols, phase, needsShadow && darkBubble);
                } else if (effect.multiPattern == PATTERN_GRADIENT) {
                    drawSlidingGradientText(c, text, p, x, baseline, textW, cols, phase, needsShadow && darkBubble);
                } else {
                    int col = samplePaletteLoop(cols, phase);
                    if (needsShadow && darkBubble) {
                        p.setColor(0xAF000000);
                        c.drawText(text, x, baseline + 1.2f, p);
                    }
                    p.setColor(col);
                    c.drawText(text, x, baseline, p);
                }
                break;
            }
            case NICK_MODE_THEME:
            default: {
                if (isGay) {
                    drawWaveText(c, text, p, x, baseline, BRIGHT_RAINBOW, phase, true);
                } else if ("fire".equals(style.id)) {
                    float pulse = (float) (0.85 + 0.30 * Math.sin(TWO_PI * phase));
                    drawGlowShimmerText(c, text, p, x, baseline, textW, 0xFFFF5412, 0xFFFF8C3B, pulse, true, 0xFFFFE699, phase);
                } else if ("neon".equals(style.id)) {
                    float pulse = (float) (0.85 + 0.30 * Math.sin(TWO_PI * phase));
                    drawGlowShimmerText(c, text, p, x, baseline, textW, 0xFF00EBFF, 0xFF74F4FF, pulse, true, 0xFFECFFFF, phase);
                } else if ("gold".equals(style.id)) {
                    float pulse = (float) (0.80 + 0.28 * Math.sin(TWO_PI * phase));
                    drawGlowShimmerText(c, text, p, x, baseline, textW, 0xFFD99B1E, 0xFFF5CA4E, pulse, true, 0xFFFFFADF, phase);
                } else if ("xenon".equals(style.id)) {
                    drawGlowShimmerText(c, text, p, x, baseline, textW, 0xFFC81E3A, 0xFFFF3B5C, 0.85f, false, 0xFFFF3B5C, 0f);
                } else {
                    if (needsShadow) {
                        p.setColor(darkBubble ? 0xAF000000 : 0xA0FFFFFF);
                        c.drawText(text, x, baseline + 1.2f, p);
                    }
                    p.setColor(hasBgImage ? (bgIsBright ? 0xFF1E6FEB : XenongramTheme.brightAccent()) : style.nameColor);
                    c.drawText(text, x, baseline, p);
                }
                break;
            }
        }

        if (showPrideBadge) {
            float by = topY + (25f - badgeH) * 0.5f;
            drawPrideBadge(c, new RectF(x + textW + badgeGap, by, x + textW + badgeGap + badgeW, by + badgeH));
        }
    }

    private static void drawGlowShimmerText(
            Canvas c,
            String text,
            TextPaint p,
            float x,
            float baseline,
            float textW,
            int glowColor,
            int coreColor,
            float intensity,
            boolean shimmer,
            int shimmerHighlight,
            float phase) {
        p.setShader(null);
        // Multi-pass soft outer & inner neon halo (works reliably on both software & hardware Canvas)
        int outerA = Math.min(185, Math.round(92 * intensity));
        p.setColor(XenongramTheme.withAlpha(glowColor, outerA));
        p.setShadowLayer(Math.max(4f, 9f * intensity), 0f, 0f, XenongramTheme.withAlpha(glowColor, Math.min(235, Math.round(165 * intensity))));
        c.drawText(text, x, baseline, p);
        if (intensity > 1.05f) {
            c.drawText(text, x, baseline, p);
        }
        p.setShadowLayer(0f, 0f, 0f, 0);

        if (shimmer) {
            float band = Math.max(textW, 90f);
            float shift = wrapUnit(phase) * (band * 1.8f) - band * 0.4f;
            p.setShader(new LinearGradient(
                    x + shift - band * 0.35f, baseline,
                    x + shift + band * 0.35f, baseline,
                    new int[] { coreColor, shimmerHighlight, coreColor },
                    new float[] { 0f, 0.5f, 1f },
                    Shader.TileMode.CLAMP));
        } else {
            p.setColor(coreColor);
        }
        c.drawText(text, x, baseline, p);
        p.setShader(null);
    }

    private static void drawSlidingGradientText(
            Canvas c,
            String text,
            TextPaint p,
            float x,
            float baseline,
            float textW,
            int[] colors,
            float phase,
            boolean darkShadow) {
        if (darkShadow) {
            p.setShader(null);
            p.setColor(0xAF000000);
            c.drawText(text, x, baseline + 1.2f, p);
        }
        float period = Math.max(textW, 80f);
        float x0 = x - period + wrapUnit(phase) * period;
        float x1 = x0 + 2f * period;
        int n = colors.length;
        int[] doubled = new int[n * 2 + 1];
        for (int i = 0; i < n; i++) {
            doubled[i] = colors[i];
            doubled[n + i] = colors[i];
        }
        doubled[n * 2] = colors[0];
        p.setShader(new LinearGradient(x0, baseline, x1, baseline, doubled, null, Shader.TileMode.CLAMP));
        c.drawText(text, x, baseline, p);
        p.setShader(null);
    }

    private static void drawWaveText(
            Canvas c,
            String text,
            TextPaint p,
            float x,
            float baseline,
            int[] colors,
            float phase,
            boolean darkShadow) {
        BreakIterator bi = BreakIterator.getCharacterInstance();
        bi.setText(text);
        List<int[]> spans = new ArrayList<>();
        int start = bi.first();
        for (int end = bi.next(); end != BreakIterator.DONE; start = end, end = bi.next()) {
            spans.add(new int[] { start, end });
        }
        if (spans.isEmpty()) {
            drawSlidingGradientText(c, text, p, x, baseline, p.measureText(text), colors, phase, darkShadow);
            return;
        }
        float denom = Math.max(4f, spans.size());
        p.setShader(null);
        for (int i = 0; i < spans.size(); i++) {
            int s0 = spans.get(i)[0];
            int s1 = spans.get(i)[1];
            String grapheme = text.substring(s0, s1);
            float xOff = s0 == 0 ? 0f : p.measureText(text, 0, s0);
            int col = samplePaletteLoop(colors, (i / denom) - phase);
            if (darkShadow) {
                p.setColor(0xB8000000);
                c.drawText(grapheme, x + xOff, baseline + 1.2f, p);
            }
            p.setColor(col);
            c.drawText(grapheme, x + xOff, baseline, p);
        }
    }

    public static File saveWebpSticker(Bitmap bmp, String filePrefix) {
        try {
            File dir = new File(XenongramConfig.getDataDir(), "quotes");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, filePrefix + "_" + System.currentTimeMillis() + ".webp");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.WEBP, 96, fos);
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    public static File savePngImage(Bitmap bmp, String filePrefix) {
        try {
            File dir = new File(XenongramConfig.getDataDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, filePrefix + "_" + System.currentTimeMillis() + ".png");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}
