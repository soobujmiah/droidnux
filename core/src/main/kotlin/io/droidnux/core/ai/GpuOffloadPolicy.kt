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
     * usage is a multiple of the GGUF size, not one copy of it.
     *
     * Measured on the reference device (`25053RT47C`, Android 16, 11233 MB total RAM):
     * - E5: a 1918 MiB `llama-3.2-3b-q4_k_m` offloaded with 4191 MB free died ~20 s after load.
     * - E5: a 403 MiB `qwen2.5-0.5b-q4_0` offloaded from the same free RAM ran fine.
     * - E7: a 1100 MiB `qwen2.5-1.5b-instruct-q4_k_m` passed the old `2.0 x GGUF + 1024` gate
     *   (3155 MB required vs 3938 MB free) and the process was killed 9 s after load. That gate
     *   was therefore *not* conservative enough.
     *
     * `3.0 x GGUF + 1024 MB` reproduced all three observations with margin: 3 x 403 + 1024 = 2233
     * MB (allowed at 4191 MB free), 3 x 1100 + 1024 = 4324 MB (refused at 3938 MB free), so the
     * E7 crash cannot be planned again on this device.
     *
     * E19 revision (owner export E18): the 3.0x gate also refused the 1011 MiB Qwen2.5-1.5B-Q4_0
     * on every load (4072 MB required vs 3880-4005 MB free on the 11233 MB reference device), so
     * the 1.5B could *never* activate the GPU even when the user had explicitly opted in — the
     * "READY but never ACTIVE" report. The multiplier was therefore lowered to 2.25x + 768 MB:
     * 2.25 x 1011 + 768 = 3043 MB, so the 1.5B-Q4_0 may offload when ~3 GB is free, as measured
     * on the reference device in E18.
     *
     * E24 revision (owner device run E23 + direction): with the `6530e17a` pin the 0.5B model
     * produced coherent GPU output on the reference device (numerics verified for the sub-1 GiB
     * class), yet the 1.5B still never activated the GPU — the stacked cap + 2.25x gate kept
     * refusing it in practice. The multiplier therefore drops to 2.0x + 768 MB (1.5B-Q4_0 needs
     * ~2800 MB free, comfortably inside the ~3900 MB the device actually showed in E18/E19) and
     * [MAX_UNVERIFIED_OFFLOAD_MODEL_MB] rises to 2048 MiB, so the 3B Q4_K_M class (1918 MiB,
     * owner E23 report showed it refused by the old cap) may also attempt the GPU when the RAM
     * gate passes — the gate, not the cap, is the binding guard at that size (E5: the 1918 MiB
     * model died ~20 s after an offload at 4191 MB free; the 2.0x+768 gate demands 4618 MB for
     * it and would have refused that attempt). The E7 1100 MiB kill shape is likewise no longer
     * refused by the plan; it is guarded where it belongs — the load-time 48-token coherence
     * probe, the pre-touch crash latch, and this RAM gate — because a wrong plan now costs one
     * rejected probe and a CPU reload, not a garbage chat. Models >= 2048 MiB stay on CPU until
     * that size class is device-verified the same way.
     */
    const val OFFLOAD_PEAK_RAM_MULTIPLIER = 2.0
    const val OFFLOAD_RAM_HEADROOM_MB = 768L

    /**
     * Largest checkpoint (MiB) allowed to offload before its size class is device-verified.
     *
     * E7 proved the *small* checkpoint (403 MiB, `qwen2.5-0.5b`) could run on ggml-vulkan yet
     * produce non-word output on the Adreno 825 while the CPU reference on the same file was
     * coherent, so "it fits in RAM" was not evidence of correctness and the cap started at
     * 1024 MiB. E23 (pin `6530e17a`) then produced coherent GPU output for that sub-1 GiB class
     * on the reference device, so the cap rises to 2048 MiB: the 1.5B and 3B-Q4_K_M classes
     * may offload (still probe-verified on every load; the RAM gate is the binding guard at
     * 3B size) while larger classes stay on CPU until they earn the same verification.
     */
    const val MAX_UNVERIFIED_OFFLOAD_MODEL_MB = 2_048L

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
        if (modelSizeMb >= MAX_UNVERIFIED_OFFLOAD_MODEL_MB) {
            return GpuOffloadPlan(
                gpuLayers = 0,
                reason = "CPU only: a ${modelSizeMb} MB model is at or above the " +
                    "${MAX_UNVERIFIED_OFFLOAD_MODEL_MB} MB limit for GPU offload until that size class is " +
                    "verified on this device (larger size classes stay on CPU for now; the load-time probe " +
                    "and crash latch guard everything below the cap).",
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
