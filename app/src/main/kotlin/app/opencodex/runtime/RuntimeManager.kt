package app.opencodex.runtime

import android.content.Context
import app.opencodex.data.ProviderConfig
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
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    private var process: Process? = null
    private var stdin: OutputStream? = null
    private var lastActivity = System.currentTimeMillis()

    val events = MutableSharedFlow<String>(extraBufferCapacity = 1024)
    val logs = MutableSharedFlow<String>(extraBufferCapacity = 256)
    val exited = MutableSharedFlow<Int>(extraBufferCapacity = 8)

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
            proot == null -> Result.failure(IllegalStateException("proot ainda não foi instalado"))
            !installer.codexBinary.exists() ->
                Result.failure(IllegalStateException("Codex ainda não foi instalado"))

            else -> runCatching {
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
                    p.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line ->
                            if (line.isNotBlank()) {
                                noteActivity()
                                events.tryEmit(line)
                            }
                        }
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
            noteActivity()
            stdin?.let {
                it.write(line.toByteArray(Charsets.UTF_8))
                it.write('\n'.code)
                it.flush()
            } ?: throw IllegalStateException("Runtime do Codex não está ativo")
        }
    }

    fun stop() {
        val p = process ?: return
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
        val env = mutableListOf(
            "HOME=/root",
            "LANG=C.UTF-8",
            "TERM=dumb",
            "PATH=/usr/local/bin:/usr/bin:/bin",
            "CODEX_HOME=/root/.codex",
        )
        // The custom provider key is passed only through the child's
        // environment (never written to config.toml or logs).
        providerKey()?.takeIf { it.isNotBlank() }?.let { env += "${ProviderConfig.ENV_KEY}=$it" }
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
        ) + env + listOf("/usr/local/bin/codex", "app-server", "--listen", "stdio://")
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
