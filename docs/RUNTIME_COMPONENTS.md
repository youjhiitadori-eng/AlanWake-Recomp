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

## Recommended architecture (research update)

**Do not combine the standalone Android Bionic Box64 executable with arbitrary x86 Linux Wine.** The experimental NDK Box64 job is an isolated build experiment, not an integration path. For ARM64 Android, evaluate Hangover's native ARM64 Wine + WoW64/ARM64EC design instead. It translates guest Windows instructions using PE emulator DLLs: wowbox64.dll for i386 and libarm64ecfex.dll for x86_64. Use a matching Wine and emulator revision, with licensing and source provenance preserved. Hangover's upstream Termux packaging is a reference, not a drop-in APK runtime. See https://github.com/AndreRH/hangover.

For a dedicated low/mid-end launcher, use one runtime profile, 640x360 or 854x480 internal render presets, 30 FPS cap, and capability-gated Vulkan. DXVK is optional and only after checking the actual device Vulkan features. Do not promise Vulkan or 60 FPS on entry-level hardware. Display/input still require a tested Android integration; WineDroid's native Android graphics driver is x86_64-host-only and does not provide Vulkan, so it is not a direct ARM phone solution. See https://github.com/bigboom137/WineDroid and https://github.com/ptitSeb/box64.

Acceptance gates: matching ARM64 Wine/PE translator bundle; Android-compatible process launch; Wine startup on physical ARM64 Android; visible test window and input; renderer capability check. Do not mark these complete without logs from a real device. The old runtime layout requiring a glibc rootfs and standalone Box64 must not be advertised as compatible with this native architecture.
