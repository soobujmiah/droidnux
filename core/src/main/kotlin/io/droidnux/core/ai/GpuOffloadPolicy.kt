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
     * process.
     */
    const val MAX_OFFLOAD_PARAMS_MILLIONS = 4096L

    /**
     * Peak-RAM multiple used to gate offload. ggml-vulkan keeps the model in device-local memory
     * **and** stages it through host-visible memory, plus KV cache and descriptor sets, so peak
     * usage is roughly twice the GGUF size. Measured on the reference device (`25053RT47C`,
     * 2026-12-25): a 1918 MiB `llama-3.2-3b-q4_k_m` offloaded with 4191 MB free RAM killed the app
     * ~20 s after load (the crash latch caught it), while a 403 MiB `qwen2.5-0.5b-q4_0` offloaded
     * from the same free RAM ran fine. `2.0 x GGUF + 1024 MB` reproduces both observations.
     */
    const val OFFLOAD_PEAK_RAM_MULTIPLIER = 2.0
    const val OFFLOAD_RAM_HEADROOM_MB = 1_024L

    /** Minimum free RAM needed to offload a model of [modelSizeMb] megabytes. */
    fun requiredFreeRamMb(modelSizeMb: Long): Long =
        if (modelSizeMb <= 0L) {
            0L
        } else {
            (modelSizeMb * OFFLOAD_PEAK_RAM_MULTIPLIER).toLong() + OFFLOAD_RAM_HEADROOM_MB
        }

    val CPU_ONLY = GpuOffloadPlan(gpuLayers = 0, reason = "CPU only (offload not requested).")

    fun plan(
        userOptIn: Boolean,
        guardAllowed: Boolean,
        runtimeSupportsGpuOffload: Boolean,
        modelParamsMillions: Long,
        modelSizeMb: Long = 0L,
        availableRamMb: Long = 0L,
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
        if (modelSizeMb > 0L && availableRamMb > 0L) {
            val required = requiredFreeRamMb(modelSizeMb)
            if (availableRamMb < required) {
                return GpuOffloadPlan(
                    gpuLayers = 0,
                    reason = "CPU only: GPU offload needs about ${required} MB free RAM for a " +
                        "${modelSizeMb} MB model (Vulkan keeps a device copy plus a host staging " +
                        "copy); device has ${availableRamMb} MB free. Load a smaller model or free RAM.",
                )
            }
        }
        val modelLabel = if (modelParamsMillions > 0L) "${modelParamsMillions}M params" else "unknown size"
        return GpuOffloadPlan(
            gpuLayers = FULL_OFFLOAD_LAYERS,
            reason = "GPU offload requested: $modelLabel → n_gpu_layers=$FULL_OFFLOAD_LAYERS (ggml-vulkan).",
        )
    }
}
