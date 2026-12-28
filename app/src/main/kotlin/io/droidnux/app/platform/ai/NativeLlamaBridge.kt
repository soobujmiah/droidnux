package io.droidnux.app.platform.ai

import java.nio.file.Path
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Streaming token callback invoked from native llama.cpp decode loop.
 * Implementations must remain lightweight and non-blocking.
 */
interface LlamaTokenCallback {
    fun onToken(piece: String)
}

data class LlamaChatTurn(
    val role: String, // "user" or "assistant"
    val content: String,
)

data class LlamaLoadResult(
    val ok: Boolean,
    val summary: String = "",
    val error: String = "",
    val effectiveContext: Int = 0,
    val trainContext: Int = 0,
    /** Layers actually requested from ggml-vulkan (0 = pure CPU path). */
    val gpuLayers: Int = 0,
    /** True only when the native side confirmed GPU offload for this handle. */
    val gpuOffloadActive: Boolean = false,
) {
    val backendLabel: String
        get() = if (gpuOffloadActive) "GPU(vulkan,gpuLayers=$gpuLayers)" else "CPU"
}

data class LlamaGenerationResult(
    val ok: Boolean,
    val text: String,
    val generatedTokens: Int,
    val elapsedMs: Long,
    val cancelled: Boolean = false,
    val promptTokens: Int = 0,
    val droppedTurns: Int = 0,
    val error: String = "",
    /**
     * Native pipeline diagnostics are metadata-only (template, counts, BOS decision, and numerical
     * distribution health); prompt text and token pieces are deliberately not included.
     * Carried with every result so screens and logs can show pipeline counts and first-token
     * distribution health without persisting private prompt or token content.
     */
    val diagnostics: String = "",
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
    private val lock = ReentrantLock()
    /** Protects generation/unload state transitions without holding it during native calls. */
    private val stateMutex = Any()
    @Volatile
    private var nativeHandle: Long = 0L
    @Volatile
    private var generationInProgress = false
    @Volatile
    private var unloadRequested = false

    open val isLibraryLoaded: Boolean = loadLibrarySafely()

    open val isAvailable: Boolean
        get() = isLibraryLoaded && runCatching { nativeIsAvailable() }.getOrDefault(false)

    open val supportsGpuOffload: Boolean
        get() = isAvailable && runCatching { nativeSupportsGpuOffload() }.getOrDefault(false)

    /**
     * True when this build carried `-DDROIDNUX_GPU_OFFLOAD=ON` (ggml-vulkan compiled in), regardless
     * of whether a Vulkan device was registered. `supportsGpuOffload` is the stricter runtime check.
     */
    open val isGpuOffloadBundled: Boolean
        get() = isAvailable && runCatching { nativeGpuOffloadBundled() }.getOrDefault(false)

    open fun systemInfo(): String = if (isAvailable) {
        runCatching { nativeSystemInfo() }.getOrDefault("llama.cpp v1.2.0 (system info unavailable)")
    } else {
        "unbundled (libdroidnux_llama.so not loaded)"
    }

    /**
     * E21: which of the 16 precision-safe GGML_VK_DISABLE_* vars are set in-process right now,
     * e.g. `tuningEnvSet=21/21 tuningApplied=1 precisionSafe=on tuningMode=precision-safe missing=none` (fast mode: `tuningEnvSet=8/8 … tuningMode=fast`). The GPU probe
     * logs this verbatim so a device export proves whether the envs landed before enumeration.
     */
    open fun vulkanTuningStatus(): String = if (isAvailable) {
        runCatching { nativeVulkanTuningStatus() }.getOrDefault("unavailable")
    } else {
        "unavailable"
    }

    open fun isModelLoaded(): Boolean = nativeHandle != 0L

    /** True when the currently loaded handle is running layers on ggml-vulkan. */
    open fun isGpuOffloadActive(): Boolean {
        // Status queries must not wait behind a long generation on the UI dispatcher.
        if (generationInProgress || !lock.tryLock()) return false
        return try {
            val handle = nativeHandle
            handle != 0L && !generationInProgress && isAvailable &&
                runCatching { nativeIsGpuOffloadActive(handle) }.getOrDefault(false)
        } finally {
            lock.unlock()
        }
    }

    /**
     * E8: asks the native layer to run ggml-vulkan with every precision-reducing fast path disabled
     * (fp16 math, coopmat/coopmat2, quantised MMVQ, integer dot product, graph fusion).
     *
     * E7 measured the Adreno 825 producing non-word text for a checkpoint the CPU decodes coherently,
     * so the fast paths are the prime suspect. The flag is applied when the backend is initialised on
     * the next [loadModel], which is why callers must set it *before* the load, never mid-session.
     * Costs throughput; correctness is the point of the experiment.
     */
    /** E27: last tuning mode requested from Kotlin (JNI envs freeze at first enumeration). */
    var vulkanPrecisionSafe: Boolean = true
        private set

    /** E27: true once any model load ran this process (Vulkan envs are frozen by then). */
    var anyModelLoadAttempted: Boolean = false
        private set

    open fun setVulkanPrecisionSafe(enabled: Boolean) {
        if (generationInProgress || !lock.tryLock()) return
        try {
            if (synchronized(stateMutex) { generationInProgress }) return
            // Record the request only after excluding an active native operation. In particular,
            // a rejected mid-generation call must not make the next load appear retuned.
            vulkanPrecisionSafe = enabled
            if (!isAvailable) return
            consumeUnloadRequestLocked()
            runCatching { nativeSetVulkanPrecisionSafe(enabled) }
        } finally {
            lock.unlock()
        }
    }

    open fun loadModel(
        modelPath: Path,
        contextSize: Int = 8192,
        threads: Int = defaultThreadCount(),
        gpuLayers: Int = 0,
    ): LlamaLoadResult {
        if (!isAvailable) {
            return LlamaLoadResult(ok = false, error = "llama.cpp native engine is not available in this build.")
        }
        anyModelLoadAttempted = true
        if (generationInProgress || !lock.tryLock()) {
            return LlamaLoadResult(
                ok = false,
                error = "Cannot load a model while another native operation is running.",
            )
        }
        try {
            if (synchronized(stateMutex) { generationInProgress }) {
                return LlamaLoadResult(
                    ok = false,
                    error = "Cannot load a model while generation is running.",
                )
            }
            consumeUnloadRequestLocked()
            unloadLocked()
            val safeCtx = contextSize.coerceIn(256, MAX_CONTEXT_TOKENS)
            val safeThreads = if (threads <= 0) defaultThreadCount() else threads.coerceIn(1, 8)
            val safeGpuLayers = gpuLayers.coerceIn(0, MAX_GPU_LAYERS)
            val handle = nativeLoadModel(
                modelPath.toAbsolutePath().toString(),
                safeCtx,
                safeThreads,
                safeGpuLayers,
            )
            if (handle == 0L) {
                val err = runCatching { nativeGetLastError() }.getOrDefault("Failed to load GGUF model.")
                return LlamaLoadResult(ok = false, error = err.ifBlank { "Failed to load GGUF model." })
            }
            nativeHandle = handle
            val summary = runCatching { nativeGetModelSummary(handle) }.getOrDefault("loaded (CPU)")
            val effectiveCtx = runCatching { nativeGetLoadedContext(handle) }.getOrDefault(safeCtx)
            val trainCtx = runCatching { nativeGetTrainContext(handle) }.getOrDefault(0)
            val appliedLayers = runCatching { nativeGetLoadedGpuLayers(handle) }.getOrDefault(0)
            val gpuActive = runCatching { nativeIsGpuOffloadActive(handle) }.getOrDefault(false)
            return LlamaLoadResult(
                ok = true,
                summary = summary,
                effectiveContext = effectiveCtx,
                trainContext = trainCtx,
                gpuLayers = appliedLayers,
                gpuOffloadActive = gpuActive,
            )
        } finally {
            lock.unlock()
        }
    }

    open fun generate(
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        userPrompt: String,
        maxTokens: Int = 1024,
        temperature: Float = 0.6f,
        onToken: (String) -> Unit = {},
    ): LlamaGenerationResult = generateChat(
        systemPrompt = systemPrompt,
        turns = listOf(LlamaChatTurn(role = "user", content = userPrompt)),
        maxTokens = maxTokens,
        temperature = temperature,
        onToken = onToken,
    )

    open fun generateChat(
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        turns: List<LlamaChatTurn>,
        maxTokens: Int = 1024,
        temperature: Float = 0.6f,
        topK: Int = LlamaSampling.DEFAULT_TOP_K,
        topP: Float = LlamaSampling.DEFAULT_TOP_P,
        repeatPenalty: Float = LlamaSampling.DEFAULT_REPEAT_PENALTY,
        onToken: (String) -> Unit = {},
    ): LlamaGenerationResult {
        fun failure(message: String) = LlamaGenerationResult(
            ok = false,
            text = "",
            generatedTokens = 0,
            elapsedMs = 0L,
            error = message,
        )
        if (!isAvailable) {
            return failure("llama.cpp native engine is not available in this build.")
        }
        val cleanTurns = turns.filter { it.content.isNotBlank() && (it.role == "user" || it.role == "assistant") }
        if (cleanTurns.isEmpty()) {
            return failure("Enter a prompt first.")
        }

        // Keep the native handle alive until the complete call finishes. A concurrent generation
        // or model load fails instead of queuing behind a long decode.
        if (generationInProgress || !lock.tryLock()) {
            return failure("A generation or native operation is already running on this bridge.")
        }
        try {
            val started = synchronized(stateMutex) {
                if (generationInProgress) {
                    false
                } else {
                    generationInProgress = true
                    true
                }
            }
            if (!started) {
                return failure("A generation is already running on this bridge.")
            }
            val result = try {
                consumeUnloadRequestLocked()
                val handle = nativeHandle
                if (handle == 0L) {
                    failure("Load an imported GGUF model first.")
                } else {
                    val buffer = StringBuilder()
                    val startMs = System.nanoTime() / 1_000_000L
                    val callback = object : LlamaTokenCallback {
                        override fun onToken(piece: String) {
                            buffer.append(piece)
                            onToken(piece)
                        }
                    }
                    val roles = cleanTurns.map { it.role }.toTypedArray()
                    val contents = cleanTurns.map { it.content }.toTypedArray()
                    val rc = nativeGenerateChat(
                        handle,
                        systemPrompt.ifBlank { DEFAULT_SYSTEM_PROMPT },
                        roles,
                        contents,
                        maxTokens.coerceIn(8, MAX_CONTEXT_TOKENS),
                        temperature.coerceIn(0f, 1.5f),
                        topK.coerceIn(0, 128),
                        topP.coerceIn(0f, 1f),
                        repeatPenalty.coerceIn(1.0f, 2.0f),
                        callback,
                    )
                    val elapsedMs = ((System.nanoTime() / 1_000_000L) - startMs).coerceAtLeast(1L)
                    val wasCancelled = runCatching { nativeWasLastCancelled() }.getOrDefault(false)
                    val promptTokens = runCatching { nativeGetLastPromptTokens() }.getOrDefault(0)
                    val droppedTurns = runCatching { nativeGetLastDroppedTurns() }.getOrDefault(0)
                    val diagnostics = runCatching { nativeGetLastDiagnostics() }.getOrDefault("").orEmpty()
                    if (rc >= 0) {
                        LlamaGenerationResult(
                            ok = true,
                            text = buffer.toString(),
                            generatedTokens = rc,
                            elapsedMs = elapsedMs,
                            cancelled = wasCancelled,
                            promptTokens = promptTokens,
                            droppedTurns = droppedTurns,
                            diagnostics = diagnostics,
                        )
                    } else {
                        val err = runCatching { nativeGetLastError() }.getOrDefault("Generation failed (rc=$rc).")
                        LlamaGenerationResult(
                            ok = false,
                            text = buffer.toString(),
                            generatedTokens = 0,
                            elapsedMs = elapsedMs,
                            cancelled = wasCancelled,
                            promptTokens = promptTokens,
                            droppedTurns = droppedTurns,
                            error = err.ifBlank { "Generation failed (rc=$rc)." },
                            diagnostics = diagnostics,
                        )
                    }
                }
            } finally {
                val unload = synchronized(stateMutex) {
                    generationInProgress = false
                    val requested = unloadRequested
                    unloadRequested = false
                    requested
                }
                if (unload) {
                    // A token callback can reenter unloadModel on this same thread. Defer that
                    // request until native generation no longer uses the handle.
                    unloadLocked()
                }
            }
            return result
        } finally {
            lock.unlock()
        }
    }

    open fun embedText(text: String): FloatArray? {
        if (!isAvailable || text.isBlank() || generationInProgress || !lock.tryLock()) return null
        try {
            if (synchronized(stateMutex) { generationInProgress }) return null
            consumeUnloadRequestLocked()
            val handle = nativeHandle
            return if (handle == 0L) null else runCatching { nativeEmbedText(handle, text) }.getOrNull()
        } finally {
            lock.unlock()
        }
    }

    open fun requestCancel() {
        if (isAvailable) {
            runCatching { nativeRequestCancel() }
        }
    }

    open fun unloadModel() {
        // Serialize the decision with generation's finally block. If generation is active, the
        // request is consumed there while it still owns the native-operation lock. If generation
        // has already finished, take the native lock and unload directly. The state monitor is
        // never held while waiting for the native lock, so the lock order cannot deadlock.
        val defer = synchronized(stateMutex) {
            if (generationInProgress) {
                unloadRequested = true
                true
            } else {
                false
            }
        }
        if (defer) return
        lock.withLock {
            val deferWhileLocked = synchronized(stateMutex) {
                if (generationInProgress) {
                    unloadRequested = true
                    true
                } else {
                    unloadRequested = false
                    false
                }
            }
            if (!deferWhileLocked) unloadLocked()
        }
    }

    /** Must be called with [lock] held; clears a deferred request before using the handle again. */
    private fun consumeUnloadRequestLocked() {
        val requested = synchronized(stateMutex) {
            val requested = unloadRequested
            unloadRequested = false
            requested
        }
        if (requested) unloadLocked()
    }

    private fun unloadLocked() {
        val h = nativeHandle
        nativeHandle = 0L
        if (h != 0L && isAvailable) {
            runCatching { nativeUnloadModel(h) }
        }
    }

    private external fun nativeIsAvailable(): Boolean
    private external fun nativeSetVulkanPrecisionSafe(enabled: Boolean)
    private external fun nativeSupportsGpuOffload(): Boolean
    private external fun nativeGpuOffloadBundled(): Boolean
    private external fun nativeVulkanTuningStatus(): String
    private external fun nativeSystemInfo(): String
    private external fun nativeGetLastError(): String
    private external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int, nGpuLayers: Int): Long
    private external fun nativeGetLoadedGpuLayers(handle: Long): Int
    private external fun nativeIsGpuOffloadActive(handle: Long): Boolean
    private external fun nativeGetTrainContext(handle: Long): Int
    private external fun nativeGetLoadedContext(handle: Long): Int
    private external fun nativeGetLastDiagnostics(): String
    private external fun nativeGetLastPromptTokens(): Int
    private external fun nativeGetLastDroppedTurns(): Int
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
    private external fun nativeGenerateChat(
        handle: Long,
        systemPrompt: String,
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        temperature: Float,
        topK: Int,
        topP: Float,
        repeatPenalty: Float,
        callback: LlamaTokenCallback,
    ): Int
    private external fun nativeUnloadModel(handle: Long)

    companion object {
        const val MAX_CONTEXT_TOKENS = 1_048_576

        /** Upper bound mirrored by llama_jni.cpp (`std::clamp(n_gpu_layers, 0, 1024)`). */
        const val MAX_GPU_LAYERS = 1024
        const val DEFAULT_SYSTEM_PROMPT =
            "You are a concise, helpful offline assistant running locally inside DroidNux on Android. When sharing code, always wrap it in fenced Markdown code blocks with the language name."

        fun defaultThreadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            return (cores / 2).coerceIn(2, 6)
        }

        /**
         * Conservative RAM cap so requesting 512K / 1M context on a large-context model
         * won't trigger Android LMK/OOM kill on KV cache allocation.
         * Approximate KV cache footprint (~128 KiB/token safety envelope for small-to-mid LLMs).
         */
        fun clampContextForRam(requestedCtx: Int, availableRamMb: Long): Int {
            val clamped = requestedCtx.coerceIn(256, MAX_CONTEXT_TOKENS)
            if (availableRamMb <= 0L) return clamped.coerceAtMost(32768)
            val usableMb = (availableRamMb * 0.40).toLong().coerceAtLeast(256L)
            // ~64 KiB/token worst-case FP16 KV cache budget (leaves headroom for weights + OS).
            val safeTokens = ((usableMb * 1024L) / 64L).coerceIn(1024L, MAX_CONTEXT_TOKENS.toLong()).toInt()
            return clamped.coerceAtMost(safeTokens)
        }

        private fun loadLibrarySafely(): Boolean = try {
            System.loadLibrary("droidnux_llama")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }
}
