package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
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
 * Xenongram Paint Liquid Glass BottomSheet.
 * Minimalist glass toolbar with vector icon pills (Undo / Theme / Clear),
 * rounded obsidian canvas with Rust RLE Undo stack, 3D crystal color orbs,
 * custom crystal brush slider, and tactile primary send button.
 */
public final class XenongramPaintDialog {

    private static final int[] PALETTE = new int[] {
            0xFF2DAEE0, 0xFFD62240, 0xFFFFFFFF, 0xFFA855F7,
            0xFF10B981, 0xFFFACC15, 0xFFFF7A00, 0xFF94A3B8
    };

    private XenongramPaintDialog() {}

    public static void show(Context context, int currentAccount, long dialogId) {
        if (context == null) return;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        PaintCanvasView canvasView = new PaintCanvasView(context);

        // Minimal header row with glass vector icon pills
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);
        title.setText("Рисунок");
        title.setTextColor(0xFFF5F7FC);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f);
        title.setTypeface(AndroidUtilities.bold());
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        XenongramUi.GlassIconPill undoPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_retry, "Отменить");
        undoPill.setOnClickListener(v -> canvasView.undo());
        XenongramUi.GlassIconPill themePill = new XenongramUi.GlassIconPill(context, R.drawable.msg_theme, "Фон");
        themePill.setOnClickListener(v -> canvasView.toggleCanvasTheme());
        XenongramUi.GlassIconPill clearPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_delete, "Очистить");
        clearPill.setOnClickListener(v -> canvasView.clearCanvas());

        int pillSz = AndroidUtilities.dp(34);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(pillSz, pillSz);
        pLp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
        topBar.addView(undoPill, new LinearLayout.LayoutParams(pillSz, pillSz));
        topBar.addView(themePill, pLp);
        topBar.addView(clearPill, new LinearLayout.LayoutParams(pLp));
        root.addView(topBar);

        // Rounded framed drawing canvas
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(330));
        clp.setMargins(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12));
        root.addView(canvasView, clp);

        // 8 Glossy 3D Crystal Color Orbs
        LinearLayout colorsRow = new LinearLayout(context);
        colorsRow.setOrientation(LinearLayout.HORIZONTAL);
        colorsRow.setGravity(Gravity.CENTER_VERTICAL);
        final XenongramUi.GlassColorOrb[] orbs = new XenongramUi.GlassColorOrb[PALETTE.length];
        for (int i = 0; i < PALETTE.length; i++) {
            final int col = PALETTE[i];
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

        // Brush size row with custom GlassSlider
        LinearLayout sizeRow = new LinearLayout(context);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.setPadding(AndroidUtilities.dp(2), AndroidUtilities.dp(8), AndroidUtilities.dp(2), AndroidUtilities.dp(8));

        TextView szLbl = new TextView(context);
        szLbl.setText("Кисть");
        szLbl.setTextColor(0xAADCE3F5);
        szLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        sizeRow.addView(szLbl);

        XenongramUi.GlassSlider slider = new XenongramUi.GlassSlider(context, 3, 40, 11, (val, finished) ->
                canvasView.setBrushSize(val));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMargins(AndroidUtilities.dp(10), 0, 0, 0);
        sizeRow.addView(slider, slp);
        root.addView(sizeRow);

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        XenongramUi.GlassButton sendBtn = new XenongramUi.GlassButton(
                context,
                dialogId != 0 ? "Отправить в чат" : "Сохранить PNG",
                XenongramUi.GlassButton.STYLE_PRIMARY,
                dialogId != 0 ? R.drawable.msg_send : R.drawable.msg_photos);
        sendBtn.setOnClickListener(v -> {
            Bitmap outBmp = canvasView.exportBitmap();
            if (outBmp == null) return;
            File out = XenongramQuoteRenderer.savePngImage(outBmp, "paint");
            if (out == null) {
                Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show();
                return;
            }
            if (dialogId != 0) {
                SendMessagesHelper.prepareSendingPhoto(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(),
                        null,
                        dialogId,
                        null, null, null, null, null, null, null,
                        0, null, true, 0, 0, null);
            } else {
                Toast.makeText(context, "Сохранено: " + out.getName(), Toast.LENGTH_SHORT).show();
            }
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        root.addView(sendBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Title is inside topBar alongside icon pills, so pass null to sheet header
        sheetHolder[0] = XenongramUi.showGlassSheet(context, null, null, root, false);
    }

    private static final class PaintCanvasView extends View {
        private Bitmap bitmap;
        private Canvas drawCanvas;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Path currentPath = new Path();
        private final Path clipPath = new Path();
        private final RectF bounds = new RectF();
        private final Deque<byte[]> undoStack = new ArrayDeque<>();
        private int bgColor = 0xFF0B0E17;
        private float lastX;
        private float lastY;

        PaintCanvasView(Context context) {
            super(context);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeJoin(Paint.Join.ROUND);
            brush.setStrokeCap(Paint.Cap.ROUND);
            brush.setColor(PALETTE[0]);
            brush.setStrokeWidth(AndroidUtilities.dp(5.5f));
        }

        void setBrushColor(int color) {
            brush.setColor(color);
        }

        void setBrushSize(int dp) {
            brush.setStrokeWidth(AndroidUtilities.dp(dp * 0.5f));
        }

        void toggleCanvasTheme() {
            pushUndo();
            bgColor = (bgColor == 0xFF0B0E17) ? 0xFFF8FAFC : 0xFF0B0E17;
            if (drawCanvas != null) {
                drawCanvas.drawColor(bgColor, PorterDuff.Mode.SRC);
            }
            invalidate();
        }

        void clearCanvas() {
            pushUndo();
            if (drawCanvas != null) {
                drawCanvas.drawColor(bgColor, PorterDuff.Mode.SRC);
            }
            invalidate();
        }

        void undo() {
            if (bitmap == null || undoStack.isEmpty()) return;
            byte[] compressed = undoStack.pop();
            int expected = bitmap.getByteCount();
            byte[] raw = XenongramNative.decompressRgba(compressed, expected);
            if (raw != null && raw.length == expected) {
                bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(raw));
                invalidate();
            }
        }

        private void pushUndo() {
            if (bitmap == null) return;
            try {
                ByteBuffer bb = ByteBuffer.allocate(bitmap.getByteCount());
                bitmap.copyPixelsToBuffer(bb);
                byte[] comp = XenongramNative.compressRgba(bb.array());
                if (comp != null) {
                    if (undoStack.size() >= 15) {
                        undoStack.removeLast();
                    }
                    undoStack.push(comp);
                }
            } catch (Throwable ignored) {}
        }

        Bitmap exportBitmap() {
            return bitmap != null ? bitmap.copy(Bitmap.Config.ARGB_8888, false) : null;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w > 0 && h > 0 && bitmap == null) {
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                drawCanvas = new Canvas(bitmap);
                drawCanvas.drawColor(bgColor);
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            bounds.set(0.5f, 0.5f, getWidth() - 0.5f, getHeight() - 0.5f);
            float r = AndroidUtilities.dp(18);
            clipPath.rewind();
            clipPath.addRoundRect(bounds, r, r, Path.Direction.CW);

            int save = canvas.save();
            try {
                canvas.clipPath(clipPath);
                if (bitmap != null) {
                    canvas.drawBitmap(bitmap, 0, 0, null);
                }
                canvas.drawPath(currentPath, brush);
            } finally {
                canvas.restoreToCount(save);
            }
            XenongramTheme.drawSpecularBorder(canvas, clipPath, bounds, 0.20f, 1f, true);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            float x = event.getX();
            float y = event.getY();
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    pushUndo();
                    currentPath.reset();
                    currentPath.moveTo(x, y);
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    currentPath.quadTo(lastX, lastY, (x + lastX) * 0.5f, (y + lastY) * 0.5f);
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    currentPath.lineTo(x, y);
                    if (drawCanvas != null) {
                        drawCanvas.drawPath(currentPath, brush);
                    }
                    currentPath.reset();
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }
}
