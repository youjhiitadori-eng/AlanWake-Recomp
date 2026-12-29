#include <jni.h>
#include <android/native_window_jni.h>
#include <vector>
#include "display_backend.h"
#include <mutex>
#include <string>
#include "wine_bridge.h"

namespace {
std::mutex diagnostic_mutex;
std::string last_diagnostic = "WakeDroid preflight ready.";

void setDiagnostic(const std::string& message) {
    std::lock_guard<std::mutex> lock(diagnostic_mutex);
    last_diagnostic = message;
}

std::string getDiagnostic() {
    std::lock_guard<std::mutex> lock(diagnostic_mutex);
    return last_diagnostic;
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_wakedroid_launcher_NativeBridge_diagnostic(JNIEnv* env, jclass) {
    const std::string message = getDiagnostic();
    return env->NewStringUTF(message.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_wakedroid_launcher_NativeBridge_launch(
        JNIEnv* env, jclass, jstring game, jstring runtime) {
    if (!game || !runtime) {
        setDiagnostic("Missing game/runtime path");
        return -1;
    }

    const char* game_path = env->GetStringUTFChars(game, nullptr);
    if (!game_path) {
        setDiagnostic("Unable to read game path from Java");
        return -1;
    }

    const char* runtime_path = env->GetStringUTFChars(runtime, nullptr);
    if (!runtime_path) {
        env->ReleaseStringUTFChars(game, game_path);
        setDiagnostic("Unable to read runtime path from Java");
        return -1;
    }

    std::string diagnostic;
    const int result = wake::preflight(game_path, runtime_path, diagnostic);
    env->ReleaseStringUTFChars(game, game_path);
    env->ReleaseStringUTFChars(runtime, runtime_path);
    setDiagnostic(diagnostic);
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_sendInput(JNIEnv*, jclass, jstring, jboolean) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_sendMouse(JNIEnv*, jclass, jfloat, jfloat) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_probeSurface(JNIEnv* env, jclass, jobject surface) {
    if (!surface) return JNI_FALSE;
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window) return JNI_FALSE;
    const int width = ANativeWindow_getWidth(window), height = ANativeWindow_getHeight(window);
    if (width < 1 || height < 1 || width > 4096 || height > 4096 ||
        static_cast<uint64_t>(width) * height > 8ULL * 1024 * 1024) {
        ANativeWindow_release(window);
        return JNI_FALSE;
    }
    std::vector<uint8_t> pixels;
    try { pixels.resize(static_cast<size_t>(width) * height * 4); }
    catch (const std::bad_alloc&) { ANativeWindow_release(window); return JNI_FALSE; }
    for (int y=0; y<height; ++y) for (int x=0; x<width; ++x) {
        const size_t i=(static_cast<size_t>(y)*width+x)*4;
        const bool grid=x%64==0 || y%64==0;
        pixels[i]=grid?30:12; pixels[i+1]=grid?95:18;
        pixels[i+2]=grid?85:25; pixels[i+3]=255;
    }
    wake::DisplayBackend backend;
    if (!backend.attach(window,width,height)) return JNI_FALSE;
    return backend.presentRgba(pixels.data(),pixels.size(),width,height,static_cast<size_t>(width)*4)
        ? JNI_TRUE : JNI_FALSE;
}
