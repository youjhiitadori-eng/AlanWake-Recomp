# WakeDroid

Dedicated Android ARM64 launcher/runtime project for a user-owned PC copy of Alan Wake. This is **not** a Winlator clone and does not include proprietary game files.

## Current status

- Android launcher APK builds with application ID `com.alanwakerecomp`.
- SAF game-folder selection and transactional import are implemented.
- Native PE preflight checks are covered by CI.
- Runtime diagnostics are persisted and visible from the launcher.
- A checksum-pinned Android/Bionic Proton 11.0-3 ARM64EC WCP component has passed archive, profile, path-safety and AArch64 ELF validation in CI.
- A guarded `/system/bin/linker64` process-launch primitive is implemented but intentionally not wired to gameplay.
- First-run runtime installation now downloads pinned Proton/FEXCore WCPs, verifies SHA-256, safely extracts XZ/Zstandard tar packages, sanitizes stale absolute prefix symlinks, and installs FEXCore into the prefix.
- The upstream Bionic FEXCore `2611-gn-14` candidate is recorded, but its WCP is not yet checksum-pinned or validated.
- The verified Wine component is stored as a separate GitHub Actions artifact; it is **not** bundled into the APK.

**Not playable yet.** WakeDroid still needs a dedicated Android X11 display/input layer, audio routing, FEX/ARM64EC execution integration, a safe WCP installer, process lifecycle handling, on-device Wine prefix initialization, and physical-device smoke tests. Renderer settings are currently saved-only and do not change game rendering.

The current APK is a launcher/preflight build, not a gameplay-ready Alan Wake port. The experimental source-build workflow remains manual-only because its upstream patch stack/configuration did not produce a validated artifact.

## Build

CI uses JDK 17, Gradle 8.9, Android SDK 35, NDK 26.3.11579264 and CMake 3.22.1. Pushes build an installable debug APK. The artifact is named `WakeDroid-launcher-only-debug`.

## Runtime and display research

- [Android Bionic Wine component status](docs/ANDROID_BIONIC_WINE.md)
- [Android display/input integration plan](docs/ANDROID_DISPLAY_INTEGRATION.md)
- [ARM64EC/FEX runtime requirements](docs/ARM64EC_FEX_REQUIREMENTS.md)
- [Bionic process launcher checkpoint](docs/BIONIC_PROCESS_LAUNCHER.md)
- [Runtime component installer](docs/RUNTIME_INSTALLER.md)
- [Runtime component architecture and acceptance gates](docs/RUNTIME_COMPONENTS.md)
- [Runtime status](docs/RUNTIME_STATUS.md)
- [Gameplay test checklist](docs/GAMEPLAY_TEST.md)

No Alan Wake game assets are included. Use only a legally obtained PC copy and keep its files out of this repository.
