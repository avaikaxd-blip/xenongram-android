package org.xenongram;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Xenongram Quote Studio Renderer for Android.
 * Generates 512px-wide sticker-ready Liquid Glass quote cards with custom styles,
 * reply headers, circular avatars, and Nick Color Effects protected by Rust
 * xg_is_banned_nick_rgb().
 */
public final class XenongramQuoteRenderer {

    public static final String[] STYLE_NAMES = new String[] {
            "Xenon Crimson",
            "Obsidian Glass",
            "Cyber Neon",
            "Telegram Dark",
            "Snow Crystal"
    };

    public static final String[] NICK_EFFECT_NAMES = new String[] {
            "Стиль темы",
            "Однотонный акцент",
            "RGB Glow",
            "Мультицвет градиент"
    };

    private XenongramQuoteRenderer() {}

    public static int sanitizeNickColor(int color) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        if (XenongramNative.isBannedNickRgb(r, g, b)) {
            return XenongramConfig.getAccentColor();
        }
        return color;
    }

    public static Bitmap renderQuote(
            String authorName,
            String messageText,
            String replyAuthor,
            String replyText,
            Bitmap avatar,
            int styleIndex,
            int nickEffectIndex) {

        final String safeAuthor = TextUtils.isEmpty(authorName) ? "Xenongram" : authorName.trim();
        final String safeText = TextUtils.isEmpty(messageText) ? " " : messageText.trim();

        int bgStart;
        int bgEnd;
        int borderColor;
        int textColor;
        int nameColor;
        int replyBg;
        int replyBar;
        int accent = XenongramConfig.getAccentColor();

        switch (styleIndex) {
            case 1: // Obsidian Glass
                bgStart = 0xFF161826;
                bgEnd = 0xFF0A0B12;
                borderColor = 0x66FFFFFF;
                textColor = 0xFFF3F6FF;
                nameColor = 0xFF60D5FF;
                replyBg = 0x26FFFFFF;
                replyBar = 0xFF38BDF8;
                break;
            case 2: // Cyber Neon
                bgStart = 0xFF1B1035;
                bgEnd = 0xFF0B0A1E;
                borderColor = 0xBBCC66FF;
                textColor = 0xFFFAF5FF;
                nameColor = 0xFFE879F9;
                replyBg = 0x33A855F7;
                replyBar = 0xFFA855F7;
                break;
            case 3: // Telegram Dark
                bgStart = 0xFF182533;
                bgEnd = 0xFF14202C;
                borderColor = 0x552E445A;
                textColor = 0xFFF5F5F5;
                nameColor = 0xFFFFB74D;
                replyBg = 0x332B5278;
                replyBar = 0xFFFFB74D;
                break;
            case 4: // Snow Crystal
                bgStart = 0xFFF8FAFC;
                bgEnd = 0xFFE2E8F0;
                borderColor = 0xAA94A3B8;
                textColor = 0xFF0F172A;
                nameColor = accent;
                replyBg = 0x180F172A;
                replyBar = accent;
                break;
            default: // 0: Xenon Crimson
                bgStart = XenongramTheme.mixColors(0xFF1B101A, accent, 0.24f);
                bgEnd = 0xFF0A090F;
                borderColor = XenongramTheme.withAlpha(XenongramTheme.brightAccent(), 175);
                textColor = 0xFFFAFBFF;
                nameColor = XenongramTheme.brightAccent();
                replyBg = XenongramTheme.withAlpha(accent, 42);
                replyBar = accent;
                break;
        }

        nameColor = sanitizeNickColor(nameColor);

        final int width = 512;
        final int outerPad = 14;
        final int avatarSize = 58;
        final int avatarGap = 12;
        final int cardLeft = outerPad + avatarSize + avatarGap;
        final int cardRight = width - outerPad;
        final int cardWidth = cardRight - cardLeft;
        final int innerPadX = 20;
        final int innerPadY = 16;
        final int contentWidth = cardWidth - innerPadX * 2;

        TextPaint namePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        namePaint.setTextSize(23f);
        namePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        namePaint.setColor(nickEffectIndex == 1 ? sanitizeNickColor(accent) : nameColor);

        TextPaint msgPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        msgPaint.setTextSize(22f);
        msgPaint.setColor(textColor);

        TextPaint replyAuthorPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        replyAuthorPaint.setTextSize(17f);
        replyAuthorPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        replyAuthorPaint.setColor(replyBar);

        TextPaint replyTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        replyTextPaint.setTextSize(16.5f);
        replyTextPaint.setColor(XenongramTheme.withAlpha(textColor, 200));

        StaticLayout msgLayout = StaticLayout.Builder
                .obtain(safeText, 0, safeText.length(), msgPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.0f)
                .build();

        boolean hasReply = !TextUtils.isEmpty(replyText);
        int replyH = 0;
        StaticLayout replyLayout = null;
        if (hasReply) {
            String rt = replyText.trim();
            replyLayout = StaticLayout.Builder
                    .obtain(rt, 0, rt.length(), replyTextPaint, Math.max(80, contentWidth - 22))
                    .setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build();
            replyH = 26 + replyLayout.getHeight() + 14;
        }

        int nameH = 30;
        int cardHeight = innerPadY + nameH + (hasReply ? (replyH + 10) : 4) + msgLayout.getHeight() + innerPadY;
        int totalHeight = Math.max(avatarSize + outerPad * 2, cardHeight + outerPad * 2);
        totalHeight = Math.min(totalHeight, 512);

        Bitmap out = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        // Draw circular avatar at bottom-left of quote
        float avLeft = outerPad;
        float avTop = totalHeight - outerPad - avatarSize;
        RectF avRect = new RectF(avLeft, avTop, avLeft + avatarSize, avTop + avatarSize);
        c.save();
        Path avClip = new Path();
        avClip.addOval(avRect, Path.Direction.CW);
        c.clipPath(avClip);
        if (avatar != null && !avatar.isRecycled()) {
            c.drawBitmap(avatar, null, avRect, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        } else {
            Paint fallbackAv = new Paint(Paint.ANTI_ALIAS_FLAG);
            fallbackAv.setShader(new LinearGradient(
                    avRect.left, avRect.top, avRect.right, avRect.bottom,
                    new int[] { XenongramTheme.brightAccent(), accent, XenongramTheme.deepAccent() },
                    null, Shader.TileMode.CLAMP));
            c.drawRect(avRect, fallbackAv);
            Paint initP = new Paint(Paint.ANTI_ALIAS_FLAG);
            initP.setColor(Color.WHITE);
            initP.setTextSize(26f);
            initP.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            initP.setTextAlign(Paint.Align.CENTER);
            String letter = safeAuthor.substring(0, 1).toUpperCase();
            c.drawText(letter, avRect.centerX(), avRect.centerY() + 9f, initP);
        }
        c.restore();

        // Avatar specular rim
        Paint avRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        avRim.setStyle(Paint.Style.STROKE);
        avRim.setStrokeWidth(2f);
        avRim.setColor(0x66FFFFFF);
        c.drawOval(avRect, avRim);

        // Draw Liquid Glass quote bubble
        RectF card = new RectF(cardLeft, outerPad, cardRight, totalHeight - outerPad);
        float radius = 24f;
        Paint cardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBg.setShader(new LinearGradient(
                card.left, card.top, card.right, card.bottom,
                bgStart, bgEnd, Shader.TileMode.CLAMP));
        c.drawRoundRect(card, radius, radius, cardBg);

        // Top glass caustic highlight
        c.save();
        Path cardPath = new Path();
        cardPath.addRoundRect(card, radius, radius, Path.Direction.CW);
        c.clipPath(cardPath);
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setShader(new LinearGradient(
                card.left, card.top, card.left, card.top + Math.min(48f, card.height() * 0.35f),
                0x2AFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(card.left, card.top, card.right, card.top + 48f, sheen);
        c.restore();

        // Specular Fresnel border
        Paint cardRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardRim.setStyle(Paint.Style.STROKE);
        cardRim.setStrokeWidth(1.8f);
        cardRim.setShader(new LinearGradient(
                card.left, card.top, card.right, card.bottom,
                0x99FFFFFF, borderColor, Shader.TileMode.CLAMP));
        c.drawRoundRect(card, radius, radius, cardRim);

        // Author name (with optional RGB Glow or Multicolor Gradient)
        float cursorY = card.top + innerPadY;
        float textX = card.left + innerPadX;
        if (nickEffectIndex == 2) { // RGB Glow
            namePaint.setColor(0xFFFF4D8D);
            namePaint.setShadowLayer(12f, 0f, 0f, accent);
        } else if (nickEffectIndex == 3) { // Multicolor
            float nameW = Math.max(80f, namePaint.measureText(safeAuthor));
            namePaint.setShader(new LinearGradient(
                    textX, cursorY, textX + nameW, cursorY,
                    new int[] { 0xFFFF244C, 0xFFFFFFFF, 0xFF38BDF8, 0xFFA855F7 },
                    null, Shader.TileMode.CLAMP));
        }
        c.drawText(safeAuthor, textX, cursorY + 22f, namePaint);
        namePaint.setShadowLayer(0f, 0f, 0f, 0);
        namePaint.setShader(null);
        cursorY += nameH;

        // Optional reply block
        if (hasReply && replyLayout != null) {
            cursorY += 4;
            RectF rRect = new RectF(textX, cursorY, card.right - innerPadX, cursorY + replyH);
            Paint rBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            rBg.setColor(replyBg);
            c.drawRoundRect(rRect, 10f, 10f, rBg);

            Paint rBar = new Paint(Paint.ANTI_ALIAS_FLAG);
            rBar.setColor(replyBar);
            c.drawRoundRect(new RectF(rRect.left, rRect.top, rRect.left + 4f, rRect.bottom), 2f, 2f, rBar);

            String ra = TextUtils.isEmpty(replyAuthor) ? "Reply" : replyAuthor.trim();
            c.drawText(ra, rRect.left + 12f, rRect.top + 20f, replyAuthorPaint);
            c.save();
            c.translate(rRect.left + 12f, rRect.top + 26f);
            replyLayout.draw(c);
            c.restore();
            cursorY += replyH + 8;
        } else {
            cursorY += 4;
        }

        // Message body
        c.save();
        c.translate(textX, cursorY);
        msgLayout.draw(c);
        c.restore();

        return out;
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
