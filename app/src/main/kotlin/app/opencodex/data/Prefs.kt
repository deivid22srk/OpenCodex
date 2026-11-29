package app.opencodex.data

import android.content.Context

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("oc_prefs", Context.MODE_PRIVATE)

    var setupDone: Boolean
        get() = p.getBoolean(KEY_SETUP, false)
        set(value) = p.edit().putBoolean(KEY_SETUP, value).apply()

    var loggedIn: Boolean
        get() = p.getBoolean(KEY_LOGIN, false)
        set(value) = p.edit().putBoolean(KEY_LOGIN, value).apply()

    var authMode: String
        get() = p.getString(KEY_AUTH_MODE, "chatgpt") ?: "chatgpt"
        set(value) = p.edit().putString(KEY_AUTH_MODE, value).apply()

    var model: String
        get() = p.getString(KEY_MODEL, "gpt-5-codex") ?: "gpt-5-codex"
        set(value) = p.edit().putString(KEY_MODEL, value).apply()

    var approvalMode: String
        get() = p.getString(KEY_APPROVAL, "ask") ?: "ask"
        set(value) = p.edit().putString(KEY_APPROVAL, value).apply()

    var reasoningEffort: String
        get() = p.getString(KEY_EFFORT, "medium") ?: "medium"
        set(value) = p.edit().putString(KEY_EFFORT, value).apply()

    var codexVersion: String
        get() = p.getString(KEY_CODEX_VERSION, "") ?: ""
        set(value) = p.edit().putString(KEY_CODEX_VERSION, value).apply()

    companion object {
        private const val KEY_SETUP = "setup_done"
        private const val KEY_LOGIN = "logged_in"
        private const val KEY_AUTH_MODE = "auth_mode"
        private const val KEY_MODEL = "model"
        private const val KEY_APPROVAL = "approval"
        private const val KEY_EFFORT = "effort"
        private const val KEY_CODEX_VERSION = "codex_version"
    }
}
