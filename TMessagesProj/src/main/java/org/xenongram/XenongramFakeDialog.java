package org.xenongram;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.ActionBar.BottomSheet;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Xenongram Fake SMS & Batch Template BottomSheet for Android.
 * Allows inserting single local fake messages OR full multi-message scripted
 * conversations (with reusable saved templates) into any open chat.
 */
public final class XenongramFakeDialog {

    private XenongramFakeDialog() {}

    public static void show(Context context, int currentAccount, long dialogId, MessageObject replyToMessage) {
        if (context == null || dialogId == 0) return;

        BottomSheet.Builder builder = new BottomSheet.Builder(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(0xFF0A0A11);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(14), pad, AndroidUtilities.dp(20));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Header
        TextView title = new TextView(context);
        title.setText("Xenongram · Фейк СМС и Шаблоны");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(context);
        int fakeCount = XenongramFakeStore.getFakeCountForDialog(dialogId);
        subtitle.setText("Локальная вставка сообщений прямо в чат · Фейков в чате: " + fakeCount);
        subtitle.setTextColor(0xAAFFFFFF);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        subtitle.setPadding(0, AndroidUtilities.dp(3), 0, AndroidUtilities.dp(12));
        root.addView(subtitle);

        // Mode switcher tabs
        LinearLayout tabBar = new LinearLayout(context);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        TextView tabSingle = makeTabButton(context, "Одно сообщение", true);
        TextView tabBatch = makeTabButton(context, "Переписка / Шаблоны", false);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, AndroidUtilities.dp(38), 1f);
        tlp.setMargins(0, 0, AndroidUtilities.dp(6), 0);
        tabBar.addView(tabSingle, tlp);
        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(0, AndroidUtilities.dp(38), 1f);
        tlp2.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
        tabBar.addView(tabBatch, tlp2);
        root.addView(tabBar);

        LinearLayout singleBox = new LinearLayout(context);
        singleBox.setOrientation(LinearLayout.VERTICAL);
        singleBox.setPadding(0, AndroidUtilities.dp(12), 0, 0);
        root.addView(singleBox);

        LinearLayout batchBox = new LinearLayout(context);
        batchBox.setOrientation(LinearLayout.VERTICAL);
        batchBox.setPadding(0, AndroidUtilities.dp(12), 0, 0);
        batchBox.setVisibility(View.GONE);
        root.addView(batchBox);

        tabSingle.setOnClickListener(v -> {
            singleBox.setVisibility(View.VISIBLE);
            batchBox.setVisibility(View.GONE);
            styleTab(tabSingle, true);
            styleTab(tabBatch, false);
        });
        tabBatch.setOnClickListener(v -> {
            singleBox.setVisibility(View.GONE);
            batchBox.setVisibility(View.VISIBLE);
            styleTab(tabSingle, false);
            styleTab(tabBatch, true);
        });

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        // --- TAB 1: SINGLE FAKE MESSAGE ---
        singleBox.addView(makeLabel(context, "От кого:"));
        RadioGroup senderGroup = new RadioGroup(context);
        senderGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbPartner = makeRadio(context, "Собеседник");
        RadioButton rbMe = makeRadio(context, "От меня");
        RadioButton rbCustom = makeRadio(context, "Своё имя");
        senderGroup.addView(rbPartner);
        senderGroup.addView(rbMe);
        senderGroup.addView(rbCustom);
        rbPartner.setChecked(true);
        singleBox.addView(senderGroup);

        EditText customNameEt = makeInput(context, "Имя автора (например: Pavel Durov)", false);
        customNameEt.setVisibility(View.GONE);
        singleBox.addView(customNameEt, makeInputLp());
        senderGroup.setOnCheckedChangeListener((g, id) ->
                customNameEt.setVisibility(id == rbCustom.getId() ? View.VISIBLE : View.GONE));

        singleBox.addView(makeLabel(context, "Текст сообщения:"));
        EditText textEt = makeInput(context, "Введите текст фейк-сообщения...", true);
        singleBox.addView(textEt, makeInputLp());

        singleBox.addView(makeLabel(context, "Время (ЧЧ:ММ — пусто = сейчас, или сдвиг в минутах, напр. -15):"));
        EditText timeEt = makeInput(context, "Например: 14:35 или -10", false);
        singleBox.addView(timeEt, makeInputLp());

        CheckBox cbRead = makeCheckbox(context, "Пометить прочитанным (2 галочки)", true);
        CheckBox cbEdited = makeCheckbox(context, "Пометка «изменено» (изм.)", false);
        singleBox.addView(cbRead);
        singleBox.addView(cbEdited);

        final CheckBox cbReply;
        if (replyToMessage != null) {
            cbReply = makeCheckbox(context, "Ответить на сообщение #" + replyToMessage.getId(), true);
            singleBox.addView(cbReply);
        } else {
            cbReply = null;
        }

        TextView sendSingleBtn = makeActionButton(context, "Вставить фейк-сообщение в чат", true);
        sendSingleBtn.setOnClickListener(v -> {
            String msgText = textEt.getText().toString().trim();
            if (TextUtils.isEmpty(msgText)) {
                Toast.makeText(context, "Введите текст сообщения", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.FakeMessageSpec spec = new XenongramFakeStore.FakeMessageSpec();
            if (rbMe.isChecked()) spec.senderKind = XenongramFakeStore.SENDER_ME;
            else if (rbCustom.isChecked()) spec.senderKind = XenongramFakeStore.SENDER_CUSTOM_NAME;
            else spec.senderKind = XenongramFakeStore.SENDER_PARTNER;
            spec.customAuthorName = customNameEt.getText().toString().trim();
            spec.text = msgText;
            spec.markRead = cbRead.isChecked();
            spec.edited = cbEdited.isChecked();
            if (cbReply != null && cbReply.isChecked() && replyToMessage != null) {
                spec.replyToMsgId = replyToMessage.getId();
            }
            applyParsedTime(spec, timeEt.getText().toString().trim());

            XenongramFakeStore.injectSingle(currentAccount, dialogId, spec);
            Toast.makeText(context, "Фейк-сообщение вставлено", Toast.LENGTH_SHORT).show();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        singleBox.addView(sendSingleBtn, makeButtonLp());

        // --- TAB 2: BATCH CONVERSATION & TEMPLATES ---
        batchBox.addView(makeLabel(context, "Сохранённые шаблоны:"));
        LinearLayout tplChips = new LinearLayout(context);
        tplChips.setOrientation(LinearLayout.VERTICAL);
        batchBox.addView(tplChips);

        batchBox.addView(makeLabel(context, "Реплики диалога:"));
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
                tplChips.removeAllViews();
                for (XenongramFakeStore.FakeTemplate tpl : XenongramFakeStore.getTemplates()) {
                    LinearLayout row = new LinearLayout(context);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x33FFFFFF, false));
                    row.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(6));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));

                    TextView nameTv = new TextView(context);
                    nameTv.setText(tpl.name + " (" + tpl.messages.size() + ")");
                    nameTv.setTextColor(Color.WHITE);
                    nameTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                    row.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView loadTv = new TextView(context);
                    loadTv.setText("Загрузить");
                    loadTv.setTextColor(XenongramTheme.brightAccent());
                    loadTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
                    loadTv.setTypeface(Typeface.DEFAULT_BOLD);
                    loadTv.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(4), AndroidUtilities.dp(8), AndroidUtilities.dp(4));
                    loadTv.setOnClickListener(v -> {
                        rowsContainer.removeAllViews();
                        batchRows.clear();
                        for (XenongramFakeStore.FakeMessageSpec s : tpl.messages) {
                            BatchRowHolder h = createBatchRow(context, rowsContainer, batchRows, s.senderKind, s.text, s.offsetSeconds);
                            batchRows.add(h);
                            rowsContainer.addView(h.root);
                        }
                    });
                    row.addView(loadTv);

                    if (!tpl.id.startsWith("builtin_")) {
                        TextView delTv = new TextView(context);
                        delTv.setText("✕");
                        delTv.setTextColor(0xFFFF6B6B);
                        delTv.setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4));
                        delTv.setOnClickListener(v -> {
                            XenongramFakeStore.deleteTemplate(tpl.id);
                            run();
                        });
                        row.addView(delTv);
                    }
                    tplChips.addView(row, rlp);
                }
            }
        };
        refreshTemplates.run();
        addEmptyRow.run();
        addEmptyRow.run();

        TextView addRowBtn = makeActionButton(context, "+ Добавить реплику", false);
        addRowBtn.setOnClickListener(v -> addEmptyRow.run());
        batchBox.addView(addRowBtn, makeButtonLp());

        EditText tplNameEt = makeInput(context, "Название нового шаблона (необязательно)", false);
        batchBox.addView(tplNameEt, makeInputLp());

        TextView saveTplBtn = makeActionButton(context, "Сохранить как шаблон", false);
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
        batchBox.addView(saveTplBtn, makeButtonLp());

        TextView injectBatchBtn = makeActionButton(context, "Вставить всю переписку в чат", true);
        injectBatchBtn.setOnClickListener(v -> {
            List<XenongramFakeStore.FakeMessageSpec> specs = collectBatchSpecs(batchRows);
            if (specs.isEmpty()) {
                Toast.makeText(context, "Заполните хотя бы одно сообщение", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.injectBatch(currentAccount, dialogId, specs);
            Toast.makeText(context, "Вставлено сообщений: " + specs.size(), Toast.LENGTH_SHORT).show();
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        batchBox.addView(injectBatchBtn, makeButtonLp());

        // Clear fakes in this chat button (always accessible at bottom)
        if (fakeCount > 0) {
            TextView clearBtn = makeActionButton(context, "Удалить все фейк-сообщения в этом чате (" + fakeCount + ")", false);
            clearBtn.setTextColor(0xFFFF7A85);
            clearBtn.setOnClickListener(v -> {
                XenongramFakeStore.clearChatFakes(currentAccount, dialogId);
                Toast.makeText(context, "Все фейки в чате удалены", Toast.LENGTH_SHORT).show();
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(clearBtn, makeButtonLp());
        }

        builder.setCustomView(scroll);
        BottomSheet sheet = builder.create();
        sheetHolder[0] = sheet;
        sheet.show();
    }

    private static final class BatchRowHolder {
        LinearLayout root;
        int senderKind;
        TextView senderBtn;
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

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(XenongramTheme.createGlassCardDrawable(12, 0x33FFFFFF, false));
        int p = AndroidUtilities.dp(10);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, AndroidUtilities.dp(5), 0, AndroidUtilities.dp(5));
        card.setLayoutParams(clp);
        h.root = card;

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView senderBtn = new TextView(context);
        senderBtn.setText(senderLabel(h.senderKind));
        senderBtn.setTextColor(XenongramTheme.brightAccent());
        senderBtn.setTypeface(Typeface.DEFAULT_BOLD);
        senderBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        senderBtn.setOnClickListener(v -> {
            h.senderKind = (h.senderKind == XenongramFakeStore.SENDER_PARTNER)
                    ? XenongramFakeStore.SENDER_ME
                    : XenongramFakeStore.SENDER_PARTNER;
            senderBtn.setText(senderLabel(h.senderKind));
        });
        h.senderBtn = senderBtn;
        top.addView(senderBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText offsetEt = makeInput(context, "+сек", false);
        offsetEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        offsetEt.setText(String.valueOf(offsetSec));
        offsetEt.setGravity(Gravity.CENTER);
        h.offsetEt = offsetEt;
        top.addView(offsetEt, new LinearLayout.LayoutParams(AndroidUtilities.dp(72), AndroidUtilities.dp(34)));

        TextView del = new TextView(context);
        del.setText(" ✕ ");
        del.setTextColor(0xFFFF6B6B);
        del.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        del.setOnClickListener(v -> {
            container.removeView(card);
            list.remove(h);
        });
        top.addView(del);
        card.addView(top);

        EditText textEt = makeInput(context, "Текст реплики...", false);
        textEt.setText(initialText);
        h.textEt = textEt;
        card.addView(textEt, makeInputLp());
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
        return kind == XenongramFakeStore.SENDER_ME ? "📤 От меня (нажмите чтобы сменить)" : "📥 Собеседник (нажмите чтобы сменить)";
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
                int mins = Integer.parseInt(raw);
                spec.offsetSeconds = mins * 60;
            }
        } catch (Throwable ignored) {}
    }

    private static TextView makeTabButton(Context c, String text, boolean active) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        styleTab(tv, active);
        return tv;
    }

    private static void styleTab(TextView tv, boolean active) {
        tv.setTextColor(active ? Color.WHITE : 0xAAFFFFFF);
        tv.setBackground(active
                ? XenongramTheme.createAccentPillDrawable(12)
                : XenongramTheme.createGlassCardDrawable(12, 0x33FFFFFF, false));
    }

    private static TextView makeLabel(Context c, String text) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(0xCCFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
        tv.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(4));
        return tv;
    }

    private static RadioButton makeRadio(Context c, String text) {
        RadioButton rb = new RadioButton(c);
        rb.setText(text);
        rb.setTextColor(Color.WHITE);
        rb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        rb.setPadding(0, 0, AndroidUtilities.dp(10), 0);
        return rb;
    }

    private static CheckBox makeCheckbox(Context c, String text, boolean checked) {
        CheckBox cb = new CheckBox(c);
        cb.setText(text);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        return cb;
    }

    private static EditText makeInput(Context c, String hint, boolean multiLine) {
        EditText et = new EditText(c);
        et.setHint(hint);
        et.setHintTextColor(0x66FFFFFF);
        et.setTextColor(Color.WHITE);
        et.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        et.setBackground(XenongramTheme.createGlassCardDrawable(10, 0x38FFFFFF, false));
        int p = AndroidUtilities.dp(10);
        et.setPadding(p, AndroidUtilities.dp(8), p, AndroidUtilities.dp(8));
        if (multiLine) {
            et.setMinLines(2);
            et.setMaxLines(5);
            et.setGravity(Gravity.TOP | Gravity.START);
        } else {
            et.setSingleLine(true);
        }
        return et;
    }

    private static TextView makeActionButton(Context c, String text, boolean primary) {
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

    private static LinearLayout.LayoutParams makeInputLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
        return lp;
    }

    private static LinearLayout.LayoutParams makeButtonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, AndroidUtilities.dp(10), 0, AndroidUtilities.dp(2));
        return lp;
    }
}
