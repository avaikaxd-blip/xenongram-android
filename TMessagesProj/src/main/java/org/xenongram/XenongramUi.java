package org.xenongram;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.Switch;

/**
 * Shared Xenongram Liquid Glass UI component kit for Android.
 * Zero emojis, zero raw Android widgets: tactile Hyper-Crystal buttons,
 * glass segmented controls, recessed glass inputs with guaranteed IME keyboard focus,
 * native animated Telegram Switch rows, custom crystal sliders, 3D glass color orbs,
 * hardware outline clipping (zero square corner bleed), and focusable Obsidian BottomSheets.
 */
public final class XenongramUi {

    private XenongramUi() {}

    /**
     * Clips any View and all its child ripples/bitmaps strictly to a rounded rectangle
     * so no square corner remnants can ever bleed outside the glass border.
     */
    public static void applyRoundOutline(View view, final float radiusDp) {
        if (view == null) return;
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                int w = v.getWidth();
                int h = v.getHeight();
                if (w > 0 && h > 0) {
                    outline.setRoundRect(0, 0, w, h, AndroidUtilities.dpf2(radiusDp));
                }
            }
        });
        view.setClipToOutline(true);
    }

    /**
     * Clips a BottomSheet root strictly to rounded top corners (flat bottom edge).
     */
    public static void applyTopRoundOutline(View view, final float radiusDp) {
        if (view == null) return;
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                int w = v.getWidth();
                int h = v.getHeight();
                if (w > 0 && h > 0) {
                    int r = AndroidUtilities.dp(radiusDp);
                    outline.setRoundRect(0, 0, w, h + r, r);
                }
            }
        });
        view.setClipToOutline(true);
    }

    /**
     * Multi-layer Desktop-parity Hyper-Crystal Glass Drawable used across all Xenongram UI elements.
     */
    public static final class GlassSurfaceDrawable extends Drawable {

        public static final int TYPE_CARD = 0;
        public static final int TYPE_ACCENT_CARD = 1;
        public static final int TYPE_PRIMARY_BUTTON = 2;
        public static final int TYPE_GLASS_BUTTON = 3;
        public static final int TYPE_DANGER_BUTTON = 4;
        public static final int TYPE_ICON_PILL = 5;
        public static final int TYPE_INPUT = 6;
        public static final int TYPE_INPUT_FOCUSED = 7;
        public static final int TYPE_SEGMENT_TRACK = 8;
        public static final int TYPE_SEGMENT_ACTIVE = 9;
        public static final int TYPE_SHEET = 10;

        private final int type;
        private final float radiusPx;
        private final int customBorderColor;
        private int drawAlpha = 255;

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final float[] sheetRadii = new float[8];

        public GlassSurfaceDrawable(int type, float radiusDp, int customBorderColor) {
            this.type = type;
            this.radiusPx = AndroidUtilities.dpf2(radiusDp);
            this.customBorderColor = customBorderColor;
            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.width() < 4 || b.height() < 4 || drawAlpha <= 0) {
                return;
            }
            float a = drawAlpha / 255f;
            rect.set(b.left + 0.5f, b.top + 0.5f, b.right - 0.5f, b.bottom - 0.5f);
            float r = Math.min(radiusPx, Math.min(rect.width(), rect.height()) * 0.5f);

            path.rewind();
            if (type == TYPE_SHEET) {
                sheetRadii[0] = sheetRadii[1] = sheetRadii[2] = sheetRadii[3] = r;
                sheetRadii[4] = sheetRadii[5] = sheetRadii[6] = sheetRadii[7] = 0f;
                path.addRoundRect(rect, sheetRadii, Path.Direction.CW);
            } else {
                path.addRoundRect(rect, r, r, Path.Direction.CW);
            }

            final int acc = XenongramTheme.accentColor();
            final int bright = XenongramTheme.brightAccent();
            final int deep = XenongramTheme.deepAccent();

            int save = canvas.save();
            try {
                canvas.clipPath(path);

                if (type == TYPE_PRIMARY_BUTTON) {
                    int cTop = XenongramTheme.withAlpha(XenongramTheme.mixColors(acc, bright, 0.24f), Math.round(238 * a));
                    int cBot = XenongramTheme.withAlpha(XenongramTheme.mixColors(acc, deep, 0.42f), Math.round(244 * a));
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);

                    fillPaint.setShader(new RadialGradient(
                            rect.centerX(), rect.top - rect.height() * 0.12f,
                            Math.max(rect.width() * 0.55f, rect.height() * 1.1f),
                            Color.argb(Math.round(92 * a), 255, 255, 255),
                            0x00FFFFFF,
                            Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);
                } else if (type == TYPE_DANGER_BUTTON) {
                    int cTop = Color.argb(Math.round(48 * a), 255, 76, 102);
                    int cBot = Color.argb(Math.round(26 * a), 220, 38, 72);
                    fillPaint.setShader(null);
                    fillPaint.setColor(Color.argb(Math.round(156 * a), 22, 13, 19));
                    canvas.drawRect(rect, fillPaint);
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);
                } else if (type == TYPE_GLASS_BUTTON || type == TYPE_ICON_PILL) {
                    int cTop = Color.argb(Math.round(XenongramTheme.scaleGlassAlpha(182, 124, 212) * a), 24, 29, 44);
                    int cBot = Color.argb(Math.round(XenongramTheme.scaleGlassAlpha(206, 146, 228) * a), 12, 15, 24);
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);

                    float sheenH = rect.height() * 0.48f;
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.top + sheenH,
                            Color.argb(Math.round(30 * a), 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect.left, rect.top, rect.right, rect.top + sheenH, fillPaint);
                } else if (type == TYPE_SEGMENT_TRACK) {
                    fillPaint.setShader(null);
                    fillPaint.setColor(Color.argb(Math.round(188 * a), 7, 9, 16));
                    canvas.drawRect(rect, fillPaint);
                } else if (type == TYPE_SEGMENT_ACTIVE) {
                    int cTop = XenongramTheme.withAlpha(acc, Math.round(142 * a));
                    int cBot = XenongramTheme.withAlpha(deep, Math.round(176 * a));
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);

                    float sheenH = rect.height() * 0.50f;
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.top + sheenH,
                            Color.argb(Math.round(44 * a), 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect.left, rect.top, rect.right, rect.top + sheenH, fillPaint);
                } else if (type == TYPE_INPUT || type == TYPE_INPUT_FOCUSED) {
                    fillPaint.setShader(null);
                    fillPaint.setColor(Color.argb(Math.round(196 * a), 7, 9, 15));
                    canvas.drawRect(rect, fillPaint);
                } else if (type == TYPE_SHEET) {
                    int cTop = XenongramTheme.mixColors(0xF8101420, deep, 0.16f);
                    int cBot = 0xFC07090F;
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);

                    float topGlow = AndroidUtilities.dp(46);
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.top + topGlow,
                            Color.argb(Math.round(24 * a), 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect.left, rect.top, rect.right, rect.top + topGlow, fillPaint);
                } else {
                    boolean accentTint = (type == TYPE_ACCENT_CARD);
                    int cTop = accentTint
                            ? XenongramTheme.withAlpha(XenongramTheme.mixColors(0xFF141826, deep, 0.42f), Math.round(XenongramTheme.scaleGlassAlpha(196, 126, 224) * a))
                            : Color.argb(Math.round(XenongramTheme.scaleGlassAlpha(182, 118, 214) * a), 19, 23, 35);
                    int cBot = accentTint
                            ? XenongramTheme.withAlpha(XenongramTheme.mixColors(0xFF0A0D16, deep, 0.24f), Math.round(XenongramTheme.scaleGlassAlpha(218, 148, 238) * a))
                            : Color.argb(Math.round(XenongramTheme.scaleGlassAlpha(212, 144, 234) * a), 10, 12, 19);
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom, cTop, cBot, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, fillPaint);

                    float sheenH = Math.min(AndroidUtilities.dp(34), rect.height() * 0.36f);
                    fillPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.top + sheenH,
                            Color.argb(Math.round(22 * a), 255, 255, 255), 0x00FFFFFF, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect.left, rect.top, rect.right, rect.top + sheenH, fillPaint);
                }
                fillPaint.setShader(null);
            } finally {
                canvas.restoreToCount(save);
            }

            if (type == TYPE_INPUT_FOCUSED) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.35f));
                strokePaint.setColor(XenongramTheme.withAlpha(acc, Math.round(215 * a)));
                canvas.drawPath(path, strokePaint);
            } else if (type == TYPE_INPUT) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.0f));
                strokePaint.setColor(Color.argb(Math.round(34 * a), 255, 255, 255));
                canvas.drawPath(path, strokePaint);
            } else if (type == TYPE_SEGMENT_TRACK) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.0f));
                strokePaint.setColor(Color.argb(Math.round(26 * a), 255, 255, 255));
                canvas.drawPath(path, strokePaint);
            } else if (type == TYPE_DANGER_BUTTON) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.0f));
                strokePaint.setColor(Color.argb(Math.round(84 * a), 255, 96, 122));
                canvas.drawPath(path, strokePaint);
            } else if (customBorderColor != 0) {
                strokePaint.setShader(null);
                strokePaint.setStrokeWidth(AndroidUtilities.dpf2(1.05f));
                strokePaint.setColor(customBorderColor);
                canvas.drawPath(path, strokePaint);
            } else {
                float mix = (type == TYPE_PRIMARY_BUTTON || type == TYPE_SEGMENT_ACTIVE)
                        ? 0.85f
                        : (type == TYPE_ACCENT_CARD ? 0.55f : 0.16f);
                XenongramTheme.drawSpecularBorder(canvas, path, rect, mix, a, true);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            drawAlpha = alpha;
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Tactile Hyper-Crystal Glass Button with spring press scale, optional crisp vector icon,
     * and zero emojis.
     */
    public static final class GlassButton extends LinearLayout {
        public static final int STYLE_PRIMARY = 0;
        public static final int STYLE_GLASS = 1;
        public static final int STYLE_DANGER = 2;

        private int style;
        private final TextView labelView;
        private final ImageView iconView;

        public GlassButton(Context context, String text, int style) {
            this(context, text, style, 0);
        }

        public GlassButton(Context context, String text, int style, @DrawableRes int iconRes) {
            super(context);
            this.style = style;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setClickable(true);
            setFocusable(true);
            int hPad = AndroidUtilities.dp(14);
            int vPad = AndroidUtilities.dp(style == STYLE_PRIMARY ? 12 : 11);
            setPadding(hPad, vPad, hPad, vPad);
            setMinimumHeight(AndroidUtilities.dp(style == STYLE_PRIMARY ? 46 : 44));

            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (iconRes != 0) {
                Drawable d = ContextCompat.getDrawable(context, iconRes);
                if (d != null) {
                    iconView.setImageDrawable(d.mutate());
                }
                LayoutParams ilp = new LayoutParams(AndroidUtilities.dp(17), AndroidUtilities.dp(17));
                ilp.setMargins(0, 0, AndroidUtilities.dp(7), 0);
                addView(iconView, ilp);
            } else {
                iconView.setVisibility(GONE);
            }

            labelView = new TextView(context);
            labelView.setText(text);
            labelView.setSingleLine(true);
            labelView.setEllipsize(TextUtils.TruncateAt.END);
            labelView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, style == STYLE_PRIMARY ? 14.2f : 13.5f);
            labelView.setTypeface(AndroidUtilities.bold());
            addView(labelView);

            refreshTheme();
        }

        public void setText(String text) {
            labelView.setText(text);
        }

        public void setButtonStyle(int newStyle) {
            this.style = newStyle;
            refreshTheme();
        }

        public void refreshTheme() {
            float rad = style == STYLE_PRIMARY ? 15f : 14f;
            int bgType = style == STYLE_PRIMARY
                    ? GlassSurfaceDrawable.TYPE_PRIMARY_BUTTON
                    : (style == STYLE_DANGER ? GlassSurfaceDrawable.TYPE_DANGER_BUTTON : GlassSurfaceDrawable.TYPE_GLASS_BUTTON);
            setBackground(new GlassSurfaceDrawable(bgType, rad, 0));
            applyRoundOutline(this, rad);
            int fg = style == STYLE_PRIMARY
                    ? XenongramTheme.contrastOnAccent()
                    : (style == STYLE_DANGER ? 0xFFFF8596 : 0xFFEAF0FA);
            labelView.setTextColor(fg);
            if (iconView.getVisibility() == VISIBLE) {
                iconView.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN));
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    animate().cancel();
                    animate().scaleX(0.965f).scaleY(0.965f).alpha(0.92f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    animate().cancel();
                    animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start();
                    break;
            }
            return super.onTouchEvent(event);
        }
    }

    /**
     * Compact square tactile glass icon pill (34dp) for toolbars like Paint Undo/Redo/Clear/Theme.
     */
    public static final class GlassIconPill extends FrameLayout {
        private final ImageView icon;
        private boolean active;

        public GlassIconPill(Context context, @DrawableRes int iconRes, String contentDesc) {
            super(context);
            setClickable(true);
            setFocusable(true);
            setContentDescription(contentDesc);
            setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_ICON_PILL, 11f, 0));
            applyRoundOutline(this, 11f);

            icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            Drawable d = ContextCompat.getDrawable(context, iconRes);
            if (d != null) {
                icon.setImageDrawable(d.mutate());
            }
            icon.setColorFilter(new PorterDuffColorFilter(0xFFE6ECF7, PorterDuff.Mode.SRC_IN));
            int size = AndroidUtilities.dp(18);
            addView(icon, new LayoutParams(size, size, Gravity.CENTER));
        }

        public void setActive(boolean value) {
            active = value;
            setBackground(new GlassSurfaceDrawable(
                    active ? GlassSurfaceDrawable.TYPE_PRIMARY_BUTTON : GlassSurfaceDrawable.TYPE_ICON_PILL, 11f, 0));
            int fg = active ? XenongramTheme.contrastOnAccent() : 0xFFE6ECF7;
            icon.setColorFilter(new PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    animate().cancel();
                    animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    animate().cancel();
                    animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                    break;
            }
            return super.onTouchEvent(event);
        }
    }

    /**
     * Sleek Liquid Glass Segmented Control (supports 1-line or 2-line items, and wraps into 2 rows when > 4 items).
     */
    public static final class GlassSegmentedControl extends LinearLayout {
        public interface OnSelectListener {
            void onSelected(int index);
        }

        private final View[] items;
        private final TextView[] titles;
        private final TextView[] subtitles;
        private int selectedIndex = 0;

        public GlassSegmentedControl(Context context, String[] labels, @Nullable String[] subs, int initialIndex, OnSelectListener listener) {
            super(context);
            int count = labels.length;
            boolean multiRow = count > 4;
            setOrientation(multiRow ? VERTICAL : HORIZONTAL);
            int p = AndroidUtilities.dp(3);
            setPadding(p, p, p, p);
            setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_SEGMENT_TRACK, 14f, 0));
            applyRoundOutline(this, 14f);

            items = new View[count];
            titles = new TextView[count];
            subtitles = new TextView[count];
            boolean twoLine = (subs != null && subs.length == count);

            LinearLayout currentRow = multiRow ? null : this;
            int firstRowCount = multiRow ? ((count + 1) / 2) : count;

            for (int i = 0; i < count; i++) {
                if (multiRow && (i == 0 || i == firstRowCount)) {
                    currentRow = new LinearLayout(context);
                    currentRow.setOrientation(HORIZONTAL);
                    LayoutParams rlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (i > 0) {
                        rlp.setMargins(0, AndroidUtilities.dp(2), 0, 0);
                    }
                    addView(currentRow, rlp);
                }

                final int idx = i;
                LinearLayout cell = new LinearLayout(context);
                cell.setOrientation(VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setClickable(true);
                int h = AndroidUtilities.dp(twoLine ? 44 : 35);
                LayoutParams lp = new LayoutParams(0, h, 1f);
                cell.setLayoutParams(lp);
                applyRoundOutline(cell, 11f);

                TextView tv = new TextView(context);
                tv.setText(labels[i]);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, count >= 4 ? 12.2f : 13f);
                cell.addView(tv);
                titles[i] = tv;

                if (twoLine) {
                    TextView stv = new TextView(context);
                    stv.setText(subs[i]);
                    stv.setSingleLine(true);
                    stv.setGravity(Gravity.CENTER);
                    stv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10.5f);
                    cell.addView(stv);
                    subtitles[i] = stv;
                }

                cell.setOnClickListener(v -> {
                    setSelectedIndex(idx);
                    if (listener != null) {
                        listener.onSelected(idx);
                    }
                });
                items[i] = cell;
                if (currentRow != null) {
                    currentRow.addView(cell);
                }
            }
            setSelectedIndex(initialIndex);
        }

        public int getSelectedIndex() {
            return selectedIndex;
        }

        public void setSelectedIndex(int idx) {
            selectedIndex = idx;
            refreshTheme();
        }

        public void refreshTheme() {
            for (int i = 0; i < items.length; i++) {
                boolean active = (i == selectedIndex);
                items[i].setBackground(active
                        ? new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_SEGMENT_ACTIVE, 11f, 0)
                        : null);
                titles[i].setTextColor(active ? Color.WHITE : 0xA8DDE4F2);
                titles[i].setTypeface(active ? AndroidUtilities.bold() : android.graphics.Typeface.DEFAULT);
                if (subtitles[i] != null) {
                    subtitles[i].setTextColor(active ? 0xD8FFFFFF : 0x76CBD5E8);
                }
            }
        }
    }

    /**
     * Recessed Liquid Glass EditText with glowing accent focus border and guaranteed IME soft keyboard launch.
     */
    public static EditText createGlassInput(Context context, String hint, String initial, boolean multiline) {
        final EditText et = new EditText(context);
        et.setHint(hint);
        if (initial != null) {
            et.setText(initial);
        }
        et.setTextColor(0xFFF4F6FB);
        et.setHintTextColor(0x66D6DDF0);
        et.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
        et.setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_INPUT, 13f, 0));
        applyRoundOutline(et, 13f);
        et.setFocusable(true);
        et.setFocusableInTouchMode(true);
        et.setClickable(true);
        et.setLongClickable(true);
        et.setCursorVisible(true);
        int hp = AndroidUtilities.dp(13);
        int vp = AndroidUtilities.dp(10);
        et.setPadding(hp, vp, hp, vp);
        if (multiline) {
            et.setMinLines(2);
            et.setMaxLines(5);
            et.setGravity(Gravity.TOP | Gravity.START);
        } else {
            et.setSingleLine(true);
            et.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        }
        et.setOnFocusChangeListener((v, hasFocus) -> {
            et.setBackground(new GlassSurfaceDrawable(
                    hasFocus ? GlassSurfaceDrawable.TYPE_INPUT_FOCUSED : GlassSurfaceDrawable.TYPE_INPUT, 13f, 0));
            if (hasFocus) {
                et.post(() -> AndroidUtilities.showKeyboard(et));
            }
        });
        et.setOnClickListener(v -> {
            if (!et.hasFocus()) {
                et.requestFocus();
            }
            AndroidUtilities.showKeyboard(et);
        });
        return et;
    }

    /**
     * Grouped Obsidian Liquid Glass container card with strict rounded outline clipping.
     */
    public static LinearLayout createGlassCard(Context context, int paddingDp) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
        applyRoundOutline(card, 18f);
        int p = AndroidUtilities.dp(paddingDp);
        card.setPadding(p, p, p, p);
        return card;
    }

    public static View createHairlineDivider(Context context) {
        View v = new View(context);
        v.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, AndroidUtilities.dp(0.6f)));
        lp.setMargins(AndroidUtilities.dp(14), 0, AndroidUtilities.dp(14), 0);
        v.setLayoutParams(lp);
        return v;
    }

    public static TextView createSectionLabel(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(0x9EDCE3F5);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.2f);
        tv.setTypeface(AndroidUtilities.bold());
        tv.setPadding(AndroidUtilities.dp(4), AndroidUtilities.dp(6), AndroidUtilities.dp(4), AndroidUtilities.dp(5));
        return tv;
    }

    /**
     * Native Telegram animated Switch row (replaces ugly stock Android CheckBox).
     */
    public static final class GlassSwitchRow extends LinearLayout {
        public interface OnToggleListener {
            void onToggled(boolean checked);
        }

        private final Switch tgSwitch;
        private boolean checked;
        private final OnToggleListener listener;

        public GlassSwitchRow(Context context, String title, boolean initialChecked, @Nullable OnToggleListener listener) {
            super(context);
            this.checked = initialChecked;
            this.listener = listener;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setClickable(true);
            setFocusable(true);
            int hp = AndroidUtilities.dp(14);
            int vp = AndroidUtilities.dp(11);
            setPadding(hp, vp, hp, vp);

            TextView tv = new TextView(context);
            tv.setText(title);
            tv.setTextColor(0xF0F4F6FB);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
            addView(tv, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            tgSwitch = new Switch(context);
            tgSwitch.setChecked(initialChecked, false);
            tgSwitch.setClickable(false);
            LayoutParams slp = new LayoutParams(AndroidUtilities.dp(37), AndroidUtilities.dp(20));
            slp.setMargins(AndroidUtilities.dp(10), 0, 0, 0);
            addView(tgSwitch, slp);

            setOnClickListener(v -> setChecked(!checked, true));
        }

        public boolean isChecked() {
            return checked;
        }

        public void setChecked(boolean value, boolean notify) {
            if (checked == value) {
                return;
            }
            checked = value;
            tgSwitch.setChecked(value, true);
            if (notify && listener != null) {
                listener.onToggled(value);
            }
        }
    }

    /**
     * Custom sleek Liquid Glass Slider.
     */
    public static final class GlassSlider extends View {
        public interface OnChangeListener {
            void onChanged(int value, boolean finished);
        }

        private final int min;
        private final int max;
        private int value;
        private final OnChangeListener listener;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();

        public GlassSlider(Context context, int min, int max, int initialValue, OnChangeListener listener) {
            super(context);
            this.min = min;
            this.max = Math.max(min + 1, max);
            this.value = Math.max(min, Math.min(this.max, initialValue));
            this.listener = listener;
            thumbRimPaint.setStyle(Paint.Style.STROKE);
            thumbRimPaint.setStrokeWidth(AndroidUtilities.dpf2(2.2f));
        }

        public void setValue(int v) {
            int clamped = Math.max(min, Math.min(max, v));
            if (value != clamped) {
                value = clamped;
                invalidate();
            }
        }

        public int getValue() {
            return value;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(
                    MeasureSpec.getSize(widthMeasureSpec),
                    AndroidUtilities.dp(32));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float pad = AndroidUtilities.dp(11);
            float w = getWidth() - pad * 2f;
            if (w <= 0) return;
            float cy = getHeight() * 0.5f;
            float h = AndroidUtilities.dpf2(5.5f);
            float fraction = (value - min) / (float) (max - min);
            float thumbX = pad + w * fraction;

            trackPaint.setColor(0x22FFFFFF);
            trackRect.set(pad, cy - h * 0.5f, pad + w, cy + h * 0.5f);
            canvas.drawRoundRect(trackRect, h * 0.5f, h * 0.5f, trackPaint);

            int acc = XenongramTheme.accentColor();
            int bright = XenongramTheme.brightAccent();
            fillPaint.setShader(new LinearGradient(pad, cy, Math.max(pad + 1f, thumbX), cy, acc, bright, Shader.TileMode.CLAMP));
            trackRect.set(pad, cy - h * 0.5f, thumbX, cy + h * 0.5f);
            canvas.drawRoundRect(trackRect, h * 0.5f, h * 0.5f, fillPaint);
            fillPaint.setShader(null);

            float r = AndroidUtilities.dpf2(9.5f);
            thumbPaint.setColor(XenongramTheme.withAlpha(acc, 52));
            canvas.drawCircle(thumbX, cy, r + AndroidUtilities.dpf2(4f), thumbPaint);

            thumbPaint.setShader(new RadialGradient(
                    thumbX - r * 0.25f, cy - r * 0.30f, r * 1.4f,
                    0xFFFFFFFF, 0xFFD9E3F5, Shader.TileMode.CLAMP));
            canvas.drawCircle(thumbX, cy, r, thumbPaint);
            thumbPaint.setShader(null);

            thumbRimPaint.setColor(acc);
            canvas.drawCircle(thumbX, cy, r - AndroidUtilities.dpf2(0.8f), thumbRimPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            float pad = AndroidUtilities.dp(11);
            float w = Math.max(1f, getWidth() - pad * 2f);
            float t = Math.max(0f, Math.min(1f, (event.getX() - pad) / w));
            int next = min + Math.round(t * (max - min));
            boolean finished = event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL;
            if (next != value || finished) {
                value = next;
                invalidate();
                if (listener != null) {
                    listener.onChanged(value, finished);
                }
            }
            return true;
        }
    }

    /**
     * Glossy 3D circular crystal color swatch orb with top specular dome & active selection ring.
     */
    public static final class GlassColorOrb extends View {
        private final int color;
        private boolean selected;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public GlassColorOrb(Context context, int color, boolean selected) {
            super(context);
            this.color = color | 0xFF000000;
            this.selected = selected;
            setClickable(true);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(AndroidUtilities.dpf2(2.0f));
            ringPaint.setColor(0xECFFFFFF);
        }

        public int getOrbColor() {
            return color;
        }

        public void setOrbSelected(boolean sel) {
            if (selected != sel) {
                selected = sel;
                animate().scaleX(sel ? 1.08f : 1.0f).scaleY(sel ? 1.08f : 1.0f).setDuration(140).start();
                invalidate();
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float maxR = Math.min(cx, cy) - AndroidUtilities.dpf2(2f);
            float orbR = selected ? maxR - AndroidUtilities.dpf2(3.2f) : maxR - AndroidUtilities.dpf2(1.2f);
            if (orbR <= 2f) return;

            if (selected) {
                canvas.drawCircle(cx, cy, maxR, ringPaint);
            }

            paint.setShader(null);
            paint.setColor(color);
            canvas.drawCircle(cx, cy, orbR, paint);

            paint.setShader(new RadialGradient(
                    cx - orbR * 0.32f, cy - orbR * 0.34f, orbR * 1.15f,
                    0x7AFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, orbR, paint);

            paint.setShader(new LinearGradient(
                    cx, cy, cx, cy + orbR,
                    0x00000000, 0x48000000, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, orbR, paint);
            paint.setShader(null);
        }
    }

    /**
     * Custom focusable Obsidian Liquid Glass BottomSheet subclass:
     * - needFocus = true (clears FLAG_ALT_FOCUSABLE_IM so soft keyboard ALWAYS opens on EditText tap!)
     * - SOFT_INPUT_ADJUST_RESIZE + dynamic IME inset padding so inputs scroll cleanly above the keyboard
     * - Zero stock shadowDrawable / zero outer backgroundPadding (eliminates square corner artifacts behind rounded sheet).
     */
    private static final class GlassBottomSheet extends BottomSheet {
        GlassBottomSheet(Context context, View sheetRoot, boolean scrollable) {
            super(context, true);
            this.shadowDrawable = new ColorDrawable(Color.TRANSPARENT);
            this.backgroundPaddingLeft = 0;
            this.backgroundPaddingTop = 0;
            this.useBackgroundTopPadding = false;
            this.applyTopPadding = false;
            this.applyBottomPadding = false;
            this.focusable = true;
            this.focusableSoftInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
            setCustomView(sheetRoot);
            setAllowNestedScroll(scrollable);
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            if (containerView != null) {
                containerView.setBackground(null);
                containerView.setPadding(0, 0, 0, 0);
            }
            ensureKeyboardResizeMode();
        }

        @Override
        public void show() {
            super.show();
            ensureKeyboardResizeMode();
        }

        private void ensureKeyboardResizeMode() {
            Window w = getWindow();
            if (w != null) {
                w.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        }
    }

    /**
     * Wraps a vertical sheet layout in a focusable Obsidian Liquid Glass BottomSheet
     * with centered drag handle pill, clipped 24dp specular top edge, and automatic IME inset padding.
     */
    public static BottomSheet showGlassSheet(
            Context context,
            @Nullable String title,
            @Nullable String rightMeta,
            View body,
            boolean scrollable) {
        final LinearLayout sheetRoot = new LinearLayout(context);
        sheetRoot.setOrientation(LinearLayout.VERTICAL);
        sheetRoot.setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_SHEET, 24f, 0));
        applyTopRoundOutline(sheetRoot, 24f);

        View handle = new View(context);
        handle.setBackground(new GlassSurfaceDrawable(GlassSurfaceDrawable.TYPE_GLASS_BUTTON, 4f, 0x44FFFFFF));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(AndroidUtilities.dp(38), AndroidUtilities.dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(6));
        sheetRoot.addView(handle, hlp);

        if (!TextUtils.isEmpty(title)) {
            LinearLayout header = new LinearLayout(context);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(4), AndroidUtilities.dp(18), AndroidUtilities.dp(10));

            TextView tv = new TextView(context);
            tv.setText(title);
            tv.setTextColor(0xFFF5F7FC);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f);
            tv.setTypeface(AndroidUtilities.bold());
            header.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (!TextUtils.isEmpty(rightMeta)) {
                TextView metaTv = new TextView(context);
                metaTv.setText(rightMeta);
                metaTv.setTextColor(0x88D0D8EB);
                metaTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f);
                header.addView(metaTv);
            }
            sheetRoot.addView(header);
        }

        if (scrollable) {
            final ScrollView sv = new ScrollView(context);
            sv.setVerticalScrollBarEnabled(false);
            sv.setClipToPadding(false);
            sv.setKeyboardNavigationCluster(false);
            sv.addView(body, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            sheetRoot.addView(sv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            sheetRoot.setOnApplyWindowInsetsListener((v, insets) -> {
                int imeBottom = 0;
                int navBottom = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                    navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                } else {
                    imeBottom = insets.getSystemWindowInsetBottom();
                }
                int extra = Math.max(imeBottom, navBottom);
                sv.setPadding(0, 0, 0, extra);
                return insets;
            });
        } else {
            sheetRoot.addView(body, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        GlassBottomSheet sheet = new GlassBottomSheet(context, sheetRoot, scrollable);
        sheet.show();
        return sheet;
    }
}
