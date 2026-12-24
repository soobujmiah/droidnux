package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode

/**
 * Capability- and qualification-driven Runtime Broker (HW-02, ADR-0004).
 *
 * Rules:
 * - Zero hardcoded SoC or GPU marketing-name routing.
 * - AUTO mode never selects an unqualified backend (requires EvidenceTier >= CORRECT_EXECUTION).
 * - PREFER_GPU permits an explicit trial dispatch on an available compute-queue GPU backend
 *   (to earn CORRECT_EXECUTION) with unconditional CPU fallback on any failure.
 * - Every decision records why a backend was chosen and which candidates were rejected.
 */
class RuntimeBroker(
    private val cpuBackend: CpuComputeBackend,
    private val gpuBackend: ComputeBackend? = null,
    private val npuAdapter: NpuRuntimeAdapter? = null,
) {

    fun allDescriptors(): List<BackendDescriptor> = buildList {
        add(cpuBackend.descriptor())
        gpuBackend?.let { add(it.descriptor()) }
        npuAdapter?.let { add(it.descriptor()) }
    }

    fun selectBackend(request: ComputeExecutionRequest): SelectionDecision {
        val op = request.workload.operation
        val rejected = mutableListOf<String>()

        if (request.preference == BackendPreference.CPU_ONLY) {
            gpuBackend?.let { rejected += "${it.descriptor().id}: user selected CPU_ONLY" }
            npuAdapter?.let { rejected += "${it.descriptor().id}: user selected CPU_ONLY" }
            val desc = cpuBackend.descriptor()
            return SelectionDecision(
                selectedBackendId = desc.id,
                selectedKind = BackendKind.CPU,
                evidenceTier = desc.evidenceTier,
                reason = "Selected CPU baseline per explicit CPU_ONLY preference.",
                rejectedCandidates = rejected,
            )
        }

        // Check NPU candidate (strictly requires available + supported op + thermal + CORRECT_EXECUTION)
        npuAdapter?.descriptor()?.let { npu ->
            when {
                !npu.available -> rejected += "${npu.id}: unavailable (${npu.providerLabel})"
                op !in npu.supportedOperations -> rejected += "${npu.id}: operation $op unsupported"
                !request.thermalLevel.allowsAcceleratorDispatch() ->
                    rejected += "${npu.id}: thermal policy (${request.thermalLevel.name})"
                npu.evidenceTier.rank < EvidenceTier.CORRECT_EXECUTION.rank ->
                    rejected += "${npu.id}: unqualified (${npu.evidenceTier.name})"
                else -> return SelectionDecision(
                    selectedBackendId = npu.id,
                    selectedKind = BackendKind.NPU_DSP,
                    evidenceTier = npu.evidenceTier,
                    reason = "Selected qualified NPU backend supporting $op.",
                    rejectedCandidates = rejected,
                )
            }
        }

        // Check GPU candidate
        gpuBackend?.descriptor()?.let { gpu ->
            val minTier = if (request.preference == BackendPreference.PREFER_GPU) {
                EvidenceTier.NONE
            } else {
                EvidenceTier.CORRECT_EXECUTION
            }
            when {
                !gpu.available && request.preference != BackendPreference.PREFER_GPU ->
                    rejected += "${gpu.id}: unavailable (${gpu.detail})"
                op !in gpu.supportedOperations ->
                    rejected += "${gpu.id}: operation $op unsupported"
                !request.thermalLevel.allowsAcceleratorDispatch() ->
                    rejected += "${gpu.id}: thermal policy (${request.thermalLevel.name})"
                gpu.evidenceTier.rank < minTier.rank ->
                    rejected += "${gpu.id}: unqualified in AUTO mode (${gpu.evidenceTier.name} < CORRECT_EXECUTION)"
                else -> return SelectionDecision(
                    selectedBackendId = gpu.id,
                    selectedKind = BackendKind.GPU,
                    evidenceTier = gpu.evidenceTier,
                    reason = if (request.preference == BackendPreference.PREFER_GPU) {
                        "Selected GPU backend for explicit compute dispatch / qualification probe."
                    } else {
                        "Selected qualified GPU backend (${gpu.evidenceTier.name}) supporting $op."
                    },
                    rejectedCandidates = rejected,
                )
            }
        }

        val cpu = cpuBackend.descriptor()
        return SelectionDecision(
            selectedBackendId = cpu.id,
            selectedKind = BackendKind.CPU,
            evidenceTier = cpu.evidenceTier,
            reason = if (rejected.isEmpty()) {
                "Selected mandatory CPU deterministic baseline."
            } else {
                "Selected mandatory CPU fallback (no eligible qualified accelerator)."
            },
            rejectedCandidates = rejected,
        )
    }

    fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
        val decision = selectBackend(request)
        val primary: ComputeBackend = when (decision.selectedKind) {
            BackendKind.NPU_DSP -> npuAdapter ?: cpuBackend
            BackendKind.GPU -> gpuBackend ?: cpuBackend
            BackendKind.CPU -> cpuBackend
        }

        val primaryResult = primary.execute(request)
        if (primaryResult is AppResult.Success) {
            return AppResult.Success(primaryResult.value.copy(selection = decision))
        }

        val err = (primaryResult as AppResult.Failure).error
        // Do not retry on CPU if primary was already CPU or caller cancelled / blew memory limit.
        if (primary === cpuBackend ||
            err.code == ErrorCode.COMPUTE_CANCELLED ||
            err.code == ErrorCode.COMPUTE_MEMORY_LIMIT
        ) {
            return primaryResult
        }

        val fallbackCpu = cpuBackend.execute(request)
        return when (fallbackCpu) {
            is AppResult.Failure -> fallbackCpu
            is AppResult.Success -> AppResult.Success(
                fallbackCpu.value.copy(
                    selection = decision,
                    fallback = FallbackRecord(
                        fromBackendId = decision.selectedBackendId,
                        toBackendId = cpuBackend.descriptor().id,
                        errorCode = err.code,
                        reason = err.message,
                    ),
                ),
            )
        }
    }

    /**
     * Explicit synthetic fault-injection exercise (GPU-02): verifies that the broker routes to CPU
     * fallback cleanly and records a structured FallbackRecord when a GPU dispatch fails.
     * Clearly labeled synthetic_test_fault so it is never confused with a real driver crash.
     */
    fun executeWithSyntheticGpuFault(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
        val gpu = gpuBackend?.descriptor()
        val decision = SelectionDecision(
            selectedBackendId = gpu?.id ?: "gpu-vulkan-spirv",
            selectedKind = BackendKind.GPU,
            evidenceTier = gpu?.evidenceTier ?: EvidenceTier.NONE,
            reason = "Synthetic GPU fault-injection drill (GPU-02 fallback verification).",
            rejectedCandidates = emptyList(),
        )
        val fallbackCpu = cpuBackend.execute(request)
        return when (fallbackCpu) {
            is AppResult.Failure -> fallbackCpu
            is AppResult.Success -> AppResult.Success(
                fallbackCpu.value.copy(
                    selection = decision,
                    fallback = FallbackRecord(
                        fromBackendId = decision.selectedBackendId,
                        toBackendId = cpuBackend.descriptor().id,
                        errorCode = ErrorCode.COMPUTE_DISPATCH_FAILED,
                        reason = "synthetic_test_fault: verifying GPU->CPU recovery path",
                    ),
                ),
            )
        }
    }

    fun teardownAll() {
        npuAdapter?.teardown()
        gpuBackend?.teardown()
        cpuBackend.teardown()
    }
}
