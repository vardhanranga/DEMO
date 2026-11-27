#!/usr/bin/env python3
"""Compiles the app's resources and manifest, standing in for aapt2.

Writes into OUT_DIR:
  AndroidManifest.xml       binary XML
  resources.arsc            resource table (package 0x7f)
  res/...                   the files the table points at (binary XML or PNG as-is)

Usage: res.py OUT_DIR
"""
import os
import shutil
import struct
import sys
import xml.etree.ElementTree as ET

from axml import encode, string_pool

PACKAGE = "com.runwalk.timer"
PACKAGE_ID = 0x7F

RES_TABLE_TYPE = 0x0002
RES_TABLE_PACKAGE_TYPE = 0x0200
RES_TABLE_TYPE_TYPE = 0x0201
RES_TABLE_TYPE_SPEC_TYPE = 0x0202
NO_ENTRY = 0xFFFFFFFF
TYPE_STRING = 0x03
TYPE_INT_COLOR_ARGB8 = 0x1C
CONFIG_DENSITY = 0x0100
DENSITY_XXXHIGH = 640

# (type, name, config, value). config: None = default, or a density in dpi.
# value: ("file", source path, path inside the APK) or ("color", 0xAARRGGBB).
RESOURCES = [
    ("color", "icon_bg", None, ("color", 0xFF101418)),
    ("drawable", "icon_fg", DENSITY_XXXHIGH,
     ("file", "res/drawable-xxxhdpi/icon_fg.png", "res/drawable-xxxhdpi-v4/icon_fg.png")),
    ("drawable", "icon_mono", DENSITY_XXXHIGH,
     ("file", "res/drawable-xxxhdpi/icon_mono.png", "res/drawable-xxxhdpi-v4/icon_mono.png")),
    ("mipmap", "ic_launcher", None,
     ("file", "res/mipmap/ic_launcher.xml", "res/mipmap-anydpi-v26/ic_launcher.xml")),
]


def assign_ids():
    """Resource ids 0x7fTTEEEE in declaration order."""
    types, ids = [], {}
    for rtype, name, _, _ in RESOURCES:
        if rtype not in types:
            types.append(rtype)
        t = types.index(rtype) + 1
        e = sum(1 for k in ids if k.startswith(f"@{rtype}/"))
        ids[f"@{rtype}/{name}"] = (PACKAGE_ID << 24) | (t << 16) | e
    return types, ids


def config(density):
    """ResTable_config, 64 bytes. Only density (and the matching -v4) are used."""
    c = bytearray(64)
    struct.pack_into("<I", c, 0, 64)
    if density:
        struct.pack_into("<H", c, 14, density)   # screenType.density
        struct.pack_into("<H", c, 24, 4)         # version.sdkVersion, as aapt2 adds for densities
    return bytes(c)


def build_table(types, ids):
    paths = [v[2] for _, _, _, v in RESOURCES if v[0] == "file"]
    keys = [name for _, name, _, _ in RESOURCES]

    chunks = b""
    for t_index, rtype in enumerate(types, start=1):
        entries = [r for r in RESOURCES if r[0] == rtype]
        count = len(entries)
        spec_flags = [CONFIG_DENSITY if r[2] else 0 for r in entries]
        chunks += struct.pack("<HHIBBHI", RES_TABLE_TYPE_SPEC_TYPE, 16, 16 + 4 * count, t_index, 0, 0, count)
        chunks += b"".join(struct.pack("<I", f) for f in spec_flags)

        for cfg in sorted({r[2] or 0 for r in entries}):
            offsets, data = [], b""
            for _, name, rcfg, value in entries:
                if (rcfg or 0) != cfg:
                    offsets.append(NO_ENTRY)
                    continue
                offsets.append(len(data))
                if value[0] == "file":
                    dtype, d = TYPE_STRING, paths.index(value[2])
                else:
                    dtype, d = TYPE_INT_COLOR_ARGB8, value[1]
                data += struct.pack("<HHI", 8, 0, keys.index(name))   # ResTable_entry
                data += struct.pack("<HBBI", 8, 0, dtype, d)          # Res_value
            header_size = 20 + 64
            entries_start = header_size + 4 * count
            chunks += struct.pack("<HHIBBHII", RES_TABLE_TYPE_TYPE, header_size, entries_start + len(data),
                                  t_index, 0, 0, count, entries_start)
            chunks += config(cfg)
            chunks += b"".join(struct.pack("<I", o) for o in offsets) + data

    type_pool = string_pool(types)
    key_pool = string_pool(keys)
    header_size = 288
    name = PACKAGE.encode("utf-16-le").ljust(256, b"\x00")
    body = type_pool + key_pool + chunks
    package = struct.pack("<HHII", RES_TABLE_PACKAGE_TYPE, header_size, header_size + len(body), PACKAGE_ID)
    package += name
    package += struct.pack("<IIIII", header_size, len(types), header_size + len(type_pool), len(keys), 0)
    package += body

    values = string_pool(paths)
    return struct.pack("<HHII", RES_TABLE_TYPE, 12, 12 + len(values) + len(package), 1) + values + package


def main():
    out = sys.argv[1]
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    types, ids = assign_ids()

    with open(os.path.join(out, "resources.arsc"), "wb") as f:
        f.write(build_table(types, ids))
    for _, _, _, value in RESOURCES:
        if value[0] != "file":
            continue
        src, dst = os.path.join(root, value[1]), os.path.join(out, value[2])
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if src.endswith(".xml"):
            with open(dst, "wb") as f:
                f.write(encode(ET.parse(src).getroot(), ids))
        else:
            shutil.copyfile(src, dst)
    with open(os.path.join(out, "AndroidManifest.xml"), "wb") as f:
        f.write(encode(ET.parse(os.path.join(root, "AndroidManifest.xml")).getroot(), ids))
    for ref, rid in ids.items():
        print(f"  0x{rid:08x} {ref}")


if __name__ == "__main__":
    main()
