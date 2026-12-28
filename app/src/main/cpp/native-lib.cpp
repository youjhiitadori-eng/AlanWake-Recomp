#include <jni.h>
#include <string>
#include "wine_bridge.h"
static thread_local std::string last = "WakeDroid preflight ready.";
extern "C" JNIEXPORT jstring JNICALL Java_com_wakedroid_launcher_NativeBridge_diagnostic(JNIEnv* e,jclass) {
    return e->NewStringUTF(last.c_str());
}
extern "C" JNIEXPORT jint JNICALL Java_com_wakedroid_launcher_NativeBridge_launch(JNIEnv* e,jclass,jstring game,jstring runtime) {
    if (!game || !runtime) { last="Missing game/runtime path"; return -1; }
    const char* g=e->GetStringUTFChars(game,nullptr);
    if (!g) return -1;
    const char* r=e->GetStringUTFChars(runtime,nullptr);
    if (!r) {e->ReleaseStringUTFChars(game,g); return -1;}
    bool exists=wake::gameExists(g);
    last=wake::preflight(g,r);
    e->ReleaseStringUTFChars(game,g);
    e->ReleaseStringUTFChars(runtime,r);
    return exists ? -2 : -1;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_wakedroid_launcher_NativeBridge_sendInput(JNIEnv*,jclass,jstring,jboolean){return JNI_FALSE;}
extern "C" JNIEXPORT jboolean JNICALL Java_com_wakedroid_launcher_NativeBridge_sendMouse(JNIEnv*,jclass,jfloat,jfloat){return JNI_FALSE;}
