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
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.settings.DefaultSettingsValidator
import io.droidnux.core.settings.RemoteKeyRingSnapshot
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
    /** Injectable so storage policy can be tested without claiming a real Android Keystore run. */
    private val credentialCipher: RemoteCredentialCipher = AndroidKeystoreRemoteCredentialCipher(),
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

    /**
     * Whether a blank explicit Save may clear the legacy setting without destroying recovery data.
     * Plaintext and unreadable/invalid encrypted values require re-entry; a valid encrypted value
     * can be cleared normally after its ring has been explicitly initialized/removed.
     */
    private fun canClearPersistedRemoteApiKey(raw: String?, ringRaw: String?): Boolean {
        if (raw.isNullOrEmpty()) return true
        val ring = readRemoteKeyRing(ringRaw)
        // A blank clear is safe only after a valid encrypted ring marker exists. Otherwise the
        // legacy value may be the only recovery credential, even when it is encrypted.
        if (ringRaw == null || !ring.valid || ring.legacyPlaintext) return false
        if (!credentialCipher.isEncrypted(raw)) return false
        return try {
            val decrypted = credentialCipher.decrypt(raw)
            decrypted.isEmpty() ||
                (decrypted.length <= 512 && io.droidnux.core.ai.RemoteKeyRingPolicy.isValidKey(decrypted))
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reads a credential for the explicit settings-Save migration path. Legacy plaintext is
     * returned only when it is a valid, bounded key; the request path still fails closed while the
     * ring is unknown. Encrypted values must decrypt to the same bounded key shape. Malformed or
     * unreadable values become empty rather than being trimmed into a usable credential.
     */
    private fun readRemoteApiKeyForSettings(raw: String?): String {
        if (raw == null) return ""
        if (!credentialCipher.isEncrypted(raw)) {
            return raw.takeIf {
                it.length <= 512 && (it.isEmpty() || io.droidnux.core.ai.RemoteKeyRingPolicy.isValidKey(it))
            }.orEmpty()
        }
        return try {
            credentialCipher.decrypt(raw).takeIf {
                it.length <= 512 && (it.isEmpty() || io.droidnux.core.ai.RemoteKeyRingPolicy.isValidKey(it))
            }.orEmpty()
        } catch (_: Exception) {
            // Decryption failure is fail-closed. The ring snapshot exposes corruption separately.
            ""
        }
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
                remoteApiKey = readRemoteApiKeyForSettings(prefs[Keys.REMOTE_API_KEY]),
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
        val normalizedKey = apiKey.trim()
        if (
            normalizedKey.length > 512 ||
            (normalizedKey.isNotEmpty() && !io.droidnux.core.ai.RemoteKeyRingPolicy.isValidKey(normalizedKey))
        ) {
            throw IllegalArgumentException("Invalid remote API key")
        }
        // Encrypt before mutating any preference. If Keystore/cipher fails, the transaction has
        // no remote-config changes to commit and the caller receives an honest Failure.
        val encryptedKey = credentialCipher.encrypt(normalizedKey)
        if (
            normalizedKey.isEmpty() &&
            !canClearPersistedRemoteApiKey(
                it[Keys.REMOTE_API_KEY],
                it[remoteKeysKey(providerId)],
            )
        ) {
            // A blank Save must not destroy the only recovery credential when upgrading an old
            // plaintext value or when an encrypted value cannot be authenticated/decrypted.
            throw IllegalStateException("Re-enter a replacement key; blank Save will not erase it")
        }
        it[Keys.REMOTE_PROVIDER_ID] = providerId.trim().take(40).ifEmpty { "openai" }
        it[Keys.REMOTE_MODEL_NAME] = modelName.trim().take(120)
        it[Keys.REMOTE_BASE_URL] = baseUrl.trim().take(300)
        it[Keys.REMOTE_API_KEY] = encryptedKey
        it[Keys.REMOTE_CHAT_ENABLED] = enabled
    }

    // E24 key ring storage: one encrypted preferences string per provider ("remote_keys_<id>").
    // The decrypted payload has one line per key as "<url-encoded key>|<cooldownUntilEpochMs>".
    // URL-encoding keeps the separator safe for arbitrary key characters. Built-in safe IDs retain their old keys;
    // unsafe/long IDs use a digest so two provider IDs can never alias one another's ring.
    private fun remoteKeysKey(providerId: String): androidx.datastore.preferences.core.Preferences.Key<String> {
        // Provider IDs are storage identities, not display labels. Do not trim or normalize them:
        // distinct IDs must never alias (for example, "provider" and " provider ").
        val id = providerId
        val storageId = if (
            id.isNotEmpty() && id.length <= 40 &&
            id.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        ) {
            id
        } else {
            "hash-" + Sha256.digestUtf8Hex(id)
        }
        return stringPreferencesKey("remote_keys_$storageId")
    }

    private data class ParsedRemoteKeyRing(
        val entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
        val valid: Boolean,
    )

    private data class RingRead(
        val entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
        val valid: Boolean,
        val corrupt: Boolean,
        val legacyPlaintext: Boolean,
    )

    /** Reads only decrypted payloads as usable rings. Plaintext is retained solely as a recovery signal. */
    private fun readRemoteKeyRing(raw: String?): RingRead {
        if (raw == null) return RingRead(emptyList(), valid = false, corrupt = false, legacyPlaintext = false)
        if (!credentialCipher.isEncrypted(raw)) {
            val legacy = parseRemoteKeyRing(raw)
            return RingRead(
                entries = emptyList(),
                valid = false,
                corrupt = !legacy.valid,
                legacyPlaintext = true,
            )
        }
        val decrypted = try {
            credentialCipher.decrypt(raw)
        } catch (_: Exception) {
            return RingRead(emptyList(), valid = false, corrupt = true, legacyPlaintext = false)
        }
        val parsed = parseRemoteKeyRing(decrypted)
        return RingRead(
            entries = if (parsed.valid) parsed.entries else emptyList(),
            valid = parsed.valid,
            corrupt = !parsed.valid,
            legacyPlaintext = false,
        )
    }

    private fun parseRemoteKeyRing(raw: String?): ParsedRemoteKeyRing {
        if (raw == null) return ParsedRemoteKeyRing(emptyList(), valid = false)
        if (raw.isEmpty()) return ParsedRemoteKeyRing(emptyList(), valid = true)
        val lines = raw.split('\n')
        if (lines.size > io.droidnux.core.ai.RemoteKeyRingPolicy.MAX_KEYS_PER_PROVIDER) {
            return ParsedRemoteKeyRing(emptyList(), valid = false)
        }
        val entries = mutableListOf<io.droidnux.core.ai.RemoteKeyEntry>()
        for (line in lines) {
            // A nonempty malformed value is not an empty ring. In particular, do not let a bad
            // line turn an optional-Bearer provider into an anonymous request.
            if (line.isEmpty()) return ParsedRemoteKeyRing(emptyList(), valid = false)
            val parts = line.split("|", limit = 2)
            if (parts.size != 2) return ParsedRemoteKeyRing(emptyList(), valid = false)
            val key = runCatching { URLDecoder.decode(parts[0], "UTF-8") }.getOrNull()
            val cooldown = parts[1].toLongOrNull()
            if (
                key == null || cooldown == null ||
                !io.droidnux.core.ai.RemoteKeyRingPolicy.isValidKey(key) || cooldown < 0L ||
                entries.any { it.key == key }
            ) {
                return ParsedRemoteKeyRing(emptyList(), valid = false)
            }
            entries += io.droidnux.core.ai.RemoteKeyEntry(key = key, cooldownUntilEpochMs = cooldown)
        }
        val valid = io.droidnux.core.ai.RemoteKeyRingPolicy.isValidRing(entries)
        return ParsedRemoteKeyRing(if (valid) entries else emptyList(), valid = valid)
    }

    override suspend fun remoteKeyRingEntries(
        providerId: String,
    ): List<io.droidnux.core.ai.RemoteKeyEntry> {
        val raw = dataStore.data.first()[remoteKeysKey(providerId)]
        val read = readRemoteKeyRing(raw)
        if (raw != null && (!read.valid || read.legacyPlaintext)) {
            // An entries-only caller must not mistake a rejected or legacy value for an empty ring.
            throw IllegalStateException("Stored remote key ring requires explicit recovery")
        }
        return read.entries
    }

    override suspend fun hasRemoteKeyRing(providerId: String): Boolean {
        val raw = dataStore.data.first()[remoteKeysKey(providerId)]
        val read = readRemoteKeyRing(raw)
        if (raw != null && (!read.valid || read.legacyPlaintext)) {
            throw IllegalStateException("Stored remote key ring requires explicit recovery")
        }
        return raw != null
    }

    override suspend fun remoteKeyRingSnapshot(providerId: String): RemoteKeyRingSnapshot {
        val raw = try {
            dataStore.data.first()[remoteKeysKey(providerId)]
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return RemoteKeyRingSnapshot(emptyList(), initialized = null, corrupt = true)
        }
        val read = readRemoteKeyRing(raw)
        return RemoteKeyRingSnapshot(
            entries = if (read.valid) read.entries else emptyList(),
            // Absent pre-marker data, malformed data, and legacy plaintext are all unknown for
            // request authorization. Only a valid encrypted initialized ring can be used.
            initialized = if (read.valid) true else null,
            corrupt = read.corrupt,
            legacyPlaintext = read.legacyPlaintext,
        )
    }

    override suspend fun saveRemoteKeyRingEntries(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
    ) {
        val result = saveRemoteKeyRingEntriesChecked(providerId, entries)
        if (result is AppResult.Failure) {
            // The legacy Unit API cannot return an error. Fail loudly rather than pretending a
            // rejected or failed write was persisted; UI paths use the checked variant instead.
            throw IllegalStateException(result.error.message)
        }
    }

    override suspend fun saveRemoteKeyRingEntriesChecked(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
    ): AppResult<Unit> = writeRemoteKeyRingEntriesChecked(providerId, entries, allowCorruptReplacement = false)

    override suspend fun replaceRemoteKeyRingEntriesChecked(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
    ): AppResult<Unit> = writeRemoteKeyRingEntriesChecked(providerId, entries, allowCorruptReplacement = true)

    private suspend fun writeRemoteKeyRingEntriesChecked(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
        allowCorruptReplacement: Boolean,
    ): AppResult<Unit> {
        if (!io.droidnux.core.ai.RemoteKeyRingPolicy.isValidRing(entries)) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Invalid remote key ring; refusing to persist it",
                    subsystem = "settings",
                ),
            )
        }
        val payload = entries.joinToString("\n") { entry ->
            URLEncoder.encode(entry.key, "UTF-8") + "|" + entry.cooldownUntilEpochMs
        }
        val encryptedRing = try {
            credentialCipher.encrypt(payload)
        } catch (e: Exception) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Could not encrypt remote key ring; no ring write was attempted",
                    subsystem = "settings",
                    detail = e.javaClass.simpleName,
                ),
            )
        }
        val writeResult = editSafely {
            val currentRaw = it[remoteKeysKey(providerId)]
            val current = readRemoteKeyRing(currentRaw)
            if (
                allowCorruptReplacement && entries.isEmpty() && currentRaw != null &&
                (!current.valid || current.legacyPlaintext)
            ) {
                // Do not let a blank recovery action erase the only unknown/legacy ring. The
                // caller must deliberately re-enter a replacement credential instead.
                throw IllegalStateException("Re-enter a replacement key; blank recovery will not erase the ring")
            }
            if (!allowCorruptReplacement) {
                if (currentRaw != null && (!current.valid || current.legacyPlaintext)) {
                    // Check inside the DataStore transaction so a concurrent malformed or legacy
                    // plaintext write cannot be replaced by an ordinary mutation. Only explicit
                    // full-settings replacement may recover this state.
                    throw IllegalStateException("Stored remote key ring requires explicit recovery")
                }
            }
            // Keep an encrypted empty marker: without a stored value, the legacy key would be
            // remigrated after the user deliberately removes the ring's last entry.
            it[remoteKeysKey(providerId)] = encryptedRing
        }
        if (writeResult is AppResult.Failure) return writeResult

        // A successful edit is not proof that the exact ring was persisted (for example, a
        // broken adapter or a concurrent writer). Verify the complete snapshot before reporting
        // success to the UI or using the ring for rotation.
        val persisted = remoteKeyRingSnapshot(providerId)
        return if (
            !persisted.corrupt && !persisted.legacyPlaintext && persisted.initialized == true &&
            persisted.entries == entries &&
            io.droidnux.core.ai.RemoteKeyRingPolicy.isValidRing(entries)
        ) {
            AppResult.Success(Unit)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Remote key ring persistence could not be verified",
                    subsystem = "settings",
                ),
            )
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
    } catch (e: kotlinx.coroutines.CancellationException) {
        // Cancellation is control flow, not a settings persistence failure.
        throw e
    } catch (e: Exception) {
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
