package io.droidnux.core.ai

/**
 * AI-12 (E21): static backend-compatibility pre-flight for a model file on this device.
 *
 * Pure, side-effect-free estimation from what is known before any load is attempted: the
 * GGUF header category (or the store entry's category), the exact file size when known, and
 * the device RAM snapshot. It answers the owner's practical questions — will this load at
 * all, should it run on GPU or CPU here, and when is the runtime simply not bundled yet —
 * using the SAME numbers the runtime enforces ([GpuOffloadPolicy]'s 2.25x + 768 MB gate and
 * the <1 GiB unverified-offload cap), so the prediction and the load-time refusal can never
 * silently disagree.
 *
 * This is a pre-flight estimate, not a guarantee: the load-time coherence probe and the
 * crash latch remain the authority for GPU numerics (GPU-07), and free RAM at load time
 * can differ from the snapshot taken here.
 */
enum class CompatibilityVerdict {
    /** Policy-eligible for Vulkan offload on this device right now; GPU is the recommendation. */
    GPU_RECOMMENDED,

    /** Loads and runs, but on CPU here (GPU not bundled, over the size cap, or RAM headroom low). */
    CPU_ONLY,

    /** The bundled runtimes cannot execute this category yet (embedding engine, vision, diffusion, ONNX…). */
    RUNTIME_PLANNED,

    /** Estimated CPU load footprint approaches total device RAM; loading would likely fail or thrash. */
    TOO_LARGE_FOR_RAM,
}

/** Machine-readable explanation codes behind a [CompatibilityVerdict]. */
enum class CompatibilityReason {
    GPU_GATE_OK,
    GPU_SIZE_OVER_CAP,
    GPU_RAM_HEADROOM_LOW,
    GPU_NOT_BUNDLED,
    SIZE_UNKNOWN,
    CATEGORY_UNKNOWN,
    EMBEDDING_RUNTIME,
    VISION_PROJECTOR_RUNTIME,
    DIFFUSION_RUNTIME,
    OTHER_RUNTIME_PLANNED,
    ESTIMATED_RAM_OVER_FREE,
}

data class ModelCompatibility(
    val verdict: CompatibilityVerdict,
    /** `GPU`, `CPU`, `PLANNED`, or `NONE` (too large to load anywhere right now). */
    val recommendedBackend: String,
    /** Rough CPU-load footprint: weights x1.3 plus a 384 MB KV/runtime allowance. Null when unknown. */
    val estimatedCpuRamMb: Long? = null,
    /** Free RAM [GpuOffloadPolicy] demands before it will offload this file. Null when not applicable. */
    val gpuRequiredFreeRamMb: Long? = null,
    val reasons: List<CompatibilityReason> = emptyList(),
)

object ModelCompatibilityEstimator {

    /** Allowance in MB on top of the 1.3x weights factor, for KV cache + runtime overhead at 8k ctx. */
    private const val CPU_LOAD_ALLOWANCE_MB = 384L

    fun estimate(
        category: GgufModelCategory?,
        isLlamaLoadable: Boolean,
        fileBytes: Long?,
        totalRamMb: Long,
        availableRamMb: Long,
        gpuBundled: Boolean,
    ): ModelCompatibility {
        val freeRamMb = when {
            availableRamMb > 0L -> availableRamMb
            totalRamMb > 0L -> totalRamMb * 35L / 100L
            else -> 0L
        }

        // Categories the llama.cpp runtime in this build cannot execute yet are honest
        // "runtime planned" answers regardless of size — never a backend recommendation.
        val plannedReason = when {
            category == GgufModelCategory.EMBEDDING -> CompatibilityReason.EMBEDDING_RUNTIME
            category == GgufModelCategory.VLM_MMPROJ -> CompatibilityReason.VISION_PROJECTOR_RUNTIME
            category == GgufModelCategory.DIFFUSION_SD -> CompatibilityReason.DIFFUSION_RUNTIME
            !isLlamaLoadable -> CompatibilityReason.OTHER_RUNTIME_PLANNED
            else -> null
        }
        if (plannedReason != null) {
            return ModelCompatibility(
                verdict = CompatibilityVerdict.RUNTIME_PLANNED,
                recommendedBackend = "PLANNED",
                reasons = listOf(plannedReason),
            )
        }

        val reasons = mutableListOf<CompatibilityReason>()
        if (category == null || category == GgufModelCategory.UNKNOWN) {
            reasons += CompatibilityReason.CATEGORY_UNKNOWN
        }

        if (fileBytes == null || fileBytes <= 0L) {
            reasons += CompatibilityReason.SIZE_UNKNOWN
            if (!gpuBundled) reasons += CompatibilityReason.GPU_NOT_BUNDLED
            return ModelCompatibility(
                verdict = CompatibilityVerdict.CPU_ONLY,
                recommendedBackend = "CPU",
                reasons = reasons,
            )
        }

        val sizeMb = (fileBytes / (1024L * 1024L)).coerceAtLeast(1L)
        val estimatedCpuRamMb = sizeMb * 13L / 10L + CPU_LOAD_ALLOWANCE_MB
        val gpuGateMb = GpuOffloadPolicy.requiredFreeRamMb(sizeMb)

        // Weights are mmap'd, so file pages are reclaimable under pressure: what matters for
        // "will it load at all" is the footprint vs TOTAL RAM, not vs the momentary free-RAM
        // snapshot (Android file cache makes free RAM look scarcer than it is). GPU eligibility
        // below still uses free RAM, because the offload gate is an allocation guarantee.
        val ramCeilingMb = if (totalRamMb > 0L) totalRamMb * 9L / 10L else freeRamMb
        if (ramCeilingMb > 0L && estimatedCpuRamMb > ramCeilingMb) {
            reasons += CompatibilityReason.ESTIMATED_RAM_OVER_FREE
            return ModelCompatibility(
                verdict = CompatibilityVerdict.TOO_LARGE_FOR_RAM,
                recommendedBackend = "NONE",
                estimatedCpuRamMb = estimatedCpuRamMb,
                gpuRequiredFreeRamMb = gpuGateMb,
                reasons = reasons,
            )
        }

        val overGpuSizeCap = sizeMb >= GpuOffloadPolicy.MAX_UNVERIFIED_OFFLOAD_MODEL_MB
        val gpuEligible = gpuBundled && !overGpuSizeCap && (freeRamMb <= 0L || gpuGateMb <= freeRamMb)
        if (gpuEligible) {
            reasons += CompatibilityReason.GPU_GATE_OK
            return ModelCompatibility(
                verdict = CompatibilityVerdict.GPU_RECOMMENDED,
                recommendedBackend = "GPU",
                estimatedCpuRamMb = estimatedCpuRamMb,
                gpuRequiredFreeRamMb = gpuGateMb,
                reasons = reasons,
            )
        }

        if (!gpuBundled) reasons += CompatibilityReason.GPU_NOT_BUNDLED
        if (overGpuSizeCap) {
            reasons += CompatibilityReason.GPU_SIZE_OVER_CAP
        } else if (gpuBundled && freeRamMb > 0L && gpuGateMb > freeRamMb) {
            reasons += CompatibilityReason.GPU_RAM_HEADROOM_LOW
        }
        return ModelCompatibility(
            verdict = CompatibilityVerdict.CPU_ONLY,
            recommendedBackend = "CPU",
            estimatedCpuRamMb = estimatedCpuRamMb,
            gpuRequiredFreeRamMb = gpuGateMb,
            reasons = reasons,
        )
    }

    /** Store-card convenience mapping: a [StoreEntry] category maps to the GGUF-side estimate. */
    fun forStoreEntry(
        entry: StoreEntry,
        totalRamMb: Long,
        availableRamMb: Long,
        gpuBundled: Boolean,
    ): ModelCompatibility = when (entry.category) {
        StoreCategory.LLM_LLAMA -> estimate(
            GgufModelCategory.LLM, true, entry.sizeBytes, totalRamMb, availableRamMb, gpuBundled,
        )
        StoreCategory.EMBEDDING -> estimate(
            GgufModelCategory.EMBEDDING, false, entry.sizeBytes, totalRamMb, availableRamMb, gpuBundled,
        )
        StoreCategory.VISION -> estimate(
            GgufModelCategory.VLM_MMPROJ, false, entry.sizeBytes, totalRamMb, availableRamMb, gpuBundled,
        )
        StoreCategory.DIFFUSION -> estimate(
            GgufModelCategory.DIFFUSION_SD, false, entry.sizeBytes, totalRamMb, availableRamMb, gpuBundled,
        )
        StoreCategory.ONNX, StoreCategory.TFLITE -> estimate(
            null, false, entry.sizeBytes, totalRamMb, availableRamMb, gpuBundled,
        )
    }
}
