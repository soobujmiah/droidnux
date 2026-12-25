package io.droidnux.core.hardware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkStatisticsTest {

    @Test
    fun percentileUsesNearestRank() {
        val values = listOf(1.0, 2.0, 3.0, 4.0)
        assertEquals(2.0, BenchmarkStatistics.percentile(values, 0.50), 1e-9)
        assertEquals(4.0, BenchmarkStatistics.percentile(values, 0.95), 1e-9)
        assertEquals(1.0, BenchmarkStatistics.percentile(values, 0.0), 1e-9)
        assertEquals(0.0, BenchmarkStatistics.percentile(emptyList(), 0.5), 1e-9)
    }

    @Test
    fun medianOfUnsortedValues() {
        assertEquals(2.0, BenchmarkStatistics.median(listOf(3.0, 1.0, 2.0)), 1e-9)
        assertEquals(0.0, BenchmarkStatistics.median(emptyList()), 1e-9)
    }

    @Test
    fun meanAndStandardDeviation() {
        val values = listOf(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0)
        assertEquals(5.0, BenchmarkStatistics.mean(values), 1e-9)
        // Sample standard deviation (n-1) of this classic set is 2.13809...
        assertEquals(2.1381, BenchmarkStatistics.standardDeviation(values), 1e-3)
        assertEquals(42.7618, BenchmarkStatistics.coefficientOfVariationPercent(values), 1e-2)
        assertEquals(0.0, BenchmarkStatistics.standardDeviation(listOf(1.0)), 1e-9)
    }

    @Test
    fun summarizeProducesAllDescriptiveFields() {
        val stats = BenchmarkStatistics.summarize(listOf(3.0, 1.0, 2.0), warmupIterations = 2)
        assertEquals(3, stats.sampleCount)
        assertEquals(2, stats.warmupIterations)
        assertEquals(2.0, stats.medianMs, 1e-9)
        assertEquals(2.0, stats.meanMs, 1e-9)
        assertEquals(1.0, stats.minMs, 1e-9)
        assertEquals(3.0, stats.maxMs, 1e-9)
        assertTrue(stats.isUsable)
    }

    @Test
    fun emptySamplesAreNotReportedAsZeroThroughput() {
        val stats = BenchmarkStatistics.summarize(emptyList())
        assertFalse(stats.isUsable)
        assertEquals(0, stats.sampleCount)
        assertEquals(0.0, BenchmarkStatistics.throughputPerSecond(1000.0, 0.0), 1e-9)
    }

    @Test
    fun throughputComesFromTheMedian() {
        // 1000 operations in 2 ms is 500 000 operations per second.
        assertEquals(500_000.0, BenchmarkStatistics.throughputPerSecond(1000.0, 2.0), 1e-6)
    }

    @Test
    fun loopOverheadIsMeasured() {
        var counter = 0L
        val overhead = BenchmarkStatistics.measureLoopOverheadMs({ counter += 500_000L; counter }, iterations = 16)
        assertTrue(overhead >= 0.0)
        assertTrue(overhead < 1000.0)
    }

    @Test
    fun formattingKeepsUnitFamiliesDistinct() {
        assertEquals("1.50 kOps/s", BenchmarkFormat.perSecondValue(1_500.0, BenchmarkMetric.OPERATIONS_PER_SECOND))
        assertEquals("2.00 MFLOP/s", BenchmarkFormat.perSecondValue(2_000_000.0, BenchmarkMetric.FLOPS_PER_SECOND))
        assertEquals("1.00 MB/s", BenchmarkFormat.perSecondValue(1_000_000.0, BenchmarkMetric.BYTES_PER_SECOND))
        assertEquals("12.50 tok/s", BenchmarkFormat.perSecondValue(12.5, BenchmarkMetric.TOKENS_PER_SECOND))
        assertEquals("not measured", BenchmarkFormat.latency(0.0))
        assertEquals("0.250 ms", BenchmarkFormat.latency(0.25))
        // A real 0.34 ms median used to print as "0.000 ms" because the per-access value was formatted.
        assertEquals("0.4 µs", BenchmarkFormat.latency(0.0004))
        assertEquals("n/a", BenchmarkFormat.ratio(0.0))
    }

    @Test
    fun categorySummariesPreferMeasuredCases() {
        val cases = listOf(
            BenchmarkCaseResult(
                caseId = "cpu_x",
                category = BenchmarkCategory.CPU,
                title = "CPU case",
                status = BenchmarkStatus.VERIFIED,
                backendId = "cpu-baseline",
                provider = "CPU",
                workload = "w",
                metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
                value = 1000.0,
                formattedValue = "1.00 kOps/s",
            ),
            BenchmarkCaseResult(
                caseId = "gpu_x",
                category = BenchmarkCategory.GPU_COMPUTE,
                title = "GPU case",
                status = BenchmarkStatus.UNSUPPORTED,
                backendId = "none",
                provider = "none",
                workload = "w",
                metric = BenchmarkMetric.NONE,
                value = 0.0,
                formattedValue = "unsupported",
                reason = "no kernel",
            ),
        )
        val summaries = BenchmarkScoring.summarize(cases)
        val cpu = summaries.first { it.category == BenchmarkCategory.CPU }
        assertEquals(BenchmarkStatus.VERIFIED, cpu.status)
        assertEquals("cpu_x", cpu.headlineCaseId)
        assertEquals(1, cpu.verifiedCount)
        val gpu = summaries.first { it.category == BenchmarkCategory.GPU_COMPUTE }
        assertEquals(BenchmarkStatus.UNSUPPORTED, gpu.status)
        assertEquals(1, gpu.unsupportedCount)
    }

    @Test
    fun comparisonsOnlyCoverTheSameWorkloadMetric() {
        fun case(id: String, value: Double, metric: BenchmarkMetric) = BenchmarkCaseResult(
            caseId = id,
            category = BenchmarkCategory.GPU_COMPUTE,
            title = id,
            status = BenchmarkStatus.VERIFIED,
            backendId = "b",
            provider = "p",
            workload = "w",
            metric = metric,
            value = value,
            formattedValue = value.toString(),
        )
        val cases = listOf(
            case("gpu_int_vector_65536_ops", 200.0, BenchmarkMetric.OPERATIONS_PER_SECOND),
            case("cpu_int_vector_65536_ops", 100.0, BenchmarkMetric.OPERATIONS_PER_SECOND),
        )
        val comparisons = BenchmarkScoring.comparisons(cases)
        assertEquals(1, comparisons.size)
        assertEquals(2.0, comparisons.first().ratio, 1e-9)
    }

    @Test
    fun reportCountsReflectStatuses() {
        val env = BenchmarkEnvironment(
            capturedAtEpochMillis = 0L,
            appVersion = "test",
            sourceCommit = "c",
            deviceModel = "d",
            androidApi = 36,
            primaryAbi = "arm64-v8a",
            cpuCores = 8,
            cpuSimd = "NEON",
            gpuRenderer = "Adreno",
            vulkanApiVersion = "1.3",
            vulkanDevice = "d",
            llmRuntime = "cpu",
            thermalBefore = "NONE",
            thermalAfter = "NONE",
            availableRamMb = 4096,
            totalRamMb = 8192,
        )
        val report = ExtendedBenchmarkReport(
            environment = env,
            cases = listOf(
                BenchmarkCaseResult(
                    "a", BenchmarkCategory.CPU, "a", BenchmarkStatus.VERIFIED, "b", "p", "w",
                    BenchmarkMetric.NONE, 1.0, "1",
                ),
                BenchmarkCaseResult(
                    "b", BenchmarkCategory.GPU_COMPUTE, "b", BenchmarkStatus.UNSUPPORTED, "b", "p", "w",
                    BenchmarkMetric.NONE, 0.0, "0",
                ),
                BenchmarkCaseResult(
                    "c", BenchmarkCategory.THERMAL, "c", BenchmarkStatus.NOT_TESTED, "b", "p", "w",
                    BenchmarkMetric.NONE, 0.0, "0",
                ),
            ),
            categories = emptyList(),
        )
        assertEquals(1, report.verifiedCount)
        assertEquals(1, report.unsupportedCount)
        assertEquals(1, report.notTestedCount)
        assertNotNull(report.caseById("a"))
        assertTrue(report.scoringPolicy.contains("composite"))
    }
}
