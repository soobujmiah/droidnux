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
import java.net.URLEncoder

private fun encodeQueryComponent(value: String): String = URLEncoder.encode(value, "UTF-8")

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
            id = "nara",
            displayName = "Nara Router",
            shape = RemoteApiShape.OPENAI_COMPAT,
            baseUrl = "https://router.bynara.id/v1",
            authStyle = RemoteAuthStyle.BEARER,
            // No guessed default model: the router owns its catalogue, so the flow is
            // add key -> Verify & fetch models -> pick from the returned list (E24).
            defaultModel = "",
            requiresApiKey = true,
            hint = "OpenAI-compatible router. Add a key, fetch models, then pick one from the list.",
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
        val candidate = normalizeBaseUrl(override)
        return candidate.ifEmpty { preset.baseUrl.trimEnd('/') }
    }

    /** Effective model: user input wins, then the preset default. */
    fun effectiveModel(preset: RemoteProviderPreset, model: String): String =
        model.trim().ifEmpty { preset.defaultModel }

    /**
     * E19: tidy a user-pasted endpoint into a base URL. Pasting a full chat URL
     * (`.../chat/completions`, Anthropic `.../messages`, a Gemini `:generateContent`
     * URL) is common, so known endpoint suffixes are stripped; anything else is kept
     * (a provider whose base legitimately ends in `/models` is vanishingly rare, and
     * the manual field stays editable either way).
     */
    fun normalizeBaseUrl(raw: String): String {
        val candidate = raw.trim().trimEnd('/')
        val queryOrFragment = candidate.indexOfFirst { it == '?' || it == '#' }
        val pathEnd = if (queryOrFragment < 0) candidate.length else queryOrFragment
        val path = candidate.substring(0, pathEnd).trimEnd('/')
        val suffixes = listOf("/chat/completions", "/messages", "/completions")
        for (suffix in suffixes) {
            if (path.endsWith(suffix)) {
                // A pasted endpoint may carry chat-specific query parameters. Once the endpoint
                // is removed, those parameters must not remain attached to the base URL.
                return path.dropLast(suffix.length).trimEnd('/')
            }
        }
        val geminiCut = path.indexOf("/models/")
        if (path.contains(":generateContent") && geminiCut > 0) {
            return path.substring(0, geminiCut).trimEnd('/')
        }
        // Preserve unrelated base URLs verbatim, including an explicit query string.
        return candidate
    }

    /** URL of the provider's model-list endpoint (the "what can I use?" call). */
    fun modelsUrl(preset: RemoteProviderPreset, baseUrl: String, apiKey: String = ""): String {
        val base = normalizeBaseUrl(baseUrl)
        return when (preset.shape) {
            RemoteApiShape.OPENAI_COMPAT -> "$base/models"
            RemoteApiShape.ANTHROPIC -> "$base/models"
            RemoteApiShape.GEMINI -> {
                val key = apiKey.trim()
                if (key.isEmpty()) "$base/models" else "$base/models?key=${encodeQueryComponent(key)}"
            }
        }
    }

    /** Headers for the model-list call (same auth presentation as chat). */
    fun modelsHeaders(preset: RemoteProviderPreset, apiKey: String): Map<String, String> =
        RemoteChatCodec.requestHeaders(preset, apiKey)

    /**
     * Best-effort provider guess from an API key's shape, used only as a *suggestion*
     * in the UI ("this key looks like Groq") — never silently applied, because several
     * providers mint indistinguishable `sk-` keys. Returns a preset id or null.
     */
    fun detectProviderIdFromApiKey(apiKey: String): String? {
        val key = apiKey.trim()
        return when {
            key.startsWith("sk-ant-") -> "anthropic"
            key.startsWith("AIza") -> "gemini"
            key.startsWith("gsk_") -> "groq"
            key.startsWith("sk-or-") -> "openrouter"
            key.startsWith("xai-") -> "xai"
            key.startsWith("sk-") -> "openai"
            else -> null
        }
    }
}

/**
 * One API key in a provider's key ring (E24 failsafe rotation).
 *
 * Providers hand out several keys with independent quotas; when the active key answers
 * HTTP 429 (limit reached) or 401/402/403 (key rejected / out of credit), the chat path
 * parks that key for [RemoteKeyRingPolicy.cooldownDurationMs] and retries with the next
 * usable key instead of failing the turn. Cooldowns persist with the ring, so a hot key
 * stays parked across restarts instead of being retried first on every launch.
 */
data class RemoteKeyEntry(
    val key: String,
    val cooldownUntilEpochMs: Long = 0L,
) {
    fun isAvailable(nowEpochMs: Long): Boolean = cooldownUntilEpochMs <= nowEpochMs

    /** Log/UI-safe label (bullet mask + last 4). The full key never reaches logs. */
    fun maskedLabel(): String = "\u2022\u2022\u2022\u2022" + key.takeLast(4)
}

/** Pure rotation policy for [RemoteKeyEntry] rings; unit-tested without any I/O. */
object RemoteKeyRingPolicy {

    /** Hard cap so a pasted-in history cannot grow the ring without bound. */
    const val MAX_KEYS_PER_PROVIDER = 10

    /** A credential must be persisted and transported exactly as one untrimmed, control-free value. */
    fun isValidKey(key: String): Boolean =
        key.isNotBlank() && key == key.trim() && key.none { it.isISOControl() }

    /**
     * Validates the complete persisted ring, not just the entries that happen to be usable now.
     * Callers must not turn a malformed ring into a smaller, apparently valid request ring.
     */
    fun isValidRing(entries: List<RemoteKeyEntry>): Boolean =
        entries.size <= MAX_KEYS_PER_PROVIDER &&
            entries.all { isValidKey(it.key) && it.cooldownUntilEpochMs >= 0L } &&
            entries.map { it.key }.distinct().size == entries.size

    fun usable(entries: List<RemoteKeyEntry>, nowEpochMs: Long): List<RemoteKeyEntry> =
        entries.filter { it.isAvailable(nowEpochMs) }

    /**
     * Returns the exact legacy credential to migrate, or null when migration is not permitted.
     * In particular, a malformed value must not become valid by being trimmed during upgrade.
     */
    fun legacyMigrationEntry(
        legacyKey: String,
        legacyProviderMatches: Boolean,
    ): RemoteKeyEntry? {
        if (!legacyProviderMatches || legacyKey.isBlank() || !isValidKey(legacyKey)) return null
        return RemoteKeyEntry(legacyKey)
    }

    /**
     * Builds the candidates for one request without reintroducing a removed or cooled credential.
     * [legacyKey] is only a fallback for a matching, never-initialized ring during migration.
     * [ringInitialized] is tri-state: `null` means that an upgrade or corrupt value makes the ring
     * state unknown, and therefore disables both legacy fallback and anonymous fallback.
     * [usesApiKey] is independent of [requiresApiKey]: a custom Bearer endpoint may allow a blank
     * key while still needing to use its configured ring credentials. Providers with no auth style
     * never receive ring or legacy credentials.
     */
    fun candidatesForRequest(
        entries: List<RemoteKeyEntry>,
        nowEpochMs: Long,
        legacyKey: String,
        ringInitialized: Boolean?,
        legacyProviderMatches: Boolean,
        requiresApiKey: Boolean,
        usesApiKey: Boolean = requiresApiKey,
    ): List<String> {
        if (!usesApiKey) {
            // No-auth endpoints must not receive a credential from either storage format.
            return listOf("")
        }
        if (ringInitialized == null) {
            // A missing pre-marker value and a malformed nonempty value are not proof of an empty
            // ring. Fail closed instead of sending an anonymous request or resurrecting a key.
            return emptyList()
        }
        if (!isValidRing(entries) || (ringInitialized == false && entries.isNotEmpty())) {
            // A malformed ring, or an inconsistent "never initialized" snapshot containing entries,
            // is unknown. Never turn it into a smaller valid ring or an anonymous request.
            return emptyList()
        }
        val candidates = usable(entries, nowEpochMs).map { it.key }
        val matchingLegacy = legacyProviderMatches && legacyKey.isNotBlank()
        if (candidates.isEmpty() && entries.isEmpty() && !ringInitialized && matchingLegacy) {
            // The legacy value is a credential too: do not trim a malformed value for transport.
            return if (isValidKey(legacyKey)) listOf(legacyKey) else emptyList()
        }
        if (candidates.isEmpty() && entries.isEmpty() && !requiresApiKey) {
            // An actually empty ring represents an optional-auth/keyless custom endpoint. A matching
            // malformed legacy value is not proof that anonymous access is safe.
            if (matchingLegacy && !isValidKey(legacyKey)) return emptyList()
            return listOf("")
        }
        return candidates
    }

    /** HTTP statuses that mean "this key is done for now" rather than "the request was wrong". */
    fun isRotationWorthy(httpCode: Int): Boolean = cooldownDurationMs(httpCode) > 0L

    fun cooldownDurationMs(httpCode: Int): Long = when (httpCode) {
        429 -> 15L * 60L * 1000L          // rate limit / quota window
        401, 402, 403 -> 60L * 60L * 1000L // rejected key / out of credit: park for an hour
        else -> 0L
    }

    /** Returns the ring with [failedKey] parked, or the ring unchanged for non-rotatable codes. */
    fun withCooldown(
        entries: List<RemoteKeyEntry>,
        failedKey: String,
        nowEpochMs: Long,
        httpCode: Int,
    ): List<RemoteKeyEntry> {
        val durationMs = cooldownDurationMs(httpCode)
        if (durationMs <= 0L || !isValidRing(entries)) return entries
        val cooldownUntil = if (nowEpochMs > Long.MAX_VALUE - durationMs) {
            Long.MAX_VALUE
        } else {
            nowEpochMs + durationMs
        }
        return entries.map { entry ->
            if (entry.key == failedKey) entry.copy(cooldownUntilEpochMs = cooldownUntil) else entry
        }
    }

    /** Appends [key] unless already present; existing entries (and cooldowns) are preserved. */
    fun upsert(entries: List<RemoteKeyEntry>, key: String): List<RemoteKeyEntry> {
        if (!isValidRing(entries)) return entries
        val trimmed = key.trim()
        if (!isValidKey(trimmed) || entries.any { it.key == trimmed }) return entries
        if (entries.size >= MAX_KEYS_PER_PROVIDER) return entries
        return entries + RemoteKeyEntry(trimmed)
    }
}

/** One model exactly as the provider reported it from its model-list endpoint. */
data class RemoteModelInfo(
    val id: String,
    val displayName: String = "",
)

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
                if (key.isEmpty()) path else "$path?key=${encodeQueryComponent(key)}"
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

    /** Strict variant for transports that must not turn malformed responses into empty success. */
    fun extractTextOrThrow(shape: RemoteApiShape, responseBody: String): String {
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

    /** Strict variant: malformed JSON throws; valid role-only/keep-alive events return null. */
    fun extractStreamDeltaOrThrow(shape: RemoteApiShape, dataPayload: String): String? {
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

    /**
     * Parses a model-list response into provider-reported ids (E19). OpenAI-compatible and
     * Anthropic both answer `{data:[{id,...}]}`; Gemini answers `{models:[{name:
     * "models/<id>", displayName}]}`. Unknown shapes degrade to an empty list — manual
     * model-name entry stays available, so discovery is an enhancement, never a gate.
     */
    fun parseModelsList(shape: RemoteApiShape, responseBody: String): List<RemoteModelInfo> = runCatching {
        val root = json.parseToJsonElement(responseBody).jsonObject
        val infos = when (shape) {
            RemoteApiShape.OPENAI_COMPAT, RemoteApiShape.ANTHROPIC -> {
                root["data"]?.jsonArray.orEmpty().mapNotNull { element ->
                    val obj = element.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (id.isEmpty()) {
                        null
                    } else {
                        RemoteModelInfo(
                            id = id,
                            displayName = obj["display_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        )
                    }
                }
            }

            RemoteApiShape.GEMINI -> {
                root["models"]?.jsonArray.orEmpty().mapNotNull { element ->
                    val obj = element.jsonObject
                    val rawName = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val id = rawName.removePrefix("models/")
                    if (id.isEmpty()) {
                        null
                    } else {
                        RemoteModelInfo(
                            id = id,
                            displayName = obj["displayName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        )
                    }
                }
            }
        }
        infos.distinctBy { it.id }.take(MAX_MODELS_LISTED)
    }.getOrDefault(emptyList())

    private const val MAX_MODELS_LISTED = 500

    /** True when this shape should be called with streaming enabled. */
    fun supportsStreaming(shape: RemoteApiShape): Boolean =
        shape == RemoteApiShape.OPENAI_COMPAT || shape == RemoteApiShape.ANTHROPIC
}
