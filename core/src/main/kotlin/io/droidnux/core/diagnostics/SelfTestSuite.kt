package io.droidnux.core.diagnostics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class SelfTestStatus {
    PASS,
    WARN,
    FAIL,
    SKIPPED,
}

@Serializable
enum class SelfTestReportFormat {
    PLAIN_TEXT,
    JSON,
}

@Serializable
data class SelfTestStepResult(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("category") val category: String,
    @SerialName("status") val status: SelfTestStatus,
    @SerialName("duration_ms") val durationMs: Long,
    @SerialName("summary") val summary: String,
    @SerialName("detail") val detail: String? = null,
)

@Serializable
data class SelfTestReport(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("run_id") val runId: String,
    @SerialName("generated_at_iso") val generatedAtIso: String,
    @SerialName("app_version_name") val appVersionName: String,
    @SerialName("app_version_code") val appVersionCode: Int,
    @SerialName("source_commit") val sourceCommit: String,
    @SerialName("device_summary") val deviceSummary: String,
    @SerialName("android_api") val androidApi: Int,
    @SerialName("total_duration_ms") val totalDurationMs: Long,
    @SerialName("passed_count") val passedCount: Int,
    @SerialName("warn_count") val warnCount: Int,
    @SerialName("failed_count") val failedCount: Int,
    @SerialName("skipped_count") val skippedCount: Int,
    @SerialName("steps") val steps: List<SelfTestStepResult>,
    @SerialName("redacted_notes") val redactedNotes: List<String> = emptyList(),
) {
    val overallStatus: SelfTestStatus
        get() = when {
            failedCount > 0 -> SelfTestStatus.FAIL
            warnCount > 0 -> SelfTestStatus.WARN
            passedCount > 0 -> SelfTestStatus.PASS
            else -> SelfTestStatus.SKIPPED
        }
}

object SelfTestReportFormatter {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun buildReport(
        runId: String,
        generatedAtIso: String,
        appVersionName: String,
        appVersionCode: Int,
        sourceCommit: String,
        deviceSummary: String,
        androidApi: Int,
        totalDurationMs: Long,
        steps: List<SelfTestStepResult>,
        redactedNotes: List<String> = emptyList(),
    ): SelfTestReport = SelfTestReport(
        runId = runId,
        generatedAtIso = generatedAtIso,
        appVersionName = appVersionName,
        appVersionCode = appVersionCode,
        sourceCommit = sourceCommit,
        deviceSummary = deviceSummary,
        androidApi = androidApi,
        totalDurationMs = totalDurationMs.coerceAtLeast(0L),
        passedCount = steps.count { it.status == SelfTestStatus.PASS },
        warnCount = steps.count { it.status == SelfTestStatus.WARN },
        failedCount = steps.count { it.status == SelfTestStatus.FAIL },
        skippedCount = steps.count { it.status == SelfTestStatus.SKIPPED },
        steps = steps,
        redactedNotes = redactedNotes,
    )

    fun toPlainText(report: SelfTestReport): String = buildString {
        appendLine("DroidNux One-Click Self-Test Report (schema v${report.schemaVersion})")
        appendLine("=".repeat(64))
        appendLine("Run ID:     ${report.runId}")
        appendLine("Generated:  ${report.generatedAtIso}")
        appendLine("App:        ${report.appVersionName} (code ${report.appVersionCode}) | commit ${report.sourceCommit.take(12)}")
        appendLine("Device:     ${report.deviceSummary} | API ${report.androidApi}")
        appendLine("Duration:   ${report.totalDurationMs} ms")
        appendLine(
            "Overall:    ${report.overallStatus.name}  " +
                "(pass=${report.passedCount} warn=${report.warnCount} fail=${report.failedCount} skip=${report.skippedCount} total=${report.steps.size})",
        )
        appendLine("-".repeat(64))
        report.steps.forEachIndexed { idx, step ->
            val tag = when (step.status) {
                SelfTestStatus.PASS -> "[PASS]"
                SelfTestStatus.WARN -> "[WARN]"
                SelfTestStatus.FAIL -> "[FAIL]"
                SelfTestStatus.SKIPPED -> "[SKIP]"
            }
            appendLine("${idx + 1}. $tag ${step.title} (${step.category}, ${step.durationMs} ms)")
            appendLine("   ${step.summary}")
            step.detail?.takeIf { it.isNotBlank() }?.let { d ->
                appendLine("   Detail: $d")
            }
        }
        if (report.redactedNotes.isNotEmpty()) {
            appendLine("-".repeat(64))
            appendLine("Notes:")
            report.redactedNotes.forEach { note -> appendLine("- $note") }
        }
        appendLine("=".repeat(64))
        appendLine("Privacy: No raw prompts, workspace files, API keys, or secrets included.")
    }

    fun toJson(report: SelfTestReport): String = json.encodeToString(SelfTestReport.serializer(), report)

    fun fromJson(raw: String): SelfTestReport = json.decodeFromString(SelfTestReport.serializer(), raw)
}
