package org.xenongram;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BottomSheet;

/**
 * Xenongram Local Profile Liquid Glass BottomSheet.
 * Configures per-user local overrides (Name, Bio, SCAM/FAKE with exact official warning
 * in Bio, Frozen/Deleted, Verified, Premium, +888, Organization, NFT Gift).
 * Clean grouped glass cards, native Telegram animated Switches, zero emojis.
 */
public final class XenongramProfileDialog {

    private XenongramProfileDialog() {}

    public static void show(Context context, int currentAccount, long userId, Runnable onApplied) {
        if (context == null || userId == 0) return;

        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(userId);
        XenongramProfileStore.ProfileOverride existing = XenongramProfileStore.get(userId);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        // 2-column Name / Last Name
        LinearLayout nameRow = new LinearLayout(context);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText firstEt = XenongramUi.createGlassInput(context, "Имя",
                existing != null && existing.firstName != null ? existing.firstName : "", false);
        EditText lastEt = XenongramUi.createGlassInput(context, "Фамилия",
                existing != null && existing.lastName != null ? existing.lastName : "", false);
        nameRow.addView(firstEt, halfLp(true));
        nameRow.addView(lastEt, halfLp(false));
        root.addView(nameRow);

        // Bio
        EditText bioEt = XenongramUi.createGlassInput(context, "О себе",
                existing != null && existing.about != null ? existing.about : "", true);
        root.addView(bioEt, topLp(8));

        // 2-column +888 / Organization
        LinearLayout metaRow = new LinearLayout(context);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        EditText phoneEt = XenongramUi.createGlassInput(context, "Номер +888",
                existing != null && existing.anonymousPhone != null ? existing.anonymousPhone : "", false);
        EditText orgEt = XenongramUi.createGlassInput(context, "Организация",
                existing != null && existing.botVerifyOrg != null ? existing.botVerifyOrg : "", false);
        metaRow.addView(phoneEt, halfLp(true));
        metaRow.addView(orgEt, halfLp(false));
        root.addView(metaRow, topLp(8));

        // Optional local NFT Gift
        EditText giftTitleEt = XenongramUi.createGlassInput(context, "NFT-подарок (Plush Pepe #77)", "", false);
        root.addView(giftTitleEt, topLp(8));

        // Grouped Glass Card with 6 native animated Telegram Switches (zero emojis!)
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
                context, "Верификация", existing != null && Boolean.TRUE.equals(existing.verified), null);
        XenongramUi.GlassSwitchRow swPremium = new XenongramUi.GlassSwitchRow(
                context, "Telegram Premium", existing != null && Boolean.TRUE.equals(existing.premium), null);
        XenongramUi.GlassSwitchRow swFrozen = new XenongramUi.GlassSwitchRow(
                context, "Заморожен", existing != null && Boolean.TRUE.equals(existing.frozen), null);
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

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        // Side-by-side Reset (Danger Glass) + Apply (Primary Crystal) buttons
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        XenongramUi.GlassButton resetBtn = new XenongramUi.GlassButton(
                context, "Сбросить", XenongramUi.GlassButton.STYLE_DANGER, R.drawable.msg_delete);
        resetBtn.setOnClickListener(v -> {
            XenongramProfileStore.reset(userId);
            AccountInstance.getInstance(currentAccount).getNotificationCenter()
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            if (onApplied != null) onApplied.run();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });

        XenongramUi.GlassButton saveBtn = new XenongramUi.GlassButton(
                context, "Применить", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_check_s);
        saveBtn.setOnClickListener(v -> {
            XenongramProfileStore.ProfileOverride ov = existing != null ? existing : new XenongramProfileStore.ProfileOverride();
            ov.userId = userId;
            String fn = firstEt.getText().toString().trim();
            String ln = lastEt.getText().toString().trim();
            String bio = bioEt.getText().toString().trim();
            String ph = phoneEt.getText().toString().trim();
            String org = orgEt.getText().toString().trim();

            ov.firstName = fn.isEmpty() ? null : fn;
            ov.lastName = ln.isEmpty() ? null : ln;
            ov.about = bio.isEmpty() ? null : bio;
            ov.anonymousPhone = ph.isEmpty() ? null : ph;
            ov.botVerifyOrg = org.isEmpty() ? null : org;

            ov.scam = swScam.isChecked() ? Boolean.TRUE : null;
            ov.fake = swFake.isChecked() ? Boolean.TRUE : null;
            ov.verified = swVerified.isChecked() ? Boolean.TRUE : null;
            ov.premium = swPremium.isChecked() ? Boolean.TRUE : null;
            ov.frozen = swFrozen.isChecked() ? Boolean.TRUE : null;
            ov.deleted = swDeleted.isChecked() ? Boolean.TRUE : null;

            String giftRaw = giftTitleEt.getText().toString().trim();
            if (!giftRaw.isEmpty()) {
                XenongramProfileStore.CustomGiftItem g = new XenongramProfileStore.CustomGiftItem();
                if (giftRaw.contains("#")) {
                    String[] p = giftRaw.split("#", 2);
                    g.title = p[0].trim();
                    try {
                        g.number = Integer.parseInt(p[1].replaceAll("[^0-9]", ""));
                    } catch (Throwable ignored) {
                        g.number = 1;
                    }
                } else {
                    g.title = giftRaw;
                    g.number = ov.customGifts.size() + 1;
                }
                g.slug = g.title.replace(" ", "") + "-" + g.number;
                ov.customGifts.add(g);
            }

            XenongramProfileStore.put(ov);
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
