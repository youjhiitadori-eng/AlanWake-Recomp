#include <jni.h>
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
