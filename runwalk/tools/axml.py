#!/usr/bin/env python3
"""Encode a text AndroidManifest.xml into Android's binary XML (what aapt2 normally does).

Only the android: attributes listed in ATTRS are supported; add an entry (resource id from
android.R.attr, plus its value kind) to use another one. "@type/name" references are resolved
through the ids that tools/res.py assigns.
"""
import struct
import xml.etree.ElementTree as ET

ANDROID_NS = "http://schemas.android.com/apk/res/android"

# attribute name -> (resource id, value kind)
ATTRS = {
    "label": (0x01010001, "string"),
    "icon": (0x01010002, "ref"),
    "name": (0x01010003, "string"),
    "exported": (0x01010010, "bool"),
    "launchMode": (0x0101001D, "enum"),
    "screenOrientation": (0x0101001E, "enum"),
    "minSdkVersion": (0x0101020C, "int"),
    "versionCode": (0x0101021B, "int"),
    "versionName": (0x0101021C, "string"),
    "targetSdkVersion": (0x01010270, "int"),
    "allowBackup": (0x01010280, "bool"),
    "foregroundServiceType": (0x01010599, "flags"),
    "drawable": (0x01010199, "ref"),
    "roundIcon": (0x0101052C, "ref"),
}

ENUMS = {
    "launchMode": {"standard": 0, "singleTop": 1, "singleTask": 2, "singleInstance": 3},
    "screenOrientation": {"unspecified": -1, "landscape": 0, "portrait": 1, "user": 2,
                          "behind": 3, "sensor": 4, "nosensor": 5},
    "foregroundServiceType": {"dataSync": 0x1, "mediaPlayback": 0x2, "phoneCall": 0x4,
                              "location": 0x8, "connectedDevice": 0x10, "mediaProjection": 0x20,
                              "camera": 0x40, "microphone": 0x80, "health": 0x100,
                              "remoteMessaging": 0x200, "systemExempted": 0x400,
                              "shortService": 0x800, "specialUse": 0x40000000},
}

# Res_value data types
TYPE_REFERENCE = 0x01
TYPE_STRING, TYPE_INT_DEC, TYPE_INT_HEX, TYPE_INT_BOOLEAN = 0x03, 0x10, 0x11, 0x12
NO_INDEX = 0xFFFFFFFF

RES_STRING_POOL_TYPE = 0x0001
RES_XML_TYPE = 0x0003
RES_XML_START_NAMESPACE_TYPE = 0x0100
RES_XML_END_NAMESPACE_TYPE = 0x0101
RES_XML_START_ELEMENT_TYPE = 0x0102
RES_XML_END_ELEMENT_TYPE = 0x0103
RES_XML_RESOURCE_MAP_TYPE = 0x0180


def split(tag):
    """'{uri}local' -> (uri, local); 'local' -> (None, local)."""
    if tag.startswith("{"):
        uri, local = tag[1:].split("}", 1)
        return uri, local
    return None, tag


def typed_value(local, text, refs):
    """Return (data type, data) for an android: attribute value."""
    kind = ATTRS[local][1]
    if kind == "ref":
        if text not in refs:
            raise ValueError(f"android:{local}={text!r}: unknown resource")
        return TYPE_REFERENCE, refs[text]
    if kind == "string":
        return TYPE_STRING, None
    if kind == "int":
        return TYPE_INT_DEC, int(text, 0) & 0xFFFFFFFF
    if kind == "bool":
        if text not in ("true", "false"):
            raise ValueError(f"android:{local} must be true or false, not {text!r}")
        return TYPE_INT_BOOLEAN, 0xFFFFFFFF if text == "true" else 0
    if kind == "enum":
        return TYPE_INT_DEC, ENUMS[local][text] & 0xFFFFFFFF
    if kind == "flags":
        value = 0
        for part in text.split("|"):
            value |= ENUMS[local][part.strip()]
        return TYPE_INT_HEX, value
    raise ValueError(kind)


def string_pool(strings):
    """A UTF-16 ResStringPool chunk."""
    offsets, data = [], b""
    for s in strings:
        u = s.encode("utf-16-le")
        if len(s) > 0x7FFF:
            raise ValueError("string too long")
        offsets.append(len(data))
        data += struct.pack("<H", len(u) // 2) + u + b"\x00\x00"
    while len(data) % 4:
        data += b"\x00"
    header_size = 28
    strings_start = header_size + 4 * len(strings)
    pool = struct.pack("<HHIIIIII", RES_STRING_POOL_TYPE, header_size, strings_start + len(data),
                       len(strings), 0, 0, strings_start, 0)
    return pool + b"".join(struct.pack("<I", o) for o in offsets) + data


def encode(root, refs=None):
    """Binary XML for an ElementTree root; refs maps "@type/name" to resource ids."""
    refs = refs or {}
    elements = list(root.iter())

    # The string pool starts with android: attribute names in resource-id order so that the
    # resource map (string index -> attribute id) lines up with them.
    used = sorted({ATTRS[split(k)[1]][0]: split(k)[1]
                   for el in elements for k in el.attrib
                   if split(k)[0] == ANDROID_NS}.items())
    for uri, local in (split(k) for el in elements for k in el.attrib):
        if uri == ANDROID_NS and local not in ATTRS:
            raise ValueError(f"unsupported attribute android:{local}; add it to ATTRS")
    strings = [local for _, local in used]
    res_ids = [rid for rid, _ in used]
    index = {s: i for i, s in enumerate(strings)}

    def ref(s):
        if s not in index:
            index[s] = len(strings)
            strings.append(s)
        return index[s]

    ref("android")
    ref(ANDROID_NS)

    body = []
    line = [1]

    def node(chunk_type, ext):
        size = 16 + len(ext)
        line[0] += 1
        return struct.pack("<HHIII", chunk_type, 16, size, line[0], NO_INDEX) + ext

    body.append(node(RES_XML_START_NAMESPACE_TYPE, struct.pack("<II", ref("android"), ref(ANDROID_NS))))

    def walk(el):
        uri, local = split(el.tag)
        if uri is not None:
            raise ValueError(f"namespaced element {el.tag} not supported")
        attrs = []
        for key, text in el.attrib.items():
            a_uri, a_local = split(key)
            if a_uri == ANDROID_NS:
                rid = ATTRS[a_local][0]
                dtype, data = typed_value(a_local, text, refs)
                if dtype == TYPE_STRING:
                    raw = data = ref(text)
                else:
                    raw = NO_INDEX
                attrs.append((0, rid, ref(ANDROID_NS), index[a_local], raw, dtype, data))
            elif a_uri is None:
                s = ref(text)
                attrs.append((1, 0, NO_INDEX, ref(a_local), s, TYPE_STRING, s))
            else:
                raise ValueError(f"attribute namespace {a_uri} not supported")
        # Android walks attributes in resource-id order; un-ided ones go last.
        attrs.sort(key=lambda a: (a[0], a[1], a[3]))
        ext = struct.pack("<IIHHHHHH", NO_INDEX, ref(local), 20, 20, len(attrs), 0, 0, 0)
        for _, _, ns, name, raw, dtype, data in attrs:
            ext += struct.pack("<IIIHBBI", ns, name, raw, 8, 0, dtype, data)
        body.append(node(RES_XML_START_ELEMENT_TYPE, ext))
        for child in el:
            walk(child)
        body.append(node(RES_XML_END_ELEMENT_TYPE, struct.pack("<II", NO_INDEX, ref(local))))

    walk(root)
    body.append(node(RES_XML_END_NAMESPACE_TYPE, struct.pack("<II", ref("android"), ref(ANDROID_NS))))

    pool = string_pool(strings)

    resmap = struct.pack("<HHI", RES_XML_RESOURCE_MAP_TYPE, 8, 8 + 4 * len(res_ids))
    resmap += b"".join(struct.pack("<I", r) for r in res_ids)

    payload = pool + resmap + b"".join(body)
    return struct.pack("<HHI", RES_XML_TYPE, 8, 8 + len(payload)) + payload
