#!/usr/bin/env bash
# Builds a minimal Debian trixie arm64 rootfs. Run on ubuntu-24.04-arm (native).
set -euo pipefail

ROOT="${1:-debian-arm64}"
OUT="${2:-artifacts}"
SUDO=""
if [ "$(id -u)" -ne 0 ]; then SUDO="sudo"; fi

rm -rf "$ROOT" "$OUT"
mkdir -p "$OUT"

echo "== debootstrap =="
$SUDO debootstrap --arch=arm64 --variant=minbase trixie "$ROOT" http://deb.debian.org/debian

echo "== installing minimal packages =="
$SUDO chroot "$ROOT" /bin/bash -c '
  set -e
  export DEBIAN_FRONTEND=noninteractive
  apt-get update
  apt-get install -y --no-install-recommends \
    bash coreutils ca-certificates git curl ripgrep less procps openssh-client \
    libtalloc2 2>/dev/null || apt-get install -y --no-install-recommends \
    bash coreutils ca-certificates git curl ripgrep less procps openssh-client
  apt-get clean
  rm -rf /var/lib/apt/lists/* /usr/share/man/* /usr/share/doc/* /usr/share/locale/*
  printf "nameserver 1.1.1.1\nnameserver 8.8.8.8\n" > /etc/resolv.conf
  mkdir -p /root/workspace
'

echo "== packaging =="
$SUDO tar -cJf "$OUT/rootfs-debian-arm64.tar.xz" -C "$ROOT" .
$SUDO tar -czf "$OUT/rootfs-debian-arm64.tar.gz" -C "$ROOT" .
(cd "$OUT" && sha256sum rootfs-debian-arm64.tar.xz > rootfs-debian-arm64.tar.xz.sha256)
(cd "$OUT" && sha256sum rootfs-debian-arm64.tar.gz > rootfs-debian-arm64.tar.gz.sha256)
ls -lh "$OUT"
