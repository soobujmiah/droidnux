package io.droidnux.core.hardware

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Status vocabulary for the expanded benchmark suite.
 *
 * - [VERIFIED]: the workload ran and its output matched the CPU reference implementation.
 * - [PASSED]: the case ran and its outcome was a policy/telemetry observation (thermal, reliability).
 * - [FAILED]: the workload ran but produced a wrong result or threw.
 * - [UNSUPPORTED]: this build/hardware genuinely cannot run the case (no kernel, no SDK).
 * - [UNAVAILABLE]: the capability is absent on the device or excluded by policy.
 * - [NOT_TESTED]: the case was deliberately skipped (heavy workload disabled, missing prerequisite).
 */
@Serializable
enum class BenchmarkStatus {
    VERIFIED,
    PASSED,
    FAILED,
    UNSUPPORTED,
    UNAVAILABLE,
    NOT_TESTED,
    ;

    val isConclusiveResult: Boolean get() = this == VERIFIED || this == PASSED
}

/** Categories are reported separately; DroidNux deliberately has no composite score. */
@Serializable
enum class BenchmarkCategory {
    CPU,
    GPU_COMPUTE,
    GPU_GRAPHICS,
    MEMORY,
    STORAGE,
    AI_INFERENCE,
    THERMAL,
    RELIABILITY,
}

/** Unit family, so FLOP/s is never presented as "operations per second" or vice versa. */
@Serializable
enum class BenchmarkMetric {
    OPERATIONS_PER_SECOND,
    FLOPS_PER_SECOND,
    BYTES_PER_SECOND,
    TOKENS_PER_SECOND,
    LATENCY_MS,
    RATIO,
    NONE,
}

@Serializable
data class BenchmarkCaseResult(
    @SerialName("case_id") val caseId: String,
    @SerialName("category") val category: BenchmarkCategory,
    @SerialName("title") val title: String,
    @SerialName("status") val status: BenchmarkStatus,
    @SerialName("backend_id") val backendId: String,
    @SerialName("provider") val provider: String,
    @SerialName("workload") val workload: String,
    @SerialName("metric") val metric: BenchmarkMetric,
    @SerialName("value") val value: Double,
    @SerialName("formatted_value") val formattedValue: String,
    @SerialName("statistics") val statistics: LatencyStatistics? = null,
    @SerialName("correct") val correct: Boolean = false,
    @SerialName("verified_execution") val verifiedExecution: Boolean = false,
    @SerialName("fallback_used") val fallbackUsed: Boolean = false,
    @SerialName("fallback_reason") val fallbackReason: String? = null,
    @SerialName("reason") val reason: String? = null,
    @SerialName("limitation") val limitation: String = "",
    @SerialName("metadata") val metadata: Map<String, String> = emptyMap(),
)

/** Environment metadata so any exported number can be tied back to the exact device and build. */
@Serializable
data class BenchmarkEnvironment(
    @SerialName("captured_at_epoch_ms") val capturedAtEpochMillis: Long,
    @SerialName("app_version") val appVersion: String,
    @SerialName("source_commit") val sourceCommit: String,
    @SerialName("device_model") val deviceModel: String,
    @SerialName("android_api") val androidApi: Int,
    @SerialName("primary_abi") val primaryAbi: String,
    @SerialName("cpu_cores") val cpuCores: Int,
    @SerialName("cpu_simd") val cpuSimd: String,
    @SerialName("gpu_renderer") val gpuRenderer: String,
    @SerialName("vulkan_api_version") val vulkanApiVersion: String,
    @SerialName("vulkan_device") val vulkanDevice: String,
    @SerialName("llm_runtime") val llmRuntime: String,
    @SerialName("thermal_before") val thermalBefore: String,
    @SerialName("thermal_after") val thermalAfter: String,
    @SerialName("available_ram_mb") val availableRamMb: Long,
    @SerialName("total_ram_mb") val totalRamMb: Long,
)

/**
 * Per-category summary. A category headline exists only when at least one case produced a real
 * measurement; otherwise the category carries the honest blocking status and reason.
 */
@Serializable
data class BenchmarkCategorySummary(
    @SerialName("category") val category: BenchmarkCategory,
    @SerialName("status") val status: BenchmarkStatus,
    @SerialName("headline_case_id") val headlineCaseId: String?,
    @SerialName("headline_metric") val headlineMetric: BenchmarkMetric,
    @SerialName("headline_value") val headlineValue: Double,
    @SerialName("formatted_headline") val formattedHeadline: String,
    @SerialName("case_count") val caseCount: Int,
    @SerialName("verified_count") val verifiedCount: Int,
    @SerialName("unsupported_count") val unsupportedCount: Int,
    @SerialName("note") val note: String,
)

/** Explicit, documented cross-backend comparison (never an opaque composite score). */
@Serializable
data class BenchmarkComparison(
    @SerialName("id") val id: String,
    @SerialName("left_case_id") val leftCaseId: String,
    @SerialName("right_case_id") val rightCaseId: String,
    @SerialName("ratio") val ratio: Double,
    @SerialName("formatted_ratio") val formattedRatio: String,
    @SerialName("interpretation") val interpretation: String,
)

@Serializable
data class ExtendedBenchmarkReport(
    @SerialName("schema_version") val schemaVersion: Int = SCHEMA_VERSION,
    @SerialName("environment") val environment: BenchmarkEnvironment,
    @SerialName("cases") val cases: List<BenchmarkCaseResult>,
    @SerialName("categories") val categories: List<BenchmarkCategorySummary>,
    @SerialName("comparisons") val comparisons: List<BenchmarkComparison> = emptyList(),
    @SerialName("cancellation_requested") val cancellationRequested: Boolean = false,
    @SerialName("cancellation_observed") val cancellationObserved: Boolean = false,
    @SerialName("cancelled_at_case") val cancelledAtCase: String? = null,
    @SerialName("total_duration_ms") val totalDurationMillis: Long = 0L,
    @SerialName("measurement_overhead_ms") val measurementOverheadMs: Double = 0.0,
    @SerialName("methodology") val methodology: String = "",
    @SerialName("limitations") val limitations: List<String> = emptyList(),
    @SerialName("scoring_policy") val scoringPolicy: String = SCORING_POLICY,
) {
    fun caseById(id: String): BenchmarkCaseResult? = cases.firstOrNull { it.caseId == id }

    fun casesOf(category: BenchmarkCategory): List<BenchmarkCaseResult> =
        cases.filter { it.category == category }

    val verifiedCount: Int get() = cases.count { it.status == BenchmarkStatus.VERIFIED }
    val failedCount: Int get() = cases.count { it.status == BenchmarkStatus.FAILED }
    val unsupportedCount: Int get() = cases.count { it.status == BenchmarkStatus.UNSUPPORTED }
    val unavailableCount: Int get() = cases.count { it.status == BenchmarkStatus.UNAVAILABLE }
    val notTestedCount: Int get() = cases.count { it.status == BenchmarkStatus.NOT_TESTED }

    companion object {
        const val SCHEMA_VERSION = 1
        const val SCORING_POLICY =
            "DroidNux reports each category separately and publishes no composite score: normalizing " +
                "CPU, GPU, memory, storage, AI and thermal results into one number would hide exactly " +
                "which capability is missing. Cross-backend ratios are only shown for the same workload."
    }
}

object BenchmarkScoring {

    /** One summary per category that has at least one case. */
    fun summarize(cases: List<BenchmarkCaseResult>): List<BenchmarkCategorySummary> {
        val out = mutableListOf<BenchmarkCategorySummary>()
        for (category in BenchmarkCategory.entries) {
            val ofCategory = cases.filter { it.category == category }
            if (ofCategory.isEmpty()) continue
            val measured = ofCategory.firstOrNull { it.status.isConclusiveResult }
            val verified = ofCategory.count { it.status == BenchmarkStatus.VERIFIED }
            val unsupported = ofCategory.count {
                it.status == BenchmarkStatus.UNSUPPORTED || it.status == BenchmarkStatus.UNAVAILABLE
            }
            val status = when {
                measured != null -> measured.status
                ofCategory.any { it.status == BenchmarkStatus.FAILED } -> BenchmarkStatus.FAILED
                ofCategory.all { it.status == BenchmarkStatus.NOT_TESTED } -> BenchmarkStatus.NOT_TESTED
                ofCategory.any { it.status == BenchmarkStatus.UNSUPPORTED } -> BenchmarkStatus.UNSUPPORTED
                else -> BenchmarkStatus.UNAVAILABLE
            }
            out += BenchmarkCategorySummary(
                category = category,
                status = status,
                headlineCaseId = measured?.caseId,
                headlineMetric = measured?.metric ?: BenchmarkMetric.NONE,
                headlineValue = measured?.value ?: 0.0,
                formattedHeadline = measured?.formattedValue ?: (ofCategory.firstOrNull()?.reason ?: "no measurement"),
                caseCount = ofCategory.size,
                verifiedCount = verified,
                unsupportedCount = unsupported,
                note = when {
                    measured != null -> "Headline = ${measured.title}."
                    unsupported > 0 -> "$unsupported case(s) cannot run in this build; see per-case reasons."
                    else -> "No case in this category produced a measurement."
                },
            )
        }
        return out
    }

    /** Same-workload comparisons only; never across unrelated workloads. */
    fun comparisons(cases: List<BenchmarkCaseResult>): List<BenchmarkComparison> {
        val out = mutableListOf<BenchmarkComparison>()
        fun add(
            id: String,
            left: BenchmarkCaseResult?,
            right: BenchmarkCaseResult?,
            label: String,
        ) {
            if (left == null || right == null) return
            if (left.value <= 0.0 || right.value <= 0.0) return
            if (left.metric != right.metric) return
            val ratio = left.value / right.value
            out += BenchmarkComparison(
                id = id,
                leftCaseId = left.caseId,
                rightCaseId = right.caseId,
                ratio = ratio,
                formattedRatio = BenchmarkFormat.ratio(ratio),
                interpretation = label,
            )
        }
        add(
            id = "cpu_vs_gpu_int_vector",
            left = cases.firstOrNull { it.caseId == "gpu_int_vector_65536_ops" },
            right = cases.firstOrNull { it.caseId == "cpu_int_vector_65536_ops" },
            label = "GPU integer-vector throughput relative to the CPU baseline at the same size (1.0× = parity).",
        )
        add(
            id = "cpu_single_vs_multi",
            left = cases.firstOrNull { it.caseId == "cpu_int_parallel_ops" },
            right = cases.firstOrNull { it.caseId == "cpu_int_single_thread_ops" },
            label = "Multi-thread integer throughput relative to single-thread (scaling factor).",
        )
        return out
    }
}
