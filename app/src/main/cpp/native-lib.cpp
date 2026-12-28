#include <jni.h>
#include <string>
#include <sys/stat.h>
static std::string last="WakeDroid ARM64 bridge ready. Box64/Wine/DXVK and display/input bridge not bundled.";
extern "C" JNIEXPORT jstring JNICALL Java_com_wakedroid_launcher_NativeBridge_diagnostic(JNIEnv* e,jclass){return e->NewStringUTF(last.c_str());}
extern "C" JNIEXPORT jint JNICALL Java_com_wakedroid_launcher_NativeBridge_launch(JNIEnv* e,jclass,jstring game,jstring runtime){
 const char* g=e->GetStringUTFChars(game,nullptr);const char* r=e->GetStringUTFChars(runtime,nullptr);
 struct stat s{};int code=stat(g,&s)?-1:-2;
 last=code==-1?"Game executable missing.":"Runtime adapter not installed: "+std::string(r)+". Game: "+std::string(g);
 e->ReleaseStringUTFChars(game,g);e->ReleaseStringUTFChars(runtime,r);return code;
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_wakedroid_launcher_NativeBridge_sendInput(JNIEnv*,jclass,jstring,jboolean){return JNI_FALSE;}
extern "C" JNIEXPORT jboolean JNICALL Java_com_wakedroid_launcher_NativeBridge_sendMouse(JNIEnv*,jclass,jfloat,jfloat){return JNI_FALSE;}
