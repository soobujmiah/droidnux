package io.droidnux.app.platform.ai

import java.nio.file.Path

/**
 * Streaming token callback invoked from native llama.cpp decode loop.
 * Implementations must remain lightweight and non-blocking.
 */
interface LlamaTokenCallback {
    fun onToken(piece: String)
}

data class LlamaLoadResult(
    val ok: Boolean,
    val summary: String = "",
    val error: String = "",
)

data class LlamaGenerationResult(
    val ok: Boolean,
    val text: String,
    val generatedTokens: Int,
    val elapsedMs: Long,
    val cancelled: Boolean = false,
    val error: String = "",
) {
    val tokensPerSecond: Double
        get() = if (elapsedMs > 0L && generatedTokens > 0) {
            generatedTokens * 1000.0 / elapsedMs.toDouble()
        } else {
            0.0
        }
}

/**
 * Offline-only JNI bridge to pinned ggml-org/llama.cpp v1.2.0 (MIT, libdroidnux_llama.so).
 * Gracefully reports UNAVAILABLE in Robolectric/JVM tests or builds without third_party/llama.cpp.
 */
open class NativeLlamaBridge {
    private val lock = Any()
    private var nativeHandle: Long = 0L

    open val isLibraryLoaded: Boolean = loadLibrarySafely()

    open val isAvailable: Boolean
        get() = isLibraryLoaded && runCatching { nativeIsAvailable() }.getOrDefault(false)

    open val supportsGpuOffload: Boolean
        get() = isAvailable && runCatching { nativeSupportsGpuOffload() }.getOrDefault(false)

    open fun systemInfo(): String = if (isAvailable) {
        runCatching { nativeSystemInfo() }.getOrDefault("llama.cpp v1.2.0 (system info unavailable)")
    } else {
        "unbundled (libdroidnux_llama.so not loaded)"
    }

    open fun isModelLoaded(): Boolean = synchronized(lock) { nativeHandle != 0L }

    open fun loadModel(
        modelPath: Path,
        contextSize: Int = 2048,
        threads: Int = defaultThreadCount(),
    ): LlamaLoadResult {
        if (!isAvailable) {
            return LlamaLoadResult(ok = false, error = "llama.cpp native engine is not available in this build.")
        }
        synchronized(lock) {
            unloadLocked()
            val handle = nativeLoadModel(modelPath.toAbsolutePath().toString(), contextSize, threads)
            if (handle == 0L) {
                val err = runCatching { nativeGetLastError() }.getOrDefault("Failed to load GGUF model.")
                return LlamaLoadResult(ok = false, error = err.ifBlank { "Failed to load GGUF model." })
            }
            nativeHandle = handle
            val summary = runCatching { nativeGetModelSummary(handle) }.getOrDefault("loaded (CPU)")
            return LlamaLoadResult(ok = true, summary = summary)
        }
    }

    open fun generate(
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        userPrompt: String,
        maxTokens: Int = 128,
        temperature: Float = 0.6f,
        onToken: (String) -> Unit = {},
    ): LlamaGenerationResult {
        if (!isAvailable) {
            return LlamaGenerationResult(
                ok = false,
                text = "",
                generatedTokens = 0,
                elapsedMs = 0L,
                error = "llama.cpp native engine is not available in this build.",
            )
        }
        val handle = synchronized(lock) { nativeHandle }
        if (handle == 0L) {
            return LlamaGenerationResult(
                ok = false,
                text = "",
                generatedTokens = 0,
                elapsedMs = 0L,
                error = "Load an imported GGUF model first.",
            )
        }
        val buffer = StringBuilder()
        val startMs = System.nanoTime() / 1_000_000L
        val callback = object : LlamaTokenCallback {
            override fun onToken(piece: String) {
                buffer.append(piece)
                onToken(piece)
            }
        }
        val rc = nativeGenerate(
            handle,
            systemPrompt,
            userPrompt,
            maxTokens.coerceIn(8, 1024),
            temperature.coerceIn(0f, 1.5f),
            callback,
        )
        val elapsedMs = ((System.nanoTime() / 1_000_000L) - startMs).coerceAtLeast(1L)
        val wasCancelled = runCatching { nativeWasLastCancelled() }.getOrDefault(false)
        return if (rc >= 0) {
            LlamaGenerationResult(
                ok = true,
                text = buffer.toString(),
                generatedTokens = rc,
                elapsedMs = elapsedMs,
                cancelled = wasCancelled,
            )
        } else {
            val err = runCatching { nativeGetLastError() }.getOrDefault("Generation failed (rc=$rc).")
            LlamaGenerationResult(
                ok = false,
                text = buffer.toString(),
                generatedTokens = 0,
                elapsedMs = elapsedMs,
                cancelled = wasCancelled,
                error = err.ifBlank { "Generation failed (rc=$rc)." },
            )
        }
    }

    open fun embedText(text: String): FloatArray? {
        if (!isAvailable || text.isBlank()) return null
        val handle = synchronized(lock) { nativeHandle }
        if (handle == 0L) return null
        return runCatching { nativeEmbedText(handle, text) }.getOrNull()
    }

    open fun requestCancel() {
        if (isAvailable) {
            runCatching { nativeRequestCancel() }
        }
    }

    open fun unloadModel() {
        synchronized(lock) {
            unloadLocked()
        }
    }

    private fun unloadLocked() {
        val h = nativeHandle
        nativeHandle = 0L
        if (h != 0L && isAvailable) {
            runCatching { nativeUnloadModel(h) }
        }
    }

    private external fun nativeIsAvailable(): Boolean
    private external fun nativeSupportsGpuOffload(): Boolean
    private external fun nativeSystemInfo(): String
    private external fun nativeGetLastError(): String
    private external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int): Long
    private external fun nativeGetModelSummary(handle: Long): String
    private external fun nativeRequestCancel()
    private external fun nativeWasLastCancelled(): Boolean
    private external fun nativeEmbedText(handle: Long, text: String): FloatArray?
    private external fun nativeGenerate(
        handle: Long,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Float,
        callback: LlamaTokenCallback,
    ): Int
    private external fun nativeUnloadModel(handle: Long)

    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are a concise, helpful offline assistant running locally inside DroidNux on Android."

        fun defaultThreadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            return (cores / 2).coerceIn(2, 6)
        }

        private fun loadLibrarySafely(): Boolean = try {
            System.loadLibrary("droidnux_llama")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }
}
