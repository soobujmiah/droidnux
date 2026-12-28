package io.droidnux.app

import io.droidnux.app.platform.execution.BionicExecutionEngine
import io.droidnux.app.platform.pty.NativePtyHandle
import io.droidnux.app.platform.pty.NativeWaitResult
import io.droidnux.app.platform.pty.PtyBridge
import io.droidnux.core.execution.ProcessSignal
import io.droidnux.core.execution.ProcessSpec
import java.nio.file.Files
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BionicExecutionEngineTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class CancellingPtyBridge : PtyBridge {
        override val isNativeLibraryLoaded: Boolean = true
        override val loadError: String? = null
        lateinit var job: Job
        var signal = -1
        var closedFd = -1
        var waitCalls = 0

        override fun pageSizeBytes(): Int = 4096

        override fun spawn(
            executable: String,
            argv: Array<String>,
            envp: Array<String>,
            cwd: String,
            rows: Int,
            cols: Int,
        ): NativePtyHandle {
            // Simulate cancellation after JNI has returned ownership of a live fd and child.
            job.cancel()
            return NativePtyHandle(masterFd = 41, pid = 4242)
        }

        override fun resize(masterFd: Int, rows: Int, cols: Int): Int = 0

        override fun signal(pid: Int, sig: Int): Int {
            signal = sig
            return 0
        }

        override fun waitProcess(pid: Int, nonBlocking: Boolean): NativeWaitResult {
            waitCalls += 1
            return NativeWaitResult(rc = 0, exited = true, exitCode = 0, termSignal = ProcessSignal.SIGKILL.posixNumber)
        }

        override fun closeMaster(masterFd: Int): Int {
            closedFd = masterFd
            return 0
        }
    }

    @Test
    fun cancellationAfterNativeSpawnClosesAndReapsHandle() = runTest {
        val root = tempFolder.newFolder("bionic-cancel").toPath()
        val shell = Files.write(root.resolve("sh"), byteArrayOf(1))
        assertTrue(shell.toFile().setExecutable(true))
        val bridge = CancellingPtyBridge()
        val engine = BionicExecutionEngine(bridge, shellPath = shell.toString())
        val spec = ProcessSpec(
            sessionId = "cancelled-spawn",
            label = "cancelled-spawn",
            executable = shell.toString(),
            workingDirectory = root,
        )

        val job = async(start = CoroutineStart.LAZY) { engine.spawn(spec) }
        bridge.job = job
        job.start()
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(ProcessSignal.SIGKILL.posixNumber, bridge.signal)
        assertEquals(41, bridge.closedFd)
        assertTrue(bridge.waitCalls > 0)
    }
}
