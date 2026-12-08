package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.ui.ActionBar.BottomSheet;

import java.io.File;

/**
 * Xenongram Quote Studio BottomSheet for Android.
 * Live preview + custom Liquid Glass styles + Rust-protected nick effects + 1-tap
 * sending into the active chat as a WebP sticker or PNG image.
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

        BottomSheet.Builder builder = new BottomSheet.Builder(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(0xFF0A0A11);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(14), pad, AndroidUtilities.dp(20));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(context);
        title.setText("Xenongram · Quote Studio");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        ImageView previewIv = new ImageView(context);
        previewIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewIv.setBackground(XenongramTheme.createGlassCardDrawable(14, 0x33FFFFFF, false));
        previewIv.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(185));
        plp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(10));
        root.addView(previewIv, plp);

        EditText authorEt = makeInput(context, "Автор цитаты", initialAuthor != null ? initialAuthor : "Xenongram", false);
        EditText textEt = makeInput(context, "Текст цитаты", initialText != null ? initialText : "Liquid Glass & Native Rust", true);
        EditText replyEt = makeInput(context, "Ответ (необязательно)", initialReplyText != null ? initialReplyText : "", false);
        root.addView(authorEt, makeInputLp());
        root.addView(textEt, makeInputLp());
        root.addView(replyEt, makeInputLp());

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

        // Style selector chips
        root.addView(makeLabel(context, "Стиль карточки:"));
        HorizontalScrollView styleScroll = new HorizontalScrollView(context);
        styleScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout styleRow = new LinearLayout(context);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] styleChips = new TextView[XenongramQuoteRenderer.STYLE_NAMES.length];
        for (int i = 0; i < styleChips.length; i++) {
            final int idx = i;
            TextView chip = makeChip(context, XenongramQuoteRenderer.STYLE_NAMES[i], i == 0);
            chip.setOnClickListener(v -> {
                styleIdx[0] = idx;
                for (int j = 0; j < styleChips.length; j++) styleChip(styleChips[j], j == idx);
                rerender.run();
            });
            styleChips[i] = chip;
            styleRow.addView(chip, makeChipLp());
        }
        styleScroll.addView(styleRow);
        root.addView(styleScroll);

        // Nick effect selector chips
        root.addView(makeLabel(context, "Эффект ника:"));
        HorizontalScrollView effScroll = new HorizontalScrollView(context);
        effScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout effRow = new LinearLayout(context);
        effRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] effChips = new TextView[XenongramQuoteRenderer.NICK_EFFECT_NAMES.length];
        for (int i = 0; i < effChips.length; i++) {
            final int idx = i;
            TextView chip = makeChip(context, XenongramQuoteRenderer.NICK_EFFECT_NAMES[i], i == 0);
            chip.setOnClickListener(v -> {
                effectIdx[0] = idx;
                for (int j = 0; j < effChips.length; j++) styleChip(effChips[j], j == idx);
                rerender.run();
            });
            effChips[i] = chip;
            effRow.addView(chip, makeChipLp());
        }
        effScroll.addView(effRow);
        root.addView(effScroll);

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
            TextView sendStickerBtn = makeBtn(context, "Отправить стикером в чат (WebP)", true);
            sendStickerBtn.setOnClickListener(v -> {
                if (currentBmp[0] == null) return;
                File out = XenongramQuoteRenderer.saveWebpSticker(currentBmp[0], "quote");
                if (out == null) {
                    Toast.makeText(context, "Ошибка сохранения цитаты", Toast.LENGTH_SHORT).show();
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
                Toast.makeText(context, "Цитата отправлена", Toast.LENGTH_SHORT).show();
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(sendStickerBtn, makeBtnLp());

            TextView sendPhotoBtn = makeBtn(context, "Отправить картинкой (PNG)", false);
            sendPhotoBtn.setOnClickListener(v -> {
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
                Toast.makeText(context, "Отправлено как фото", Toast.LENGTH_SHORT).show();
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(sendPhotoBtn, makeBtnLp());
        } else {
            TextView saveBtn = makeBtn(context, "Сохранить PNG в папку Xenongram", true);
            saveBtn.setOnClickListener(v -> {
                if (currentBmp[0] == null) return;
                File out = XenongramQuoteRenderer.savePngImage(currentBmp[0], "quote");
                Toast.makeText(context, out != null ? ("Сохранено: " + out.getName()) : "Ошибка", Toast.LENGTH_SHORT).show();
            });
            root.addView(saveBtn, makeBtnLp());
        }

        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheetHolder[0] = sheet;
        sheet.show();
    }

    private static TextView makeLabel(Context c, String t) {
        TextView tv = new TextView(c);
        tv.setText(t);
        tv.setTextColor(0xCCFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        tv.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(4));
        return tv;
    }

    private static EditText makeInput(Context c, String hint, String value, boolean multi) {
        EditText et = new EditText(c);
        et.setHint(hint);
        et.setText(value);
        et.setHintTextColor(0x66FFFFFF);
        et.setTextColor(Color.WHITE);
        et.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        et.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x38FFFFFF, false));
        int p = AndroidUtilities.dp(10);
        et.setPadding(p, AndroidUtilities.dp(8), p, AndroidUtilities.dp(8));
        if (multi) {
            et.setMinLines(2);
            et.setMaxLines(4);
        } else {
            et.setSingleLine(true);
        }
        return et;
    }

    private static TextView makeChip(Context c, String text, boolean active) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        tv.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(7), AndroidUtilities.dp(12), AndroidUtilities.dp(7));
        styleChip(tv, active);
        return tv;
    }

    private static void styleChip(TextView tv, boolean active) {
        tv.setTextColor(active ? Color.WHITE : 0xAAFFFFFF);
        tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setBackground(active
                ? XenongramTheme.createAccentPillDrawable(14)
                : XenongramTheme.createGlassCardDrawable(14, 0x33FFFFFF, false));
    }

    private static LinearLayout.LayoutParams makeChipLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, AndroidUtilities.dp(6), 0);
        return lp;
    }

    private static LinearLayout.LayoutParams makeInputLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
        return lp;
    }

    private static TextView makeBtn(Context c, String text, boolean primary) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(11), AndroidUtilities.dp(14), AndroidUtilities.dp(11));
        tv.setBackground(primary
                ? XenongramTheme.createAccentPillDrawable(14)
                : XenongramTheme.createGlassCardDrawable(14, 0x44FFFFFF, false));
        return tv;
    }

    private static LinearLayout.LayoutParams makeBtnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(2));
        return lp;
    }
}
