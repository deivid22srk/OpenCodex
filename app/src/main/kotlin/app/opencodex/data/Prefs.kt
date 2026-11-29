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

    /** Aparência: "system" | "light" | "dark". */
    var themeMode: String
        get() = p.getString(KEY_THEME_MODE, "system") ?: "system"
        set(value) = p.edit().putString(KEY_THEME_MODE, value).apply()

    /** Material You (Android 12+), desligado por padrão para preservar a marca. */
    var dynamicColor: Boolean
        get() = p.getBoolean(KEY_DYNAMIC_COLOR, false)
        set(value) = p.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply()

    var providerId: String
        get() = p.getString(KEY_PROVIDER_ID, "") ?: ""
        set(value) = p.edit().putString(KEY_PROVIDER_ID, value).apply()

    var providerName: String
        get() = p.getString(KEY_PROVIDER_NAME, "") ?: ""
        set(value) = p.edit().putString(KEY_PROVIDER_NAME, value).apply()

    var providerBaseUrl: String
        get() = p.getString(KEY_PROVIDER_URL, "") ?: ""
        set(value) = p.edit().putString(KEY_PROVIDER_URL, value).apply()

    var providerModel: String
        get() = p.getString(KEY_PROVIDER_MODEL, "") ?: ""
        set(value) = p.edit().putString(KEY_PROVIDER_MODEL, value).apply()

    var providerOpenAiAuth: Boolean
        get() = p.getBoolean(KEY_PROVIDER_OAI_AUTH, false)
        set(value) = p.edit().putBoolean(KEY_PROVIDER_OAI_AUTH, value).apply()

    fun clearProvider() = p.edit()
        .remove(KEY_PROVIDER_ID)
        .remove(KEY_PROVIDER_NAME)
        .remove(KEY_PROVIDER_URL)
        .remove(KEY_PROVIDER_MODEL)
        .remove(KEY_PROVIDER_OAI_AUTH)
        .apply()

    companion object {
        private const val KEY_SETUP = "setup_done"
        private const val KEY_LOGIN = "logged_in"
        private const val KEY_AUTH_MODE = "auth_mode"
        private const val KEY_MODEL = "model"
        private const val KEY_APPROVAL = "approval"
        private const val KEY_EFFORT = "effort"
        private const val KEY_CODEX_VERSION = "codex_version"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_PROVIDER_ID = "provider_id"
        private const val KEY_PROVIDER_NAME = "provider_name"
        private const val KEY_PROVIDER_URL = "provider_url"
        private const val KEY_PROVIDER_MODEL = "provider_model"
        private const val KEY_PROVIDER_OAI_AUTH = "provider_openai_auth"
    }
}
