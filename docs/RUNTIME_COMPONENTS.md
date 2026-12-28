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
