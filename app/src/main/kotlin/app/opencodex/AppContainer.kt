package app.opencodex

import android.content.Context
import app.opencodex.codex.CodexClient
import app.opencodex.data.Prefs
import app.opencodex.data.SecureStore
import app.opencodex.runtime.RootfsInstaller
import app.opencodex.runtime.RuntimeManager

/** Manual dependency injection — no Hilt/Dagger (see docs/ARCHITECTURE.md). */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val prefs = Prefs(app)
    val secure = SecureStore(app)
    val installer = RootfsInstaller(app)
    val runtime = RuntimeManager(app)
    val codex = CodexClient(runtime)

    companion object {
        lateinit var instance: AppContainer
            private set

        fun init(context: Context) {
            if (!::instance.isInitialized) instance = AppContainer(context)
        }
    }
}
