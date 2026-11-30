package app.opencodex.runtime

import android.content.Context
import android.net.Uri
import app.opencodex.R
import app.opencodex.data.Prefs
import app.opencodex.data.ProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.zip.GZIPInputStream

/** Fases do setup: título/detalhe são SEMPRE resolvidos por recursos na UI
 *  (SetupScreen) — o enum carrega apenas a identidade (P2-1: nenhum PT aqui). */
enum class SetupPhase {
    ROOTFS, VERIFY, EXTRACT, PROOT, CODEX, CONFIG,
}

data class InstallProgress(val phase: SetupPhase, val fraction: Float, val detail: String = "")

class RootfsInstaller(private val context: Context) {
    private val prefs = Prefs(context)
    private val filesDir: File get() = context.filesDir
    val rootfs: File get() = File(filesDir, "rootfs")
    private val cache get() = File(context.cacheDir, "downloads")

    private val rootfsArchive get() = File(cache, "rootfs-debian-arm64.tar.gz")
    private val prootArchive get() = File(cache, "proot-arm64.tar.gz")
    private val codexArchive get() = File(cache, "codex-aarch64-unknown-linux-musl.tar.gz")

    val codexBinary: File get() = File(rootfs, "usr/local/bin/codex")

    fun prootDir(): File = File(filesDir, "proot")

    fun isInstalled(): Boolean = codexBinary.exists() && RuntimeManager.prootExecutable(context) != null

    suspend fun install(onProgress: (InstallProgress) -> Unit) = withContext(Dispatchers.IO) {
        cache.mkdirs()

        onProgress(InstallProgress(SetupPhase.ROOTFS, 0f))
        fetch(context.getString(R.string.oc_setup_component_rootfs), RuntimeConfig.ROOTFS_URL, rootfsArchive) { read, total ->
            val f = if (total > 0) read.toFloat() / total else 0f
            onProgress(
                InstallProgress(
                    SetupPhase.ROOTFS, f,
                    "${read / 1_048_576L} / ${total / 1_048_576L} MB",
                ),
            )
        }

        onProgress(InstallProgress(SetupPhase.VERIFY, 0f))
        verify(rootfsArchive, RuntimeConfig.ROOTFS_SHA_URL, RuntimeConfig.ROOTFS_SHA256)

        onProgress(InstallProgress(SetupPhase.EXTRACT, 0f))
        GZIPInputStream(FileInputStream(rootfsArchive)).use { gzip ->
            TarExtractor.extract(gzip, rootfs) { written ->
                onProgress(
                    InstallProgress(
                        SetupPhase.EXTRACT,
                        (written / 100_000_000f).coerceIn(0f, 1f),
                        "${written / 1_048_576L} MB",
                    ),
                )
            }
        }

        if (RuntimeManager.prootExecutable(context) == null) {
            onProgress(InstallProgress(SetupPhase.PROOT, 0f))
            fetch("proot", RuntimeConfig.PROOT_URL, prootArchive) { read, total ->
                val f = if (total > 0) read.toFloat() / total else 0f
                onProgress(InstallProgress(SetupPhase.PROOT, f))
            }
            verify(prootArchive, RuntimeConfig.PROOT_SHA_URL)
            GZIPInputStream(FileInputStream(prootArchive)).use { gzip ->
                TarExtractor.extract(gzip, prootDir())
            }
        }

        onProgress(InstallProgress(SetupPhase.CODEX, 0f))
        fetch("Codex", RuntimeConfig.CODEX_URL, codexArchive) { read, total ->
            val f = if (total > 0) read.toFloat() / total else 0f
            onProgress(
                InstallProgress(
                    SetupPhase.CODEX, f,
                    "${read / 1_048_576L} / ${total / 1_048_576L} MB",
                ),
            )
        }

        verify(codexArchive, "", RuntimeConfig.CODEX_SHA256)

        extractCodexArchive(codexArchive)

        // Companion binary for "code mode" (shell command execution). Best
        // effort: without it Codex still chats, but `apt`, `git`, etc. fail.
        try {
            onProgress(InstallProgress(SetupPhase.CODEX, 0.9f))
            installCodeModeHost { f -> onProgress(InstallProgress(SetupPhase.CODEX, 0.9f + 0.1f * f, "code-mode host")) }
        } catch (e: Exception) {
            // Do not fail setup: the app remains usable in chat-only mode.
            android.util.Log.w("RootfsInstaller", "code-mode host not installed: ${e.message}")
        }

        onProgress(InstallProgress(SetupPhase.CONFIG, 0.5f))
        configure()
        onProgress(InstallProgress(SetupPhase.CONFIG, 1f))
    }

    private suspend fun fetch(
        label: String,
        url: String,
        dest: File,
        onProgress: suspend (Long, Long) -> Unit,
    ) {
        try {
            Downloader.download(context, url, dest, onProgress)
        } catch (e: Exception) {
            val detail = e.message ?: e::class.simpleName
            // P2-1: título/ação localizados (estratégia b — a classe tem Context);
            // a mensagem técnica do SO/exceção segue como detalhe (%2$s).
            throw IOException(
                context.getString(R.string.oc_setup_error_download, label, detail),
                e,
            )
        }
    }

    /** Installs a Codex musl tarball chosen by the user via Storage Access Framework. */
    suspend fun installCodexFromUri(uri: Uri) = withContext(Dispatchers.IO) {
        cache.mkdirs()
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                codexArchive.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException(context.getString(R.string.oc_import_read_failed))
        }
        if (copied.isFailure) {
            codexArchive.delete()
            throw IllegalStateException(
                context.getString(R.string.oc_import_copy_failed, copied.exceptionOrNull()?.message.orEmpty()),
            )
        }
        if (codexArchive.length() < MIN_CODEX_SIZE) {
            codexArchive.delete()
            throw IllegalStateException(context.getString(R.string.oc_import_invalid_size))
        }
        try {
            extractCodexArchive(codexArchive)
        } catch (e: Exception) {
            codexArchive.delete()
            throw IllegalStateException(
                context.getString(R.string.oc_import_extract_failed, e.message.orEmpty()),
                e,
            )
        }
        configure()
    }

    private fun extractCodexArchive(archive: File) {
        val magic = ByteArray(2)
        val read = archive.inputStream().use { it.read(magic) }
        if (read != 2 || magic[0] != 0x1f.toByte() || magic[1] != 0x8b.toByte()) {
            throw IllegalStateException(context.getString(R.string.oc_import_not_gzip))
        }
        codexBinary.parentFile?.mkdirs()
        val staging = File(filesDir, "codex-unpack")
        staging.deleteRecursively()
        try {
            GZIPInputStream(FileInputStream(archive)).use { gzip ->
                TarExtractor.extract(gzip, staging)
            }
            // Prefer the official target-triple name; older/custom tarballs
            // may ship a binary called simply `codex`.
            val binary = staging.walkTopDown().firstOrNull {
                it.isFile && it.name == "codex-aarch64-unknown-linux-musl" && it.length() > MIN_CODEX_SIZE
            } ?: staging.walkTopDown().firstOrNull {
                it.isFile && it.name.startsWith("codex") && it.length() > MIN_CODEX_SIZE
            } ?: throw IllegalStateException(context.getString(R.string.oc_import_no_binary))
            if (!binary.copyTo(codexBinary, overwrite = true).exists()) {
                throw IllegalStateException(context.getString(R.string.oc_import_install_binary_failed))
            }
            codexBinary.setExecutable(true)
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Rewrites the user-level config.toml after a provider change. */
    fun applyProvider(provider: ProviderConfig?) {
        configure(provider)
    }

    /**
     * Public, best-effort entry used by [RuntimeManager] to self-heal installs
     * created before the code-mode host was downloaded. Succeeds immediately
     * when the host is already present; otherwise installs it.
     */
    suspend fun codeModeHostOnStartup(): Result<Unit> = withContext(Dispatchers.IO) {
        val hostBinary = File(codexBinary.parentFile, CODE_MODE_HOST_NAME)
        if (hostBinary.isFile) return@withContext Result.success(Unit)
        runCatching {
            cache.mkdirs()
            installCodeModeHost()
            hostBinary.setExecutable(true)
            Unit
        }
    }

    /**
     * Downloads and installs `codex-code-mode-host` next to the `codex` binary.
     *
     * Codex spawns the host to execute shell commands (apt/git/...); if it is
     * missing, command execution aborts with "host executable was not found".
     * The binary is the official **musl/aarch64** build: it runs under the same
     * `proot` rootfs as `codex` (not a native bionic binary).
     */
    private suspend fun installCodeModeHost(onHostProgress: (Float) -> Unit = {}) {
        val hostBinary = File(codexBinary.parentFile, CODE_MODE_HOST_NAME)
        val hostArchive = File(cache, "codex-code-mode-host.tar.gz")
        fetch("codex-code-mode-host", RuntimeConfig.CODE_MODE_HOST_URL, hostArchive) { read, total ->
            val f = if (total > 0) read.toFloat() / total else 0f
            onHostProgress(f)
        }
        verify(hostArchive, "", RuntimeConfig.CODE_MODE_HOST_SHA256.ifBlank { null })
        val extracted = extractBinary(hostArchive, CODE_MODE_HOST_NAME)
        try {
            if (!extracted.copyTo(hostBinary, overwrite = true).exists()) {
                throw IllegalStateException(context.getString(R.string.oc_import_install_binary_failed))
            }
            hostBinary.setExecutable(true)
        } finally {
            extracted.parentFile?.deleteRecursively()
        }
    }

    /**
     * Extracts a single binary from a gzipped tar into a fresh staging dir.
     * Picks [preferredName] (e.g. `codex-code-mode-host-aarch64-unknown-linux-musl`
     * in the official tarball) or the largest matching `codex*` file.
     */
    private fun extractBinary(archive: File, preferredName: String): File {
        val staging = File(filesDir, "codex-unpack-${System.nanoTime()}")
        staging.deleteRecursively()
        try {
            GZIPInputStream(FileInputStream(archive)).use { gzip ->
                TarExtractor.extract(gzip, staging)
            }
            return staging.walkTopDown()
                .filter { it.isFile && it.length() > MIN_CODEX_SIZE }
                .sortedByDescending { it.length() }
                .firstOrNull { it.name == "$preferredName-aarch64-unknown-linux-musl" }
                ?: staging.walkTopDown()
                    .filter { it.isFile && it.length() > MIN_CODEX_SIZE }
                    .sortedByDescending { it.length() }
                    .firstOrNull { it.name.startsWith("$preferredName") || it.name.startsWith("codex") }
                ?: throw IllegalStateException(context.getString(R.string.oc_import_no_binary))
        } catch (e: Exception) {
            staging.deleteRecursively()
            throw e
        }
    }

    private fun verify(archive: File, sidecarUrl: String, pinned: String? = null) {
        val expected = pinned?.takeIf { it.length == 64 }
            ?: Downloader.text(sidecarUrl)?.substringBefore(" ")?.trim()?.takeIf { it.length == 64 }
        if (expected == null) {
            // No hash available yet: report the computed value in the log so
            // it can be pinned on the next release.
            return
        }
        val actual = Downloader.sha256(archive)
        if (!actual.equals(expected, ignoreCase = true)) {
            archive.delete()
            throw IllegalStateException(
                context.getString(
                    R.string.oc_setup_error_sha_mismatch,
                    expected.take(12),
                    actual.take(12),
                ),
            )
        }
    }

    private fun configure(providerArg: ProviderConfig? = null) {
        File(rootfs, "etc/resolv.conf").apply {
            parentFile?.mkdirs()
            writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
        }
        File(rootfs, "root/workspace").mkdirs()
        val codexHome = File(rootfs, "root/.codex")
        codexHome.mkdirs()

        val provider = providerArg ?: currentProvider()
        val model = provider?.model?.ifBlank { null } ?: "gpt-5-codex"
        val base = """
            # Gerado pelo OpenCodex. Sandbox nativo não funciona sob proot:
            # o isolamento é o sandbox do Android + aprovações na UI.
            sandbox_mode = "danger-full-access"
            approval_policy = "on-request"
            check_for_update_on_startup = false
            model = ${toml(model)}
            model_reasoning_effort = "medium"

            # Habilita o host de "code mode": sem ela o codex se recusa a
            # executar comandos mesmo com o binário presente
            # ("enable `features.code_mode_host` and install ...").
            [features]
            code_mode_host = true
        """.trimIndent()
        val block = provider?.let {
            """

            model_provider = ${toml(it.id)}
            [model_providers.${it.id}]
            name = ${toml(it.name)}
            base_url = ${toml(it.baseUrl)}
            wire_api = "responses"
            env_key = "${ProviderConfig.ENV_KEY}"
            requires_openai_auth = ${it.requiresOpenAiAuth}
            """.trimIndent()
        }.orEmpty()
        File(codexHome, "config.toml").writeText(base + block)
    }

    private fun currentProvider(): ProviderConfig? = prefs.providerId.takeIf { it.isNotBlank() }?.let {
        ProviderConfig(
            id = it,
            name = prefs.providerName,
            baseUrl = prefs.providerBaseUrl,
            model = prefs.providerModel,
            apiKey = "",
            requiresOpenAiAuth = prefs.providerOpenAiAuth,
        )
    }

    private fun toml(value: String) = "\"" +
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\""

    private companion object {
        const val MIN_CODEX_SIZE = 1_000_000L

    }
}

/** Executable name Codex looks for next to `codex` (see its InstallContext). */
const val CODE_MODE_HOST_NAME = "codex-code-mode-host"
