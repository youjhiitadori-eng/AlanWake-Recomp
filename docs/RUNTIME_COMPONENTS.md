# Experimental runtime component builds

Run the **Experimental runtime components** workflow manually. Supply an exact Box64 upstream commit and an independently verified SHA-256 for the official DXVK 2.3.1 release archive.

The Box64 job attempts an Android NDK ARM64/Bionic build, checks the ELF machine type, and uploads the binary separately. The DXVK job downloads the official release, verifies its archive hash, checks the D3D10/D3D11/DXGI DLLs and uploads them separately.

These artifacts are NOT a working Wine runtime or a runtime-packaged APK. Do not feed them directly to the existing installer: it requires Wine, wineserver, display-server, input-receiver, a runner, rootfs and a complete checksum manifest. Android-native Box64 is not a glibc Linux emulator; use an ABI-compatible Wine build. The NDK executable's architecture check does not prove Android launchability or compatibility with a particular Wine build.

Remaining acceptance gates:
- Build or obtain a verifiable Wine Android x86/x64 build compatible with the chosen Box64 ABI.
- Implement an Android display transport and Wine-side input transport; the current backends are scaffolding only.
- Implement and test process launch and lifecycle on a real Android device. Android app-private storage may be mounted noexec; do not assume extracted executables can run there.
- Reconcile the installer archive layout and rootfs requirement with the chosen Android/Bionic runtime rather than copying an unrelated glibc rootfs.
- Assemble a complete runtime archive with licenses and checksums, validate it, package it and smoke-test Wine startup, display and input without requiring gameplay.

Official sources: https://github.com/ptitSeb/box64 and https://github.com/doitsujin/dxvk. No upstream binary or license is relicensed by this repository's MIT license.

## Recommended Android architecture (research update)

The Linux Hangover workflow above is an experiment for ARM64 Linux, not an Android runtime. Upstream Hangover describes x86/x86-64 Windows execution on ARM64 Wine/Linux. FEX's own FAQ explicitly says the full FEX Linux emulator does not target Android; FEXCore may be compiled as a library for Android, but that alone is not a runnable compatibility layer.

For this Android ARM64 project, the more relevant component candidate is the experimental GameNative/Wine Android-Bionic fork:
- Source: https://github.com/GameNative/wine
- Pinned source commit used by the WakeDroid component workflow: `f3761dbd0f86f0c79be444d379255a42b2ae4f52`
- It targets Android/Bionic ARM64 and configures Wine for `arm64ec,aarch64,i386`.
- Its current ARM64EC build script explicitly disables `wineandroid_drv` and configures the X11 path. Therefore it is a Wine host-runtime component, **not** a native Android display solution.
- WakeDroid's `.github/workflows/android-bionic-wine.yml` builds this component separately and preserves source/toolchain checksums. It does not copy the result into the APK.

Do not treat any of these component artifacts as a complete game runtime. The Bionic Wine artifact still needs a compatible x86/x64 translation module set, a display transport from Wine to Android `ANativeWindow`, input transport, audio integration, prefix initialization on-device, Android process lifecycle handling, and physical-device smoke tests. The existing installer expects an older glibc/rootfs ZIP layout and must not accept the Bionic Wine archive until a new verified manifest/installer format is implemented.

The target remains a dedicated T6-style launcher experience, not a container manager: package the runtime internally when legally distributable, launch only the selected Alan Wake executable, and expose game-specific settings. Reusing upstream Wine components does not require copying another launcher's UI or container workflow.

Acceptance gates: matching ARM64 Wine/PE translator bundle; Android-compatible process launch; Wine startup on physical ARM64 Android; visible test window and input; renderer capability check. Do not mark these complete without logs from a real device. The old runtime layout requiring a glibc rootfs and standalone Box64 must not be advertised as compatible with this native architecture.
