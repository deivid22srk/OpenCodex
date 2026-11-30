package app.opencodex.virtualenv.script

import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

/**
 * Persists automation scripts as `scripts/<name>.json` under the sandbox root.
 * Each file holds one [AutomationScript]; listing reads the directory.
 */
class ScriptStore(private val scriptsDir: String) {
    private val dir get() = File(scriptsDir)

    suspend fun save(script: AutomationScript) = withContext(Dispatchers.IO) {
        ScriptValidation.validate(script)
        dir.mkdirs()
        val file = File(dir, "${sanitize(script.name)}.json")
        file.writeText(VirtualEnvJson.json.encodeToString(AutomationScript.serializer(), script))
    }

    suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.map { it.name.removeSuffix(".json") }
            ?.sorted()
            .orEmpty()
    }

    suspend fun load(name: String): AutomationScript = withContext(Dispatchers.IO) {
        val file = File(dir, "${sanitize(name)}.json")
        if (!file.isFile) {
            throw VirtualEnvException(VirtualEnvErrorCode.NOT_FOUND, "script not found: $name")
        }
        runCatching {
            VirtualEnvJson.json.decodeFromString(AutomationScript.serializer(), file.readText())
        }.getOrElse {
            throw VirtualEnvException(
                VirtualEnvErrorCode.IO_ERROR,
                "script is not valid JSON: $name",
                cause = it,
            )
        }
    }

    suspend fun delete(name: String): Boolean = withContext(Dispatchers.IO) {
        File(dir, "${sanitize(name)}.json").delete()
    }

    private fun sanitize(name: String): String =
        name.map { if (it.isLetterOrDigit() || it in "._-") it else '_' }
            .joinToString("")
            .trim('.', '_')
            .ifEmpty { "unnamed" }
}