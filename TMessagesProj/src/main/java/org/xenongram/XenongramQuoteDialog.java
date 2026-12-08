package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Components.AvatarDrawable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Xenongram Quote Studio Liquid Glass BottomSheet — 100% Desktop v7 Parity.
 *
 * - Live 20 FPS animated preview for Гейский, Огонь, Неон, Золото, RGB Свечение, and Мультицвет
 * - All 7 Desktop builtin styles + persistent Custom Styles + "Фон в Paint" editor
 * - All 4 Desktop NickEffect modes (По стилю / Один цвет / RGB Свечение / Мультицвет)
 * - Multi-message chained quotes (+ Добавить реплику)
 * - Real peer userpic extraction + 4 Avatar modes (Оригинал / Инициалы / В Paint / Скрыть)
 * - Both Reply Author & Reply Text inputs + Reply-to-original switch
 * - Zero emojis, focusable IME inputs, strict rounded outline clipping.
 */
public final class XenongramQuoteDialog {

    private static final int[] COLOR_SWATCHES = new int[] {
            0xFFFF244C, 0xFF2DAEE0, 0xFFA855F7, 0xFF10B981,
            0xFFFACC15, 0xFFFF7A00, 0xFFF43F5E, 0xFFFFFFFF
    };

    private XenongramQuoteDialog() {}

    /**
     * Extracts a real cached user/chat avatar Bitmap from Telegram's local FileLoader cache if downloaded.
     */
    @Nullable
    public static Bitmap loadPeerAvatarBitmap(int currentAccount, long peerId) {
        try {
            MessagesController mc = MessagesController.getInstance(currentAccount);
            FileLoader fl = FileLoader.getInstance(currentAccount);
            if (DialogObject.isUserDialog(peerId)) {
                TLRPC.User u = mc.getUser(peerId);
                Bitmap custom = XenongramProfileStore.getCustomAvatar(peerId);
                if (custom != null && !custom.isRecycled()) {
                    return custom;
                }
                if (u != null && u.photo != null && u.photo.photo_small != null) {
                    File f = fl.getPathToAttach(u.photo.photo_small, true);
                    if (f != null && f.exists()) {
                        return BitmapFactory.decodeFile(f.getAbsolutePath());
                    }
                }
            } else if (DialogObject.isChatDialog(peerId)) {
                TLRPC.Chat chat = mc.getChat(-peerId);
                if (chat != null && chat.photo != null && chat.photo.photo_small != null) {
                    File f = fl.getPathToAttach(chat.photo.photo_small, true);
                    if (f != null && f.exists()) {
                        return BitmapFactory.decodeFile(f.getAbsolutePath());
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static int resolvePeerAvatarColor(int currentAccount, long peerId) {
        try {
            MessagesController mc = MessagesController.getInstance(currentAccount);
            if (DialogObject.isUserDialog(peerId)) {
                TLRPC.User u = mc.getUser(peerId);
                if (u != null) {
                    return AvatarDrawable.getColorForId(u.id);
                }
            } else if (DialogObject.isChatDialog(peerId)) {
                TLRPC.Chat c = mc.getChat(-peerId);
                if (c != null) {
                    return AvatarDrawable.getColorForId(c.id);
                }
            }
        } catch (Throwable ignored) {}
        return XenongramTheme.accentColor();
    }

    public static void show(
            Context context,
            int currentAccount,
            long dialogId,
            String initialAuthor,
            String initialText,
            String initialReplyAuthor,
            String initialReplyText) {
        XenongramQuoteRenderer.QuoteEntry e = new XenongramQuoteRenderer.QuoteEntry();
        e.authorName = !TextUtils.isEmpty(initialAuthor) ? initialAuthor : "Xenongram";
        e.text = initialText != null ? initialText : "";
        e.replyAuthor = initialReplyAuthor != null ? initialReplyAuthor : "";
        e.replyText = initialReplyText != null ? initialReplyText : "";
        if (dialogId != 0) {
            e.avatar = loadPeerAvatarBitmap(currentAccount, dialogId);
            e.fallbackColor = resolvePeerAvatarColor(currentAccount, dialogId);
        }
        List<XenongramQuoteRenderer.QuoteEntry> single = new ArrayList<>(1);
        single.add(e);
        showEntries(context, currentAccount, dialogId, single, null);
    }

    public static void showEntries(
            Context context,
            int currentAccount,
            long dialogId,
            List<XenongramQuoteRenderer.QuoteEntry> initialEntries,
            @Nullable MessageObject replyTargetMsg) {
        if (context == null) return;

        final XenongramQuoteRenderer.QuoteSpec spec = new XenongramQuoteRenderer.QuoteSpec();
        if (initialEntries != null && !initialEntries.isEmpty()) {
            for (XenongramQuoteRenderer.QuoteEntry qe : initialEntries) {
                if (qe != null) spec.entries.add(qe.copy());
            }
        }
        if (spec.entries.isEmpty()) {
            XenongramQuoteRenderer.QuoteEntry def = new XenongramQuoteRenderer.QuoteEntry();
            def.authorName = "Xenongram";
            spec.entries.add(def);
        }

        final int[] activeEntryIdx = new int[] { 0 };
        final Bitmap[] latestBitmap = new Bitmap[1];
        final BottomSheet[] sheetHolder = new BottomSheet[1];
        final boolean[] syncingFields = new boolean[] { false };
        final Handler animHandler = new Handler(Looper.getMainLooper());
        final float[] animPhase = new float[] { 0f };
        final boolean[] sheetAlive = new boolean[] { true };

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        // 1. Framed Live Preview Card (with strict rounded outline clipping + live 20fps animation badge)
        final ImageView previewIv = new ImageView(context);
        previewIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewIv.setBackground(new XenongramUi.GlassSurfaceDrawable(XenongramUi.GlassSurfaceDrawable.TYPE_CARD, 18f, 0));
        XenongramUi.applyRoundOutline(previewIv, 18f);
        int pp = AndroidUtilities.dp(10);
        previewIv.setPadding(pp, pp, pp, pp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(186));
        root.addView(previewIv, plp);

        final TextView metaInfoTv = new TextView(context);
        metaInfoTv.setTextColor(0x90D6DEEE);
        metaInfoTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11.5f);
        metaInfoTv.setGravity(Gravity.END);
        metaInfoTv.setPadding(0, AndroidUtilities.dp(4), AndroidUtilities.dp(4), 0);
        root.addView(metaInfoTv);

        final Runnable renderStaticOrKickAnim = new Runnable() {
            final Runnable tick = new Runnable() {
                @Override
                public void run() {
                    if (!sheetAlive[0] || !XenongramQuoteRenderer.isAnimated(spec)) {
                        return;
                    }
                    animPhase[0] = (animPhase[0] + 0.025f) % 1.0f;
                    Bitmap bmp = XenongramQuoteRenderer.renderQuote(spec, animPhase[0]);
                    latestBitmap[0] = bmp;
                    previewIv.setImageBitmap(bmp);
                    animHandler.postDelayed(this, 50L);
                }
            };

            @Override
            public void run() {
                animHandler.removeCallbacks(tick);
                boolean animated = XenongramQuoteRenderer.isAnimated(spec);
                Bitmap bmp = XenongramQuoteRenderer.renderQuote(spec, animated ? animPhase[0] : 0f);
                latestBitmap[0] = bmp;
                previewIv.setImageBitmap(bmp);
                metaInfoTv.setText(bmp.getWidth() + "×" + bmp.getHeight()
                        + (animated ? " · Анимация 20 FPS" : " · Стикер WebP"));
                if (animated && sheetAlive[0]) {
                    animHandler.postDelayed(tick, 50L);
                }
            }
        };

        // 2. Quote Style Section (All 7 Desktop Builtin Styles + Custom Styles + Paint Background!)
        root.addView(XenongramUi.createSectionLabel(context, "Стиль квоты"));
        final LinearLayout styleContainer = new LinearLayout(context);
        styleContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(styleContainer, topLp(2));

        final Runnable rebuildStyleSelector = new Runnable() {
            @Override
            public void run() {
                styleContainer.removeAllViews();
                final List<XenongramQuoteRenderer.QuoteStyle> styles = XenongramQuoteRenderer.loadStyles();
                String[] names = new String[styles.size()];
                int sel = 0;
                for (int i = 0; i < styles.size(); i++) {
                    names[i] = styles.get(i).name;
                    if (styles.get(i).id.equals(spec.styleId)) {
                        sel = i;
                    }
                }
                XenongramUi.GlassSegmentedControl seg = new XenongramUi.GlassSegmentedControl(
                        context, names, null, sel, idx -> {
                    if (idx >= 0 && idx < styles.size()) {
                        spec.styleId = styles.get(idx).id;
                        spec.oneOffBackground = null;
                        renderStaticOrKickAnim.run();
                    }
                });
                styleContainer.addView(seg);
            }
        };
        rebuildStyleSelector.run();

        // Paint Background Row ("Фон в Paint" + "Сохранить стиль" when custom bg active)
        LinearLayout paintBgRow = new LinearLayout(context);
        paintBgRow.setOrientation(LinearLayout.HORIZONTAL);
        XenongramUi.GlassButton paintBgBtn = new XenongramUi.GlassButton(
                context, "Фон в Paint", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.photo_paint_brush);
        XenongramUi.GlassButton saveStyleBtn = new XenongramUi.GlassButton(
                context, "Сохранить стиль", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_check_s);
        saveStyleBtn.setVisibility(View.GONE);

        paintBgBtn.setOnClickListener(v -> XenongramPaintDialog.showForBitmap(
                context, "Фон цитаты", 210, spec.oneOffBackground, bmp -> {
                    spec.oneOffBackground = bmp;
                    saveStyleBtn.setVisibility(View.VISIBLE);
                    renderStaticOrKickAnim.run();
                }));

        saveStyleBtn.setOnClickListener(v -> {
            if (spec.oneOffBackground == null) return;
            int customCount = Math.max(1, XenongramQuoteRenderer.loadStyles().size() - 6);
            XenongramQuoteRenderer.QuoteStyle saved = XenongramQuoteRenderer.saveCustomStyle(
                    "Свой #" + customCount, spec.oneOffBackground);
            spec.styleId = saved.id;
            spec.oneOffBackground = null;
            saveStyleBtn.setVisibility(View.GONE);
            rebuildStyleSelector.run();
            renderStaticOrKickAnim.run();
            Toast.makeText(context, "Стиль сохранён", Toast.LENGTH_SHORT).show();
        });

        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        paintBgRow.addView(paintBgBtn, pblp);
        LinearLayout.LayoutParams sslp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sslp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
        paintBgRow.addView(saveStyleBtn, sslp);
        root.addView(paintBgRow, topLp(8));

        // 3. Nick Color & Animation Section (По стилю | Один цвет | RGB Свечение | Мультицвет)
        root.addView(XenongramUi.createSectionLabel(context, "Цвет и анимация ника"));

        final LinearLayout nickExtraBox = new LinearLayout(context);
        nickExtraBox.setOrientation(LinearLayout.VERTICAL);

        final LinearLayout solidOrbsRow = new LinearLayout(context);
        solidOrbsRow.setOrientation(LinearLayout.HORIZONTAL);
        solidOrbsRow.setGravity(Gravity.CENTER_VERTICAL);
        final XenongramUi.GlassColorOrb[] solidOrbs = new XenongramUi.GlassColorOrb[COLOR_SWATCHES.length];
        for (int i = 0; i < COLOR_SWATCHES.length; i++) {
            final int col = i == 0 ? XenongramTheme.accentColor() : COLOR_SWATCHES[i];
            final int idx = i;
            XenongramUi.GlassColorOrb orb = new XenongramUi.GlassColorOrb(context, col, i == 0);
            orb.setOnClickListener(v -> {
                spec.nameEffect.solidColor = col;
                spec.nameEffect.glowColor = col;
                for (int j = 0; j < solidOrbs.length; j++) {
                    if (solidOrbs[j] != null) solidOrbs[j].setOrbSelected(j == idx);
                }
                renderStaticOrKickAnim.run();
            });
            solidOrbs[i] = orb;
            solidOrbsRow.addView(orb, new LinearLayout.LayoutParams(0, AndroidUtilities.dp(34), 1f));
        }
        spec.nameEffect.solidColor = XenongramTheme.accentColor();
        spec.nameEffect.glowColor = XenongramTheme.accentColor();

        final LinearLayout rgbGlowBox = XenongramUi.createGlassCard(context, 10);
        XenongramUi.GlassSwitchRow swRgbCycle = new XenongramUi.GlassSwitchRow(
                context, "RGB-перелив всех цветов", true, checked -> {
            spec.nameEffect.rgbCycle = checked;
            solidOrbsRow.setVisibility((!checked && spec.nameEffect.mode == XenongramQuoteRenderer.NICK_MODE_RGB_GLOW)
                    ? View.VISIBLE : View.GONE);
            renderStaticOrKickAnim.run();
        });
        rgbGlowBox.addView(swRgbCycle);
        XenongramUi.GlassSlider glowIntSlider = new XenongramUi.GlassSlider(context, 25, 190, 100, (val, fin) -> {
            spec.nameEffect.glowIntensity = val / 100f;
            renderStaticOrKickAnim.run();
        });
        rgbGlowBox.addView(glowIntSlider);

        final XenongramUi.GlassSegmentedControl multiPatternSeg = new XenongramUi.GlassSegmentedControl(
                context, XenongramQuoteRenderer.MULTI_PATTERN_NAMES, null, 0, idx -> {
            spec.nameEffect.multiPattern = idx;
            renderStaticOrKickAnim.run();
        });

        Runnable updateNickExtraVisibility = () -> {
            int m = spec.nameEffect.mode;
            solidOrbsRow.setVisibility((m == XenongramQuoteRenderer.NICK_MODE_SOLID
                    || (m == XenongramQuoteRenderer.NICK_MODE_RGB_GLOW && !spec.nameEffect.rgbCycle))
                    ? View.VISIBLE : View.GONE);
            rgbGlowBox.setVisibility(m == XenongramQuoteRenderer.NICK_MODE_RGB_GLOW ? View.VISIBLE : View.GONE);
            multiPatternSeg.setVisibility(m == XenongramQuoteRenderer.NICK_MODE_MULTICOLOR ? View.VISIBLE : View.GONE);
        };

        XenongramUi.GlassSegmentedControl nickModeSeg = new XenongramUi.GlassSegmentedControl(
                context, XenongramQuoteRenderer.NICK_MODE_NAMES, null, 0, idx -> {
            spec.nameEffect.mode = idx;
            updateNickExtraVisibility.run();
            renderStaticOrKickAnim.run();
        });
        root.addView(nickModeSeg, topLp(2));
        nickExtraBox.addView(solidOrbsRow, topLp(8));
        nickExtraBox.addView(rgbGlowBox, topLp(8));
        nickExtraBox.addView(multiPatternSeg, topLp(8));
        root.addView(nickExtraBox);
        updateNickExtraVisibility.run();

        // 4. Multi-Message Chain Selector & Entry Fields (Автор, Текст, Аватар, Ответ)
        root.addView(XenongramUi.createSectionLabel(context, "Цепочка и текст"));
        final LinearLayout chainBar = new LinearLayout(context);
        chainBar.setOrientation(LinearLayout.HORIZONTAL);
        chainBar.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(chainBar, topLp(2));

        final EditText authorEt = XenongramUi.createGlassInput(context, "Автор сообщения", "", false);
        final EditText textEt = XenongramUi.createGlassInput(context, "Текст цитаты", "", true);
        final EditText replyAuthorEt = XenongramUi.createGlassInput(context, "Автор ответа (необязательно)", "", false);
        final EditText replyTextEt = XenongramUi.createGlassInput(context, "Текст ответа (необязательно)", "", false);

        final XenongramUi.GlassSegmentedControl avatarModeSeg = new XenongramUi.GlassSegmentedControl(
                context,
                new String[] { "Оригинал", "Инициалы", "В Paint", "Скрыть" },
                null,
                0,
                idx -> {
                    if (syncingFields[0]) return;
                    final XenongramQuoteRenderer.QuoteEntry cur = spec.entries.get(activeEntryIdx[0]);
                    if (idx == 2) {
                        XenongramPaintDialog.showForBitmap(context, "Аватар 1:1", 260, cur.avatar, bmp -> {
                            cur.avatar = bmp;
                            cur.avatarMode = XenongramQuoteRenderer.AVATAR_ORIGINAL_OR_CUSTOM;
                            renderStaticOrKickAnim.run();
                        });
                    } else if (idx == 1) {
                        cur.avatarMode = XenongramQuoteRenderer.AVATAR_INITIALS;
                        renderStaticOrKickAnim.run();
                    } else if (idx == 3) {
                        cur.avatarMode = XenongramQuoteRenderer.AVATAR_HIDDEN;
                        renderStaticOrKickAnim.run();
                    } else {
                        cur.avatarMode = XenongramQuoteRenderer.AVATAR_ORIGINAL_OR_CUSTOM;
                        renderStaticOrKickAnim.run();
                    }
                });

        final Runnable loadActiveEntryIntoFields = () -> {
            syncingFields[0] = true;
            XenongramQuoteRenderer.QuoteEntry cur = spec.entries.get(activeEntryIdx[0]);
            authorEt.setText(cur.authorName != null ? cur.authorName : "");
            textEt.setText(cur.text != null ? cur.text : "");
            replyAuthorEt.setText(cur.replyAuthor != null ? cur.replyAuthor : "");
            replyTextEt.setText(cur.replyText != null ? cur.replyText : "");
            int avIdx = cur.avatarMode == XenongramQuoteRenderer.AVATAR_INITIALS ? 1
                    : (cur.avatarMode == XenongramQuoteRenderer.AVATAR_HIDDEN ? 3 : 0);
            avatarModeSeg.setSelectedIndex(avIdx);
            syncingFields[0] = false;
        };

        final Runnable rebuildChainBar = new Runnable() {
            @Override
            public void run() {
                chainBar.removeAllViews();
                int count = spec.entries.size();
                String[] labels = new String[count];
                for (int i = 0; i < count; i++) {
                    labels[i] = "#" + (i + 1);
                }
                XenongramUi.GlassSegmentedControl entrySeg = new XenongramUi.GlassSegmentedControl(
                        context, labels, null, activeEntryIdx[0], idx -> {
                    activeEntryIdx[0] = idx;
                    loadActiveEntryIntoFields.run();
                });
                chainBar.addView(entrySeg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                XenongramUi.GlassIconPill addEntryPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_add, "Добавить реплику");
                addEntryPill.setOnClickListener(v -> {
                    if (spec.entries.size() >= 6) {
                        Toast.makeText(context, "Максимум 6 реплик в одной квоте", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    XenongramQuoteRenderer.QuoteEntry prev = spec.entries.get(spec.entries.size() - 1);
                    XenongramQuoteRenderer.QuoteEntry next = new XenongramQuoteRenderer.QuoteEntry();
                    next.authorName = prev.authorName;
                    next.avatar = prev.avatar;
                    next.fallbackColor = prev.fallbackColor;
                    next.text = "";
                    spec.entries.add(next);
                    activeEntryIdx[0] = spec.entries.size() - 1;
                    run();
                    loadActiveEntryIntoFields.run();
                    renderStaticOrKickAnim.run();
                });
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(AndroidUtilities.dp(35), AndroidUtilities.dp(35));
                alp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
                chainBar.addView(addEntryPill, alp);

                if (count > 1) {
                    XenongramUi.GlassIconPill delEntryPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_close, "Удалить реплику");
                    delEntryPill.setOnClickListener(v -> {
                        if (spec.entries.size() <= 1) return;
                        spec.entries.remove(activeEntryIdx[0]);
                        activeEntryIdx[0] = Math.max(0, Math.min(activeEntryIdx[0], spec.entries.size() - 1));
                        run();
                        loadActiveEntryIntoFields.run();
                        renderStaticOrKickAnim.run();
                    });
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(AndroidUtilities.dp(35), AndroidUtilities.dp(35));
                    dlp.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
                    chainBar.addView(delEntryPill, dlp);
                }
            }
        };

        root.addView(authorEt, topLp(8));
        root.addView(textEt, topLp(8));
        root.addView(XenongramUi.createSectionLabel(context, "Аватар автора"));
        root.addView(avatarModeSeg, topLp(2));

        LinearLayout replyRow = new LinearLayout(context);
        replyRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        raLp.setMargins(0, 0, AndroidUtilities.dp(4), 0);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f);
        rtLp.setMargins(AndroidUtilities.dp(4), 0, 0, 0);
        replyRow.addView(replyAuthorEt, raLp);
        replyRow.addView(replyTextEt, rtLp);
        root.addView(replyRow, topLp(8));

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (syncingFields[0]) return;
                XenongramQuoteRenderer.QuoteEntry cur = spec.entries.get(activeEntryIdx[0]);
                cur.authorName = authorEt.getText().toString();
                cur.text = textEt.getText().toString();
                cur.replyAuthor = replyAuthorEt.getText().toString();
                cur.replyText = replyTextEt.getText().toString();
                renderStaticOrKickAnim.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        authorEt.addTextChangedListener(watcher);
        textEt.addTextChangedListener(watcher);
        replyAuthorEt.addTextChangedListener(watcher);
        replyTextEt.addTextChangedListener(watcher);

        rebuildChainBar.run();
        loadActiveEntryIntoFields.run();
        renderStaticOrKickAnim.run();

        final XenongramUi.GlassSwitchRow swReplyOrig;
        if (dialogId != 0 && replyTargetMsg != null) {
            LinearLayout replyCard = XenongramUi.createGlassCard(context, 0);
            swReplyOrig = new XenongramUi.GlassSwitchRow(context, "Ответить на исходное сообщение", false, null);
            replyCard.addView(swReplyOrig);
            root.addView(replyCard, topLp(10));
        } else {
            swReplyOrig = null;
        }

        // 5. Footer Send / Export Actions
        if (dialogId != 0) {
            LinearLayout btnRow = new LinearLayout(context);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            XenongramUi.GlassButton photoBtn = new XenongramUi.GlassButton(
                    context, "Картинка", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_photos);
            photoBtn.setOnClickListener(v -> {
                Bitmap export = latestBitmap[0] != null ? latestBitmap[0] : XenongramQuoteRenderer.renderQuote(spec, 0f);
                File out = XenongramQuoteRenderer.savePngImage(export, "quote");
                if (out == null) return;
                MessageObject rep = (swReplyOrig != null && swReplyOrig.isChecked()) ? replyTargetMsg : null;
                SendMessagesHelper.prepareSendingPhoto(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(), null, dialogId,
                        rep, null, null, null, null, null, null,
                        0, null, true, 0, 0, null);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });

            XenongramUi.GlassButton stickerBtn = new XenongramUi.GlassButton(
                    context, "Стикер", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_sticker);
            stickerBtn.setOnClickListener(v -> {
                Bitmap export = latestBitmap[0] != null ? latestBitmap[0] : XenongramQuoteRenderer.renderQuote(spec, 0f);
                File out = XenongramQuoteRenderer.saveWebpSticker(export, "quote");
                if (out == null) {
                    Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show();
                    return;
                }
                MessageObject rep = (swReplyOrig != null && swReplyOrig.isChecked()) ? replyTargetMsg : null;
                SendMessagesHelper.prepareSendingDocument(
                        AccountInstance.getInstance(currentAccount),
                        out.getAbsolutePath(), out.getAbsolutePath(),
                        null, null, "image/webp", dialogId,
                        rep, null, null, null, null,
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
                Bitmap export = latestBitmap[0] != null ? latestBitmap[0] : XenongramQuoteRenderer.renderQuote(spec, 0f);
                File out = XenongramQuoteRenderer.savePngImage(export, "quote");
                Toast.makeText(context, out != null ? ("Сохранено: " + out.getName()) : "Ошибка", Toast.LENGTH_SHORT).show();
            });
            root.addView(saveBtn, topLp(14));
        }

        BottomSheet sheet = XenongramUi.showGlassSheet(context, "Цитата", null, root, true);
        sheet.setOnDismissListener(d -> {
            sheetAlive[0] = false;
            animHandler.removeCallbacksAndMessages(null);
        });
        sheetHolder[0] = sheet;
    }

    private static LinearLayout.LayoutParams topLp(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(dp), 0, 0);
        return lp;
    }
}
