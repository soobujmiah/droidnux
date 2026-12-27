package io.droidnux.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.settings.DefaultSettingsValidator
import io.droidnux.core.settings.SettingsRepository
import io.droidnux.core.terminal.TerminalExtraKeys
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.droidNuxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "droidnux_settings",
)

class DataStoreSettingsRepository(
    context: Context,
    /**
     * E19 auto-acceleration: in a ggml-vulkan build the GPU offload toggle defaults ON for a
     * fresh install (GPU-first selection with CPU fallback — the owner-requested order), while
     * CPU builds keep the historical OFF default. An explicitly stored user choice always wins;
     * this only supplies the missing-key default. Injected so JVM/Robolectric tests keep the
     * deterministic false default.
     */
    private val defaultGpuOffloadEnabled: Boolean = false,
) : SettingsRepository {

    private val dataStore = context.applicationContext.droidNuxDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val LANGUAGE = stringPreferencesKey("app_language")
        val WORKSPACE_QUOTA_MB = longPreferencesKey("workspace_quota_mb")
        val MODEL_QUOTA_MB = longPreferencesKey("model_storage_quota_mb")
        val MAX_LOG_ENTRIES = intPreferencesKey("max_log_entries")
        val TASK_NOTIFICATIONS = booleanPreferencesKey("task_notifications_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val TERMINAL_KEY_ROW_COUNT = intPreferencesKey("terminal_key_row_count")
        val TERMINAL_KEY_SIZE = intPreferencesKey("terminal_key_size")
        val TERMINAL_EXTRA_KEYS = stringPreferencesKey("terminal_extra_keys")
        val AI_CONTEXT_SIZE = intPreferencesKey("ai_context_size")
        val AI_MAX_OUTPUT_TOKENS = intPreferencesKey("ai_max_output_tokens")
        val AI_TEMPERATURE = stringPreferencesKey("ai_temperature")
        val AI_THREADS = intPreferencesKey("ai_threads")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_GPU_OFFLOAD_ENABLED = booleanPreferencesKey("ai_gpu_offload_enabled")
        val AI_TOP_K = intPreferencesKey("ai_top_k")
        val AI_TOP_P = stringPreferencesKey("ai_top_p")
        val AI_REPEAT_PENALTY = stringPreferencesKey("ai_repeat_penalty")
        val AI_PROMPT_POLICY = stringPreferencesKey("ai_prompt_policy")
        val TERMINAL_CUSTOM_KEYS = stringPreferencesKey("terminal_custom_keys")
        val NETWORK_OPT_IN = booleanPreferencesKey("network_opt_in")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val REMOTE_CHAT_ENABLED = booleanPreferencesKey("remote_chat_enabled")
        val CHAT_SESSIONS_JSON = stringPreferencesKey("chat_sessions_json_v1")
        val BENCHMARK_HISTORY = stringPreferencesKey("benchmark_history_v1")
        val REMOTE_PROVIDER_ID = stringPreferencesKey("remote_provider_id")
        val REMOTE_MODEL_NAME = stringPreferencesKey("remote_model_name")
        val REMOTE_BASE_URL = stringPreferencesKey("remote_base_url")
        val REMOTE_API_KEY = stringPreferencesKey("remote_api_key")
    }

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val theme = prefs[Keys.THEME_MODE]?.let { raw ->
                ThemeMode.entries.firstOrNull { it.name == raw }
            } ?: ThemeMode.SYSTEM
            val lang = prefs[Keys.LANGUAGE]?.let { raw ->
                AppLanguage.entries.firstOrNull { it.name == raw }
            } ?: AppLanguage.SYSTEM
            val rawQuota = prefs[Keys.WORKSPACE_QUOTA_MB] ?: AppSettings.DEFAULT_WORKSPACE_QUOTA_MB
            val quota = if (rawQuota == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB
            } else {
                rawQuota.coerceIn(AppSettings.MIN_WORKSPACE_QUOTA_MB, AppSettings.MAX_WORKSPACE_QUOTA_MB)
            }
            val rawModelQuota = prefs[Keys.MODEL_QUOTA_MB] ?: AppSettings.DEFAULT_MODEL_QUOTA_MB
            val modelQuota = if (rawModelQuota == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB
            } else {
                rawModelQuota.coerceIn(AppSettings.MIN_MODEL_QUOTA_MB, AppSettings.MAX_MODEL_QUOTA_MB)
            }
            val maxLogs = (prefs[Keys.MAX_LOG_ENTRIES] ?: AppSettings.DEFAULT_MAX_LOG_ENTRIES)
                .coerceIn(AppSettings.MIN_LOG_ENTRIES, AppSettings.MAX_LOG_ENTRIES)
            val rawFps = prefs[Keys.TARGET_FPS] ?: AppSettings.DEFAULT_TARGET_FPS
            val targetFps = if (rawFps == 0 || rawFps in AppSettings.MIN_MANUAL_FPS..AppSettings.MAX_MANUAL_FPS) {
                rawFps
            } else {
                AppSettings.DEFAULT_TARGET_FPS
            }
            val keyRowCount = (prefs[Keys.TERMINAL_KEY_ROW_COUNT] ?: AppSettings.DEFAULT_KEY_ROW_COUNT).coerceIn(1, 3)
            val keySize = (prefs[Keys.TERMINAL_KEY_SIZE] ?: AppSettings.DEFAULT_KEY_SIZE).coerceIn(0, 2)
            val extraKeys = TerminalExtraKeys.decodeIds(prefs[Keys.TERMINAL_EXTRA_KEYS])
            val aiCtx = (prefs[Keys.AI_CONTEXT_SIZE] ?: AppSettings.DEFAULT_AI_CONTEXT_SIZE)
                .coerceIn(AppSettings.MIN_AI_CONTEXT_SIZE, AppSettings.MAX_AI_CONTEXT_SIZE)
            val aiMaxOut = (prefs[Keys.AI_MAX_OUTPUT_TOKENS] ?: AppSettings.DEFAULT_AI_MAX_OUTPUT_TOKENS)
                .coerceIn(AppSettings.MIN_AI_MAX_OUTPUT_TOKENS, AppSettings.MAX_AI_MAX_OUTPUT_TOKENS)
            val aiTemp = prefs[Keys.AI_TEMPERATURE]?.toFloatOrNull()
                ?.coerceIn(0.0f, 1.5f) ?: AppSettings.DEFAULT_AI_TEMPERATURE
            val aiTopK = prefs[Keys.AI_TOP_K]
                ?.coerceIn(AppSettings.MIN_AI_TOP_K, AppSettings.MAX_AI_TOP_K)
                ?: AppSettings.DEFAULT_AI_TOP_K
            val aiTopP = prefs[Keys.AI_TOP_P]?.toFloatOrNull()
                ?.coerceIn(0.0f, 1.0f) ?: AppSettings.DEFAULT_AI_TOP_P
            val aiRepeatPenalty = prefs[Keys.AI_REPEAT_PENALTY]?.toFloatOrNull()
                ?.coerceIn(AppSettings.MIN_AI_REPEAT_PENALTY, AppSettings.MAX_AI_REPEAT_PENALTY)
                ?: AppSettings.DEFAULT_AI_REPEAT_PENALTY
            val aiPromptPolicy = prefs[Keys.AI_PROMPT_POLICY]
                ?.let { raw -> io.droidnux.core.ai.AssistantPrompt.Policy.entries.firstOrNull { it.name == raw } }
                ?: io.droidnux.core.ai.AssistantPrompt.Policy.OPEN
            val rawThreads = prefs[Keys.AI_THREADS] ?: AppSettings.DEFAULT_AI_THREADS
            val aiThreads = if (rawThreads == 0) 0 else rawThreads.coerceIn(1, 8)
            val aiSysPrompt = prefs[Keys.AI_SYSTEM_PROMPT]
                ?.take(AppSettings.MAX_AI_SYSTEM_PROMPT_CHARS) ?: ""
            AppSettings(
                themeMode = theme,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
                language = lang,
                workspaceQuotaMb = quota,
                modelStorageQuotaMb = modelQuota,
                maxLogEntries = maxLogs,
                taskNotificationsEnabled = prefs[Keys.TASK_NOTIFICATIONS] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                targetFps = targetFps,
                terminalKeyRowCount = keyRowCount,
                terminalKeySize = keySize,
                terminalExtraKeys = extraKeys,
                aiContextSize = aiCtx,
                aiMaxOutputTokens = aiMaxOut,
                aiTemperature = aiTemp,
                aiTopK = aiTopK,
                aiTopP = aiTopP,
                aiRepeatPenalty = aiRepeatPenalty,
                aiPromptPolicy = aiPromptPolicy,
                aiThreads = aiThreads,
                aiSystemPrompt = aiSysPrompt,
                aiGpuOffloadEnabled = prefs[Keys.AI_GPU_OFFLOAD_ENABLED] ?: defaultGpuOffloadEnabled,
                terminalCustomKeys = TerminalExtraKeys.decodeCustomKeys(prefs[Keys.TERMINAL_CUSTOM_KEYS]),
                networkOptIn = prefs[Keys.NETWORK_OPT_IN] ?: false,
                offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
                remoteChatEnabled = prefs[Keys.REMOTE_CHAT_ENABLED] ?: false,
                remoteProviderId = prefs[Keys.REMOTE_PROVIDER_ID]?.takeIf { it.isNotBlank() } ?: "openai",
                remoteModelName = prefs[Keys.REMOTE_MODEL_NAME]?.take(120) ?: "",
                remoteBaseUrl = prefs[Keys.REMOTE_BASE_URL]?.take(300) ?: "",
                remoteApiKey = prefs[Keys.REMOTE_API_KEY]?.take(512) ?: "",
            )
        }

    override suspend fun updateThemeMode(mode: ThemeMode): AppResult<Unit> = editSafely {
        it[Keys.THEME_MODE] = mode.name
    }

    override suspend fun updateDynamicColorEnabled(enabled: Boolean): AppResult<Unit> = editSafely {
        it[Keys.DYNAMIC_COLOR] = enabled
    }

    override suspend fun updateLanguage(language: AppLanguage): AppResult<Unit> = editSafely {
        it[Keys.LANGUAGE] = language.name
    }

    override suspend fun updateWorkspaceQuotaMb(quotaMb: Long): AppResult<Unit> {
        return when (val check = DefaultSettingsValidator.validateQuotaMb(quotaMb)) {
            is AppResult.Failure -> check
            is AppResult.Success -> editSafely { it[Keys.WORKSPACE_QUOTA_MB] = check.value }
        }
    }

    override suspend fun updateModelStorageQuotaMb(quotaMb: Long): AppResult<Unit> {
        return when (val check = DefaultSettingsValidator.validateModelQuotaMb(quotaMb)) {
            is AppResult.Failure -> check
            is AppResult.Success -> editSafely { it[Keys.MODEL_QUOTA_MB] = check.value }
        }
    }

    override suspend fun updateMaxLogEntries(maxEntries: Int): AppResult<Unit> {
        return when (val check = DefaultSettingsValidator.validateMaxLogEntries(maxEntries)) {
            is AppResult.Failure -> check
            is AppResult.Success -> editSafely { it[Keys.MAX_LOG_ENTRIES] = check.value }
        }
    }

    override suspend fun updateTaskNotificationsEnabled(enabled: Boolean): AppResult<Unit> = editSafely {
        it[Keys.TASK_NOTIFICATIONS] = enabled
    }

    override suspend fun markOnboardingCompleted(): AppResult<Unit> = editSafely {
        it[Keys.ONBOARDING_COMPLETED] = true
    }

    override suspend fun resetOnboarding(): AppResult<Unit> = editSafely {
        it[Keys.ONBOARDING_COMPLETED] = false
    }

    override suspend fun updateTargetFps(fps: Int): AppResult<Unit> {
        return when (val check = DefaultSettingsValidator.validateTargetFps(fps)) {
            is AppResult.Failure -> check
            is AppResult.Success -> editSafely { it[Keys.TARGET_FPS] = check.value }
        }
    }

    override suspend fun updateTerminalKeyLayout(
        rowCount: Int,
        sizeLevel: Int,
        extraKeys: List<String>,
        customKeys: List<io.droidnux.core.terminal.TerminalCustomKey>,
    ): AppResult<Unit> = editSafely {
        it[Keys.TERMINAL_KEY_ROW_COUNT] = rowCount.coerceIn(1, 3)
        it[Keys.TERMINAL_KEY_SIZE] = sizeLevel.coerceIn(0, 2)
        it[Keys.TERMINAL_EXTRA_KEYS] = TerminalExtraKeys.encodeIds(
            if (extraKeys.isEmpty()) TerminalExtraKeys.DEFAULT_KEY_IDS else extraKeys,
        )
        it[Keys.TERMINAL_CUSTOM_KEYS] = TerminalExtraKeys.encodeCustomKeys(customKeys)
    }

    override suspend fun updateNetworkOptIn(enabled: Boolean): AppResult<Unit> = editSafely {
        it[Keys.NETWORK_OPT_IN] = enabled
        // E27: do NOT park remoteChatEnabled here. The old behaviour permanently cleared
        // the user's remote-chat preference when the master switch was toggled off, so
        // turning Online features back on left remote chat silently disabled (owner E25
        // report: "I keep turning it on but it does not work"). Every network launch path
        // already re-checks networkOptIn (and Offline Mode) at call time, so the saved
        // preference alone can never trigger a call while opted out.
    }

    override suspend fun updateRemoteChatConfig(
        providerId: String,
        modelName: String,
        baseUrl: String,
        apiKey: String,
        enabled: Boolean,
    ): AppResult<Unit> = editSafely {
        it[Keys.REMOTE_PROVIDER_ID] = providerId.trim().take(40).ifEmpty { "openai" }
        it[Keys.REMOTE_MODEL_NAME] = modelName.trim().take(120)
        it[Keys.REMOTE_BASE_URL] = baseUrl.trim().take(300)
        it[Keys.REMOTE_API_KEY] = apiKey.trim().take(512)
        it[Keys.REMOTE_CHAT_ENABLED] = enabled
    }

    // E24 key ring storage: one preferences string per provider ("remote_keys_<id>"), one
    // line per key as "<url-encoded key>|<cooldownUntilEpochMs>". URL-encoding keeps the
    // separator safe for arbitrary key characters; malformed lines are skipped, never fatal.
    private fun remoteKeysKey(providerId: String) =
        stringPreferencesKey(
            "remote_keys_" + providerId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40),
        )

    override suspend fun remoteKeyRingEntries(
        providerId: String,
    ): List<io.droidnux.core.ai.RemoteKeyEntry> {
        val raw = dataStore.data.first()[remoteKeysKey(providerId)].orEmpty()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|", limit = 2)
            if (parts.size != 2) {
                null
            } else {
                val key = runCatching { URLDecoder.decode(parts[0], "UTF-8") }.getOrNull()
                val cooldown = parts[1].toLongOrNull()
                if (key.isNullOrBlank() || cooldown == null) {
                    null
                } else {
                    io.droidnux.core.ai.RemoteKeyEntry(key = key, cooldownUntilEpochMs = cooldown)
                }
            }
        }
    }

    override suspend fun saveRemoteKeyRingEntries(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
    ) {
        editSafely {
            if (entries.isEmpty()) {
                it.remove(remoteKeysKey(providerId))
            } else {
                it[remoteKeysKey(providerId)] = entries.joinToString("\n") { entry ->
                    URLEncoder.encode(entry.key, "UTF-8") + "|" + entry.cooldownUntilEpochMs
                }
            }
        }
    }

    override suspend fun loadChatSessionsJson(): String? =
        dataStore.data.first()[Keys.CHAT_SESSIONS_JSON]

    override suspend fun saveChatSessionsJson(json: String) {
        editSafely { it[Keys.CHAT_SESSIONS_JSON] = json }
    }

    override suspend fun loadBenchmarkHistoryText(): String? =
        dataStore.data.first()[Keys.BENCHMARK_HISTORY]

    override suspend fun saveBenchmarkHistoryText(text: String) {
        editSafely { it[Keys.BENCHMARK_HISTORY] = text }
    }

    override suspend fun updateOfflineMode(enabled: Boolean): AppResult<Unit> = editSafely {
        it[Keys.OFFLINE_MODE] = enabled
    }

    override suspend fun updateAiGpuOffloadEnabled(enabled: Boolean): AppResult<Unit> = editSafely {
        it[Keys.AI_GPU_OFFLOAD_ENABLED] = enabled
    }

    override suspend fun updateAiChatConfig(
        contextSize: Int,
        maxOutputTokens: Int,
        temperature: Float,
        threads: Int,
        systemPrompt: String,
    ): AppResult<Unit> {
        val ctxCheck = DefaultSettingsValidator.validateAiContextSize(contextSize)
        if (ctxCheck is AppResult.Failure) return ctxCheck
        val outCheck = DefaultSettingsValidator.validateAiMaxOutputTokens(maxOutputTokens)
        if (outCheck is AppResult.Failure) return outCheck
        val safeTemp = temperature.coerceIn(0.0f, 1.5f)
        val safeThreads = if (threads == 0) 0 else threads.coerceIn(1, 8)
        val safeSys = systemPrompt.trim().take(AppSettings.MAX_AI_SYSTEM_PROMPT_CHARS)
        return editSafely {
            it[Keys.AI_CONTEXT_SIZE] = contextSize
            it[Keys.AI_MAX_OUTPUT_TOKENS] = maxOutputTokens
            it[Keys.AI_TEMPERATURE] = safeTemp.toString()
            it[Keys.AI_THREADS] = safeThreads
            it[Keys.AI_SYSTEM_PROMPT] = safeSys
        }
    }

    override suspend fun updateAiSampling(
        topK: Int,
        topP: Float,
        repeatPenalty: Float,
    ): AppResult<Unit> {
        val safeTopK = topK.coerceIn(AppSettings.MIN_AI_TOP_K, AppSettings.MAX_AI_TOP_K)
        val safeTopP = topP.coerceIn(0.0f, 1.0f)
        val safeRepeat = repeatPenalty.coerceIn(
            AppSettings.MIN_AI_REPEAT_PENALTY,
            AppSettings.MAX_AI_REPEAT_PENALTY,
        )
        return editSafely {
            it[Keys.AI_TOP_K] = safeTopK
            it[Keys.AI_TOP_P] = safeTopP.toString()
            it[Keys.AI_REPEAT_PENALTY] = safeRepeat.toString()
        }
    }

    override suspend fun updateAiPromptPolicy(
        policy: io.droidnux.core.ai.AssistantPrompt.Policy,
    ): AppResult<Unit> = editSafely {
        it[Keys.AI_PROMPT_POLICY] = policy.name
    }

    private suspend fun editSafely(
        block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
    ): AppResult<Unit> = try {
        dataStore.edit { block(it) }
        AppResult.Success(Unit)
    } catch (e: IOException) {
        AppResult.Failure(
            DroidNuxError(
                code = ErrorCode.SETTINGS_INVALID,
                message = "Failed to persist application setting",
                subsystem = "settings",
                detail = e.javaClass.simpleName,
            ),
        )
    }
}
