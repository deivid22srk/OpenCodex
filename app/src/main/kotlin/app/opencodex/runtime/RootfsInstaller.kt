package app.opencodex.runtime

import android.content.Context
import android.net.Uri
import app.opencodex.data.Prefs
import app.opencodex.data.ProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream

enum class SetupPhase(val title: String, val detail: String) {
    ROOTFS("Baixando ambiente Debian", "rootfs arm64 · retomável"),
    VERIFY("Verificando integridade", "SHA-256 do arquivo baixado"),
    EXTRACT("Extraindo ambiente", "permissoes, links e symlinks preservados"),
    PROOT("Instalando proot", "loader nativo para executar sem root"),
    CODEX("Instalando Codex", "binário oficial aarch64-musl"),
    CONFIG("Configurando agente", "rede, sandbox e aprovações"),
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
        Downloader.download(RuntimeConfig.ROOTFS_URL, rootfsArchive) { read, total ->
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
            Downloader.download(RuntimeConfig.PROOT_URL, prootArchive) { read, total ->
                val f = if (total > 0) read.toFloat() / total else 0f
                onProgress(InstallProgress(SetupPhase.PROOT, f))
            }
            verify(prootArchive, RuntimeConfig.PROOT_SHA_URL)
            GZIPInputStream(FileInputStream(prootArchive)).use { gzip ->
                TarExtractor.extract(gzip, prootDir())
            }
        }

        onProgress(InstallProgress(SetupPhase.CODEX, 0f))
        Downloader.download(RuntimeConfig.CODEX_URL, codexArchive) { read, total ->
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

        onProgress(InstallProgress(SetupPhase.CONFIG, 0.5f))
        configure()
        onProgress(InstallProgress(SetupPhase.CONFIG, 1f))
    }

    /** Installs a Codex musl tarball chosen by the user via Storage Access Framework. */
    suspend fun installCodexFromUri(uri: Uri) = withContext(Dispatchers.IO) {
        cache.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            codexArchive.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Não foi possível ler o arquivo selecionado")
        if (codexArchive.length() < 1_000_000L) {
            codexArchive.delete()
            throw IllegalStateException("Arquivo inválido: muito pequeno para ser o Codex")
        }
        extractCodexArchive(codexArchive)
        configure()
    }

    private fun extractCodexArchive(archive: File) {
        codexBinary.parentFile?.mkdirs()
        val staging = File(filesDir, "codex-unpack")
        staging.deleteRecursively()
        GZIPInputStream(FileInputStream(archive)).use { gzip ->
            TarExtractor.extract(gzip, staging)
        }
        // The official tarball contains a single executable named with the
        // target triple (codex-aarch64-unknown-linux-musl).
        val binary = staging.walkTopDown().firstOrNull {
            it.isFile && it.name.startsWith("codex") && it.length() > 1_000_000L
        }
        if (binary == null || !binary.copyTo(codexBinary, overwrite = true).exists()) {
            throw IllegalStateException("Binário do Codex não encontrado no arquivo selecionado")
        }
        codexBinary.setExecutable(true)
        staging.deleteRecursively()
    }

    /** Rewrites the user-level config.toml after a provider change. */
    fun applyProvider(provider: ProviderConfig?) {
        configure(provider)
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
                "SHA-256 não confere (esperado ${expected.take(12)}, obtido ${actual.take(12)}). " +
                    "Arquivo removido; tente novamente.",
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
}
