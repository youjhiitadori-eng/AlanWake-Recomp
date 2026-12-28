# WakeDroid
Unofficial Android ARM64 wrapper scaffold. No game files included.
SAF imports a user-selected game folder into app-private storage (up to 16 GiB).
Requires Android 8+. CI: JDK 17, Gradle 8.9, SDK 35, NDK 26.3.11579264, CMake 3.22.1.
The JNI implementation returns an explicit missing-runtime error; it does not execute Wine or Box64.
Renderer settings are stored only; no renderer adapter is installed. Touch overlay sends calls to placeholder JNI methods.
CI produces an installable debug APK, not a signed release.
No proprietary game assets or runtime binaries included. Existing repository vector icon is retained as a fallback.
