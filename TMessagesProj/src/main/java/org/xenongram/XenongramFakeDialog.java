package org.xenongram;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Xenongram Fake Message & Batch Conversation Liquid Glass BottomSheet.
 * Tactile glass buttons, glass segmented controls, recessed glass inputs,
 * native animated Telegram switches, zero emojis.
 */
public final class XenongramFakeDialog {

    private XenongramFakeDialog() {}

    public static void show(Context context, int currentAccount, long dialogId, MessageObject replyToMessage) {
        if (context == null || dialogId == 0) return;

        int fakeCount = XenongramFakeStore.getFakeCountForDialog(dialogId);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        LinearLayout singleBox = new LinearLayout(context);
        singleBox.setOrientation(LinearLayout.VERTICAL);
        singleBox.setPadding(0, AndroidUtilities.dp(12), 0, 0);

        LinearLayout batchBox = new LinearLayout(context);
        batchBox.setOrientation(LinearLayout.VERTICAL);
        batchBox.setPadding(0, AndroidUtilities.dp(12), 0, 0);
        batchBox.setVisibility(View.GONE);

        // Mode switcher (Сообщение | Переписка)
        XenongramUi.GlassSegmentedControl modeSeg = new XenongramUi.GlassSegmentedControl(
                context,
                new String[] { "Сообщение", "Переписка" },
                null,
                0,
                idx -> {
                    singleBox.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
                    batchBox.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
                });
        root.addView(modeSeg, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(singleBox);
        root.addView(batchBox);

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        // --- TAB 1: SINGLE MESSAGE ---
        singleBox.addView(XenongramUi.createSectionLabel(context, "Отправитель"));
        final int[] senderIdx = new int[] { 0 };
        EditText customNameEt = XenongramUi.createGlassInput(context, "Имя автора", "", false);
        customNameEt.setVisibility(View.GONE);

        XenongramUi.GlassSegmentedControl senderSeg = new XenongramUi.GlassSegmentedControl(
                context,
                new String[] { "Собеседник", "От меня", "Своё имя" },
                null,
                0,
                idx -> {
                    senderIdx[0] = idx;
                    customNameEt.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
                });
        singleBox.addView(senderSeg, makeTopMarginLp(2));
        singleBox.addView(customNameEt, makeTopMarginLp(10));

        EditText textEt = XenongramUi.createGlassInput(context, "Текст сообщения", "", true);
        singleBox.addView(textEt, makeTopMarginLp(10));

        EditText timeEt = XenongramUi.createGlassInput(context, "Время (14:35 или -10 мин)", "", false);
        singleBox.addView(timeEt, makeTopMarginLp(8));

        // Grouped glass card with native Telegram animated Switches
        LinearLayout switchesCard = XenongramUi.createGlassCard(context, 0);
        XenongramUi.GlassSwitchRow swRead = new XenongramUi.GlassSwitchRow(context, "Прочитано", true, null);
        XenongramUi.GlassSwitchRow swEdited = new XenongramUi.GlassSwitchRow(context, "Пометка «изменено»", false, null);
        switchesCard.addView(swRead);
        switchesCard.addView(XenongramUi.createHairlineDivider(context));
        switchesCard.addView(swEdited);

        final XenongramUi.GlassSwitchRow swReply;
        if (replyToMessage != null) {
            switchesCard.addView(XenongramUi.createHairlineDivider(context));
            swReply = new XenongramUi.GlassSwitchRow(context, "Ответ на сообщение #" + replyToMessage.getId(), true, null);
            switchesCard.addView(swReply);
        } else {
            swReply = null;
        }
        singleBox.addView(switchesCard, makeTopMarginLp(12));

        XenongramUi.GlassButton sendSingleBtn = new XenongramUi.GlassButton(
                context, "Вставить в чат", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_send);
        sendSingleBtn.setOnClickListener(v -> {
            String msgText = textEt.getText().toString().trim();
            if (TextUtils.isEmpty(msgText)) {
                Toast.makeText(context, "Введите текст сообщения", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.FakeMessageSpec spec = new XenongramFakeStore.FakeMessageSpec();
            if (senderIdx[0] == 1) spec.senderKind = XenongramFakeStore.SENDER_ME;
            else if (senderIdx[0] == 2) spec.senderKind = XenongramFakeStore.SENDER_CUSTOM_NAME;
            else spec.senderKind = XenongramFakeStore.SENDER_PARTNER;
            spec.customAuthorName = customNameEt.getText().toString().trim();
            spec.text = msgText;
            spec.markRead = swRead.isChecked();
            spec.edited = swEdited.isChecked();
            if (swReply != null && swReply.isChecked() && replyToMessage != null) {
                spec.replyToMsgId = replyToMessage.getId();
            }
            applyParsedTime(spec, timeEt.getText().toString().trim());

            XenongramFakeStore.injectSingle(currentAccount, dialogId, spec);
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        singleBox.addView(sendSingleBtn, makeTopMarginLp(14));

        // --- TAB 2: BATCH CONVERSATION & TEMPLATES ---
        batchBox.addView(XenongramUi.createSectionLabel(context, "Шаблоны"));
        LinearLayout tplList = new LinearLayout(context);
        tplList.setOrientation(LinearLayout.VERTICAL);
        batchBox.addView(tplList);

        batchBox.addView(XenongramUi.createSectionLabel(context, "Реплики"));
        LinearLayout rowsContainer = new LinearLayout(context);
        rowsContainer.setOrientation(LinearLayout.VERTICAL);
        batchBox.addView(rowsContainer);

        final List<BatchRowHolder> batchRows = new ArrayList<>();
        Runnable addEmptyRow = () -> {
            int nextKind = (batchRows.size() % 2 == 0)
                    ? XenongramFakeStore.SENDER_PARTNER
                    : XenongramFakeStore.SENDER_ME;
            BatchRowHolder row = createBatchRow(context, rowsContainer, batchRows, nextKind, "", batchRows.size() * 45);
            batchRows.add(row);
            rowsContainer.addView(row.root);
        };

        Runnable refreshTemplates = new Runnable() {
            @Override
            public void run() {
                tplList.removeAllViews();
                for (XenongramFakeStore.FakeTemplate tpl : XenongramFakeStore.getTemplates()) {
                    LinearLayout row = XenongramUi.createGlassCard(context, 10);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));

                    TextView nameTv = new TextView(context);
                    nameTv.setText(tpl.name + " (" + tpl.messages.size() + ")");
                    nameTv.setTextColor(0xF0F4F6FB);
                    nameTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
                    row.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    XenongramUi.GlassButton loadBtn = new XenongramUi.GlassButton(
                            context, "Загрузить", XenongramUi.GlassButton.STYLE_GLASS);
                    loadBtn.setMinimumHeight(AndroidUtilities.dp(34));
                    loadBtn.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(12), AndroidUtilities.dp(6));
                    loadBtn.setOnClickListener(v -> {
                        rowsContainer.removeAllViews();
                        batchRows.clear();
                        for (XenongramFakeStore.FakeMessageSpec s : tpl.messages) {
                            BatchRowHolder h = createBatchRow(context, rowsContainer, batchRows, s.senderKind, s.text, s.offsetSeconds);
                            batchRows.add(h);
                            rowsContainer.addView(h.root);
                        }
                    });
                    row.addView(loadBtn);

                    if (!tpl.id.startsWith("builtin_")) {
                        XenongramUi.GlassIconPill delPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_close, "Удалить");
                        delPill.setOnClickListener(v -> {
                            XenongramFakeStore.deleteTemplate(tpl.id);
                            run();
                        });
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(AndroidUtilities.dp(34), AndroidUtilities.dp(34));
                        dlp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
                        row.addView(delPill, dlp);
                    }
                    tplList.addView(row, rlp);
                }
            }
        };
        refreshTemplates.run();
        addEmptyRow.run();
        addEmptyRow.run();

        EditText tplNameEt = XenongramUi.createGlassInput(context, "Название шаблона", "", false);
        batchBox.addView(tplNameEt, makeTopMarginLp(10));

        LinearLayout batchSecRow = new LinearLayout(context);
        batchSecRow.setOrientation(LinearLayout.HORIZONTAL);
        XenongramUi.GlassButton addRowBtn = new XenongramUi.GlassButton(
                context, "Реплика", XenongramUi.GlassButton.STYLE_GLASS, R.drawable.msg_add);
        addRowBtn.setOnClickListener(v -> addEmptyRow.run());

        XenongramUi.GlassButton saveTplBtn = new XenongramUi.GlassButton(
                context, "Сохранить шаблон", XenongramUi.GlassButton.STYLE_GLASS);
        saveTplBtn.setOnClickListener(v -> {
            String n = tplNameEt.getText().toString().trim();
            List<XenongramFakeStore.FakeMessageSpec> specs = collectBatchSpecs(batchRows);
            if (TextUtils.isEmpty(n) || specs.isEmpty()) {
                Toast.makeText(context, "Укажите название и хотя бы 1 реплику", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.saveTemplate(n, specs);
            tplNameEt.setText("");
            refreshTemplates.run();
            Toast.makeText(context, "Шаблон сохранён", Toast.LENGTH_SHORT).show();
        });

        LinearLayout.LayoutParams halfLeft = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        halfLeft.setMargins(0, 0, AndroidUtilities.dp(5), 0);
        LinearLayout.LayoutParams halfRight = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f);
        halfRight.setMargins(AndroidUtilities.dp(5), 0, 0, 0);
        batchSecRow.addView(addRowBtn, halfLeft);
        batchSecRow.addView(saveTplBtn, halfRight);
        batchBox.addView(batchSecRow, makeTopMarginLp(10));

        XenongramUi.GlassButton injectBatchBtn = new XenongramUi.GlassButton(
                context, "Вставить переписку", XenongramUi.GlassButton.STYLE_PRIMARY, R.drawable.msg_send);
        injectBatchBtn.setOnClickListener(v -> {
            List<XenongramFakeStore.FakeMessageSpec> specs = collectBatchSpecs(batchRows);
            if (specs.isEmpty()) {
                Toast.makeText(context, "Заполните хотя бы одно сообщение", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.injectBatch(currentAccount, dialogId, specs);
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        batchBox.addView(injectBatchBtn, makeTopMarginLp(10));

        // Clear fakes button (only when fakes exist in this chat)
        if (fakeCount > 0) {
            XenongramUi.GlassButton clearBtn = new XenongramUi.GlassButton(
                    context, "Удалить фейки в чате (" + fakeCount + ")", XenongramUi.GlassButton.STYLE_DANGER, R.drawable.msg_delete);
            clearBtn.setOnClickListener(v -> {
                XenongramFakeStore.clearChatFakes(currentAccount, dialogId);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(clearBtn, makeTopMarginLp(10));
        }

        sheetHolder[0] = XenongramUi.showGlassSheet(
                context,
                "Фейк-сообщение",
                fakeCount > 0 ? ("В чате: " + fakeCount) : null,
                root,
                true);
    }

    private static final class BatchRowHolder {
        LinearLayout root;
        int senderKind;
        XenongramUi.GlassButton senderBtn;
        EditText textEt;
        EditText offsetEt;
    }

    private static BatchRowHolder createBatchRow(
            Context context,
            LinearLayout container,
            List<BatchRowHolder> list,
            int initialSender,
            String initialText,
            int offsetSec) {
        BatchRowHolder h = new BatchRowHolder();
        h.senderKind = initialSender;

        LinearLayout card = XenongramUi.createGlassCard(context, 10);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
        card.setLayoutParams(clp);
        h.root = card;

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        XenongramUi.GlassButton senderBtn = new XenongramUi.GlassButton(
                context,
                senderLabel(h.senderKind),
                h.senderKind == XenongramFakeStore.SENDER_ME
                        ? XenongramUi.GlassButton.STYLE_PRIMARY
                        : XenongramUi.GlassButton.STYLE_GLASS);
        senderBtn.setMinimumHeight(AndroidUtilities.dp(34));
        senderBtn.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(12), AndroidUtilities.dp(6));
        senderBtn.setOnClickListener(v -> {
            h.senderKind = (h.senderKind == XenongramFakeStore.SENDER_PARTNER)
                    ? XenongramFakeStore.SENDER_ME
                    : XenongramFakeStore.SENDER_PARTNER;
            senderBtn.setText(senderLabel(h.senderKind));
            senderBtn.setBackground(new XenongramUi.GlassSurfaceDrawable(
                    h.senderKind == XenongramFakeStore.SENDER_ME
                            ? XenongramUi.GlassSurfaceDrawable.TYPE_PRIMARY_BUTTON
                            : XenongramUi.GlassSurfaceDrawable.TYPE_GLASS_BUTTON,
                    12f, 0));
        });
        h.senderBtn = senderBtn;
        top.addView(senderBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText offsetEt = XenongramUi.createGlassInput(context, "+сек", String.valueOf(offsetSec), false);
        offsetEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        offsetEt.setGravity(Gravity.CENTER);
        offsetEt.setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6));
        h.offsetEt = offsetEt;
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(AndroidUtilities.dp(68), AndroidUtilities.dp(34));
        olp.setMargins(AndroidUtilities.dp(8), 0, AndroidUtilities.dp(6), 0);
        top.addView(offsetEt, olp);

        XenongramUi.GlassIconPill delPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_close, "Удалить");
        delPill.setOnClickListener(v -> {
            container.removeView(card);
            list.remove(h);
        });
        top.addView(delPill, new LinearLayout.LayoutParams(AndroidUtilities.dp(34), AndroidUtilities.dp(34)));
        card.addView(top);

        EditText textEt = XenongramUi.createGlassInput(context, "Текст реплики", initialText, false);
        h.textEt = textEt;
        card.addView(textEt, makeTopMarginLp(8));
        return h;
    }

    private static List<XenongramFakeStore.FakeMessageSpec> collectBatchSpecs(List<BatchRowHolder> rows) {
        List<XenongramFakeStore.FakeMessageSpec> out = new ArrayList<>();
        for (BatchRowHolder r : rows) {
            String t = r.textEt.getText().toString().trim();
            if (TextUtils.isEmpty(t)) continue;
            XenongramFakeStore.FakeMessageSpec s = new XenongramFakeStore.FakeMessageSpec();
            s.senderKind = r.senderKind;
            s.text = t;
            s.markRead = true;
            try {
                s.offsetSeconds = Integer.parseInt(r.offsetEt.getText().toString().trim());
            } catch (Throwable ignored) {
                s.offsetSeconds = 0;
            }
            out.add(s);
        }
        return out;
    }

    private static String senderLabel(int kind) {
        return kind == XenongramFakeStore.SENDER_ME ? "От меня" : "Собеседник";
    }

    private static void applyParsedTime(XenongramFakeStore.FakeMessageSpec spec, String raw) {
        if (TextUtils.isEmpty(raw)) return;
        try {
            if (raw.contains(":")) {
                String[] parts = raw.split(":");
                int hh = Integer.parseInt(parts[0].trim());
                int mm = Integer.parseInt(parts[1].trim());
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, Math.max(0, Math.min(23, hh)));
                cal.set(Calendar.MINUTE, Math.max(0, Math.min(59, mm)));
                cal.set(Calendar.SECOND, 0);
                spec.dateUnix = (int) (cal.getTimeInMillis() / 1000L);
            } else {
                int mins = Integer.parseInt(raw.replaceAll("[^0-9\\-]", ""));
                spec.offsetSeconds = mins * 60;
            }
        } catch (Throwable ignored) {}
    }

    private static LinearLayout.LayoutParams makeTopMarginLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(topDp), 0, 0);
        return lp;
    }
}
