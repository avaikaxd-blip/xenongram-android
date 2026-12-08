package org.xenongram;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Xenongram Appearance Settings — pure Color & Liquid Glass customization.
 * Matches Desktop Xenongram appearance controls: live preview, 8 curated crystal
 * accents, full 2D HSV color picker + hue bar, glass transparency & glow sliders,
 * and 3 material presets (Кристалл / Баланс / Матовый). Zero clutter, zero emojis.
 */
public class XenongramStudioActivity extends BaseFragment {

    private static final String[] GLASS_PRESET_NAMES = new String[] { "Кристалл", "Баланс", "Матовый" };
    private static final String[] GLASS_PRESET_SUBS = new String[] { "74% · 125%", "60% · 105%", "34% · 75%" };
    private static final int[] GLASS_PRESET_TRANS = new int[] { 74, 60, 34 };
    private static final int[] GLASS_PRESET_GLOW = new int[] { 125, 105, 75 };

    private final float[] currentHsv = new float[3];

    @Override
    public View createView(Context context) {
        XenongramConfig.ensureLoaded();
        Color.colorToHSV(XenongramTheme.accentColor(), currentHsv);

        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Оформление");
        actionBar.setBackgroundColor(XenongramTheme.mixColors(0xFF070A11, XenongramTheme.deepAccent(), 0.14f) | 0xFF000000);
        actionBar.setTitleColor(0xFFF5F7FC);
        actionBar.setItemsColor(0xFFF5F7FC, false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(XenongramTheme.createObsidianPageBackground());

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(12), pad, AndroidUtilities.dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Live Interactive Liquid Glass Preview Card
        LiveGlassPreviewView previewView = new LiveGlassPreviewView(context);
        XenongramUi.applyRoundOutline(previewView, 20f);
        LinearLayout.LayoutParams pvp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(208));
        pvp.setMargins(0, 0, 0, AndroidUtilities.dp(14));
        root.addView(previewView, pvp);

        // 2. Accent Color Card (Curated Orbs + 2D HSV Square + Hue Bar)
        LinearLayout colorCard = XenongramUi.createGlassCard(context, 15);
        LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cclp.setMargins(0, 0, 0, AndroidUtilities.dp(12));
        root.addView(colorCard, cclp);

        LinearLayout colorHeader = new LinearLayout(context);
        colorHeader.setOrientation(LinearLayout.HORIZONTAL);
        colorHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView colorTitle = new TextView(context);
        colorTitle.setText("Цвет акцента");
        colorTitle.setTextColor(0xF0F4F6FB);
        colorTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        colorTitle.setTypeface(AndroidUtilities.bold());
        colorHeader.addView(colorTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView hexBadge = new TextView(context);
        hexBadge.setText(XenongramTheme.formatHex(XenongramTheme.accentColor()));
        hexBadge.setTextColor(0xB8DDE5F7);
        hexBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        hexBadge.setTypeface(Typeface.MONOSPACE);
        colorHeader.addView(hexBadge);
        colorCard.addView(colorHeader);

        // 8 Curated Crystal Orbs
        LinearLayout orbRow = new LinearLayout(context);
        orbRow.setOrientation(LinearLayout.HORIZONTAL);
        orbRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams orp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(38));
        orp.setMargins(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12));
        colorCard.addView(orbRow, orp);

        final XenongramUi.GlassColorOrb[] orbs = new XenongramUi.GlassColorOrb[XenongramConfig.ACCENT_PRESETS.length];
        final SvPickerView[] svHolder = new SvPickerView[1];
        final HueBarView[] hueHolder = new HueBarView[1];
        final XenongramUi.GlassSlider[] transSliderHolder = new XenongramUi.GlassSlider[1];
        final XenongramUi.GlassSlider[] glowSliderHolder = new XenongramUi.GlassSlider[1];
        final XenongramUi.GlassSegmentedControl[] presetSegHolder = new XenongramUi.GlassSegmentedControl[1];
        final XenongramUi.GlassButton[] resetBtnHolder = new XenongramUi.GlassButton[1];

        Runnable refreshLocalUi = () -> {
            int acc = XenongramTheme.accentColor();
            hexBadge.setText(XenongramTheme.formatHex(acc));
            scroll.setBackground(XenongramTheme.createObsidianPageBackground());
            actionBar.setBackgroundColor(XenongramTheme.mixColors(0xFF070A11, XenongramTheme.deepAccent(), 0.14f) | 0xFF000000);
            colorCard.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
            previewView.invalidate();
            for (XenongramUi.GlassColorOrb orb : orbs) {
                if (orb != null) {
                    orb.setOrbSelected((orb.getOrbColor() & 0x00FFFFFF) == (acc & 0x00FFFFFF));
                }
            }
            if (svHolder[0] != null) svHolder[0].invalidate();
            if (hueHolder[0] != null) hueHolder[0].invalidate();
            if (transSliderHolder[0] != null) transSliderHolder[0].invalidate();
            if (glowSliderHolder[0] != null) glowSliderHolder[0].invalidate();
            if (presetSegHolder[0] != null) presetSegHolder[0].refreshTheme();
            if (resetBtnHolder[0] != null) resetBtnHolder[0].refreshTheme();
        };

        for (int i = 0; i < XenongramConfig.ACCENT_PRESETS.length; i++) {
            final int col = XenongramConfig.ACCENT_PRESETS[i];
            XenongramUi.GlassColorOrb orb = new XenongramUi.GlassColorOrb(
                    context, col, (col & 0x00FFFFFF) == (XenongramTheme.accentColor() & 0x00FFFFFF));
            orb.setOnClickListener(v -> {
                Color.colorToHSV(col, currentHsv);
                XenongramConfig.setAccentColor(col);
                refreshLocalUi.run();
                XenongramTheme.applyGlobalThemeLive();
            });
            orbs[i] = orb;
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, AndroidUtilities.dp(34), 1f);
            orbRow.addView(orb, olp);
        }

        // 2D Saturation/Value Picker
        SvPickerView svPicker = new SvPickerView(context, currentHsv, (color, finished) -> {
            XenongramConfig.setAccentColor(color);
            refreshLocalUi.run();
            if (finished) {
                XenongramTheme.applyGlobalThemeLive();
            }
        });
        svHolder[0] = svPicker;
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(112));
        svLp.setMargins(0, 0, 0, AndroidUtilities.dp(10));
        colorCard.addView(svPicker, svLp);

        // Hue Spectrum Bar
        HueBarView hueBar = new HueBarView(context, currentHsv, (color, finished) -> {
            XenongramConfig.setAccentColor(color);
            refreshLocalUi.run();
            if (finished) {
                XenongramTheme.applyGlobalThemeLive();
            }
        });
        hueHolder[0] = hueBar;
        LinearLayout.LayoutParams hueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(22));
        colorCard.addView(hueBar, hueLp);

        // 3. Liquid Glass Material Card (Transparency + Glow + 3 Desktop Presets)
        LinearLayout glassCard = XenongramUi.createGlassCard(context, 15);
        LinearLayout.LayoutParams gclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gclp.setMargins(0, 0, 0, AndroidUtilities.dp(14));
        root.addView(glassCard, gclp);

        // Transparency row
        LinearLayout transRow = new LinearLayout(context);
        transRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView transTitle = new TextView(context);
        transTitle.setText("Прозрачность стекла");
        transTitle.setTextColor(0xDCF4F6FB);
        transTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        transRow.addView(transTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView transVal = new TextView(context);
        transVal.setText(XenongramConfig.getGlassOpacityPercent() + "%");
        transVal.setTextColor(0xF0FFFFFF);
        transVal.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        transVal.setTypeface(Typeface.MONOSPACE);
        transRow.addView(transVal);
        glassCard.addView(transRow);

        // Glow row labels (initialized before sliders so presets update both)
        LinearLayout glowRow = new LinearLayout(context);
        glowRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams grlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        grlp.setMargins(0, AndroidUtilities.dp(10), 0, 0);
        TextView glowTitle = new TextView(context);
        glowTitle.setText("Свечение и блики");
        glowTitle.setTextColor(0xDCF4F6FB);
        glowTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        glowRow.addView(glowTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView glowVal = new TextView(context);
        glowVal.setText(XenongramConfig.getGlassGlowPercent() + "%");
        glowVal.setTextColor(0xF0FFFFFF);
        glowVal.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        glowVal.setTypeface(Typeface.MONOSPACE);
        glowRow.addView(glowVal);

        Runnable syncPresetSelection = () -> {
            if (presetSegHolder[0] == null) return;
            int t = XenongramConfig.getGlassOpacityPercent();
            int g = XenongramConfig.getGlassGlowPercent();
            int match = -1;
            for (int i = 0; i < GLASS_PRESET_TRANS.length; i++) {
                if (Math.abs(t - GLASS_PRESET_TRANS[i]) <= 3 && Math.abs(g - GLASS_PRESET_GLOW[i]) <= 5) {
                    match = i;
                    break;
                }
            }
            presetSegHolder[0].setSelectedIndex(match);
        };

        XenongramUi.GlassSlider transSlider = new XenongramUi.GlassSlider(
                context, 15, 85, XenongramConfig.getGlassOpacityPercent(), (val, finished) -> {
            XenongramConfig.setGlassOpacityPercent(val);
            transVal.setText(val + "%");
            glassCard.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
            refreshLocalUi.run();
            syncPresetSelection.run();
            if (finished) {
                XenongramTheme.applyGlobalThemeLive();
            }
        });
        transSliderHolder[0] = transSlider;
        glassCard.addView(transSlider);
        glassCard.addView(glowRow, grlp);

        XenongramUi.GlassSlider glowSlider = new XenongramUi.GlassSlider(
                context, 35, 160, XenongramConfig.getGlassGlowPercent(), (val, finished) -> {
            XenongramConfig.setGlassGlowPercent(val);
            glowVal.setText(val + "%");
            glassCard.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
            refreshLocalUi.run();
            syncPresetSelection.run();
            if (finished) {
                XenongramTheme.applyGlobalThemeLive();
            }
        });
        glowSliderHolder[0] = glowSlider;
        glassCard.addView(glowSlider);

        int initPreset = -1;
        for (int i = 0; i < GLASS_PRESET_TRANS.length; i++) {
            if (Math.abs(XenongramConfig.getGlassOpacityPercent() - GLASS_PRESET_TRANS[i]) <= 3
                    && Math.abs(XenongramConfig.getGlassGlowPercent() - GLASS_PRESET_GLOW[i]) <= 5) {
                initPreset = i;
                break;
            }
        }
        XenongramUi.GlassSegmentedControl presetSeg = new XenongramUi.GlassSegmentedControl(
                context, GLASS_PRESET_NAMES, GLASS_PRESET_SUBS, initPreset, idx -> {
            int t = GLASS_PRESET_TRANS[idx];
            int g = GLASS_PRESET_GLOW[idx];
            XenongramConfig.setGlassOpacityPercent(t);
            XenongramConfig.setGlassGlowPercent(g);
            transSlider.setValue(t);
            glowSlider.setValue(g);
            transVal.setText(t + "%");
            glowVal.setText(g + "%");
            glassCard.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
            refreshLocalUi.run();
            XenongramTheme.applyGlobalThemeLive();
        });
        presetSegHolder[0] = presetSeg;
        LinearLayout.LayoutParams pslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pslp.setMargins(0, AndroidUtilities.dp(10), 0, 0);
        glassCard.addView(presetSeg, pslp);

        // 4. Clean Reset Button
        XenongramUi.GlassButton resetBtn = new XenongramUi.GlassButton(
                context, "Сбросить к стандарту", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_reset);
        resetBtnHolder[0] = resetBtn;
        resetBtn.setOnClickListener(v -> {
            XenongramConfig.resetDesignDefaults();
            Color.colorToHSV(XenongramTheme.accentColor(), currentHsv);
            transSlider.setValue(XenongramConfig.getGlassOpacityPercent());
            glowSlider.setValue(XenongramConfig.getGlassGlowPercent());
            transVal.setText(XenongramConfig.getGlassOpacityPercent() + "%");
            glowVal.setText(XenongramConfig.getGlassGlowPercent() + "%");
            glassCard.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
            refreshLocalUi.run();
            syncPresetSelection.run();
            XenongramTheme.applyGlobalThemeLive();
        });
        root.addView(resetBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        fragmentView = scroll;
        return fragmentView;
    }

    private interface OnColorPickListener {
        void onPicked(int color, boolean finished);
    }

    /**
     * Real-time 60fps miniature Liquid Glass Preview Card (mini chat + glass header + bubbles + 3 profile pills).
     */
    private static final class LiveGlassPreviewView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final Path elemPath = new Path();
        private final RectF rect = new RectF();
        private final RectF subRect = new RectF();

        LiveGlassPreviewView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w < 40 || h < 40) return;

            int acc = XenongramTheme.accentColor();
            int bright = XenongramTheme.brightAccent();
            int deep = XenongramTheme.deepAccent();
            float rOuter = AndroidUtilities.dp(20);

            rect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            clipPath.rewind();
            clipPath.addRoundRect(rect, rOuter, rOuter, Path.Direction.CW);

            int save = canvas.save();
            try {
                canvas.clipPath(clipPath);

                // Obsidian dynamic wallpaper mesh
                paint.setShader(new LinearGradient(0, 0, w, h,
                        XenongramTheme.mixColors(0xFF070B14, deep, 0.28f),
                        0xFF05070D, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);

                paint.setShader(new RadialGradient(w * 0.22f, h * 0.24f, w * 0.55f,
                        XenongramTheme.withAlpha(acc, XenongramTheme.scaleGlowAlpha(74)),
                        0x00000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);

                paint.setShader(new RadialGradient(w * 0.82f, h * 0.78f, w * 0.52f,
                        XenongramTheme.withAlpha(bright, XenongramTheme.scaleGlowAlpha(54)),
                        0x00000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);

                float pad = AndroidUtilities.dp(12);

                // Floating glass header pill
                float hdrH = AndroidUtilities.dp(32);
                subRect.set(pad, pad, w - pad, pad + hdrH);
                drawMiniGlass(canvas, subRect, AndroidUtilities.dp(11), false);
                textPaint.setTypeface(AndroidUtilities.bold());
                textPaint.setTextSize(AndroidUtilities.dp(12));
                textPaint.setColor(0xF2FFFFFF);
                canvas.drawText("Xenongram", subRect.left + AndroidUtilities.dp(12), subRect.centerY() + AndroidUtilities.dp(4), textPaint);
                textPaint.setTypeface(Typeface.DEFAULT);
                textPaint.setTextSize(AndroidUtilities.dp(10.5f));
                textPaint.setColor(0x90D6DEEE);
                String status = "в сети";
                canvas.drawText(status, subRect.right - AndroidUtilities.dp(12) - textPaint.measureText(status),
                        subRect.centerY() + AndroidUtilities.dp(3.5f), textPaint);

                // Incoming crystal bubble
                float b1Top = subRect.bottom + AndroidUtilities.dp(10);
                float b1H = AndroidUtilities.dp(36);
                subRect.set(pad, b1Top, pad + (w - pad * 2) * 0.72f, b1Top + b1H);
                drawMiniGlass(canvas, subRect, AndroidUtilities.dp(14), false);
                textPaint.setColor(0xECFFFFFF);
                textPaint.setTextSize(AndroidUtilities.dp(11.5f));
                canvas.drawText("Обсидиановое стекло и блики", subRect.left + AndroidUtilities.dp(12),
                        subRect.centerY() + AndroidUtilities.dp(4), textPaint);

                // Outgoing jewel-crystal accent bubble
                float b2Top = subRect.bottom + AndroidUtilities.dp(8);
                float b2H = AndroidUtilities.dp(36);
                float b2W = (w - pad * 2) * 0.68f;
                subRect.set(w - pad - b2W, b2Top, w - pad, b2Top + b2H);
                drawMiniGlass(canvas, subRect, AndroidUtilities.dp(14), true);
                textPaint.setColor(XenongramTheme.contrastOnAccent());
                canvas.drawText("Выглядит как на десктопе", subRect.left + AndroidUtilities.dp(12),
                        subRect.centerY() + AndroidUtilities.dp(4), textPaint);

                // 3 Mini Profile Action Glass Pills at bottom
                float pillTop = subRect.bottom + AndroidUtilities.dp(10);
                float pillH = Math.max(AndroidUtilities.dp(30), h - pad - pillTop);
                float gap = AndroidUtilities.dp(8);
                float pillW = (w - pad * 2 - gap * 2) / 3f;
                String[] labels = new String[] { "Звук", "Поиск", "Ещё" };
                textPaint.setTypeface(AndroidUtilities.bold());
                textPaint.setTextSize(AndroidUtilities.dp(11));
                textPaint.setColor(0xF0FFFFFF);
                for (int i = 0; i < 3; i++) {
                    float px = pad + i * (pillW + gap);
                    subRect.set(px, pillTop, px + pillW, pillTop + pillH);
                    XenongramTheme.drawProfileGlassPill(canvas, subRect, AndroidUtilities.dp(11), 1f);
                    float tw = textPaint.measureText(labels[i]);
                    canvas.drawText(labels[i], subRect.centerX() - tw * 0.5f, subRect.centerY() + AndroidUtilities.dp(4), textPaint);
                }
            } finally {
                canvas.restoreToCount(save);
            }

            XenongramTheme.drawSpecularBorder(canvas, clipPath, rect, 0.25f, 1f, true);
        }

        private void drawMiniGlass(Canvas canvas, RectF r, float radius, boolean accentFill) {
            elemPath.rewind();
            elemPath.addRoundRect(r, radius, radius, Path.Direction.CW);
            int acc = XenongramTheme.accentColor();
            int deep = XenongramTheme.deepAccent();
            int save = canvas.save();
            try {
                canvas.clipPath(elemPath);
                if (accentFill) {
                    int topC = XenongramTheme.withAlpha(XenongramTheme.mixColors(acc, XenongramTheme.brightAccent(), 0.16f),
                            XenongramTheme.scaleGlassAlpha(212, 138, 240));
                    int botC = XenongramTheme.withAlpha(XenongramTheme.mixColors(acc, deep, 0.45f),
                            XenongramTheme.scaleGlassAlpha(226, 152, 246));
                    paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, topC, botC, Shader.TileMode.CLAMP));
                } else {
                    int topC = Color.argb(XenongramTheme.scaleGlassAlpha(176, 86, 214), 26, 30, 44);
                    int botC = Color.argb(XenongramTheme.scaleGlassAlpha(206, 108, 232), 13, 16, 25);
                    paint.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom, topC, botC, Shader.TileMode.CLAMP));
                }
                canvas.drawRect(r, paint);
                paint.setShader(new LinearGradient(r.left, r.top, r.left, r.top + r.height() * 0.45f,
                        Color.argb(accentFill ? 44 : 26, 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
                canvas.drawRect(r, paint);
                paint.setShader(null);
            } finally {
                canvas.restoreToCount(save);
            }
            XenongramTheme.drawSpecularBorder(canvas, elemPath, r, accentFill ? 0.8f : 0.18f, 1f, true);
        }
    }

    /**
     * Smooth 2D Saturation/Value color picker canvas.
     */
    private static final class SvPickerView extends View {
        private final float[] hsv;
        private final OnColorPickListener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final RectF rect = new RectF();

        SvPickerView(Context context, float[] hsv, OnColorPickListener listener) {
            super(context);
            this.hsv = hsv;
            this.listener = listener;
            ringPaint.setStyle(Paint.Style.STROKE);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w < 8 || h < 8) return;

            rect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            float r = AndroidUtilities.dp(12);
            clip.rewind();
            clip.addRoundRect(rect, r, r, Path.Direction.CW);

            int save = canvas.save();
            try {
                canvas.clipPath(clip);
                int pureHue = Color.HSVToColor(new float[] { hsv[0], 1f, 1f });
                paint.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, pureHue, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(new LinearGradient(0, 0, 0, h, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);
            } finally {
                canvas.restoreToCount(save);
            }

            ringPaint.setStrokeWidth(AndroidUtilities.dpf2(1f));
            ringPaint.setColor(0x30FFFFFF);
            canvas.drawPath(clip, ringPaint);

            // Selection reticle
            float cx = Math.max(AndroidUtilities.dp(8), Math.min(w - AndroidUtilities.dp(8), hsv[1] * w));
            float cy = Math.max(AndroidUtilities.dp(8), Math.min(h - AndroidUtilities.dp(8), (1f - hsv[2]) * h));
            ringPaint.setStrokeWidth(AndroidUtilities.dpf2(2.4f));
            ringPaint.setColor(Color.WHITE);
            canvas.drawCircle(cx, cy, AndroidUtilities.dpf2(8f), ringPaint);
            ringPaint.setStrokeWidth(AndroidUtilities.dpf2(1.2f));
            ringPaint.setColor(0x70000000);
            canvas.drawCircle(cx, cy, AndroidUtilities.dpf2(6.2f), ringPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float w = Math.max(1f, getWidth());
            float h = Math.max(1f, getHeight());
            hsv[1] = Math.max(0f, Math.min(1f, event.getX() / w));
            hsv[2] = Math.max(0.22f, Math.min(1f, 1f - (event.getY() / h)));
            invalidate();
            boolean finished = event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL;
            if (listener != null) {
                listener.onPicked(Color.HSVToColor(hsv), finished);
            }
            return true;
        }
    }

    /**
     * Full-spectrum Hue capsule bar.
     */
    private static final class HueBarView extends View {
        private static final int[] HUE_COLORS = new int[] {
                0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
        };
        private final float[] hsv;
        private final OnColorPickListener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF barRect = new RectF();

        HueBarView(Context context, float[] hsv, OnColorPickListener listener) {
            super(context);
            this.hsv = hsv;
            this.listener = listener;
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(AndroidUtilities.dpf2(2.2f));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float pad = AndroidUtilities.dp(10);
            float w = getWidth() - pad * 2f;
            if (w <= 4f) return;
            float cy = getHeight() * 0.5f;
            float bh = AndroidUtilities.dp(12);
            barRect.set(pad, cy - bh * 0.5f, pad + w, cy + bh * 0.5f);

            paint.setShader(new LinearGradient(pad, cy, pad + w, cy, HUE_COLORS, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(barRect, bh * 0.5f, bh * 0.5f, paint);
            paint.setShader(null);

            float tx = pad + (Math.max(0f, Math.min(360f, hsv[0])) / 360f) * w;
            float tr = AndroidUtilities.dpf2(9.2f);
            thumbPaint.setColor(Color.WHITE);
            canvas.drawCircle(tx, cy, tr, thumbPaint);
            rimPaint.setColor(Color.HSVToColor(new float[] { hsv[0], 1f, 1f }));
            canvas.drawCircle(tx, cy, tr - AndroidUtilities.dpf2(1.4f), rimPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float pad = AndroidUtilities.dp(10);
            float w = Math.max(1f, getWidth() - pad * 2f);
            float t = Math.max(0f, Math.min(1f, (event.getX() - pad) / w));
            hsv[0] = t * 359.5f;
            if (hsv[1] < 0.25f) hsv[1] = 0.72f;
            if (hsv[2] < 0.40f) hsv[2] = 0.88f;
            invalidate();
            boolean finished = event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL;
            if (listener != null) {
                listener.onPicked(Color.HSVToColor(hsv), finished);
            }
            return true;
        }
    }
}
