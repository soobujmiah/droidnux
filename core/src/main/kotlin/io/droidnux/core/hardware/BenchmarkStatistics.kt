package io.droidnux.core.hardware

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Measurement statistics for the expanded benchmark suite.
 *
 * Every reported number must be reproducible: fixed workload, explicit warm-up, N measured
 * iterations and descriptive statistics. Nothing here is estimated or interpolated — with no samples
 * the result says "not measured" instead of zero.
 */
@Serializable
data class LatencyStatistics(
    @SerialName("sample_count") val sampleCount: Int,
    @SerialName("warmup_iterations") val warmupIterations: Int,
    @SerialName("median_ms") val medianMs: Double,
    @SerialName("mean_ms") val meanMs: Double,
    @SerialName("min_ms") val minMs: Double,
    @SerialName("max_ms") val maxMs: Double,
    @SerialName("p95_ms") val p95Ms: Double,
    @SerialName("stddev_ms") val stdDevMs: Double,
    @SerialName("cv_percent") val coefficientOfVariationPercent: Double,
) {
    val isUsable: Boolean get() = sampleCount > 0
}

object BenchmarkStatistics {

    /** Nearest-rank percentile over an ascending list (identical to the M3 suite result). */
    fun percentile(sortedAscending: List<Double>, p: Double): Double {
        if (sortedAscending.isEmpty()) return 0.0
        val clamped = p.coerceIn(0.0, 1.0)
        val index = (ceil(clamped * sortedAscending.size).toInt() - 1)
            .coerceIn(0, sortedAscending.lastIndex)
        return sortedAscending[index]
    }

    fun mean(values: List<Double>): Double =
        if (values.isEmpty()) 0.0 else values.sum() / values.size.toDouble()

    /** Sample standard deviation (n-1). Returns 0 for fewer than two samples. */
    fun standardDeviation(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val average = mean(values)
        var acc = 0.0
        for (value in values) {
            val delta = value - average
            acc += delta * delta
        }
        return sqrt(acc / (values.size - 1).toDouble())
    }

    fun coefficientOfVariationPercent(values: List<Double>): Double {
        val average = mean(values)
        if (values.size < 2 || abs(average) < 1e-12) return 0.0
        return (standardDeviation(values) / average) * 100.0
    }

    fun summarize(latenciesMs: List<Double>, warmupIterations: Int = 0): LatencyStatistics {
        if (latenciesMs.isEmpty()) {
            return LatencyStatistics(0, warmupIterations, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val sorted = latenciesMs.sorted()
        return LatencyStatistics(
            sampleCount = sorted.size,
            warmupIterations = warmupIterations,
            medianMs = percentile(sorted, 0.50),
            meanMs = mean(sorted),
            minMs = sorted.first(),
            maxMs = sorted.last(),
            p95Ms = percentile(sorted, 0.95),
            stdDevMs = standardDeviation(sorted),
            coefficientOfVariationPercent = coefficientOfVariationPercent(sorted),
        )
    }

    /** Median of an arbitrary (unsorted) list, used for distribution comparisons. */
    fun median(values: List<Double>): Double =
        if (values.isEmpty()) 0.0 else percentile(values.sorted(), 0.50)

    /**
     * Throughput from the median latency. The median (not the mean) is used so a single GC spike or
     * scheduler hiccup cannot inflate the reported rate.
     */
    fun throughputPerSecond(operationsPerIteration: Double, medianMs: Double): Double =
        if (medianMs <= 0.0) 0.0 else operationsPerIteration / (medianMs / 1000.0)

    /** Fixed overhead of the timing loop itself, so micro-benchmarks can report measurement noise. */
    fun measureLoopOverheadMs(nanoTime: () -> Long, iterations: Int = 200): Double {
        val samples = ArrayList<Double>(iterations)
        repeat(iterations) {
            val start = nanoTime()
            val end = nanoTime()
            samples += (end - start).coerceAtLeast(0L) / 1_000_000.0
        }
        return median(samples)
    }
}

/** Human-readable formatting that always names the unit family (never conflates ops with FLOPs). */
object BenchmarkFormat {

    fun perSecondValue(value: Double, metric: BenchmarkMetric): String {
        if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "not measured"
        val scaled = scalar(value)
        val unit = when (metric) {
            BenchmarkMetric.OPERATIONS_PER_SECOND -> "Ops/s"
            BenchmarkMetric.FLOPS_PER_SECOND -> "FLOP/s"
            BenchmarkMetric.BYTES_PER_SECOND -> "B/s"
            BenchmarkMetric.TOKENS_PER_SECOND -> "tok/s"
            else -> ""
        }
        return String.format(java.util.Locale.US, "%.2f %s%s", scaled.first, scaled.second, unit)
    }

    /**
     * Sub-millisecond results are printed in microseconds. Printing `0.000 ms` for a real 0.34 ms
     * measurement (the E6 export did exactly that for two rows) hides the number it claims to show.
     */
    fun latency(value: Double): String = when {
        value <= 0.0 -> "not measured"
        value < 0.001 -> String.format(java.util.Locale.US, "%.1f µs", value * 1_000.0)
        else -> String.format(java.util.Locale.US, "%.3f ms", value)
    }

    fun ratio(value: Double): String =
        if (value <= 0.0 || value.isNaN()) "n/a" else String.format(java.util.Locale.US, "%.2f×", value)

    fun percent(value: Double): String = String.format(java.util.Locale.US, "%.1f%%", value)

    fun format(value: Double, metric: BenchmarkMetric): String = when (metric) {
        BenchmarkMetric.LATENCY_MS -> latency(value)
        BenchmarkMetric.RATIO -> ratio(value)
        BenchmarkMetric.NONE -> String.format(java.util.Locale.US, "%.2f", value)
        else -> perSecondValue(value, metric)
    }

    private fun scalar(value: Double): Pair<Double, String> = when {
        value >= 1_000_000_000.0 -> value / 1_000_000_000.0 to "G"
        value >= 1_000_000.0 -> value / 1_000_000.0 to "M"
        value >= 1_000.0 -> value / 1_000.0 to "k"
        else -> value to ""
    }
}
