package io.droidnux.core.settings

import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun updateThemeMode(mode: ThemeMode): AppResult<Unit>
    suspend fun updateDynamicColorEnabled(enabled: Boolean): AppResult<Unit>
    suspend fun updateLanguage(language: AppLanguage): AppResult<Unit>
    suspend fun updateWorkspaceQuotaMb(quotaMb: Long): AppResult<Unit>
    suspend fun updateModelStorageQuotaMb(quotaMb: Long): AppResult<Unit>
    suspend fun updateMaxLogEntries(maxEntries: Int): AppResult<Unit>
    suspend fun updateTaskNotificationsEnabled(enabled: Boolean): AppResult<Unit>
    suspend fun markOnboardingCompleted(): AppResult<Unit>
    suspend fun resetOnboarding(): AppResult<Unit>
    suspend fun updateTargetFps(fps: Int): AppResult<Unit>
    suspend fun updateTerminalKeyLayout(
        rowCount: Int,
        sizeLevel: Int,
        extraKeys: List<String>,
        customKeys: List<io.droidnux.core.terminal.TerminalCustomKey> = emptyList(),
    ): AppResult<Unit>

    /** Master network opt-in (E17). Everything online stays off while this is false. */
    suspend fun updateNetworkOptIn(enabled: Boolean): AppResult<Unit>

    /** Remote chat provider configuration (E17). The API key is persisted, never returned raw. */
    suspend fun updateRemoteChatConfig(
        providerId: String,
        modelName: String,
        baseUrl: String,
        apiKey: String,
        enabled: Boolean,
    ): AppResult<Unit>
    /**
     * E24 per-provider API key ring (failsafe rotation): several keys per provider, used in
     * order; a key that hits its limit (HTTP 429/401/402/403) is parked until its cooldown
     * expires and the next usable key takes over. The default (no ring) keeps the single
     * legacy key from [updateRemoteChatConfig] as the only credential, so every existing
     * implementation keeps compiling and behaving exactly as before.
     */
    suspend fun remoteKeyRingEntries(
        providerId: String,
    ): List<io.droidnux.core.ai.RemoteKeyEntry> = emptyList()

    suspend fun saveRemoteKeyRingEntries(
        providerId: String,
        entries: List<io.droidnux.core.ai.RemoteKeyEntry>,
    ) {}

    /** E27: persisted multi-chat sessions JSON document (ChatSessionStore format). */
    suspend fun loadChatSessionsJson(): String? = null

    /** E27: persist the multi-chat sessions document. Default no-op. */
    suspend fun saveChatSessionsJson(json: String) {}

    /** E28: durable extended-benchmark history (BenchmarkHistoryCodec lines). Default no-op. */
    suspend fun loadBenchmarkHistoryText(): String? = null

    /** E28: persist the benchmark-history document. Default no-op. */
    suspend fun saveBenchmarkHistoryText(text: String) {}

    /** GPU-04 opt-in toggle. Persisted separately from chat config so it survives context edits. */
    /** E25 master Offline Mode (AGT-07). Default no-op for implementations without storage. */
    suspend fun updateOfflineMode(enabled: Boolean): AppResult<Unit> = AppResult.Success(Unit)

    suspend fun updateAiGpuOffloadEnabled(enabled: Boolean): AppResult<Unit>
    suspend fun updateAiChatConfig(
        contextSize: Int,
        maxOutputTokens: Int,
        temperature: Float,
        threads: Int,
        systemPrompt: String,
    ): AppResult<Unit>

    /**
     * Persists the sampling knobs separately from the chat config so changing a slider never reloads
     * the model or rewrites the context window.
     */
    suspend fun updateAiSampling(topK: Int, topP: Float, repeatPenalty: Float): AppResult<Unit>

    /** Switches the assistant between the open prompt (default) and the guarded rule set. */
    suspend fun updateAiPromptPolicy(
        policy: io.droidnux.core.ai.AssistantPrompt.Policy,
    ): AppResult<Unit>
}

object DefaultSettingsValidator {
    fun validateAiContextSize(tokens: Int): AppResult<Int> =
        if (tokens in AppSettings.MIN_AI_CONTEXT_SIZE..AppSettings.MAX_AI_CONTEXT_SIZE) {
            AppResult.Success(tokens)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Context window must be between ${AppSettings.MIN_AI_CONTEXT_SIZE} and ${AppSettings.MAX_AI_CONTEXT_SIZE} tokens",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }

    fun validateAiMaxOutputTokens(tokens: Int): AppResult<Int> =
        if (tokens in AppSettings.MIN_AI_MAX_OUTPUT_TOKENS..AppSettings.MAX_AI_MAX_OUTPUT_TOKENS) {
            AppResult.Success(tokens)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Max output tokens must be between ${AppSettings.MIN_AI_MAX_OUTPUT_TOKENS} and ${AppSettings.MAX_AI_MAX_OUTPUT_TOKENS}",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }

    fun validateTargetFps(fps: Int): AppResult<Int> =
        if (fps == 0 || fps in AppSettings.MIN_MANUAL_FPS..AppSettings.MAX_MANUAL_FPS) {
            AppResult.Success(fps)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Target refresh rate must be Auto (0) or between ${AppSettings.MIN_MANUAL_FPS} and ${AppSettings.MAX_MANUAL_FPS} Hz",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }
    fun validateQuotaMb(quotaMb: Long): AppResult<Long> =
        if (quotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB ||
            quotaMb in AppSettings.MIN_WORKSPACE_QUOTA_MB..AppSettings.MAX_WORKSPACE_QUOTA_MB
        ) {
            AppResult.Success(quotaMb)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Workspace quota must be 0 (Auto) or between ${AppSettings.MIN_WORKSPACE_QUOTA_MB} MB and ${AppSettings.MAX_WORKSPACE_QUOTA_MB} MB",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }

    fun validateModelQuotaMb(quotaMb: Long): AppResult<Long> =
        if (quotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB ||
            quotaMb in AppSettings.MIN_MODEL_QUOTA_MB..AppSettings.MAX_MODEL_QUOTA_MB
        ) {
            AppResult.Success(quotaMb)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Model storage quota must be 0 (Auto) or between ${AppSettings.MIN_MODEL_QUOTA_MB} MB and ${AppSettings.MAX_MODEL_QUOTA_MB} MB",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }

    fun validateMaxLogEntries(maxEntries: Int): AppResult<Int> =
        if (maxEntries in AppSettings.MIN_LOG_ENTRIES..AppSettings.MAX_LOG_ENTRIES) {
            AppResult.Success(maxEntries)
        } else {
            AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.SETTINGS_INVALID,
                    message = "Log retention count must be between ${AppSettings.MIN_LOG_ENTRIES} and ${AppSettings.MAX_LOG_ENTRIES}",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "settings",
                ),
            )
        }
}
