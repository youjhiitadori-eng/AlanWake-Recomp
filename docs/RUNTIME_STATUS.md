# WakeDroid runtime status

The launcher is not a verified Alan Wake runtime. Do not publish scaffold/component builds as gameplay-ready.

## Completed foundations

- Android ARM64 launcher APK and package ID `com.alanwakerecomp`.
- SAF folder selection and transactional import cache.
- Windows x86/x64 PE executable preflight.
- Native regression tests in CI.
- Cross-thread native diagnostics persisted for the launcher log viewer.
- Experimental, pinned Android/Bionic ARM64EC Wine component build workflow.

## Current blocker

The Android/Bionic Wine component is not a complete runtime. The pinned upstream build disables `wineandroid_drv` and configures X11. It does not yet render directly into Android `ANativeWindow`, and the matching guest translation modules and Android input/audio lifecycle have not been verified. The existing runtime installer still rejects it.

## Required gates

1. Complete and inspect the Android/Bionic Wine ARM64EC build artifact.
2. Build and verify matching x86-64 and i386 translation modules with provenance and licenses.
3. Implement Android-native Wine display transport and connect it to `ANativeWindow`.
4. Implement input, audio, surface lifecycle, app pause/resume and process shutdown.
5. Define a new Bionic runtime archive manifest and installer; reject glibc or unknown layouts.
6. Run Wineboot and a small Windows test program on physical ARM64 Android.
7. Test a user-owned Alan Wake PC installation on physical hardware.
8. Record GPU, renderer, resolution, frame rate, runtime versions and crash logs before claiming compatibility.

No game assets belong in this repository. A green launcher CI build does not mean Wine or gameplay works.
