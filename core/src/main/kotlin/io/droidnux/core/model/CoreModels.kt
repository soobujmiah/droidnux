package io.droidnux.core.model

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ErrorCode {
    WORKSPACE_PATH_INVALID,
    WORKSPACE_QUOTA_EXCEEDED,
    WORKSPACE_LOW_SPACE,
    WORKSPACE_IO_ERROR,
    WORKSPACE_NOT_FOUND,
    WORKSPACE_ALREADY_EXISTS,
    WORKSPACE_MIGRATION_FAILED,
    PERMISSION_DENIED,
    PERMISSION_REVOKED,
    CAPABILITY_UNAVAILABLE,
    CAPABILITY_NOT_IMPLEMENTED,
    SETTINGS_INVALID,
    TASK_CANCELLED,
    TASK_EXECUTION_FAILED,
    DIAGNOSTIC_EXPORT_FAILED,
    DIAGNOSTIC_SCHEMA_INVALID,
    SAF_GRANT_INVALID,
    SAF_GRANT_REVOKED,
    EXECUTION_POLICY_DENIED,
    EXECUTION_ENGINE_UNAVAILABLE,
    EXECUTION_SPAWN_FAILED,
    EXECUTION_TIMEOUT,
    EXECUTION_LIMIT_REACHED,
    ROOTFS_DIGEST_MISMATCH,
    ROOTFS_ARCHIVE_UNSAFE,
    ROOTFS_CORRUPTED,
    ROOTFS_NOT_FOUND,
    COMPUTE_BACKEND_UNAVAILABLE,
    COMPUTE_INIT_FAILED,
    COMPUTE_VALIDATION_FAILED,
    COMPUTE_DISPATCH_FAILED,
    COMPUTE_SYNC_FAILED,
    COMPUTE_CANCELLED,
    COMPUTE_MEMORY_LIMIT,
    COMPUTE_SPIRV_INVALID,
    COMPUTE_THERMAL_THROTTLED,
    MODEL_INVALID_FORMAT,
    MODEL_DIGEST_MISMATCH,
    MODEL_NOT_FOUND,
    MODEL_QUOTA_EXCEEDED,
    MODEL_BACKEND_UNAVAILABLE,
    INFERENCE_CANCELLED,
    INFERENCE_BUDGET_EXCEEDED,
    AGENT_POLICY_DENIED,
    AGENT_CONFIRMATION_REQUIRED,
    AGENT_PAUSED,
    AGENT_PROMPT_INJECTION_BLOCKED,
    UNEXPECTED_ERROR,
}

@Serializable
enum class ErrorSeverity {
    INFO,
    WARNING,
    ERROR,
    CRITICAL,
}

@Serializable
data class DroidNuxError(
    val code: ErrorCode,
    val message: String,
    val severity: ErrorSeverity = ErrorSeverity.ERROR,
    val subsystem: String = "core",
    val recoverable: Boolean = true,
    val detail: String? = null,
)

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: DroidNuxError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

fun <T> AppResult<T>.getOrNull(): T? = when (this) {
    is AppResult.Success -> value
    is AppResult.Failure -> null
}

fun <T> AppResult<T>.errorOrNull(): DroidNuxError? = when (this) {
    is AppResult.Success -> null
    is AppResult.Failure -> error
}

fun interface Clock {
    fun nowEpochMillis(): Long
}

fun Clock.nowIsoUtc(): String = Instant.ofEpochMilli(nowEpochMillis()).toString()

object SystemClock : Clock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

object Sha256 {
    fun digestHex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.toHexStringLower()
    }

    fun digestUtf8Hex(text: String): String = digestHex(text.toByteArray(Charsets.UTF_8))

    fun digestFileHex(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexStringLower()
    }

    private fun ByteArray.toHexStringLower(): String {
        val hexChars = "0123456789abcdef"
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }
}

@Serializable
data class BuildInfo(
    @SerialName("application_id") val applicationId: String,
    @SerialName("version_name") val versionName: String,
    @SerialName("version_code") val versionCode: Int,
    @SerialName("build_variant") val buildVariant: String,
    @SerialName("source_commit") val sourceCommit: String,
    @SerialName("ci_workflow") val ciWorkflow: String,
    @SerialName("ci_run_id") val ciRunId: String,
    @SerialName("ci_run_url") val ciRunUrl: String,
    @SerialName("build_origin") val buildOrigin: String,
    @SerialName("build_timestamp") val buildTimestamp: String,
    @SerialName("min_sdk") val minSdk: Int,
    @SerialName("target_sdk") val targetSdk: Int,
    @SerialName("compile_sdk") val compileSdk: String,
    @SerialName("gradle_version") val gradleVersion: String,
    @SerialName("agp_version") val agpVersion: String,
    @SerialName("kotlin_version") val kotlinVersion: String,
    @SerialName("compose_bom") val composeBom: String,
    @SerialName("is_debuggable") val isDebuggable: Boolean,
)

/**
 * Intentionally coarse, non-identifying device metadata safe for diagnostics.
 * Must NEVER include serial number, ANDROID_ID, IMEI, MAC address, phone number, or location.
 */
@Serializable
data class DeviceProfile(
    @SerialName("manufacturer") val manufacturer: String,
    @SerialName("model") val model: String,
    @SerialName("android_release") val androidRelease: String,
    @SerialName("android_api") val androidApi: Int,
    @SerialName("primary_abi") val primaryAbi: String,
    @SerialName("supported_abis") val supportedAbis: List<String>,
    @SerialName("total_ram_mb") val totalRamMb: Long,
    @SerialName("available_ram_mb") val availableRamMb: Long,
    @SerialName("low_memory") val isLowMemory: Boolean,
    @SerialName("thermal_status") val thermalStatus: String,
    @SerialName("power_save_mode") val isPowerSaveMode: Boolean,
    @SerialName("workspace_partition_free_mb") val workspacePartitionFreeMb: Long,
)

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    BANGLA("bn"),
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val workspaceQuotaMb: Long = DEFAULT_WORKSPACE_QUOTA_MB,
    val modelStorageQuotaMb: Long = DEFAULT_MODEL_QUOTA_MB,
    val maxLogEntries: Int = DEFAULT_MAX_LOG_ENTRIES,
    val taskNotificationsEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val targetFps: Int = DEFAULT_TARGET_FPS,
    val terminalKeyRowCount: Int = DEFAULT_KEY_ROW_COUNT,
    val terminalKeySize: Int = DEFAULT_KEY_SIZE,
    val terminalExtraKeys: List<String> = DEFAULT_EXTRA_KEY_IDS,
    val aiContextSize: Int = DEFAULT_AI_CONTEXT_SIZE,
    val aiMaxOutputTokens: Int = DEFAULT_AI_MAX_OUTPUT_TOKENS,
    val aiTemperature: Float = DEFAULT_AI_TEMPERATURE,
    /** Sampling cut-off: keep the K most likely tokens (0 = disabled). */
    val aiTopK: Int = DEFAULT_AI_TOP_K,
    /** Nucleus sampling threshold (1.0 = disabled). */
    val aiTopP: Float = DEFAULT_AI_TOP_P,
    /** Repetition penalty over the last 128 tokens (1.0 = disabled). */
    val aiRepeatPenalty: Float = DEFAULT_AI_REPEAT_PENALTY,
    /**
     * Whether the app adds rules of its own to the assistant prompt.
     *
     * The owner's requirement: the software must never be the reason a request is refused. `OPEN` (the
     * default) sends no topic restriction and no prohibition list; if the checkpoint's own training makes it
     * decline, the reply says so and the app adds nothing.
     */
    val aiPromptPolicy: io.droidnux.core.ai.AssistantPrompt.Policy =
        io.droidnux.core.ai.AssistantPrompt.Policy.OPEN,
    val aiThreads: Int = DEFAULT_AI_THREADS,
    val aiSystemPrompt: String = "",
    /**
     * GPU-04: explicit opt-in for ggml-vulkan LLM offload. Only effective in a build that bundles
     * the backend and only while [io.droidnux.core.ai.GpuOffloadGuard] has not latched a crash.
     * Default false: a CPU-only release APK and a GPU-enabled APK behave identically until the user
     * turns this on.
     */
    val aiGpuOffloadEnabled: Boolean = false,
    /** User-created terminal shortcut buttons (E17), appended after the catalog keys on the bar. */
    val terminalCustomKeys: List<io.droidnux.core.terminal.TerminalCustomKey> = emptyList(),
    /**
     * Master opt-in for every network feature (E17): remote chat providers and model-store
     * downloads. Default OFF — the app stays fully offline until the user turns this on. The
     * INTERNET permission is declared in the manifest but unused while this is false.
     */
    val networkOptIn: Boolean = false,
    /**
     * E25 master Offline Mode (user surface of AGT-07): when ON, every network feature is
     * inert regardless of [networkOptIn] — remote chat, provider model-list fetches and
     * store downloads are refused, and the agent broker's offline-only lock engages.
     * Default OFF: the app currently ships as a normal full-access build for testing;
     * restrictions/policy defaults are a later owner decision.
     */
    val offlineMode: Boolean = false,
    /** Send chat messages to the configured remote provider instead of the on-device GGUF model. */
    val remoteChatEnabled: Boolean = false,
    /** Preset id from `RemoteChatProviders` (or "custom"). */
    val remoteProviderId: String = "openai",
    /** Model name sent to the provider; blank falls back to the preset default. */
    val remoteModelName: String = "",
    /** Base URL override; blank uses the preset base URL. Only used for the "custom" preset. */
    val remoteBaseUrl: String = "",
    /**
     * Provider API key. Stored in the app-private DataStore preferences (never logged, never put
     * in diagnostics); blank for keyless local endpoints (Ollama/LM Studio presets).
     */
    val remoteApiKey: String = "",
) {
    companion object {
        const val MIN_AI_CONTEXT_SIZE = 256
        const val MAX_AI_CONTEXT_SIZE = 1_048_576 // 1M tokens (automatically clamped to model n_ctx_train & RAM)
        const val DEFAULT_AI_CONTEXT_SIZE = 8192
        val AI_CONTEXT_PRESETS = listOf(
            2048, 4096, 8192, 16384, 32768, 65536, 131072, 262144, 524288, 1_048_576,
        )

        const val MIN_AI_MAX_OUTPUT_TOKENS = 8
        const val MAX_AI_MAX_OUTPUT_TOKENS = 1_048_576
        const val DEFAULT_AI_MAX_OUTPUT_TOKENS = 1024
        val AI_OUTPUT_TOKEN_PRESETS = listOf(
            256, 512, 1024, 2048, 4096, 8192, 16384, 32768,
        )

        const val DEFAULT_AI_TEMPERATURE = 0.6f
        val AI_TEMPERATURE_PRESETS = listOf(0.0f, 0.3f, 0.6f, 0.9f)

        /**
         * Sampling knobs, exposed in the chat settings sheet.
         *
         * The 0.5.8-m4 export (E8) showed a 0.5B checkpoint rambling into token salad: the sampler had
         * no repetition penalty and the tail-cutting values were hard-coded, so nothing the user changed
         * could affect the failure. They are settings now, clamped to ranges llama.cpp accepts.
         */
        const val DEFAULT_AI_TOP_K = 40
        const val MIN_AI_TOP_K = 0
        const val MAX_AI_TOP_K = 100
        const val DEFAULT_AI_TOP_P = 0.90f
        const val DEFAULT_AI_REPEAT_PENALTY = 1.15f
        const val MIN_AI_REPEAT_PENALTY = 1.0f
        const val MAX_AI_REPEAT_PENALTY = 1.5f

        /** 0 = Auto ((cores / 2).coerceIn(2, 6)); manual 1..8. */
        const val DEFAULT_AI_THREADS = 0
        val AI_THREAD_PRESETS = listOf(0, 2, 4, 6, 8)
        const val MAX_AI_SYSTEM_PROMPT_CHARS = 4096

        const val UNLIMITED_WORKSPACE_QUOTA_MB = 0L
        const val MIN_WORKSPACE_QUOTA_MB = 64L
        const val MAX_WORKSPACE_QUOTA_MB = 1_048_576L // 1 TiB safety cap to prevent Long overflow
        const val DEFAULT_WORKSPACE_QUOTA_MB = 512L
        const val AUTO_QUOTA_RESERVE_BYTES = 256L * 1024L * 1024L
        val ALLOWED_QUOTA_OPTIONS_MB = listOf(0L, 512L, 1024L, 2048L, 4096L, 8192L)

        // Dedicated model storage quota (AUD-02): independent from the 512 MiB workspace default.
        const val DEFAULT_MODEL_QUOTA_MB = 4096L
        const val MIN_MODEL_QUOTA_MB = 256L
        const val MAX_MODEL_QUOTA_MB = 1_048_576L
        const val AUTO_MODEL_QUOTA_RESERVE_BYTES = 512L * 1024L * 1024L
        val ALLOWED_MODEL_QUOTA_OPTIONS_MB = listOf(0L, 1024L, 2048L, 4096L, 8192L, 16384L)

        fun resolveQuotaBytes(quotaMb: Long, partitionFreeBytes: Long): Long {
            val minBytes = MIN_WORKSPACE_QUOTA_MB * 1024L * 1024L
            return if (quotaMb == UNLIMITED_WORKSPACE_QUOTA_MB) {
                if (partitionFreeBytes > 0L) {
                    (partitionFreeBytes - AUTO_QUOTA_RESERVE_BYTES).coerceAtLeast(minBytes)
                } else {
                    DEFAULT_WORKSPACE_QUOTA_MB * 1024L * 1024L
                }
            } else {
                quotaMb.coerceIn(MIN_WORKSPACE_QUOTA_MB, MAX_WORKSPACE_QUOTA_MB) * 1024L * 1024L
            }
        }

        fun resolveModelQuotaBytes(quotaMb: Long, partitionFreeBytes: Long): Long {
            val minBytes = MIN_MODEL_QUOTA_MB * 1024L * 1024L
            return if (quotaMb == UNLIMITED_WORKSPACE_QUOTA_MB) {
                if (partitionFreeBytes > 0L) {
                    (partitionFreeBytes - AUTO_MODEL_QUOTA_RESERVE_BYTES).coerceAtLeast(minBytes)
                } else {
                    DEFAULT_MODEL_QUOTA_MB * 1024L * 1024L
                }
            } else {
                quotaMb.coerceIn(MIN_MODEL_QUOTA_MB, MAX_MODEL_QUOTA_MB) * 1024L * 1024L
            }
        }

        const val MIN_LOG_ENTRIES = 100
        const val MAX_LOG_ENTRIES = 2000
        const val DEFAULT_MAX_LOG_ENTRIES = 500
        val ALLOWED_LOG_OPTIONS = listOf(200, 500, 1000, 2000)

        /** 0 = Auto (system default); manual range 30..144 Hz clamped to display's max mode. */
        const val DEFAULT_TARGET_FPS = 0
        const val MIN_MANUAL_FPS = 30
        const val MAX_MANUAL_FPS = 144
        val FPS_PRESETS = listOf(0, 30, 60, 90, 120)

        const val DEFAULT_KEY_ROW_COUNT = 2 // E28 owner: two shortcut rows by default (1 and 3 remain selectable)
        const val DEFAULT_KEY_SIZE = 1 // 0 = Compact, 1 = Medium, 2 = Large
        /**
         * The terminal bar's default keys. Kept as an alias of [io.droidnux.core.terminal.TerminalExtraKeys]
         * so the two lists can never drift apart again.
         */
        val DEFAULT_EXTRA_KEY_IDS: List<String> =
            io.droidnux.core.terminal.TerminalExtraKeys.DEFAULT_KEY_IDS
    }
}
