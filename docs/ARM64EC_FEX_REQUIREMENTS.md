# ARM64EC and FEX runtime requirements

## What the verified WCP provides

The pinned Proton 11.0-3 ARM64EC WCP is an Android/Bionic Wine build with ARM64EC support and FEX integration hooks. It is not, by itself, the x86-64 translator. A WCP checksum/profile pass proves the package is structurally valid, not that x86-64 game instructions can execute on the device.

## Separate FEX component

The current GameNative upstream manifest (updated 2026-12-22) identifies
`2611-gn-14` as the Bionic FEXCore component:
`https://downloads.gamenative.app/FEXCore-2611-gn-14.wcp`. WakeDroid records
this candidate in `runtime/upstream-fexcore-bionic.json`.

**Important:** this is discovery only. The WCP has not yet been downloaded,
checksum-pinned, archive/profile-inspected or tested against the pinned Proton
11.0-3 WCP. Do not install or bundle it yet. FEXCore is a separate component,
not something included in the Wine WCP.

Reference: https://github.com/utkarshdalal/GameNative/blob/master/manifest.json

## Separate x86-64 hybrid runtime (not the first integration target)

GameNative's `LinuxFexHybrid` describes an additional x86-64 compatibility path with:
- Bionic `FEX` and `FEXServer` host binaries,
- an x86-64 Linux root filesystem,
- a native Vulkan bridge,
- an x86-64 Wine build matched to the Proton commit,
- a native parent/subreaper helper and environment routing.

The inspected upstream revision names `x64-guest-runtime-20261227.tzst` and pins SHA-256 `9bffb29bdd0ea81757d61be90336060bea2d4b42d1daeec180dc8f55d13bea7c`. This is a separate, more complex hybrid runtime, not a file inside the Proton WCP and not yet a WakeDroid dependency. Do not download or install it until its exact source, license, manifest and compatibility with the pinned Proton release have been verified.

## Android execution constraints

The upstream implementation launches Bionic executables from app-private
storage through `/system/bin/linker64`. WakeDroid now has a guarded Java
primitive in `BionicProcessLauncher.java` that follows this model: it confines
paths to app-private storage, checks for little-endian AArch64 ELF64, builds a
controlled `LD_LIBRARY_PATH`, removes `LD_PRELOAD`, captures bounded logs and
supports process shutdown.

This is only a reusable primitive. It is deliberately not wired into Play:
the WCP's actual library layout/dependencies and matching FEXCore are not yet
validated, and no physical-device Wineboot test has passed.

## WakeDroid integration order

1. Pin and validate the FEXCore component matching the Proton WCP.
2. Verify the Wine ARM64 host executables' dynamic dependencies and Android API requirements.
3. Validate the FEXCore WCP checksum, profile and contents against the Proton build.
4. Resolve the Wine host ELF shared-library closure and Android API requirements.
5. Wire the guarded `/system/bin/linker64` process launcher only after those checks.
6. Run Wineboot and a tiny Windows console program on a physical ARM64 device.
7. Integrate the Android X11 server/display renderer and input path.
8. Only then attempt the Alan Wake executable.
9. Treat the x86-64 hybrid runtime as a separate optional milestone if the game or dependencies require it.

Do not claim that ARM64EC/FEX is working until a real x86-64 Windows test executable runs on a physical Android device.
