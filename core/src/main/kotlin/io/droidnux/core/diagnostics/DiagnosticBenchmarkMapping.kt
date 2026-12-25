package io.droidnux.core.diagnostics

import io.droidnux.core.hardware.BenchmarkCaseResult
import io.droidnux.core.hardware.BenchmarkStatus
import io.droidnux.core.hardware.ExtendedBenchmarkReport

/**
 * Maps the expanded benchmark report into the diagnostic export.
 *
 * The owner's exports up to `0.5.3-m4` only contained aggregate counts ("24 verified / 4 failed"),
 * so identifying a failing GPU row required reading the implementation. This mapping keeps the
 * per-case rows, their backend, metric and reason intact, which is what makes an export actionable
 * without a follow-up question.
 */
object DiagnosticBenchmarkMapping {

    /** Hard bound so an endurance run (600 s, heavy workloads) cannot blow up the export. */
    const val MAX_EXPORTED_CASES = 80

    /**
     * Cases whose verdict really describes *run stability*. The `0.5.6-m4` export E6 reported
     * `stability=false` for a run whose sustained 60 s probe held 0.87× of burst throughput and whose
     * reliability probes all passed — the flag had been derived from "any case failed", so a Bangla
     * *answer quality* failure was being reported as device instability. Individual failures are
     * already counted in `failed_count`; this flag now only speaks about stability.
     */
    val STABILITY_PROBE_CASE_IDS = setOf(
        "thermal_sustained_burst_ratio",
        "reliability_reference_determinism",
        "reliability_cancellation_probe",
        "reliability_memory_limit_probe",
    )

    fun fromReport(report: ExtendedBenchmarkReport, preset: String, ranAtIso: String): DiagnosticBenchmarkSection {
        val exported = report.cases.take(MAX_EXPORTED_CASES).map { it.toDiagnosticCase() }
        return DiagnosticBenchmarkSection(
            suiteSchemaVersion = report.schemaVersion,
            preset = preset,
            ranAtIso = ranAtIso,
            durationMillis = report.totalDurationMillis,
            casesTotal = report.cases.size,
            verifiedCount = report.verifiedCount,
            passedCount = report.cases.count { it.status == BenchmarkStatus.PASSED },
            failedCount = report.failedCount,
            unsupportedCount = report.unsupportedCount,
            unavailableCount = report.unavailableCount,
            notTestedCount = report.notTestedCount,
            cancelled = report.cancellationObserved || report.cancellationRequested,
            thermalBefore = report.environment.thermalBefore,
            thermalAfter = report.environment.thermalAfter,
            stabilityOk = report.cases
                .filter { it.caseId in STABILITY_PROBE_CASE_IDS }
                .none { it.status == BenchmarkStatus.FAILED },
            scoringPolicy = report.scoringPolicy,
            limitations = report.limitations,
            cases = exported,
            omittedCaseCount = (report.cases.size - exported.size).coerceAtLeast(0),
        )
    }

    private fun BenchmarkCaseResult.toDiagnosticCase(): DiagnosticBenchmarkCase = DiagnosticBenchmarkCase(
        caseId = caseId,
        category = category.name,
        title = title,
        status = status.name,
        backendId = backendId,
        provider = provider,
        workload = workload,
        metric = metric.name,
        value = value,
        formattedValue = formattedValue,
        medianMs = statistics?.medianMs,
        p95Ms = statistics?.p95Ms,
        sampleCount = statistics?.sampleCount,
        correct = correct,
        verifiedExecution = verifiedExecution,
        fallbackUsed = fallbackUsed,
        fallbackReason = fallbackReason,
        reason = reason,
        limitation = limitation,
        metadata = metadata,
    )

    /** One compact line per case for `summary.txt`; non-verified rows always carry their reason. */
    fun formatRow(case: DiagnosticBenchmarkCase): String = buildString {
        append("[${case.status}] ")
        append(case.caseId)
        append(" (").append(case.category).append(") ")
        append("backend=").append(case.backendId)
        append(" metric=").append(case.metric)
        append(" value=").append(case.formattedValue)
        if (case.medianMs != null && case.p95Ms != null && case.sampleCount != null) {
            append(" med=").append(round2(case.medianMs)).append("ms")
            append(" p95=").append(round2(case.p95Ms)).append("ms")
            append(" n=").append(case.sampleCount)
        }
        if (case.fallbackUsed) append(" fallback=").append(case.fallbackReason ?: "yes")
        if (case.status != BenchmarkStatus.VERIFIED.name && case.status != BenchmarkStatus.PASSED.name) {
            val why = case.reason?.takeIf { it.isNotBlank() } ?: case.limitation.takeIf { it.isNotBlank() }
            if (why != null) append(" reason=").append(why)
        }
        case.metadata["excerpt"]?.let { append(" excerpt=").append(it.take(120)) }
    }

    private fun round2(value: Double): String = String.format(java.util.Locale.US, "%.2f", value)
}
