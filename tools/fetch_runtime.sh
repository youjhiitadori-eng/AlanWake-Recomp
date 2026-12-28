#!/usr/bin/env bash
set -euo pipefail
# Download only an explicitly pinned and independently verified bundle.
: "${WAKE_RUNTIME_URL:?Set verified runtime bundle URL}"
: "${WAKE_RUNTIME_SHA256:?Set SHA-256}"
[[ "$WAKE_RUNTIME_SHA256" =~ ^[0-9a-fA-F]{64}$ ]] || exit 2
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
curl --fail --location --proto '=https' --tlsv1.2 "$WAKE_RUNTIME_URL" -o "$tmp/runtime.tar"
printf '%s  %s\n' "$WAKE_RUNTIME_SHA256" "$tmp/runtime.tar" | sha256sum -c -
# Reject archive links and traversal before extraction.
python3 - "$tmp/runtime.tar" <<'PY'
import pathlib, sys, tarfile
with tarfile.open(sys.argv[1]) as t:
    for m in t:
        p = pathlib.PurePosixPath(m.name)
        if p.is_absolute() or '..' in p.parts or not (m.isfile() or m.isdir()):
            raise SystemExit("Unsafe archive member: " + m.name)
PY
mkdir "$tmp/input"
tar --no-same-owner --no-same-permissions -xf "$tmp/runtime.tar" -C "$tmp/input"
WAKE_RUNTIME_INPUT="$tmp/input" bash tools/build_runtime.sh "$@"
