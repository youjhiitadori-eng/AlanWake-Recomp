# ARM64EC and FEX runtime requirements

## What the verified WCP provides

The pinned Proton 11.0-3 ARM64EC WCP is an Android/Bionic Wine build with ARM64EC support and FEX integration hooks. It is not, by itself, the x86-64 translator. A WCP checksum/profile pass proves the package is structurally valid, not that x86-64 game instructions can execute on the device.

## Separate FEX component

The current GameNative upstream manifest identifies `2611-gn-14` as the
Bionic FEXCore component. WakeDroid downloaded and inspected
`https://downloads.gamenative.app/FEXCore-2611-gn-14.wcp` in CI.

Verified package details:
- SHA-256: `6d33d7e10379b8a7b7d19b96e760a4a566a936b69036ca274563457bb172ac38`
- Format: XZ-compressed tar, with a `profile.json` of type `FEXCore`.
- Profile maps `libarm64ecfex.dll`, `libwow64fex.dll`,
  `FEXOfflineCompiler64.exe`, and `FEXOfflineCompiler32.exe` into `${system32}`.
- `libarm64ecfex.dll` PE machine: `0x8664`; `libwow64fex.dll`: `0xaa64`.
- The exact profile, file set, PE headers and checksum are now enforced by
  `tools/validate_fexcore_wcp.py` in CI.

This is archive/profile verification only. It does not prove the FEX DLLs
actually load in the pinned Proton prefix or that the x86 game runs on Android.
FEXCore is a separate component, not included in the Wine WCP.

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

## Alan Wake executable architecture

The original Windows Alan Wake release is documented as a 32-bit x86
executable. WakeDroid must therefore validate and support the WoW64/32-bit path,
not merely start an ARM64EC Wine host or a 64-bit Windows test program. The
FEXCore package does include both `libarm64ecfex.dll` and `libwow64fex.dll`,
but their presence in the package is not proof of a working 32-bit guest path.
The game's actual PE header and dependent DLLs must be checked from the user's
own game folder.

Reference: PCGamingWiki's original Alan Wake technical-spec table.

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
