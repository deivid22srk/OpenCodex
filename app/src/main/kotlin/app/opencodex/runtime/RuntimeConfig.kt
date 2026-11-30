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

    /**
     * `codex-code-mode-host` — the companion binary `codex` spawns for
     * "code mode" (the tool that runs shell commands/JS). Without it every
     * command execution fails with:
     *   "/usr/local/bin/codex-code-mode-host not found".
     *
     * Codex resolves it through `InstallContext::code_mode_host_program()`:
     * first `<dir-of-codex>/codex-resources/codex-code-mode-host`, then the
     * sibling `<dir-of-codex>/codex-code-mode-host`. Because our `codex` lives
     * at `/usr/local/bin/codex`, installing the host as a sibling
     * (`/usr/local/bin/codex-code-mode-host`) satisfies the second lookup.
     *
     * Published as its own asset on the same release; sha is verified against
     * the `.sigstore`-sibling asset list (see docs/bugfix).
     */
    const val CODE_MODE_HOST_URL =
        "https://github.com/openai/codex/releases/download/rust-v$CODEX_VERSION/" +
            "codex-code-mode-host-aarch64-unknown-linux-musl.tar.gz"
    const val CODE_MODE_HOST_SHA256 = "b6637ebaa353ea3a934d40e3751289a9a39ed81cf96fe3fa3afea11e3840dc68"

    const val PROOT_URL = "$BASE/$ROOTFS_TAG/proot-arm64.tar.gz"
    const val PROOT_SHA_URL = "$BASE/$ROOTFS_TAG/proot-arm64.tar.gz.sha256"

    const val WORKSPACE = "/root/workspace"
    const val IDLE_TIMEOUT_MS = 10 * 60 * 1000L
}
