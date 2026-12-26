package io.droidnux.core.ai

import io.droidnux.core.hardware.BackendKind
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.ThermalPolicyLevel
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import java.util.UUID
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

@Serializable
enum class InferenceSessionState {
    READY,
    RUNNING,
    COMPLETED,
    CANCELLED,
    FAILED,
}

data class InferenceAdapterDescriptor(
    val id: String,
    val modality: ModelModality,
    val backendKind: BackendKind,
    val available: Boolean,
    val evidenceTier: EvidenceTier,
    val providerLabel: String,
    val detail: String,
    val limitations: String,
)

data class ScoredDocument(
    val id: String,
    val title: String,
    val snippet: String,
    val cosineScore: Float,
)

data class InferenceSessionSnapshot(
    val sessionId: String,
    val modality: ModelModality,
    val adapterId: String,
    val modelId: String?,
    val state: InferenceSessionState,
    val tokenBudget: Int,
    val maxMemoryBytes: Long,
    val elapsedMs: Long,
    val thermalLevel: ThermalPolicyLevel,
    val summary: String,
    val createdAtIso: String,
    val errorCode: ErrorCode? = null,
)

/**
 * Deterministic offline 128-dim L2-normalized feature-hash embedding engine (AI-05).
 *
 * Honesty note: This implements real local vector math, cosine similarity, and document reranking
 * with zero network calls or bundled weights. It is a deterministic lexical/n-gram baseline —
 * NOT a neural transformer embedding model.
 */
class LocalHashEmbeddingEngine(
    val dimensions: Int = DEFAULT_DIMENSIONS,
) {
    fun descriptor(): InferenceAdapterDescriptor = InferenceAdapterDescriptor(
        id = ADAPTER_ID,
        modality = ModelModality.EMBEDDING,
        backendKind = BackendKind.CPU,
        available = true,
        evidenceTier = EvidenceTier.CORRECT_EXECUTION,
        providerLabel = "droidnux-hash-128d (offline)",
        detail = "Deterministic 128-dim L2-normalized signed FNV-1a token/bigram projection baseline.",
        limitations = "Lexical/subword vector baseline only — not semantic neural transformer embeddings.",
    )

    fun embed(text: String): FloatArray {
        val vec = FloatArray(dimensions)
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return vec

        for (i in tokens.indices) {
            addHashedFeature(vec, tokens[i], weight = 1.0f)
            if (i + 1 < tokens.size) {
                addHashedFeature(vec, "${tokens[i]}_${tokens[i + 1]}", weight = 0.7f)
            }
            // Character 3-grams improve typo/Bangla morphology overlap offline.
            val tok = tokens[i]
            if (tok.length >= 3) {
                for (j in 0..tok.length - 3) {
                    addHashedFeature(vec, "#${tok.substring(j, j + 3)}", weight = 0.35f)
                }
            }
        }
        return normalizeL2(vec)
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 1e-12) 0f else (dot / denom).toFloat().coerceIn(-1f, 1f)
    }

    fun rerank(
        query: String,
        documents: List<Triple<String, String, String>>,
        topK: Int = 5,
    ): List<ScoredDocument> {
        val qVec = embed(query)
        return documents
            .map { (id, title, snippet) ->
                val dVec = embed("$title $snippet")
                ScoredDocument(
                    id = id,
                    title = title,
                    snippet = snippet,
                    cosineScore = cosineSimilarity(qVec, dVec),
                )
            }
            .sortedByDescending { it.cosineScore }
            .take(topK.coerceIn(1, documents.size.coerceAtLeast(1)))
    }

    private fun tokenize(input: String): List<String> = input
        .lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotBlank() }

    private fun addHashedFeature(vec: FloatArray, feature: String, weight: Float) {
        val h = fnv1a32(feature)
        val bucket = (h and 0x7FFFFFFF) % dimensions
        val sign = if ((h ushr 31) == 0) 1f else -1f
        vec[bucket] += sign * weight
    }

    private fun normalizeL2(vec: FloatArray): FloatArray {
        var sumSq = 0.0
        for (v in vec) sumSq += v * v
        if (sumSq <= 1e-12) return vec
        val inv = (1.0 / sqrt(sumSq)).toFloat()
        for (i in vec.indices) vec[i] *= inv
        return vec
    }

    private fun fnv1a32(text: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (ch in text) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return hash
    }

    companion object {
        const val ADAPTER_ID = "local-hash-embedding-128d"
        const val DEFAULT_DIMENSIONS = 128
    }
}

/**
 * Honest descriptors for unbundled neural modalities (AI-04, AI-06, AI-07, AI-08).
 * Never pretends an unbundled model runtime or hardware NPU SDK is active.
 */
object UnbundledAiAdapters {

    /** Honest one-line runtime description used in adapter details. */
    internal fun runtimeLabel(gpuOffloadBundled: Boolean): String = if (gpuOffloadBundled) {
        "CPU + ggml-vulkan GPU offload bundled"
    } else {
        "CPU only, no GPU offload in this build"
    }
    fun all(
        hasGgufInspected: Boolean,
        textRuntimeAvailable: Boolean = false,
        textRuntimeLabel: String = "unbundled (llama.cpp not included)",
        textGpuOffload: Boolean = false,
    ): List<InferenceAdapterDescriptor> = listOf(
        InferenceAdapterDescriptor(
            id = if (textRuntimeAvailable) "text-llama-cpp-cpu" else "text-gguf-unbundled",
            modality = ModelModality.TEXT,
            backendKind = BackendKind.CPU,
            available = textRuntimeAvailable,
            evidenceTier = if (textRuntimeAvailable) EvidenceTier.INITIALIZED else EvidenceTier.NONE,
            providerLabel = if (textRuntimeAvailable) {
                textRuntimeLabel
            } else {
                "unbundled (llama.cpp / LiteRT-LM not included)"
            },
            detail = when {
                textRuntimeAvailable && hasGgufInspected ->
                    "Offline llama.cpp v1.2.0 engine ready (${runtimeLabel(textGpuOffload)}). " +
                        "Load an imported GGUF model to run real token generation."
                textRuntimeAvailable ->
                    "Offline llama.cpp v1.2.0 engine ready (${runtimeLabel(textGpuOffload)}). " +
                        "Import a .gguf model via SAF to start local chat."
                hasGgufInspected ->
                    "GGUF v2/v3 header inspection active; neural token generation engine not yet bundled."
                else ->
                    "Import a .gguf file to inspect metadata headers; neural token generation engine not yet bundled."
            },
            limitations = if (textRuntimeAvailable) {
                if (textGpuOffload) {
                    "Requires user-supplied GGUF weights. Physical-device qualification required before claiming VERIFIED."
                } else {
                    "CPU backend active (ggml-vulkan GPU offload & NPU vendor SDK not yet enabled)."
                }
            } else {
                "No fake LLM responses generated. Requires future native runtime pack + model weights."
            },
        ),
        InferenceAdapterDescriptor(
            id = "vision-ocr-unbundled",
            modality = ModelModality.VISION_OCR,
            backendKind = BackendKind.CPU,
            available = false,
            evidenceTier = EvidenceTier.NONE,
            providerLabel = "unbundled (no OCR/VLM model)",
            detail = "Typed Vision/OCR adapter contract ready; zero camera permissions requested.",
            limitations = "Requires explicit user image selection and bundled/imported model pack.",
        ),
        InferenceAdapterDescriptor(
            id = "speech-audio-unbundled",
            modality = ModelModality.SPEECH_AUDIO,
            backendKind = BackendKind.CPU,
            available = false,
            evidenceTier = EvidenceTier.NONE,
            providerLabel = "unbundled (no STT/TTS model)",
            detail = "Typed offline speech/audio adapter contract ready; zero microphone permissions requested.",
            limitations = "Requires explicit opt-in audio input and future offline speech engine.",
        ),
        InferenceAdapterDescriptor(
            id = "multimodal-unbundled",
            modality = ModelModality.MULTIMODAL,
            backendKind = BackendKind.GPU,
            available = false,
            evidenceTier = EvidenceTier.NONE,
            providerLabel = "unbundled (no VLM/diffusion pipeline)",
            detail = "Multimodal pipeline interface ready behind Hardware RuntimeBroker.",
            limitations = "Each image/multimodal pipeline must be separately qualified before claiming support.",
        ),
    )
}

/**
 * Bounded, cancellable local inference session manager (AI-03).
 * Tracks redacted metadata only (zero raw prompt/document persistence in diagnostics).
 */
class InferenceSessionManager(
    val embeddingEngine: LocalHashEmbeddingEngine = LocalHashEmbeddingEngine(),
    private val clock: Clock = SystemClock,
) {
    private val sessions = mutableListOf<InferenceSessionSnapshot>()
    private val cancelledIds = mutableSetOf<String>()

    @Synchronized
    fun listSessions(): List<InferenceSessionSnapshot> = sessions.toList().asReversed()

    @Synchronized
    fun activeCount(): Int = sessions.count { it.state == InferenceSessionState.RUNNING }

    fun adapterDescriptors(
        hasGgufInspected: Boolean,
        textRuntimeAvailable: Boolean = false,
        textRuntimeLabel: String = "unbundled (llama.cpp not included)",
        textGpuOffload: Boolean = false,
    ): List<InferenceAdapterDescriptor> =
        listOf(embeddingEngine.descriptor()) + UnbundledAiAdapters.all(
            hasGgufInspected = hasGgufInspected,
            textRuntimeAvailable = textRuntimeAvailable,
            textRuntimeLabel = textRuntimeLabel,
            textGpuOffload = textGpuOffload,
        )

    fun runEmbeddingRerank(
        query: String,
        documents: List<Triple<String, String, String>>,
        topK: Int = 5,
        tokenBudget: Int = 512,
        maxMemoryBytes: Long = 64L * 1024L * 1024L,
        thermalLevel: ThermalPolicyLevel = ThermalPolicyLevel.NONE,
    ): AppResult<Pair<InferenceSessionSnapshot, List<ScoredDocument>>> {
        if (query.isBlank()) {
            return failure(ErrorCode.INFERENCE_BUDGET_EXCEEDED, "Query cannot be empty.")
        }
        val approxTokens = query.trim().split(Regex("\\s+")).size
        if (approxTokens > tokenBudget.coerceAtLeast(16)) {
            return failure(
                ErrorCode.INFERENCE_BUDGET_EXCEEDED,
                "Query token estimate ($approxTokens) exceeds session budget ($tokenBudget).",
            )
        }
        if (thermalLevel == ThermalPolicyLevel.CRITICAL || thermalLevel == ThermalPolicyLevel.EMERGENCY) {
            return failure(
                ErrorCode.COMPUTE_THERMAL_THROTTLED,
                "Inference paused due to device thermal state (${thermalLevel.name}).",
            )
        }

        val sessionId = "inf-${UUID.randomUUID().toString().take(8)}"
        val startNs = System.nanoTime()
        synchronized(this) {
            trimHistoryLocked()
            sessions += InferenceSessionSnapshot(
                sessionId = sessionId,
                modality = ModelModality.EMBEDDING,
                adapterId = embeddingEngine.descriptor().id,
                modelId = null,
                state = InferenceSessionState.RUNNING,
                tokenBudget = tokenBudget,
                maxMemoryBytes = maxMemoryBytes,
                elapsedMs = 0L,
                thermalLevel = thermalLevel,
                summary = "Reranking ${documents.size} local snippets",
                createdAtIso = clock.nowIsoUtc(),
            )
        }

        val wasCancelled = synchronized(this) { sessionId in cancelledIds }
        if (wasCancelled) {
            val done = finishLocked(
                sessionId,
                InferenceSessionState.CANCELLED,
                0L,
                "Cancelled before dispatch",
                ErrorCode.INFERENCE_CANCELLED,
            )
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.INFERENCE_CANCELLED,
                    message = "Session ${done?.sessionId ?: sessionId} cancelled.",
                    severity = ErrorSeverity.INFO,
                    subsystem = "inference-session",
                ),
            )
        }

        val ranked = embeddingEngine.rerank(query, documents, topK = topK)
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val topScore = ranked.firstOrNull()?.cosineScore ?: 0f
        val completed = finishLocked(
            sessionId,
            InferenceSessionState.COMPLETED,
            elapsedMs,
            "docs=${documents.size}; topK=${ranked.size}; topScore=${"%.3f".format(topScore)}; dim=${embeddingEngine.dimensions}",
            null,
        ) ?: return failure(ErrorCode.UNEXPECTED_ERROR, "Session state lost.")
        return AppResult.Success(completed to ranked)
    }

    @Synchronized
    fun cancelSession(sessionId: String): Boolean {
        cancelledIds += sessionId
        val idx = sessions.indexOfFirst { it.sessionId == sessionId }
        if (idx < 0) return false
        val cur = sessions[idx]
        if (cur.state == InferenceSessionState.RUNNING) {
            sessions[idx] = cur.copy(
                state = InferenceSessionState.CANCELLED,
                summary = "Cancelled by user",
                errorCode = ErrorCode.INFERENCE_CANCELLED,
            )
            return true
        }
        return false
    }

    @Synchronized
    private fun finishLocked(
        sessionId: String,
        state: InferenceSessionState,
        elapsedMs: Long,
        summary: String,
        errorCode: ErrorCode?,
    ): InferenceSessionSnapshot? {
        val idx = sessions.indexOfFirst { it.sessionId == sessionId }
        if (idx < 0) return null
        val updated = sessions[idx].copy(
            state = state,
            elapsedMs = elapsedMs,
            summary = summary,
            errorCode = errorCode,
        )
        sessions[idx] = updated
        return updated
    }

    private fun trimHistoryLocked() {
        while (sessions.size >= MAX_HISTORY) {
            sessions.removeAt(0)
        }
    }

    private fun failure(code: ErrorCode, message: String): AppResult.Failure = AppResult.Failure(
        DroidNuxError(
            code = code,
            message = message,
            severity = ErrorSeverity.WARNING,
            subsystem = "inference-session",
        ),
    )

    companion object {
        const val MAX_HISTORY = 24
        val DEFAULT_WORKSPACE_DOCS: List<Triple<String, String, String>> = listOf(
            Triple(
                "doc-pty",
                "Native Terminal & PTY",
                "Interactive POSIX PTY shell using Bionic sh, resize debounce, ANSI scrollback, Bangla IME composition, and Ctrl+C signal control.",
            ),
            Triple(
                "doc-gpu",
                "Vulkan SPIR-V GPU Compute",
                "Adreno Vulkan 1.3 compute queue dispatch with bit-exact vector transform verification and mandatory CPU baseline fallback.",
            ),
            Triple(
                "doc-sec",
                "Security & Permission Broker",
                "Offline-first Android app (network only behind an explicit opt-in), scoped SAF storage, Risk Tier R0-R4 approvals, and redacted diagnostics.",
            ),
            Triple(
                "doc-ai",
                "Local AI Model Registry",
                "Offline model catalogue with streaming SHA-256 provenance, GGUF v2/v3 header parser, bounded sessions, and prompt-injection defense.",
            ),
        )
    }
}

/**
 * Pure-Kotlin cosine similarity helper for real neural embeddings extracted via llama.cpp (AI-05).
 */
object NeuralCosineReranker {
    fun l2Normalize(vec: FloatArray): FloatArray {
        var sumSq = 0.0
        for (v in vec) sumSq += v.toDouble() * v.toDouble()
        val norm = kotlin.math.sqrt(sumSq)
        if (norm <= 1e-12) return vec.copyOf()
        return FloatArray(vec.size) { i -> (vec[i] / norm).toFloat() }
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val av = a[i].toDouble()
            val bv = b[i].toDouble()
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        val denom = kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB)
        return if (denom <= 1e-12) 0.0 else dot / denom
    }

    fun rerank(
        queryVector: FloatArray,
        documents: List<Triple<String, String, String>>,
        docVectors: List<FloatArray>,
        topK: Int = 4,
    ): List<ScoredDocument> {
        if (documents.size != docVectors.size) return emptyList()
        return documents.zip(docVectors)
            .map { (doc, vec) ->
                val (id, title, body) = doc
                val preview = body.take(120)
                ScoredDocument(
                    id = id,
                    title = title,
                    snippet = body.take(120),
                    cosineScore = cosineSimilarity(queryVector, vec).toFloat(),
                )
            }
            .sortedByDescending { it.cosineScore }
            .take(topK.coerceAtLeast(1))
    }
}
