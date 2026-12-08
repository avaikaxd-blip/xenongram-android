package org.xenongram;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BottomSheet;

/**
 * Xenongram Local Profile Studio Dialog for Android.
 * Configures per-user local overrides: Name, Bio, SCAM/FAKE (with exact official warning
 * auto-added to Bio), Frozen/Deleted account, Verified/Premium/Bot-Verify organization,
 * +888 Anonymous Number, NFT Usernames, and custom NFT Gifts.
 */
public final class XenongramProfileDialog {

    private XenongramProfileDialog() {}

    public static void show(Context context, int currentAccount, long userId, Runnable onApplied) {
        if (context == null || userId == 0) return;

        TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(userId);
        XenongramProfileStore.ProfileOverride existing = XenongramProfileStore.get(userId);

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
        title.setText("Xenongram · Студия профиля");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(context);
        sub.setText("Локальные подмены для ID " + userId + " (видны только вам, сохраняются на диск)");
        sub.setTextColor(0xAAFFFFFF);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        sub.setPadding(0, AndroidUtilities.dp(3), 0, AndroidUtilities.dp(10));
        root.addView(sub);

        EditText firstEt = addField(context, root, "Имя (пусто = не менять):",
                existing != null && existing.firstName != null ? existing.firstName : "", false);
        EditText lastEt = addField(context, root, "Фамилия:",
                existing != null && existing.lastName != null ? existing.lastName : "", false);
        EditText bioEt = addField(context, root, "Описание (Био):",
                existing != null && existing.about != null ? existing.about : "", true);
        EditText phoneEt = addField(context, root, "Анонимный номер (+888 ...):",
                existing != null && existing.anonymousPhone != null ? existing.anonymousPhone : "", false);
        EditText orgEt = addField(context, root, "Организация верификации (напр. Hold / Telegram):",
                existing != null && existing.botVerifyOrg != null ? existing.botVerifyOrg : "", false);

        TextView badgesLbl = new TextView(context);
        badgesLbl.setText("Метки и состояние аккаунта:");
        badgesLbl.setTextColor(XenongramTheme.brightAccent());
        badgesLbl.setTypeface(Typeface.DEFAULT_BOLD);
        badgesLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        badgesLbl.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(4));
        root.addView(badgesLbl);

        CheckBox cbScam = addCheck(context, root, "Метка SCAM (+ официальное предупреждение в Био)",
                existing != null && Boolean.TRUE.equals(existing.scam));
        CheckBox cbFake = addCheck(context, root, "Метка FAKE (+ официальное предупреждение в Био)",
                existing != null && Boolean.TRUE.equals(existing.fake));
        CheckBox cbVerified = addCheck(context, root, "Официальная галочка верификации (Verified)",
                existing != null && Boolean.TRUE.equals(existing.verified));
        CheckBox cbPremium = addCheck(context, root, "Звезда Telegram Premium",
                existing != null && Boolean.TRUE.equals(existing.premium));
        CheckBox cbFrozen = addCheck(context, root, "❄️ Замороженный аккаунт (Frozen)",
                existing != null && Boolean.TRUE.equals(existing.frozen));
        CheckBox cbDeleted = addCheck(context, root, "👻 Удалённый аккаунт (Deleted Account)",
                existing != null && Boolean.TRUE.equals(existing.deleted));

        cbScam.setOnCheckedChangeListener((b, ch) -> { if (ch) cbFake.setChecked(false); });
        cbFake.setOnCheckedChangeListener((b, ch) -> { if (ch) cbScam.setChecked(false); });

        EditText giftTitleEt = addField(context, root, "Добавить локальный NFT подарок (название, напр. Plush Pepe #77):", "", false);

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        TextView saveBtn = makeBtn(context, "Применить изменения", true);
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

            ov.scam = cbScam.isChecked() ? Boolean.TRUE : null;
            ov.fake = cbFake.isChecked() ? Boolean.TRUE : null;
            ov.verified = cbVerified.isChecked() ? Boolean.TRUE : null;
            ov.premium = cbPremium.isChecked() ? Boolean.TRUE : null;
            ov.frozen = cbFrozen.isChecked() ? Boolean.TRUE : null;
            ov.deleted = cbDeleted.isChecked() ? Boolean.TRUE : null;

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
            if (onApplied != null) {
                onApplied.run();
            }
            Toast.makeText(context, "Профиль обновлён локально", Toast.LENGTH_SHORT).show();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        root.addView(saveBtn, makeBtnLp());

        TextView resetBtn = makeBtn(context, "Сбросить все подмены профиля", false);
        resetBtn.setTextColor(0xFFFF7A85);
        resetBtn.setOnClickListener(v -> {
            XenongramProfileStore.reset(userId);
            AccountInstance.getInstance(currentAccount).getNotificationCenter()
                    .postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_ALL);
            if (onApplied != null) {
                onApplied.run();
            }
            Toast.makeText(context, "Подмены профиля сброшены", Toast.LENGTH_SHORT).show();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        root.addView(resetBtn, makeBtnLp());

        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheetHolder[0] = sheet;
        sheet.show();
    }

    private static EditText addField(Context c, LinearLayout root, String label, String initial, boolean multi) {
        TextView tv = new TextView(c);
        tv.setText(label);
        tv.setTextColor(0xCCFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        tv.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(3));
        root.addView(tv);

        EditText et = new EditText(c);
        et.setText(initial);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(0x66FFFFFF);
        et.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        et.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x38FFFFFF, false));
        int p = AndroidUtilities.dp(10);
        et.setPadding(p, AndroidUtilities.dp(8), p, AndroidUtilities.dp(8));
        if (multi) {
            et.setMinLines(2);
            et.setMaxLines(5);
            et.setGravity(Gravity.TOP | Gravity.START);
        } else {
            et.setSingleLine(true);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(2), 0, AndroidUtilities.dp(2));
        root.addView(et, lp);
        return et;
    }

    private static CheckBox addCheck(Context c, LinearLayout root, String text, boolean checked) {
        CheckBox cb = new CheckBox(c);
        cb.setText(text);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        root.addView(cb);
        return cb;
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
