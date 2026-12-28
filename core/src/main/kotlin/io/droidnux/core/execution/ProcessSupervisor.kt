package io.droidnux.core.execution

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.SystemClock
import io.droidnux.core.terminal.AnsiTerminalBuffer
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class ManagedSessionSnapshot(
    val sessionId: String,
    val title: String,
    val engineId: String,
    val isolationLevel: IsolationLevel,
    val state: ProcessState,
    val pid: Int,
    val rows: Int,
    val cols: Int,
    val workingDirectory: String,
    val startedAtEpochMillis: Long,
    val finishedAtEpochMillis: Long? = null,
    val exitCode: Int? = null,
    val signal: Int? = null,
    val errorMessage: String? = null,
    val terminalText: String = "",
    val commandHistory: List<String> = emptyList(),
    val bufferRevision: Long = 0L,
    /**
     * Owner request: "Close All must really close everything, except the tabs I locked."
     * A locked tab survives [ProcessSupervisor.closeAll] and is skipped by the stop-all path.
     */
    val locked: Boolean = false,
)

/**
 * Pure-JVM process/session supervisor enforcing:
 * - Bounded concurrent sessions (default 8)
 * - Centralized CommandPolicy checks (env allow-list, cwd confinement, blocked launchers)
 * - Output streaming into per-session AnsiTerminalBuffer (bounded scrollback)
 * - Timeout enforcement, SIGINT/SIGTERM/SIGKILL signals, stop-all cleanup
 * - Honest lifecycle termination state (never pretends killed processes survived process death)
 */
class ProcessSupervisor(
    private val workspaceRoot: Path,
    engines: List<ExecutionEngine>,
    private val allowedExecutablesProvider: (engineId: String) -> Set<String>? = { null },
    private val maxConcurrentSessions: Int = DEFAULT_MAX_SESSIONS,
    private val maxScrollbackLines: Int = DEFAULT_SCROLLBACK_LINES,
    private val maxHistoryEntries: Int = DEFAULT_MAX_HISTORY,
    private val clock: Clock = SystemClock,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val onEvent: (level: String, tag: String, message: String, errorCode: String?) -> Unit = { _, _, _, _ -> },
    private val onAudit: (action: String, outcome: String, detail: String) -> Unit = { _, _, _ -> },
) {
    private val engineMap: Map<String, ExecutionEngine> = engines.associateBy { it.descriptor.id }
    private val stateMutex = Mutex()
    private val sessionsMap = LinkedHashMap<String, SessionRuntime>()
    private val pendingStarts = mutableSetOf<String>()
    private var lifecycleEpoch: Long = 0L
    private val buffersMap = ConcurrentHashMap<String, AnsiTerminalBuffer>()
    private val activeHandles = ConcurrentHashMap<String, RunningProcessHandle>()

    private val _sessions = MutableStateFlow<List<ManagedSessionSnapshot>>(emptyList())
    val sessions: StateFlow<List<ManagedSessionSnapshot>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private class SessionRuntime(
        val sessionId: String,
        var title: String,
        val engineId: String,
        val isolationLevel: IsolationLevel,
        val workingDirectory: String,
        val startedAtEpochMillis: Long,
        var state: ProcessState,
        var pid: Int,
        var dimensions: PtyDimensions,
        var finishedAtEpochMillis: Long? = null,
        var exitCode: Int? = null,
        var signal: Int? = null,
        var errorMessage: String? = null,
        val buffer: AnsiTerminalBuffer,
        val history: ArrayDeque<String> = ArrayDeque(),
        var bufferRevision: Long = 0L,
        var outputJob: Job? = null,
        var completionJob: Job? = null,
        var timeoutJob: Job? = null,
        var locked: Boolean = false,
    )

    fun listEngines(): List<ExecutionEngineDescriptor> =
        engineMap.values.map { it.descriptor }

    fun getTerminalBuffer(sessionId: String): AnsiTerminalBuffer? =
        buffersMap[sessionId]

    suspend fun selectSession(sessionId: String) {
        stateMutex.withLock {
            if (sessionsMap.containsKey(sessionId)) {
                _activeSessionId.value = sessionId
            }
        }
    }

    suspend fun startSession(
        title: String,
        executable: String,
        args: List<String> = emptyList(),
        workingDirectory: Path,
        environment: Map<String, String> = emptyMap(),
        dimensions: PtyDimensions = PtyDimensions(),
        timeoutMillis: Long? = null,
        engineId: String = ProcessSpec.DEFAULT_L0_ENGINE_ID,
    ): AppResult<String> {
        val engine = engineMap[engineId]
            ?: return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                    message = "Execution engine not registered: $engineId",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "process-supervisor",
                ),
            )

        val probe = engine.probeAvailability()
        if (probe.availability != EngineAvailability.AVAILABLE) {
            onAudit("session.start", "DENIED", "engine=$engineId status=${probe.availability}")
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                    message = "${probe.displayName} is ${probe.availability}: ${probe.detail}",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "process-supervisor",
                ),
            )
        }

        val sessionId = UUID.randomUUID().toString().replace("-", "").take(12)
        val rawSpec = ProcessSpec(
            sessionId = sessionId,
            label = title,
            executable = executable,
            args = args,
            workingDirectory = workingDirectory,
            environment = environment,
            dimensions = dimensions,
            timeoutMillis = timeoutMillis,
            engineId = engineId,
        )

        val validated = when (
            val check = CommandPolicy.validateAndSanitize(
                spec = rawSpec,
                workspaceRoot = workspaceRoot,
                allowedExecutables = allowedExecutablesProvider(engineId),
            )
        ) {
            is AppResult.Success -> check.value
            is AppResult.Failure -> {
                onAudit("session.start", "DENIED", "reason=${check.error.message}")
                onEvent("WARN", "supervisor", "Policy denied session start: ${check.error.message}", check.error.code.name)
                return check
            }
        }

        val startEpoch = stateMutex.withLock {
            val runningCount = sessionsMap.values.count {
                it.state == ProcessState.STARTING || it.state == ProcessState.RUNNING
            }
            if (runningCount + pendingStarts.size >= maxConcurrentSessions) {
                onAudit("session.start", "DENIED", "limit=$maxConcurrentSessions")
                return AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.EXECUTION_LIMIT_REACHED,
                        message = "Maximum concurrent sessions ($maxConcurrentSessions) reached.",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "process-supervisor",
                    ),
                )
            }
            // Hold a capacity slot for the entire blocking spawn operation. Without this,
            // concurrent callers can all pass the count check before any session is registered.
            pendingStarts += sessionId
            lifecycleEpoch
        }

        var handle: RunningProcessHandle? = null
        var runtime: SessionRuntime? = null
        try {
            val spawned = engine.spawn(validated)
            when (spawned) {
                is AppResult.Success -> handle = spawned.value
                is AppResult.Failure -> {
                    // Some engines convert a cancellation into an AppResult.Failure. Do not
                    // acknowledge that failure as a normal spawn result while the caller is cancelled.
                    currentCoroutineContext().ensureActive()
                    onEvent("ERROR", "supervisor", "Failed to spawn session: ${spawned.error.message}", spawned.error.code.name)
                    onAudit("session.start", "FAILED", "engine=$engineId error=${spawned.error.code}")
                    return spawned
                }
            }
            currentCoroutineContext().ensureActive()
            val startedHandle = handle!!
            val now = clock.nowEpochMillis()
            val newRuntime = SessionRuntime(
                sessionId = sessionId,
                title = title.ifBlank { "Shell" }.take(32),
                engineId = engineId,
                isolationLevel = engine.descriptor.isolationLevel,
                workingDirectory = validated.workingDirectory.toString(),
                startedAtEpochMillis = now,
                state = ProcessState.RUNNING,
                pid = startedHandle.pid,
                dimensions = validated.dimensions,
                buffer = AnsiTerminalBuffer(
                    rows = validated.dimensions.rows,
                    cols = validated.dimensions.cols,
                    maxScrollbackLines = maxScrollbackLines,
                ),
            )

            runtime = newRuntime
            val registered = stateMutex.withLock {
                if (lifecycleEpoch != startEpoch) {
                    false
                } else {
                    activeHandles[sessionId] = startedHandle
                    sessionsMap[sessionId] = newRuntime
                    buffersMap[sessionId] = newRuntime.buffer
                    _activeSessionId.value = sessionId
                    // Attach collectors lazily while holding the lifecycle lock. A stop/close-all
                    // can then drain and cancel these jobs before they ever start, rather than
                    // leaving a newly registered session with post-close collectors.
                    newRuntime.outputJob = scope.launch(start = CoroutineStart.LAZY) {
                        startedHandle.output.collect { chunk ->
                            stateMutex.withLock {
                                newRuntime.buffer.appendBytes(chunk)
                                newRuntime.bufferRevision += 1L
                                publishLocked()
                            }
                        }
                    }
                    newRuntime.completionJob = scope.launch(start = CoroutineStart.LAZY) {
                        startedHandle.completion.collect { result ->
                            finishSessionLocked(sessionId, result)
                        }
                    }
                    val timeoutMs = validated.timeoutMillis
                    if (timeoutMs != null) {
                        newRuntime.timeoutJob = scope.launch(start = CoroutineStart.LAZY) {
                            delay(timeoutMs)
                            val stillActive = activeHandles[sessionId] ?: return@launch
                            onEvent("WARN", "supervisor", "Session $sessionId hit timeout (${timeoutMs}ms)", ErrorCode.EXECUTION_TIMEOUT.name)
                            stillActive.sendSignal(ProcessSignal.SIGKILL)
                            finishSessionLocked(
                                sessionId,
                                ExecutionResult(
                                    sessionId = sessionId,
                                    state = ProcessState.TIMED_OUT,
                                    signal = ProcessSignal.SIGKILL.posixNumber,
                                    startedAtEpochMillis = newRuntime.startedAtEpochMillis,
                                    finishedAtEpochMillis = clock.nowEpochMillis(),
                                    elapsedMillis = (clock.nowEpochMillis() - newRuntime.startedAtEpochMillis).coerceAtLeast(0L),
                                    errorCode = ErrorCode.EXECUTION_TIMEOUT,
                                    errorMessage = "Timed out after ${timeoutMs}ms",
                                ),
                            )
                        }
                    }
                    publishLocked()
                    // The registered session now supplies the capacity slot; do not count this
                    // start once as both a running session and a pending reservation.
                    pendingStarts -= sessionId
                    true
                }
            }
            if (!registered) {
                // The epoch check and registration are atomic with respect to stop/close-all.
                // A stale spawn therefore can never register after that operation linearized.
                closeFailedStartHandle(startedHandle)
                return AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.TASK_CANCELLED,
                        message = "Session start was cancelled by stop/close-all",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "process-supervisor",
                    ),
                )
            }

            // Do not acknowledge a start if a lifecycle operation won after registration but
            // before collector attachment became visible to callers.
            val stillCurrent = stateMutex.withLock {
                lifecycleEpoch == startEpoch && sessionsMap[sessionId] === newRuntime
            }
            if (!stillCurrent) {
                withContext(NonCancellable) {
                    cancelSessionJobs(newRuntime)
                    closeFailedStartHandle(startedHandle)
                }
                return AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.TASK_CANCELLED,
                        message = "Session start was cancelled by stop/close-all",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "process-supervisor",
                    ),
                )
            }
            newRuntime.outputJob!!.start()
            newRuntime.completionJob!!.start()
            newRuntime.timeoutJob?.start()

            val settled = stateMutex.withLock {
                lifecycleEpoch == startEpoch && sessionsMap[sessionId] === newRuntime
            }
            if (!settled) {
                withContext(NonCancellable) {
                    cancelSessionJobs(newRuntime)
                    closeFailedStartHandle(startedHandle)
                }
                return AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.TASK_CANCELLED,
                        message = "Session start was cancelled by stop/close-all",
                        severity = ErrorSeverity.WARNING,
                        subsystem = "process-supervisor",
                    ),
                )
            }
        } catch (t: Throwable) {
            // A failure after publication must roll back the session too: publishLocked() can
            // throw after mutating the maps (for example, an observer failure). Never leave a
            // live handle registered with an incomplete start.
            withContext(NonCancellable) {
                runtime?.let { cancelSessionJobs(it) }
                stateMutex.withLock {
                    sessionsMap.remove(sessionId)
                    activeHandles.remove(sessionId)
                    buffersMap.remove(sessionId)
                    pendingStarts -= sessionId
                    if (_activeSessionId.value == sessionId) {
                        _activeSessionId.value = sessionsMap.keys.lastOrNull()
                    }
                    runCatching { publishLocked() }
                }
                closeFailedStartHandle(handle)
            }
            throw t
        } finally {
            withContext(NonCancellable) {
                stateMutex.withLock { pendingStarts -= sessionId }
            }
        }

        val registeredHandle = handle!!
        onEvent("INFO", "supervisor", "Started session=$sessionId engine=$engineId pid=${registeredHandle.pid}", null)
        onAudit("session.start", "ALLOWED", "session=$sessionId engine=$engineId")
        return AppResult.Success(sessionId)
    }

    suspend fun writeCommandLine(sessionId: String, line: String): AppResult<Unit> {
        val trimmed = line.trimEnd('\r', '\n')
        if (trimmed.isNotEmpty()) {
            stateMutex.withLock {
                val rt = sessionsMap[sessionId] ?: return@withLock
                if (rt.history.lastOrNull() != trimmed) {
                    rt.history.addLast(trimmed)
                    while (rt.history.size > maxHistoryEntries) {
                        rt.history.removeFirst()
                    }
                    publishLocked()
                }
            }
        }
        return writeRawInput(sessionId, (trimmed + "\n").toByteArray(Charsets.UTF_8))
    }

    suspend fun writeRawInput(sessionId: String, bytes: ByteArray): AppResult<Unit> {
        val handle = activeHandles[sessionId]
            ?: return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                    message = "Session $sessionId is not running.",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "process-supervisor",
                ),
            )
        return handle.writeInput(bytes)
    }

    suspend fun resizeSession(sessionId: String, dimensions: PtyDimensions): AppResult<Unit> {
        stateMutex.withLock {
            val rt = sessionsMap[sessionId] ?: return@withLock
            if (rt.dimensions == dimensions) return AppResult.Success(Unit)
            rt.dimensions = dimensions
            rt.buffer.resize(dimensions.rows, dimensions.cols)
            rt.bufferRevision += 1L
            publishLocked()
        }
        val handle = activeHandles[sessionId] ?: return AppResult.Success(Unit)
        return handle.resize(dimensions)
    }

    suspend fun sendSignal(sessionId: String, signal: ProcessSignal): AppResult<Unit> {
        val handle = activeHandles[sessionId]
            ?: return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                    message = "Session $sessionId is not running.",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "process-supervisor",
                ),
            )
        onAudit("session.signal", "ALLOWED", "session=$sessionId signal=${signal.name}")
        return handle.sendSignal(signal)
    }

    suspend fun clearBuffer(sessionId: String) {
        stateMutex.withLock {
            val rt = sessionsMap[sessionId] ?: return@withLock
            rt.buffer.clearAll()
            rt.bufferRevision += 1L
            publishLocked()
        }
    }

    /**
     * Renames a tab. The owner asked for renamable tabs: "Shell 3" tells you nothing once four shells are
     * open, and a name is also what the diagnostics export shows.
     *
     * @return true when a session with [sessionId] existed and the name changed.
     */
    suspend fun renameSession(sessionId: String, title: String): Boolean {
        val clean = title.trim().replace('\n', ' ').take(MAX_TITLE_LENGTH)
        if (clean.isEmpty()) return false
        var renamed = false
        stateMutex.withLock {
            val rt = sessionsMap[sessionId] ?: return@withLock
            if (rt.title == clean) return@withLock
            rt.title = clean
            renamed = true
            publishLocked()
        }
        if (renamed) {
            onEvent("INFO", "supervisor", "Renamed session=$sessionId title=$clean", null)
            onAudit("session.rename", "ALLOWED", "session=$sessionId; title=$clean")
        }
        return renamed
    }

    /**
     * Moves a tab [delta] positions left (`-1`) or right (`+1`) inside the strip.
     *
     * A drag gesture is nice, but a deterministic move is what makes the order survive recomposition and
     * what an automated test can assert. Returns false when the move would leave the list.
     */
    suspend fun moveSession(sessionId: String, delta: Int): Boolean {
        if (delta == 0) return false
        var moved = false
        stateMutex.withLock {
            val order = sessionsMap.keys.toMutableList()
            val from = order.indexOf(sessionId)
            if (from < 0) return@withLock
            val to = (from + delta).coerceIn(0, order.size - 1)
            if (to == from) return@withLock
            order.removeAt(from)
            order.add(to, sessionId)
            val reordered = order.mapNotNull { id -> sessionsMap[id]?.let { id to it } }
            sessionsMap.clear()
            reordered.forEach { (id, rt) -> sessionsMap[id] = rt }
            moved = true
            publishLocked()
        }
        if (moved) {
            onEvent("INFO", "supervisor", "Moved session=$sessionId delta=$delta", null)
            onAudit("session.reorder", "ALLOWED", "session=$sessionId; delta=$delta")
        }
        return moved
    }

    /**
     * Moves a tab to an absolute [targetIndex] (drag-and-drop reorder).
     *
     * [moveSession] only steps one position at a time, which cannot express a drag that crosses three
     * tabs. Index is clamped, so a drag past the ends is a no-op instead of an exception.
     */
    suspend fun reorderSessionTo(sessionId: String, targetIndex: Int): Boolean {
        var moved = false
        var appliedTo = -1
        stateMutex.withLock {
            val order = sessionsMap.keys.toMutableList()
            val from = order.indexOf(sessionId)
            if (from < 0) return@withLock
            val to = targetIndex.coerceIn(0, order.size - 1)
            if (to == from) return@withLock
            order.removeAt(from)
            order.add(to, sessionId)
            val reordered = order.mapNotNull { id -> sessionsMap[id]?.let { id to it } }
            sessionsMap.clear()
            reordered.forEach { (id, rt) -> sessionsMap[id] = rt }
            moved = true
            appliedTo = to
            publishLocked()
        }
        if (moved) {
            onEvent("INFO", "supervisor", "Reordered session=$sessionId to index=$appliedTo", null)
            onAudit("session.reorder", "ALLOWED", "session=$sessionId; index=$appliedTo")
        }
        return moved
    }

    /**
     * Locks or unlocks a tab. A locked tab survives Close All / Stop All; unlocking is the only way to
     * make it closeable again.
     *
     * @return true when the session existed and the flag changed.
     */
    suspend fun setSessionLocked(sessionId: String, locked: Boolean): Boolean {
        var changed = false
        stateMutex.withLock {
            val rt = sessionsMap[sessionId] ?: return@withLock
            if (rt.locked == locked) return@withLock
            rt.locked = locked
            changed = true
            publishLocked()
        }
        if (changed) {
            onEvent("INFO", "supervisor", "Session=$sessionId locked=$locked", null)
            onAudit("session.lock", "ALLOWED", "session=$sessionId; locked=$locked")
        }
        return changed
    }

    /** IDs currently locked, so a caller can warn before a destructive action. */
    suspend fun lockedSessionIds(): List<String> = stateMutex.withLock {
        sessionsMap.values.filter { it.locked }.map { it.sessionId }
    }

    suspend fun closeSession(sessionId: String) = withContext(NonCancellable) {
        val handle = activeHandles.remove(sessionId)
        buffersMap.remove(sessionId)
        if (handle != null) {
            runCatching { handle.sendSignal(ProcessSignal.SIGTERM) }
            runCatching { handle.close() }
        }
        var closedPriorState: ProcessState? = null
        stateMutex.withLock {
            val rt = sessionsMap.remove(sessionId)
            closedPriorState = rt?.state
            rt?.timeoutJob?.cancel()
            rt?.outputJob?.cancel()
            rt?.completionJob?.cancel()
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = sessionsMap.keys.lastOrNull()
            }
            publishLocked()
        }
        closedPriorState?.let { prior ->
            onEvent("INFO", "supervisor", "Closed session=$sessionId priorState=${prior.name}", null)
        }
        onAudit("session.close", "ALLOWED", "session=$sessionId")
    }

    /**
     * [stopAll] that leaves [keep] sessions running. Close All uses it for locked tabs; the plain
     * stop-all path still stops everything, so the "Stop All" button keeps its old meaning.
     */
    suspend fun stopAllExcept(
        keep: Set<String>,
        reason: ProcessState = ProcessState.TERMINATED_BY_LIFECYCLE,
        trigger: String = "lifecycle",
    ) {
        if (keep.isEmpty()) {
            stopAll(reason = reason, trigger = trigger)
            return
        }
        // Invalidate pending starts and drain the targets in the same critical section. A start
        // that registers afterward captures the new epoch and is not in this stop operation.
        // Cleanup is non-cancellable so cancellation cannot strand the remaining handles.
        withContext(NonCancellable) {
            val entries = drainActiveHandles(keep)
            stopEntries(entries, reason, trigger)
            onEvent(
                "INFO",
                "supervisor",
                "Stopped ${entries.size} session(s), kept ${keep.size} locked reason=$reason trigger=$trigger",
                null,
            )
        }
    }

    suspend fun stopAll(
        reason: ProcessState = ProcessState.TERMINATED_BY_LIFECYCLE,
        trigger: String = "lifecycle",
    ) {
        withContext(NonCancellable) {
            val entries = drainActiveHandles(emptySet())
            stopEntries(entries, reason, trigger)
            onEvent("INFO", "supervisor", "Stopped ${entries.size} active session(s) reason=$reason trigger=$trigger", null)
        }
    }

    /**
     * Stop every session **and** remove it from the tab list.
     *
     * `stopAll()` only terminates the processes: the finished snapshots stay in [sessions], so the
     * terminal screen kept showing one tab per killed shell. The owner pressed "close all", the
     * terminal pane went away and the tabs stayed behind, which is what this method fixes.
     */
    suspend fun closeAll(
        reason: ProcessState = ProcessState.TERMINATED_BY_LIFECYCLE,
        trigger: String = "user_close_all",
        keepLocked: Boolean = true,
    ) {
        withContext(NonCancellable) {
            // Locked tabs are never signalled and never removed. Capture locked IDs, process handles,
            // and tab IDs under one epoch change so a concurrent new tab is not accidentally closed by
            // this operation. Pending starts from the old epoch are still invalidated.
            val (entries, remaining) = stateMutex.withLock {
                lifecycleEpoch += 1
                val lockedIds = if (keepLocked) {
                    sessionsMap.values.filter { it.locked }.map { it.sessionId }.toSet()
                } else {
                    emptySet()
                }
                val drained = activeHandles.entries
                    .filter { it.key !in lockedIds }
                    .map { it.key to it.value }
                drained.forEach { activeHandles.remove(it.first) }
                drained to sessionsMap.keys.filter { it !in lockedIds }.toList()
            }
            stopEntries(entries, reason, trigger)
            for (id in remaining) {
                closeSession(id)
            }
            // Prefer a surviving tab; a concurrent new start may also be selected.
            _activeSessionId.value = stateMutex.withLock {
                sessionsMap.keys.lastOrNull()
            }
            onEvent(
                "INFO",
                "supervisor",
                "Closed ${remaining.size} session tab(s) trigger=$trigger",
                null,
            )
        }
    }

    /** Atomically invalidates old starts and removes the handles targeted by a stop operation. */
    private suspend fun drainActiveHandles(
        keep: Set<String>,
    ): List<Pair<String, RunningProcessHandle>> = stateMutex.withLock {
        lifecycleEpoch += 1
        val entries = activeHandles.entries
            .filter { it.key !in keep }
            .map { it.key to it.value }
        entries.forEach { activeHandles.remove(it.first) }
        entries
    }

    private suspend fun stopEntries(
        entries: List<Pair<String, RunningProcessHandle>>,
        reason: ProcessState,
        trigger: String,
    ) {
        for ((id, handle) in entries) {
            runCatching { handle.sendSignal(ProcessSignal.SIGKILL) }
            runCatching { handle.close() }
            val started = stateMutex.withLock { sessionsMap[id]?.startedAtEpochMillis } ?: clock.nowEpochMillis()
            val finished = clock.nowEpochMillis()
            finishSessionLocked(
                id,
                ExecutionResult(
                    sessionId = id,
                    state = reason,
                    signal = ProcessSignal.SIGKILL.posixNumber,
                    startedAtEpochMillis = started,
                    finishedAtEpochMillis = finished,
                    elapsedMillis = (finished - started).coerceAtLeast(0L),
                    errorMessage = "Stopped: ${reason.name} (trigger=$trigger)",
                ),
            )
        }
    }

    private fun cancelSessionJobs(runtime: SessionRuntime) {
        runtime.outputJob?.cancel()
        runtime.completionJob?.cancel()
        runtime.timeoutJob?.cancel()
    }

    /** Best-effort child cleanup for a spawn whose start cannot be published. */
    private suspend fun closeFailedStartHandle(handle: RunningProcessHandle?) {
        if (handle == null) return
        withContext(NonCancellable) {
            runCatching { handle.sendSignal(ProcessSignal.SIGKILL) }
            runCatching { handle.close() }
        }
    }

    private suspend fun finishSessionLocked(sessionId: String, result: ExecutionResult) {
        val handle = activeHandles.remove(sessionId)
        val currentJob = currentCoroutineContext()[Job]
        stateMutex.withLock {
            val rt = sessionsMap[sessionId] ?: return@withLock
            rt.outputJob?.cancel()
            rt.timeoutJob?.cancel()
            // A completion collector must not cancel itself while it is delivering the result;
            // lifecycle/timeout callers cancel it explicitly instead.
            if (rt.completionJob != currentJob) rt.completionJob?.cancel()
            if (rt.state != ProcessState.RUNNING && rt.state != ProcessState.STARTING) return@withLock
            rt.state = result.state
            rt.finishedAtEpochMillis = result.finishedAtEpochMillis
            rt.exitCode = result.exitCode
            rt.signal = result.signal
            rt.errorMessage = result.errorMessage
            publishLocked()
        }
        withContext(NonCancellable) {
            runCatching { handle?.close() }
        }
        onEvent(
            if (result.state == ProcessState.EXITED && (result.exitCode ?: 0) == 0) "INFO" else "WARN",
            "supervisor",
            "Session $sessionId ended state=${result.state} exit=${result.exitCode} sig=${result.signal}",
            result.errorCode?.name,
        )
    }

    private fun publishLocked() {
        _sessions.value = sessionsMap.values.map { rt ->
            ManagedSessionSnapshot(
                sessionId = rt.sessionId,
                title = rt.title,
                engineId = rt.engineId,
                isolationLevel = rt.isolationLevel,
                state = rt.state,
                pid = rt.pid,
                rows = rt.dimensions.rows,
                cols = rt.dimensions.cols,
                workingDirectory = rt.workingDirectory,
                startedAtEpochMillis = rt.startedAtEpochMillis,
                finishedAtEpochMillis = rt.finishedAtEpochMillis,
                exitCode = rt.exitCode,
                signal = rt.signal,
                errorMessage = rt.errorMessage,
                terminalText = rt.buffer.toPlainText(),
                commandHistory = rt.history.toList(),
                bufferRevision = rt.bufferRevision,
                locked = rt.locked,
            )
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 40
        const val DEFAULT_MAX_SESSIONS = 8
        const val DEFAULT_SCROLLBACK_LINES = 1000
        const val DEFAULT_MAX_HISTORY = 100
    }
}
