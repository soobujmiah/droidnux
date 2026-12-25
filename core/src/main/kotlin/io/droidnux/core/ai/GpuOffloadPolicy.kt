package io.droidnux.core.ai

/**
 * GPU-04: decides how many model layers to hand to ggml-vulkan (llama.cpp `n_gpu_layers`).
 *
 * Pure and storage-free so the decision is unit-testable on the JVM: the ViewModel feeds in the
 * user opt-in, the [GpuOffloadGuard] decision and the model size, and the result is exactly the
 * integer that reaches `llama_model_default_params().n_gpu_layers`.
 *
 * Every non-offloading outcome carries a human-readable [Plan.reason] so a `backend=CPU` benchmark
 * row can explain itself instead of looking like an unexplained failure.
 */
data class GpuOffloadPlan(
    /** Layers requested from ggml-vulkan; 0 means CPU-only. */
    val gpuLayers: Int,
    val reason: String,
) {
    val offloads: Boolean get() = gpuLayers > 0
}

object GpuOffloadPolicy {

    /**
     * llama.cpp treats any `n_gpu_layers >=` the model's layer count as "offload everything";
     * 99 clears every current 0.5B-70B architecture without hard-coding a layer count.
     */
    const val FULL_OFFLOAD_LAYERS = 99

    /**
     * Above this many parameters the weights no longer fit comfortably in the shared GPU/CPU
     * memory budget of a phone, so offload is refused rather than letting the driver OOM-kill the
     * process. The 630M model measured on the SM8750 device is far below the cap.
     */
    const val MAX_OFFLOAD_PARAMS_MILLIONS = 4096L

    val CPU_ONLY = GpuOffloadPlan(gpuLayers = 0, reason = "CPU only (offload not requested).")

    fun plan(
        userOptIn: Boolean,
        guardAllowed: Boolean,
        runtimeSupportsGpuOffload: Boolean,
        modelParamsMillions: Long,
    ): GpuOffloadPlan {
        if (!runtimeSupportsGpuOffload) {
            return GpuOffloadPlan(
                gpuLayers = 0,
                reason = "CPU only: this build has no ggml-vulkan backend (GPU-04 not bundled).",
            )
        }
        if (!userOptIn) {
            return GpuOffloadPlan(
                gpuLayers = 0,
                reason = "CPU only: GPU LLM offload is off by user setting (opt-in required).",
            )
        }
        if (!guardAllowed) {
            return GpuOffloadPlan(
                gpuLayers = 0,
                reason = "CPU only: GpuOffloadGuard latch blocks offload (previous GPU crash/failure).",
            )
        }
        if (modelParamsMillions > MAX_OFFLOAD_PARAMS_MILLIONS) {
            return GpuOffloadPlan(
                gpuLayers = 0,
                reason = "CPU only: ${modelParamsMillions}M params exceeds the ${MAX_OFFLOAD_PARAMS_MILLIONS}M " +
                    "GPU offload budget.",
            )
        }
        val modelLabel = if (modelParamsMillions > 0L) "${modelParamsMillions}M params" else "unknown size"
        return GpuOffloadPlan(
            gpuLayers = FULL_OFFLOAD_LAYERS,
            reason = "GPU offload requested: $modelLabel → n_gpu_layers=$FULL_OFFLOAD_LAYERS (ggml-vulkan).",
        )
    }
}
