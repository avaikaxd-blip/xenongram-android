package org.xenongram;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Xenongram Native TON Rent Checker for Android.
 * Supports +888 Anonymous Numbers (7-digit & 11-digit), @username Fragment collectibles,
 * and Telegram NFT Star Gifts. Backed by Rust xenongram_core (SHA-256 index, 4 Marketapp
 * contract code hashes, and BOC rental timestamp parser).
 */
public final class XenongramRentChecker {

    public enum AssetKind {
        PHONE,
        USERNAME,
        GIFT
    }

    public enum RentStatus {
        RENTED_ACTIVE,
        RENTED_PENDING,
        RENTED_EXPIRED,
        RENTED_UNKNOWN_DATES,
        NOT_RENTED,
        NOT_FOUND,
        ERROR
    }

    public static final class RentResult {
        public AssetKind kind = AssetKind.GIFT;
        public RentStatus status = RentStatus.NOT_FOUND;
        public String provider = "";
        public String nftAddress = "";
        public String ownerAddress = "";
        public long startUnix = 0;
        public long endUnix = 0;
        public String error = "";
        public long fetchedAtMs = 0;
    }

    public interface Callback {
        void onResult(RentResult result);
    }

    private static final String FRAGMENT_NUMBERS_COLLECTION =
            "EQAOQdwdw8kGftJCSFgOErM1mBjYPe4DBPq8-AhF6vr9si5N";
    private static final String FRAGMENT_USERNAMES_COLLECTION =
            "EQCA14o1-VWhS2efqoh_9M1b_A9DtKTuoqfmkn83AbJzwnPi";
    private static final long CACHE_TTL_MS = 10L * 60L * 1000L;

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, RentResult> CACHE = new LinkedHashMap<String, RentResult>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Entry<String, RentResult> eldest) {
            return size() > 128;
        }
    };

    private XenongramRentChecker() {}

    public static boolean isCyrillicLocale() {
        String lang = Locale.getDefault().getLanguage();
        return "ru".equals(lang) || "uk".equals(lang) || "be".equals(lang) || "kk".equals(lang);
    }

    public static String fieldLabel(AssetKind kind) {
        boolean ru = isCyrillicLocale();
        switch (kind) {
            case PHONE: return ru ? "Аренда номера" : "Number Rent";
            case USERNAME: return ru ? "Аренда юзернейма" : "Username Rent";
            default: return ru ? "Аренда NFT" : "NFT Rent";
        }
    }

    public static String loadingText(AssetKind kind) {
        boolean ru = isCyrillicLocale();
        switch (kind) {
            case PHONE: return ru ? "Проверка аренды номера в TON..." : "Checking number rental in TON...";
            case USERNAME: return ru ? "Проверка аренды юзернейма в TON..." : "Checking username rental in TON...";
            default: return ru ? "Проверка аренды NFT в TON..." : "Checking NFT rental in TON...";
        }
    }

    public static String formatDateTime(long unixSeconds) {
        if (unixSeconds <= 0) {
            return "";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
        sdf.setTimeZone(TimeZone.getDefault());
        return sdf.format(new Date(unixSeconds * 1000L));
    }

    public static String formatRemaining(long endUnix) {
        if (endUnix <= 0) {
            return "";
        }
        long now = System.currentTimeMillis() / 1000L;
        long diff = endUnix - now;
        if (diff <= 0) {
            return "";
        }
        boolean ru = isCyrillicLocale();
        long days = diff / 86400L;
        long hours = (diff % 86400L) / 3600L;
        long mins = (diff % 3600L) / 60L;
        if (days > 0) {
            return ru ? (days + " д. " + hours + " ч.") : (days + "d " + hours + "h");
        }
        if (hours > 0) {
            return ru ? (hours + " ч. " + mins + " мин.") : (hours + "h " + mins + "m");
        }
        return ru ? (Math.max(1L, mins) + " мин.") : (Math.max(1L, mins) + "m");
    }

    private static String assetNoun(AssetKind kind, boolean ru) {
        switch (kind) {
            case PHONE: return ru ? "Номер" : "Number";
            case USERNAME: return ru ? "Юзернейм" : "Username";
            default: return "NFT";
        }
    }

    public static String formatResultText(RentResult r) {
        boolean ru = isCyrillicLocale();
        String noun = assetNoun(r.kind, ru);
        String prov = TextUtils.isEmpty(r.provider) ? "" : (" · " + r.provider);
        String startStr = formatDateTime(r.startUnix);
        String endStr = formatDateTime(r.endUnix);
        StringBuilder sb = new StringBuilder();
        switch (r.status) {
            case RENTED_ACTIVE: {
                sb.append(ru ? (noun + " арендован") : (noun + " is rented")).append(prov);
                String rem = formatRemaining(r.endUnix);
                if (!rem.isEmpty()) {
                    sb.append(ru ? (" (осталось " + rem + ")") : (" (" + rem + " left)"));
                }
                if (!startStr.isEmpty()) {
                    sb.append('\n').append(ru ? "Начало: " : "Start: ").append(startStr);
                }
                if (!endStr.isEmpty()) {
                    sb.append('\n').append(ru ? "Закончится: " : "Ends: ").append(endStr);
                }
                break;
            }
            case RENTED_PENDING: {
                sb.append(ru ? (noun + " арендован (ожидает старта)") : (noun + " rented (pending)")).append(prov);
                if (!startStr.isEmpty()) {
                    sb.append('\n').append(ru ? "Начало: " : "Start: ").append(startStr);
                }
                if (!endStr.isEmpty()) {
                    sb.append('\n').append(ru ? "Закончится: " : "Ends: ").append(endStr);
                }
                break;
            }
            case RENTED_EXPIRED: {
                sb.append(ru ? (noun + " — аренда завершена") : (noun + " — rental expired")).append(prov);
                if (!endStr.isEmpty()) {
                    sb.append('\n').append(ru ? "Закончилась: " : "Ended: ").append(endStr);
                }
                break;
            }
            case RENTED_UNKNOWN_DATES: {
                sb.append(ru ? (noun + " арендован") : (noun + " is rented")).append(prov);
                break;
            }
            case NOT_RENTED:
            case NOT_FOUND: {
                sb.append(ru ? (noun + " не в аренде") : (noun + " is not rented"));
                break;
            }
            default: {
                sb.append(ru ? "Не удалось проверить аренду" : "Unable to check rental");
                if (!TextUtils.isEmpty(r.error)) {
                    sb.append(": ").append(r.error);
                }
                break;
            }
        }
        return sb.toString();
    }

    public static void checkAsync(
            AssetKind kind,
            String key,
            String nftAddress,
            String ownerAddress,
            Callback callback) {
        if (!XenongramConfig.isRentCheckerEnabled() || callback == null) {
            return;
        }
        final String cleanKey = key == null ? "" : key.trim();
        final String cleanNft = nftAddress == null ? "" : nftAddress.trim();
        final String cleanOwner = ownerAddress == null ? "" : ownerAddress.trim();
        final String cacheKey = kind.name() + "|" + cleanKey.toLowerCase(Locale.US) + "|" + cleanNft;

        synchronized (CACHE) {
            RentResult cached = CACHE.get(cacheKey);
            if (cached != null && (System.currentTimeMillis() - cached.fetchedAtMs) < CACHE_TTL_MS) {
                MAIN.post(() -> callback.onResult(cached));
                return;
            }
        }

        EXEC.execute(() -> {
            RentResult res = checkBlocking(kind, cleanKey, cleanNft, cleanOwner);
            res.fetchedAtMs = System.currentTimeMillis();
            if (res.status != RentStatus.ERROR) {
                synchronized (CACHE) {
                    CACHE.put(cacheKey, res);
                }
            }
            MAIN.post(() -> callback.onResult(res));
        });
    }

    private static RentResult checkBlocking(
            AssetKind kind,
            String key,
            String knownNftAddress,
            String knownOwnerAddress) {
        RentResult out = new RentResult();
        out.kind = kind;
        try {
            String nftAddr = knownNftAddress;
            String ownerAddr = knownOwnerAddress;

            if (TextUtils.isEmpty(nftAddr)) {
                if (kind == AssetKind.PHONE) {
                    String digits = key.replaceAll("[^0-9]", "");
                    if (!digits.isEmpty()) {
                        nftAddr = resolveFragmentNftAddress(FRAGMENT_NUMBERS_COLLECTION, digits);
                    }
                } else if (kind == AssetKind.USERNAME) {
                    String handle = key.toLowerCase(Locale.US);
                    if (handle.startsWith("@")) handle = handle.substring(1);
                    if (handle.endsWith(".t.me")) handle = handle.substring(0, handle.length() - 5);
                    if (!handle.isEmpty()) {
                        nftAddr = resolveFragmentNftAddress(FRAGMENT_USERNAMES_COLLECTION, handle);
                    }
                } else if (kind == AssetKind.GIFT && !TextUtils.isEmpty(key)) {
                    nftAddr = resolveGiftNftAddress(key);
                }
            }

            if (TextUtils.isEmpty(nftAddr)) {
                out.status = RentStatus.NOT_FOUND;
                return out;
            }
            out.nftAddress = nftAddr;

            // Fetch NFT info from TonAPI v2
            String nftUrl = "https://tonapi.io/v2/nfts/" + URLEncoder.encode(nftAddr, "UTF-8");
            String nftBody = httpGet(nftUrl);
            if (TextUtils.isEmpty(nftBody)) {
                out.status = RentStatus.ERROR;
                out.error = "TON API";
                return out;
            }
            JSONObject nftJson = new JSONObject(nftBody);
            String rawNftAddr = nftJson.optString("address", nftAddr);
            out.nftAddress = rawNftAddr;

            JSONObject ownerObj = nftJson.optJSONObject("owner");
            if (ownerObj != null) {
                String a = ownerObj.optString("address", "");
                if (!a.isEmpty()) {
                    ownerAddr = a;
                }
            }
            if (TextUtils.isEmpty(ownerAddr)) {
                out.status = RentStatus.NOT_RENTED;
                return out;
            }
            out.ownerAddress = ownerAddr;

            // Inspect owner contract via TonAPI blockchain account endpoint
            String accUrl = "https://tonapi.io/v2/blockchain/accounts/" + URLEncoder.encode(ownerAddr, "UTF-8");
            String accBody = httpGet(accUrl);
            if (TextUtils.isEmpty(accBody)) {
                out.status = RentStatus.NOT_RENTED;
                return out;
            }
            JSONObject accJson = new JSONObject(accBody);
            String codeHash = accJson.optString("code_hash", "");
            String rawCode = accJson.optString("code", "");
            String dataHex = accJson.optString("data", "");
            String accName = "";
            if (ownerObj != null) {
                accName = ownerObj.optString("name", "");
            }
            JSONArray ifaces = accJson.optJSONArray("interfaces");
            boolean looksLikeRentIface = false;
            if (ifaces != null) {
                for (int i = 0; i < ifaces.length(); i++) {
                    String s = ifaces.optString(i, "").toLowerCase(Locale.US);
                    if (s.contains("rent") || s.contains("marketapp")) {
                        looksLikeRentIface = true;
                        break;
                    }
                }
            }

            boolean isMarketapp = XenongramNative.tonIsMarketappCodeHash(codeHash)
                    || (!TextUtils.isEmpty(rawCode) && XenongramNative.tonIsMarketappCodeHex(rawCode))
                    || looksLikeRentIface
                    || accName.toLowerCase(Locale.US).contains("rent");

            if (!isMarketapp) {
                // Even if code_hash differs on a newer Marketapp version, attempt Rust BOC verify
                long[] bocDates = !TextUtils.isEmpty(dataHex)
                        ? XenongramNative.tonParseMarketappRentBoc(dataHex, rawNftAddr)
                        : null;
                if (bocDates == null) {
                    out.status = RentStatus.NOT_RENTED;
                    return out;
                }
                applyDates(out, bocDates[0], bocDates[1], "Marketapp");
                return out;
            }

            out.provider = "Marketapp";
            long[] bocDates = !TextUtils.isEmpty(dataHex)
                    ? XenongramNative.tonParseMarketappRentBoc(dataHex, rawNftAddr)
                    : null;
            if (bocDates != null && bocDates.length == 2 && (bocDates[0] > 0 || bocDates[1] > 0)) {
                applyDates(out, bocDates[0], bocDates[1], "Marketapp");
                return out;
            }

            // Fallback: inspect get_rent_info or get_sale_data on TonAPI if BOC layout changed
            long[] methodDates = queryRentGetMethod(ownerAddr);
            if (methodDates != null && (methodDates[0] > 0 || methodDates[1] > 0)) {
                applyDates(out, methodDates[0], methodDates[1], "Marketapp");
                return out;
            }

            out.status = RentStatus.RENTED_UNKNOWN_DATES;
            return out;
        } catch (Throwable t) {
            out.status = RentStatus.ERROR;
            out.error = t.getClass().getSimpleName();
            return out;
        }
    }

    private static void applyDates(RentResult out, long startUnix, long endUnix, String provider) {
        out.provider = provider;
        out.startUnix = startUnix;
        out.endUnix = endUnix;
        long now = System.currentTimeMillis() / 1000L;
        if (endUnix > 0 && endUnix <= now) {
            out.status = RentStatus.RENTED_EXPIRED;
        } else if (startUnix > now + 60L) {
            out.status = RentStatus.RENTED_PENDING;
        } else if (endUnix > now) {
            out.status = RentStatus.RENTED_ACTIVE;
        } else {
            out.status = RentStatus.RENTED_UNKNOWN_DATES;
        }
    }

    private static String resolveFragmentNftAddress(String collection, String rawIndexInput) {
        try {
            String indexHex = XenongramNative.tonNftIndexHex(rawIndexInput);
            if (TextUtils.isEmpty(indexHex)) {
                return null;
            }
            // Primary: TonAPI v2 blockchain runGetMethod
            String url = "https://tonapi.io/v2/blockchain/accounts/"
                    + URLEncoder.encode(collection, "UTF-8")
                    + "/methods/get_nft_address_by_index?args="
                    + URLEncoder.encode(indexHex, "UTF-8");
            String body = httpGet(url);
            if (!TextUtils.isEmpty(body)) {
                JSONObject j = new JSONObject(body);
                JSONObject decoded = j.optJSONObject("decoded");
                if (decoded != null) {
                    String addr = decoded.optString("address", "");
                    if (!addr.isEmpty()) {
                        return addr;
                    }
                }
                JSONArray stack = j.optJSONArray("stack");
                if (stack != null && stack.length() > 0) {
                    JSONObject item = stack.optJSONObject(0);
                    if (item != null) {
                        String cellHex = item.optString("cell", "");
                        String parsed = parseStdAddrFromBocHex(cellHex);
                        if (!TextUtils.isEmpty(parsed)) {
                            return parsed;
                        }
                    }
                }
            }

            // Secondary fallback: Toncenter v2 runGetMethod
            JSONObject payload = new JSONObject();
            payload.put("address", collection);
            payload.put("method", "get_nft_address_by_index");
            JSONArray stackReq = new JSONArray();
            JSONArray arg = new JSONArray();
            arg.put("num");
            arg.put(indexHex);
            stackReq.put(arg);
            payload.put("stack", stackReq);

            String tcBody = httpPostJson("https://toncenter.com/api/v2/runGetMethod", payload.toString());
            if (!TextUtils.isEmpty(tcBody)) {
                JSONObject tc = new JSONObject(tcBody);
                JSONObject result = tc.optJSONObject("result");
                if (result != null) {
                    JSONArray stack = result.optJSONArray("stack");
                    if (stack != null && stack.length() > 0) {
                        JSONArray entry = stack.optJSONArray(0);
                        if (entry != null && entry.length() >= 2) {
                            JSONObject cellObj = entry.optJSONObject(1);
                            if (cellObj != null) {
                                String b64 = cellObj.optString("bytes", "");
                                if (!b64.isEmpty()) {
                                    byte[] raw = Base64.decode(b64, Base64.DEFAULT);
                                    String parsed = parseStdAddrFromBocBytes(raw);
                                    if (!TextUtils.isEmpty(parsed)) {
                                        return parsed;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String resolveGiftNftAddress(String slugOrLink) {
        try {
            String slug = slugOrLink.trim();
            int idx = slug.lastIndexOf('/');
            if (idx >= 0 && idx + 1 < slug.length()) {
                slug = slug.substring(idx + 1);
            }
            if (slug.isEmpty()) {
                return null;
            }
            // Query Fragment / TonAPI search for collectible gift slug (e.g. PlushPepe-123)
            String searchName = slug.replace('-', ' ');
            String url = "https://tonapi.io/v2/nfts/search?name=" + URLEncoder.encode(searchName, "UTF-8") + "&limit=8";
            String body = httpGet(url);
            if (!TextUtils.isEmpty(body)) {
                JSONObject j = new JSONObject(body);
                JSONArray items = j.optJSONArray("nft_items");
                if (items != null) {
                    String slugLower = slug.toLowerCase(Locale.US);
                    String slugDigits = slug.replaceAll("[^0-9]", "");
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.optJSONObject(i);
                        if (item == null) continue;
                        JSONObject meta = item.optJSONObject("metadata");
                        String name = meta != null ? meta.optString("name", "") : "";
                        String normName = name.toLowerCase(Locale.US).replace("#", "").replace(" ", "").replace("-", "");
                        String normSlug = slugLower.replace("-", "");
                        if (normName.equals(normSlug) || (!slugDigits.isEmpty() && name.contains("#" + slugDigits))) {
                            String addr = item.optString("address", "");
                            if (!addr.isEmpty()) {
                                return addr;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static long[] queryRentGetMethod(String ownerAddr) {
        try {
            String url = "https://tonapi.io/v2/blockchain/accounts/"
                    + URLEncoder.encode(ownerAddr, "UTF-8")
                    + "/methods/get_rent_info";
            String body = httpGet(url);
            if (TextUtils.isEmpty(body)) return null;
            JSONObject j = new JSONObject(body);
            JSONArray stack = j.optJSONArray("stack");
            if (stack == null) return null;
            long start = 0;
            long end = 0;
            for (int i = 0; i < stack.length(); i++) {
                JSONObject item = stack.optJSONObject(i);
                if (item == null) continue;
                String numStr = item.optString("num", "");
                if (!numStr.isEmpty()) {
                    long val = parseTonHexOrDec(numStr);
                    if (val > 1_650_000_000L && val < 2_200_000_000L) {
                        if (start == 0) start = val;
                        else if (end == 0) end = val;
                    }
                }
            }
            if (start > 0 && end > 0) {
                return new long[] { Math.min(start, end), Math.max(start, end) };
            }
            if (start > 0) {
                return new long[] { 0, start };
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static long parseTonHexOrDec(String s) {
        try {
            String t = s.trim().toLowerCase(Locale.US);
            if (t.startsWith("0x")) {
                return Long.parseLong(t.substring(2), 16);
            }
            return Long.parseLong(t, 10);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String parseStdAddrFromBocHex(String hex) {
        if (TextUtils.isEmpty(hex) || (hex.length() % 2) != 0) return null;
        int len = hex.length() / 2;
        byte[] bytes = new byte[len];
        for (int i = 0; i < len; i++) {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return parseStdAddrFromBocBytes(bytes);
    }

    private static String parseStdAddrFromBocBytes(byte[] boc) {
        // Scan single-cell TVM BOC payload for addr_std prefix (10 0 + 8-bit wc + 256-bit hash = 267 bits)
        if (boc == null || boc.length < 36) return null;
        if ((boc[0] & 0xFF) != 0xB5 || (boc[1] & 0xFF) != 0xEE || (boc[2] & 0xFF) != 0x9C || (boc[3] & 0xFF) != 0x72) {
            return null;
        }
        // Standard single-cell BOC has payload in last 34 bytes (267 bits padded to 272 bits = 34 bytes)
        for (int off = 8; off + 34 <= boc.length; off++) {
            int b0 = boc[off] & 0xFF;
            // addr_std: bits [1, 0, 0] -> top 3 bits == 0b100 (0x80..0x9F)
            if ((b0 & 0xE0) == 0x80) {
                int wc = (byte) (((b0 & 0x1F) << 3) | ((boc[off + 1] & 0xFF) >>> 5));
                if (wc == 0 || wc == -1) {
                    StringBuilder sb = new StringBuilder(68);
                    sb.append(wc).append(':');
                    for (int i = 0; i < 32; i++) {
                        int hi = (boc[off + 1 + i] & 0x1F) << 3;
                        int lo = (boc[off + 2 + i] & 0xFF) >>> 5;
                        int v = (hi | lo) & 0xFF;
                        sb.append(String.format(Locale.US, "%02x", v));
                    }
                    return sb.toString();
                }
            }
        }
        return null;
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Xenongram-Android/1.0");
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : null;
            if (is == null) return null;
            return readAll(is);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String httpPostJson(String urlStr, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Xenongram-Android/1.0");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : null;
            if (is == null) return null;
            return readAll(is);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream is) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
