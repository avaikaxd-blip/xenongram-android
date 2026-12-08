package org.xenongram;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

/**
 * Xenongram Studio — Central control hub for Liquid Glass, Accent Color,
 * Rust Engine & RAM Optimizer, Manual TON Rent Checker, Local Profile Studio,
 * Quote Studio, and Paint Studio.
 */
public class XenongramStudioActivity extends BaseFragment {

    @Override
    public View createView(Context context) {
        XenongramNative.ensureLoaded();
        XenongramConfig.ensureLoaded();

        actionBar.setBackButtonImage(org.telegram.messenger.R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Xenongram Studio");
        actionBar.setBackgroundColor(0xFF0E0E17);
        actionBar.setTitleColor(Color.WHITE);
        actionBar.setItemsColor(Color.WHITE, false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(0xFF07070D);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(14), pad, AndroidUtilities.dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Hero status card
        LinearLayout hero = new LinearLayout(context);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(XenongramTheme.createGlassCardDrawable(18, XenongramTheme.withAlpha(XenongramTheme.brightAccent(), 150), true));
        int hp = AndroidUtilities.dp(16);
        hero.setPadding(hp, hp, hp, hp);

        TextView heroTitle = new TextView(context);
        heroTitle.setText("Xenongram Android · Liquid Glass");
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18.5f);
        heroTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hero.addView(heroTitle);

        TextView rustBadge = new TextView(context);
        boolean rustOk = XenongramNative.isLoaded();
        rustBadge.setText(rustOk
                ? "⚡ Rust Core v0.2 (arm64-v8a JNI): ACTIVE"
                : "⚙️ Engine: Java Fallback Mode");
        rustBadge.setTextColor(rustOk ? 0xFF4ADE80 : 0xFFFBBF24);
        rustBadge.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        rustBadge.setTypeface(Typeface.DEFAULT_BOLD);
        rustBadge.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(4));
        hero.addView(rustBadge);

        TextView ramTv = new TextView(context);
        ramTv.setText(XenongramRamOptimizer.formatMemorySummary());
        ramTv.setTextColor(0xDDFFFFFF);
        ramTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        hero.addView(ramTv);

        TextView trimBtn = makeButton(context, "🧹 Очистить RAM и кеш сейчас", false);
        trimBtn.setOnClickListener(v -> {
            long freedKb = XenongramRamOptimizer.trimNow(true);
            ramTv.setText(XenongramRamOptimizer.formatMemorySummary());
            Toast.makeText(context, "Память очищена (освобождено ~" + (freedKb / 1024L) + " МБ)", Toast.LENGTH_SHORT).show();
        });
        hero.addView(trimBtn, makeMarginLp(10));
        root.addView(hero);

        // 2. Liquid Glass & Accent Card
        LinearLayout glassCard = makeSectionCard(context, root, "✨ Liquid Glass и Акцент");

        CheckBox cbGlass = makeCheck(context, "Включить Liquid Glass (эффект стекла)", XenongramConfig.isLiquidGlassEnabled());
        cbGlass.setOnCheckedChangeListener((b, checked) -> {
            XenongramConfig.setLiquidGlassEnabled(checked);
            try {
                if (checked) {
                    LiteMode.setAllFlags(LiteMode.getValue() | LiteMode.FLAG_LIQUID_GLASS | LiteMode.FLAG_CHAT_BLUR);
                }
            } catch (Throwable ignored) {}
            Theme.applyPreviousTheme();
        });
        glassCard.addView(cbGlass);

        CheckBox cbBubbles = makeCheck(context, "Стеклянные блики и Fresnel-рамка на сообщениях", XenongramConfig.isGlassBubblesEnabled());
        cbBubbles.setOnCheckedChangeListener((b, checked) -> XenongramConfig.setGlassBubblesEnabled(checked));
        glassCard.addView(cbBubbles);

        TextView opLbl = new TextView(context);
        opLbl.setText("Прозрачность стекла: " + XenongramConfig.getGlassOpacityPercent() + "%");
        opLbl.setTextColor(0xCCFFFFFF);
        opLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        opLbl.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(4));
        glassCard.addView(opLbl);

        SeekBar opSeek = new SeekBar(context);
        opSeek.setMax(70); // 15..85
        opSeek.setProgress(XenongramConfig.getGlassOpacityPercent() - 15);
        opSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int val = 15 + progress;
                XenongramConfig.setGlassOpacityPercent(val);
                opLbl.setText("Прозрачность стекла: " + val + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        glassCard.addView(opSeek);

        TextView accLbl = new TextView(context);
        accLbl.setText("Цвет акцента:");
        accLbl.setTextColor(0xCCFFFFFF);
        accLbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        accLbl.setPadding(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(6));
        glassCard.addView(accLbl);

        HorizontalScrollView accScroll = new HorizontalScrollView(context);
        accScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout accRow = new LinearLayout(context);
        accRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < XenongramConfig.ACCENT_PRESETS.length; i++) {
            final int col = XenongramConfig.ACCENT_PRESETS[i];
            final String name = XenongramConfig.ACCENT_NAMES[i];
            TextView chip = new TextView(context);
            chip.setText("● " + name);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            chip.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(7), AndroidUtilities.dp(12), AndroidUtilities.dp(7));
            chip.setBackground(XenongramTheme.createGlassCardDrawable(14, col, false));
            chip.setOnClickListener(v -> {
                XenongramConfig.setAccentColor(col);
                hero.setBackground(XenongramTheme.createGlassCardDrawable(18, XenongramTheme.withAlpha(XenongramTheme.brightAccent(), 150), true));
                Toast.makeText(context, "Акцент: " + name, Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, AndroidUtilities.dp(6), 0);
            accRow.addView(chip, clp);
        }
        accScroll.addView(accRow);
        glassCard.addView(accScroll);

        // 3. Studios & Tools Card
        LinearLayout toolsCard = makeSectionCard(context, root, "🎨 Студии Xenongram");

        TextView selfProfileBtn = makeButton(context, "👤 Локальная студия моего профиля (SCAM/FAKE/Frozen/NFT)", true);
        selfProfileBtn.setOnClickListener(v -> {
            long selfId = UserConfig.getInstance(currentAccount).getClientUserId();
            XenongramProfileDialog.show(context, currentAccount, selfId, null);
        });
        toolsCard.addView(selfProfileBtn, makeMarginLp(6));

        TextView quoteBtn = makeButton(context, "💬 Quote Studio (генератор цитат)", false);
        quoteBtn.setOnClickListener(v ->
                XenongramQuoteDialog.show(context, currentAccount, 0, "Xenongram", "Привет из Xenongram Android!", "", ""));
        toolsCard.addView(quoteBtn, makeMarginLp(8));

        TextView paintBtn = makeButton(context, "🖌️ Paint Studio (рисовалка с Rust Undo)", false);
        paintBtn.setOnClickListener(v -> XenongramPaintDialog.show(context, currentAccount, 0));
        toolsCard.addView(paintBtn, makeMarginLp(8));

        TextView hintTv = new TextView(context);
        hintTv.setText("💡 Фейк СМС и шаблоны переписки открываются в любом чате через меню ⋮ (справа сверху) или долгим нажатием на сообщение.");
        hintTv.setTextColor(0x99FFFFFF);
        hintTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        hintTv.setPadding(0, AndroidUtilities.dp(8), 0, 0);
        toolsCard.addView(hintTv);

        // 4. TON Rent Checker Card (interactive + auto toggle)
        LinearLayout rentCard = makeSectionCard(context, root, "💎 Проверка аренды TON (+888 / @юзернейм / NFT)");

        CheckBox cbRent = makeCheck(context, "Автопроверка в карточках +888, @username и NFT-подарков", XenongramConfig.isRentCheckerEnabled());
        cbRent.setOnCheckedChangeListener((b, ch) -> XenongramConfig.setRentCheckerEnabled(ch));
        rentCard.addView(cbRent);

        EditText rentInput = new EditText(context);
        rentInput.setHint("+88801234567, @durov или PlushPepe-123");
        rentInput.setHintTextColor(0x66FFFFFF);
        rentInput.setTextColor(Color.WHITE);
        rentInput.setSingleLine(true);
        rentInput.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        rentInput.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x38FFFFFF, false));
        rentInput.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(8), AndroidUtilities.dp(10), AndroidUtilities.dp(8));
        rentCard.addView(rentInput, makeMarginLp(6));

        TextView rentResultTv = new TextView(context);
        rentResultTv.setTextColor(0xEEFFFFFF);
        rentResultTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        rentResultTv.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(2));
        rentResultTv.setVisibility(View.GONE);
        rentCard.addView(rentResultTv);

        TextView checkRentBtn = makeButton(context, "Проверить аренду в TON", false);
        checkRentBtn.setOnClickListener(v -> {
            String raw = rentInput.getText().toString().trim();
            if (TextUtils.isEmpty(raw)) {
                Toast.makeText(context, "Введите +888 номер, @юзернейм или slug подарка", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramRentChecker.AssetKind kind;
            if (raw.startsWith("+888") || raw.replaceAll("[^0-9]", "").startsWith("888")) {
                kind = XenongramRentChecker.AssetKind.PHONE;
            } else if (raw.startsWith("@") || (!raw.contains("-") && !raw.contains("/"))) {
                kind = XenongramRentChecker.AssetKind.USERNAME;
            } else {
                kind = XenongramRentChecker.AssetKind.GIFT;
            }
            rentResultTv.setVisibility(View.VISIBLE);
            rentResultTv.setTextColor(0xBBFFFFFF);
            rentResultTv.setText(XenongramRentChecker.loadingText(kind));
            XenongramRentChecker.checkAsync(kind, raw, "", "", res -> {
                rentResultTv.setText(XenongramRentChecker.formatResultText(res));
                if (res.status == XenongramRentChecker.RentStatus.RENTED_ACTIVE
                        || res.status == XenongramRentChecker.RentStatus.RENTED_PENDING
                        || res.status == XenongramRentChecker.RentStatus.RENTED_UNKNOWN_DATES) {
                    rentResultTv.setTextColor(0xFFFBBF24);
                } else if (res.status == XenongramRentChecker.RentStatus.NOT_RENTED
                        || res.status == XenongramRentChecker.RentStatus.NOT_FOUND) {
                    rentResultTv.setTextColor(0xFF4ADE80);
                } else {
                    rentResultTv.setTextColor(0xFFF87171);
                }
            });
        });
        rentCard.addView(checkRentBtn, makeMarginLp(8));

        // 5. Performance & RAM Optimization Card
        LinearLayout perfCard = makeSectionCard(context, root, "🚀 Оптимизация RAM и Анимаций (Rust)");
        CheckBox cbRam = makeCheck(context, "Автоочистка RAM при переключении чатов и сворачивании", XenongramConfig.isRamOptimizerEnabled());
        cbRam.setOnCheckedChangeListener((b, ch) -> XenongramConfig.setRamOptimizerEnabled(ch));
        perfCard.addView(cbRam);

        CheckBox cbAnim = makeCheck(context, "Адаптивный FPS-губернатор анимаций (Rust)", XenongramConfig.isSmoothAnimGovernorEnabled());
        cbAnim.setOnCheckedChangeListener((b, ch) -> XenongramConfig.setSmoothAnimGovernorEnabled(ch));
        perfCard.addView(cbAnim);

        fragmentView = scroll;
        return fragmentView;
    }

    private static LinearLayout makeSectionCard(Context c, LinearLayout parent, String title) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(XenongramTheme.createGlassCardDrawable(16, 0x33FFFFFF, false));
        int p = AndroidUtilities.dp(14);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(12), 0, 0);
        parent.addView(card, lp);

        TextView tv = new TextView(c);
        tv.setText(title);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, AndroidUtilities.dp(6));
        card.addView(tv);
        return card;
    }

    private static CheckBox makeCheck(Context c, String text, boolean checked) {
        CheckBox cb = new CheckBox(c);
        cb.setText(text);
        cb.setTextColor(0xEEFFFFFF);
        cb.setChecked(checked);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        return cb;
    }

    private static TextView makeButton(Context c, String text, boolean primary) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
        tv.setBackground(primary
                ? XenongramTheme.createAccentPillDrawable(12)
                : XenongramTheme.createGlassCardDrawable(12, 0x44FFFFFF, false));
        return tv;
    }

    private static LinearLayout.LayoutParams makeMarginLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(topDp), 0, 0);
        return lp;
    }
}
