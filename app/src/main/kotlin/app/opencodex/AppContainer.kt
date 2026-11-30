package app.opencodex

import android.content.Context
import app.opencodex.codex.CodexClient
import app.opencodex.data.Prefs
import app.opencodex.data.SecureStore
import app.opencodex.github.GitHubAuth
import app.opencodex.github.GitHubClient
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
    val runtime = RuntimeManager(
        context = app,
        providerKey = { secure.get(SecureStore.PROVIDER_KEY) },
        githubToken = { secure.get(SecureStore.GITHUB_TOKEN) },
    )
    val codex = CodexClient(runtime)

    /** GitHub login/logout/status (device flow + PAT). */
    val github = GitHubAuth(secure, prefs)

    /** REST client for the currently stored token; null when logged out. */
    fun githubClient(): GitHubClient? =
        secure.get(SecureStore.GITHUB_TOKEN)?.takeIf { it.isNotBlank() }?.let(::GitHubClient)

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