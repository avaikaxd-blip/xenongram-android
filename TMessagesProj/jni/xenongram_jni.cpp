/*
 * Xenongram Android — Native JNI Bridge to xenongram_core (Rust).
 * Compiled into libxenongram.so via Android NDK CMake.
 */
#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <string>

#include "xenongram_rust/xenongram_rust.h"

#define XG_LOG_TAG "XenongramNative"
#define XG_LOGI(...) __android_log_print(ANDROID_LOG_INFO, XG_LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jboolean JNICALL
Java_org_xenongram_XenongramNative_nativeSelfTest(JNIEnv *, jclass) {
    uint8_t out[80] = {0};
    const char *sample = "88801234567";
    return xg_ton_nft_index_hex(
               reinterpret_cast<const uint8_t *>(sample),
               std::strlen(sample),
               out,
               sizeof(out))
        ? JNI_TRUE
        : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_org_xenongram_XenongramNative_nativeTonNftIndexHex(
        JNIEnv *env,
        jclass,
        jstring jInput) {
    if (!jInput) {
        return nullptr;
    }
    const char *utf = env->GetStringUTFChars(jInput, nullptr);
    if (!utf) {
        return nullptr;
    }
    uint8_t out[80] = {0};
    const bool ok = xg_ton_nft_index_hex(
        reinterpret_cast<const uint8_t *>(utf),
        std::strlen(utf),
        out,
        sizeof(out));
    env->ReleaseStringUTFChars(jInput, utf);
    if (!ok) {
        return nullptr;
    }
    return env->NewStringUTF(reinterpret_cast<const char *>(out));
}

JNIEXPORT jboolean JNICALL
Java_org_xenongram_XenongramNative_nativeTonIsMarketappCodeHex(
        JNIEnv *env,
        jclass,
        jstring jCodeHex) {
    if (!jCodeHex) {
        return JNI_FALSE;
    }
    const char *utf = env->GetStringUTFChars(jCodeHex, nullptr);
    if (!utf) {
        return JNI_FALSE;
    }
    const bool ok = xg_ton_is_marketapp_code_hex(
        reinterpret_cast<const uint8_t *>(utf),
        std::strlen(utf));
    env->ReleaseStringUTFChars(jCodeHex, utf);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlongArray JNICALL
Java_org_xenongram_XenongramNative_nativeTonParseMarketappRentBoc(
        JNIEnv *env,
        jclass,
        jstring jDataHex,
        jstring jNftAddr) {
    if (!jDataHex || !jNftAddr) {
        return nullptr;
    }
    const char *dataUtf = env->GetStringUTFChars(jDataHex, nullptr);
    const char *addrUtf = env->GetStringUTFChars(jNftAddr, nullptr);
    if (!dataUtf || !addrUtf) {
        if (dataUtf) env->ReleaseStringUTFChars(jDataHex, dataUtf);
        if (addrUtf) env->ReleaseStringUTFChars(jNftAddr, addrUtf);
        return nullptr;
    }
    int64_t startUnix = 0;
    int64_t endUnix = 0;
    const bool ok = xg_ton_parse_marketapp_rent_boc(
        reinterpret_cast<const uint8_t *>(dataUtf),
        std::strlen(dataUtf),
        reinterpret_cast<const uint8_t *>(addrUtf),
        std::strlen(addrUtf),
        &startUnix,
        &endUnix);
    env->ReleaseStringUTFChars(jDataHex, dataUtf);
    env->ReleaseStringUTFChars(jNftAddr, addrUtf);
    if (!ok) {
        return nullptr;
    }
    jlongArray res = env->NewLongArray(2);
    if (!res) {
        return nullptr;
    }
    jlong vals[2] = { static_cast<jlong>(startUnix), static_cast<jlong>(endUnix) };
    env->SetLongArrayRegion(res, 0, 2, vals);
    return res;
}

JNIEXPORT jboolean JNICALL
Java_org_xenongram_XenongramNative_nativeBoxBlurBitmap(
        JNIEnv *env,
        jclass,
        jobject bitmap,
        jint radius,
        jint passes) {
    if (!bitmap) {
        return JNI_FALSE;
    }
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || info.width == 0 || info.height == 0) {
        return JNI_FALSE;
    }
    void *pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS || !pixels) {
        return JNI_FALSE;
    }
    const bool ok = xg_box_blur_rgba(
        reinterpret_cast<uint8_t *>(pixels),
        static_cast<int32_t>(info.width),
        static_cast<int32_t>(info.height),
        static_cast<int32_t>(info.stride),
        static_cast<int32_t>(radius),
        static_cast<int32_t>(passes));
    AndroidBitmap_unlockPixels(env, bitmap);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_org_xenongram_XenongramNative_nativeCompressRgba(
        JNIEnv *env,
        jclass,
        jbyteArray jRgba) {
    if (!jRgba) {
        return nullptr;
    }
    const jsize len = env->GetArrayLength(jRgba);
    if (len <= 0 || (len % 4) != 0) {
        return nullptr;
    }
    jbyte *bytes = env->GetByteArrayElements(jRgba, nullptr);
    if (!bytes) {
        return nullptr;
    }
    XgByteBuffer buf = xg_blob_compress_rgba(
        reinterpret_cast<const uint8_t *>(bytes),
        static_cast<size_t>(len));
    env->ReleaseByteArrayElements(jRgba, bytes, JNI_ABORT);
    if (!buf.ptr || buf.len == 0) {
        xg_buffer_free(buf);
        return nullptr;
    }
    jbyteArray out = env->NewByteArray(static_cast<jsize>(buf.len));
    if (out) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(buf.len), reinterpret_cast<const jbyte *>(buf.ptr));
    }
    xg_buffer_free(buf);
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_org_xenongram_XenongramNative_nativeDecompressRgba(
        JNIEnv *env,
        jclass,
        jbyteArray jCompressed,
        jint expectedLen) {
    if (!jCompressed) {
        return nullptr;
    }
    const jsize len = env->GetArrayLength(jCompressed);
    if (len < 8) {
        return nullptr;
    }
    jbyte *bytes = env->GetByteArrayElements(jCompressed, nullptr);
    if (!bytes) {
        return nullptr;
    }
    XgByteBuffer buf = xg_blob_decompress_rgba(
        reinterpret_cast<const uint8_t *>(bytes),
        static_cast<size_t>(len),
        static_cast<size_t>(expectedLen > 0 ? expectedLen : 0));
    env->ReleaseByteArrayElements(jCompressed, bytes, JNI_ABORT);
    if (!buf.ptr || buf.len == 0) {
        xg_buffer_free(buf);
        return nullptr;
    }
    jbyteArray out = env->NewByteArray(static_cast<jsize>(buf.len));
    if (out) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(buf.len), reinterpret_cast<const jbyte *>(buf.ptr));
    }
    xg_buffer_free(buf);
    return out;
}

JNIEXPORT jboolean JNICALL
Java_org_xenongram_XenongramNative_nativeIsBannedNickRgb(
        JNIEnv *,
        jclass,
        jint r,
        jint g,
        jint b) {
    return xg_is_banned_nick_rgb(
               static_cast<uint8_t>(r & 0xFF),
               static_cast<uint8_t>(g & 0xFF),
               static_cast<uint8_t>(b & 0xFF))
        ? JNI_TRUE
        : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_org_xenongram_XenongramNative_nativeAnimSetInactive(JNIEnv *, jclass, jboolean inactive) {
    xg_anim_set_window_inactive(inactive == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_org_xenongram_XenongramNative_nativeAnimNotifyScroll(JNIEnv *, jclass, jlong nowMs) {
    xg_anim_notify_scroll(static_cast<uint64_t>(nowMs > 0 ? nowMs : 0));
}

JNIEXPORT jint JNICALL
Java_org_xenongram_XenongramNative_nativeAnimLottiePaceMs(JNIEnv *, jclass, jint activeCount, jlong nowMs) {
    return static_cast<jint>(xg_anim_lottie_pace_ms(
        static_cast<uint32_t>(activeCount > 0 ? activeCount : 0),
        static_cast<uint64_t>(nowMs > 0 ? nowMs : 0)));
}

JNIEXPORT jlong JNICALL
Java_org_xenongram_XenongramNative_nativeProcessRssKb(JNIEnv *, jclass) {
    return static_cast<jlong>(xg_process_rss_kb());
}

JNIEXPORT jlong JNICALL
Java_org_xenongram_XenongramNative_nativeProcessAnonKb(JNIEnv *, jclass) {
    return static_cast<jlong>(xg_process_anon_kb());
}

JNIEXPORT void JNICALL
Java_org_xenongram_XenongramNative_nativeReleaseScratch(JNIEnv *, jclass) {
    xg_release_thread_scratch();
}

} // extern "C"
