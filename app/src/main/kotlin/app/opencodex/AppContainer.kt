package app.opencodex

import android.content.Context
import app.opencodex.codex.CodexClient
import app.opencodex.data.Prefs
import app.opencodex.data.SecureStore
import app.opencodex.runtime.RootfsInstaller
import app.opencodex.runtime.RuntimeManager
import app.opencodex.runtime.RuntimeService

/** Manual dependency injection — no Hilt/Dagger (see docs/ARCHITECTURE.md). */
class AppContainer(context: Context) {
    /** Contexto da aplicação: usado por ViewModels para resolver recursos (`getString`). */
    val app: Context = context.applicationContext
    val prefs = Prefs(app)
    val secure = SecureStore(app)
    val installer = RootfsInstaller(app)
    val runtime = RuntimeManager(app) { secure.get(SecureStore.PROVIDER_KEY) }
    val codex = CodexClient(runtime)

    /** Keeps the app process alive while the environment is downloaded. */
    fun keepAlive() = RuntimeService.start(app)

    companion object {
        lateinit var instance: AppContainer
            private set

        fun init(context: Context) {
            if (!::instance.isInitialized) instance = AppContainer(context)
        }
    }
}
