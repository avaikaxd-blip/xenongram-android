package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BottomSheet;

import java.util.ArrayList;
import java.util.List;

/**
 * Xenongram Local Profile Studio Liquid Glass BottomSheet — Desktop v7 Parity.
 *
 * - Name / Last Name / Bio
 * - Anonymous +888 Phone + 1-click "Случайный +888" generator
 * - Collectible NFT @usernames list ("@handle1, @handle2" -> "Также: @...")
 * - Custom Avatar via 1:1 Paint Studio + Reset Avatar
 * - Official Telegram / Organization Verification quick-presets
 * - SCAM / FAKE mutual exclusion, Verified, Premium, Deleted Account,
 *   and Frozen Account with configurable 1..90 Appeal Days slider
 * - Removable Local Collectible NFT Gifts list.
 * Zero emojis, focusable IME inputs, strict rounded outline clipping.
 */
public final class XenongramProfileDialog {

    private XenongramProfileDialog() {}

    public static void show(Context context, int currentAccount, long userId, Runnable onApplied) {
        if (context == null || userId == 0) return;

        final TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(userId);
        final XenongramProfileStore.ProfileOverride existing = XenongramProfileStore.get(userId);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        // 1. Name / Last Name
        LinearLayout nameRow = new LinearLayout(context);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText firstEt = XenongramUi.createGlassInput(context, "Имя",
                existing != null && existing.firstName != null ? existing.firstName : "", false);
        final EditText lastEt = XenongramUi.createGlassInput(context, "Фамилия",
                existing != null && existing.lastName != null ? existing.lastName : "", false);
        nameRow.addView(firstEt, halfLp(true));
        nameRow.addView(lastEt, halfLp(false));
        root.addView(nameRow);

        // 2. Bio
        final EditText bioEt = XenongramUi.createGlassInput(context, "О себе",
                existing != null && existing.about != null ? existing.about : "", true);
        root.addView(bioEt, topLp(8));

        // 3. Anonymous +888 Phone + 1-click Random +888 Generator
        LinearLayout phoneRow = new LinearLayout(context);
        phoneRow.setOrientation(LinearLayout.HORIZONTAL);
        phoneRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText phoneEt = XenongramUi.createGlassInput(context, "Номер +888",
                existing != null && existing.anonymousPhone != null ? existing.anonymousPhone : "", false);
        XenongramUi.GlassButton rnd888Btn = new XenongramUi.GlassButton(
                context, "Случайный +888", XenongramUi.GlassButton.STYLE_GLASS);
        rnd888Btn.setMinimumHeight(AndroidUtilities.dp(42));
        rnd888Btn.setOnClickListener(v -> phoneEt.setText(XenongramProfileStore.generateRandom888Phone()));
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f);
        phLp.setMargins(0, 0, AndroidUtilities.dp(6), 0);
        LinearLayout.LayoutParams rndLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        phoneRow.addView(phoneEt, phLp);
        phoneRow.addView(rnd888Btn, rndLp);
        root.addView(phoneRow, topLp(8));

        // 4. Collectible NFT @usernames list
        final EditText nftHandlesEt = XenongramUi.createGlassInput(
                context,
                "Коллекционные @юзернеймы (@vip, @ton)",
                existing != null && existing.nftUsernames != null ? existing.nftUsernames : "",
                false);
        root.addView(nftHandlesEt, topLp(8));

        // 5. Custom Avatar in Paint Studio
        final Bitmap[] stagedAvatar = new Bitmap[] { null };
        final boolean[] clearAvatarRequested = new boolean[] { false };
        LinearLayout avRow = new LinearLayout(context);
        avRow.setOrientation(LinearLayout.HORIZONTAL);
        XenongramUi.GlassButton paintAvBtn = new XenongramUi.GlassButton(
                context, "Аватар в Paint", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.photo_paint_brush);
        XenongramUi.GlassButton resetAvBtn = new XenongramUi.GlassButton(
                context, "Сбросить фото", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_close);
        boolean hasSavedAv = existing != null && !TextUtils.isEmpty(existing.customAvatarPath);
        resetAvBtn.setVisibility(hasSavedAv ? View.VISIBLE : View.GONE);

        paintAvBtn.setOnClickListener(v -> XenongramPaintDialog.showForBitmap(
                context, "Аватар профиля 1:1", 260, XenongramProfileStore.getCustomAvatar(userId), bmp -> {
                    stagedAvatar[0] = bmp;
                    clearAvatarRequested[0] = false;
                    resetAvBtn.setVisibility(View.VISIBLE);
                    Toast.makeText(context, "Аватар готов — нажмите Применить", Toast.LENGTH_SHORT).show();
                }));
        resetAvBtn.setOnClickListener(v -> {
            stagedAvatar[0] = null;
            clearAvatarRequested[0] = true;
            resetAvBtn.setVisibility(View.GONE);
        });
        avRow.addView(paintAvBtn, halfLp(true));
        avRow.addView(resetAvBtn, halfLp(false));
        root.addView(avRow, topLp(8));

        // 6. Official / Organization Verification Presets (Нет | Telegram | Организация)
        root.addView(XenongramUi.createSectionLabel(context, "Верификация организации"));
        String initOrgRaw = existing != null && existing.botVerifyOrg != null ? existing.botVerifyOrg : "";
        int initVerifyMode = TextUtils.isEmpty(initOrgRaw) ? 0
                : ("__telegram_official__".equals(initOrgRaw) ? 1 : 2);
        final int[] verifyMode = new int[] { initVerifyMode };
        final EditText orgEt = XenongramUi.createGlassInput(
                context,
                "Название организации (например Hold)",
                initVerifyMode == 2 ? initOrgRaw : "",
                false);
        orgEt.setVisibility(initVerifyMode == 2 ? View.VISIBLE : View.GONE);

        XenongramUi.GlassSegmentedControl verifySeg = new XenongramUi.GlassSegmentedControl(
                context,
                new String[] { "Нет", "Telegram Official", "Организация" },
                null,
                initVerifyMode,
                idx -> {
                    verifyMode[0] = idx;
                    orgEt.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
                });
        root.addView(verifySeg, topLp(2));
        root.addView(orgEt, topLp(8));

        // 7. Collectible NFT Gifts Builder + Removable List
        root.addView(XenongramUi.createSectionLabel(context, "Коллекционные NFT-подарки"));
        final List<XenongramProfileStore.CustomGiftItem> workingGifts = new ArrayList<>();
        if (existing != null) {
            workingGifts.addAll(existing.customGifts);
        }
        final LinearLayout giftsListContainer = new LinearLayout(context);
        giftsListContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(giftsListContainer);

        final Runnable rebuildGiftsList = new Runnable() {
            @Override
            public void run() {
                giftsListContainer.removeAllViews();
                for (int i = 0; i < workingGifts.size(); i++) {
                    final int idx = i;
                    XenongramProfileStore.CustomGiftItem g = workingGifts.get(i);
                    LinearLayout chip = XenongramUi.createGlassCard(context, 9);
                    chip.setOrientation(LinearLayout.HORIZONTAL);
                    chip.setGravity(Gravity.CENTER_VERTICAL);
                    TextView gTv = new TextView(context);
                    gTv.setText(g.title + " #" + g.number);
                    gTv.setTextColor(0xF0F4F6FB);
                    gTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
                    chip.addView(gTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    XenongramUi.GlassIconPill delGift = new XenongramUi.GlassIconPill(context, R.drawable.msg_close, "Удалить подарок");
                    delGift.setOnClickListener(v -> {
                        workingGifts.remove(idx);
                        run();
                    });
                    chip.addView(delGift, new LinearLayout.LayoutParams(AndroidUtilities.dp(30), AndroidUtilities.dp(30)));
                    giftsListContainer.addView(chip, topLp(5));
                }
            }
        };
        rebuildGiftsList.run();

        LinearLayout giftAddRow = new LinearLayout(context);
        giftAddRow.setOrientation(LinearLayout.HORIZONTAL);
        giftAddRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText giftTitleEt = XenongramUi.createGlassInput(context, "NFT-подарок (Plush Pepe #77)", "", false);
        XenongramUi.GlassIconPill addGiftPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_add, "Добавить NFT");
        addGiftPill.setOnClickListener(v -> {
            String raw = giftTitleEt.getText().toString().trim();
            if (raw.isEmpty()) return;
            XenongramProfileStore.CustomGiftItem g = parseGiftInput(raw, workingGifts.size() + 1);
            workingGifts.add(g);
            giftTitleEt.setText("");
            rebuildGiftsList.run();
        });
        giftAddRow.addView(giftTitleEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams aglp = new LinearLayout.LayoutParams(AndroidUtilities.dp(38), AndroidUtilities.dp(38));
        aglp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
        giftAddRow.addView(addGiftPill, aglp);
        root.addView(giftAddRow, topLp(6));

        // 8. Grouped Glass Card with 6 Native Animated Telegram Switches + Freeze Appeal Days Slider
        LinearLayout togglesCard = XenongramUi.createGlassCard(context, 0);
        final XenongramUi.GlassSwitchRow[] swScamHolder = new XenongramUi.GlassSwitchRow[1];
        final XenongramUi.GlassSwitchRow[] swFakeHolder = new XenongramUi.GlassSwitchRow[1];

        XenongramUi.GlassSwitchRow swScam = new XenongramUi.GlassSwitchRow(
                context, "Метка SCAM", existing != null && Boolean.TRUE.equals(existing.scam),
                checked -> {
                    if (checked && swFakeHolder[0] != null) swFakeHolder[0].setChecked(false, false);
                });
        XenongramUi.GlassSwitchRow swFake = new XenongramUi.GlassSwitchRow(
                context, "Метка FAKE", existing != null && Boolean.TRUE.equals(existing.fake),
                checked -> {
                    if (checked && swScamHolder[0] != null) swScamHolder[0].setChecked(false, false);
                });
        swScamHolder[0] = swScam;
        swFakeHolder[0] = swFake;

        XenongramUi.GlassSwitchRow swVerified = new XenongramUi.GlassSwitchRow(
                context, "Синяя галочка", existing != null && Boolean.TRUE.equals(existing.verified), null);
        XenongramUi.GlassSwitchRow swPremium = new XenongramUi.GlassSwitchRow(
                context, "Telegram Premium", existing != null && Boolean.TRUE.equals(existing.premium), null);

        final int[] appealDays = new int[] { existing != null ? Math.max(1, Math.min(90, existing.freezeAppealDays)) : 30 };
        final LinearLayout freezeDaysBox = XenongramUi.createGlassCard(context, 12);
        final TextView freezeDaysLabel = new TextView(context);
        freezeDaysLabel.setText("Срок апелляции заморозки: " + appealDays[0] + " дн.");
        freezeDaysLabel.setTextColor(0xDCF4F6FB);
        freezeDaysLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        freezeDaysBox.addView(freezeDaysLabel);
        XenongramUi.GlassSlider freezeSlider = new XenongramUi.GlassSlider(context, 1, 90, appealDays[0], (val, fin) -> {
            appealDays[0] = val;
            freezeDaysLabel.setText("Срок апелляции заморозки: " + val + " дн.");
        });
        freezeDaysBox.addView(freezeSlider);
        boolean initFrozen = existing != null && Boolean.TRUE.equals(existing.frozen);
        freezeDaysBox.setVisibility(initFrozen ? View.VISIBLE : View.GONE);

        XenongramUi.GlassSwitchRow swFrozen = new XenongramUi.GlassSwitchRow(
                context, "Замороженный аккаунт", initFrozen,
                checked -> freezeDaysBox.setVisibility(checked ? View.VISIBLE : View.GONE));

        XenongramUi.GlassSwitchRow swDeleted = new XenongramUi.GlassSwitchRow(
                context, "Удалённый аккаунт", existing != null && Boolean.TRUE.equals(existing.deleted), null);

        XenongramUi.GlassSwitchRow[] rows = new XenongramUi.GlassSwitchRow[] {
                swScam, swFake, swVerified, swPremium, swFrozen, swDeleted
        };
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) togglesCard.addView(XenongramUi.createHairlineDivider(context));
            togglesCard.addView(rows[i]);
        }
        root.addView(togglesCard, topLp(12));
        root.addView(freezeDaysBox, topLp(8));

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        // 9. Side-by-side Reset + Apply buttons
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        XenongramUi.GlassButton resetBtn = new XenongramUi.GlassButton(
                context, "Сбросить", XenongramUi.GlassButton.STYLE_DANGER, R.drawable.msg_delete);
        resetBtn.setOnClickListener(v -> {
            XenongramProfileStore.reset(userId, user);
            AccountInstance.getInstance(currentAccount).getNotificationCenter()
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            if (onApplied != null) onApplied.run();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });

        XenongramUi.GlassButton saveBtn = new XenongramUi.GlassButton(
                context, "Применить", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_check_s);
        saveBtn.setOnClickListener(v -> {
            if (clearAvatarRequested[0]) {
                XenongramProfileStore.clearCustomAvatar(userId);
            }
            XenongramProfileStore.ProfileOverride ov = existing != null ? existing : new XenongramProfileStore.ProfileOverride();
            ov.userId = userId;
            String fn = firstEt.getText().toString().trim();
            String ln = lastEt.getText().toString().trim();
            String bio = bioEt.getText().toString().trim();
            String ph = phoneEt.getText().toString().trim();
            String handles = nftHandlesEt.getText().toString().trim();
            String org = orgEt.getText().toString().trim();

            ov.firstName = fn.isEmpty() ? null : fn;
            ov.lastName = ln.isEmpty() ? null : ln;
            ov.about = bio.isEmpty() ? null : bio;
            ov.anonymousPhone = ph.isEmpty() ? null : ph;
            ov.nftUsernames = handles.isEmpty() ? null : handles;

            if (verifyMode[0] == 1) {
                ov.botVerifyOrg = "__telegram_official__";
            } else if (verifyMode[0] == 2) {
                ov.botVerifyOrg = org.isEmpty() ? "Hold" : org;
            } else {
                ov.botVerifyOrg = null;
            }

            ov.scam = swScam.isChecked() ? Boolean.TRUE : null;
            ov.fake = swFake.isChecked() ? Boolean.TRUE : null;
            ov.verified = swVerified.isChecked() ? Boolean.TRUE : null;
            ov.premium = swPremium.isChecked() ? Boolean.TRUE : null;
            ov.frozen = swFrozen.isChecked() ? Boolean.TRUE : null;
            ov.freezeAppealDays = appealDays[0];
            ov.deleted = swDeleted.isChecked() ? Boolean.TRUE : null;

            String pendingGift = giftTitleEt.getText().toString().trim();
            if (!pendingGift.isEmpty()) {
                workingGifts.add(parseGiftInput(pendingGift, workingGifts.size() + 1));
            }
            ov.customGifts.clear();
            ov.customGifts.addAll(workingGifts);

            XenongramProfileStore.put(ov);
            if (stagedAvatar[0] != null) {
                XenongramProfileStore.saveCustomAvatar(userId, stagedAvatar[0]);
            }
            if (user != null) {
                XenongramProfileStore.applyToUser(user);
            }
            AccountInstance.getInstance(currentAccount).getNotificationCenter()
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            if (onApplied != null) onApplied.run();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });

        LinearLayout.LayoutParams lpReset = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lpReset.setMargins(0, 0, AndroidUtilities.dp(5), 0);
        LinearLayout.LayoutParams lpSave = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.45f);
        lpSave.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
        actions.addView(resetBtn, lpReset);
        actions.addView(saveBtn, lpSave);
        root.addView(actions, topLp(14));

        sheetHolder[0] = XenongramUi.showGlassSheet(
                context,
                "Локальный профиль",
                "ID " + userId,
                root,
                true);
    }

    private static XenongramProfileStore.CustomGiftItem parseGiftInput(String giftRaw, int fallbackNum) {
        XenongramProfileStore.CustomGiftItem g = new XenongramProfileStore.CustomGiftItem();
        if (giftRaw.contains("#")) {
            String[] p = giftRaw.split("#", 2);
            g.title = p[0].trim();
            try {
                g.number = Integer.parseInt(p[1].replaceAll("[^0-9]", ""));
            } catch (Throwable ignored) {
                g.number = fallbackNum;
            }
        } else {
            g.title = giftRaw;
            g.number = fallbackNum;
        }
        if (g.title.isEmpty()) g.title = "Plush Pepe";
        g.slug = g.title.replace(" ", "") + "-" + g.number;
        return g;
    }

    private static LinearLayout.LayoutParams halfLp(boolean left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(left ? 0 : AndroidUtilities.dp(4), 0, left ? AndroidUtilities.dp(4) : 0, 0);
        return lp;
    }

    private static LinearLayout.LayoutParams topLp(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(dp), 0, 0);
        return lp;
    }
}
