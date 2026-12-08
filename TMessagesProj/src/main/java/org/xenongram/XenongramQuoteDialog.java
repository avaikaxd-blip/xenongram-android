package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.ui.ActionBar.BottomSheet;

import java.io.File;

/**
 * Xenongram Quote Liquid Glass BottomSheet.
 * Framed live preview, recessed glass inputs, segmented style & nick effect controls,
 * and side-by-side tactile glass send buttons. Zero emojis, zero slop.
 */
public final class XenongramQuoteDialog {

    private XenongramQuoteDialog() {}

    public static void show(
            Context context,
            int currentAccount,
            long dialogId,
            String initialAuthor,
            String initialText,
            String initialReplyAuthor,
            String initialReplyText) {
        if (context == null) return;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        ImageView previewIv = new ImageView(context);
        previewIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewIv.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
        int pp = AndroidUtilities.dp(8);
        previewIv.setPadding(pp, pp, pp, pp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(176));
        root.addView(previewIv, plp);

        EditText authorEt = XenongramUi.createGlassInput(context, "Автор",
                initialAuthor != null ? initialAuthor : "Xenongram", false);
        EditText textEt = XenongramUi.createGlassInput(context, "Текст цитаты",
                initialText != null ? initialText : "", true);
        EditText replyEt = XenongramUi.createGlassInput(context, "Ответ (необязательно)",
                initialReplyText != null ? initialReplyText : "", false);
        root.addView(authorEt, topLp(10));
        root.addView(textEt, topLp(8));
        root.addView(replyEt, topLp(8));

        final int[] styleIdx = new int[] { 0 };
        final int[] effectIdx = new int[] { 0 };
        final Bitmap[] currentBmp = new Bitmap[1];
        final BottomSheet[] sheetHolder = new BottomSheet[1];

        Runnable rerender = () -> {
            Bitmap bmp = XenongramQuoteRenderer.renderQuote(
                    authorEt.getText().toString(),
                    textEt.getText().toString(),
                    initialReplyAuthor,
                    replyEt.getText().toString(),
                    null,
                    styleIdx[0],
                    effectIdx[0]);
            currentBmp[0] = bmp;
            previewIv.setImageBitmap(bmp);
        };

        root.addView(XenongramUi.createSectionLabel(context, "Стиль"));
        XenongramUi.GlassSegmentedControl styleSeg = new XenongramUi.GlassSegmentedControl(
                context, XenongramQuoteRenderer.STYLE_NAMES, null, 0, idx -> {
            styleIdx[0] = idx;
            rerender.run();
        });
        root.addView(styleSeg, topLp(2));

        root.addView(XenongramUi.createSectionLabel(context, "Ник"));
        XenongramUi.GlassSegmentedControl effSeg = new XenongramUi.GlassSegmentedControl(
                context, XenongramQuoteRenderer.NICK_EFFECT_NAMES, null, 0, idx -> {
            effectIdx[0] = idx;
            rerender.run();
        });
        root.addView(effSeg, topLp(2));

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { rerender.run(); }
            @Override public void afterTextChanged(Editable s) {}
        };
        authorEt.addTextChangedListener(watcher);
        textEt.addTextChangedListener(watcher);
        replyEt.addTextChangedListener(watcher);
        rerender.run();

        if (dialogId != 0) {
            LinearLayout btnRow = new LinearLayout(context);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            XenongramUi.GlassButton photoBtn = new XenongramUi.GlassButton(
                    context, "Картинка", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_photos);
            photoBtn.setOnClickListener(v -> {
                if (currentBmp[0] == null) return;
                File out = XenongramQuoteRenderer.savePngImage(currentBmp[0], "quote");
                if (out == null) return;
                SendMessagesHelper.prepareSendingPhoto(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(),
                        null,
                        dialogId,
                        null, null, null, null, null, null, null,
                        0, null, true, 0, 0, null);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });

            XenongramUi.GlassButton stickerBtn = new XenongramUi.GlassButton(
                    context, "Стикер", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_sticker);
            stickerBtn.setOnClickListener(v -> {
                if (currentBmp[0] == null) return;
                File out = XenongramQuoteRenderer.saveWebpSticker(currentBmp[0], "quote");
                if (out == null) {
                    Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show();
                    return;
                }
                SendMessagesHelper.prepareSendingDocument(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(),
                        out.getAbsolutePath(),
                        null,
                        null,
                        "image/webp",
                        dialogId,
                        null, null, null, null, null,
                        true, 0, null, null, false);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });

            LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpL.setMargins(0, 0, AndroidUtilities.dp(5), 0);
            LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpR.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
            btnRow.addView(photoBtn, lpL);
            btnRow.addView(stickerBtn, lpR);
            root.addView(btnRow, topLp(14));
        } else {
            XenongramUi.GlassButton saveBtn = new XenongramUi.GlassButton(
                    context, "Сохранить PNG", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_photos);
            saveBtn.setOnClickListener(v -> {
                if (currentBmp[0] == null) return;
                File out = XenongramQuoteRenderer.savePngImage(currentBmp[0], "quote");
                Toast.makeText(context, out != null ? ("Сохранено: " + out.getName()) : "Ошибка", Toast.LENGTH_SHORT).show();
            });
            root.addView(saveBtn, topLp(14));
        }

        sheetHolder[0] = XenongramUi.showGlassSheet(context, "Цитата", null, root, true);
    }

    private static LinearLayout.LayoutParams topLp(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(dp), 0, 0);
        return lp;
    }
}
