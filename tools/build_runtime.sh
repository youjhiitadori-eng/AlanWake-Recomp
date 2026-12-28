#!/usr/bin/env bash
set -euo pipefail
# Supply independently built, verified Android-compatible ARM64 components.
: "${WAKE_RUNTIME_INPUT:?Set to staged runtime directory}"
root="${1:-app/src/main/assets/runtime}"
for f in wine/bin/wine box64/bin/box64 dxvk/x32/d3d10core.dll rootfs-minimal/lib/aarch64-linux-gnu/libc.so.6; do
  test -s "$WAKE_RUNTIME_INPUT/$f" || { echo "Missing $f" >&2; exit 1; }
done
rm -rf "$root"
mkdir -p "$root"
cp -a "$WAKE_RUNTIME_INPUT/." "$root/"
python3 tools/validate_runtime.py "$root"
