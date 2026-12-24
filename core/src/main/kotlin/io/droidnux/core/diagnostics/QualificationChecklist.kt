package io.droidnux.core.diagnostics

import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogRedactor
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class QualificationCheckStatus {
    PENDING,
    PASS,
    FAIL,
    SKIPPED,
}

@Serializable
data class QualificationCheckEntry(
    @SerialName("id") val id: String,
    @SerialName("status") val status: QualificationCheckStatus = QualificationCheckStatus.PENDING,
    @SerialName("note") val note: String = "",
    @SerialName("updated_at_iso") val updatedAtIso: String? = null,
)

data class QualificationCheckDefinition(
    val id: String,
    val featureId: String,
    val title: String,
    val instructions: String,
    val manualOnly: Boolean = false,
)

data class QualificationCheckItem(
    val definition: QualificationCheckDefinition,
    val status: QualificationCheckStatus = QualificationCheckStatus.PENDING,
    val note: String = "",
    val updatedAtIso: String? = null,
    val observedHint: String? = null,
)

/**
 * In-app physical-device qualification & verification checklist.
 *
 * Auto-detected hints are STRICTLY read-only observations drawn from live runtime state/logs.
 * They NEVER automatically mark a check PASS — only the device owner records PASS/FAIL/SKIPPED.
 */
object QualificationChecklistCatalog {

    val definitions: List<QualificationCheckDefinition> = listOf(
        QualificationCheckDefinition(
            id = "TERM-01a",
            featureId = "TERM-01",
            title = "Terminal Line (IME) live preview & Backspace",
            instructions = "Open Terminal -> Start Shell -> Line (IME). Type characters without pressing Enter: confirm chars appear live before submit and Backspace deletes cleanly.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-01b",
            featureId = "TERM-01",
            title = "Bangla / Indic IME composition",
            instructions = "In Line (IME) mode, type Bangla text (e.g. আমি বাংলায় লিখি) using your keyboard. Confirm conjuncts/vowel signs compose cleanly without dropped or garbled chars.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-01c",
            featureId = "TERM-01",
            title = "Enter submits once & Paste works",
            instructions = "Run `echo droidnux-ok` via Enter (confirm no duplicate submission), then Paste a multi-word string and verify output matches.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-01d",
            featureId = "TERM-01",
            title = "Live PTY mode: Ctrl+C, Tab & Arrow keys",
            instructions = "Switch to Live PTY mode. Run `sleep 30`, press Ctrl+C to interrupt, then test Tab completion and Up/Down Arrow history.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-01e",
            featureId = "TERM-01",
            title = "Soft keyboard layout & external keyboard",
            instructions = "Verify the soft keyboard never covers the input bar or latest output lines. Note whether an external/hardware keyboard was tested.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "GPU-01",
            featureId = "GPU-01",
            title = "Vulkan SPIR-V GPU compute verification",
            instructions = "Open Runtime -> select Prefer GPU -> tap Verify Compute. Confirm backend=gpu-vulkan-spirv, Output check=BIT_EXACT_MATCH, and zero errors.",
        ),
        QualificationCheckDefinition(
            id = "HW-02",
            featureId = "HW-02",
            title = "AUTO routing & broker selection trace",
            instructions = "After GPU-01 verifies, switch Runtime mode to Auto -> tap Verify Compute. Check Last Execution Trace shows why gpu-vulkan-spirv (or CPU fallback) was chosen.",
        ),
        QualificationCheckDefinition(
            id = "HW-03",
            featureId = "HW-03",
            title = "Benchmark repeatability (run twice)",
            instructions = "On Runtime, tap Run Benchmarks twice (Prefer GPU or Auto). Confirm med/p95 ms, thermal_before->after, fallback, stability=PASS, and cancellation=PASS appear.",
        ),
        QualificationCheckDefinition(
            id = "GPU-02",
            featureId = "GPU-02",
            title = "GPU lifecycle & fallback observation",
            instructions = "Repeat Verify Compute 3 times without crash/hang. Note whether a real GPU-failure -> CPU fallback event occurred (if not triggered, keep honest note).",
        ),
        QualificationCheckDefinition(
            id = "NPU-03",
            featureId = "NPU-03",
            title = "NPU safe unbundled refusal",
            instructions = "Check Runtime -> Platform Snapshot confirms NPU adapter=UNAVAILABLE and nnapiExcluded=true with zero runtime errors.",
        ),
        QualificationCheckDefinition(
            id = "SYS-01",
            featureId = "TERM-02",
            title = "Stop All confirmation & tab close logging",
            instructions = "Start 2 shell tabs -> tap Stop All -> confirm dialog -> close 1 tab. Verify logs record trigger=user_stop_all and Closed session=...",
        ),
        QualificationCheckDefinition(
            id = "GPU-02-DRILL",
            featureId = "GPU-02",
            title = "Synthetic GPU -> CPU fallback drill",
            instructions = "Open Runtime -> tap Test Fallback (Synthetic). Confirm trace records fallbackReason=synthetic_test_fault and Output check=BIT_EXACT_MATCH.",
        ),
        QualificationCheckDefinition(
            id = "AI-01",
            featureId = "AI-01",
            title = "M4 Model Registry & offline SAF import",
            instructions = "Open AI Platform -> import any local file (.gguf/.onnx/.bin) via SAF -> tap Verify. Confirm SHA-256 provenance and GGUF header (if applicable).",
        ),
        QualificationCheckDefinition(
            id = "AI-04",
            featureId = "AI-04",
            title = "M4 local LLM inference (llama.cpp CPU)",
            instructions = "Open AI Platform -> tap Load on your imported .gguf model -> enter a prompt -> tap Generate. Confirm real streaming text, tok/s stats, Stop cancellation, and zero crashes.",
        ),
        QualificationCheckDefinition(
            id = "AI-05",
            featureId = "AI-05",
            title = "M4 offline embeddings & rerank workbench",
            instructions = "Open AI Platform -> enter a query (e.g. 'vulkan gpu fallback' or Bangla text) -> tap Run Rerank. Confirm ranked cosine scores & session history.",
        ),
        QualificationCheckDefinition(
            id = "AGT-05",
            featureId = "AGT-05",
            title = "M4 Agent policy broker & prompt-injection guard",
            instructions = "Open AI Platform -> tap the R0, R2, R4, Offline Network, and Injection dry-run checks. Confirm R0=ALLOWED, R2/R4=REQUIRES_CONFIRMATION, Injection=BLOCKED.",
        ),
    )

    fun evaluateHints(
        logs: List<LogEntry>,
        hardwareRuntime: DiagnosticHardwareRuntimeSection?,
    ): Map<String, String> {
        val hints = linkedMapOf<String, String>()
        if (logs.any { it.tag == "runtime" && it.message.contains("backend=gpu-vulkan-spirv") && it.message.contains("ok=true") }) {
            hints["GPU-01"] = "Observed gpu-vulkan-spirv ok=true in logs"
        } else if (hardwareRuntime?.vulkanComputeQueue == true) {
            hints["GPU-01"] = "Vulkan compute queue detected; not yet verified this run"
        }

        if (hardwareRuntime?.lastSelectionReason != null) {
            hints["HW-02"] = "Last selection: ${hardwareRuntime.lastSelectionReason}"
        }
        if (hardwareRuntime?.benchmarkSummary != null) {
            hints["HW-03"] = "Benchmark captured (${hardwareRuntime.benchmarkSummary.take(80)})"
        }
        val gpuFallback = hardwareRuntime?.lastFallbackReason
        if (!gpuFallback.isNullOrBlank()) {
            hints["GPU-02"] = "Observed fallback: ${gpuFallback.take(80)}"
        } else if (logs.count { it.tag == "runtime" && it.message.contains("backend=gpu-vulkan-spirv") } >= 2) {
            hints["GPU-02"] = "Multiple GPU runs logged; no GPU->CPU fallback observed"
        }
        if (hardwareRuntime != null && hardwareRuntime.npuStatus == "UNAVAILABLE" && hardwareRuntime.nnapiDefaultExcluded) {
            hints["NPU-03"] = "Observed npu=UNAVAILABLE, nnapiExcluded=true"
        }
        val hasStopAll = logs.any { it.tag == "supervisor" && it.message.contains("trigger=user_stop_all") }
        val hasClose = logs.any { it.tag == "supervisor" && it.message.contains("Closed session=") }
        if (hasStopAll || hasClose) {
            hints["SYS-01"] = "Observed stopAll=${if (hasStopAll) "yes" else "no"}, closeLog=${if (hasClose) "yes" else "no"}"
        }
        if (logs.any { it.tag == "runtime" && it.message.contains("Synthetic GPU fallback drill ok=true") }) {
            hints["GPU-02-DRILL"] = "Observed synthetic GPU -> CPU fallback drill ok=true"
        }
        if (logs.any { it.tag == "ai-models" && it.message.contains("Imported model=") }) {
            hints["AI-01"] = "Observed offline model import in logs"
        }
        if (logs.any { it.tag == "ai-llm" && it.message.contains("Generated tokens=") }) {
            hints["AI-04"] = "Observed real llama.cpp generation in logs"
        } else if (logs.any { it.tag == "ai-llm" && it.message.contains("Loaded model=") }) {
            hints["AI-04"] = "Observed GGUF model loaded into llama.cpp; generation pending"
        }
        if (logs.any { it.tag == "ai-inference" && it.message.contains("Embedding session=") }) {
            hints["AI-05"] = "Observed offline embedding/rerank session in logs"
        }
        val agentLogs = logs.filter { it.tag == "agent-broker" && it.message.contains("outcome=") }
        if (agentLogs.any { it.message.contains("BLOCKED_PROMPT_INJECTION") }) {
            hints["AGT-05"] = "Observed agent prompt-injection block (${agentLogs.size} decisions logged)"
        } else if (agentLogs.isNotEmpty()) {
            hints["AGT-05"] = "Observed ${agentLogs.size} agent policy decision(s); injection drill pending"
        }
        return hints
    }

    fun merge(
        persisted: List<QualificationCheckEntry>,
        hints: Map<String, String> = emptyMap(),
    ): List<QualificationCheckItem> {
        val byId = persisted.associateBy { it.id }
        return definitions.map { def ->
            val saved = byId[def.id]
            QualificationCheckItem(
                definition = def,
                status = saved?.status ?: QualificationCheckStatus.PENDING,
                note = saved?.note?.let { LogRedactor.redact(it).sanitized }.orEmpty(),
                updatedAtIso = saved?.updatedAtIso,
                observedHint = if (def.manualOnly) null else hints[def.id],
            )
        }
    }

    fun sanitizeEntry(entry: QualificationCheckEntry): QualificationCheckEntry =
        entry.copy(note = LogRedactor.redact(entry.note).sanitized.take(500))
}
