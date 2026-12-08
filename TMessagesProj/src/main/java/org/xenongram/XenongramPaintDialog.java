package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.ui.ActionBar.BottomSheet;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Xenongram Paint Studio Liquid Glass BottomSheet (Desktop v7 Parity).
 *
 * - 7 Drawing Tools: Кисть, Неон, Ластик (true alpha eraser), Заливка (flood fill), Линия, Прямоуг., Круг
 * - 40-step Rust RLE-compressed Undo AND Redo stack
 * - Separate stroke layer over 3 non-destructive background modes (Обсидиан / Прозрачный / Белый)
 * - Standalone chat mode (Send Sticker WebP or Photo PNG) AND Studio Callback mode
 *   (for painting custom Quote backgrounds and 1:1 custom Avatars!).
 */
public final class XenongramPaintDialog {

    public interface OnBitmapReadyCallback {
        void onBitmapReady(Bitmap result);
    }

    private static final int TOOL_BRUSH = 0;
    private static final int TOOL_NEON = 1;
    private static final int TOOL_ERASER = 2;
    private static final int TOOL_FILL = 3;
    private static final int TOOL_LINE = 4;
    private static final int TOOL_RECT = 5;
    private static final int TOOL_OVAL = 6;

    private static final String[] TOOL_NAMES = new String[] {
            "Кисть", "Неон", "Ластик", "Заливка", "Линия", "Прямоуг.", "Круг"
    };

    private static final int BG_OBSIDIAN = 0;
    private static final int BG_TRANSPARENT = 1;
    private static final int BG_LIGHT = 2;

    private static final int[] PALETTE = new int[] {
            0xFF2DAEE0, 0xFFD62240, 0xFFFFFFFF, 0xFFA855F7,
            0xFF10B981, 0xFFFACC15, 0xFFFF7A00, 0xFF0F172A
    };

    private XenongramPaintDialog() {}

    public static void show(Context context, int currentAccount, long dialogId) {
        showInternal(context, "Рисунок", currentAccount, dialogId, 0, null, null);
    }

    public static void showForBitmap(
            Context context,
            String customTitle,
            int aspectHeightDp,
            @Nullable Bitmap initialBitmap,
            @NonNull OnBitmapReadyCallback callback) {
        showInternal(context, customTitle, 0, 0L, aspectHeightDp, initialBitmap, callback);
    }

    private static void showInternal(
            Context context,
            String sheetTitle,
            int currentAccount,
            long dialogId,
            int customHeightDp,
            @Nullable Bitmap initialBitmap,
            @Nullable OnBitmapReadyCallback callback) {
        if (context == null) return;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        final PaintCanvasView canvasView = new PaintCanvasView(context, initialBitmap);
        XenongramUi.applyRoundOutline(canvasView, 18f);

        // Header row with Undo / Redo / Background / Clear vector icon pills
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText(sheetTitle != null ? sheetTitle : "Рисунок");
        title.setTextColor(0xFFF5F7FC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f);
        title.setTypeface(AndroidUtilities.bold());
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        XenongramUi.GlassIconPill undoPill = new XenongramUi.GlassIconPill(context, R.drawable.photo_undo, "Отменить");
        undoPill.setOnClickListener(v -> canvasView.undo());

        XenongramUi.GlassIconPill redoPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_forward, "Повторить");
        redoPill.setOnClickListener(v -> canvasView.redo());

        XenongramUi.GlassIconPill bgPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_theme, "Фон холста");
        bgPill.setOnClickListener(v -> {
            String modeName = canvasView.cycleBackgroundMode();
            Toast.makeText(context, "Фон: " + modeName, Toast.LENGTH_SHORT).show();
        });

        XenongramUi.GlassIconPill clearPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_delete, "Очистить");
        clearPill.setOnClickListener(v -> canvasView.clearCanvas());

        int pillSz = AndroidUtilities.dp(34);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(pillSz, pillSz);
        pLp.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
        topBar.addView(undoPill, new LinearLayout.LayoutParams(pillSz, pillSz));
        topBar.addView(redoPill, new LinearLayout.LayoutParams(pLp));
        topBar.addView(bgPill, new LinearLayout.LayoutParams(pLp));
        topBar.addView(clearPill, new LinearLayout.LayoutParams(pLp));
        root.addView(topBar);

        // 7-Tool Segmented Selector
        XenongramUi.GlassSegmentedControl toolSeg = new XenongramUi.GlassSegmentedControl(
                context, TOOL_NAMES, null, 0, canvasView::setTool);
        LinearLayout.LayoutParams tslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tslp.setMargins(0, AndroidUtilities.dp(10), 0, 0);
        root.addView(toolSeg, tslp);

        // Rounded framed drawing canvas
        int canvasH = AndroidUtilities.dp(customHeightDp > 0 ? customHeightDp : 296);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, canvasH);
        clp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
        root.addView(canvasView, clp);

        // 8 Glossy 3D Crystal Color Orbs (first orb dynamically mirrors user's Xenongram Accent if distinct)
        int[] activePalette = PALETTE.clone();
        activePalette[0] = XenongramTheme.accentColor();
        canvasView.setBrushColor(activePalette[0]);

        LinearLayout colorsRow = new LinearLayout(context);
        colorsRow.setOrientation(LinearLayout.HORIZONTAL);
        colorsRow.setGravity(Gravity.CENTER_VERTICAL);
        final XenongramUi.GlassColorOrb[] orbs = new XenongramUi.GlassColorOrb[activePalette.length];
        for (int i = 0; i < activePalette.length; i++) {
            final int col = activePalette[i];
            final int idx = i;
            XenongramUi.GlassColorOrb orb = new XenongramUi.GlassColorOrb(context, col, i == 0);
            orb.setOnClickListener(v -> {
                canvasView.setBrushColor(col);
                for (int j = 0; j < orbs.length; j++) {
                    if (orbs[j] != null) orbs[j].setOrbSelected(j == idx);
                }
            });
            orbs[i] = orb;
            colorsRow.addView(orb, new LinearLayout.LayoutParams(0, AndroidUtilities.dp(34), 1f));
        }
        root.addView(colorsRow);

        // Brush size row
        LinearLayout sizeRow = new LinearLayout(context);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.setPadding(AndroidUtilities.dp(2), AndroidUtilities.dp(6), AndroidUtilities.dp(2), AndroidUtilities.dp(6));

        TextView szLbl = new TextView(context);
        szLbl.setText("Толщина");
        szLbl.setTextColor(0xAADCE3F5);
        szLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        sizeRow.addView(szLbl);

        XenongramUi.GlassSlider slider = new XenongramUi.GlassSlider(context, 2, 48, 11, (val, finished) ->
                canvasView.setBrushSize(val));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMargins(AndroidUtilities.dp(10), 0, 0, 0);
        sizeRow.addView(slider, slp);
        root.addView(sizeRow);

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        if (callback != null) {
            XenongramUi.GlassButton applyBtn = new XenongramUi.GlassButton(
                    context, "Применить рисунок", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_check_s);
            applyBtn.setOnClickListener(v -> {
                Bitmap outBmp = canvasView.exportBitmap(false);
                if (outBmp != null) {
                    callback.onBitmapReady(outBmp);
                }
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(applyBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else if (dialogId != 0) {
            LinearLayout actions = new LinearLayout(context);
            actions.setOrientation(LinearLayout.HORIZONTAL);

            XenongramUi.GlassButton photoBtn = new XenongramUi.GlassButton(
                    context, "Картинка", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_photos);
            photoBtn.setOnClickListener(v -> {
                Bitmap outBmp = canvasView.exportBitmap(false);
                if (outBmp == null) return;
                File out = XenongramQuoteRenderer.savePngImage(outBmp, "paint");
                if (out == null) return;
                SendMessagesHelper.prepareSendingPhoto(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(), null, dialogId,
                        null, null, null, null, null, null, null,
                        0, null, true, 0, 0, null);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });

            XenongramUi.GlassButton stickerBtn = new XenongramUi.GlassButton(
                    context, "Стикер", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_sticker);
            stickerBtn.setOnClickListener(v -> {
                Bitmap outBmp = canvasView.exportBitmap(true);
                if (outBmp == null) return;
                File out = XenongramQuoteRenderer.saveWebpSticker(outBmp, "paint_sticker");
                if (out == null) return;
                SendMessagesHelper.prepareSendingDocument(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(), out.getAbsolutePath(),
                        null, null, "image/webp", dialogId,
                        null, null, null, null, null,
                        true, 0, null, null, false);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });

            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpL.setMargins(0, 0, AndroidUtilities.dp(5), 0);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpR.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
            actions.addView(photoBtn, lpL);
            actions.addView(stickerBtn, lpR);
            root.addView(actions);
        } else {
            XenongramUi.GlassButton saveBtn = new XenongramUi.GlassButton(
                    context, "Сохранить PNG", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_photos);
            saveBtn.setOnClickListener(v -> {
                Bitmap outBmp = canvasView.exportBitmap(false);
                if (outBmp == null) return;
                File out = XenongramQuoteRenderer.savePngImage(outBmp, "paint");
                Toast.makeText(context, out != null ? ("Сохранено: " + out.getName()) : "Ошибка", Toast.LENGTH_SHORT).show();
            });
            root.addView(saveBtn);
        }

        sheetHolder[0] = XenongramUi.showGlassSheet(context, null, null, root, false);
    }

    private static final class PaintCanvasView extends View {
        private Bitmap strokeBitmap;
        private Canvas strokeCanvas;
        @Nullable private final Bitmap seedBitmap;

        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Paint neonHalo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Paint eraser = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint checkerPaint = new Paint();

        private final Path currentPath = new Path();
        private final Path clipPath = new Path();
        private final RectF bounds = new RectF();
        private final RectF shapeRect = new RectF();

        private final Deque<byte[]> undoStack = new ArrayDeque<>();
        private final Deque<byte[]> redoStack = new ArrayDeque<>();

        private int tool = TOOL_BRUSH;
        private int bgMode = BG_OBSIDIAN;
        private int brushColor = PALETTE[0];
        private float strokeWidthPx;
        private float startX, startY, lastX, lastY;
        private boolean drawingActive = false;

        PaintCanvasView(Context context, @Nullable Bitmap seedBitmap) {
            super(context);
            this.seedBitmap = seedBitmap;
            setLayerType(LAYER_TYPE_HARDWARE, null);

            strokeWidthPx = AndroidUtilities.dpf2(5.5f);

            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeJoin(Paint.Join.ROUND);
            brush.setStrokeCap(Paint.Cap.ROUND);
            brush.setColor(brushColor);
            brush.setStrokeWidth(strokeWidthPx);

            neonHalo.setStyle(Paint.Style.STROKE);
            neonHalo.setStrokeJoin(Paint.Join.ROUND);
            neonHalo.setStrokeCap(Paint.Cap.ROUND);

            eraser.setStyle(Paint.Style.STROKE);
            eraser.setStrokeJoin(Paint.Join.ROUND);
            eraser.setStrokeCap(Paint.Cap.ROUND);
            eraser.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            eraser.setStrokeWidth(strokeWidthPx * 1.6f);
        }

        void setTool(int newTool) {
            this.tool = newTool;
        }

        void setBrushColor(int color) {
            this.brushColor = color | 0xFF000000;
            brush.setColor(this.brushColor);
        }

        void setBrushSize(int val) {
            strokeWidthPx = AndroidUtilities.dpf2(val * 0.5f);
            brush.setStrokeWidth(strokeWidthPx);
            eraser.setStrokeWidth(strokeWidthPx * 1.6f);
        }

        String cycleBackgroundMode() {
            bgMode = (bgMode + 1) % 3;
            invalidate();
            if (bgMode == BG_TRANSPARENT) return "Прозрачный";
            if (bgMode == BG_LIGHT) return "Белый";
            return "Обсидиан";
        }

        void clearCanvas() {
            if (strokeBitmap == null) return;
            pushUndo();
            redoStack.clear();
            strokeCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
            invalidate();
        }

        void undo() {
            if (strokeBitmap == null || undoStack.isEmpty()) return;
            byte[] cur = captureCompressed();
            if (cur != null) {
                redoStack.push(cur);
            }
            restoreCompressed(undoStack.pop());
        }

        void redo() {
            if (strokeBitmap == null || redoStack.isEmpty()) return;
            byte[] cur = captureCompressed();
            if (cur != null) {
                undoStack.push(cur);
            }
            restoreCompressed(redoStack.pop());
        }

        private byte[] captureCompressed() {
            if (strokeBitmap == null) return null;
            try {
                ByteBuffer bb = ByteBuffer.allocate(strokeBitmap.getByteCount());
                strokeBitmap.copyPixelsToBuffer(bb);
                return XenongramNative.compressRgba(bb.array());
            } catch (Throwable ignored) {
                return null;
            }
        }

        private void restoreCompressed(byte[] compressed) {
            if (strokeBitmap == null || compressed == null) return;
            int expected = strokeBitmap.getByteCount();
            byte[] raw = XenongramNative.decompressRgba(compressed, expected);
            if (raw != null && raw.length == expected) {
                strokeBitmap.copyPixelsFromBuffer(ByteBuffer.wrap(raw));
                invalidate();
            }
        }

        private void pushUndo() {
            byte[] comp = captureCompressed();
            if (comp != null) {
                if (undoStack.size() >= 40) {
                    undoStack.removeLast();
                }
                undoStack.push(comp);
            }
        }

        Bitmap exportBitmap(boolean normalizeForSticker) {
            if (strokeBitmap == null) return null;
            int w = strokeBitmap.getWidth();
            int h = strokeBitmap.getHeight();
            Bitmap composed = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(composed);
            if (bgMode == BG_OBSIDIAN) {
                c.drawColor(0xFF0B0E17);
            } else if (bgMode == BG_LIGHT) {
                c.drawColor(0xFFF8FAFC);
            }
            c.drawBitmap(strokeBitmap, 0f, 0f, null);

            if (normalizeForSticker && (w > 512 || h > 512)) {
                float s = Math.min(512f / w, 512f / h);
                int nw = Math.max(2, Math.round(w * s));
                int nh = Math.max(2, Math.round(h * s));
                return Bitmap.createScaledBitmap(composed, nw, nh, true);
            }
            return composed;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w > 0 && h > 0 && strokeBitmap == null) {
                strokeBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                strokeCanvas = new Canvas(strokeBitmap);
                if (seedBitmap != null && !seedBitmap.isRecycled()) {
                    bgMode = BG_TRANSPARENT;
                    strokeCanvas.drawBitmap(seedBitmap, null, new RectF(0, 0, w, h),
                            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
                }
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 4 || h <= 4) return;
            bounds.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            float r = AndroidUtilities.dp(18);
            clipPath.rewind();
            clipPath.addRoundRect(bounds, r, r, Path.Direction.CW);

            int save = canvas.save();
            try {
                canvas.clipPath(clipPath);

                if (bgMode == BG_OBSIDIAN) {
                    canvas.drawColor(0xFF0B0E17);
                } else if (bgMode == BG_LIGHT) {
                    canvas.drawColor(0xFFF8FAFC);
                } else {
                    // Subtle obsidian alpha checkerboard
                    int cell = AndroidUtilities.dp(10);
                    for (int y = 0; y < h; y += cell) {
                        for (int x = 0; x < w; x += cell) {
                            boolean odd = (((x / cell) + (y / cell)) & 1) == 1;
                            checkerPaint.setColor(odd ? 0xFF151A26 : 0xFF0D111A);
                            canvas.drawRect(x, y, x + cell, y + cell, checkerPaint);
                        }
                    }
                }

                if (strokeBitmap != null) {
                    canvas.drawBitmap(strokeBitmap, 0f, 0f, null);
                }

                if (drawingActive && tool != TOOL_ERASER && tool != TOOL_FILL) {
                    drawActivePreview(canvas);
                }
            } finally {
                canvas.restoreToCount(save);
            }
            XenongramTheme.drawSpecularBorder(canvas, clipPath, bounds, 0.22f, 1f, true);
        }

        private void drawActivePreview(Canvas target) {
            if (tool == TOOL_NEON) {
                neonHalo.setStrokeWidth(strokeWidthPx * 2.5f);
                neonHalo.setColor(XenongramTheme.withAlpha(brushColor, 86));
                drawToolGeometry(target, neonHalo);
                neonHalo.setStrokeWidth(strokeWidthPx * 0.9f);
                neonHalo.setColor(XenongramTheme.mixColors(brushColor, Color.WHITE, 0.55f));
                drawToolGeometry(target, neonHalo);
            } else {
                brush.setColor(brushColor);
                brush.setStrokeWidth(strokeWidthPx);
                drawToolGeometry(target, brush);
            }
        }

        private void drawToolGeometry(Canvas target, Paint p) {
            if (tool == TOOL_BRUSH || tool == TOOL_NEON) {
                target.drawPath(currentPath, p);
            } else if (tool == TOOL_LINE) {
                target.drawLine(startX, startY, lastX, lastY, p);
            } else if (tool == TOOL_RECT) {
                shapeRect.set(Math.min(startX, lastX), Math.min(startY, lastY), Math.max(startX, lastX), Math.max(startY, lastY));
                target.drawRoundRect(shapeRect, AndroidUtilities.dp(4), AndroidUtilities.dp(4), p);
            } else if (tool == TOOL_OVAL) {
                shapeRect.set(Math.min(startX, lastX), Math.min(startY, lastY), Math.max(startX, lastX), Math.max(startY, lastY));
                target.drawOval(shapeRect, p);
            }
        }

        private void floodFill(int sx, int sy, int fillColor) {
            if (strokeBitmap == null) return;
            int w = strokeBitmap.getWidth();
            int h = strokeBitmap.getHeight();
            if (sx < 0 || sy < 0 || sx >= w || sy >= h) return;

            int[] pixels = new int[w * h];
            strokeBitmap.getPixels(pixels, 0, w, 0, 0, w, h);
            int target = pixels[sy * w + sx];
            if (target == fillColor) return;

            int tr = Color.red(target), tg = Color.green(target), tb = Color.blue(target), ta = Color.alpha(target);
            final int tol = 28;

            int[] stack = new int[Math.min(w * h, 131072)];
            boolean[] visited = new boolean[w * h];
            int sp = 0;
            stack[sp++] = sy * w + sx;
            visited[sy * w + sx] = true;

            while (sp > 0) {
                int idx = stack[--sp];
                int py = idx / w;
                int px = idx % w;

                int left = px;
                while (left > 0 && matchesColor(pixels[py * w + left - 1], tr, tg, tb, ta, tol)) {
                    left--;
                }
                int right = px;
                while (right < w - 1 && matchesColor(pixels[py * w + right + 1], tr, tg, tb, ta, tol)) {
                    right++;
                }

                boolean spanAbove = false;
                boolean spanBelow = false;
                for (int x = left; x <= right; x++) {
                    int pos = py * w + x;
                    pixels[pos] = fillColor;
                    if (py > 0) {
                        int up = (py - 1) * w + x;
                        boolean m = !visited[up] && matchesColor(pixels[up], tr, tg, tb, ta, tol);
                        if (!spanAbove && m && sp < stack.length) {
                            stack[sp++] = up;
                            visited[up] = true;
                            spanAbove = true;
                        } else if (spanAbove && !m) {
                            spanAbove = false;
                        }
                    }
                    if (py < h - 1) {
                        int dn = (py + 1) * w + x;
                        boolean m = !visited[dn] && matchesColor(pixels[dn], tr, tg, tb, ta, tol);
                        if (!spanBelow && m && sp < stack.length) {
                            stack[sp++] = dn;
                            visited[dn] = true;
                            spanBelow = true;
                        } else if (spanBelow && !m) {
                            spanBelow = false;
                        }
                    }
                }
            }
            strokeBitmap.setPixels(pixels, 0, w, 0, 0, w, h);
        }

        private static boolean matchesColor(int c, int tr, int tg, int tb, int ta, int tol) {
            return Math.abs(Color.alpha(c) - ta) <= tol
                    && Math.abs(Color.red(c) - tr) <= tol
                    && Math.abs(Color.green(c) - tg) <= tol
                    && Math.abs(Color.blue(c) - tb) <= tol;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (strokeCanvas == null) return false;

            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pushUndo();
                    redoStack.clear();
                    if (tool == TOOL_FILL) {
                        floodFill(Math.round(x), Math.round(y), brushColor);
                        invalidate();
                        return true;
                    }
                    drawingActive = true;
                    startX = lastX = x;
                    startY = lastY = y;
                    currentPath.reset();
                    currentPath.moveTo(x, y);
                    if (tool == TOOL_ERASER) {
                        strokeCanvas.drawPoint(x, y, eraser);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!drawingActive) return true;
                    if (tool == TOOL_BRUSH || tool == TOOL_NEON || tool == TOOL_ERASER) {
                        currentPath.quadTo(lastX, lastY, (x + lastX) * 0.5f, (y + lastY) * 0.5f);
                        if (tool == TOOL_ERASER) {
                            strokeCanvas.drawPath(currentPath, eraser);
                        }
                    }
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!drawingActive) return true;
                    lastX = x;
                    lastY = y;
                    if (tool == TOOL_BRUSH || tool == TOOL_NEON || tool == TOOL_ERASER) {
                        currentPath.lineTo(x, y);
                    }
                    if (tool == TOOL_ERASER) {
                        strokeCanvas.drawPath(currentPath, eraser);
                    } else {
                        drawActivePreview(strokeCanvas);
                    }
                    currentPath.reset();
                    drawingActive = false;
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }
}
