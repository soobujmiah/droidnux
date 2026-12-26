package io.droidnux.core.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Wire shape of a remote chat provider. */
enum class RemoteApiShape {
    /** POST {base}/chat/completions with OpenAI-style messages (OpenAI, Groq, OpenRouter, ...). */
    OPENAI_COMPAT,

    /** POST {base}/messages with Anthropic-style system + messages. */
    ANTHROPIC,

    /** POST {base}/models/{model}:generateContent with Gemini-style contents. */
    GEMINI,
}

/** How the API key is presented. */
enum class RemoteAuthStyle {
    BEARER,
    X_API_KEY,
    QUERY_KEY,
    NONE,
}

/**
 * One built-in provider preset (E17). Presets are only defaults: the user can always edit the
 * model name, and the `custom` preset takes any OpenAI-compatible base URL, which covers every
 * other provider that speaks that dialect.
 */
data class RemoteProviderPreset(
    val id: String,
    val displayName: String,
    val shape: RemoteApiShape,
    val baseUrl: String,
    val authStyle: RemoteAuthStyle,
    val defaultModel: String,
    val requiresApiKey: Boolean,
    /** Free-form hint shown under the provider picker (key scope, local-only note, ...). */
    val hint: String = "",
)

object RemoteChatProviders {

    val presets: List<RemoteProviderPreset> = listOf(
        RemoteProviderPreset(
            id = "openai",
            displayName = "OpenAI",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.openai.com/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "gpt-4o-mini",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "openrouter",
            displayName = "OpenRouter",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://openrouter.ai/api/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "openai/gpt-4o-mini",
            requiresApiKey = true,
            hint = "One key for many providers; model names use author/model form.",
        ),
        RemoteProviderPreset(
            id = "groq",
            displayName = "Groq",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.groq.com/openai/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "llama-3.3-70b-versatile",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "together",
            displayName = "Together AI",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.together.xyz/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "deepseek",
            displayName = "DeepSeek",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.deepseek.com/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "deepseek-chat",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "mistral",
            displayName = "Mistral AI",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.mistral.ai/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "mistral-small-latest",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "xai",
            displayName = "xAI (Grok)",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.x.ai/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "grok-3-mini",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "anthropic",
            displayName = "Anthropic (Claude)",
            shape = RemoteApiShape.ANTHROPIC,
            baseUrl = "https://api.anthropic.com/v1",
            authStyle = RemoteAuthStyle.X_API_KEY,
            defaultModel = "claude-sonnet-4-20250514",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "gemini",
            displayName = "Google Gemini",
            shape = RemoteApiShape.GEMINI,
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            authStyle = RemoteAuthStyle.QUERY_KEY,
            defaultModel = "gemini-2.0-flash",
            requiresApiKey = true,
        ),
        RemoteProviderPreset(
            id = "ollama",
            displayName = "Ollama (local)",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "http://localhost:11434/v1",
            authStyle = RemoteAuthStyle.NONE,
            defaultModel = "llama3.1",
            requiresApiKey = false,
            hint = "Runs on this device (e.g. a Termux-hosted Ollama). No key needed.",
        ),
        RemoteProviderPreset(
            id = "lmstudio",
            displayName = "LM Studio (local)",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "http://localhost:1234/v1",
            authStyle = RemoteAuthStyle.NONE,
            defaultModel = "local-model",
            requiresApiKey = false,
            hint = "Runs on this device (e.g. a Termux-hosted LM Studio). No key needed.",
        ),
        RemoteProviderPreset(
            id = "custom",
            displayName = "Custom (OpenAI-compatible)",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://api.openai.com/v1",
            authStyle = RemoteAuthStyle.BEARER,
            defaultModel = "",
            requiresApiKey = false,
            hint = "Any provider with an OpenAI-compatible /chat/completions endpoint.",
        ),
    )

    fun byId(id: String): RemoteProviderPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()

    /** Effective base URL: the user's override wins for the custom preset (and is honoured for all). */
    fun effectiveBaseUrl(preset: RemoteProviderPreset, override: String): String {
        val candidate = override.trim().trimEnd('/')
        return candidate.ifEmpty { preset.baseUrl.trimEnd('/') }
    }

    /** Effective model: user input wins, then the preset default. */
    fun effectiveModel(preset: RemoteProviderPreset, model: String): String =
        model.trim().ifEmpty { preset.defaultModel }
}

data class RemoteChatTurn(
    val role: String,
    val content: String,
)

/**
 * Pure request/response codec for the three wire shapes. All JSON is built/parsed here so the
 * Android HTTP layer stays a thin transport. Unknown or malformed provider payloads degrade to
 * an empty string / a short provider error message instead of throwing.
 */
object RemoteChatCodec {

    private val json = Json { ignoreUnknownKeys = true }

    /** Full request URL for [preset] (query-key auth included for Gemini). */
    fun requestUrl(preset: RemoteProviderPreset, baseUrl: String, model: String, apiKey: String): String {
        val base = baseUrl.trimEnd('/')
        return when (preset.shape) {
            RemoteApiShape.OPENAI_COMPAT -> "$base/chat/completions"
            RemoteApiShape.ANTHROPIC -> "$base/messages"
            RemoteApiShape.GEMINI -> {
                val key = apiKey.trim()
                val path = "$base/models/$model:generateContent"
                if (key.isEmpty()) path else "$path?key=$key"
            }
        }
    }

    /** Headers (never includes the key value in any loggable form; callers must not log these). */
    fun requestHeaders(preset: RemoteProviderPreset, apiKey: String): Map<String, String> {
        val headers = mutableMapOf("Content-Type" to "application/json")
        val key = apiKey.trim()
        when (preset.authStyle) {
            RemoteAuthStyle.BEARER -> if (key.isNotEmpty()) headers["Authorization"] = "Bearer $key"
            RemoteAuthStyle.X_API_KEY -> if (key.isNotEmpty()) {
                headers["x-api-key"] = key
                headers["anthropic-version"] = "2023-06-01"
            }
            RemoteAuthStyle.QUERY_KEY, RemoteAuthStyle.NONE -> Unit
        }
        return headers
    }

    /**
     * Serialized request body. [systemPrompt] becomes the leading system message (OpenAI shape),
     * the top-level `system` field (Anthropic), or the Gemini `systemInstruction`.
     */
    fun buildRequestBody(
        preset: RemoteProviderPreset,
        model: String,
        systemPrompt: String,
        turns: List<RemoteChatTurn>,
        maxTokens: Int,
        temperature: Float,
        stream: Boolean,
    ): String {
        val body = when (preset.shape) {
            RemoteApiShape.OPENAI_COMPAT -> buildJsonObject {
                put("model", model)
                put("stream", stream)
                put("max_tokens", maxTokens.coerceIn(1, 128_000))
                put("temperature", temperature.coerceIn(0.0f, 2.0f).toDouble())
                val messages = mutableListOf<JsonObject>()
                if (systemPrompt.isNotBlank()) {
                    messages += buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    }
                }
                turns.forEach { turn ->
                    messages += buildJsonObject {
                        put("role", turn.role)
                        put("content", turn.content)
                    }
                }
                put("messages", JsonArray(messages))
            }

            RemoteApiShape.ANTHROPIC -> buildJsonObject {
                put("model", model)
                put("stream", stream)
                put("max_tokens", maxTokens.coerceIn(1, 128_000))
                put("temperature", temperature.coerceIn(0.0f, 1.0f).toDouble())
                if (systemPrompt.isNotBlank()) put("system", systemPrompt)
                val messages = mutableListOf<JsonObject>()
                turns.filter { it.role == "user" || it.role == "assistant" }.forEach { turn ->
                    messages += buildJsonObject {
                        put("role", turn.role)
                        put("content", turn.content)
                    }
                }
                put("messages", JsonArray(messages))
            }

            RemoteApiShape.GEMINI -> buildJsonObject {
                val contents = mutableListOf<JsonObject>()
                turns.filter { it.role == "user" || it.role == "assistant" }.forEach { turn ->
                    contents += buildJsonObject {
                        put("role", if (turn.role == "assistant") "model" else "user")
                        put("parts", JsonArray(listOf(buildJsonObject { put("text", turn.content) })))
                    }
                }
                put("contents", JsonArray(contents))
                if (systemPrompt.isNotBlank()) {
                    put(
                        "systemInstruction",
                        buildJsonObject {
                            put("parts", JsonArray(listOf(buildJsonObject { put("text", systemPrompt) })))
                        },
                    )
                }
                put(
                    "generationConfig",
                    buildJsonObject {
                        put("maxOutputTokens", maxTokens.coerceIn(1, 65_536))
                        put("temperature", temperature.coerceIn(0.0f, 2.0f).toDouble())
                    },
                )
            }
        }
        return body.toString()
    }

    /** Extracts the assistant text from a complete (non-streamed) response body. */
    fun extractText(shape: RemoteApiShape, responseBody: String): String = runCatching {
        extractTextOrThrow(shape, responseBody)
    }.getOrDefault("")

    private fun extractTextOrThrow(shape: RemoteApiShape, responseBody: String): String {
        val root = json.parseToJsonElement(responseBody).jsonObject
        return when (shape) {
            RemoteApiShape.OPENAI_COMPAT -> root["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                .orEmpty()

            RemoteApiShape.ANTHROPIC -> root["content"]?.jsonArray
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                ?.joinToString("")
                .orEmpty()

            RemoteApiShape.GEMINI -> root["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                ?.joinToString("")
                .orEmpty()
        }
    }

    /**
     * Extracts one text delta from an SSE `data:` payload. Returns null for keep-alives,
     * role-only chunks and `[DONE]`.
     */
    fun extractStreamDelta(shape: RemoteApiShape, dataPayload: String): String? = runCatching {
        extractStreamDeltaOrThrow(shape, dataPayload)
    }.getOrNull()

    private fun extractStreamDeltaOrThrow(shape: RemoteApiShape, dataPayload: String): String? {
        val payload = dataPayload.trim()
        if (payload.isEmpty() || payload == "[DONE]") return null
        val root = json.parseToJsonElement(payload).jsonObject
        return when (shape) {
            RemoteApiShape.OPENAI_COMPAT -> root["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("delta")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull

            RemoteApiShape.ANTHROPIC -> {
                // content_block_delta events carry delta.text; message_start/stop carry none.
                root["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
                    ?: root["message"]?.jsonObject?.get("content")?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            }

            RemoteApiShape.GEMINI -> null // Gemini is called non-streamed.
        }
    }

    /** Short, key-free error text from a provider error body (never echoes credentials). */
    fun extractErrorMessage(responseBody: String): String? = runCatching {
        val root = json.parseToJsonElement(responseBody).jsonObject
        val fromError = root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            ?: root["error"]?.jsonPrimitive?.contentOrNull
        val fromTop = root["message"]?.jsonPrimitive?.contentOrNull
        val detail = (fromError ?: fromTop)?.trim().orEmpty()
        if (detail.isEmpty()) null else detail.take(240)
    }.getOrNull()

    /** True when this shape should be called with streaming enabled. */
    fun supportsStreaming(shape: RemoteApiShape): Boolean =
        shape == RemoteApiShape.OPENAI_COMPAT || shape == RemoteApiShape.ANTHROPIC
}
