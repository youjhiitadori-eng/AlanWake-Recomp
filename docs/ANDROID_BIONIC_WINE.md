# Experimental Android/Bionic Wine component

WakeDroid now has a separate build pipeline for an ARM64 Android/Bionic Wine component:

- Workflow: `.github/workflows/android-bionic-wine.yml`
- Upstream: https://github.com/GameNative/wine
- Pinned source commit: `f3761dbd0f86f0c79be444d379255a42b2ae4f52`
- Android NDK: 27.3.13750724
- LLVM-MinGW: 20250920 (archive SHA-256 is verified in the workflow)
- Termux ARM64 sysroot: GameNative `build-20260218` (archive SHA-256 is verified in the workflow)

The workflow compiles the upstream fork's ARM64EC Wine configuration and uploads an isolated component artifact. It does not add Wine binaries to the APK and it does not package user game files.

## Important limitations

This is deliberately **not marked as a playable runtime**.

The pinned upstream ARM64EC build script uses Android/Bionic host compilation, but configures `--enable-wineandroid_drv=no` and enables the X11 path. That means the current build does not provide the Android-native Wine display driver needed to render directly into WakeDroid's `ANativeWindow`. It also does not establish that the required x86/x64 translation modules, audio bridge, input bridge, or Android process lifecycle are complete.

The existing `RuntimeInstaller` still expects the older `alanwake-runtime.zip` layout with a glibc rootfs and standalone Box64. The Bionic Wine artifact has a different layout and must **not** be passed to that installer or renamed to `alanwake-runtime.zip`.

## Next integration gates

1. Inspect the generated ELF and PE inventory and verify every host library is Android/Bionic ARM64.
2. Build and package the matching ARM64EC x86-64 and i386 translation modules with exact source provenance.
3. Implement a Wine display driver/transport that presents frames through Android `ANativeWindow` without requiring an external X server.
4. Implement input, audio, surface lifecycle, suspend/resume, and clean process shutdown.
5. Add a new signed/checksummed Bionic runtime manifest and transactional installer; reject all unknown layouts.
6. Run Wineboot and a small Windows test program on a physical ARM64 Android device before attempting Alan Wake.
7. Test Alan Wake using a user-owned PC installation and record real device/GPU/renderer logs.

## Why Hangover is not the Android host runtime

The separate experimental Hangover workflow builds ARM64 Linux Wine and PE emulator DLLs. Upstream Hangover targets ARM64 Linux, while FEX's FAQ says the full FEX Linux emulator does not target Android. These artifacts remain useful research inputs but are not Android/Bionic binaries and cannot be copied into the APK as-is.

No proprietary Alan Wake assets are included. Preserve Wine's LGPL notices and all third-party license/source notices when distributing any runtime binaries.
