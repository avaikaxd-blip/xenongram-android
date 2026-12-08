package org.xenongram;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Xenongram Fake SMS & Batch Chat Template Engine for Android.
 * Injects genuine local TLRPC.TL_message items directly into Telegram's MessagesStorage
 * and live ChatActivity feed, tracks fake IDs persistently, and supports reusable
 * multi-message conversation templates.
 */
public final class XenongramFakeStore {

    public static final int SENDER_PARTNER = 0;
    public static final int SENDER_ME = 1;
    public static final int SENDER_CUSTOM_NAME = 2;

    public static final class FakeMessageSpec {
        public int senderKind = SENDER_PARTNER;
        public String customAuthorName = "";
        public String text = "";
        public int dateUnix = 0; // 0 = now + offsetSeconds
        public int offsetSeconds = 0;
        public boolean markRead = true;
        public boolean edited = false;
        public int replyToMsgId = 0;
        public int replyToBatchIndex = -1;
    }

    public static final class FakeTemplate {
        public String id = "";
        public String name = "";
        public final List<FakeMessageSpec> messages = new ArrayList<>();
    }

    private static volatile boolean loaded = false;
    private static int nextLocalFakeId = 1_900_000_000;
    private static final Map<Long, List<Integer>> FAKE_IDS_BY_DIALOG = new HashMap<>();
    private static final List<FakeTemplate> TEMPLATES = new ArrayList<>();

    private XenongramFakeStore() {}

    private static File idsFile() {
        return new File(XenongramConfig.getDataDir(), "fake_ids.json");
    }

    private static File templatesFile() {
        return new File(XenongramConfig.getDataDir(), "fake_templates.json");
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        loadIds();
        loadTemplates();
    }

    private static void loadIds() {
        File f = idsFile();
        if (!f.exists()) return;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf);
            if (n <= 0) return;
            JSONObject root = new JSONObject(new String(buf, 0, n, StandardCharsets.UTF_8));
            nextLocalFakeId = Math.max(1_900_000_000, root.optInt("nextId", 1_900_000_000));
            JSONObject map = root.optJSONObject("dialogs");
            if (map != null) {
                Iterator<String> it = map.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    long did = Long.parseLong(k);
                    JSONArray arr = map.optJSONArray(k);
                    if (arr == null) continue;
                    List<Integer> list = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        list.add(arr.optInt(i));
                    }
                    FAKE_IDS_BY_DIALOG.put(did, list);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static synchronized void saveIds() {
        try {
            JSONObject root = new JSONObject();
            root.put("nextId", nextLocalFakeId);
            JSONObject map = new JSONObject();
            for (Map.Entry<Long, List<Integer>> e : FAKE_IDS_BY_DIALOG.entrySet()) {
                JSONArray arr = new JSONArray();
                for (Integer id : e.getValue()) {
                    arr.put(id.intValue());
                }
                map.put(String.valueOf(e.getKey()), arr);
            }
            root.put("dialogs", map);
            try (FileOutputStream fos = new FileOutputStream(idsFile())) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    private static void loadTemplates() {
        TEMPLATES.clear();
        File f = templatesFile();
        if (f.exists()) {
            try (FileInputStream fis = new FileInputStream(f)) {
                byte[] buf = new byte[(int) f.length()];
                int n = fis.read(buf);
                if (n > 0) {
                    JSONArray arr = new JSONArray(new String(buf, 0, n, StandardCharsets.UTF_8));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        FakeTemplate tpl = new FakeTemplate();
                        tpl.id = o.optString("id", "tpl_" + i);
                        tpl.name = o.optString("name", "Шаблон");
                        JSONArray msgs = o.optJSONArray("messages");
                        if (msgs != null) {
                            for (int j = 0; j < msgs.length(); j++) {
                                JSONObject m = msgs.optJSONObject(j);
                                if (m == null) continue;
                                FakeMessageSpec s = new FakeMessageSpec();
                                s.senderKind = m.optInt("senderKind", SENDER_PARTNER);
                                s.customAuthorName = m.optString("customAuthorName", "");
                                s.text = m.optString("text", "");
                                s.offsetSeconds = m.optInt("offsetSeconds", 0);
                                s.markRead = m.optBoolean("markRead", true);
                                s.edited = m.optBoolean("edited", false);
                                s.replyToBatchIndex = m.optInt("replyToBatchIndex", -1);
                                tpl.messages.add(s);
                            }
                        }
                        if (!tpl.messages.isEmpty()) {
                            TEMPLATES.add(tpl);
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (TEMPLATES.isEmpty()) {
            addDefaultTemplates();
        }
    }

    private static void addDefaultTemplates() {
        FakeTemplate t1 = new FakeTemplate();
        t1.id = "builtin_deal";
        t1.name = "Быстрый диалог (3 реплики)";
        FakeMessageSpec m1 = new FakeMessageSpec();
        m1.senderKind = SENDER_PARTNER;
        m1.text = "Привет! Всё в силе сегодня?";
        m1.offsetSeconds = -120;
        FakeMessageSpec m2 = new FakeMessageSpec();
        m2.senderKind = SENDER_ME;
        m2.text = "Да, конечно, уже на месте";
        m2.offsetSeconds = -60;
        m2.replyToBatchIndex = 0;
        FakeMessageSpec m3 = new FakeMessageSpec();
        m3.senderKind = SENDER_PARTNER;
        m3.text = "Отлично, выхожу через 2 минуты";
        m3.offsetSeconds = 0;
        t1.messages.add(m1);
        t1.messages.add(m2);
        t1.messages.add(m3);
        TEMPLATES.add(t1);
    }

    private static synchronized void saveTemplates() {
        try {
            JSONArray arr = new JSONArray();
            for (FakeTemplate tpl : TEMPLATES) {
                JSONObject o = new JSONObject();
                o.put("id", tpl.id);
                o.put("name", tpl.name);
                JSONArray msgs = new JSONArray();
                for (FakeMessageSpec s : tpl.messages) {
                    JSONObject m = new JSONObject();
                    m.put("senderKind", s.senderKind);
                    m.put("customAuthorName", s.customAuthorName == null ? "" : s.customAuthorName);
                    m.put("text", s.text == null ? "" : s.text);
                    m.put("offsetSeconds", s.offsetSeconds);
                    m.put("markRead", s.markRead);
                    m.put("edited", s.edited);
                    m.put("replyToBatchIndex", s.replyToBatchIndex);
                    msgs.put(m);
                }
                o.put("messages", msgs);
                arr.put(o);
            }
            try (FileOutputStream fos = new FileOutputStream(templatesFile())) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    public static synchronized List<FakeTemplate> getTemplates() {
        ensureLoaded();
        return new ArrayList<>(TEMPLATES);
    }

    public static synchronized void saveTemplate(String name, List<FakeMessageSpec> specs) {
        ensureLoaded();
        if (TextUtils.isEmpty(name) || specs == null || specs.isEmpty()) return;
        FakeTemplate tpl = new FakeTemplate();
        tpl.id = "tpl_" + System.currentTimeMillis();
        tpl.name = name.trim();
        tpl.messages.addAll(specs);
        TEMPLATES.add(tpl);
        saveTemplates();
    }

    public static synchronized void deleteTemplate(String id) {
        ensureLoaded();
        for (int i = TEMPLATES.size() - 1; i >= 0; i--) {
            if (TextUtils.equals(TEMPLATES.get(i).id, id)) {
                TEMPLATES.remove(i);
            }
        }
        saveTemplates();
    }

    public static synchronized int getFakeCountForDialog(long dialogId) {
        ensureLoaded();
        List<Integer> list = FAKE_IDS_BY_DIALOG.get(dialogId);
        return list != null ? list.size() : 0;
    }

    private static synchronized int allocateId(long dialogId) {
        ensureLoaded();
        int id = ++nextLocalFakeId;
        List<Integer> list = FAKE_IDS_BY_DIALOG.get(dialogId);
        if (list == null) {
            list = new ArrayList<>();
            FAKE_IDS_BY_DIALOG.put(dialogId, list);
        }
        list.add(id);
        saveIds();
        return id;
    }

    public static int injectSingle(int currentAccount, long dialogId, FakeMessageSpec spec) {
        List<FakeMessageSpec> one = new ArrayList<>(1);
        one.add(spec);
        List<Integer> ids = injectBatch(currentAccount, dialogId, one);
        return ids.isEmpty() ? 0 : ids.get(0);
    }

    public static List<Integer> injectBatch(int currentAccount, long dialogId, List<FakeMessageSpec> specs) {
        ensureLoaded();
        List<Integer> createdIds = new ArrayList<>();
        if (dialogId == 0 || specs == null || specs.isEmpty()) {
            return createdIds;
        }
        long selfId = UserConfig.getInstance(currentAccount).getClientUserId();
        int nowSec = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
        if (nowSec <= 0) {
            nowSec = (int) (System.currentTimeMillis() / 1000L);
        }

        MessagesController mc = MessagesController.getInstance(currentAccount);
        MessagesStorage ms = MessagesStorage.getInstance(currentAccount);

        ArrayList<TLRPC.Message> rawMessages = new ArrayList<>();
        ArrayList<MessageObject> msgObjects = new ArrayList<>();

        for (int i = 0; i < specs.size(); i++) {
            FakeMessageSpec spec = specs.get(i);
            if (spec == null || TextUtils.isEmpty(spec.text)) continue;

            int msgId = allocateId(dialogId);
            createdIds.add(msgId);

            TLRPC.TL_message msg = new TLRPC.TL_message();
            msg.id = msgId;
            msg.dialog_id = dialogId;
            msg.peer_id = mc.getPeer(dialogId);

            boolean outgoing = (spec.senderKind == SENDER_ME);
            msg.out = outgoing;
            msg.unread = !spec.markRead;
            msg.mentioned = false;
            msg.media_unread = false;
            msg.date = spec.dateUnix > 0 ? spec.dateUnix : (nowSec + spec.offsetSeconds);

            TLRPC.TL_peerUser fromPeer = new TLRPC.TL_peerUser();
            if (outgoing) {
                fromPeer.user_id = selfId;
            } else if (DialogObject.isUserDialog(dialogId)) {
                fromPeer.user_id = dialogId;
            } else {
                fromPeer.user_id = selfId;
            }
            msg.from_id = fromPeer;
            msg.flags |= 256; // has from_id

            String body = spec.text.trim();
            if (spec.senderKind == SENDER_CUSTOM_NAME && !TextUtils.isEmpty(spec.customAuthorName)) {
                body = spec.customAuthorName.trim() + ":\n" + body;
            }
            msg.message = body;
            msg.media = new TLRPC.TL_messageMediaEmpty();

            if (spec.edited) {
                msg.edit_date = msg.date + 5;
                msg.flags |= 32768;
            }

            int replyId = spec.replyToMsgId;
            if (replyId == 0 && spec.replyToBatchIndex >= 0 && spec.replyToBatchIndex < createdIds.size() - 1) {
                replyId = createdIds.get(spec.replyToBatchIndex);
            }
            if (replyId != 0) {
                TLRPC.TL_messageReplyHeader rh = new TLRPC.TL_messageReplyHeader();
                rh.flags |= 16;
                rh.reply_to_msg_id = replyId;
                msg.reply_to = rh;
                msg.flags |= 8;
            }

            rawMessages.add(msg);
            MessageObject obj = new MessageObject(currentAccount, msg, true, false);
            msgObjects.add(obj);
        }

        if (!rawMessages.isEmpty()) {
            ms.putMessages(rawMessages, true, true, false, 0, 0, 0);
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
                nc.postNotificationName(NotificationCenter.didReceiveNewMessages, dialogId, msgObjects, false, 0);
                nc.postNotificationName(NotificationCenter.dialogsNeedReload);
            });
        }
        return createdIds;
    }

    public static void clearChatFakes(int currentAccount, long dialogId) {
        ensureLoaded();
        ArrayList<Integer> ids;
        synchronized (XenongramFakeStore.class) {
            List<Integer> stored = FAKE_IDS_BY_DIALOG.remove(dialogId);
            if (stored == null || stored.isEmpty()) {
                return;
            }
            ids = new ArrayList<>(stored);
            saveIds();
        }
        MessagesStorage.getInstance(currentAccount).markMessagesAsDeleted(dialogId, ids, true, false, 0, 0);
        long channelId = DialogObject.isChatDialog(dialogId) ? -dialogId : 0L;
        AndroidUtilities.runOnUIThread(() -> {
            NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
            nc.postNotificationName(NotificationCenter.messagesDeleted, ids, channelId, 0);
            nc.postNotificationName(NotificationCenter.dialogsNeedReload);
        });
    }
}
