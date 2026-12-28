package io.droidnux.app.platform.execution

import android.os.ParcelFileDescriptor
import io.droidnux.app.platform.pty.NativePtyHandle
import io.droidnux.app.platform.pty.PtyBridge
import io.droidnux.core.execution.EngineAvailability
import io.droidnux.core.execution.EngineTier
import io.droidnux.core.execution.ExecutionEngine
import io.droidnux.core.execution.ExecutionEngineDescriptor
import io.droidnux.core.execution.ExecutionResult
import io.droidnux.core.execution.IsolationLevel
import io.droidnux.core.execution.ProcessSignal
import io.droidnux.core.execution.ProcessSpec
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.execution.PtyDimensions
import io.droidnux.core.execution.RunningProcessHandle
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.SystemClock
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Standalone L0 Android-native Bionic execution engine using DroidNux's own JNI PTY bridge.
 * Requires zero Termux, PRoot, root, Shizuku, or INTERNET dependency.
 * Isolation is strictly the Android app UID + SELinux sandbox (never claimed as VM/root).
 */
class BionicExecutionEngine(
    private val ptyBridge: PtyBridge,
    private val clock: Clock = SystemClock,
    private val shellPath: String = DEFAULT_SHELL_PATH,
) : ExecutionEngine {

    override val descriptor: ExecutionEngineDescriptor
        get() {
            val shellExists = File(shellPath).let { it.exists() && it.canExecute() }
            val ready = ptyBridge.isNativeLibraryLoaded && shellExists
            return ExecutionEngineDescriptor(
                id = ProcessSpec.DEFAULT_L0_ENGINE_ID,
                displayName = "Android Native Bionic Shell (L0)",
                tier = EngineTier.L0_BIONIC,
                isolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
                availability = if (ready) EngineAvailability.AVAILABLE else EngineAvailability.UNAVAILABLE,
                license = "Apache-2.0 (DroidNux JNI PTY)",
                sourceRef = "app/src/main/cpp/pty_core.c",
                pinnedCommit = "builtin-m2",
                detail = when {
                    !ptyBridge.isNativeLibraryLoaded ->
                        "Native PTY library unavailable: ${ptyBridge.loadError ?: "not loaded"}."
                    !shellExists ->
                        "System shell not executable at $shellPath."
                    else ->
                        "Ready via libdroidnux_pty.so (runtime OS page size ${ptyBridge.pageSizeBytes()} B) spawning $shellPath."
                },
                limitations = "Bionic userspace only (no glibc/GNU packages). Runs strictly inside the Android app sandbox under SELinux/seccomp.",
            )
        }

    override suspend fun probeAvailability(): ExecutionEngineDescriptor = descriptor

    override suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle> {
        val current = descriptor
        if (current.availability != EngineAvailability.AVAILABLE) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                    message = current.detail,
                    severity = ErrorSeverity.ERROR,
                    subsystem = "bionic-engine",
                ),
            )
        }

        val argv = buildList {
            add(spec.executable)
            addAll(spec.args)
        }.toTypedArray()

        val envp = spec.environment.entries.map { (k, v) -> "$k=$v" }.toTypedArray()
        val startedAt = clock.nowEpochMillis()

        var spawnedHandle: NativePtyHandle? = null
        try {
            // Let a blocking native spawn finish so the returned fd/child can be cleaned up if
            // cancellation arrived while JNI was running. Cancellation is re-checked below.
            withContext(NonCancellable + Dispatchers.IO) {
                spawnedHandle = ptyBridge.spawn(
                    executable = spec.executable,
                    argv = argv,
                    envp = envp,
                    cwd = spec.workingDirectory.toString(),
                    rows = spec.dimensions.rows,
                    cols = spec.dimensions.cols,
                )
            }
        } catch (t: Throwable) {
            spawnedHandle?.let { cleanupFailedSpawn(it) }
            if (t is CancellationException) throw t
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_SPAWN_FAILED,
                    message = "Failed to spawn PTY process: ${t.message ?: t::class.simpleName}",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "bionic-engine",
                ),
            )
        }
        val handle = spawnedHandle ?: return AppResult.Failure(
            DroidNuxError(
                code = ErrorCode.EXECUTION_SPAWN_FAILED,
                message = "Native PTY spawn returned no handle",
                severity = ErrorSeverity.ERROR,
                subsystem = "bionic-engine",
            ),
        )
        try {
            currentCoroutineContext().ensureActive()
        } catch (t: Throwable) {
            cleanupFailedSpawn(handle)
            throw t
        }

        val pfd = try {
            ParcelFileDescriptor.adoptFd(handle.masterFd)
        } catch (t: Throwable) {
            cleanupFailedSpawn(handle)
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_SPAWN_FAILED,
                    message = "Failed to adopt PTY master descriptor: ${t.message}",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "bionic-engine",
                ),
            )
        }

        val runningHandle = try {
            NativePtyRunningHandle(
                sessionId = spec.sessionId,
                engineId = current.id,
                pid = handle.pid,
                pfd = pfd,
                ptyBridge = ptyBridge,
                startedAtEpochMillis = startedAt,
                clock = clock,
            )
        } catch (t: Throwable) {
            // adoptFd transferred descriptor ownership to pfd. Close through pfd here, not through
            // closeMaster as well, or a later fd reuse could be closed accidentally.
            cleanupFailedSpawn(handle, pfd)
            if (t is CancellationException) throw t
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.EXECUTION_SPAWN_FAILED,
                    message = "Failed to initialize PTY handle: ${t.message ?: t::class.simpleName}",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "bionic-engine",
                ),
            )
        }
        return AppResult.Success(runningHandle)
    }

    /** Best-effort ownership cleanup when no RunningProcessHandle can be returned to the supervisor. */
    private suspend fun cleanupFailedSpawn(
        handle: NativePtyHandle,
        adoptedDescriptor: ParcelFileDescriptor? = null,
    ) {
        withContext(NonCancellable + Dispatchers.IO) {
            runCatching { ptyBridge.signal(handle.pid, ProcessSignal.SIGKILL.posixNumber) }
            if (adoptedDescriptor != null) {
                runCatching { adoptedDescriptor.close() }
            } else {
                runCatching { ptyBridge.closeMaster(handle.masterFd) }
            }
            for (attempt in 0 until 5) {
                val wr = runCatching { ptyBridge.waitProcess(handle.pid, nonBlocking = true) }.getOrNull()
                    ?: break
                if (wr.rc != 0 || wr.exited) break
                delay(10L)
            }
        }
    }

    private class NativePtyRunningHandle(
        override val sessionId: String,
        override val engineId: String,
        override val pid: Int,
        private val pfd: ParcelFileDescriptor,
        private val ptyBridge: PtyBridge,
        private val startedAtEpochMillis: Long,
        private val clock: Clock,
    ) : RunningProcessHandle {

        private val closed = AtomicBoolean(false)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // The native reader starts before the supervisor attaches its collector. Retain a bounded
        // tail so output produced during spawn/registration is not silently lost.
        private val _output = MutableSharedFlow<ByteArray>(replay = 64, extraBufferCapacity = 64)
        private val _completion = MutableSharedFlow<ExecutionResult>(replay = 1, extraBufferCapacity = 2)
        private val outputStream = FileOutputStream(pfd.fileDescriptor)
        private val inputStream = FileInputStream(pfd.fileDescriptor)
        private val readerJob: Job
        private val waiterJob: Job

        override val output: Flow<ByteArray> = _output.asSharedFlow()
        override val completion: Flow<ExecutionResult> = _completion.asSharedFlow()

        init {
            readerJob = scope.launch {
                val buf = ByteArray(4096)
                while (!closed.get()) {
                    val read = try {
                        inputStream.read(buf)
                    } catch (_: IOException) {
                        -1
                    }
                    if (read <= 0) break
                    _output.emit(buf.copyOf(read))
                }
            }

            waiterJob = scope.launch {
                while (!closed.get()) {
                    val wr = try {
                        ptyBridge.waitProcess(pid, nonBlocking = true)
                    } catch (t: Throwable) {
                        if (t is CancellationException) throw t
                        val now = clock.nowEpochMillis()
                        _completion.emit(
                            ExecutionResult(
                                sessionId = sessionId,
                                state = ProcessState.FAILED,
                                errorCode = ErrorCode.TASK_EXECUTION_FAILED,
                                errorMessage = "PTY wait failed; process state is unknown",
                                startedAtEpochMillis = startedAtEpochMillis,
                                finishedAtEpochMillis = now,
                                elapsedMillis = (now - startedAtEpochMillis).coerceAtLeast(0L),
                            ),
                        )
                        break
                    }
                    if (wr.rc != 0) {
                        val now = clock.nowEpochMillis()
                        _completion.emit(
                            ExecutionResult(
                                sessionId = sessionId,
                                state = ProcessState.FAILED,
                                errorCode = ErrorCode.TASK_EXECUTION_FAILED,
                                errorMessage = "PTY wait failed (rc=${wr.rc}); process state is unknown",
                                startedAtEpochMillis = startedAtEpochMillis,
                                finishedAtEpochMillis = now,
                                elapsedMillis = (now - startedAtEpochMillis).coerceAtLeast(0L),
                            ),
                        )
                        break
                    }
                    if (wr.exited) {
                        val now = clock.nowEpochMillis()
                        val state = if (wr.termSignal > 0) ProcessState.TERMINATED_BY_SIGNAL else ProcessState.EXITED
                        _completion.emit(
                            ExecutionResult(
                                sessionId = sessionId,
                                state = state,
                                exitCode = if (wr.termSignal > 0) null else wr.exitCode,
                                signal = if (wr.termSignal > 0) wr.termSignal else null,
                                startedAtEpochMillis = startedAtEpochMillis,
                                finishedAtEpochMillis = now,
                                elapsedMillis = (now - startedAtEpochMillis).coerceAtLeast(0L),
                            ),
                        )
                        break
                    }
                    delay(80L)
                }
            }
        }

        override suspend fun writeInput(bytes: ByteArray): AppResult<Unit> {
            if (closed.get()) {
                return AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
                        message = "PTY session already closed.",
                        subsystem = "bionic-engine",
                    ),
                )
            }
            return withContext(Dispatchers.IO) {
                try {
                    outputStream.write(bytes)
                    outputStream.flush()
                    AppResult.Success(Unit)
                } catch (e: IOException) {
                    AppResult.Failure(
                        DroidNuxError(
                            code = ErrorCode.WORKSPACE_IO_ERROR,
                            message = "Failed to write to PTY: ${e.message}",
                            subsystem = "bionic-engine",
                        ),
                    )
                }
            }
        }

        override suspend fun resize(dimensions: PtyDimensions): AppResult<Unit> {
            if (closed.get()) return AppResult.Success(Unit)
            val rc = ptyBridge.resize(pfd.fd, dimensions.rows, dimensions.cols)
            return if (rc == 0) {
                AppResult.Success(Unit)
            } else {
                AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.EXECUTION_SPAWN_FAILED,
                        message = "PTY resize failed (rc=$rc)",
                        subsystem = "bionic-engine",
                    ),
                )
            }
        }

        override suspend fun sendSignal(signal: ProcessSignal): AppResult<Unit> {
            val rc = if (!closed.get()) {
                ptyBridge.signalForeground(pfd.fd, pid, signal.posixNumber)
            } else {
                ptyBridge.signal(pid, signal.posixNumber)
            }
            return if (rc == 0) {
                AppResult.Success(Unit)
            } else {
                AppResult.Failure(
                    DroidNuxError(
                        code = ErrorCode.EXECUTION_SPAWN_FAILED,
                        message = "Signal ${signal.name} failed (rc=$rc)",
                        subsystem = "bionic-engine",
                    ),
                )
            }
        }

        override suspend fun close() {
            if (!closed.compareAndSet(false, true)) return
            waiterJob.cancel()
            readerJob.cancel()
            withContext(Dispatchers.IO) {
                runCatching { ptyBridge.signalForeground(pfd.fd, pid, ProcessSignal.SIGHUP.posixNumber) }
                runCatching { pfd.close() }
                // Bounded non-blocking reap retry (max ~50 ms) to avoid leaving transient zombies after SIGKILL/SIGTERM.
                for (attempt in 0 until 5) {
                    val wr = runCatching { ptyBridge.waitProcess(pid, nonBlocking = true) }.getOrNull() ?: break
                    if (wr.rc != 0 || wr.exited) break
                    delay(10L)
                }
            }
        }
    }

    companion object {
        const val DEFAULT_SHELL_PATH = "/system/bin/sh"
        val ALLOWED_EXECUTABLES: Set<String> = setOf(DEFAULT_SHELL_PATH)
    }
}
