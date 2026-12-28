#!/usr/bin/env python3
"""Audit AArch64 ELF dependencies in the Android/Bionic Proton WCP."""
import argparse
import json
import pathlib
import re
import subprocess
import sys

SYSTEM_LIBS = {
    "libc.so", "libdl.so", "libm.so", "liblog.so", "libandroid.so",
    "libEGL.so", "libGLESv1_CM.so", "libGLESv2.so", "libvulkan.so",
    "libz.so", "libc++_shared.so", "libjnigraphics.so", "libOpenSLES.so",
    "libaaudio.so", "libmediandk.so", "libnativewindow.so", "libsync.so",
}

def output(*args):
    return subprocess.run(args, capture_output=True, text=True)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", required=True, type=pathlib.Path)
    ap.add_argument("--output", required=True, type=pathlib.Path)
    args = ap.parse_args()
    root = args.root.resolve()
    records = []
    bundled = set()
    for p in root.rglob("*"):
        if not p.is_file():
            continue
        h = output("readelf", "-h", str(p))
        if h.returncode or "AArch64" not in h.stdout:
            continue
        d = output("readelf", "-d", str(p)).stdout
        needed = re.findall(r"Shared library: \[(.*?)\]", d)
        bundled.add(p.name)
        records.append({"path": str(p.relative_to(root)), "needed": needed})
    unresolved = sorted({
        dep for item in records for dep in item["needed"]
        if dep not in bundled and dep not in SYSTEM_LIBS
    })
    interpreter = output("readelf", "-l", str(root / "lib/wine/aarch64-unix/wine")).stdout
    match = re.search(r"Requesting program interpreter: (.*?)\]", interpreter)
    report = {
        "runtime": "Proton 11.0-3 ARM64EC",
        "elf_count": len(records),
        "wine_interpreter": match.group(1) if match else None,
        "system_libraries_allowlisted": sorted(SYSTEM_LIBS),
        "external_dependencies_not_in_wcp_or_android_allowlist": unresolved,
        "elf_dependencies": records,
        "status": "audit-only; device load not tested"
    }
    args.output.write_text(json.dumps(report, indent=2))
    print(json.dumps({
        "elf_count": len(records),
        "wine_interpreter": report["wine_interpreter"],
        "external_dependencies_not_in_wcp_or_android_allowlist": unresolved
    }, indent=2))
    if not records or report["wine_interpreter"] != "/system/bin/linker64":
        raise SystemExit("Wine host ELF is not confirmed as Android/Bionic AArch64.")
if __name__ == "__main__":
    main()
