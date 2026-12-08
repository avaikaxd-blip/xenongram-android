package org.xenongram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.TelegramQRCodeWriter;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.LoginActivity;
import org.telegram.ui.ProxyListActivity;

import java.util.HashMap;

/**
 * Native MTProto QR-Code Login BottomSheet for Xenongram Android.
 * Uses TL_auth_exportLoginToken + TL_auth_importLoginToken (including automatic DC migration
 * and 2FA cloud password handoff) — works in 1 second with zero SMS/Play Integrity dependency.
 */
public final class XenongramQrLoginDialog {

    private XenongramQrLoginDialog() {}

    public static String describeConnectionState(int state) {
        switch (state) {
            case ConnectionsManager.ConnectionStateConnected:
            case ConnectionsManager.ConnectionStateUpdating:
                return "🟢 Подключено к серверам Telegram";
            case ConnectionsManager.ConnectionStateConnectingToProxy:
                return "🟡 Подключение через прокси...";
            case ConnectionsManager.ConnectionStateWaitingForNetwork:
                return "🔴 Нет подключения к интернету";
            default:
                return "🟡 Подключение к серверам Telegram...";
        }
    }

    public static void show(Context context, int currentAccount, LoginActivity loginActivity) {
        if (context == null || loginActivity == null) return;

        BottomSheet.Builder builder = new BottomSheet.Builder(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xFF0A0A11);
        int pad = AndroidUtilities.dp(18);
        root.setPadding(pad, AndroidUtilities.dp(16), pad, AndroidUtilities.dp(22));

        TextView title = new TextView(context);
        title.setText("Xenongram · Вход по QR-коду");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView instr = new TextView(context);
        instr.setText("1. Откройте Telegram / Xenongram на ПК или другом телефоне\n2. Настройки → Устройства → Подключить устройство\n3. Наведите камеру на этот QR-код");
        instr.setTextColor(0xCCFFFFFF);
        instr.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        instr.setGravity(Gravity.CENTER);
        instr.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(12));
        root.addView(instr);

        ImageView qrIv = new ImageView(context);
        qrIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrIv.setBackground(XenongramTheme.createGlassCardDrawable(18, XenongramTheme.withAlpha(XenongramTheme.brightAccent(), 160), false));
        int qrPad = AndroidUtilities.dp(14);
        qrIv.setPadding(qrPad, qrPad, qrPad, qrPad);
        int qrSize = AndroidUtilities.dp(240);
        root.addView(qrIv, new LinearLayout.LayoutParams(qrSize, qrSize));

        TextView statusTv = new TextView(context);
        statusTv.setText(describeConnectionState(ConnectionsManager.getInstance(currentAccount).getConnectionState()) + "\nЗапрашиваю QR-токен...");
        statusTv.setTextColor(0xDDFFFFFF);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(10));
        root.addView(statusTv);

        TextView proxyBtn = new TextView(context);
        proxyBtn.setText("🌐 Настроить прокси (если не подключается)");
        proxyBtn.setTextColor(Color.WHITE);
        proxyBtn.setGravity(Gravity.CENTER);
        proxyBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13.5f);
        proxyBtn.setTypeface(Typeface.DEFAULT_BOLD);
        proxyBtn.setPadding(AndroidUtilities.dp(14), AndroidUtilities.dp(10), AndroidUtilities.dp(14), AndroidUtilities.dp(10));
        proxyBtn.setBackground(XenongramTheme.createGlassCardDrawable(12, 0x44FFFFFF, false));

        builder.setCustomView(root);
        BottomSheet sheet = builder.create();

        proxyBtn.setOnClickListener(v -> {
            sheet.dismiss();
            loginActivity.presentFragment(new ProxyListActivity());
        });
        root.addView(proxyBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] alive = new boolean[] { true };
        final int[] activeReqId = new int[] { 0 };
        final int flags = ConnectionsManager.RequestFlagFailOnServerErrors
                | ConnectionsManager.RequestFlagWithoutLogin
                | ConnectionsManager.RequestFlagTryDifferentDc
                | ConnectionsManager.RequestFlagEnableUnauthorized;

        final Runnable[] pollTask = new Runnable[1];
        pollTask[0] = () -> {
            if (!alive[0]) return;
            ConnectionsManager cm = ConnectionsManager.getInstance(currentAccount);
            TLRPC.TL_auth_exportLoginToken req = new TLRPC.TL_auth_exportLoginToken();
            req.api_id = BuildVars.APP_ID;
            req.api_hash = BuildVars.APP_HASH;

            activeReqId[0] = cm.sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (!alive[0]) return;
                if (error != null) {
                    if (error.text != null && error.text.contains("SESSION_PASSWORD_NEEDED")) {
                        fetch2FaAndOpen(currentAccount, loginActivity, sheet, statusTv, alive);
                        return;
                    }
                    statusTv.setText(describeConnectionState(cm.getConnectionState())
                            + "\nОшибка: " + (error.text != null ? error.text : ("code " + error.code)));
                    handler.postDelayed(pollTask[0], 3000);
                    return;
                }
                handleTokenResponse(currentAccount, response, qrIv, statusTv, loginActivity, sheet, handler, pollTask[0], alive, flags);
            }), flags);
        };

        sheet.setOnDismissListener(d -> {
            alive[0] = false;
            handler.removeCallbacksAndMessages(null);
            if (activeReqId[0] != 0) {
                ConnectionsManager.getInstance(currentAccount).cancelRequest(activeReqId[0], true);
            }
        });

        sheet.show();
        pollTask[0].run();
    }

    private static void handleTokenResponse(
            int currentAccount,
            org.telegram.tgnet.TLObject response,
            ImageView qrIv,
            TextView statusTv,
            LoginActivity loginActivity,
            BottomSheet sheet,
            Handler handler,
            Runnable pollNext,
            boolean[] alive,
            int flags) {
        if (!alive[0]) return;
        ConnectionsManager cm = ConnectionsManager.getInstance(currentAccount);

        if (response instanceof TLRPC.TL_auth_loginToken) {
            TLRPC.TL_auth_loginToken tok = (TLRPC.TL_auth_loginToken) response;
            String b64 = Base64.encodeToString(tok.token, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
            String url = "tg://login?token=" + b64;
            try {
                HashMap<EncodeHintType, Object> hints = new HashMap<>();
                hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
                hints.put(EncodeHintType.MARGIN, 1);
                TelegramQRCodeWriter writer = new TelegramQRCodeWriter();
                Bitmap bmp = writer.encode(url, 560, 560, hints, null, 0.85f, 0xFFFFFFFF, 0xFF0A0A11);
                qrIv.setImageBitmap(bmp);
                statusTv.setText("🟢 QR-код готов! Отсканируйте его в Telegram.\nОжидание подтверждения...");
            } catch (Throwable t) {
                statusTv.setText("Ошибка генерации QR: " + t.getMessage());
            }
            handler.postDelayed(pollNext, 2200);
        } else if (response instanceof TLRPC.TL_auth_loginTokenMigrateTo) {
            TLRPC.TL_auth_loginTokenMigrateTo mig = (TLRPC.TL_auth_loginTokenMigrateTo) response;
            statusTv.setText("🔄 Переход на DC" + mig.dc_id + "...");
            cm.setDefaultDatacenterId(mig.dc_id);
            TLRPC.TL_auth_importLoginToken imp = new TLRPC.TL_auth_importLoginToken();
            imp.token = mig.token;
            cm.sendRequest(imp, (resp2, err2) -> AndroidUtilities.runOnUIThread(() -> {
                if (!alive[0]) return;
                if (err2 != null) {
                    if (err2.text != null && err2.text.contains("SESSION_PASSWORD_NEEDED")) {
                        fetch2FaAndOpen(currentAccount, loginActivity, sheet, statusTv, alive);
                        return;
                    }
                    statusTv.setText("Ошибка миграции DC" + mig.dc_id + ": " + err2.text);
                    handler.postDelayed(pollNext, 2500);
                    return;
                }
                handleTokenResponse(currentAccount, resp2, qrIv, statusTv, loginActivity, sheet, handler, pollNext, alive, flags);
            }), null, null, null, flags, mig.dc_id, ConnectionsManager.ConnectionTypeGeneric, true);
        } else if (response instanceof TLRPC.TL_auth_loginTokenSuccess) {
            TLRPC.TL_auth_loginTokenSuccess ok = (TLRPC.TL_auth_loginTokenSuccess) response;
            if (ok.authorization instanceof TLRPC.TL_auth_authorization) {
                alive[0] = false;
                sheet.dismiss();
                Toast.makeText(loginActivity.getParentActivity(), "Вход по QR выполнен!", Toast.LENGTH_SHORT).show();
                loginActivity.completeXenongramQrLogin((TLRPC.TL_auth_authorization) ok.authorization);
            }
        }
    }

    private static void fetch2FaAndOpen(
            int currentAccount,
            LoginActivity loginActivity,
            BottomSheet sheet,
            TextView statusTv,
            boolean[] alive) {
        statusTv.setText("🔐 Требуется облачный пароль (2FA)...");
        TL_account.getPassword req = new TL_account.getPassword();
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (resp, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (!alive[0]) return;
            if (err == null && resp instanceof TL_account.Password) {
                alive[0] = false;
                sheet.dismiss();
                loginActivity.openXenongramQrPasswordStep((TL_account.Password) resp);
            } else {
                statusTv.setText("Ошибка 2FA: " + (err != null ? err.text : "unknown"));
            }
        }), ConnectionsManager.RequestFlagFailOnServerErrors | ConnectionsManager.RequestFlagWithoutLogin);
    }
}
