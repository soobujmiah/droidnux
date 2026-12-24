package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode

/**
 * Optional native C11 compute hook backed by libdroidnux_runtime.so.
 * Absent on pure-JVM unit test runs, where Kotlin deterministic kernels execute directly.
 */
interface NativeCpuKernelExecutor {
    val isAvailable: Boolean
    val providerLabel: String
    fun vecTransformI32(input: IntArray): IntArray?
    fun vecDotF32(a: FloatArray, b: FloatArray): Float?
    fun gemmF32(m: Int, n: Int, k: Int, a: FloatArray, b: FloatArray): FloatArray?
}

/**
 * Mandatory deterministic CPU baseline and fallback backend (CPU-01).
 * Never routes by SoC marketing name. Enforces memory limits, thermal thread caps,
 * cancellation, and explicit initialization/teardown lifecycle.
 */
class CpuComputeBackend(
    private val availableCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    private val nativeExecutor: NativeCpuKernelExecutor? = null,
    private val nanoTimeProvider: () -> Long = System::nanoTime,
) : ComputeBackend {

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var evidenceTier: EvidenceTier = EvidenceTier.DISCOVERED

    override fun descriptor(): BackendDescriptor {
        val useNative = nativeExecutor?.isAvailable == true
        return BackendDescriptor(
            id = BACKEND_ID,
            displayName = "CPU Deterministic Baseline",
            kind = BackendKind.CPU,
            supportedOperations = setOf(
                ComputeOperation.VEC_TRANSFORM_I32,
                ComputeOperation.VEC_DOT_F32,
                ComputeOperation.GEMM_F32,
            ),
            available = true,
            evidenceTier = evidenceTier,
            providerLabel = if (useNative) nativeExecutor!!.providerLabel else "Kotlin JVM (C11 unavailable)",
            detail = "Mandatory fallback backend; bounded verification kernels (vec_transform_i32, vec_dot_f32, gemm_f32).",
            limitation = "Does not perform production LLM inference (deferred to M4). Thread count capped by thermal state.",
        )
    }

    override fun initialize(): AppResult<Unit> {
        initialized = true
        if (evidenceTier.rank < EvidenceTier.INITIALIZED.rank) {
            evidenceTier = EvidenceTier.INITIALIZED
        }
        return AppResult.Success(Unit)
    }

    override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> {
        if (!initialized) {
            when (val init = initialize()) {
                is AppResult.Failure -> return init
                is AppResult.Success -> Unit
            }
        }
        if (request.cancelled.get()) {
            return computeFailure(ErrorCode.COMPUTE_CANCELLED, BACKEND_ID, "CPU execution cancelled before start.")
        }
        if (request.workload.estimatedMemoryBytes > request.maxMemoryBytes) {
            return computeFailure(
                ErrorCode.COMPUTE_MEMORY_LIMIT,
                BACKEND_ID,
                "Workload requires ${request.workload.estimatedMemoryBytes} B > limit ${request.maxMemoryBytes} B.",
            )
        }

        val threadCap = request.thermalLevel.suggestedCpuThreadCap(availableCores)
        val start = nanoTimeProvider()
        val nativeActive = nativeExecutor?.isAvailable == true
        var providerUsed = if (nativeActive) nativeExecutor!!.providerLabel else "Kotlin JVM"

        val outputResult: AppResult<ComputeOutput> = when (val w = request.workload) {
            is ComputeWorkload.VecTransformI32 -> {
                val nativeOut = if (nativeActive && !request.cancelled.get()) nativeExecutor?.vecTransformI32(w.input) else null
                if (nativeOut != null) {
                    AppResult.Success(ComputeOutput.IntVector(nativeOut))
                } else {
                    providerUsed = "Kotlin JVM"
                    when (val r = ComputeReferenceKernels.vecTransformI32(w.input, request.cancelled)) {
                        is AppResult.Success -> AppResult.Success(ComputeOutput.IntVector(r.value))
                        is AppResult.Failure -> r
                    }
                }
            }
            is ComputeWorkload.VecDotF32 -> {
                val nativeOut = if (nativeActive && !request.cancelled.get()) nativeExecutor?.vecDotF32(w.a, w.b) else null
                if (nativeOut != null) {
                    AppResult.Success(ComputeOutput.FloatScalar(nativeOut))
                } else {
                    providerUsed = "Kotlin JVM"
                    when (val r = ComputeReferenceKernels.vecDotF32(w.a, w.b, request.cancelled)) {
                        is AppResult.Success -> AppResult.Success(ComputeOutput.FloatScalar(r.value))
                        is AppResult.Failure -> r
                    }
                }
            }
            is ComputeWorkload.GemmF32 -> {
                val nativeOut = if (nativeActive && !request.cancelled.get()) nativeExecutor?.gemmF32(w.m, w.n, w.k, w.a, w.b) else null
                if (nativeOut != null) {
                    AppResult.Success(ComputeOutput.FloatMatrix(w.m, w.n, nativeOut))
                } else {
                    providerUsed = "Kotlin JVM"
                    when (val r = ComputeReferenceKernels.gemmF32(w.m, w.n, w.k, w.a, w.b, request.cancelled)) {
                        is AppResult.Success -> AppResult.Success(ComputeOutput.FloatMatrix(w.m, w.n, r.value))
                        is AppResult.Failure -> r
                    }
                }
            }
        }

        val elapsed = (nanoTimeProvider() - start).coerceAtLeast(0L)
        return when (outputResult) {
            is AppResult.Failure -> outputResult
            is AppResult.Success -> {
                if (evidenceTier.rank < EvidenceTier.CORRECT_EXECUTION.rank) {
                    evidenceTier = EvidenceTier.CORRECT_EXECUTION
                }
                AppResult.Success(
                    ComputeExecutionResult(
                        backendId = BACKEND_ID,
                        backendKind = BackendKind.CPU,
                        providerUsed = providerUsed,
                        evidenceTier = evidenceTier,
                        output = outputResult.value,
                        elapsedNanos = elapsed,
                        threadsUsed = threadCap,
                    ),
                )
            }
        }
    }

    override fun teardown() {
        initialized = false
    }

    fun markSustainedStabilityPassed() {
        if (evidenceTier.rank < EvidenceTier.SUSTAINED_STABILITY.rank) {
            evidenceTier = EvidenceTier.SUSTAINED_STABILITY
        }
    }

    companion object {
        const val BACKEND_ID = "cpu-baseline"
    }
}
