# WakeDroid

Dedicated Android ARM64 launcher/runtime project for a user-owned PC copy of Alan Wake. This is **not** a Winlator clone and does not include proprietary game files.

## Current status

- Android launcher APK builds with application ID `com.alanwakerecomp`.
- SAF game-folder selection and transactional import are implemented.
- Native PE preflight checks are covered by CI.
- Runtime diagnostics are persisted and visible from the launcher.
- An experimental Android/Bionic ARM64EC Wine component build is available in `.github/workflows/android-bionic-wine.yml`.

**Not playable yet.** The Wine component build is not yet a complete runtime: the current upstream ARM64EC build disables Wine's Android display driver and uses X11. WakeDroid still needs a verified x86/x64 translation module set, Android-native display/input/audio transport, on-device Wine prefix initialization, and physical-device smoke tests. Renderer settings are currently saved-only and do not change game rendering.

The current APK is a launcher/preflight build, not a gameplay-ready Alan Wake port. Do not rename or install experimental Wine artifacts as `alanwake-runtime.zip`; the Bionic package layout is not compatible with the current installer.

## Build

CI uses JDK 17, Gradle 8.9, Android SDK 35, NDK 26.3.11579264 and CMake 3.22.1. Pushes build an installable debug APK. The artifact is named `WakeDroid-launcher-only-debug`.

## Runtime research

See:
- [Android Bionic Wine component status](docs/ANDROID_BIONIC_WINE.md)
- [Runtime component architecture and acceptance gates](docs/RUNTIME_COMPONENTS.md)
- [Runtime status](docs/RUNTIME_STATUS.md)
- [Gameplay test checklist](docs/GAMEPLAY_TEST.md)

No Alan Wake game assets are included. Use only a legally obtained PC copy and keep its files out of this repository.
