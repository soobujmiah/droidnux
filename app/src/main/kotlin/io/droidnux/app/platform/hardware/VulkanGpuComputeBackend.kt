package io.droidnux.app.platform.hardware

import io.droidnux.core.hardware.BackendDescriptor
import io.droidnux.core.hardware.BackendKind
import io.droidnux.core.hardware.ComputeBackend
import io.droidnux.core.hardware.ComputeExecutionRequest
import io.droidnux.core.hardware.ComputeExecutionResult
import io.droidnux.core.hardware.ComputeOperation
import io.droidnux.core.hardware.ComputeOutput
import io.droidnux.core.hardware.ComputeReferenceKernels
import io.droidnux.core.hardware.ComputeWorkload
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.VulkanDiscoveryInfo
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity

/**
 * Isolated Vulkan compute backend executing the precompiled offline SPIR-V 1.0 kernel (GPU-01, GPU-02).
 *
 * Guarantees:
 * - Zero shaderc or runtime shader compiler bundled.
 * - Never classifies a graphics-only Vulkan queue as compute-capable.
 * - Validates every readback element bit-exact against reference CPU math before promoting to CORRECT_EXECUTION.
 * - Propagates explicit error codes so RuntimeBroker falls back deterministically to CPU.
 */
class VulkanGpuComputeBackend(
    private val spirvLoader: () -> ByteArray?,
    private val vulkanProbeProvider: () -> VulkanDiscoveryInfo,
    private val vulkanExecProvider: (ByteArray, IntArray) -> VulkanExecOutcome,
    private val nanoTimeProvider: () -> Long = System::nanoTime,
) : ComputeBackend {

    @Volatile
    private var lastProbe: VulkanDiscoveryInfo = VulkanDiscoveryInfo(
        loaderPresent = false,
        instanceCreated = false,
        deviceCount = 0,
    )

    @Volatile
    private var cachedSpirv: ByteArray? = null

    @Volatile
    private var evidenceTier: EvidenceTier = EvidenceTier.NONE

    @Volatile
    var lastError: String? = null
        private set

    fun lastDiscovery(): VulkanDiscoveryInfo = lastProbe

    /**
     * Reflects read-only hardware discovery without initializing the pipeline or
     * altering evidenceTier, so diagnostic reports never falsely say "unavailable"
     * when a Vulkan compute queue was discovered but not yet verified.
     */
    fun syncDiscovery(info: VulkanDiscoveryInfo) {
        if (evidenceTier.rank < EvidenceTier.INITIALIZED.rank) {
            lastProbe = info
            if (info.canAttemptComputeDispatch() && evidenceTier == EvidenceTier.NONE) {
                evidenceTier = EvidenceTier.DISCOVERED
            }
        }
    }

    override fun descriptor(): BackendDescriptor {
        val probe = lastProbe
        val available = probe.canAttemptComputeDispatch() && cachedSpirv != null
        return BackendDescriptor(
            id = BACKEND_ID,
            displayName = "Vulkan Compute (Minimal SPIR-V)",
            kind = BackendKind.GPU,
            supportedOperations = setOf(ComputeOperation.VEC_TRANSFORM_I32),
            available = available,
            evidenceTier = evidenceTier,
            providerLabel = if (probe.deviceName.isNotBlank()) {
                "Vulkan ${probe.apiVersion} (${probe.deviceName})"
            } else {
                "Vulkan 1.x Compute"
            },
            detail = when {
                evidenceTier >= EvidenceTier.CORRECT_EXECUTION ->
                    "Verified bit-exact SPIR-V dispatch on ${probe.deviceName} (driver=${probe.driverVersion})."
                available ->
                    "Compute queue discovered; pending dispatch verification."
                probe.canAttemptComputeDispatch() && cachedSpirv == null ->
                    "Compute queue discovered; not yet initialized (run Prefer GPU -> Verify Compute)."
                probe.graphicsQueueSupported && !probe.computeQueueSupported ->
                    "Graphics queue only — NOT classified as GPU compute capable."
                else ->
                    lastError ?: probe.probeError ?: "Vulkan compute unavailable."
            },
            limitation = "M3 supports VEC_TRANSFORM_I32 via precompiled 848 B SPIR-V 1.0 kernel only (no shaderc). Requires physical device execution for qualification.",
        )
    }

    override fun initialize(): AppResult<Unit> {
        lastProbe = vulkanProbeProvider()
        if (!lastProbe.canAttemptComputeDispatch()) {
            val msg = lastProbe.probeError
                ?: if (lastProbe.graphicsQueueSupported) {
                    "Vulkan graphics queue present, but no compute queue available"
                } else {
                    "Vulkan compute queue unavailable"
                }
            lastError = msg
            evidenceTier = EvidenceTier.NONE
            return gpuError(ErrorCode.COMPUTE_BACKEND_UNAVAILABLE, msg)
        }
        evidenceTier = EvidenceTier.DISCOVERED
        val spv = spirvLoader()
        if (spv == null || spv.size < 20) {
            lastError = "Precompiled SPIR-V kernel asset missing or empty"
            return gpuError(ErrorCode.COMPUTE_SPIRV_INVALID, lastError!!)
        }
        cachedSpirv = spv
        evidenceTier = EvidenceTier.INITIALIZED
        lastError = null
        return AppResult.Success(Unit)
    }

    override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
        if (request.cancelled.get()) {
            return gpuError(ErrorCode.COMPUTE_CANCELLED, "Vulkan compute cancelled before dispatch.")
        }
        if (request.workload.estimatedMemoryBytes > request.maxMemoryBytes) {
            return gpuError(ErrorCode.COMPUTE_MEMORY_LIMIT, "Workload exceeds compute memory budget.")
        }
        if (!request.thermalLevel.allowsAcceleratorDispatch()) {
            return gpuError(
                ErrorCode.COMPUTE_THERMAL_THROTTLED,
                "Accelerator dispatch blocked due to thermal state ${request.thermalLevel.name}.",
            )
        }
        val vec = request.workload as? ComputeWorkload.VecTransformI32
            ?: return gpuError(
                ErrorCode.COMPUTE_BACKEND_UNAVAILABLE,
                "Vulkan minimal SPIR-V kernel supports VEC_TRANSFORM_I32 only (got ${request.workload.operation}).",
            )

        if (cachedSpirv == null || !lastProbe.canAttemptComputeDispatch()) {
            when (val init = initialize()) {
                is AppResult.Failure -> return init
                is AppResult.Success -> Unit
            }
        }
        val spv = checkNotNull(cachedSpirv)

        val start = nanoTimeProvider()
        val outcome = vulkanExecProvider(spv, vec.input)
        val elapsed = (nanoTimeProvider() - start).coerceAtLeast(0L)

        val gpuOut = outcome.output
        if (gpuOut == null || gpuOut.size != vec.input.size) {
            val errMsg = outcome.error ?: "Vulkan compute returned null or wrong-length buffer"
            lastError = errMsg
            val code = when {
                errMsg.contains("rc=-2") -> ErrorCode.COMPUTE_SPIRV_INVALID
                errMsg.contains("rc=-7") -> ErrorCode.COMPUTE_SYNC_FAILED
                errMsg.contains("rc=-6") -> ErrorCode.COMPUTE_MEMORY_LIMIT
                errMsg.contains("rc=-3") || errMsg.contains("rc=-4") -> ErrorCode.COMPUTE_BACKEND_UNAVAILABLE
                else -> ErrorCode.COMPUTE_DISPATCH_FAILED
            }
            return gpuError(code, errMsg)
        }

        // Strict output validation against deterministic CPU math before claiming CORRECT_EXECUTION.
        for (i in vec.input.indices) {
            val expected = ComputeReferenceKernels.vecTransformElement(vec.input[i])
            if (gpuOut[i] != expected) {
                val mismatch = "GPU output mismatch at index $i: expected=$expected actual=${gpuOut[i]}"
                lastError = mismatch
                return gpuError(ErrorCode.COMPUTE_VALIDATION_FAILED, mismatch)
            }
        }

        if (evidenceTier.rank < EvidenceTier.CORRECT_EXECUTION.rank) {
            evidenceTier = EvidenceTier.CORRECT_EXECUTION
        }
        lastError = null
        return AppResult.Success(
            ComputeExecutionResult(
                backendId = BACKEND_ID,
                backendKind = BackendKind.GPU,
                providerUsed = "Vulkan ${lastProbe.apiVersion} (${lastProbe.deviceName})",
                evidenceTier = evidenceTier,
                output = ComputeOutput.IntVector(gpuOut),
                elapsedNanos = elapsed,
                threadsUsed = 1,
            ),
        )
    }

    override fun teardown() {
        cachedSpirv = null
    }

    fun markSustainedStabilityPassed() {
        if (evidenceTier.rank < EvidenceTier.SUSTAINED_STABILITY.rank) {
            evidenceTier = EvidenceTier.SUSTAINED_STABILITY
        }
    }

    private fun gpuError(code: ErrorCode, message: String) = AppResult.Failure(
        DroidNuxError(
            code = code,
            message = message,
            severity = ErrorSeverity.WARNING,
            subsystem = BACKEND_ID,
            recoverable = true,
        ),
    )

    companion object {
        const val BACKEND_ID = "gpu-vulkan-spirv"
    }
}
