package io.droidnux.app.platform.pty

data class NativePtyHandle(
    val masterFd: Int,
    val pid: Int,
)

data class NativeWaitResult(
    val rc: Int,
    val exited: Boolean,
    val exitCode: Int,
    val termSignal: Int,
)

/**
 * Abstraction over JNI PTY calls so JVM/Robolectric tests substitute a fake
 * without loading libdroidnux_pty.so.
 */
interface PtyBridge {
    val isNativeLibraryLoaded: Boolean
    val loadError: String?
    fun pageSizeBytes(): Int
    fun spawn(
        executable: String,
        argv: Array<String>,
        envp: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
    ): NativePtyHandle
    fun resize(masterFd: Int, rows: Int, cols: Int): Int
    fun signal(pid: Int, sig: Int): Int
    fun signalForeground(masterFd: Int, pid: Int, sig: Int): Int = signal(pid, sig)
    fun waitProcess(pid: Int, nonBlocking: Boolean): NativeWaitResult
    fun closeMaster(masterFd: Int): Int
}

/**
 * Production JNI bridge backed by libdroidnux_pty.so (compiled with C11 and
 * 16 KB ELF LOAD alignment via Android NDK r29 / CMake 3.31.6).
 */
class NativePtyBridge : PtyBridge {

    override val isNativeLibraryLoaded: Boolean
    override val loadError: String?

    init {
        var loaded = false
        var err: String? = null
        try {
            System.loadLibrary("droidnux_pty")
            loaded = true
        } catch (t: UnsatisfiedLinkError) {
            err = t.message ?: "libdroidnux_pty.so not loaded"
        } catch (t: SecurityException) {
            err = t.message ?: "SecurityException loading libdroidnux_pty.so"
        }
        isNativeLibraryLoaded = loaded
        loadError = err
    }

    override fun pageSizeBytes(): Int =
        if (isNativeLibraryLoaded) nativePageSize() else 4096

    override fun spawn(
        executable: String,
        argv: Array<String>,
        envp: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
    ): NativePtyHandle {
        check(isNativeLibraryLoaded) { loadError ?: "Native PTY library unavailable" }
        val pair = nativeSpawn(executable, argv, envp, cwd, rows, cols)
            ?: throw IllegalStateException("nativeSpawn returned null")
        return NativePtyHandle(masterFd = pair[0], pid = pair[1])
    }

    override fun resize(masterFd: Int, rows: Int, cols: Int): Int =
        if (isNativeLibraryLoaded) nativeResize(masterFd, rows, cols) else -1

    override fun signal(pid: Int, sig: Int): Int =
        if (isNativeLibraryLoaded) nativeSignal(pid, sig) else -1

    override fun signalForeground(masterFd: Int, pid: Int, sig: Int): Int =
        if (isNativeLibraryLoaded) nativeSignalFg(masterFd, pid, sig) else -1

    override fun waitProcess(pid: Int, nonBlocking: Boolean): NativeWaitResult {
        if (!isNativeLibraryLoaded) return NativeWaitResult(-1, false, 0, 0)
        val vals = nativeWait(pid, nonBlocking) ?: return NativeWaitResult(-1, false, 0, 0)
        return NativeWaitResult(
            rc = vals[0],
            exited = vals[1] != 0,
            exitCode = vals[2],
            termSignal = vals[3],
        )
    }

    override fun closeMaster(masterFd: Int): Int =
        if (isNativeLibraryLoaded) nativeClose(masterFd) else -1

    private external fun nativeSpawn(
        executable: String,
        argv: Array<String>,
        envp: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
    ): IntArray?

    private external fun nativeResize(masterFd: Int, rows: Int, cols: Int): Int
    private external fun nativeSignal(pid: Int, sig: Int): Int
    private external fun nativeSignalFg(masterFd: Int, pid: Int, sig: Int): Int
    private external fun nativeWait(pid: Int, nonBlocking: Boolean): IntArray?
    private external fun nativeClose(masterFd: Int): Int
    private external fun nativePageSize(): Int
}
