#!/usr/bin/env bash
# Builds a small proot bundle for Android/arm64 from the official Termux
# packages. Requires: curl, ar, tar, patchelf. Intended to run on ubuntu-24.04.
set -euo pipefail

BASE="${PROOT_REPO_BASE:-https://packages.termux.dev/apt/termux-main}"
OUT="${1:-proot-arm64}"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "Fetching Termux package index..."
curl -fsSL --retry 3 "$BASE/dists/stable/main/binary-aarch64/Packages" -o "$WORK/Packages"

fetch_deb() {
  local name="$1"
  local filename
  filename=$(tr -d '\r' < "$WORK/Packages" \
    | grep -A24 "^Package: ${name}$" \
    | grep -m1 '^Filename:' \
    | cut -d' ' -f2)
  if [ -z "$filename" ]; then
    echo "Package not found: $name" >&2
    exit 1
  fi
  echo "  $name -> $filename"
  curl -fsSL --retry 3 "$BASE/$filename" -o "$WORK/$name.deb"
  mkdir -p "$WORK/$name"
  (cd "$WORK/$name" && ar x ../"$name.deb" && tar xf data.tar.*)
}

for pkg in proot libtalloc libandroid-shmem; do
  fetch_deb "$pkg"
done

P="$WORK/proot/data/data/com.termux/files/usr"
mkdir -p "$OUT"
cp "$P/bin/proot" "$OUT/libproot.so"
cp "$P/libexec/proot/loader" "$OUT/libproot-loader.so"
TALLOC=$(find "$WORK/libtalloc/data/data/com.termux/files/usr/lib" -maxdepth 1 -name 'libtalloc.so*' | head -n 1)
cp "$TALLOC" "$OUT/libtalloc.so"
cp "$WORK/libandroid-shmem/data/data/com.termux/files/usr/lib/libandroid-shmem.so" "$OUT/libandroid-shmem.so"
if [ -f "$P/share/doc/proot/copyright" ]; then
  cp "$P/share/doc/proot/copyright" "$OUT/PRoot-copyright.txt"
else
  printf 'PRoot is licensed under GPL-2.0-or-later.\nSource: https://github.com/proot-me/PRoot\n' > "$OUT/PRoot-copyright.txt"
fi

# Termux binaries carry /data/data/com.termux/... in RUNPATH. Point them at
# their own directory so the extracted bundle works from filesDir.
for f in "$OUT"/libproot.so "$OUT"/libproot-loader.so "$OUT"/libtalloc.so "$OUT"/libandroid-shmem.so; do
  # Static binaries have no .dynamic section and need no rpath.
  if readelf -S "$f" 2>/dev/null | grep -q '\.dynamic'; then
    patchelf --set-rpath '$ORIGIN' "$f"
  fi
done

# The Termux file is named libtalloc.so.2 (SONAME) but Android only extracts
# names ending in .so from jniLibs. Align SONAME and the NEEDED entry.
if [ -f "$OUT/libtalloc.so" ]; then
  patchelf --set-soname libtalloc.so "$OUT/libtalloc.so"
  patchelf --replace-needed libtalloc.so.2 libtalloc.so "$OUT/libproot.so"
fi

chmod 0755 "$OUT"/*
echo "proot bundle ready in $OUT"
ls -l "$OUT"
