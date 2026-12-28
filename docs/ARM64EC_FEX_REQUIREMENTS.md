# ARM64EC and FEX runtime requirements

## What the verified WCP provides

The pinned Proton 11.0-3 ARM64EC WCP is an Android/Bionic Wine build with ARM64EC support and FEX integration hooks. It is not, by itself, the x86-64 translator. A WCP checksum/profile pass proves the package is structurally valid, not that x86-64 game instructions can execute on the device.

## Separate FEX component

The inspected GameNative source sets its default FEXCore version to `2611-gn-14` in `DefaultVersion.FEXCORE` and resolves FEXCore as a separate content component through `ContentsManager` / `FEXCoreManager`. WakeDroid must pin, license-check, download and verify a matching FEXCore build separately; it must not infer that FEXCore is included in the Proton WCP.

Reference: https://github.com/utkarshdalal/GameNative

## Separate x86-64 hybrid runtime (not the first integration target)

GameNative's `LinuxFexHybrid` describes an additional x86-64 compatibility path with:
- Bionic `FEX` and `FEXServer` host binaries,
- an x86-64 Linux root filesystem,
- a native Vulkan bridge,
- an x86-64 Wine build matched to the Proton commit,
- a native parent/subreaper helper and environment routing.

The inspected upstream revision names `x64-guest-runtime-20261227.tzst` and pins SHA-256 `9bffb29bdd0ea81757d61be90336060bea2d4b42d1daeec180dc8f55d13bea7c`. This is a separate, more complex hybrid runtime, not a file inside the Proton WCP and not yet a WakeDroid dependency. Do not download or install it until its exact source, license, manifest and compatibility with the pinned Proton release have been verified.

## Android execution constraints

The same upstream implementation explicitly launches Bionic executables from app-private storage through `/system/bin/linker64` rather than assuming that files in the app data directory are directly executable. WakeDroid's current `setExecutable(true)` check is not an execution strategy. A future launcher must use the Android linker with a controlled `LD_LIBRARY_PATH`, environment, process group, stdout/stderr capture and shutdown/reaping logic.

## WakeDroid integration order

1. Pin and validate the FEXCore component matching the Proton WCP.
2. Verify the Wine ARM64 host executables' dynamic dependencies and Android API requirements.
3. Implement a process launcher using `/system/bin/linker64` and a controlled Bionic environment.
4. Run Wineboot and a tiny Windows console program on a physical ARM64 device.
5. Integrate the Android X11 server/display renderer and input path.
6. Only then attempt the Alan Wake executable.
7. Treat the x86-64 hybrid runtime as a separate optional milestone if the game or dependencies require it.

Do not claim that ARM64EC/FEX is working until a real x86-64 Windows test executable runs on a physical Android device.
