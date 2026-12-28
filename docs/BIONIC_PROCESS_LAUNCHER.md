# Android Bionic process launcher (implementation checkpoint)

WakeDroid now has a reusable Java process-launch primitive in
`BionicProcessLauncher.java`. It invokes Android's own
`/system/bin/linker64` with an app-private AArch64 ELF, rather than relying on
`File.setExecutable(true)` or trying to execute a Bionic binary directly.

## Guardrails implemented

- Runtime executable and working directory must resolve inside app-private
  storage; symlink/path traversal outside that root is rejected.
- ELF header must identify little-endian ELF64 AArch64 (e_machine 183).
- Dynamic linker must exist on the device.
- `LD_LIBRARY_PATH` is constructed only from explicitly supplied directories
  inside the verified runtime root.
- `LD_PRELOAD` is removed; callers cannot override linker path, HOME, TMPDIR,
  PATH or preload settings through the environment map.
- stdout/stderr are merged and captured in a bounded 64 KiB log buffer.
- The returned process session supports liveness, wait, log retrieval and
  graceful-then-forced shutdown.

## Not yet wired into Play

This class is an execution primitive, not proof that Wine starts. The current
Proton WCP still needs a verified extraction/profile layout, a matching FEXCore
payload, and a complete Android/Bionic shared-library dependency closure.
Wineboot and a small Windows test executable must pass on a physical device
before WakeDroid connects this class to the Play button.

The Wine process also needs a working display server, input bridge, audio
backend, process-tree cleanup and lifecycle handling. Those are still separate
integration gates. Do not mark gameplay as available yet.
