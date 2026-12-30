#include <jni.h>
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <cstdint>
#include <android/native_window_jni.h>
#include <vector>
#include "display_backend.h"
#include "frame_renderer.h"
#include "frame_stream_io.h"
#include "frame_socket_server.h"
#include <memory>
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
    setDiagnostic("Input unavailable: no verified Wine input transport is connected.");
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_sendMouse(JNIEnv*, jclass, jfloat, jfloat) {
    setDiagnostic("Mouse input unavailable: no verified Wine input transport is connected.");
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
    // EGL diagnostic only: no Wine/game frames are connected here.
    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    EGLSurface eglSurface = EGL_NO_SURFACE;
    EGLContext context = EGL_NO_CONTEXT;
    EGLConfig config = nullptr;
    EGLint count = 0;
    bool ok = display != EGL_NO_DISPLAY && eglInitialize(display, nullptr, nullptr);
    const EGLint attrs[] = {EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_NONE};
    if (ok) ok = eglChooseConfig(display, attrs, &config, 1, &count) && count > 0;
    if (ok) ok = eglBindAPI(EGL_OPENGL_ES_API);
    const EGLint ctxAttrs[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
    if (ok) { context = eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttrs); ok = context != EGL_NO_CONTEXT; }
    if (ok) { eglSurface = eglCreateWindowSurface(display, config, window, nullptr); ok = eglSurface != EGL_NO_SURFACE; }
    if (ok) ok = eglMakeCurrent(display, eglSurface, eglSurface, context);
    if (ok) { glViewport(0, 0, width, height); glClearColor(0.04f, 0.08f, 0.12f, 1.f); glClear(GL_COLOR_BUFFER_BIT); ok = eglSwapBuffers(display, eglSurface); }
    const EGLint error = eglGetError();
    if (display != EGL_NO_DISPLAY) {
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (eglSurface != EGL_NO_SURFACE) eglDestroySurface(display, eglSurface);
        if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
        eglTerminate(display);
    }
    ANativeWindow_release(window);
    setDiagnostic(ok ? "EGL/GLES2 diagnostic swap succeeded (not game output)." : "EGL diagnostic failed: " + std::to_string(error));
    return ok ? JNI_TRUE : JNI_FALSE;
}

namespace {
std::mutex session_mutex;
struct Session {
    wake::FrameRenderer renderer;
    wake::FrameIngress ingress{renderer};
    wake::FrameSocketServer transport{ingress};
};
std::unique_ptr<Session> session;
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_startFrameSurface(JNIEnv* env,jclass,jobject surface) {
    if (!surface) return JNI_FALSE;
    ANativeWindow* w=ANativeWindow_fromSurface(env,surface);
    if (!w) return JNI_FALSE;
    int width=ANativeWindow_getWidth(w),height=ANativeWindow_getHeight(w);
    std::lock_guard<std::mutex> lock(session_mutex);
    if(session){ANativeWindow_release(w);return JNI_FALSE;}
    try {
        auto next=std::make_unique<Session>();
        bool ok=next->renderer.start(w,width,height);
        ANativeWindow_release(w);
        w=nullptr;
        if(!ok){setDiagnostic("Frame surface attach failed or timed out; runtime ingress not started.");return JNI_FALSE;}
        session=std::move(next);
        setDiagnostic("Frame surface attached; EGL/GLES initialization is deferred until the first game frame.");
        return JNI_TRUE;
    } catch (...) {if(w) ANativeWindow_release(w);return JNI_FALSE;}
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_startFrameTransport(JNIEnv* env,jclass,jstring socketName) {
    if (!socketName) {
        setDiagnostic("Frame transport rejected: socket name is missing.");
        return JNI_FALSE;
    }
    const char* rawName = env->GetStringUTFChars(socketName, nullptr);
    if (!rawName) return JNI_FALSE;
    const std::string name(rawName);
    env->ReleaseStringUTFChars(socketName, rawName);
    std::lock_guard<std::mutex> lock(session_mutex);
    if (!session) {
        setDiagnostic("Frame transport unavailable: attach the Android surface first.");
        return JNI_FALSE;
    }
    if (!session->transport.start(name)) {
        setDiagnostic("Frame transport failed to bind its local abstract Unix socket.");
        return JNI_FALSE;
    }
    setDiagnostic("Frame transport listening on Android abstract Unix socket: " + name);
    return JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_wakedroid_launcher_NativeBridge_stopFrameTransport(JNIEnv*,jclass) {
    std::lock_guard<std::mutex> lock(session_mutex);
    if (session) session->transport.stop();
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_wakedroid_launcher_NativeBridge_submitFrameBytes(JNIEnv* env,jclass,jbyteArray bytes) {
    if(!bytes) {
        setDiagnostic("Frame ingress rejected: Java supplied a null byte array.");
        return JNI_FALSE;
    }
    const jsize n=env->GetArrayLength(bytes);
    if(env->ExceptionCheck()) return JNI_FALSE;
    if(n<=0||n>64*1024) {
        setDiagnostic("Frame ingress rejected: chunk size must be between 1 and 65536 bytes.");
        return JNI_FALSE;
    }
    std::vector<uint8_t> copy;
    try {
        copy.resize(static_cast<size_t>(n));
    } catch (...) {
        setDiagnostic("Frame ingress rejected: unable to allocate the incoming chunk.");
        return JNI_FALSE;
    }
    env->GetByteArrayRegion(bytes,0,n,reinterpret_cast<jbyte*>(copy.data()));
    if(env->ExceptionCheck()) return JNI_FALSE;

    std::lock_guard<std::mutex> lock(session_mutex);
    if(!session) {
        setDiagnostic("Frame ingress unavailable: attach the game surface before submitting frames.");
        return JNI_FALSE;
    }
    wake::FrameStreamResult result;
    try {
        result=session->ingress.feed(copy.data(),copy.size());
    } catch (const std::bad_alloc&) {
        setDiagnostic("Frame ingress failed: insufficient memory while decoding a frame.");
        return JNI_FALSE;
    } catch (...) {
        setDiagnostic("Frame ingress failed: unexpected native exception while decoding a frame.");
        return JNI_FALSE;
    }
    if(result!=wake::FrameStreamResult::ok) {
        setDiagnostic("Frame ingress rejected data: invalid protocol, stopped renderer, or closed surface.");
        return JNI_FALSE;
    }
    return JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL
Java_com_wakedroid_launcher_NativeBridge_stopFrameSurface(JNIEnv*,jclass) {
    std::lock_guard<std::mutex> lock(session_mutex);
    if(session){session->transport.stop();session->renderer.stop();session.reset();}
}
