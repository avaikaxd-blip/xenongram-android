package org.xenongram;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Xenongram Fake Message & Batch Conversation Liquid Glass BottomSheet (Desktop v7 Parity).
 *
 * - Supports Single Fake SMS creation, In-Place Editing of existing fake messages, and Batch Conversations
 * - Group Participant Picker + Custom Author Name (backed by synthesized TLRPC.User peer!)
 * - External Fake Reply Quote inputs (Reply Author + Reply Text) without requiring an existing message
 * - Batch row Duplicate / Remove / Sender / Offset / Read / Edited controls + Persistent Templates
 * - Focusable IME inputs, strict rounded outline clipping, zero emojis.
 */
public final class XenongramFakeDialog {

    private XenongramFakeDialog() {}

    public static void show(Context context, int currentAccount, long dialogId, @Nullable MessageObject replyToMessage) {
        showInternal(context, currentAccount, dialogId, replyToMessage, null);
    }

    public static void showEdit(Context context, int currentAccount, long dialogId, int editingMsgId) {
        XenongramFakeStore.ActiveFakeEntry entry = XenongramFakeStore.getFakeEntry(currentAccount, dialogId, editingMsgId);
        if (entry == null) {
            Toast.makeText(context, "Фейк-сообщение не найдено", Toast.LENGTH_SHORT).show();
            return;
        }
        showInternal(context, currentAccount, dialogId, null, entry);
    }

    private static void showInternal(
            Context context,
            int currentAccount,
            long dialogId,
            @Nullable MessageObject replyToMessage,
            @Nullable XenongramFakeStore.ActiveFakeEntry editingEntry) {
        if (context == null || dialogId == 0) return;

        XenongramFakeStore.healLegacySqliteFakes(currentAccount);
        final boolean isEditing = (editingEntry != null && editingEntry.spec != null);
        final boolean isGroup = DialogObject.isChatDialog(dialogId);
        final List<XenongramFakeStore.PeerOption> groupPeers = isGroup
                ? XenongramFakeStore.getGroupParticipants(currentAccount, dialogId)
                : new ArrayList<>();
        int fakeCount = XenongramFakeStore.getFakeCountForDialog(currentAccount, dialogId);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        root.setPadding(pad, AndroidUtilities.dp(2), pad, AndroidUtilities.dp(20));

        LinearLayout singleBox = new LinearLayout(context);
        singleBox.setOrientation(LinearLayout.VERTICAL);
        singleBox.setPadding(0, AndroidUtilities.dp(isEditing ? 4 : 12), 0, 0);

        LinearLayout batchBox = new LinearLayout(context);
        batchBox.setOrientation(LinearLayout.VERTICAL);
        batchBox.setPadding(0, AndroidUtilities.dp(12), 0, 0);
        batchBox.setVisibility(View.GONE);

        if (!isEditing) {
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
        }
        root.addView(singleBox);
        if (!isEditing) {
            root.addView(batchBox);
        }

        final BottomSheet[] sheetHolder = new BottomSheet[1];

        // --- TAB 1: SINGLE / EDIT FAKE MESSAGE ---
        singleBox.addView(XenongramUi.createSectionLabel(context, "Отправитель"));
        final boolean hasGroupPicker = !groupPeers.isEmpty();
        final String[] senderLabels = hasGroupPicker
                ? new String[] { "Участник", "От меня", "Своё имя" }
                : new String[] { isGroup ? "Канал/Чат" : "Собеседник", "От меня", "Своё имя" };

        int initSenderSeg = 0;
        if (isEditing) {
            if (editingEntry.spec.senderKind == XenongramFakeStore.SENDER_ME) initSenderSeg = 1;
            else if (editingEntry.spec.senderKind == XenongramFakeStore.SENDER_CUSTOM_NAME) initSenderSeg = 2;
        }
        final int[] senderIdx = new int[] { initSenderSeg };
        final long[] selectedGroupPeerId = new long[] {
                isEditing && editingEntry.spec.senderPeerId > 0
                        ? editingEntry.spec.senderPeerId
                        : (hasGroupPicker ? groupPeers.get(0).userId : 0L)
        };

        final EditText customNameEt = XenongramUi.createGlassInput(
                context,
                "Имя автора",
                isEditing ? editingEntry.spec.customAuthorName : "",
                false);
        customNameEt.setVisibility(initSenderSeg == 2 ? View.VISIBLE : View.GONE);

        // Optional Horizontal Group Participant Picker Pills
        final HorizontalScrollView peerScroll;
        if (hasGroupPicker) {
            peerScroll = new HorizontalScrollView(context);
            peerScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout peerRow = new LinearLayout(context);
            peerRow.setOrientation(LinearLayout.HORIZONTAL);
            final XenongramUi.GlassButton[] peerBtns = new XenongramUi.GlassButton[groupPeers.size()];
            for (int i = 0; i < groupPeers.size(); i++) {
                final XenongramFakeStore.PeerOption po = groupPeers.get(i);
                final int idx = i;
                boolean sel = (po.userId == selectedGroupPeerId[0]);
                XenongramUi.GlassButton pb = new XenongramUi.GlassButton(
                        context,
                        po.displayName,
                        sel ? XenongramUi.GlassButton.STYLE_PRIMARY : XenongramUi.GlassButton.STYLE_GLASS);
                pb.setMinimumHeight(AndroidUtilities.dp(34));
                pb.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(12), AndroidUtilities.dp(6));
                pb.setOnClickListener(v -> {
                    selectedGroupPeerId[0] = po.userId;
                    for (int j = 0; j < peerBtns.length; j++) {
                        peerBtns[j].setButtonStyle(j == idx
                                ? XenongramUi.GlassButton.STYLE_PRIMARY
                                : XenongramUi.GlassButton.STYLE_GLASS);
                    }
                });
                peerBtns[i] = pb;
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) plp.setMargins(AndroidUtilities.dp(6), 0, 0, 0);
                peerRow.addView(pb, plp);
            }
            peerScroll.addView(peerRow);
            peerScroll.setVisibility(initSenderSeg == 0 ? View.VISIBLE : View.GONE);
        } else {
            peerScroll = null;
        }

        XenongramUi.GlassSegmentedControl senderSeg = new XenongramUi.GlassSegmentedControl(
                context,
                senderLabels,
                null,
                initSenderSeg,
                idx -> {
                    senderIdx[0] = idx;
                    customNameEt.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
                    if (peerScroll != null) {
                        peerScroll.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
                    }
                });
        singleBox.addView(senderSeg, makeTopMarginLp(2));
        if (peerScroll != null) {
            singleBox.addView(peerScroll, makeTopMarginLp(8));
        }
        singleBox.addView(customNameEt, makeTopMarginLp(8));

        final EditText textEt = XenongramUi.createGlassInput(
                context,
                "Текст сообщения",
                isEditing ? editingEntry.spec.text : "",
                true);
        singleBox.addView(textEt, makeTopMarginLp(10));

        final EditText timeEt = XenongramUi.createGlassInput(context, "Время (14:35 или -10 мин)", "", false);
        singleBox.addView(timeEt, makeTopMarginLp(8));

        // External Fake Reply Quote Row (Reply Author + Reply Text)
        LinearLayout extReplyRow = new LinearLayout(context);
        extReplyRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText extReplyAuthorEt = XenongramUi.createGlassInput(
                context,
                "Автор ответа",
                isEditing ? editingEntry.spec.replyAuthor : "",
                false);
        final EditText extReplyTextEt = XenongramUi.createGlassInput(
                context,
                "Текст ответа (цитата)",
                isEditing ? editingEntry.spec.replyText : "",
                false);
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
        raLp.setMargins(0, 0, AndroidUtilities.dp(4), 0);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f);
        rtLp.setMargins(AndroidUtilities.dp(4), 0, 0, 0);
        extReplyRow.addView(extReplyAuthorEt, raLp);
        extReplyRow.addView(extReplyTextEt, rtLp);
        if (replyToMessage == null) {
            singleBox.addView(extReplyRow, makeTopMarginLp(8));
        }

        LinearLayout switchesCard = XenongramUi.createGlassCard(context, 0);
        XenongramUi.GlassSwitchRow swRead = new XenongramUi.GlassSwitchRow(
                context, "Прочитано", !isEditing || editingEntry.spec.markRead, null);
        XenongramUi.GlassSwitchRow swEdited = new XenongramUi.GlassSwitchRow(
                context, "Пометка «изменено»", isEditing && editingEntry.spec.edited, null);
        switchesCard.addView(swRead);
        switchesCard.addView(XenongramUi.createHairlineDivider(context));
        switchesCard.addView(swEdited);

        final XenongramUi.GlassSwitchRow swReply;
        if (replyToMessage != null) {
            switchesCard.addView(XenongramUi.createHairlineDivider(context));
            swReply = new XenongramUi.GlassSwitchRow(context, "Ответ на выбранное сообщение", true, null);
            switchesCard.addView(swReply);
        } else {
            swReply = null;
        }
        singleBox.addView(switchesCard, makeTopMarginLp(12));

        XenongramUi.GlassButton sendSingleBtn = new XenongramUi.GlassButton(
                context,
                isEditing ? "Сохранить изменения" : "Вставить в чат",
                XenongramUi.GlassButton.STYLE_PRIMARY,
                isEditing ? R.drawable.msg_check_s : R.drawable.msg_send);
        sendSingleBtn.setOnClickListener(v -> {
            String msgText = textEt.getText().toString().trim();
            if (TextUtils.isEmpty(msgText)) {
                Toast.makeText(context, "Введите текст сообщения", Toast.LENGTH_SHORT).show();
                return;
            }
            XenongramFakeStore.FakeMessageSpec spec = new XenongramFakeStore.FakeMessageSpec();
            if (senderIdx[0] == 1) {
                spec.senderKind = XenongramFakeStore.SENDER_ME;
            } else if (senderIdx[0] == 2) {
                spec.senderKind = XenongramFakeStore.SENDER_CUSTOM_NAME;
            } else if (hasGroupPicker && selectedGroupPeerId[0] > 0) {
                spec.senderKind = XenongramFakeStore.SENDER_CHAT_PEER;
                spec.senderPeerId = selectedGroupPeerId[0];
            } else {
                spec.senderKind = XenongramFakeStore.SENDER_PARTNER;
            }
            spec.customAuthorName = customNameEt.getText().toString().trim();
            spec.text = msgText;
            spec.markRead = swRead.isChecked();
            spec.edited = swEdited.isChecked();
            if (swReply != null && swReply.isChecked() && replyToMessage != null) {
                spec.replyToMsgId = replyToMessage.getId();
            } else if (isEditing && editingEntry.spec.replyToMsgId != 0
                    && TextUtils.isEmpty(extReplyTextEt.getText().toString().trim())) {
                spec.replyToMsgId = editingEntry.spec.replyToMsgId;
            } else {
                spec.replyAuthor = extReplyAuthorEt.getText().toString().trim();
                spec.replyText = extReplyTextEt.getText().toString().trim();
            }
            applyParsedTime(spec, timeEt.getText().toString().trim());

            if (isEditing) {
                XenongramFakeStore.updateFakeMessage(currentAccount, dialogId, editingEntry.msgId, spec);
            } else {
                XenongramFakeStore.injectSingle(currentAccount, dialogId, spec);
            }
            if (sheetHolder[0] != null) sheetHolder[0].dismiss();
        });
        singleBox.addView(sendSingleBtn, makeTopMarginLp(14));

        // --- TAB 2: BATCH CONVERSATION & TEMPLATES ---
        if (!isEditing) {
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
                BatchRowHolder row = createBatchRow(context, rowsContainer, batchRows, nextKind, "", "", batchRows.size() * 45, false);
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
                                BatchRowHolder h = createBatchRow(context, rowsContainer, batchRows,
                                        s.senderKind, s.customAuthorName, s.text, s.offsetSeconds, s.edited);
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
        }

        if (isEditing) {
            XenongramUi.GlassButton delThisBtn = new XenongramUi.GlassButton(
                    context, "Удалить это фейк-сообщение", XenongramUi.GlassButton.STYLE_DANGER, R.drawable.msg_delete);
            delThisBtn.setOnClickListener(v -> {
                XenongramFakeStore.deleteSingleFake(currentAccount, dialogId, editingEntry.msgId);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(delThisBtn, makeTopMarginLp(10));
        } else if (fakeCount > 0) {
            XenongramUi.GlassButton clearBtn = new XenongramUi.GlassButton(
                    context, "Удалить все фейки в чате (" + fakeCount + ")", XenongramUi.GlassButton.STYLE_DANGER, R.drawable.msg_delete);
            clearBtn.setOnClickListener(v -> {
                XenongramFakeStore.clearChatFakes(currentAccount, dialogId);
                if (sheetHolder[0] != null) sheetHolder[0].dismiss();
            });
            root.addView(clearBtn, makeTopMarginLp(10));
        }

        sheetHolder[0] = XenongramUi.showGlassSheet(
                context,
                isEditing ? "Изменить фейк-сообщение" : "Фейк-сообщение",
                fakeCount > 0 ? ("В чате: " + fakeCount) : null,
                root,
                true);
    }

    private static final class BatchRowHolder {
        LinearLayout root;
        int senderKind;
        boolean edited;
        XenongramUi.GlassButton senderBtn;
        EditText customNameEt;
        EditText textEt;
        EditText offsetEt;
    }

    private static BatchRowHolder createBatchRow(
            Context context,
            LinearLayout container,
            List<BatchRowHolder> list,
            int initialSender,
            String initialAuthor,
            String initialText,
            int offsetSec,
            boolean initialEdited) {
        final BatchRowHolder h = new BatchRowHolder();
        h.senderKind = initialSender;
        h.edited = initialEdited;

        LinearLayout card = XenongramUi.createGlassCard(context, 10);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));
        card.setLayoutParams(clp);
        h.root = card;

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        final EditText customNameEt = XenongramUi.createGlassInput(context, "Имя автора", initialAuthor, false);
        customNameEt.setVisibility(h.senderKind == XenongramFakeStore.SENDER_CUSTOM_NAME ? View.VISIBLE : View.GONE);
        h.customNameEt = customNameEt;

        XenongramUi.GlassButton senderBtn = new XenongramUi.GlassButton(
                context,
                senderLabel(h.senderKind),
                h.senderKind == XenongramFakeStore.SENDER_ME
                        ? XenongramUi.GlassButton.STYLE_PRIMARY
                        : XenongramUi.GlassButton.STYLE_GLASS);
        senderBtn.setMinimumHeight(AndroidUtilities.dp(34));
        senderBtn.setPadding(AndroidUtilities.dp(10), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(6));
        senderBtn.setOnClickListener(v -> {
            if (h.senderKind == XenongramFakeStore.SENDER_PARTNER) {
                h.senderKind = XenongramFakeStore.SENDER_ME;
            } else if (h.senderKind == XenongramFakeStore.SENDER_ME) {
                h.senderKind = XenongramFakeStore.SENDER_CUSTOM_NAME;
            } else {
                h.senderKind = XenongramFakeStore.SENDER_PARTNER;
            }
            senderBtn.setText(senderLabel(h.senderKind));
            senderBtn.setButtonStyle(h.senderKind == XenongramFakeStore.SENDER_ME
                    ? XenongramUi.GlassButton.STYLE_PRIMARY
                    : XenongramUi.GlassButton.STYLE_GLASS);
            customNameEt.setVisibility(h.senderKind == XenongramFakeStore.SENDER_CUSTOM_NAME ? View.VISIBLE : View.GONE);
        });
        h.senderBtn = senderBtn;
        top.addView(senderBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText offsetEt = XenongramUi.createGlassInput(context, "+сек", String.valueOf(offsetSec), false);
        offsetEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        offsetEt.setGravity(Gravity.CENTER);
        offsetEt.setPadding(AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6), AndroidUtilities.dp(6));
        h.offsetEt = offsetEt;
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(AndroidUtilities.dp(62), AndroidUtilities.dp(34));
        olp.setMargins(AndroidUtilities.dp(6), 0, AndroidUtilities.dp(5), 0);
        top.addView(offsetEt, olp);

        XenongramUi.GlassIconPill editMarkPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_edit, "Пометка изм.");
        editMarkPill.setActive(h.edited);
        editMarkPill.setOnClickListener(v -> {
            h.edited = !h.edited;
            editMarkPill.setActive(h.edited);
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(AndroidUtilities.dp(34), AndroidUtilities.dp(34));
        elp.setMargins(0, 0, AndroidUtilities.dp(5), 0);
        top.addView(editMarkPill, elp);

        XenongramUi.GlassIconPill dupPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_copy, "Дублировать");
        dupPill.setOnClickListener(v -> {
            int curOff = 0;
            try { curOff = Integer.parseInt(offsetEt.getText().toString().trim()); } catch (Throwable ignored) {}
            BatchRowHolder copy = createBatchRow(
                    context, container, list, h.senderKind,
                    customNameEt.getText().toString(),
                    h.textEt.getText().toString(),
                    curOff + 30, h.edited);
            int idx = list.indexOf(h);
            if (idx >= 0 && idx < list.size() - 1) {
                list.add(idx + 1, copy);
                container.addView(copy.root, idx + 1);
            } else {
                list.add(copy);
                container.addView(copy.root);
            }
        });
        LinearLayout.LayoutParams dplp = new LinearLayout.LayoutParams(AndroidUtilities.dp(34), AndroidUtilities.dp(34));
        dplp.setMargins(0, 0, AndroidUtilities.dp(5), 0);
        top.addView(dupPill, dplp);

        XenongramUi.GlassIconPill delPill = new XenongramUi.GlassIconPill(context, R.drawable.msg_close, "Удалить");
        delPill.setOnClickListener(v -> {
            container.removeView(card);
            list.remove(h);
        });
        top.addView(delPill, new LinearLayout.LayoutParams(AndroidUtilities.dp(34), AndroidUtilities.dp(34)));
        card.addView(top);
        card.addView(customNameEt, makeTopMarginLp(6));

        EditText textEt = XenongramUi.createGlassInput(context, "Текст реплики", initialText, true);
        h.textEt = textEt;
        card.addView(textEt, makeTopMarginLp(6));
        return h;
    }

    private static List<XenongramFakeStore.FakeMessageSpec> collectBatchSpecs(List<BatchRowHolder> rows) {
        List<XenongramFakeStore.FakeMessageSpec> out = new ArrayList<>();
        for (BatchRowHolder r : rows) {
            String t = r.textEt.getText().toString().trim();
            if (TextUtils.isEmpty(t)) continue;
            XenongramFakeStore.FakeMessageSpec s = new XenongramFakeStore.FakeMessageSpec();
            s.senderKind = r.senderKind;
            s.customAuthorName = r.customNameEt.getText().toString().trim();
            s.text = t;
            s.markRead = true;
            s.edited = r.edited;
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
        if (kind == XenongramFakeStore.SENDER_ME) return "От меня";
        if (kind == XenongramFakeStore.SENDER_CUSTOM_NAME) return "Своё имя";
        return "Собеседник";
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
