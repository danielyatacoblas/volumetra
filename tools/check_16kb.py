"""Checks 16 KB page-size compatibility of every native library inside an APK.

Usage: python -I tools/check_16kb.py app/build/outputs/apk/release/app-release.apk

Pass when, for each lib/<abi>/*.so:
  * every PT_LOAD segment has p_align >= 16384 (ELF built for 16 KB pages), and
  * the .so is stored uncompressed and its data offset in the zip is 16 KB aligned
    (needed for useLegacyPackaging = false).
32-bit ABIs are reported but do not fail the check (16 KB applies to 64-bit).
"""
import struct
import sys
import zipfile

PAGE = 16384


def load_aligns(data: bytes):
    if data[:4] != b"\x7fELF":
        return None
    is64 = data[4] == 2
    endian = "<" if data[5] == 1 else ">"
    if is64:
        phoff = struct.unpack_from(endian + "Q", data, 0x20)[0]
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 0x36)
    else:
        phoff = struct.unpack_from(endian + "I", data, 0x1C)[0]
        phentsize, phnum = struct.unpack_from(endian + "HH", data, 0x2A)
    aligns = []
    for i in range(phnum):
        off = phoff + i * phentsize
        p_type = struct.unpack_from(endian + "I", data, off)[0]
        if p_type != 1:  # PT_LOAD
            continue
        if is64:
            p_align = struct.unpack_from(endian + "Q", data, off + 0x30)[0]
        else:
            p_align = struct.unpack_from(endian + "I", data, off + 0x1C)[0]
        aligns.append(p_align)
    return aligns


def main(path: str) -> int:
    bad = 0
    raw = open(path, "rb").read()
    with zipfile.ZipFile(path) as z:
        for info in z.infolist():
            if not (info.filename.startswith("lib/") and info.filename.endswith(".so")):
                continue
            abi = info.filename.split("/")[1]
            data = z.read(info)
            aligns = load_aligns(data) or []
            elf_ok = bool(aligns) and min(aligns) >= PAGE
            # Lengths from the LOCAL file header: zipalign pads its extra field, not the central one.
            name_len, extra_len = struct.unpack_from("<HH", raw, info.header_offset + 26)
            data_offset = info.header_offset + 30 + name_len + extra_len
            stored = info.compress_type == zipfile.ZIP_STORED
            zip_ok = stored and data_offset % PAGE == 0
            is64 = abi in ("arm64-v8a", "x86_64")
            ok = elf_ok and zip_ok
            status = "OK " if ok else ("FAIL" if is64 else "warn")
            if not ok and is64:
                bad += 1
            print(f"{status} {info.filename}  min p_align={min(aligns) if aligns else '?'}  "
                  f"stored={stored}  zip_offset%16K={data_offset % PAGE}")
    print("16 KB check:", "PASS" if bad == 0 else f"FAIL ({bad} libraries)")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
