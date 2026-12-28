# AlanWake Recomp

Experimental independent Android ARM64 engine reimplementation research project.

**Butuh copy legal Alan Wake PC untuk menjalankan port ini.**

Status: scaffold only. Not playable. No proprietary assets included. Not affiliated with Remedy Entertainment.

## Build
JDK 17, Android SDK 35, NDK 26.3.11579264, CMake 3.22.1, Gradle 8.9.
Run `bash build.sh` and install the debug APK from `app/build/outputs/apk/debug/app-debug.apk`.

## Roadmap
- NativeActivity and Vulkan loader probe
- Independent engine and asset parsing research
- Vulkan and OpenGL ES 3.1 rendering
- Touch, gamepad, audio and saves
- User-authorized asset import

No executable, DLL, game archive, audio or video is included. No asset extractor is implemented.

Credit: Alan Wake was developed by Remedy Entertainment.
