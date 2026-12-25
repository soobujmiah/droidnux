package io.droidnux.core.ai

/**
 * Persistent crash/failure latch for opt-in GPU LLM offload.
 *
 * Adreno Vulkan drivers have documented SIGSEGV crashes inside `libllvm-qgl.so`
 * (`CreateQGLCProgram`) for some ggml pipelines, and a Kotlin crash handler cannot survive a native
 * segfault. The only reliable mitigation is a pre-flight latch: write an "attempt in flight" marker
 * before touching the GPU backend and clear it only after a verified healthy session. If the app
 * starts and the marker is still present, the previous process died while GPU offload was active, so
 * offload stays disabled until the user explicitly resets it.
 *
 * The latch is storage-agnostic and pure so it is unit-testable on the JVM; the app wires it to a
 * file under `noBackupFilesDir` (never backed up, wiped on uninstall).
 */
enum class GpuGuardState {
    /** GPU offload may be attempted (user opted in, no latch tripped, backend bundled). */
    ALLOWED,

    /** User has not opted in. */
    DISABLED_BY_USER,

    /** Previous process died while GPU offload was active (native crash). */
    TRIPPED_PREVIOUS_CRASH,

    /** Previous GPU attempt returned a hard error; latch tripped by explicit failure. */
    TRIPPED_PREVIOUS_FAILURE,

    /** The native ggml-vulkan backend is not compiled into this build at all. */
    BACKEND_NOT_BUNDLED,
}

data class GpuGuardDecision(
    val state: GpuGuardState,
    val allowed: Boolean,
    val reason: String,
    val latchTimestampEpochMs: Long? = null,
    val latchReason: String? = null,
)

/**
 * Minimal persistence surface so tests can use an in-memory double.
 *
 * `appendHistory`/`readHistory` are default-implemented because the latch itself must keep working
 * on stores that only know how to hold one marker: history is diagnostics, never a gate.
 */
interface GpuLatchStore {
    fun readMarker(): String?
    fun writeMarker(value: String)
    fun clearMarker()

    /** Records one latch event (`epochMs|event|reason`). Appends only; never overwrites the marker. */
    fun appendHistory(entry: String) {}

    /** Oldest-first latch events, bounded by the implementation. */
    fun readHistory(): List<String> = emptyList()
}

/** In-memory latch store for unit tests and for builds without a writable directory. */
class InMemoryGpuLatchStore(initial: String? = null) : GpuLatchStore {
    private var marker: String? = initial
    private val history = mutableListOf<String>()

    override fun readMarker(): String? = marker

    override fun writeMarker(value: String) {
        marker = value
    }

    override fun clearMarker() {
        marker = null
    }

    override fun appendHistory(entry: String) {
        history += entry
        while (history.size > GpuOffloadGuard.MAX_HISTORY_ENTRIES) history.removeAt(0)
    }

    override fun readHistory(): List<String> = history.toList()
}

/** Serializes the latch marker as `STATE|timestampEpochMs|reason`. */
object GpuLatchCodec {
    const val STATE_IN_FLIGHT = "IN_FLIGHT"
    const val STATE_FAILED = "FAILED"
    private const val SEPARATOR = '|'

    data class Marker(val state: String, val timestampEpochMs: Long, val reason: String)

    fun encode(state: String, timestampEpochMs: Long, reason: String): String =
        listOf(state, timestampEpochMs.toString(), reason.replace(SEPARATOR, ' ')).joinToString(SEPARATOR.toString())

    fun decode(raw: String?): Marker? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(SEPARATOR, limit = 3)
        val state = parts.getOrNull(0)?.trim().orEmpty().uppercase()
        if (state.isEmpty()) return null
        val timestamp = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
        val reason = parts.getOrNull(2)?.trim().orEmpty()
        return Marker(state, timestamp, reason)
    }
}

/**
 * Encodes one latch-history line. History exists because E7's export only carried the *current*
 * marker (`TRIPPED_PREVIOUS_FAILURE` + one reason), which was enough to see that GPU offload was
 * blocked but not to reconstruct which of the three GPU experiments in that session tripped it.
 */
object GpuLatchHistory {
    private const val SEPARATOR = '|'

    fun encode(timestampEpochMs: Long, event: String, detail: String): String =
        listOf(timestampEpochMs.toString(), event, detail.replace(SEPARATOR, ' '))
            .joinToString(SEPARATOR.toString())

    fun decode(raw: String): Triple<Long, String, String> {
        val parts = raw.split(SEPARATOR, limit = 3)
        return Triple(
            parts.getOrNull(0)?.toLongOrNull() ?: 0L,
            parts.getOrNull(1)?.trim().orEmpty(),
            parts.getOrNull(2)?.trim().orEmpty(),
        )
    }
}

class GpuOffloadGuard(
    private val store: GpuLatchStore,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {

    companion object {
        /** Newest 40 events are kept: enough for several sessions, small enough for one export row. */
        const val MAX_HISTORY_ENTRIES = 40

        private const val EVENT_ATTEMPT_STARTED = "ATTEMPT_STARTED"
        private const val EVENT_SESSION_HEALTHY = "SESSION_HEALTHY"
        private const val EVENT_ATTEMPT_FAILED = "ATTEMPT_FAILED"
        private const val EVENT_LATCH_RESET = "LATCH_RESET"
    }

    /** Evaluates the gate without side effects. */
    fun evaluate(
        userOptIn: Boolean,
        backendBundled: Boolean,
        runtimeSupportsGpuOffload: Boolean,
    ): GpuGuardDecision {
        val marker = GpuLatchCodec.decode(store.readMarker())
        if (marker != null) {
            return if (marker.state == GpuLatchCodec.STATE_IN_FLIGHT) {
                GpuGuardDecision(
                    state = GpuGuardState.TRIPPED_PREVIOUS_CRASH,
                    allowed = false,
                    reason = "GPU offload disabled: the previous session ended abnormally while GPU offload was active.",
                    latchTimestampEpochMs = marker.timestampEpochMs,
                    latchReason = marker.reason,
                )
            } else {
                GpuGuardDecision(
                    state = GpuGuardState.TRIPPED_PREVIOUS_FAILURE,
                    allowed = false,
                    reason = "GPU offload disabled after a previous hard failure: ${marker.reason.ifBlank { "unspecified" }}.",
                    latchTimestampEpochMs = marker.timestampEpochMs,
                    latchReason = marker.reason,
                )
            }
        }
        if (!backendBundled || !runtimeSupportsGpuOffload) {
            return GpuGuardDecision(
                state = GpuGuardState.BACKEND_NOT_BUNDLED,
                allowed = false,
                reason = "GPU LLM offload is not compiled into this build (ggml-vulkan backend absent).",
            )
        }
        if (!userOptIn) {
            return GpuGuardDecision(
                state = GpuGuardState.DISABLED_BY_USER,
                allowed = false,
                reason = "GPU offload is experimental and currently disabled by user setting.",
            )
        }
        return GpuGuardDecision(
            state = GpuGuardState.ALLOWED,
            allowed = true,
            reason = "GPU offload allowed: backend bundled, runtime supports offload, no crash latch.",
        )
    }

    /** Call immediately before the first GPU-offload model load in this process. */
    fun onAttemptStarted(reason: String = "gpu-offload-model-load") {
        val now = clockMillis()
        store.writeMarker(GpuLatchCodec.encode(GpuLatchCodec.STATE_IN_FLIGHT, now, reason))
        store.appendHistory(GpuLatchHistory.encode(now, EVENT_ATTEMPT_STARTED, reason))
    }

    /** Call after the model loaded AND the first token was produced on the GPU path. */
    fun onSessionHealthy() {
        store.clearMarker()
        store.appendHistory(GpuLatchHistory.encode(clockMillis(), EVENT_SESSION_HEALTHY, "latch cleared"))
    }

    /** Call on any hard GPU failure (driver error, validation mismatch, abort code). */
    fun onAttemptFailed(reason: String) {
        val now = clockMillis()
        store.writeMarker(GpuLatchCodec.encode(GpuLatchCodec.STATE_FAILED, now, reason))
        store.appendHistory(GpuLatchHistory.encode(now, EVENT_ATTEMPT_FAILED, reason))
    }

    /** Explicit user action: clear the latch and allow another attempt. */
    fun resetLatch() {
        store.clearMarker()
        store.appendHistory(GpuLatchHistory.encode(clockMillis(), EVENT_LATCH_RESET, "reset by user"))
    }

    fun currentMarker(): String? = store.readMarker()

    /** Oldest-first latch events, exported as `ai_platform.gpu_latch_history`. */
    fun history(): List<String> = store.readHistory().takeLast(MAX_HISTORY_ENTRIES)
}
