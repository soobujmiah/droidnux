package io.droidnux.core.execution

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Compatibility tier matching docs/architecture/LINUX_ENVIRONMENT.md.
 */
@Serializable
enum class EngineTier {
    L0_BIONIC,
    L1_PTRACE_COMPAT,
}

/**
 * Honest isolation strength label per ADR-0002 and Threat Model.
 * PRoot/zproot-style ptrace tracing is NOT a security boundary stronger than the Android app sandbox.
 */
@Serializable
enum class IsolationLevel {
    APP_SANDBOX_ONLY,
    PTRACE_USERSPACE_MEDIATED,
}

@Serializable
enum class EngineAvailability {
    AVAILABLE,
    UNAVAILABLE,
    PENDING_DEVICE_SPIKE,
    REFERENCE_ONLY_LICENCE_GATED,
}

@Serializable
data class ExecutionEngineDescriptor(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("tier") val tier: EngineTier,
    @SerialName("isolation_level") val isolationLevel: IsolationLevel,
    @SerialName("availability") val availability: EngineAvailability,
    @SerialName("license") val license: String,
    @SerialName("source_ref") val sourceRef: String,
    @SerialName("pinned_commit") val pinnedCommit: String,
    @SerialName("detail") val detail: String,
    @SerialName("limitations") val limitations: String,
)

@Serializable
enum class ProcessSignal(val posixNumber: Int) {
    SIGHUP(1),
    SIGINT(2),
    SIGTERM(15),
    SIGKILL(9),
}

@Serializable
enum class ProcessState {
    STARTING,
    RUNNING,
    EXITED,
    TERMINATED_BY_SIGNAL,
    TIMED_OUT,
    TERMINATED_BY_LIFECYCLE,
    FAILED,
}

@Serializable
data class PtyDimensions(
    val rows: Int = DEFAULT_ROWS,
    val cols: Int = DEFAULT_COLS,
) {
    init {
        require(rows in MIN_ROWS..MAX_ROWS) { "rows out of bounds: $rows" }
        require(cols in MIN_COLS..MAX_COLS) { "cols out of bounds: $cols" }
    }

    companion object {
        const val MIN_ROWS = 4
        const val MAX_ROWS = 200
        const val MIN_COLS = 16
        const val MAX_COLS = 400
        const val DEFAULT_ROWS = 24
        const val DEFAULT_COLS = 80
    }
}

data class ProcessSpec(
    val sessionId: String,
    val label: String,
    val executable: String,
    val args: List<String> = emptyList(),
    val workingDirectory: Path,
    val environment: Map<String, String> = emptyMap(),
    val dimensions: PtyDimensions = PtyDimensions(),
    val timeoutMillis: Long? = null,
    val engineId: String = DEFAULT_L0_ENGINE_ID,
) {
    companion object {
        const val DEFAULT_L0_ENGINE_ID = "l0-bionic-sh"
    }
}

@Serializable
data class ExecutionResult(
    val sessionId: String,
    val state: ProcessState,
    val exitCode: Int? = null,
    val signal: Int? = null,
    val startedAtEpochMillis: Long,
    val finishedAtEpochMillis: Long,
    val elapsedMillis: Long,
    val errorCode: ErrorCode? = null,
    val errorMessage: String? = null,
)

/**
 * Live handle to an active PTY-backed execution session owned by an ExecutionEngine.
 */
interface RunningProcessHandle {
    val sessionId: String
    val engineId: String
    val pid: Int
    val output: Flow<ByteArray>
    val completion: Flow<ExecutionResult>
    suspend fun writeInput(bytes: ByteArray): AppResult<Unit>
    suspend fun resize(dimensions: PtyDimensions): AppResult<Unit>
    suspend fun sendSignal(signal: ProcessSignal): AppResult<Unit>
    suspend fun close()
}

interface ExecutionEngine {
    val descriptor: ExecutionEngineDescriptor
    suspend fun probeAvailability(): ExecutionEngineDescriptor
    suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle>
}

/**
 * Central policy enforcement for command execution (Threat Model & M2 Guardrails):
 * - Explicit argv execution (never string-interpolated shells for internal commands).
 * - Explicit environment allow-list (never leak tokens, keys, or ambient Android secrets).
 * - Working directory strictly confined inside app-owned workspace root.
 * - Rejects root/su/privileged escalation launchers outright.
 */
object CommandPolicy {
    val ALLOWED_ENV_KEYS: Set<String> = setOf(
        "HOME",
        "TMPDIR",
        "PATH",
        "TERM",
        "LANG",
        "LC_ALL",
        "USER",
        "LOGNAME",
        "SHELL",
        "PWD",
        "PS1",
        "ENV",
        "COLORTERM",
        "DROIDNUX_WORKSPACE",
        "DROIDNUX_ENGINE",
        "DROIDNUX_ISOLATION",
        "DROIDNUX_SESSION_ID",
    )

    private val BLOCKED_EXECUTABLE_NAMES: Set<String> = setOf(
        "su",
        "sudo",
        "doas",
        "pkexec",
        "adb",
        "shizuku",
        "rish",
        "setenforce",
        "mount",
        "umount",
    )

    private val SENSITIVE_ENV_SUBSTRINGS: List<String> = listOf(
        "TOKEN",
        "SECRET",
        "PASSWORD",
        "API_KEY",
        "CREDENTIAL",
        "COOKIE",
        "PRIVATE_KEY",
        "AUTH",
    )

    private const val MAX_ARGS = 64
    private const val MAX_ARG_LENGTH = 4096
    private const val MAX_ENV_VALUE_LENGTH = 1024

    fun validateAndSanitize(
        spec: ProcessSpec,
        workspaceRoot: Path,
        allowedExecutables: Set<String>? = null,
    ): AppResult<ProcessSpec> {
        if (spec.sessionId.isBlank() || spec.sessionId.length > 64) {
            return failure("Session ID must be 1..64 non-blank characters.")
        }
        val exe = spec.executable.trim()
        if (exe.isEmpty() || exe.contains('\u0000') || exe.contains('\n') || exe.contains('\r')) {
            return failure("Executable path contains forbidden control characters.")
        }
        val baseName = exe.substringAfterLast('/').lowercase()
        if (baseName in BLOCKED_EXECUTABLE_NAMES) {
            return failure("Privileged executable '$baseName' is blocked by DroidNux execution policy.")
        }
        if (allowedExecutables != null && exe !in allowedExecutables) {
            return failure("Executable '$exe' is not in the engine allow-list.")
        }
        if (spec.args.size > MAX_ARGS) {
            return failure("Too many arguments (${spec.args.size} > $MAX_ARGS).")
        }
        for (arg in spec.args) {
            if (arg.contains('\u0000') || arg.length > MAX_ARG_LENGTH) {
                return failure("Argument rejected: null byte or length exceeds $MAX_ARG_LENGTH bytes.")
            }
        }
        if (spec.timeoutMillis != null && spec.timeoutMillis <= 0L) {
            return failure("Timeout must be positive when specified.")
        }

        val canonicalRoot = try {
            workspaceRoot.toRealPath()
        } catch (_: Exception) {
            workspaceRoot.toAbsolutePath().normalize()
        }
        val canonicalCwd = try {
            if (java.nio.file.Files.exists(spec.workingDirectory, LinkOption.NOFOLLOW_LINKS)) {
                spec.workingDirectory.toRealPath()
            } else {
                spec.workingDirectory.toAbsolutePath().normalize()
            }
        } catch (_: Exception) {
            return failure("Working directory cannot be resolved safely.")
        }
        if (!canonicalCwd.startsWith(canonicalRoot)) {
            return failure("Working directory escapes app-owned workspace root.")
        }

        val cleanEnv = linkedMapOf<String, String>()
        for ((rawKey, rawValue) in spec.environment) {
            val key = rawKey.trim()
            if (key !in ALLOWED_ENV_KEYS) continue
            val upperKey = key.uppercase()
            if (SENSITIVE_ENV_SUBSTRINGS.any { upperKey.contains(it) }) continue
            if (rawValue.contains('\u0000') || rawValue.length > MAX_ENV_VALUE_LENGTH) continue
            cleanEnv[key] = rawValue
        }

        return AppResult.Success(
            spec.copy(
                executable = exe,
                workingDirectory = canonicalCwd,
                environment = cleanEnv,
            ),
        )
    }

    private fun failure(message: String): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.EXECUTION_POLICY_DENIED,
            message = message,
            severity = ErrorSeverity.WARNING,
            subsystem = "execution-policy",
        ),
    )
}
