package org.xenongram;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Xenongram Local Profile Studio Store for Android.
 * Persists per-user local overrides (name, bio, SCAM/FAKE exact official bio warning,
 * Frozen/Deleted state, verified/bot-verify org, Premium, +888 phone, NFT usernames,
 * custom avatar PNG, and custom NFT gifts) across app restarts.
 */
public final class XenongramProfileStore {

    public static final class CustomGiftItem {
        public String title = "";
        public int number = 1;
        public String slug = "";
        public int accentColor = 0xFFFF244C;
    }

    public static final class ProfileOverride {
        public long userId;
        public String firstName;
        public String lastName;
        public String about;
        public String anonymousPhone;
        public String nftUsernames;
        public Boolean scam;
        public Boolean fake;
        public Boolean frozen;
        public int freezeAppealDays = 14;
        public Boolean deleted;
        public Boolean verified;
        public Boolean premium;
        public String botVerifyOrg;
        public String customAvatarPath;
        public final List<CustomGiftItem> customGifts = new ArrayList<>();

        public boolean hasAnyOverride() {
            return firstName != null
                    || lastName != null
                    || about != null
                    || anonymousPhone != null
                    || nftUsernames != null
                    || scam != null
                    || fake != null
                    || frozen != null
                    || deleted != null
                    || verified != null
                    || premium != null
                    || !TextUtils.isEmpty(botVerifyOrg)
                    || !TextUtils.isEmpty(customAvatarPath)
                    || !customGifts.isEmpty();
        }
    }

    private static volatile boolean loaded = false;
    private static final Map<Long, ProfileOverride> OVERRIDES = new HashMap<>();
    private static final Map<Long, Bitmap> AVATAR_CACHE = new HashMap<>();

    private XenongramProfileStore() {}

    public static boolean isCyrillicLocale() {
        String lang = Locale.getDefault().getLanguage();
        return "ru".equals(lang) || "uk".equals(lang) || "be".equals(lang) || "kk".equals(lang);
    }

    /** Exact official Telegram SCAM warning text (1:1 match with Xenongram Desktop). */
    public static String formatScamWarningText(boolean isChannel) {
        if (isCyrillicLocale()) {
            return isChannel
                    ? "Внимание: многие пользователи пожаловались на этот канал как на мошеннический. Будьте осторожны, особенно если у вас попросят деньги."
                    : "Внимание: многие пользователи пожаловались на этот аккаунт как на мошеннический. Будьте осторожны, особенно если у вас попросят деньги.";
        }
        return isChannel
                ? "Warning: Many users reported this channel as a scam or a fake account. Please be careful, especially if it asks you for money."
                : "Warning: Many users reported this account as a scam or a fake account. Please be careful, especially if it asks you for money.";
    }

    /** Exact official Telegram FAKE warning text (1:1 match with Xenongram Desktop). */
    public static String formatFakeWarningText(boolean isChannel) {
        if (isCyrillicLocale()) {
            return isChannel
                    ? "Внимание: многие пользователи пожаловались на этот канал как на фейковый. Будьте осторожны, особенно если у вас попросят деньги."
                    : "Внимание: многие пользователи пожаловались на этот аккаунт как на фейковый. Будьте осторожны, особенно если у вас попросят деньги.";
        }
        return isChannel
                ? "Warning: Many users reported this channel as a fake account. Please be careful, especially if it asks you for money."
                : "Warning: Many users reported this account as a fake account. Please be careful, especially if it asks you for money.";
    }

    public static String formatOrganizationVerifyText(String org) {
        String clean = TextUtils.isEmpty(org) ? "Hold" : org.trim();
        return isCyrillicLocale()
                ? ("Этот пользователь верифицирован организацией «" + clean + "».")
                : ("This user was verified by the organization \"" + clean + "\".");
    }

    private static File storeFile() {
        return new File(XenongramConfig.getDataDir(), "profiles.json");
    }

    private static File avatarDir() {
        File d = new File(XenongramConfig.getDataDir(), "avatars");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        File f = storeFile();
        if (!f.exists()) return;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] data = new byte[(int) f.length()];
            int read = fis.read(data);
            if (read <= 0) return;
            JSONObject root = new JSONObject(new String(data, 0, read, StandardCharsets.UTF_8));
            Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                long uid = Long.parseLong(k);
                JSONObject o = root.optJSONObject(k);
                if (o == null) continue;
                ProfileOverride ov = new ProfileOverride();
                ov.userId = uid;
                if (o.has("firstName")) ov.firstName = o.optString("firstName", null);
                if (o.has("lastName")) ov.lastName = o.optString("lastName", null);
                if (o.has("about")) ov.about = o.optString("about", null);
                if (o.has("anonymousPhone")) ov.anonymousPhone = o.optString("anonymousPhone", null);
                if (o.has("nftUsernames")) ov.nftUsernames = o.optString("nftUsernames", null);
                if (o.has("scam")) ov.scam = o.optBoolean("scam");
                if (o.has("fake")) ov.fake = o.optBoolean("fake");
                if (o.has("frozen")) ov.frozen = o.optBoolean("frozen");
                ov.freezeAppealDays = o.optInt("freezeAppealDays", 14);
                if (o.has("deleted")) ov.deleted = o.optBoolean("deleted");
                if (o.has("verified")) ov.verified = o.optBoolean("verified");
                if (o.has("premium")) ov.premium = o.optBoolean("premium");
                if (o.has("botVerifyOrg")) ov.botVerifyOrg = o.optString("botVerifyOrg", null);
                if (o.has("customAvatarPath")) ov.customAvatarPath = o.optString("customAvatarPath", null);
                JSONArray gifts = o.optJSONArray("customGifts");
                if (gifts != null) {
                    for (int i = 0; i < gifts.length(); i++) {
                        JSONObject g = gifts.optJSONObject(i);
                        if (g == null) continue;
                        CustomGiftItem item = new CustomGiftItem();
                        item.title = g.optString("title", "Plush Pepe");
                        item.number = g.optInt("number", 1);
                        item.slug = g.optString("slug", "");
                        item.accentColor = g.optInt("accentColor", 0xFFFF244C);
                        ov.customGifts.add(item);
                    }
                }
                if (ov.hasAnyOverride()) {
                    OVERRIDES.put(uid, ov);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static synchronized void save() {
        try {
            JSONObject root = new JSONObject();
            for (Map.Entry<Long, ProfileOverride> e : OVERRIDES.entrySet()) {
                ProfileOverride ov = e.getValue();
                if (ov == null || !ov.hasAnyOverride()) continue;
                JSONObject o = new JSONObject();
                if (ov.firstName != null) o.put("firstName", ov.firstName);
                if (ov.lastName != null) o.put("lastName", ov.lastName);
                if (ov.about != null) o.put("about", ov.about);
                if (ov.anonymousPhone != null) o.put("anonymousPhone", ov.anonymousPhone);
                if (ov.nftUsernames != null) o.put("nftUsernames", ov.nftUsernames);
                if (ov.scam != null) o.put("scam", ov.scam.booleanValue());
                if (ov.fake != null) o.put("fake", ov.fake.booleanValue());
                if (ov.frozen != null) o.put("frozen", ov.frozen.booleanValue());
                o.put("freezeAppealDays", ov.freezeAppealDays);
                if (ov.deleted != null) o.put("deleted", ov.deleted.booleanValue());
                if (ov.verified != null) o.put("verified", ov.verified.booleanValue());
                if (ov.premium != null) o.put("premium", ov.premium.booleanValue());
                if (!TextUtils.isEmpty(ov.botVerifyOrg)) o.put("botVerifyOrg", ov.botVerifyOrg);
                if (!TextUtils.isEmpty(ov.customAvatarPath)) o.put("customAvatarPath", ov.customAvatarPath);
                if (!ov.customGifts.isEmpty()) {
                    JSONArray arr = new JSONArray();
                    for (CustomGiftItem g : ov.customGifts) {
                        JSONObject go = new JSONObject();
                        go.put("title", g.title);
                        go.put("number", g.number);
                        go.put("slug", g.slug);
                        go.put("accentColor", g.accentColor);
                        arr.put(go);
                    }
                    o.put("customGifts", arr);
                }
                root.put(String.valueOf(e.getKey()), o);
            }
            try (FileOutputStream fos = new FileOutputStream(storeFile())) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    public static synchronized ProfileOverride get(long userId) {
        ensureLoaded();
        return OVERRIDES.get(userId);
    }

    public static synchronized ProfileOverride getOrCreate(long userId) {
        ensureLoaded();
        ProfileOverride ov = OVERRIDES.get(userId);
        if (ov == null) {
            ov = new ProfileOverride();
            ov.userId = userId;
            OVERRIDES.put(userId, ov);
        }
        return ov;
    }

    public static synchronized void put(ProfileOverride ov) {
        ensureLoaded();
        if (ov == null) return;
        if (ov.hasAnyOverride()) {
            OVERRIDES.put(ov.userId, ov);
        } else {
            OVERRIDES.remove(ov.userId);
        }
        save();
    }

    public static synchronized void reset(long userId) {
        ensureLoaded();
        ProfileOverride old = OVERRIDES.remove(userId);
        AVATAR_CACHE.remove(userId);
        if (old != null && !TextUtils.isEmpty(old.customAvatarPath)) {
            try {
                new File(old.customAvatarPath).delete();
            } catch (Throwable ignored) {}
        }
        save();
    }

    public static synchronized String saveCustomAvatar(long userId, Bitmap bmp) {
        if (bmp == null) return null;
        try {
            File out = new File(avatarDir(), "avatar_" + userId + ".png");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
            }
            AVATAR_CACHE.put(userId, bmp);
            ProfileOverride ov = getOrCreate(userId);
            ov.customAvatarPath = out.getAbsolutePath();
            save();
            return ov.customAvatarPath;
        } catch (Throwable t) {
            return null;
        }
    }

    public static synchronized Bitmap getCustomAvatar(long userId) {
        ensureLoaded();
        Bitmap cached = AVATAR_CACHE.get(userId);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        ProfileOverride ov = OVERRIDES.get(userId);
        if (ov == null || TextUtils.isEmpty(ov.customAvatarPath)) {
            return null;
        }
        File f = new File(ov.customAvatarPath);
        if (!f.exists()) {
            return null;
        }
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp != null) {
            AVATAR_CACHE.put(userId, bmp);
        }
        return bmp;
    }

    public static boolean isLocallyDeleted(long userId) {
        ProfileOverride ov = get(userId);
        return ov != null && Boolean.TRUE.equals(ov.deleted);
    }

    public static boolean isLocallyFrozen(long userId) {
        ProfileOverride ov = get(userId);
        return ov != null && Boolean.TRUE.equals(ov.frozen);
    }

    public static String resolveDisplayName(TLRPC.User user, String fallback) {
        if (user == null) return fallback;
        ProfileOverride ov = get(user.id);
        if (ov == null) return fallback;
        if (Boolean.TRUE.equals(ov.deleted)) {
            return isCyrillicLocale() ? "Удалённый аккаунт" : "Deleted Account";
        }
        if (ov.firstName != null || ov.lastName != null) {
            String f = ov.firstName != null ? ov.firstName.trim() : (user.first_name != null ? user.first_name : "");
            String l = ov.lastName != null ? ov.lastName.trim() : (user.last_name != null ? user.last_name : "");
            String joined = (f + (l.isEmpty() ? "" : (" " + l))).trim();
            if (!joined.isEmpty()) {
                return joined;
            }
        }
        return fallback;
    }

    public static String resolveFirstName(TLRPC.User user, String fallback) {
        if (user == null) return fallback;
        ProfileOverride ov = get(user.id);
        if (ov == null) return fallback;
        if (Boolean.TRUE.equals(ov.deleted)) {
            return isCyrillicLocale() ? "Удалённый аккаунт" : "Deleted Account";
        }
        if (ov.firstName != null && !ov.firstName.trim().isEmpty()) {
            return ov.firstName.trim();
        }
        return fallback;
    }

    /**
     * Composes the effective profile Bio, automatically appending the exact official
     * SCAM/FAKE warning text, organization verification text, and frozen countdown banner
     * (1:1 match with Xenongram Desktop v7.1).
     */
    public static String resolveEffectiveBio(long userId, String serverAbout, boolean isChannel) {
        ProfileOverride ov = get(userId);
        String base = (ov != null && ov.about != null) ? ov.about : (serverAbout != null ? serverAbout : "");
        if (ov == null) {
            return base;
        }
        StringBuilder sb = new StringBuilder();
        if (Boolean.TRUE.equals(ov.scam)) {
            sb.append(formatScamWarningText(isChannel));
        } else if (Boolean.TRUE.equals(ov.fake)) {
            sb.append(formatFakeWarningText(isChannel));
        }
        if (!TextUtils.isEmpty(ov.botVerifyOrg)) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(formatOrganizationVerifyText(ov.botVerifyOrg));
        }
        if (Boolean.TRUE.equals(ov.frozen)) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(isCyrillicLocale()
                    ? ("❄️ Аккаунт заморожен. Апелляция доступна ещё " + ov.freezeAppealDays + " дн.")
                    : ("❄️ Account is frozen. Appeal available for " + ov.freezeAppealDays + " more days."));
        }
        if (!ov.customGifts.isEmpty()) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(isCyrillicLocale() ? "🎁 Коллекционные NFT подарки: " : "🎁 Collectible NFT Gifts: ");
            for (int i = 0; i < ov.customGifts.size(); i++) {
                if (i > 0) sb.append(", ");
                CustomGiftItem g = ov.customGifts.get(i);
                sb.append(g.title).append(" #").append(g.number);
            }
        }
        if (!TextUtils.isEmpty(base)) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(base);
        }
        return sb.toString();
    }

    /** Applies local flags (scam, fake, verified, premium, +888 phone) directly onto a TLRPC.User instance. */
    public static void applyToUser(TLRPC.User user) {
        if (user == null) return;
        ProfileOverride ov = get(user.id);
        if (ov == null) return;
        if (ov.scam != null) user.scam = ov.scam;
        if (ov.fake != null) user.fake = ov.fake;
        if (ov.verified != null) user.verified = ov.verified;
        if (ov.premium != null) user.premium = ov.premium;
        if (!TextUtils.isEmpty(ov.anonymousPhone)) {
            String digits = ov.anonymousPhone.replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                user.phone = digits;
            }
        }
    }
}
