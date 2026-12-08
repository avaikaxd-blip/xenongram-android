package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.ui.ActionBar.BottomSheet;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Xenongram Paint Studio for Android.
 * Touch canvas with smooth Bezier strokes, brush size & palette, eraser,
 * native Rust RLE-compressed Undo stack (xg_blob_compress_rgba), and 1-tap send to chat.
 */
public final class XenongramPaintDialog {

    private static final int[] PALETTE = new int[] {
            0xFFFF244C, 0xFFFFFFFF, 0xFF38BDF8, 0xFFA855F7,
            0xFF10B981, 0xFFFACC15, 0xFFFF7A00, 0xFF0F172A
    };

    private XenongramPaintDialog() {}

    public static void show(Context context, int currentAccount, long dialogId) {
        if (context == null) return;

        BottomSheet.Builder builder = new BottomSheet.Builder(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0A0A11);
        int pad = AndroidUtilities.dp(14);
        root.setPadding(pad, AndroidUtilities.dp(12), pad, AndroidUtilities.dp(16));

        // Top bar
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Xenongram · Paint Studio");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        PaintCanvasView canvasView = new PaintCanvasView(context);

        TextView undoBtn = makeSmallBtn(context, "↶ Undo");
        undoBtn.setOnClickListener(v -> canvasView.undo());
        TextView clearBtn = makeSmallBtn(context, "Очистить");
        clearBtn.setOnClickListener(v -> canvasView.clearCanvas());
        top.addView(undoBtn);
        top.addView(clearBtn);
        root.addView(top);

        // Drawing canvas
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(340));
        clp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
        root.addView(canvasView, clp);

        // Color palette row
        LinearLayout colorsRow = new LinearLayout(context);
        colorsRow.setOrientation(LinearLayout.HORIZONTAL);
        colorsRow.setGravity(Gravity.CENTER);
        for (int col : PALETTE) {
            View dot = new View(context);
            dot.setBackground(XenongramTheme.createGlassCardDrawable(16, 0xAAFFFFFF, false));
            dot.getBackground().setTint(col);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(AndroidUtilities.dp(30), AndroidUtilities.dp(30));
            dlp.setMargins(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            dot.setOnClickListener(v -> canvasView.setBrushColor(col));
            colorsRow.addView(dot, dlp);
        }
        root.addView(colorsRow);

        // Brush size slider
        LinearLayout sizeRow = new LinearLayout(context);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        TextView szLbl = new TextView(context);
        szLbl.setText("Кисть:");
        szLbl.setTextColor(0xCCFFFFFF);
        szLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        sizeRow.addView(szLbl);
        SeekBar seek = new SeekBar(context);
        seek.setMax(42);
        seek.setProgress(10);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                canvasView.setBrushSize(Math.max(3, p + 3));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        sizeRow.addView(seek, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView bgToggle = makeSmallBtn(context, "Фон");
        bgToggle.setOnClickListener(v -> canvasView.toggleCanvasTheme());
        sizeRow.addView(bgToggle);
        root.addView(sizeRow);

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        TextView sendBtn = new TextView(context);
        sendBtn.setText(dialogId != 0 ? "Отправить рисунок в чат" : "Сохранить рисунок PNG");
        sendBtn.setTextColor(Color.WHITE);
        sendBtn.setGravity(Gravity.CENTER);
        sendBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.5f);
        sendBtn.setTypeface(Typeface.DEFAULT_BOLD);
        sendBtn.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(12), AndroidUtilities.dp(14), AndroidUtilities.dp(12));
        sendBtn.setBackground(XenongramTheme.createAccentPillDrawable(14));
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
                Toast.makeText(context, "Рисунок отправлен в чат", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(context, "Сохранено: " + out.getName(), Toast.LENGTH_SHORT).show();
            }
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        root.addView(sendBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        builder.setCustomView(root);
        BottomSheet sheet = builder.create();
        sheet.setAllowNestedScroll(false);
        sheetHolder[0] = sheet;
        sheet.show();
    }

    private static TextView makeSmallBtn(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        tv.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(6));
        tv.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x44FFFFFF, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
        tv.setLayoutParams(lp);
        return tv;
    }

    private static final class PaintCanvasView extends View {
        private Bitmap bitmap;
        private Canvas drawCanvas;
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Path currentPath = new Path();
        private final Deque<byte[]> undoStack = new ArrayDeque<>();
        private int bgColor = 0xFF10101A;
        private float lastX;
        private float lastY;

        PaintCanvasView(Context context) {
            super(context);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeJoin(Paint.Join.ROUND);
            brush.setStrokeCap(Paint.Cap.ROUND);
            brush.setColor(0xFFFF244C);
            brush.setStrokeWidth(AndroidUtilities.dp(6));
            setBackground(XenongramTheme.createGlassCardDrawable(14, 0x55FFFFFF, false));
        }

        void setBrushColor(int color) {
            brush.setColor(color);
        }

        void setBrushSize(int dp) {
            brush.setStrokeWidth(AndroidUtilities.dp(dp * 0.5f));
        }

        void toggleCanvasTheme() {
            pushUndo();
            bgColor = (bgColor == 0xFF10101A) ? Color.WHITE : 0xFF10101A;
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
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (bitmap != null) {
                canvas.drawBitmap(bitmap, 0, 0, null);
            }
            canvas.drawPath(currentPath, brush);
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
