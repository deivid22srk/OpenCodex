package app.opencodex.runtime

/** Versioned endpoints. The rootfs/Codex assets are published by this repo's releases. */
object RuntimeConfig {
    const val OWNER = "deivid22srk"
    const val REPO = "OpenCodex"
    const val ROOTFS_TAG = "rootfs-v1"
    const val BASE = "https://github.com/$OWNER/$REPO/releases/download"

    const val ROOTFS_URL = "$BASE/$ROOTFS_TAG/rootfs-debian-arm64.tar.gz"
    const val ROOTFS_SHA_URL = "$BASE/$ROOTFS_TAG/rootfs-debian-arm64.tar.gz.sha256"
    // Pinned hash of the immutable rootfs-v1 asset. Prefer this over the
    // sidecar so a CDN/release update can never pair a new hash with an old
    // cached archive.
    const val ROOTFS_SHA256 = "ec7140bc8a0e1865e5d7189ee586fd235e6bfc42c80181a59c697522897103a0"

    // Pinned to a published release; update deliberately after testing on a device.
    const val CODEX_VERSION = "0.172.0"
    const val CODEX_URL =
        "https://github.com/openai/codex/releases/download/rust-v$CODEX_VERSION/codex-aarch64-unknown-linux-musl.tar.gz"
    // SHA-256 of the pinned official asset, computed from the release tarball.
    const val CODEX_SHA256 = "0b99526c185a4425fe96a2214fb7b6a6a7f7c1471883b7afbebe97e15e83e79e"

    const val PROOT_URL = "$BASE/$ROOTFS_TAG/proot-arm64.tar.gz"
    const val PROOT_SHA_URL = "$BASE/$ROOTFS_TAG/proot-arm64.tar.gz.sha256"

    const val WORKSPACE = "/root/workspace"
    const val IDLE_TIMEOUT_MS = 10 * 60 * 1000L
}
