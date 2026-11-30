package app.opencodex.runtime

import android.content.Context
import app.opencodex.R
import app.opencodex.codex.JsonLineParser
import app.opencodex.data.ProviderConfig
import app.opencodex.github.GitHubAuthFiles
import app.opencodex.github.GitHubRuntimeEnv
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/**
 * Owns the single proot process that hosts `codex app-server`.
 * Nothing here is ever rendered as a terminal: stdout JSON lines and stderr
 * diagnostics are exposed as flows for the UI/CodexClient to consume.
 */
class RuntimeManager(
    private val context: Context,
    private val providerKey: () -> String? = { null },
    private val githubToken: () -> String? = { null },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    private var process: Process? = null
    private var stdin: OutputStream? = null
    private var lastActivity = System.currentTimeMillis()

    val events = MutableSharedFlow<String>(extraBufferCapacity = 2048)
    val logs = MutableSharedFlow<String>(extraBufferCapacity = 512)
    val exited = MutableSharedFlow<Int>(extraBufferCapacity = 16)

    val isRunning: Boolean get() = process?.isAlive == true
    fun noteActivity() = run { lastActivity = System.currentTimeMillis() }

    init {
        scope.launch {
            while (isActive) {
                delay(30_000)
                if (isRunning && System.currentTimeMillis() - lastActivity > RuntimeConfig.IDLE_TIMEOUT_MS) {
                    stop()
                }
            }
        }
    }

    suspend fun start(): Result<Unit> = withContext(Dispatchers.IO) {
        val installer = RootfsInstaller(context)
        val proot = prootExecutable(context)
        when {
            isRunning -> Result.success(Unit)
            // P2-1: mensagens de erro do setup localizadas na origem
            // (estratégia b — a classe tem Context).
            proot == null -> Result.failure(
                IllegalStateException(context.getString(R.string.oc_runtime_error_proot_missing)),
            )
            !installer.codexBinary.exists() ->
                Result.failure(
                    IllegalStateException(context.getString(R.string.oc_runtime_error_codex_missing)),
                )

            else -> runCatching {
                // Self-heal: installs created before this fix lack the code-mode
                // host, so shell commands (apt/git) would fail until a reinstall.
                // Ensure the companion binary is present next to `codex`.
                val host = File(installer.codexBinary.parentFile, CODE_MODE_HOST_NAME)
                if (!host.isFile) {
                    installer.codeModeHostOnStartup().onFailure { error ->
                        logs.tryEmit("code-mode host auto-install failed: ${error.message}")
                    }
                }
                // GitHub self-heal: ensure the helper scripts exist for installs
                // created before GitHub login. They contain no secret.
                if (!githubToken().isNullOrBlank()) {
                    runCatching { GitHubAuthFiles.install(installer.rootfs) }
                        .onFailure { logs.tryEmit("github helper auto-install failed: ${it.message}") }
                }
                val builder = ProcessBuilder(buildCommand(proot, installer.rootfs))
                builder.directory(context.filesDir)
                builder.environment().apply {
                    put("PROOT_LOADER", File(proot.parentFile, "libproot-loader.so").path)
                    put("PROOT_TMP_DIR", File(context.cacheDir, "proot-tmp").apply { mkdirs() }.path)
                    put("PROOT_NO_SECCOMP", "1")
                }
                val p = builder.start()
                process = p
                stdin = p.outputStream.buffered()
                lastActivity = System.currentTimeMillis()

                scope.launch {
                    // Explicit chunk -> line buffering: a JSON document may be
                    // split across writes, several may share one write, and a
                    // trailing fragment must survive a clean pipe close.
                    val parser = JsonLineParser()
                    val chunk = CharArray(8192)
                    val reader = p.inputStream.bufferedReader(Charsets.UTF_8)
                    try {
                        while (isActive) {
                            val n = reader.read(chunk)
                            if (n < 0) break
                            if (n > 0) {
                                noteActivity()
                                for (line in parser.feed(String(chunk, 0, n))) {
                                    if (line.isNotBlank()) events.emit(line)
                                }
                            }
                        }
                        for (line in parser.flush()) {
                            if (line.isNotBlank()) events.emit(line)
                        }
                    } catch (e: Exception) {
                        logs.tryEmit("stdout: ${e.message ?: e::class.simpleName}")
                    } finally {
                        runCatching { reader.close() }
                    }
                }
                scope.launch {
                    p.errorStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line -> logs.tryEmit(line) }
                    }
                }
                scope.launch {
                    val code = p.waitFor()
                    process = null
                    stdin = null
                    exited.tryEmit(code)
                }
                Unit
            }
        }
    }

    suspend fun send(line: String) = withContext(Dispatchers.IO) {
        writeLock.withLock {
            val active = process?.takeIf { it.isAlive }
                ?: throw IllegalStateException(context.getString(R.string.oc_runtime_error_not_active))
            noteActivity()
            val out = stdin ?: throw IllegalStateException(context.getString(R.string.oc_runtime_error_not_active))
            try {
                out.write(line.toByteArray(Charsets.UTF_8))
                out.write('\n'.code)
                out.flush()
            } catch (e: Exception) {
                // A dead pipe must be reported to the caller, not silently
                // ignored as the old `stdin?.let` did.
                runCatching { active.destroyForcibly() }
                throw IllegalStateException(
                    context.getString(R.string.oc_runtime_error_died, e.message.orEmpty()),
                    e,
                )
            }
        }
    }

    /** Stops the child off the main thread (callers usually run on Main). */
    suspend fun stop() = withContext(Dispatchers.IO) {
        val p = process ?: return@withContext
        try {
            stdin?.close()
            p.destroy()
            if (!p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly()
        } catch (e: Exception) {
            runCatching { p.destroyForcibly() }
        }
        process = null
        stdin = null
    }

    private fun buildCommand(proot: File, rootfs: File): List<String> {
        // BUG-001c: ambiente NÃO-interativo e determinístico (paridade com o
        // codex oficial, que normaliza o env dos execs). O PATH completo com
        // /usr/sbin:/sbin cobre ferramentas de administração; o PATH efetivo
        // dos comandos vem do login shell (/etc/profile), mas o env do
        // app-server em si não deve depender disso. DEBIAN_FRONTEND impede
        // debconf/conffile de travar `apt-get` esperando TTY.
        return listOf(
            proot.path,
            "--kill-on-exit",
            "--link2symlink",
            "-0",
            "-r", rootfs.path,
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-w", RuntimeConfig.WORKSPACE,
            "/usr/bin/env", "-i",
        ) + envEntries() + listOf("/usr/local/bin/codex", "app-server", "--listen", "stdio://")
    }

    /** Single source of truth for the child environment (`KEY=VALUE` entries). */
    private fun envEntries(): List<String> = buildList {
        add("HOME=/root")
        add("LANG=C.UTF-8")
        add("LC_ALL=C.UTF-8")
        add("TERM=dumb")
        add("PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin")
        add("CODEX_HOME=/root/.codex")
        add("USER=root")
        add("LOGNAME=root")
        add("SHELL=/bin/bash")
        add("TMPDIR=/tmp")
        add("DEBIAN_FRONTEND=noninteractive")
        // The custom provider key is passed only through the child's
        // environment (never written to config.toml or logs).
        providerKey()?.takeIf { it.isNotBlank() }?.let { add("${ProviderConfig.ENV_KEY}=$it") }
        // GitHub token likewise: env only. The helper scripts/config written by
        // GitHubAuth reference $GITHUB_TOKEN, so nothing secret hits the disk.
        addAll(GitHubRuntimeEnv.env(githubToken()))
    }

    /**
     * Returns the exact child environment (without the proot argv) so tests can
     * assert the token never leaks into a file/log and that GitHub vars are set.
     */
    fun childEnvironment(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        envEntries().forEach { entry ->
            val index = entry.indexOf('=')
            if (index > 0) out[entry.substring(0, index)] = entry.substring(index + 1)
        }
        return out
    }

    companion object {
        fun prootExecutable(context: Context): File? {
            val names = arrayOf("libproot.so", "libproot-loader.so")
            val native = File(context.applicationInfo.nativeLibraryDir)
            if (names.all { File(native, it).exists() }) return File(native, "libproot.so")
            val downloaded = File(context.filesDir, "proot")
            if (names.all { File(downloaded, it).exists() }) return File(downloaded, "libproot.so")
            return null
        }
    }
}
