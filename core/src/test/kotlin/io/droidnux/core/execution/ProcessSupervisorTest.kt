package io.droidnux.core.execution

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.model.getOrNull
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProcessSupervisorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeHandle(
        override val sessionId: String,
        override val engineId: String,
        override val pid: Int,
        val onWrite: (ByteArray) -> Unit = {},
    ) : RunningProcessHandle {
        val outputFlow = MutableSharedFlow<ByteArray>(extraBufferCapacity = 32)
        val completionFlow = MutableSharedFlow<ExecutionResult>(extraBufferCapacity = 4)
        val receivedSignals = mutableListOf<ProcessSignal>()
        var lastDimensions: PtyDimensions? = null
        var closed = false

        override val output: Flow<ByteArray> = outputFlow
        override val completion: Flow<ExecutionResult> = completionFlow

        override suspend fun writeInput(bytes: ByteArray): AppResult<Unit> {
            onWrite(bytes)
            outputFlow.tryEmit(bytes)
            return AppResult.Success(Unit)
        }

        override suspend fun resize(dimensions: PtyDimensions): AppResult<Unit> {
            lastDimensions = dimensions
            return AppResult.Success(Unit)
        }

        override suspend fun sendSignal(signal: ProcessSignal): AppResult<Unit> {
            receivedSignals.add(signal)
            if (signal == ProcessSignal.SIGKILL || signal == ProcessSignal.SIGTERM) {
                completionFlow.tryEmit(
                    ExecutionResult(
                        sessionId = sessionId,
                        state = ProcessState.TERMINATED_BY_SIGNAL,
                        signal = signal.posixNumber,
                        startedAtEpochMillis = 1L,
                        finishedAtEpochMillis = 2L,
                        elapsedMillis = 1L,
                    ),
                )
            }
            return AppResult.Success(Unit)
        }

        override suspend fun close() {
            closed = true
        }
    }

    private class FakeEngine(
        override val descriptor: ExecutionEngineDescriptor,
        val onSpawn: (ProcessSpec) -> Unit = {},
    ) : ExecutionEngine {
        val handles = mutableListOf<FakeHandle>()
        override suspend fun probeAvailability(): ExecutionEngineDescriptor = descriptor
        override suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle> {
            onSpawn(spec)
            val handle = FakeHandle(spec.sessionId, descriptor.id, 1000 + handles.size)
            handles.add(handle)
            return AppResult.Success(handle)
        }
    }

    private class GatedEngine(
        override val descriptor: ExecutionEngineDescriptor,
    ) : ExecutionEngine {
        val gate = CompletableDeferred<Unit>()
        val handles = mutableListOf<FakeHandle>()
        var spawnCalls = 0

        override suspend fun probeAvailability(): ExecutionEngineDescriptor = descriptor

        override suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle> {
            spawnCalls += 1
            gate.await()
            val handle = FakeHandle(spec.sessionId, descriptor.id, 2000 + handles.size)
            handles.add(handle)
            return AppResult.Success(handle)
        }
    }

    private class CancellingEngine(
        override val descriptor: ExecutionEngineDescriptor,
    ) : ExecutionEngine {
        lateinit var job: Job
        val handles = mutableListOf<FakeHandle>()
        private var cancelNextSpawn = true

        override suspend fun probeAvailability(): ExecutionEngineDescriptor = descriptor

        override suspend fun spawn(spec: ProcessSpec): AppResult<RunningProcessHandle> {
            val handle = FakeHandle(spec.sessionId, descriptor.id, 3000 + handles.size)
            handles.add(handle)
            // Simulate cancellation in the narrow interval after native spawn but before the
            // supervisor has registered the returned handle.
            if (cancelNextSpawn) {
                cancelNextSpawn = false
                job.cancel()
            }
            return AppResult.Success(handle)
        }
    }

    private fun workspaceDirs(): Pair<Path, Path> {
        val root = tempFolder.newFolder().toPath()
        val projects = root.resolve("projects")
        Files.createDirectories(projects)
        return root to projects
    }

    private fun l0Descriptor(availability: EngineAvailability = EngineAvailability.AVAILABLE) = ExecutionEngineDescriptor(
        id = ProcessSpec.DEFAULT_L0_ENGINE_ID,
        displayName = "Fake L0",
        tier = EngineTier.L0_BIONIC,
        isolationLevel = IsolationLevel.APP_SANDBOX_ONLY,
        availability = availability,
        license = "Apache-2.0",
        sourceRef = "test",
        pinnedCommit = "test",
        detail = "test",
        limitations = "test",
    )

    @Test
    fun commandPolicy_blocksPrivilegedLaunchersTraversalAndSecretEnv() {
        val (root, projects) = workspaceDirs()
        val outside = tempFolder.newFolder().toPath()

        assertEquals(
            ErrorCode.EXECUTION_POLICY_DENIED,
            CommandPolicy.validateAndSanitize(
                ProcessSpec("s1", "su", "/system/bin/su", workingDirectory = projects),
                root,
            ).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.EXECUTION_POLICY_DENIED,
            CommandPolicy.validateAndSanitize(
                ProcessSpec("s2", "esc", "/system/bin/sh", workingDirectory = outside),
                root,
            ).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.EXECUTION_POLICY_DENIED,
            CommandPolicy.validateAndSanitize(
                ProcessSpec("s3", "null", "/system/bin/sh", args = listOf("a\u0000b"), workingDirectory = projects),
                root,
            ).errorOrNull()?.code,
        )
        val clean = CommandPolicy.validateAndSanitize(
            ProcessSpec(
                sessionId = "s4",
                label = "ok",
                executable = "/system/bin/sh",
                workingDirectory = projects,
                environment = mapOf(
                    "HOME" to projects.toString(),
                    "GITHUB_TOKEN" to "ghp_secret",
                    "AWS_SECRET_ACCESS_KEY" to "nope",
                    "TERM" to "xterm-256color",
                ),
            ),
            root,
            allowedExecutables = setOf("/system/bin/sh"),
        ).getOrNull()
        assertNotNull(clean)
        assertEquals(setOf("HOME", "TERM"), clean!!.environment.keys)
        assertFalse(clean.environment.containsKey("GITHUB_TOKEN"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_managesWriteHistoryResizeLimitSignalAndStopAll() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 2,
            scope = backgroundScope,
        )

        val id1 = supervisor.startSession("Tab 1", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val id2 = supervisor.startSession("Tab 2", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        runCurrent()

        // Third concurrent session must be rejected cleanly.
        assertEquals(
            ErrorCode.EXECUTION_LIMIT_REACHED,
            supervisor.startSession("Tab 3", "/system/bin/sh", workingDirectory = projects).errorOrNull()?.code,
        )

        supervisor.writeCommandLine(id1, "echo hi")
        supervisor.resizeSession(id1, PtyDimensions(rows = 30, cols = 100))
        runCurrent()

        val snap1 = supervisor.sessions.value.first { it.sessionId == id1 }
        assertTrue(snap1.terminalText.contains("echo hi"))
        assertEquals(listOf("echo hi"), snap1.commandHistory)
        assertEquals(PtyDimensions(30, 100), engine.handles[0].lastDimensions)

        supervisor.sendSignal(id1, ProcessSignal.SIGINT)
        assertTrue(engine.handles[0].receivedSignals.contains(ProcessSignal.SIGINT))

        supervisor.stopAll(ProcessState.TERMINATED_BY_LIFECYCLE)
        runCurrent()
        assertTrue(supervisor.sessions.value.all { it.state == ProcessState.TERMINATED_BY_LIFECYCLE || it.state == ProcessState.TERMINATED_BY_SIGNAL })
        assertTrue(engine.handles.all { it.closed })

        supervisor.closeSession(id2)
        assertEquals(1, supervisor.sessions.value.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_logsCloseAndStopAllTriggerAndRemovesBuffer() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor())
        val events = mutableListOf<String>()
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            scope = backgroundScope,
            onEvent = { _, _, msg, _ -> events += msg },
        )

        val id1 = supervisor.startSession("Tab 1", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val id2 = supervisor.startSession("Tab 2", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        runCurrent()
        assertNotNull(supervisor.getTerminalBuffer(id1))

        supervisor.stopAll(ProcessState.TERMINATED_BY_LIFECYCLE, trigger = "user_stop_all")
        runCurrent()
        assertTrue(events.any { it.contains("Stopped 2 active session(s)") && it.contains("trigger=user_stop_all") })
        assertTrue(supervisor.sessions.value.all { it.errorMessage?.contains("trigger=user_stop_all") == true })
        assertTrue(supervisor.sessions.value.all { (it.finishedAtEpochMillis ?: 0L) >= it.startedAtEpochMillis })

        supervisor.closeSession(id2)
        assertTrue(events.any { it.contains("Closed session=$id2") && it.contains("TERMINATED_BY_LIFECYCLE") })
        assertEquals(null, supervisor.getTerminalBuffer(id2))
        assertNotNull(supervisor.getTerminalBuffer(id1))
        assertEquals(1, supervisor.sessions.value.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_reservationsPreventConcurrentSpawnLimitRace() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = GatedEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 1,
            scope = backgroundScope,
        )

        val first = async {
            supervisor.startSession("first", "/system/bin/sh", workingDirectory = projects)
        }
        val second = async {
            supervisor.startSession("second", "/system/bin/sh", workingDirectory = projects)
        }
        runCurrent()
        assertEquals(1, engine.spawnCalls)
        engine.gate.complete(Unit)

        val firstResult = first.await()
        val secondResult = second.await()
        assertTrue(firstResult is AppResult.Success)
        assertEquals(ErrorCode.EXECUTION_LIMIT_REACHED, secondResult.errorOrNull()?.code)
        assertEquals(1, supervisor.sessions.value.size)
        assertEquals(1, engine.handles.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_cancellationAfterSpawnClosesHandleAndReleasesReservation() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = CancellingEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 1,
            scope = backgroundScope,
        )

        val job = async {
            supervisor.startSession("cancelled", "/system/bin/sh", workingDirectory = projects)
        }
        engine.job = job
        runCurrent()
        job.join()

        assertTrue(job.isCancelled)
        assertTrue(engine.handles.single().closed)
        assertTrue(supervisor.sessions.value.isEmpty())

        // The failed attempt must not consume the only capacity slot permanently.
        engine.job = async {
            supervisor.startSession("after-cancel", "/system/bin/sh", workingDirectory = projects)
        }
        runCurrent()
        assertEquals(1, supervisor.sessions.value.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_stopAllClosesPendingSpawnInsteadOfRegisteringIt() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = GatedEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 1,
            scope = backgroundScope,
        )

        val pending = async {
            supervisor.startSession("pending", "/system/bin/sh", workingDirectory = projects)
        }
        runCurrent()
        assertEquals(1, engine.spawnCalls)
        supervisor.stopAll()
        engine.gate.complete(Unit)

        val result = pending.await()
        assertEquals(ErrorCode.TASK_CANCELLED, result.errorOrNull()?.code)
        assertTrue(engine.handles.single().closed)
        assertTrue(supervisor.sessions.value.isEmpty())

        // A start made after stopAll captures the new epoch and is not permanently blocked.
        val later = async {
            supervisor.startSession("later", "/system/bin/sh", workingDirectory = projects)
        }
        runCurrent()
        assertTrue(later.await() is AppResult.Success)
        assertEquals(1, supervisor.sessions.value.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_stopAllCancelsOutputAndCompletionCollectors() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            scope = backgroundScope,
        )

        supervisor.startSession("collectors", "/system/bin/sh", workingDirectory = projects)
        runCurrent()
        val handle = engine.handles.single()
        assertEquals(1, handle.outputFlow.subscriptionCount.value)
        assertEquals(1, handle.completionFlow.subscriptionCount.value)

        supervisor.stopAll()
        runCurrent()
        assertEquals(0, handle.outputFlow.subscriptionCount.value)
        assertEquals(0, handle.completionFlow.subscriptionCount.value)
    }

    @Test
    fun supervisor_refusesUnavailableEngine() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor(EngineAvailability.PENDING_DEVICE_SPIKE))
        val supervisor = ProcessSupervisor(root, listOf(engine), scope = backgroundScope)
        assertEquals(
            ErrorCode.EXECUTION_ENGINE_UNAVAILABLE,
            supervisor.startSession("spike", "/system/bin/sh", workingDirectory = projects).errorOrNull()?.code,
        )
    }
    /**
     * Owner request after E12: "the terminal tabs cannot be reorganised or renamed". Renaming must survive
     * publication (the strip re-reads the snapshots), and moving must change the order the strip renders.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun supervisor_renamesAndReordersTabs() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 4,
            scope = backgroundScope,
        )

        val a = supervisor.startSession("Shell 1", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val b = supervisor.startSession("Shell 2", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val c = supervisor.startSession("Shell 3", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        runCurrent()
        assertEquals(listOf(a, b, c), supervisor.sessions.value.map { it.sessionId })

        // Rename: trimmed, newlines collapsed, capped at MAX_TITLE_LENGTH, empty names rejected.
        assertTrue(supervisor.renameSession(b, "  build\nlogs  "))
        runCurrent()
        assertEquals("build logs", supervisor.sessions.value.first { it.sessionId == b }.title)
        assertFalse(supervisor.renameSession(b, "   "))
        assertFalse(supervisor.renameSession("missing", "nope"))
        assertTrue(supervisor.renameSession(b, "x".repeat(99)))
        runCurrent()
        assertEquals(
            ProcessSupervisor.MAX_TITLE_LENGTH,
            supervisor.sessions.value.first { it.sessionId == b }.title.length,
        )
        supervisor.renameSession(b, "build logs")
        runCurrent()

        // Reorder: swap the last tab one position left, then move the first one right.
        assertTrue(supervisor.moveSession(c, -1))
        runCurrent()
        assertEquals(listOf(a, c, b), supervisor.sessions.value.map { it.sessionId })
        assertTrue(supervisor.moveSession(a, 1))
        runCurrent()
        assertEquals(listOf(c, a, b), supervisor.sessions.value.map { it.sessionId })

        // Moves that would leave the strip are refused instead of wrapping around.
        assertFalse(supervisor.moveSession(c, -1))
        assertFalse(supervisor.moveSession(b, 1))
        assertEquals(listOf(c, a, b), supervisor.sessions.value.map { it.sessionId })
    }

    /**
     * Owner request: "Close All must really close everything, except the tabs I locked", and the drag
     * gesture needs an absolute reorder (the old ±1 move cannot express a three-tab jump).
     */
    @Test
    fun supervisor_locksTabsAndCloseAllKeepsThem() = runTest {
        val (root, projects) = workspaceDirs()
        val engine = FakeEngine(l0Descriptor())
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(engine),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 4,
            scope = backgroundScope,
        )

        val a = supervisor.startSession("Shell 1", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val b = supervisor.startSession("Shell 2", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        val c = supervisor.startSession("Shell 3", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        runCurrent()

        // Absolute reorder: drag the first tab onto the last slot, and clamp an out-of-range target.
        assertTrue(supervisor.reorderSessionTo(a, 2))
        runCurrent()
        assertEquals(listOf(b, c, a), supervisor.sessions.value.map { it.sessionId })
        assertTrue(supervisor.reorderSessionTo(c, 99))
        runCurrent()
        assertEquals(listOf(b, a, c), supervisor.sessions.value.map { it.sessionId })

        // Lock b, then Close All: only the locked tab may survive, still marked locked.
        assertTrue(supervisor.setSessionLocked(b, true))
        runCurrent()
        assertEquals(listOf(b), supervisor.lockedSessionIds())
        assertFalse(supervisor.setSessionLocked(b, true))
        assertFalse(supervisor.setSessionLocked("missing", true))

        supervisor.closeAll(trigger = "user_stop_all", keepLocked = true)
        runCurrent()
        assertEquals(listOf(b), supervisor.sessions.value.map { it.sessionId })
        assertTrue(supervisor.sessions.value.single().locked)
        assertEquals(ProcessState.RUNNING, supervisor.sessions.value.single().state)

        // Unlocking is what makes it closeable again.
        assertTrue(supervisor.setSessionLocked(b, false))
        supervisor.closeAll(trigger = "user_stop_all", keepLocked = true)
        runCurrent()
        assertTrue(supervisor.sessions.value.isEmpty())
    }

    /** Close All with keepLocked = false is the explicit "yes, kill everything" path. */
    @Test
    fun supervisor_closeAllWithoutKeepLockedRemovesLockedTabs() = runTest {
        val (root, projects) = workspaceDirs()
        val supervisor = ProcessSupervisor(
            workspaceRoot = root,
            engines = listOf(FakeEngine(l0Descriptor())),
            allowedExecutablesProvider = { setOf("/system/bin/sh") },
            maxConcurrentSessions = 4,
            scope = backgroundScope,
        )
        val a = supervisor.startSession("Shell 1", "/system/bin/sh", workingDirectory = projects).getOrNull()!!
        runCurrent()
        supervisor.setSessionLocked(a, true)
        supervisor.closeAll(trigger = "user_stop_all", keepLocked = false)
        runCurrent()
        assertTrue(supervisor.sessions.value.isEmpty())
    }

}
