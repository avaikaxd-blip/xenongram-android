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
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Xenongram Fake SMS & Batch Chat Template Engine for Android (Desktop v7 Parity).
 *
 * CRITICAL ARCHITECTURE:
 * - Uses pure session-RAM storage with negative local message IDs (-1_900_000_001 downwards)
 *   and send_state = MESSAGE_SEND_STATE_SENT (0).
 * - NEVER writes synthetic positive IDs into SQLite MessagesStorage, completely preventing
 *   max_id / hole pagination corruption that previously caused chats to stall on open.
 * - Automatically heals any legacy v1/v2 positive fake_ids.json entries from SQLite once on startup.
 * - Supports real Group Participant authors, synthesized custom-named TLRPC.User peers (no ugly "Name:\n" prefix),
 *   custom external fake reply quotes, individual fake message edit/delete, and persistent batch templates.
 */
public final class XenongramFakeStore {

    public static final int SENDER_PARTNER = 0;
    public static final int SENDER_ME = 1;
    public static final int SENDER_CUSTOM_NAME = 2;
    public static final int SENDER_CHAT_PEER = 3;

    private static final int FAKE_ID_START = -1_900_000_000;

    public static final class FakeMessageSpec {
        public int senderKind = SENDER_PARTNER;
        public long senderPeerId = 0L;
        public String customAuthorName = "";
        public String text = "";
        public int dateUnix = 0;
        public int offsetSeconds = 0;
        public boolean markRead = true;
        public boolean edited = false;
        public int replyToMsgId = 0;
        public int replyToBatchIndex = -1;
        public String replyAuthor = "";
        public String replyText = "";

        public FakeMessageSpec copy() {
            FakeMessageSpec c = new FakeMessageSpec();
            c.senderKind = senderKind;
            c.senderPeerId = senderPeerId;
            c.customAuthorName = customAuthorName;
            c.text = text;
            c.dateUnix = dateUnix;
            c.offsetSeconds = offsetSeconds;
            c.markRead = markRead;
            c.edited = edited;
            c.replyToMsgId = replyToMsgId;
            c.replyToBatchIndex = replyToBatchIndex;
            c.replyAuthor = replyAuthor;
            c.replyText = replyText;
            return c;
        }
    }

    public static final class ActiveFakeEntry {
        public int msgId;
        public long dialogId;
        public FakeMessageSpec spec;
        public MessageObject messageObject;
    }

    public static final class FakeTemplate {
        public String id = "";
        public String name = "";
        public final List<FakeMessageSpec> messages = new ArrayList<>();
    }

    public static final class PeerOption {
        public final long userId;
        public final String displayName;

        public PeerOption(long userId, String displayName) {
            this.userId = userId;
            this.displayName = displayName;
        }
    }

    private static volatile boolean loaded = false;
    private static int nextLocalFakeId = FAKE_ID_START;
    private static final Map<String, List<ActiveFakeEntry>> SESSION_FAKES = new HashMap<>();
    private static final Set<Integer> HEALED_ACCOUNTS = new HashSet<>();
    private static final List<FakeTemplate> TEMPLATES = new ArrayList<>();

    private XenongramFakeStore() {}

    private static File legacyIdsFile() {
        return new File(XenongramConfig.getDataDir(), "fake_ids.json");
    }

    private static File templatesFile() {
        return new File(XenongramConfig.getDataDir(), "fake_templates.json");
    }

    private static String bucketKey(int account, long dialogId) {
        return account + ":" + dialogId;
    }

    public static boolean isFakeMessageId(int msgId) {
        return msgId <= FAKE_ID_START;
    }

    public static boolean isFakeMessage(MessageObject obj) {
        return obj != null && isFakeMessageId(obj.getId());
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        loadTemplates();
    }

    /**
     * Cleans out any legacy positive (> 1_900_000_000) SQLite fake messages created by v1.0-v2.0
     * so previously affected chats never hit history-hole pagination stalls.
     */
    public static synchronized void healLegacySqliteFakes(final int currentAccount) {
        ensureLoaded();
        if (HEALED_ACCOUNTS.contains(currentAccount)) {
            return;
        }
        HEALED_ACCOUNTS.add(currentAccount);
        File f = legacyIdsFile();
        if (!f.exists()) {
            return;
        }
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf);
            if (n > 0) {
                JSONObject root = new JSONObject(new String(buf, 0, n, StandardCharsets.UTF_8));
                JSONObject map = root.optJSONObject("dialogs");
                if (map != null) {
                    Iterator<String> it = map.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        long did = Long.parseLong(k);
                        JSONArray arr = map.optJSONArray(k);
                        if (arr == null || arr.length() == 0) continue;
                        ArrayList<Integer> ids = new ArrayList<>();
                        for (int i = 0; i < arr.length(); i++) {
                            int id = arr.optInt(i, 0);
                            if (id > 0) ids.add(id);
                        }
                        if (!ids.isEmpty()) {
                            MessagesStorage.getInstance(currentAccount).markMessagesAsDeleted(did, ids, true, false, 0, 0);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                // Remove legacy SQLite fake ID tracker once healed
                f.delete();
            } catch (Throwable ignored) {}
        }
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
                                s.senderPeerId = m.optLong("senderPeerId", 0L);
                                s.customAuthorName = m.optString("customAuthorName", "");
                                s.text = m.optString("text", "");
                                s.offsetSeconds = m.optInt("offsetSeconds", 0);
                                s.markRead = m.optBoolean("markRead", true);
                                s.edited = m.optBoolean("edited", false);
                                s.replyToBatchIndex = m.optInt("replyToBatchIndex", -1);
                                s.replyAuthor = m.optString("replyAuthor", "");
                                s.replyText = m.optString("replyText", "");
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
                    m.put("senderPeerId", s.senderPeerId);
                    m.put("customAuthorName", s.customAuthorName == null ? "" : s.customAuthorName);
                    m.put("text", s.text == null ? "" : s.text);
                    m.put("offsetSeconds", s.offsetSeconds);
                    m.put("markRead", s.markRead);
                    m.put("edited", s.edited);
                    m.put("replyToBatchIndex", s.replyToBatchIndex);
                    m.put("replyAuthor", s.replyAuthor == null ? "" : s.replyAuthor);
                    m.put("replyText", s.replyText == null ? "" : s.replyText);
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
        for (FakeMessageSpec s : specs) {
            tpl.messages.add(s.copy());
        }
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

    public static synchronized int getFakeCountForDialog(int currentAccount, long dialogId) {
        ensureLoaded();
        List<ActiveFakeEntry> list = SESSION_FAKES.get(bucketKey(currentAccount, dialogId));
        return list != null ? list.size() : 0;
    }

    public static synchronized ActiveFakeEntry getFakeEntry(int currentAccount, long dialogId, int msgId) {
        ensureLoaded();
        List<ActiveFakeEntry> list = SESSION_FAKES.get(bucketKey(currentAccount, dialogId));
        if (list == null) return null;
        for (ActiveFakeEntry e : list) {
            if (e.msgId == msgId) return e;
        }
        return null;
    }

    /**
     * Collects known group/megagroup participants for the Desktop-parity Participant Picker in Fake SMS.
     */
    public static List<PeerOption> getGroupParticipants(int currentAccount, long dialogId) {
        List<PeerOption> out = new ArrayList<>();
        if (!DialogObject.isChatDialog(dialogId)) {
            return out;
        }
        long selfId = UserConfig.getInstance(currentAccount).getClientUserId();
        MessagesController mc = MessagesController.getInstance(currentAccount);
        TLRPC.ChatFull full = mc.getChatFull(-dialogId);
        Set<Long> seen = new HashSet<>();
        if (full != null && full.participants != null && full.participants.participants != null) {
            for (int i = 0; i < full.participants.participants.size(); i++) {
                TLRPC.ChatParticipant cp = full.participants.participants.get(i);
                if (cp == null || cp.user_id == 0 || cp.user_id == selfId || !seen.add(cp.user_id)) continue;
                TLRPC.User u = mc.getUser(cp.user_id);
                if (u != null && !UserObject.isDeleted(u)) {
                    String n = UserObject.getUserName(u);
                    if (!TextUtils.isEmpty(n)) {
                        out.add(new PeerOption(u.id, n));
                    }
                }
                if (out.size() >= 16) break;
            }
        }
        return out;
    }

    /**
     * Synthesizes an in-memory TLRPC.TL_user for custom author names (1:1 like Desktop Data::FakePeerIdForJustName)
     * so Telegram natively renders the custom author header & colored initials avatar without polluting message text.
     */
    private static long resolveOrCreateCustomAuthorUserId(int currentAccount, String authorName) {
        String clean = authorName == null ? "" : authorName.trim();
        if (clean.isEmpty()) {
            clean = "Telegram";
        }
        long hash = (clean.hashCode() & 0x7FFFFFFFL);
        long fakeUserId = 7_700_000_000L + (hash % 200_000_000L);
        MessagesController mc = MessagesController.getInstance(currentAccount);
        TLRPC.TL_user u = new TLRPC.TL_user();
        u.id = fakeUserId;
        String[] parts = clean.split("\\s+", 2);
        u.first_name = parts[0];
        u.last_name = parts.length > 1 ? parts[1] : "";
        u.flags |= 1 | 2;
        mc.putUser(u, true);
        return fakeUserId;
    }

    private static synchronized int allocateNegativeId() {
        return --nextLocalFakeId;
    }

    private static MessageObject buildMessageObject(
            int currentAccount,
            long dialogId,
            int msgId,
            FakeMessageSpec spec,
            int nowSec,
            Map<Integer, MessageObject> batchLookup) {
        long selfId = UserConfig.getInstance(currentAccount).getClientUserId();
        MessagesController mc = MessagesController.getInstance(currentAccount);

        TLRPC.TL_message msg = new TLRPC.TL_message();
        msg.id = msgId;
        msg.dialog_id = dialogId;
        msg.peer_id = mc.getPeer(dialogId);
        msg.send_state = MessageObject.MESSAGE_SEND_STATE_SENT;

        boolean outgoing = (spec.senderKind == SENDER_ME);
        msg.out = outgoing;
        msg.unread = !spec.markRead;
        msg.mentioned = false;
        msg.media_unread = false;
        msg.date = spec.dateUnix > 0 ? spec.dateUnix : (nowSec + spec.offsetSeconds);

        if (spec.senderKind == SENDER_CUSTOM_NAME && !TextUtils.isEmpty(spec.customAuthorName)) {
            TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
            fp.user_id = resolveOrCreateCustomAuthorUserId(currentAccount, spec.customAuthorName);
            msg.from_id = fp;
            msg.flags |= 256;
        } else if (outgoing) {
            TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
            fp.user_id = selfId;
            msg.from_id = fp;
            msg.flags |= 256;
        } else if (spec.senderKind == SENDER_CHAT_PEER && spec.senderPeerId > 0) {
            TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
            fp.user_id = spec.senderPeerId;
            msg.from_id = fp;
            msg.flags |= 256;
        } else if (DialogObject.isUserDialog(dialogId)) {
            TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
            fp.user_id = dialogId;
            msg.from_id = fp;
            msg.flags |= 256;
        } else if (DialogObject.isChatDialog(dialogId)) {
            List<PeerOption> members = getGroupParticipants(currentAccount, dialogId);
            if (!members.isEmpty()) {
                TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
                fp.user_id = members.get(0).userId;
                msg.from_id = fp;
                msg.flags |= 256;
            } else {
                TLRPC.Chat chat = mc.getChat(-dialogId);
                if (chat != null && ChatObjectSafeIsChannel(chat)) {
                    TLRPC.TL_peerChannel pc = new TLRPC.TL_peerChannel();
                    pc.channel_id = -dialogId;
                    msg.from_id = pc;
                    msg.flags |= 256;
                } else {
                    TLRPC.TL_peerUser fp = new TLRPC.TL_peerUser();
                    fp.user_id = resolveOrCreateCustomAuthorUserId(currentAccount, chat != null ? chat.title : "Участник");
                    msg.from_id = fp;
                    msg.flags |= 256;
                }
            }
        }

        msg.message = spec.text != null ? spec.text.trim() : "";
        msg.media = new TLRPC.TL_messageMediaEmpty();

        if (spec.edited) {
            msg.edit_date = msg.date + 5;
            msg.flags |= 32768;
        }

        MessageObject externalReplyObj = null;
        int replyId = spec.replyToMsgId;
        if (replyId != 0) {
            TLRPC.TL_messageReplyHeader rh = new TLRPC.TL_messageReplyHeader();
            rh.flags |= 16;
            rh.reply_to_msg_id = replyId;
            msg.reply_to = rh;
            msg.flags |= 8;
            if (batchLookup != null) {
                externalReplyObj = batchLookup.get(replyId);
            }
        } else if (!TextUtils.isEmpty(spec.replyText) || !TextUtils.isEmpty(spec.replyAuthor)) {
            int synthReplyId = allocateNegativeId();
            TLRPC.TL_message rMsg = new TLRPC.TL_message();
            rMsg.id = synthReplyId;
            rMsg.dialog_id = dialogId;
            rMsg.peer_id = mc.getPeer(dialogId);
            rMsg.send_state = MessageObject.MESSAGE_SEND_STATE_SENT;
            rMsg.date = Math.max(1, msg.date - 60);
            rMsg.message = !TextUtils.isEmpty(spec.replyText) ? spec.replyText.trim() : " ";
            rMsg.media = new TLRPC.TL_messageMediaEmpty();
            TLRPC.TL_peerUser rFrom = new TLRPC.TL_peerUser();
            if (!TextUtils.isEmpty(spec.replyAuthor)) {
                rFrom.user_id = resolveOrCreateCustomAuthorUserId(currentAccount, spec.replyAuthor);
            } else if (DialogObject.isUserDialog(dialogId)) {
                rFrom.user_id = dialogId;
            } else {
                rFrom.user_id = selfId;
            }
            rMsg.from_id = rFrom;
            rMsg.flags |= 256;
            externalReplyObj = new MessageObject(currentAccount, rMsg, false, false);

            TLRPC.TL_messageReplyHeader rh = new TLRPC.TL_messageReplyHeader();
            rh.flags |= 16;
            rh.reply_to_msg_id = synthReplyId;
            msg.reply_to = rh;
            msg.flags |= 8;
        }

        MessageObject obj = new MessageObject(currentAccount, msg, true, false);
        if (externalReplyObj != null) {
            obj.replyMessageObject = externalReplyObj;
        }
        return obj;
    }

    private static boolean ChatObjectSafeIsChannel(TLRPC.Chat chat) {
        return chat instanceof TLRPC.TL_channel && !chat.megagroup;
    }

    public static int injectSingle(int currentAccount, long dialogId, FakeMessageSpec spec) {
        List<FakeMessageSpec> one = new ArrayList<>(1);
        one.add(spec);
        List<Integer> ids = injectBatch(currentAccount, dialogId, one);
        return ids.isEmpty() ? 0 : ids.get(0);
    }

    public static List<Integer> injectBatch(final int currentAccount, final long dialogId, List<FakeMessageSpec> specs) {
        ensureLoaded();
        healLegacySqliteFakes(currentAccount);
        List<Integer> createdIds = new ArrayList<>();
        if (dialogId == 0 || specs == null || specs.isEmpty()) {
            return createdIds;
        }
        int nowSec = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
        if (nowSec <= 0) {
            nowSec = (int) (System.currentTimeMillis() / 1000L);
        }

        final ArrayList<MessageObject> msgObjects = new ArrayList<>();
        Map<Integer, MessageObject> batchLookup = new HashMap<>();

        synchronized (XenongramFakeStore.class) {
            String key = bucketKey(currentAccount, dialogId);
            List<ActiveFakeEntry> bucket = SESSION_FAKES.get(key);
            if (bucket == null) {
                bucket = new ArrayList<>();
                SESSION_FAKES.put(key, bucket);
            }
            for (ActiveFakeEntry existing : bucket) {
                batchLookup.put(existing.msgId, existing.messageObject);
            }

            for (int i = 0; i < specs.size(); i++) {
                FakeMessageSpec orig = specs.get(i);
                if (orig == null || TextUtils.isEmpty(orig.text)) continue;
                FakeMessageSpec spec = orig.copy();

                int msgId = allocateNegativeId();
                createdIds.add(msgId);

                if (spec.replyToMsgId == 0 && spec.replyToBatchIndex >= 0 && spec.replyToBatchIndex < createdIds.size() - 1) {
                    spec.replyToMsgId = createdIds.get(spec.replyToBatchIndex);
                }

                MessageObject obj = buildMessageObject(currentAccount, dialogId, msgId, spec, nowSec, batchLookup);
                batchLookup.put(msgId, obj);
                msgObjects.add(obj);

                ActiveFakeEntry entry = new ActiveFakeEntry();
                entry.msgId = msgId;
                entry.dialogId = dialogId;
                entry.spec = spec;
                entry.messageObject = obj;
                bucket.add(entry);
            }
        }

        if (!msgObjects.isEmpty()) {
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
                nc.postNotificationName(NotificationCenter.didReceiveNewMessages, dialogId, msgObjects, false, 0);
            });
        }
        return createdIds;
    }

    /**
     * Updates an existing fake message in-place (Desktop UpdateLocalFakeMessage parity).
     */
    public static void updateFakeMessage(final int currentAccount, final long dialogId, final int msgId, FakeMessageSpec newSpec) {
        ensureLoaded();
        if (dialogId == 0 || newSpec == null || TextUtils.isEmpty(newSpec.text)) return;
        int nowSec = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
        if (nowSec <= 0) nowSec = (int) (System.currentTimeMillis() / 1000L);

        final ArrayList<MessageObject> replaced = new ArrayList<>(1);
        synchronized (XenongramFakeStore.class) {
            List<ActiveFakeEntry> bucket = SESSION_FAKES.get(bucketKey(currentAccount, dialogId));
            if (bucket == null) return;
            Map<Integer, MessageObject> lookup = new HashMap<>();
            for (ActiveFakeEntry e : bucket) lookup.put(e.msgId, e.messageObject);

            for (ActiveFakeEntry e : bucket) {
                if (e.msgId == msgId) {
                    FakeMessageSpec cp = newSpec.copy();
                    if (cp.dateUnix <= 0 && e.messageObject != null && e.messageObject.messageOwner != null) {
                        cp.dateUnix = e.messageObject.messageOwner.date;
                    }
                    MessageObject updatedObj = buildMessageObject(currentAccount, dialogId, msgId, cp, nowSec, lookup);
                    e.spec = cp;
                    e.messageObject = updatedObj;
                    replaced.add(updatedObj);
                    break;
                }
            }
        }
        if (!replaced.isEmpty()) {
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
                nc.postNotificationName(NotificationCenter.replaceMessagesObjects, dialogId, replaced, false);
            });
        }
    }

    /**
     * Deletes a single fake message from the chat (Desktop RemoveLocalFakeMessage parity).
     */
    public static void deleteSingleFake(final int currentAccount, final long dialogId, final int msgId) {
        ensureLoaded();
        boolean removed = false;
        synchronized (XenongramFakeStore.class) {
            List<ActiveFakeEntry> bucket = SESSION_FAKES.get(bucketKey(currentAccount, dialogId));
            if (bucket != null) {
                for (int i = bucket.size() - 1; i >= 0; i--) {
                    if (bucket.get(i).msgId == msgId) {
                        bucket.remove(i);
                        removed = true;
                    }
                }
            }
        }
        if (removed) {
            final ArrayList<Integer> ids = new ArrayList<>(1);
            ids.add(msgId);
            final long channelId = DialogObject.isChatDialog(dialogId) ? -dialogId : 0L;
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
                nc.postNotificationName(NotificationCenter.messagesDeleted, ids, channelId, 0);
            });
        }
    }

    public static void clearChatFakes(final int currentAccount, final long dialogId) {
        ensureLoaded();
        healLegacySqliteFakes(currentAccount);
        final ArrayList<Integer> ids = new ArrayList<>();
        synchronized (XenongramFakeStore.class) {
            List<ActiveFakeEntry> stored = SESSION_FAKES.remove(bucketKey(currentAccount, dialogId));
            if (stored != null) {
                for (ActiveFakeEntry e : stored) {
                    ids.add(e.msgId);
                }
            }
        }
        if (!ids.isEmpty()) {
            final long channelId = DialogObject.isChatDialog(dialogId) ? -dialogId : 0L;
            AndroidUtilities.runOnUIThread(() -> {
                NotificationCenter nc = AccountInstance.getInstance(currentAccount).getNotificationCenter();
                nc.postNotificationName(NotificationCenter.messagesDeleted, ids, channelId, 0);
            });
        }
    }

    /**
     * Returns active session fake MessageObjects for a dialog so ChatActivity can merge them
     * seamlessly when re-entering a chat without ever touching SQLite.
     */
    public static synchronized List<MessageObject> getActiveMessagesForDialog(int currentAccount, long dialogId) {
        ensureLoaded();
        List<ActiveFakeEntry> list = SESSION_FAKES.get(bucketKey(currentAccount, dialogId));
        if (list == null || list.isEmpty()) {
            return null;
        }
        List<MessageObject> out = new ArrayList<>(list.size());
        for (ActiveFakeEntry e : list) {
            if (e.messageObject != null) {
                out.add(e.messageObject);
            }
        }
        return out;
    }
}
