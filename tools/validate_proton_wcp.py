#!/usr/bin/env python3
"""Validate an extracted GameNative ARM64EC Proton WCP before integration."""
import argparse
import json
import pathlib
import subprocess
import sys

REQUIRED_FILES = ("bin/wine", "bin/wineserver", "bin/wineboot")
REQUIRED_DIRS = ("lib/wine", "share/wine")

def fail(message):
    print(f"ERROR: {message}", file=sys.stderr)
    raise SystemExit(1)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", required=True, type=pathlib.Path)
    parser.add_argument("--version", required=True)
    args = parser.parse_args()
    root = args.root.resolve()

    profile_path = root / "profile.json"
    if not profile_path.is_file():
        fail("WCP missing profile.json")
    try:
        profile = json.loads(profile_path.read_text(encoding="utf-8"))
    except Exception as exc:
        fail(f"Invalid profile.json: {exc}")
    profile_text = json.dumps(profile, sort_keys=True).lower()
    if "arm64ec" not in profile_text:
        fail("profile.json does not identify an ARM64EC runtime")
    if args.version.lower() not in profile_text and "proton" not in profile_text:
        fail("profile.json does not look like the expected Proton runtime")

    for rel in REQUIRED_FILES:
        item = root / rel
        if not item.is_file() or item.stat().st_size == 0:
            fail(f"Missing/empty required runtime binary: {rel}")
    for rel in REQUIRED_DIRS:
        item = root / rel
        if not item.is_dir():
            fail(f"Missing runtime directory: {rel}")

    prefix = root / "prefixPack.txz"
    if not prefix.is_file() or prefix.stat().st_size == 0:
        fail("Missing prefixPack.txz; runtime package is incomplete")

    for rel in REQUIRED_FILES:
        result = subprocess.run(["readelf", "-h", str(root / rel)],
                                text=True, capture_output=True)
        if result.returncode != 0 or "AArch64" not in result.stdout:
            fail(f"{rel} is not a valid AArch64 ELF host executable")

    print("WCP validation passed.")
    print("Architecture: ARM64EC guest / AArch64 Android host")
    print(f"Version requested: {args.version}")
    print("Required Wine binaries, library tree and prefix pack are present.")
    print("This validates package structure only; it does not prove Android launch or game compatibility.")

if __name__ == "__main__":
    main()
