# WakeDroid runtime status

The launcher is not a verified Alan Wake runtime. Do not publish scaffold/component builds as gameplay-ready.

## Completed foundations

- Android ARM64 launcher APK and package ID `com.alanwakerecomp`.
- Persistent user-selected photo/video launcher backgrounds, with looping muted video playback and restore-on-launch.
- Bounded-resolution photo decoding and background-video pause/resume lifecycle handling.
- SAF folder selection and transactional import cache.
- Windows x86/x64 PE executable preflight.
- Native regression tests in CI.
- Cross-thread native diagnostics persisted for the launcher log viewer.
- A pinned Proton 11.0-3 ARM64EC Android/Bionic WCP passed CI archive, profile, path-safety, and AArch64 ELF validation.
- A separate provenance-bearing CI artifact contains the verified WCP and its file inventory.
- FEXCore 2611-gn-14 WCP checksum, profile, four payload files and DLL PE headers have been verified in CI.
- A first-run installer downloads both pinned WCPs, verifies SHA-256, safely extracts Zstandard/XZ tar archives, builds the Wine prefix, installs FEXCore DLLs and sanitizes upstream machine-specific drive links.
- The Play/status screen now installs the runtime first and avoids copying the large game directory before a display backend exists.

## Current blocker

The verified WCP is a Wine runtime component, not a complete WakeDroid runtime. Its extracted Proton tree is about 900 MB, before the prefix and game files. CI's ELF dependency audit confirms the Wine host uses `/system/bin/linker64`, but it also identifies dependencies not bundled in the WCP or guaranteed by Android: `libX11.so`, `libXext.so`, `libandroid-sysvshm.so`, `libasound.so`, PulseAudio, FFmpeg and GStreamer libraries. These require a deliberate display/audio dependency plan. WakeDroid has not yet integrated a working Wine-to-Android X server/display path, game frame producer, input bridge, audio path, or proven FEX guest execution. The current native SurfaceView/frame transport is a diagnostic foundation only.

The old source-build experiment against a pinned GameNative/Wine revision failed: its Android patch stack did not apply cleanly, fontconfig development files were missing, configure did not generate a Makefile, and installation therefore failed. That workflow is now manual-only. The validated upstream WCP is the preferred component candidate.

## Required gates

1. Integrate an Android X server and SurfaceView renderer; keep WakeDroid's own launcher UI and do not import container-management screens.
2. Resolve or disable optional audio/video plugin dependencies and implement an Android audio backend.
3. Implement touch, keyboard, mouse and gamepad input translation.
4. Add process supervision, Wine environment setup, pause/resume, surface recreation and shutdown.
5. Verify FEX/ARM64EC and the 32-bit WoW64 guest path on physical ARM64 Android.
6. Initialize/test Wineboot and run small Windows GUI and console test executables.
7. Test a user-owned Alan Wake PC installation and record GPU, renderer, resolution, FPS and crash logs.

No game assets belong in this repository. A green launcher CI build or a verified Wine package does not mean gameplay works.


Recent hardening: native preflight now rejects an incomplete FEXCore payload (including missing `FEXOfflineCompiler32.exe` or `FEXOfflineCompiler64.exe`) and a missing Wine `dosdevices/z:` symlink. Regression coverage checks each missing-file condition before the adapter-unavailable result.


Renderer validation note: DXVK preflight now checks the x86 (`dxvk/x32`) D3D10Core, D3D11, and DXGI DLLs as well as the x64 set. This is important for the original 32-bit Alan Wake executable. Finding valid DLLs is still only a prerequisite; the Wine Vulkan loader and Android presentation path remain unimplemented.


Game import hardening: recursive SAF copy now checks thread interruption between entries and during file streaming, and aborts before publishing the staged game folder. It also checks available app-private storage while copying and preserves the existing imported game until the staged replacement is complete. A cancelled or low-storage import is cleaned up without publishing a partial game directory.
