package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.Clock
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BenchmarkWorkloadResult(
    @SerialName("workload_id") val workloadId: String,
    @SerialName("operation") val operation: ComputeOperation,
    @SerialName("backend_id") val backendId: String,
    @SerialName("provider_used") val providerUsed: String,
    @SerialName("evidence_tier") val evidenceTier: EvidenceTier,
    @SerialName("iterations") val iterations: Int,
    @SerialName("warmup_iterations") val warmupIterations: Int,
    @SerialName("median_ms") val medianMs: Double,
    @SerialName("p95_ms") val p95Ms: Double,
    @SerialName("throughput_label") val throughputLabel: String,
    @SerialName("estimated_buffer_bytes") val estimatedBufferBytes: Long,
    @SerialName("correct") val correct: Boolean,
    @SerialName("fallback_used") val fallbackUsed: Boolean,
    @SerialName("fallback_reason") val fallbackReason: String? = null,
    @SerialName("rss_delta_kb") val rssDeltaKb: Long? = null,
    @SerialName("error_message") val errorMessage: String? = null,
)

@Serializable
data class RuntimeBenchmarkReport(
    @SerialName("captured_at_epoch_ms") val capturedAtEpochMillis: Long,
    @SerialName("device_model") val deviceModel: String,
    @SerialName("android_api") val androidApi: Int,
    @SerialName("source_commit") val sourceCommit: String,
    @SerialName("thermal_before") val thermalBefore: ThermalPolicyLevel,
    @SerialName("thermal_after") val thermalAfter: ThermalPolicyLevel,
    @SerialName("methodology") val methodology: String,
    @SerialName("workloads") val workloads: List<BenchmarkWorkloadResult>,
    @SerialName("stability_passed") val stabilityPassed: Boolean,
    @SerialName("cancellation_latency_ok") val cancellationLatencyOk: Boolean,
    @SerialName("limitation") val limitation: String,
)

/**
 * Repeatable deterministic M3 benchmark & reliability suite (HW-03).
 *
 * Uses fixed deterministic inputs, warmup, median/p95 wall-clock timings,
 * bit-exact / tolerance output validation, repeated-exec stability, and
 * cancellation check. NEVER fabricates numbers or conflates synthetic kernels
 * with LLM inference.
 */
class RuntimeBenchmarkSuite(
    private val broker: RuntimeBroker,
    private val clock: Clock,
    private val nanoTimeProvider: () -> Long = System::nanoTime,
    private val rssKbProvider: () -> Long? = { null },
) {

    fun runStandardSuite(
        buildInfo: BuildInfo,
        deviceModel: String,
        androidApi: Int,
        thermalBeforeProvider: () -> ThermalPolicyLevel,
        thermalAfterProvider: () -> ThermalPolicyLevel,
        preference: BackendPreference = BackendPreference.AUTO,
        maxMemoryBytes: Long = ComputeExecutionRequest.DEFAULT_MAX_MEMORY_BYTES,
        vecSize: Int = 4096,
        dotSize: Int = 4096,
        gemmDim: Int = 32,
        iterations: Int = 5,
        warmup: Int = 2,
    ): RuntimeBenchmarkReport {
        val thermalBefore = thermalBeforeProvider()
        val results = mutableListOf<BenchmarkWorkloadResult>()

        // 1. Integer vector transform (also exercises Vulkan SPIR-V when PREFER_GPU or qualified)
        val vecIn = ComputeReferenceKernels.deterministicIntInput(vecSize)
        val expectedVec = (ComputeReferenceKernels.vecTransformI32(vecIn) as AppResult.Success).value
        results += runSingle(
            workloadId = "vec_transform_i32_${vecSize}",
            workload = ComputeWorkload.VecTransformI32(vecIn),
            preference = preference,
            thermal = thermalBefore,
            maxMemoryBytes = maxMemoryBytes,
            iterations = iterations,
            warmup = warmup,
            opsPerIteration = vecSize.toDouble() * 2.0,
            unitLabel = "MOps/s",
            validator = { out ->
                out is ComputeOutput.IntVector && out.data.contentEquals(expectedVec)
            },
        )

        // 2. Float32 dot product (CPU deterministic baseline)
        val dotA = ComputeReferenceKernels.deterministicFloatInput(dotSize, 0)
        val dotB = ComputeReferenceKernels.deterministicFloatInput(dotSize, 7)
        val expectedDot = (ComputeReferenceKernels.vecDotF32(dotA, dotB) as AppResult.Success).value
        results += runSingle(
            workloadId = "vec_dot_f32_${dotSize}",
            workload = ComputeWorkload.VecDotF32(dotA, dotB),
            preference = BackendPreference.CPU_ONLY,
            thermal = thermalBefore,
            maxMemoryBytes = maxMemoryBytes,
            iterations = iterations,
            warmup = warmup,
            opsPerIteration = dotSize.toDouble() * 2.0,
            unitLabel = "MFLOP/s",
            validator = { out ->
                out is ComputeOutput.FloatScalar && kotlin.math.abs(out.value - expectedDot) <= 1e-2f
            },
        )

        // 3. Float32 GEMM (CPU deterministic baseline)
        val matA = ComputeReferenceKernels.deterministicFloatInput(gemmDim * gemmDim, 1)
        val matB = ComputeReferenceKernels.deterministicFloatInput(gemmDim * gemmDim, 11)
        val expectedGemm = (ComputeReferenceKernels.gemmF32(gemmDim, gemmDim, gemmDim, matA, matB) as AppResult.Success).value
        results += runSingle(
            workloadId = "gemm_f32_${gemmDim}x${gemmDim}",
            workload = ComputeWorkload.GemmF32(gemmDim, gemmDim, gemmDim, matA, matB),
            preference = BackendPreference.CPU_ONLY,
            thermal = thermalBefore,
            maxMemoryBytes = maxMemoryBytes,
            iterations = iterations.coerceAtMost(5),
            warmup = warmup.coerceAtMost(2),
            opsPerIteration = 2.0 * gemmDim.toDouble() * gemmDim.toDouble() * gemmDim.toDouble(),
            unitLabel = "MFLOP/s",
            validator = { out ->
                if (out !is ComputeOutput.FloatMatrix || out.data.size != expectedGemm.size) {
                    false
                } else {
                    var ok = true
                    for (i in expectedGemm.indices) {
                        if (kotlin.math.abs(out.data[i] - expectedGemm[i]) > 1e-2f) {
                            ok = false
                            break
                        }
                    }
                    ok
                }
            },
        )

        // 4. Cancellation responsiveness check (must abort promptly without hanging)
        val cancelFlag = AtomicBoolean(true)
        val cancelRes = broker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(vecIn),
                preference = BackendPreference.CPU_ONLY,
                thermalLevel = thermalBefore,
                maxMemoryBytes = maxMemoryBytes,
                cancelled = cancelFlag,
            ),
        )
        val cancelOk = cancelRes is AppResult.Failure

        // 5. Repeated stability probe (10 consecutive vec_transform iterations)
        var stabilityOk = true
        repeat(10) {
            val r = broker.execute(
                ComputeExecutionRequest(
                    workload = ComputeWorkload.VecTransformI32(vecIn),
                    preference = preference,
                    thermalLevel = thermalBefore,
                    maxMemoryBytes = maxMemoryBytes,
                ),
            )
            if (r !is AppResult.Success || r.value.output !is ComputeOutput.IntVector ||
                !(r.value.output as ComputeOutput.IntVector).data.contentEquals(expectedVec)
            ) {
                stabilityOk = false
            }
        }

        val thermalAfter = thermalAfterProvider()
        return RuntimeBenchmarkReport(
            capturedAtEpochMillis = clock.nowEpochMillis(),
            deviceModel = deviceModel,
            androidApi = androidApi,
            sourceCommit = buildInfo.sourceCommit,
            thermalBefore = thermalBefore,
            thermalAfter = thermalAfter,
            methodology = "Deterministic inputs, warmup=$warmup, measured=$iterations iterations, monotonic nanoTime wall latency, median/p95, exact/1e-2 tolerance check.",
            workloads = results,
            stabilityPassed = stabilityOk && results.all { it.correct },
            cancellationLatencyOk = cancelOk,
            limitation = "Synthetic micro-benchmarks measure kernel/dispatch overhead only — NOT production LLM/vision inference throughput.",
        )
    }

    private fun runSingle(
        workloadId: String,
        workload: ComputeWorkload,
        preference: BackendPreference,
        thermal: ThermalPolicyLevel,
        maxMemoryBytes: Long,
        iterations: Int,
        warmup: Int,
        opsPerIteration: Double,
        unitLabel: String,
        validator: (ComputeOutput) -> Boolean,
    ): BenchmarkWorkloadResult {
        val rssBefore = rssKbProvider()
        repeat(warmup.coerceAtLeast(0)) {
            broker.execute(ComputeExecutionRequest(workload, preference, thermal, maxMemoryBytes))
        }

        val timingsMs = mutableListOf<Double>()
        var allCorrect = true
        var lastResult: ComputeExecutionResult? = null
        var firstError: String? = null
        var fallbackUsed = false
        var fallbackReason: String? = null

        repeat(iterations.coerceAtLeast(1)) {
            val t0 = nanoTimeProvider()
            val res = broker.execute(ComputeExecutionRequest(workload, preference, thermal, maxMemoryBytes))
            val dtMs = (nanoTimeProvider() - t0).coerceAtLeast(1L) / 1_000_000.0
            when (res) {
                is AppResult.Success -> {
                    timingsMs += dtMs
                    lastResult = res.value
                    if (!validator(res.value.output)) {
                        allCorrect = false
                        firstError = firstError ?: "Output validation mismatch"
                    }
                    if (res.value.fallback != null) {
                        fallbackUsed = true
                        fallbackReason = res.value.fallback!!.reason
                    }
                }
                is AppResult.Failure -> {
                    allCorrect = false
                    firstError = firstError ?: res.error.message
                }
            }
        }

        val rssAfter = rssKbProvider()
        val rssDelta = if (rssBefore != null && rssAfter != null) rssAfter - rssBefore else null
        val sorted = timingsMs.sorted()
        val medianMs = percentile(sorted, 0.50)
        val p95Ms = percentile(sorted, 0.95)
        val throughput = if (medianMs > 0.0) {
            val mOpsPerSec = (opsPerIteration / 1_000_000.0) / (medianMs / 1000.0)
            String.format(java.util.Locale.US, "%.2f %s", mOpsPerSec, unitLabel)
        } else {
            "N/A"
        }

        return BenchmarkWorkloadResult(
            workloadId = workloadId,
            operation = workload.operation,
            backendId = lastResult?.backendId ?: "none",
            providerUsed = lastResult?.providerUsed ?: "none",
            evidenceTier = lastResult?.evidenceTier ?: EvidenceTier.NONE,
            iterations = iterations,
            warmupIterations = warmup,
            medianMs = medianMs,
            p95Ms = p95Ms,
            throughputLabel = throughput,
            estimatedBufferBytes = workload.estimatedMemoryBytes,
            correct = allCorrect && sorted.isNotEmpty(),
            fallbackUsed = fallbackUsed,
            fallbackReason = fallbackReason,
            rssDeltaKb = rssDelta,
            errorMessage = firstError,
        )
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = (ceil(p * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }
}
