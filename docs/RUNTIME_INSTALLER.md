# First-run Android runtime installation

WakeDroid now has a first-run component installer. It downloads two pinned
upstream packages over HTTPS and verifies SHA-256 before extraction:

- Proton 11.0-3 ARM64EC WCP: 118,642,731 bytes compressed.
- FEXCore 2611-gn-14 WCP: 1,829,000 bytes compressed.
- Proton's extracted component tree is approximately 900 MB, before the Wine
  prefix and game files are counted.

The app requires Android API 28 or newer and at least 1.5 GB free space before
starting installation. Runtime components are downloaded to app-private storage;
they are not embedded into the debug APK.

## Installation layout

- `files/runtime/proton`: Proton ARM64EC host and Wine libraries.
- `files/runtime/fexcore`: verified FEXCore WCP source files.
- `files/runtime/prefix/.wine`: extracted Proton prefix pack.
- FEXCore's four profile-listed files are copied to the prefix's
  `drive_c/windows/system32` directory.
- A completion marker records both pinned hashes. Partial installs are removed
  and retried; the runtime is published only after layout checks pass.

The WCP extractor supports XZ and Zstandard tar packages, rejects archive path
traversal, duplicate paths, hard links and unsupported entry types, limits
expanded size to 2 GiB, and creates relative symlinks only after regular files
have been extracted. Machine-specific absolute drive symlinks in the upstream
prefix are intentionally discarded; WakeDroid creates its own Z: mapping to
app-private storage instead.

## Current boundary

A successful download and extraction does not mean the game can launch.
The installer does not yet run Wineboot or the Alan Wake executable. The
runtime still needs its Android display server/SurfaceView bridge, audio path,
input path, process supervision, and a physical-device smoke test. The current
Play screen therefore installs/verifies components and reports that gameplay
is still blocked; it does not copy the multi-gigabyte game folder prematurely.

The original Alan Wake PC executable is 32-bit x86, so the FEXCore WoW64 DLL
must be proven functional as well as the ARM64EC host path.
