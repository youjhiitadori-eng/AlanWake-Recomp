#!/usr/bin/env python3
"""Validate the pinned GameNative Bionic FEXCore content package."""
import argparse
import json
import pathlib
import struct
import sys

REQUIRED = {
    "system32/libarm64ecfex.dll",
    "system32/libwow64fex.dll",
    "system32/FEXOfflineCompiler64.exe",
    "system32/FEXOfflineCompiler32.exe",
}

def fail(message):
    print(f"ERROR: {message}", file=sys.stderr)
    raise SystemExit(1)

def pe_machine(path):
    data = path.read_bytes()
    if len(data) < 0x40 or data[:2] != b"MZ":
        fail(f"Not a PE file: {path}")
    offset = struct.unpack_from("<I", data, 0x3c)[0]
    if offset + 6 > len(data) or data[offset:offset + 4] != b"PE\0\0":
        fail(f"Invalid PE header: {path}")
    return struct.unpack_from("<H", data, offset + 4)[0]

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", required=True, type=pathlib.Path)
    parser.add_argument("--manifest", required=True, type=pathlib.Path)
    args = parser.parse_args()
    root = args.root.resolve()
    manifest = json.loads(args.manifest.read_text(encoding="utf-8"))
    profile_path = root / "profile.json"
    if not profile_path.is_file():
        fail("profile.json missing")
    profile = json.loads(profile_path.read_text(encoding="utf-8"))
    if profile.get("type") != "FEXCore":
        fail("profile type is not FEXCore")
    if profile.get("versionName") != manifest["profile"]["version_name"]:
        fail("FEXCore versionName mismatch")
    if int(profile.get("versionCode", -1)) != int(manifest["profile"]["version_code"]):
        fail("FEXCore versionCode mismatch")
    listed = set()
    for item in profile.get("files", []):
        source = item.get("source", "")
        target = item.get("target", "")
        if not source or not target.startswith("${system32}/"):
            fail(f"Invalid profile mapping: {item}")
        listed.add(source)
    if listed != REQUIRED:
        fail(f"Profile file set mismatch: {sorted(listed)}")
    actual = {p.relative_to(root).as_posix() for p in root.rglob("*") if p.is_file()}
    if actual != REQUIRED | {"profile.json"}:
        fail(f"Unexpected/incomplete package files: {sorted(actual)}")
    machines = {}
    for rel in sorted(REQUIRED):
        path = root / rel
        if not path.is_file() or path.stat().st_size == 0:
            fail(f"Missing/empty file: {rel}")
        if rel.endswith(".dll"):
            machines[rel] = f"0x{pe_machine(path):04x}"
    expected = manifest["verification"]["pe_machine"]
    if machines != expected:
        fail(f"PE machine values differ from manifest: {machines}")
    print("FEXCore WCP validation passed.")
    print(json.dumps({
        "version": manifest["version"],
        "profile_type": profile["type"],
        "files": sorted(actual),
        "pe_machine": machines,
        "device_execution": "not tested"
    }, indent=2))

if __name__ == "__main__":
    main()
