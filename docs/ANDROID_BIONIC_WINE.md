# Android/Bionic Wine component status

WakeDroid now uses a checksum-pinned upstream ARM64EC Proton/Wine package as the preferred runtime component candidate.

## Preferred upstream component

- Repository: https://github.com/GameNative/proton-wine
- Release: `proton-11.0-3-20261226`
- Package: `proton-11.0-3-arm64ec.wcp`
- Asset size: 118,642,731 bytes
- SHA-256: `10891c3fd67ee563871c6533da59c091fcbf4245f59dfc4702354949fc37a4e6`
- Upstream Wine commit: `96a587e26b936758bc3ca5b39faf8003a1883be3`
- Android target: API 28, with 16 KB page-size support stated by upstream.

The release includes Android/Bionic fixes, ARM64EC support and FEX integration hooks. It is an upstream testing release and its publisher warns that instability or crashes are possible. It is a Wine component, not a complete WakeDroid package.

## Automated validation

Workflow: `.github/workflows/verify-proton-arm64ec.yml`

It downloads the pinned upstream asset, checks the SHA-256 digest, validates archive paths before extraction, checks the WCP profile and required Wine files, and verifies the host executables are AArch64 ELF. It uploads a separate validation artifact for inspection. The WCP is **not** bundled into the APK by this workflow.

## Experimental source build

Workflow: `.github/workflows/android-bionic-wine.yml`

This manual-only workflow is retained as a source-build experiment. Its first run failed: the pinned GameNative/Wine patch stack did not apply cleanly to that source revision, the configure step lacked fontconfig development files, and no Makefile was generated. A later configure attempt has not yet produced a validated artifact. Do not use its output as a runtime.

## Important integration limits

The upstream Proton release describes Android/Bionic fixes but also lists winex11 window, keyboard, mouse and desktop support. It does not provide WakeDroid's own integrated Android `ANativeWindow` display surface or touch overlay bridge. WakeDroid still needs an Android display/input integration layer, audio routing, FEX/ARM64EC guest execution support on the target device, process lifecycle handling, prefix installation, and physical-device testing.

The current `RuntimeInstaller` expects an older glibc/Box64 ZIP layout and intentionally rejects it. Do not rename the WCP to `alanwake-runtime.zip`. A separate safe WCP installer and manifest must be implemented before the component can be installed by WakeDroid.

## Next integration gates

1. Inspect the verified WCP profile, file inventory, ELF dependencies and license notices.
2. Implement a dedicated WCP installer with path traversal protection, SHA-256 verification, transactional extraction and rollback.
3. Integrate an Android display server/surface transport that can present Wine windows inside WakeDroid without exposing container-management UI.
4. Implement touch, keyboard, mouse and gamepad input translation.
5. Integrate audio and lifecycle handling (pause, resume, rotation, shutdown).
6. Verify FEX/ARM64EC execution support and required libraries on actual ARM64 Android devices.
7. Run Wineboot and a small Windows test executable on physical hardware.
8. Test a user-owned Alan Wake PC installation and record GPU, renderer, resolution, FPS and crash logs.

No proprietary Alan Wake game assets are included. Preserve Wine's LGPL notices and all third-party license/source notices when distributing runtime binaries.
