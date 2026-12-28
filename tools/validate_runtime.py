#!/usr/bin/env python3
import hashlib
import pathlib
import re
import sys
import struct
import zipfile

required = {*(f"bin/{x}" for x in ("box64", "wine", "wineserver", "alanwake-runner", "display-server", "input-receiver")), *(f"dxvk/{a}/{x}.dll" for a in ("x32","x64") for x in ("d3d10core","d3d11","dxgi"))}
def fail(s): raise SystemExit(s)
with zipfile.ZipFile(sys.argv[1]) as z:
    files = {}
    total = 0
    for i in z.infolist():
        p = pathlib.PurePosixPath(i.filename)
        if p.is_absolute() or ".." in p.parts or "\\" in i.filename: fail("Unsafe path: " + i.filename)
        if i.filename in files: fail("Duplicate: " + i.filename)
        if i.is_dir(): continue
        mode = (i.external_attr >> 16) & 0o170000
        if mode not in (0, 0o100000): fail("Non-regular entry: " + i.filename)
        total += i.file_size
        if total > 2 * 1024**3: fail("Archive too large")
        files[i.filename] = i
    rootlib = "rootfs-minimal/lib/aarch64-linux-gnu/libc.so.6"
    missing = (required | {"manifest.sha256", rootlib}) - files.keys()
    if missing: fail("Missing: " + ", ".join(sorted(missing)))
    covered = set()
    for line in z.read(files["manifest.sha256"]).decode("ascii").splitlines():
        m = re.fullmatch(r"([0-9a-f]{64})  (.+)", line)
        if not m: fail("Invalid manifest line")
        digest, name = m.groups()
        if name in covered or name not in files or name == "manifest.sha256": fail("Invalid manifest entry: " + name)
        h = hashlib.sha256()
        with z.open(files[name]) as f:
            for chunk in iter(lambda: f.read(1048576), b""): h.update(chunk)
        if h.hexdigest() != digest: fail("Checksum mismatch: " + name)
        covered.add(name)
    if covered != files.keys() - {"manifest.sha256"}: fail("Incomplete manifest")
    for name in required:
        with z.open(files[name]) as f: magic = f.read(4)
        if magic != (b"\x7fELF" if name.startswith("bin/") else b"MZ"): fail("Wrong binary format: " + name)
    with z.open(files[rootlib]) as f: elf = f.read(20)
    if len(elf) < 20 or elf[:6] != b"\\x7fELF\\x02\\x01" or struct.unpack_from("<H", elf, 18)[0] != 183:
        fail("Rootfs libc must be ARM64 little-endian ELF")
    with z.open(files["bin/box64"]) as f: elf = f.read(20)
    if len(elf) < 20 or elf[:6] != b"\\x7fELF\\x02\\x01" or struct.unpack_from("<H", elf, 18)[0] != 183:
        fail("Box64 must be ARM64 little-endian ELF")
    print("Validated layout, hashes and ARM64 headers; execution not tested.")
