#include <jni.h>

#include <string>
#include <vector>

#include "scan_core.h"
#include "text_reader.h"

namespace {

std::string toString(JNIEnv* env, jstring s) {
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (c == nullptr) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

void raise(JNIEnv* env, const char* message) {
    if (env->ExceptionCheck()) return;
    if (jclass cls = env->FindClass("java/lang/RuntimeException")) env->ThrowNew(cls, message);
}

// No C++ exception may cross into the VM, so every entry point runs through here.
template <typename F>
auto guarded(JNIEnv* env, F&& body) -> decltype(body()) {
    try {
        return body();
    } catch (const std::exception& e) {
        raise(env, e.what());
    } catch (...) {
        raise(env, "Unknown native error");
    }
    return {};
}

jfloatArray packDetection(JNIEnv* env, const scanner::Detection& d) {
    jfloat values[9];
    for (int i = 0; i < 4; ++i) {
        values[i * 2] = d.quad[i].x;
        values[i * 2 + 1] = d.quad[i].y;
    }
    values[8] = d.confidence;
    jfloatArray out = env->NewFloatArray(9);
    if (out != nullptr) env->SetFloatArrayRegion(out, 0, 9, values);
    return out;
}

jlong packSize(const cv::Size& s) { return (static_cast<jlong>(s.width) << 32) | static_cast<jlong>(s.height); }

}  // namespace

#define JNI_FN(ret, name) \
    extern "C" JNIEXPORT ret JNICALL Java_com_jaqscanner_app_engine_nativelib_NativeScanCore_##name

JNI_FN(jfloatArray, detect)(JNIEnv* env, jobject, jstring path) {
    return guarded(env, [&] { return packDetection(env, scanner::detectPageFile(toString(env, path))); });
}

JNI_FN(jfloatArray, detectFrame)(JNIEnv* env, jobject, jbyteArray pixels, jint width, jint height, jint rowBytes,
                                 jint quarterTurns, jboolean blueFirst) {
    return guarded(env, [&]() -> jfloatArray {
        // The last row may come without its padding.
        const jlong needed = static_cast<jlong>(rowBytes) * (height - 1) + width * 4LL;
        if (width <= 0 || height <= 0 || rowBytes < width * 4 || env->GetArrayLength(pixels) < needed) {
            throw std::runtime_error("Frame is smaller than its stated size");
        }
        std::vector<unsigned char> copy(needed);
        env->GetByteArrayRegion(pixels, 0, static_cast<jsize>(needed), reinterpret_cast<jbyte*>(copy.data()));
        return packDetection(
            env, scanner::detectPageFrame(copy.data(), width, height, rowBytes, quarterTurns, blueFirst == JNI_TRUE));
    });
}

JNI_FN(jlong, render)(JNIEnv* env, jobject, jstring in, jstring out, jfloatArray quad, jint turns, jint filter,
                      jint brightness, jint contrast, jint details, jint maxSide, jint quality) {
    return guarded(env, [&]() -> jlong {
        if (env->GetArrayLength(quad) != 8) throw std::runtime_error("Quad needs 8 values");
        jfloat q[8];
        env->GetFloatArrayRegion(quad, 0, 8, q);
        scanner::Edits edits{};
        for (int i = 0; i < 4; ++i) edits.quad[i] = {q[i * 2], q[i * 2 + 1]};
        edits.quarterTurns = turns;
        edits.filter = static_cast<scanner::Filter>(filter);
        edits.brightness = brightness;
        edits.contrast = contrast;
        edits.details = details;
        return packSize(scanner::renderFile(toString(env, in), toString(env, out), edits, maxSide, quality));
    });
}

JNI_FN(void, clearPaper)(JNIEnv* env, jobject, jstring in, jstring out) {
    guarded(env, [&]() -> jlong {
        scanner::clearPaperFile(toString(env, in), toString(env, out));
        return 0;
    });
}

JNI_FN(jlong, recompress)(JNIEnv* env, jobject, jstring in, jstring out, jint maxSide, jint quality) {
    return guarded(env, [&]() -> jlong {
        return packSize(scanner::recompressFile(toString(env, in), toString(env, out), maxSide, quality));
    });
}

// Bytes instead of a string: JNI strings cannot hold every UTF-8 character.
JNI_FN(jbyteArray, readText)(JNIEnv* env, jobject, jstring path, jstring dataDir, jstring languages, jobject progress) {
    return guarded(env, [&]() -> jbyteArray {
        const jmethodID report = env->GetMethodID(env->GetObjectClass(progress), "report", "(I)Z");
        if (report == nullptr) return nullptr;
        const std::string text =
            scanner::readTextFile(toString(env, path), toString(env, dataDir), toString(env, languages), [&](int percent) {
                const bool goOn = env->CallBooleanMethod(progress, report, percent) == JNI_TRUE;
                return goOn && !env->ExceptionCheck();
            });
        const auto size = static_cast<jsize>(text.size());
        jbyteArray out = env->NewByteArray(size);
        if (out != nullptr) env->SetByteArrayRegion(out, 0, size, reinterpret_cast<const jbyte*>(text.data()));
        return out;
    });
}
