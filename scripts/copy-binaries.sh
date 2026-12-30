#!/bin/bash
#
# Copy the binaries built by GitHub (binaries/) into the app (app/src/main/res/raw/).
# All files are checked first; nothing is copied if one of them is missing or unusable.
#
# Usage:
#   scripts/copy-binaries.sh           check and copy
#   scripts/copy-binaries.sh --check   check only
#
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
SRC="binaries"
DST="app/src/main/res/raw"

case "${1:-}" in
    ""|--check) ;;
    *) echo "Usage: $0 [--check]"; exit 1 ;;
esac

files=()
for name in busybox iptables ip6tables nflog; do
    for arch in arm arm64 x86; do
        files+=("${name}_${arch}")
    done
done

python3 -I - "$SRC" "${files[@]}" <<'PY'
import os, struct, sys

MACHINE = {"arm": 40, "arm64": 183, "x86": 3}
# Bionic refuses executables whose TLS segment is aligned below this
TLS_ALIGN = {"arm": 32, "arm64": 64, "x86": 0}
PAGE_16K = 0x4000

def problems(path, arch):
    if not os.path.isfile(path):
        return ["missing"]
    with open(path, "rb") as f:
        d = f.read()
    if d[:4] != b"\x7fELF":
        return ["not an ELF binary"]
    is64 = d[4] == 2
    if struct.unpack_from("<H", d, 18)[0] != MACHINE[arch]:
        return ["built for another architecture"]
    if is64:
        phoff, = struct.unpack_from("<Q", d, 32)
        size, count = struct.unpack_from("<HH", d, 54)
    else:
        phoff, = struct.unpack_from("<I", d, 28)
        size, count = struct.unpack_from("<HH", d, 42)
    found, loads = [], 0
    for i in range(count):
        at = phoff + i * size
        if is64:
            kind, _, off, vaddr, _, _, _, align = struct.unpack_from("<IIQQQQQQ", d, at)
        else:
            kind, off, vaddr, _, _, _, _, align = struct.unpack_from("<IIIIIIII", d, at)
        if kind == 1:
            loads += 1
            if arch == "arm64" and (align < PAGE_16K or (vaddr - off) % PAGE_16K):
                found.append("not aligned for 16 KB pages (0x%x)" % align)
        elif kind == 7 and align < TLS_ALIGN[arch]:
            found.append("TLS alignment %d, needs %d" % (align, TLS_ALIGN[arch]))
    if not loads:
        found.append("no LOAD segments")
    return sorted(set(found))

src, bad = sys.argv[1], 0
for name in sys.argv[2:]:
    found = problems(os.path.join(src, name), name.rsplit("_", 1)[1])
    print("%-4s %-16s %s" % ("BAD" if found else "ok", name, ", ".join(found)))
    bad += bool(found)
if bad:
    sys.exit("\n%d file(s) can't be used. Nothing was copied." % bad)
PY

[ "${1:-}" = "--check" ] && exit 0

echo
changed=0
for f in "${files[@]}"; do
    if ! cmp -s "$SRC/$f" "$DST/$f"; then
        cp "$SRC/$f" "$DST/$f"
        echo "copied $f"
        changed=$((changed + 1))
    fi
done
echo "$changed of ${#files[@]} files updated in $DST"
