package io.droidnux.core.diagnostics

import io.droidnux.core.hardware.BenchmarkCaseResult
import io.droidnux.core.hardware.BenchmarkCategory
import io.droidnux.core.hardware.BenchmarkEnvironment
import io.droidnux.core.hardware.BenchmarkMetric
import io.droidnux.core.hardware.BenchmarkStatus
import io.droidnux.core.hardware.ExtendedBenchmarkReport
import io.droidnux.core.hardware.LatencyStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticBenchmarkMappingTest {

    private fun environment() = BenchmarkEnvironment(
        capturedAtEpochMillis = 1_766_520_000_000L,
        appVersion = "0.5.4-m4-test",
        sourceCommit = "da7b73f",
        deviceModel = "25053RT47C",
        androidApi = 36,
        primaryAbi = "arm64-v8a",
        cpuCores = 8,
        cpuSimd = "ARM64 NEON + DotProd + I8MM",
        gpuRenderer = "Adreno (TM) 825",
        vulkanApiVersion = "1.3.284",
        vulkanDevice = "Adreno (TM) 825",
        llmRuntime = "llama.cpp v1.2.0 (CPU)",
        thermalBefore = "NONE",
        thermalAfter = "NONE",
        availableRamMb = 3555,
        totalRamMb = 11233,
    )

    private fun case(
        id: String,
        status: BenchmarkStatus,
        reason: String? = null,
        statistics: LatencyStatistics? = null,
        metadata: Map<String, String> = emptyMap(),
    ) = BenchmarkCaseResult(
        caseId = id,
        category = BenchmarkCategory.GPU_COMPUTE,
        title = "title $id",
        status = status,
        backendId = "gpu-vulkan-spirv",
        provider = "Vulkan 1.3.284",
        workload = "vec_transform_i32",
        metric = BenchmarkMetric.OPERATIONS_PER_SECOND,
        value = 12.5,
        formattedValue = "12.50 MOps/s",
        statistics = statistics,
        correct = status == BenchmarkStatus.VERIFIED,
        verifiedExecution = status == BenchmarkStatus.VERIFIED,
        reason = reason,
    )

    private fun report(cases: List<BenchmarkCaseResult>) = ExtendedBenchmarkReport(
        environment = environment(),
        cases = cases,
        categories = emptyList(),
        totalDurationMillis = 42_000L,
        methodology = "test",
        limitations = listOf("limit-a"),
    )

    @Test
    fun mapsEveryCaseWithItsStatusAndReason() {
        val stats = LatencyStatistics(
            sampleCount = 5,
            warmupIterations = 2,
            medianMs = 1.7,
            meanMs = 1.8,
            minMs = 1.5,
            maxMs = 2.1,
            p95Ms = 2.0,
            stdDevMs = 0.2,
            coefficientOfVariationPercent = 11.1,
        )
        val section = DiagnosticBenchmarkMapping.fromReport(
            report = report(
                listOf(
                    case("gpu_int_vector_4096_ops", BenchmarkStatus.VERIFIED, statistics = stats),
                    case("gpu_int_vector_1048576_ops", BenchmarkStatus.UNSUPPORTED, reason = "limits"),
                    case("thermal_sustained_burst_ratio", BenchmarkStatus.NOT_TESTED, reason = "quick preset"),
                ),
            ),
            preset = "Standard",
            ranAtIso = "2026-12-25T10:00:00Z",
        )

        assertEquals(3, section.casesTotal)
        assertEquals(1, section.verifiedCount)
        assertEquals(1, section.unsupportedCount)
        assertEquals(1, section.notTestedCount)
        assertEquals(0, section.failedCount)
        assertFalse(section.cancelled)
        assertEquals("NONE->NONE", "${section.thermalBefore}->${section.thermalAfter}")
        assertEquals(1.7, section.cases.first().medianMs!!, 0.0)
        assertEquals("limits", section.cases[1].reason)
        assertEquals(listOf("limit-a"), section.limitations)
    }

    @Test
    fun aQualityFailureIsNotReportedAsDeviceInstability() {
        // E6 regression: a FAILED Bangla *answer quality* row flipped `stability=false` for a run whose
        // sustained probe held 0.87x of burst and whose reliability probes all passed.
        val section = DiagnosticBenchmarkMapping.fromReport(
            report = report(
                listOf(
                    case("ai_answer_language_bangla", BenchmarkStatus.FAILED, reason = "LANGUAGE_MISMATCH"),
                    case("thermal_sustained_burst_ratio", BenchmarkStatus.PASSED),
                    case("reliability_cancellation_probe", BenchmarkStatus.PASSED),
                ),
            ),
            preset = "Standard",
            ranAtIso = "2026-12-25T10:00:00Z",
        )

        assertEquals(1, section.failedCount)
        assertTrue(section.stabilityOk)
        val row = DiagnosticBenchmarkMapping.formatRow(section.cases.first { it.caseId == "ai_answer_language_bangla" })
        assertTrue(row.startsWith("[FAILED] ai_answer_language_bangla"))
        assertTrue(row.contains("reason=LANGUAGE_MISMATCH"))
    }

    @Test
    fun aFailedStabilityProbeStillMarksTheRunUnstable() {
        val section = DiagnosticBenchmarkMapping.fromReport(
            report = report(
                listOf(
                    case("thermal_sustained_burst_ratio", BenchmarkStatus.FAILED, reason = "throttled"),
                    case("reliability_reference_determinism", BenchmarkStatus.VERIFIED),
                ),
            ),
            preset = "Standard",
            ranAtIso = "2026-12-25T10:00:00Z",
        )

        assertFalse(section.stabilityOk)
        assertEquals(1, section.failedCount)
    }

    @Test
    fun verifiedRowsDoNotCarryAReasonButDoCarryStatistics() {
        val stats = LatencyStatistics(5, 2, 1.0, 1.1, 0.9, 1.4, 1.3, 0.1, 9.0)
        val section = DiagnosticBenchmarkMapping.fromReport(
            report = report(listOf(case("gpu_int_vector_4096_ops", BenchmarkStatus.VERIFIED, statistics = stats))),
            preset = "Quick",
            ranAtIso = "2026-12-25T10:00:00Z",
        )

        val row = DiagnosticBenchmarkMapping.formatRow(section.cases.single())
        assertTrue(row.contains("med=1.00ms p95=1.30ms n=5"))
        assertFalse(row.contains("reason="))
    }

    @Test
    fun exportIsBoundedForVeryLongRuns() {
        val many = (1..DiagnosticBenchmarkMapping.MAX_EXPORTED_CASES + 20).map {
            case("case_$it", BenchmarkStatus.VERIFIED)
        }
        val section = DiagnosticBenchmarkMapping.fromReport(
            report = report(many),
            preset = "Endurance",
            ranAtIso = "2026-12-25T10:00:00Z",
        )

        assertEquals(DiagnosticBenchmarkMapping.MAX_EXPORTED_CASES, section.cases.size)
        assertEquals(20, section.omittedCaseCount)
        assertEquals(many.size, section.casesTotal)
    }
}
