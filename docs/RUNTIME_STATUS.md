# WakeDroid runtime status

The launcher is not a verified Alan Wake runtime. Do not publish scaffold/component builds as gameplay-ready.

## Completed foundations

- Android ARM64 launcher APK and package ID `com.alanwakerecomp`.
- SAF folder selection and transactional import cache.
- Windows x86/x64 PE executable preflight.
- Native regression tests in CI.
- Cross-thread native diagnostics persisted for the launcher log viewer.
- A pinned Proton 11.0-3 ARM64EC Android/Bionic WCP passed CI archive, profile, path-safety, and AArch64 ELF validation.
- A separate provenance-bearing CI artifact contains the verified WCP and its file inventory.

## Current blocker

The verified WCP is a Wine runtime component, not a complete WakeDroid runtime. Upstream describes Android/Bionic fixes and ARM64EC/FEX integration, but it uses the Wine X11 path. WakeDroid has not yet integrated an X server, Android SurfaceView renderer, input bridge, audio path, FEX guest execution, or process lifecycle.

The old source-build experiment against a pinned GameNative/Wine revision failed: its Android patch stack did not apply cleanly, fontconfig development files were missing, configure did not generate a Makefile, and installation therefore failed. That workflow is now manual-only. The validated upstream WCP is the preferred component candidate.

## Required gates

1. Review the verified WCP inventory, profile, ELF dependencies and upstream licenses.
2. Implement a secure WCP installer with SHA-256 validation, safe path handling, transactional extraction and rollback.
3. Integrate an Android X server and SurfaceView renderer; keep WakeDroid's own launcher UI and do not import container-management screens.
4. Implement touch, keyboard, mouse and gamepad input translation.
5. Integrate audio and lifecycle handling (pause, resume, surface recreation and shutdown).
6. Verify FEX/ARM64EC guest execution and required libraries on physical ARM64 Android.
7. Initialize the Wine prefix and run a small Windows GUI and console test executable.
8. Test a user-owned Alan Wake PC installation and record GPU, renderer, resolution, FPS and crash logs.

No game assets belong in this repository. A green launcher CI build or a verified Wine package does not mean gameplay works.
