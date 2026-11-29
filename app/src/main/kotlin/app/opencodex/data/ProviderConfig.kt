package app.opencodex.data

/** User-defined OpenAI-compatible model provider (Codex `model_providers.<id>`). */
data class ProviderConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val requiresOpenAiAuth: Boolean = false,
) {
    companion object {
        const val ENV_KEY = "OPENCODEX_PROVIDER_KEY"
    }
}
