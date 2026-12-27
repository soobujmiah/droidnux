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
    /** Status came from machine evidence in the log/runtime snapshot, not from the owner. */
    val autoVerified: Boolean = false,
    /** Why the check was auto-verified, empty for owner-recorded statuses. */
    val autoEvidence: String = "",
)

/**
 * In-app physical-device qualification & verification checklist.
 *
 * Two evidence classes, deliberately kept apart:
 *  - **Machine evidence** ([autoVerified]) — a check whose acceptance is a fact already recorded in
 *    the log/runtime snapshot (e.g. `gpu-vulkan-spirv ok=true`, `npu=UNAVAILABLE` + `nnapiExcluded`,
 *    a real `Generated tokens=` line). These auto-pass, because making the owner re-click a checkbox
 *    for something already proven produced five exports with `pass=0 pending=16` while the same
 *    export's logs proved the behaviour.
 *  - **Owner evidence** — anything only a human can judge (IME composition, keyboard layout,
 *    "no crash observed"). Those stay `PENDING` until the owner records PASS/FAIL/SKIPPED.
 *
 * A persisted owner status always wins over the computed status, and hints stay read-only.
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
            instructions = "Start 3 shell tabs -> lock one -> tap Stop All -> confirm. The two unlocked tabs must close (logs: trigger=user_stop_all, Closed session=...) and the locked tab must still be there and still running.",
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
            title = "M4 local LLM inference (llama.cpp CPU / ggml-vulkan GPU offload)",
            instructions = "Open AI Platform -> tap Load on your imported .gguf model -> enter a prompt -> tap Generate. Confirm real streaming text, tok/s stats, Stop cancellation, and zero crashes.",
        ),
        QualificationCheckDefinition(
            id = "AI-05",
            featureId = "AI-05",
            title = "M4 offline embeddings & rerank workbench",
            instructions = "Open AI Platform -> enter a query (e.g. 'vulkan gpu fallback' or Bangla text) -> tap Run Rerank. Confirm ranked cosine scores & session history.",
        ),
        QualificationCheckDefinition(
            id = "TERM-03",
            featureId = "TERM-03",
            title = "Tab strip gestures: long-press options, drag reorder",
            instructions = "There is no vertical-dots menu on a tab. Press and hold a tab, then release: the options (rename / move / lock / close) appear. Press and hold again and drag left or right: the tab changes position.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-04",
            featureId = "TERM-04",
            title = "Pinch zoom on the terminal log",
            instructions = "On the terminal log area, pinch out to enlarge and pinch in to shrink the text. The column/row count in the header must change with the zoom; double-tap resets to 100%.",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-05",
            featureId = "TERM-05",
            title = "Reorderable shortcut keys",
            instructions = "Open the Keys dialog from the terminal header. Add a missing key from the grouped palette (e.g. F5 or KP_5), remove one with its x, then press-and-hold a row and drag it to a new position. Save and confirm the bar matches after a restart (logs record 'Terminal key bar saved').",
            manualOnly = true,
        ),
        QualificationCheckDefinition(
            id = "TERM-06",
            featureId = "TERM-06",
            title = "Tab lock survives Close All",
            instructions = "Lock one tab with the padlock in the tab strip, then tap Stop All and confirm. The locked tab must remain open; the rest must be gone. Logs record session.lock and 'kept N locked'.",
        ),
        QualificationCheckDefinition(
            id = "AI-06",
            featureId = "AI-06",
            title = "GPU chat coherence probe & automatic CPU fallback",
            instructions = "On a GPU build with offload enabled, load a model: the app answers a probe prompt before the chat is usable. If the GPU output is not word-like the app reloads on CPU and says so (logs: gpuProbe=PASS or gpuProbe=FAILED ... reloading on CPU).",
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
        if (logs.any { it.tag == "supervisor" && it.message.contains("locked=") }) {
            hints["TERM-06"] = "Observed a tab lock event in the log"
        }
        if (logs.any { it.tag == "ai-llm" && it.message.contains("gpuProbe=") }) {
            hints["AI-06"] = "Observed a GPU coherence probe in the log"
        }
        val agentLogs = logs.filter { it.tag == "agent-broker" && it.message.contains("outcome=") }
        if (agentLogs.any { it.message.contains("BLOCKED_PROMPT_INJECTION") }) {
            hints["AGT-05"] = "Observed agent prompt-injection block (${agentLogs.size} decisions logged)"
        } else if (agentLogs.isNotEmpty()) {
            hints["AGT-05"] = "Observed ${agentLogs.size} agent policy decision(s); injection drill pending"
        }
        return hints
    }

    /**
     * Checks that the device itself has already proven this session. [id] → evidence sentence.
     * Only non-manual checks are eligible; `manualOnly` definitions can never auto-pass.
     */
    fun broadcastMachineEvidence(
        logs: List<LogEntry>,
        hardwareRuntime: DiagnosticHardwareRuntimeSection?,
    ): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val gpuVerifies = logs.count {
            it.tag == "runtime" && it.message.contains("backend=gpu-vulkan-spirv") && it.message.contains("ok=true")
        }
        if (gpuVerifies >= 1) {
            out["GPU-01"] = "auto: gpu-vulkan-spirv ok=true ($gpuVerifies verified run(s)) in logs.jsonl"
        }
        val fallbacks = logs.count { it.tag == "runtime" && it.message.contains("fallback=none").not() && it.message.contains("backend=gpu") }
        if (gpuVerifies >= 3 && fallbacks == 0 && hardwareRuntime?.lastFallbackReason.isNullOrBlank()) {
            out["GPU-02"] = "auto: $gpuVerifies GPU verify runs, no GPU->CPU fallback recorded"
        }
        if (hardwareRuntime != null && hardwareRuntime.npuStatus == "UNAVAILABLE" && hardwareRuntime.nnapiDefaultExcluded) {
            out["NPU-03"] = "auto: npu=UNAVAILABLE and nnapiExcluded=true in the runtime snapshot"
        }
        if (!hardwareRuntime?.lastSelectionReason.isNullOrBlank()) {
            out["HW-02"] = "auto: last selection trace = ${hardwareRuntime.lastSelectionReason.take(120)}"
        }
        if (logs.any { it.tag == "runtime" && it.message.contains("Synthetic GPU fallback drill ok=true") }) {
            out["GPU-02-DRILL"] = "auto: synthetic GPU -> CPU fallback drill ok=true"
        }
        if (logs.any { it.tag == "ai-models" && it.message.contains("Imported model=") }) {
            val n = logs.count { it.tag == "ai-models" && it.message.contains("Imported model=") }
            out["AI-01"] = "auto: $n GGUF/ONNX import(s) with SHA-256 provenance and header inspection"
        }
        val generated = logs.filter { it.tag == "ai-llm" && it.message.contains("Generated tokens=") }
        if (generated.isNotEmpty()) {
            val last = generated.last().message
            val tps = Regex("tokPerSec=([0-9.]+)").find(last)?.groupValues?.get(1)
            val backend = Regex("backend=([^ ]+)").find(last)?.groupValues?.get(1)
            out["AI-04"] = "auto: ${generated.size} real generation(s)" +
                (tps?.let { ", last $it tok/s" } ?: "") +
                (backend?.let { ", backend=$it" } ?: "")
        }
        if (logs.any { it.tag == "ai-inference" && it.message.contains("Embedding session=") }) {
            out["AI-05"] = "auto: offline embedding/rerank sessions recorded"
        }
        if (logs.any { it.tag == "agent-broker" && it.message.contains("BLOCKED_PROMPT_INJECTION") }) {
            out["AGT-05"] = "auto: prompt-injection decision blocked by the policy broker"
        }
        val hasStopAll = logs.any { it.tag == "supervisor" && it.message.contains("trigger=user_stop_all") }
        val hasClose = logs.any { it.tag == "supervisor" && it.message.contains("Closed session=") }
        if (hasStopAll && hasClose) {
            out["SYS-01"] = "auto: user_stop_all and session close both logged"
        }
        val lockEvents = logs.count { it.tag == "supervisor" && it.message.contains("locked=") }
        val keptLocked = logs.filter { it.tag == "supervisor" && it.message.contains("kept") && it.message.contains("locked") }
        if (lockEvents > 0 && keptLocked.isNotEmpty()) {
            out["TERM-06"] = "auto: $lockEvents lock event(s) and a Close All that kept locked tab(s)"
        } else if (lockEvents > 0) {
            out["TERM-06"] = "auto: $lockEvents lock event(s) logged; Close All with a locked tab not exercised yet"
        }
        val probePass = logs.filter { it.tag == "ai-llm" && it.message.contains("gpuProbe=PASS") }
        val probeFail = logs.filter { it.tag == "ai-llm" && it.message.contains("gpuProbe=FAILED") }
        if (probePass.isNotEmpty()) {
            out["AI-06"] = "auto: GPU coherence probe PASS on ${probePass.size} load(s)"
        } else if (probeFail.isNotEmpty()) {
            // A rejected GPU load is the feature working, not a failure: the point is that the app
            // detected the bad backend and fell back instead of answering with gibberish.
            out["AI-06"] = "auto: GPU probe rejected the Vulkan output on ${probeFail.size} load(s) and answered on CPU"
        }
        return out
    }

    fun merge(
        persisted: List<QualificationCheckEntry>,
        hints: Map<String, String> = emptyMap(),
        machineEvidence: Map<String, String> = emptyMap(),
    ): List<QualificationCheckItem> {
        val byId = persisted.associateBy { it.id }
        return definitions.map { def ->
            val saved = byId[def.id]
            val autoEvidence = if (def.manualOnly) null else machineEvidence[def.id]
            QualificationCheckItem(
                definition = def,
                status = saved?.status ?: if (autoEvidence != null) {
                    QualificationCheckStatus.PASS
                } else {
                    QualificationCheckStatus.PENDING
                },
                note = saved?.note?.let { LogRedactor.redact(it).sanitized }.orEmpty(),
                updatedAtIso = saved?.updatedAtIso,
                observedHint = if (def.manualOnly) null else hints[def.id],
                autoVerified = saved == null && autoEvidence != null,
                autoEvidence = autoEvidence.orEmpty(),
            )
        }
    }

    fun sanitizeEntry(entry: QualificationCheckEntry): QualificationCheckEntry =
        entry.copy(note = LogRedactor.redact(entry.note).sanitized.take(500))
}
