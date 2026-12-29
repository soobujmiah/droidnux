package io.droidnux.core.diagnostics

import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogRedactor
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.nowIsoUtc
import io.droidnux.core.workspace.WorkspaceSnapshot
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

object DiagnosticSchema {
    const val CURRENT_SCHEMA_VERSION = 5

    /** v4 → v5: top-level `benchmarks` section carrying the expanded suite's per-case rows. */
    const val MANIFEST_FILE = "manifest.json"
    const val CAPABILITIES_FILE = "capabilities.json"
    const val LOGS_FILE = "logs.jsonl"
    const val CHECKSUMS_FILE = "checksums.sha256"
    const val SUMMARY_FILE = "summary.txt"
}

@Serializable
data class DiagnosticAiPlatformSection(
    @SerialName("models_count") val modelsCount: Int,
    @SerialName("models_total_bytes") val modelsTotalBytes: Long,
    @SerialName("embeddings_backend_status") val embeddingsBackendStatus: String,
    @SerialName("text_gen_backend_status") val textGenBackendStatus: String,
    @SerialName("vision_ocr_status") val visionOcrStatus: String,
    @SerialName("speech_audio_status") val speechAudioStatus: String,
    @SerialName("multimodal_status") val multimodalStatus: String,
    @SerialName("active_inference_sessions") val activeInferenceSessions: Int,
    @SerialName("offline_only") val offlineOnly: Boolean,
    @SerialName("agents_paused") val agentsPaused: Boolean,
    @SerialName("agent_decisions_recorded") val agentDecisionsRecorded: Int,
    @SerialName("last_gguf_header_summary") val lastGgufHeaderSummary: String? = null,
    /**
     * GPU-04: the compute path the *loaded* model is actually using, taken from the native handle
     * (`CPU`, `GPU(vulkan,gpuLayers=99)`, `UNBUNDLED`). E5 shipped `text=READY_CPU_LOADED` in the
     * same export whose logs said `backend=GPU(vulkan,gpuLayers=99)`; this field removes that
     * contradiction. Optional so Schema v5 files without it stay valid.
     */
    @SerialName("llm_backend") val llmBackend: String? = null,
    @SerialName("gpu_offload_bundled") val gpuOffloadBundled: Boolean? = null,
    @SerialName("gpu_latch_state") val gpuLatchState: String? = null,
    @SerialName("gpu_latch_reason") val gpuLatchReason: String? = null,
    /**
     * Verdict of the LLM output coherence check: `OK`, `GPU_NUMERICS_SUSPECTED` (device backend
     * produced non-word text while the CPU reference was coherent), `MODEL_NONWORD` (both
     * backends produced non-word text) or `UNKNOWN` (no check ran yet).
     */
    @SerialName("llm_coherence") val llmCoherence: String? = null,
    /**
     * E8: greedy (`temperature=0`) token-stream agreement between the GPU and CPU backends for the
     * same prompt and checkpoint. `MATCH` means the two argmax streams agree on the first probe
     * window (logits are numerically equivalent), `DIVERGE` means they do not, `UNKNOWN` means the
     * A/B never ran. This is the missing "is the GPU computing the same thing as the CPU" evidence
     * that E7 could not supply.
     */
    @SerialName("gpu_parity") val gpuParity: String? = null,
    /**
     * Oldest-first GPU latch events (`epochMs|EVENT|detail`, newest 40). E7's export carried only the
     * current marker, so a session with three GPU experiments could not say which one tripped it.
     */
    @SerialName("gpu_latch_history") val gpuLatchHistory: List<String>? = null,
    /**
     * E17: whether the user enabled the master network opt-in, and which remote chat provider is
     * selected (preset id + enabled flag). The API key itself is NEVER exported — only
     * `remote_key_present` (bool) so support can tell "no key configured" from "key rejected".
     */
    @SerialName("network_opt_in") val networkOptIn: Boolean? = null,
    @SerialName("remote_provider_id") val remoteProviderId: String? = null,
    @SerialName("remote_chat_enabled") val remoteChatEnabled: Boolean? = null,
    @SerialName("remote_key_present") val remoteKeyPresent: Boolean? = null,
)

@Serializable
data class DiagnosticBackendSummary(
    @SerialName("id") val id: String,
    @SerialName("kind") val kind: String,
    @SerialName("available") val available: Boolean,
    @SerialName("evidence_tier") val evidenceTier: String,
    @SerialName("provider") val provider: String,
    @SerialName("detail") val detail: String,
)

@Serializable
data class DiagnosticHardwareRuntimeSection(
    @SerialName("cpu_abi") val cpuAbi: String,
    @SerialName("cpu_cores") val cpuCores: Int,
    @SerialName("cpu_simd") val cpuSimd: String,
    @SerialName("cpu_native_kernel_loaded") val cpuNativeKernelLoaded: Boolean,
    @SerialName("gles_version") val glesVersion: String,
    @SerialName("gles_renderer") val glesRenderer: String,
    @SerialName("vulkan_loader_present") val vulkanLoaderPresent: Boolean,
    @SerialName("vulkan_api_version") val vulkanApiVersion: String,
    @SerialName("vulkan_device_name") val vulkanDeviceName: String,
    @SerialName("vulkan_graphics_queue") val vulkanGraphicsQueue: Boolean,
    @SerialName("vulkan_compute_queue") val vulkanComputeQueue: Boolean,
    @SerialName("npu_hint_detected") val npuHintDetected: Boolean,
    @SerialName("npu_status") val npuStatus: String,
    @SerialName("nnapi_default_excluded") val nnapiDefaultExcluded: Boolean = true,
    @SerialName("last_selection_reason") val lastSelectionReason: String? = null,
    @SerialName("last_fallback_reason") val lastFallbackReason: String? = null,
    @SerialName("last_gpu_error") val lastGpuError: String? = null,
    @SerialName("thermal_level") val thermalLevel: String = "UNKNOWN",
    @SerialName("backends") val backends: List<DiagnosticBackendSummary> = emptyList(),
    @SerialName("benchmark_summary") val benchmarkSummary: String? = null,
)

@Serializable
data class DiagnosticExecutionSection(
    @SerialName("engine_id") val engineId: String,
    @SerialName("engine_tier") val engineTier: String,
    @SerialName("isolation_level") val isolationLevel: String,
    @SerialName("engine_available") val engineAvailable: Boolean,
    @SerialName("page_size_bytes") val pageSizeBytes: Int,
    @SerialName("active_sessions") val activeSessions: Int,
    @SerialName("total_sessions_tracked") val totalSessionsTracked: Int,
    @SerialName("installed_rootfs_count") val installedRootfsCount: Int,
    @SerialName("last_exit_code") val lastExitCode: Int? = null,
    @SerialName("last_elapsed_ms") val lastElapsedMs: Long? = null,
    @SerialName("engine_commit") val engineCommit: String = "builtin-m2",
    @SerialName("rootfs_sha256") val rootfsSha256: String? = null,
    @SerialName("seccomp_failures") val seccompFailures: Int = 0,
    @SerialName("spike_status") val spikeStatus: String = "zproot/PRoot device spike NOT_RUN",
)

@Serializable
data class DiagnosticAppSection(
    @SerialName("application_id") val applicationId: String,
    @SerialName("version_name") val versionName: String,
    @SerialName("version_code") val versionCode: Int,
    @SerialName("build_variant") val buildVariant: String,
    @SerialName("min_sdk") val minSdk: Int,
    @SerialName("target_sdk") val targetSdk: Int,
    @SerialName("compile_sdk") val compileSdk: String,
)

@Serializable
data class DiagnosticBuildSection(
    @SerialName("source_commit") val sourceCommit: String,
    @SerialName("workflow") val workflow: String,
    @SerialName("run_id") val runId: String,
    @SerialName("run_url") val runUrl: String,
    @SerialName("build_origin") val buildOrigin: String,
    @SerialName("build_timestamp") val buildTimestamp: String,
    @SerialName("gradle_version") val gradleVersion: String,
    @SerialName("agp_version") val agpVersion: String,
    @SerialName("kotlin_version") val kotlinVersion: String,
    @SerialName("compose_bom") val composeBom: String,
)

@Serializable
data class DiagnosticSubsystemStatus(
    @SerialName("status") val status: String,
    @SerialName("detail") val detail: String,
)

@Serializable
data class DiagnosticErrorRecord(
    @SerialName("code") val code: String,
    @SerialName("tag") val tag: String,
    @SerialName("timestamp") val timestampIso: String,
    @SerialName("message") val message: String,
)

@Serializable
data class DiagnosticBody(
    @SerialName("feature_states") val featureStates: Map<String, String>,
    @SerialName("subsystems") val subsystems: Map<String, DiagnosticSubsystemStatus>,
    @SerialName("errors") val errors: List<DiagnosticErrorRecord>,
    @SerialName("log_files") val logFiles: List<String>,
    @SerialName("log_entry_count") val logEntryCount: Int,
)

/**
 * One expanded-benchmark case exactly as the suite produced it. The owner's earlier exports only
 * carried aggregate counts, which is why a failing GPU row could not be identified without reading
 * the app. Every row now keeps its status, backend, metric and (for non-verified rows) the reason.
 */
@Serializable
data class DiagnosticBenchmarkCase(
    @SerialName("case_id") val caseId: String,
    @SerialName("category") val category: String,
    @SerialName("title") val title: String,
    @SerialName("status") val status: String,
    @SerialName("backend_id") val backendId: String,
    @SerialName("provider") val provider: String,
    @SerialName("workload") val workload: String,
    @SerialName("metric") val metric: String,
    @SerialName("value") val value: Double,
    @SerialName("formatted_value") val formattedValue: String,
    @SerialName("median_ms") val medianMs: Double? = null,
    @SerialName("p95_ms") val p95Ms: Double? = null,
    @SerialName("sample_count") val sampleCount: Int? = null,
    @SerialName("correct") val correct: Boolean = false,
    @SerialName("verified_execution") val verifiedExecution: Boolean = false,
    @SerialName("fallback_used") val fallbackUsed: Boolean = false,
    @SerialName("fallback_reason") val fallbackReason: String? = null,
    @SerialName("reason") val reason: String? = null,
    @SerialName("limitation") val limitation: String = "",
    @SerialName("metadata") val metadata: Map<String, String> = emptyMap(),
)

@Serializable
data class DiagnosticBenchmarkSection(
    @SerialName("suite") val suite: String = "ExtendedBenchmarkSuite",
    @SerialName("suite_schema_version") val suiteSchemaVersion: Int,
    @SerialName("preset") val preset: String,
    @SerialName("ran_at") val ranAtIso: String,
    @SerialName("duration_ms") val durationMillis: Long,
    @SerialName("cases_total") val casesTotal: Int,
    @SerialName("verified_count") val verifiedCount: Int,
    @SerialName("passed_count") val passedCount: Int,
    @SerialName("failed_count") val failedCount: Int,
    @SerialName("unsupported_count") val unsupportedCount: Int,
    @SerialName("unavailable_count") val unavailableCount: Int,
    @SerialName("not_tested_count") val notTestedCount: Int,
    @SerialName("cancelled") val cancelled: Boolean,
    @SerialName("thermal_before") val thermalBefore: String,
    @SerialName("thermal_after") val thermalAfter: String,
    @SerialName("stability_ok") val stabilityOk: Boolean,
    @SerialName("scoring_policy") val scoringPolicy: String,
    @SerialName("limitations") val limitations: List<String> = emptyList(),
    @SerialName("cases") val cases: List<DiagnosticBenchmarkCase> = emptyList(),
    @SerialName("omitted_case_count") val omittedCaseCount: Int = 0,
)

@Serializable
data class DiagnosticManifest(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("exported_at") val exportedAtIso: String,
    @SerialName("app") val app: DiagnosticAppSection,
    @SerialName("build") val build: DiagnosticBuildSection,
    @SerialName("device") val device: DeviceProfile,
    @SerialName("diagnostics") val diagnostics: DiagnosticBody,
    @SerialName("execution") val execution: DiagnosticExecutionSection? = null,
    @SerialName("hardware_runtime") val hardwareRuntime: DiagnosticHardwareRuntimeSection? = null,
    @SerialName("ai_platform") val aiPlatform: DiagnosticAiPlatformSection? = null,
    @SerialName("benchmarks") val benchmarks: DiagnosticBenchmarkSection? = null,
    @SerialName("redactions_applied") val redactionsApplied: List<String>,
)

data class DiagnosticBundleInput(
    val buildInfo: BuildInfo,
    val deviceProfile: DeviceProfile,
    val capabilities: List<CapabilityDescriptor>,
    val workspaceSnapshot: WorkspaceSnapshot?,
    val taskSnapshot: TaskSnapshot,
    val logs: List<LogEntry>,
    val redactionRulesApplied: Set<String>,
    val execution: DiagnosticExecutionSection? = null,
    val hardwareRuntime: DiagnosticHardwareRuntimeSection? = null,
    val aiPlatform: DiagnosticAiPlatformSection? = null,
    val benchmarks: DiagnosticBenchmarkSection? = null,
    val checklistItems: List<QualificationCheckItem> = emptyList(),
    val auditEvents: List<AuditEvent> = emptyList(),
)

data class BuiltAgentReport(
    val text: String,
    val sha256: String,
    val byteSize: Int,
    val includedLogCount: Int,
    val totalLogCount: Int,
    val omittedLogCount: Int,
    val manifest: DiagnosticManifest,
)

data class BuiltDiagnosticBundle(
    val fileName: String,
    val manifest: DiagnosticManifest,
    val zipBytes: ByteArray,
    val sha256: String,
    val plainTextSummary: String = "",
    val sanitizedLogsText: String = "",
    val checksumsText: String = "",
)

data class DiagnosticExportPreview(
    val schemaVersion: Int,
    val includedItems: List<String>,
    val excludedItems: List<String>,
    val logEntryCount: Int,
    val errorCount: Int,
    val redactionsApplied: List<String>,
)

data class DiagnosticExportResult(
    val fileName: String,
    val outputPath: Path,
    val byteSize: Long,
    val sha256: String,
    val manifest: DiagnosticManifest,
    val plainTextSummary: String = "",
    val sanitizedLogsText: String = "",
    val checksumsText: String = "",
)

object DiagnosticSchemaValidator {
    private val prohibitedSubstrings = listOf(
        "-----BEGIN " + "PRIVATE KEY-----",
        "-----BEGIN " + "RSA PRIVATE KEY-----",
        "-----BEGIN " + "EC PRIVATE KEY-----",
        "-----BEGIN " + "OPENSSH PRIVATE KEY-----",
        "gh" + "p_",
        "gh" + "o_",
        "AK" + "IA",
    )

    fun validate(manifest: DiagnosticManifest, rawJsonPayload: String): AppResult<Unit> {
        if (manifest.schemaVersion != DiagnosticSchema.CURRENT_SCHEMA_VERSION) {
            return failure("Unsupported diagnostic schema version: ${manifest.schemaVersion}")
        }
        if (manifest.app.applicationId.isBlank() || manifest.app.versionName.isBlank()) {
            return failure("Diagnostic app identity fields are blank")
        }
        if (manifest.app.versionCode <= 0) {
            return failure("Diagnostic versionCode must be positive")
        }
        if (manifest.build.sourceCommit.isBlank()) {
            return failure("Diagnostic source commit is blank")
        }
        if (manifest.device.androidApi <= 0 || manifest.device.primaryAbi.isBlank()) {
            return failure("Diagnostic device API/ABI fields are invalid")
        }
        manifest.benchmarks?.let { bench ->
            val counted = bench.verifiedCount + bench.passedCount + bench.failedCount +
                bench.unsupportedCount + bench.unavailableCount + bench.notTestedCount
            if (counted != bench.casesTotal) {
                return failure("Benchmark section status counts ($counted) do not match cases_total (${bench.casesTotal})")
            }
            if (bench.cases.size + bench.omittedCaseCount != bench.casesTotal) {
                return failure("Benchmark section case rows do not match cases_total")
            }
            if (bench.verifiedCount < 0 || bench.failedCount < 0 || bench.casesTotal < 0) {
                return failure("Benchmark section contains negative counts")
            }
            if (bench.preset.isBlank() || bench.ranAtIso.isBlank()) {
                return failure("Benchmark section is missing preset or timestamp")
            }
        }
        val leaked = prohibitedSubstrings.firstOrNull { rawJsonPayload.contains(it) }
        if (leaked != null) {
            return failure("Diagnostic payload rejected by privacy filter")
        }
        return AppResult.Success(Unit)
    }

    private fun failure(message: String) = AppResult.Failure(
        DroidNuxError(
            code = ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            message = message,
            severity = ErrorSeverity.ERROR,
            subsystem = "diagnostics",
            recoverable = false,
        ),
    )
}

class DiagnosticBundleBuilder(
    private val clock: Clock = SystemClock,
    private val json: Json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    },
    private val compactJson: Json = Json {
        prettyPrint = false
        encodeDefaults = true
    },
) {

    fun buildPreview(input: DiagnosticBundleInput): DiagnosticExportPreview {
        val errorCount = input.logs.count { it.errorCode != null }
        val redactions = computeAppliedRules(input)
        return DiagnosticExportPreview(
            schemaVersion = DiagnosticSchema.CURRENT_SCHEMA_VERSION,
            includedItems = listOf(
                "App version, versionCode, build variant and application ID",
                "Source commit SHA, CI workflow/run identifier and toolchain pins",
                "Coarse device metadata (manufacturer, model, Android API, ABI, RAM, thermal state)",
                "Android Native and Workstation capability states (${input.capabilities.size} entries)",
                "App-owned workspace summary and last integrity task state",
                "Bounded redacted app-owned logs (${input.logs.size} entries) and structured error codes",
                "Expanded benchmark rows (case id, status, backend, metric, and the reason for anything not verified)",
                "SHA-256 checksums for every file inside the diagnostic zip",
            ),
            excludedItems = listOf(
                "Passwords, tokens, cookies, API keys and signing material",
                "Workspace file contents and user-imported documents",
                "Shared storage, Downloads, DCIM or SD-card contents",
                "Serial numbers, ANDROID_ID, IMEI, MAC addresses and location",
                "Private messages, prompts or automatic cloud upload",
            ),
            logEntryCount = input.logs.size,
            errorCount = errorCount,
            redactionsApplied = redactions,
        )
    }

    fun buildBundle(input: DiagnosticBundleInput): AppResult<BuiltDiagnosticBundle> {
        val exportedAt = clock.nowIsoUtc()
        val redactions = computeAppliedRules(input)
        val errors = input.logs
            .filter { it.errorCode != null }
            .takeLast(50)
            .map { entry ->
                DiagnosticErrorRecord(
                    code = entry.errorCode.orEmpty(),
                    tag = LogRedactor.redact(entry.tag).sanitized,
                    timestampIso = entry.timestampIso,
                    message = LogRedactor.redact(entry.message).sanitized,
                )
            }

        val featureStates = input.capabilities.associate { it.id to it.status.name }
        val subsystems = linkedMapOf(
            "workspace" to if (input.workspaceSnapshot != null) {
                DiagnosticSubsystemStatus(
                    status = if (input.workspaceSnapshot.lastIntegrityReport?.healthy == false) "ATTENTION" else "READY",
                    detail = "schema=v${input.workspaceSnapshot.schemaVersion}; files=${input.workspaceSnapshot.totalFileCount}; " +
                        "usedBytes=${input.workspaceSnapshot.totalUsedBytes}; quotaBytes=${input.workspaceSnapshot.quotaBytes}; " +
                        "safGrants=${input.workspaceSnapshot.safGrantCount}",
                )
            } else {
                DiagnosticSubsystemStatus("UNKNOWN", "Workspace snapshot unavailable")
            },
            "lifecycle_tasks" to DiagnosticSubsystemStatus(
                status = input.taskSnapshot.status.name,
                detail = "kind=${input.taskSnapshot.kind.name}; progress=${input.taskSnapshot.progressPercent}%",
            ),
            "linux_userspace" to if (input.execution != null) {
                DiagnosticSubsystemStatus(
                    status = if (input.execution.installedRootfsCount > 0) "READY" else "L0_ONLY",
                    detail = "engine=${input.execution.engineId}; tier=${input.execution.engineTier}; " +
                        "isolation=${input.execution.isolationLevel}; rootfs=${input.execution.installedRootfsCount}; " +
                        "pageSize=${input.execution.pageSizeBytes}B (runtime OS page size); spike=${input.execution.spikeStatus}",
                )
            } else {
                DiagnosticSubsystemStatus(
                    status = "L0_ONLY",
                    detail = "L1 zproot/PRoot engine pending isolated device spike (ADR-0002)",
                )
            },
            "terminal_pty" to if (input.execution != null) {
                DiagnosticSubsystemStatus(
                    status = if (input.execution.engineAvailable) "AVAILABLE" else "UNAVAILABLE",
                    detail = "activeSessions=${input.execution.activeSessions}; tracked=${input.execution.totalSessionsTracked}; " +
                        "lastExit=${input.execution.lastExitCode ?: "none"}",
                )
            } else {
                DiagnosticSubsystemStatus("UNKNOWN", "Execution telemetry unavailable")
            },
            "hardware_compute_broker" to if (input.hardwareRuntime != null) {
                val hr = input.hardwareRuntime
                DiagnosticSubsystemStatus(
                    status = "AVAILABLE",
                    detail = "cpu=${hr.cpuSimd}; vkGfx=${hr.vulkanGraphicsQueue}; vkCompute=${hr.vulkanComputeQueue}; " +
                        "npu=${hr.npuStatus}; nnapiExcluded=${hr.nnapiDefaultExcluded}",
                )
            } else {
                DiagnosticSubsystemStatus(
                    status = "AVAILABLE",
                    detail = "M3 RuntimeBroker registered (no snapshot captured yet)",
                )
            },
            "local_ai" to if (input.aiPlatform != null) {
                val ai = input.aiPlatform
                DiagnosticSubsystemStatus(
                    status = "M4_OFFLINE_FOUNDATION",
                    detail = "models=${ai.modelsCount} (${ai.modelsTotalBytes}B); emb=${ai.embeddingsBackendStatus}; " +
                        "text=${ai.textGenBackendStatus}; vision=${ai.visionOcrStatus}; speech=${ai.speechAudioStatus}; " +
                        "offlineOnly=${ai.offlineOnly}; paused=${ai.agentsPaused}; decisions=${ai.agentDecisionsRecorded}" +
                        (ai.llmBackend?.let { "; llmBackend=$it" } ?: "") +
                        (ai.gpuLatchState?.let { "; gpuLatch=$it" } ?: "") +
                        (ai.llmCoherence?.let { "; coherence=$it" } ?: ""),
                )
            } else {
                DiagnosticSubsystemStatus(
                    status = "NOT_IMPLEMENTED",
                    detail = "Scheduled for M4 per ADR-0005",
                )
            },
            "local_hosting" to DiagnosticSubsystemStatus(
                status = "DISABLED",
                detail = "Scheduled for M7 per ADR-0011; zero open listeners",
            ),
        )

        val manifest = DiagnosticManifest(
            schemaVersion = DiagnosticSchema.CURRENT_SCHEMA_VERSION,
            exportedAtIso = exportedAt,
            app = DiagnosticAppSection(
                applicationId = input.buildInfo.applicationId,
                versionName = input.buildInfo.versionName,
                versionCode = input.buildInfo.versionCode,
                buildVariant = input.buildInfo.buildVariant,
                minSdk = input.buildInfo.minSdk,
                targetSdk = input.buildInfo.targetSdk,
                compileSdk = input.buildInfo.compileSdk,
            ),
            build = DiagnosticBuildSection(
                sourceCommit = input.buildInfo.sourceCommit,
                workflow = input.buildInfo.ciWorkflow,
                runId = input.buildInfo.ciRunId,
                runUrl = input.buildInfo.ciRunUrl,
                buildOrigin = input.buildInfo.buildOrigin,
                buildTimestamp = input.buildInfo.buildTimestamp,
                gradleVersion = input.buildInfo.gradleVersion,
                agpVersion = input.buildInfo.agpVersion,
                kotlinVersion = input.buildInfo.kotlinVersion,
                composeBom = input.buildInfo.composeBom,
            ),
            device = input.deviceProfile,
            diagnostics = DiagnosticBody(
                featureStates = featureStates,
                subsystems = subsystems,
                errors = errors,
                logFiles = listOf(DiagnosticSchema.LOGS_FILE, DiagnosticSchema.SUMMARY_FILE),
                logEntryCount = input.logs.size,
            ),
            execution = input.execution,
            hardwareRuntime = input.hardwareRuntime,
            aiPlatform = input.aiPlatform,
            benchmarks = input.benchmarks,
            redactionsApplied = redactions,
        )

        val manifestJson = json.encodeToString(DiagnosticManifest.serializer(), manifest)
        val capabilitiesJson = json.encodeToString(
            ListSerializer(CapabilityDescriptor.serializer()),
            sanitizedCapabilities(input.capabilities),
        )
        val sanitizedLogs = input.logs.map { entry ->
            entry.copy(
                tag = LogRedactor.redact(entry.tag).sanitized,
                message = LogRedactor.redact(entry.message).sanitized,
            )
        }
        val logsJsonl = buildString {
            sanitizedLogs.forEach { entry ->
                append(compactJson.encodeToString(LogEntry.serializer(), entry))
                append('\n')
            }
        }
        val summaryText = formatPlainTextSummary(manifest, sanitizedLogs, input.checklistItems)

        val combinedForValidation = manifestJson + "\n" + capabilitiesJson + "\n" + logsJsonl + "\n" + summaryText
        when (val validation = DiagnosticSchemaValidator.validate(manifest, combinedForValidation)) {
            is AppResult.Failure -> return validation
            is AppResult.Success -> Unit
        }

        val manifestBytes = manifestJson.toByteArray(Charsets.UTF_8)
        val capabilitiesBytes = capabilitiesJson.toByteArray(Charsets.UTF_8)
        val logsBytes = logsJsonl.toByteArray(Charsets.UTF_8)
        val summaryBytes = summaryText.toByteArray(Charsets.UTF_8)

        val checksums = buildString {
            append("${Sha256.digestHex(manifestBytes)}  ${DiagnosticSchema.MANIFEST_FILE}\n")
            append("${Sha256.digestHex(capabilitiesBytes)}  ${DiagnosticSchema.CAPABILITIES_FILE}\n")
            append("${Sha256.digestHex(logsBytes)}  ${DiagnosticSchema.LOGS_FILE}\n")
            append("${Sha256.digestHex(summaryBytes)}  ${DiagnosticSchema.SUMMARY_FILE}\n")
        }
        val checksumsBytes = checksums.toByteArray(Charsets.UTF_8)

        val zipStreamOut = ByteArrayOutputStream()
        ZipOutputStream(zipStreamOut).use { zip ->
            writeZipEntry(zip, DiagnosticSchema.MANIFEST_FILE, manifestBytes)
            writeZipEntry(zip, DiagnosticSchema.CAPABILITIES_FILE, capabilitiesBytes)
            writeZipEntry(zip, DiagnosticSchema.LOGS_FILE, logsBytes)
            writeZipEntry(zip, DiagnosticSchema.SUMMARY_FILE, summaryBytes)
            writeZipEntry(zip, DiagnosticSchema.CHECKSUMS_FILE, checksumsBytes)
        }
        val zipBytes = zipStreamOut.toByteArray()
        val safeTimestamp = exportedAt.replace(":", "-").replace(".", "-")
        val fileName = "droidnux-diagnostics-v${input.buildInfo.versionCode}-$safeTimestamp.zip"

        return AppResult.Success(
            BuiltDiagnosticBundle(
                fileName = fileName,
                manifest = manifest,
                zipBytes = zipBytes,
                sha256 = Sha256.digestHex(zipBytes),
                plainTextSummary = summaryText,
                sanitizedLogsText = logsJsonl,
                checksumsText = checksums,
            ),
        )
    }

    /**
     * Builds a single self-contained, redacted, copy-pasteable report for owners,
     * developers, and coding agents — no ZIP extraction required.
     *
     * Respects optional [maxBytes] (e.g. Android Clipboard IPC safety) by trimming oldest
     * log lines first while preserving manifest, capabilities, checklist, and checksums.
     */
    fun buildFullAgentReport(
        input: DiagnosticBundleInput,
        maxBytes: Int? = null,
    ): AppResult<BuiltAgentReport> {
        val exportedAt = clock.nowIsoUtc()
        val redactions = computeAppliedRules(input)
        val errors = input.logs
            .filter { it.errorCode != null }
            .takeLast(50)
            .map { entry ->
                DiagnosticErrorRecord(
                    code = entry.errorCode.orEmpty(),
                    tag = LogRedactor.redact(entry.tag).sanitized,
                    timestampIso = entry.timestampIso,
                    message = LogRedactor.redact(entry.message).sanitized,
                )
            }
        val sanitizedLogs = input.logs.map { entry ->
            val msgRed = LogRedactor.redact(entry.message)
            val tagRed = LogRedactor.redact(entry.tag)
            entry.copy(
                tag = tagRed.sanitized,
                message = msgRed.sanitized,
                redacted = entry.redacted || msgRed.appliedRules.isNotEmpty() || tagRed.appliedRules.isNotEmpty(),
            )
        }
        val sanitizedChecklist = input.checklistItems.map { item ->
            item.copy(
                note = LogRedactor.redact(item.note).sanitized,
                observedHint = item.observedHint?.let { LogRedactor.redact(it).sanitized },
                autoEvidence = LogRedactor.redact(item.autoEvidence).sanitized,
            )
        }
        val sanitizedAudit = input.auditEvents.take(50).map { ev ->
            ev.copy(
                actor = LogRedactor.redact(ev.actor).sanitized,
                capabilityId = LogRedactor.redact(ev.capabilityId).sanitized,
                action = LogRedactor.redact(ev.action).sanitized,
                detail = LogRedactor.redact(ev.detail).sanitized,
            )
        }
        val manifest = DiagnosticManifest(
            schemaVersion = DiagnosticSchema.CURRENT_SCHEMA_VERSION,
            exportedAtIso = exportedAt,
            app = DiagnosticAppSection(
                applicationId = input.buildInfo.applicationId,
                versionName = input.buildInfo.versionName,
                versionCode = input.buildInfo.versionCode,
                buildVariant = input.buildInfo.buildVariant,
                minSdk = input.buildInfo.minSdk,
                targetSdk = input.buildInfo.targetSdk,
                compileSdk = input.buildInfo.compileSdk,
            ),
            build = DiagnosticBuildSection(
                sourceCommit = input.buildInfo.sourceCommit,
                workflow = input.buildInfo.ciWorkflow,
                runId = input.buildInfo.ciRunId,
                runUrl = input.buildInfo.ciRunUrl,
                buildOrigin = input.buildInfo.buildOrigin,
                buildTimestamp = input.buildInfo.buildTimestamp,
                gradleVersion = input.buildInfo.gradleVersion,
                agpVersion = input.buildInfo.agpVersion,
                kotlinVersion = input.buildInfo.kotlinVersion,
                composeBom = input.buildInfo.composeBom,
            ),
            device = input.deviceProfile,
            diagnostics = DiagnosticBody(
                featureStates = input.capabilities.associate { it.id to it.status.name },
                subsystems = buildSubsystems(input),
                errors = errors,
                logFiles = listOf(DiagnosticSchema.LOGS_FILE, DiagnosticSchema.SUMMARY_FILE),
                logEntryCount = sanitizedLogs.size,
            ),
            execution = input.execution,
            hardwareRuntime = input.hardwareRuntime,
            aiPlatform = input.aiPlatform,
            benchmarks = input.benchmarks,
            redactionsApplied = redactions,
        )

        val manifestJson = json.encodeToString(DiagnosticManifest.serializer(), manifest)
        val capabilitiesJson = json.encodeToString(
            ListSerializer(CapabilityDescriptor.serializer()),
            sanitizedCapabilities(input.capabilities).sortedBy { it.id },
        )
        val allLogsJsonl = buildString {
            sanitizedLogs.forEach { entry ->
                append(compactJson.encodeToString(LogEntry.serializer(), entry))
                append('\n')
            }
        }
        val summaryText = formatPlainTextSummary(manifest, sanitizedLogs, sanitizedChecklist)
        val checksums = buildString {
            append("${Sha256.digestHex(manifestJson.toByteArray(Charsets.UTF_8))}  ${DiagnosticSchema.MANIFEST_FILE}\n")
            append("${Sha256.digestHex(capabilitiesJson.toByteArray(Charsets.UTF_8))}  ${DiagnosticSchema.CAPABILITIES_FILE}\n")
            append("${Sha256.digestHex(allLogsJsonl.toByteArray(Charsets.UTF_8))}  ${DiagnosticSchema.LOGS_FILE}\n")
            append("${Sha256.digestHex(summaryText.toByteArray(Charsets.UTF_8))}  ${DiagnosticSchema.SUMMARY_FILE}\n")
        }

        fun render(logsSlice: List<LogEntry>): String = buildString {
            val omitted = sanitizedLogs.size - logsSlice.size
            appendLine("# DroidNux Full Diagnostic & Qualification Report (Schema v${manifest.schemaVersion})")
            appendLine()
            append(summaryText)
            if (sanitizedChecklist.isNotEmpty()) {
                appendLine()
                appendLine("--- Qualification Checklist Details ---")
                sanitizedChecklist.forEach { item ->
                    val notePart = if (item.note.isNotBlank()) " | Note: ${item.note}" else ""
                    val hintPart = if (!item.observedHint.isNullOrBlank()) " | Observed: ${item.observedHint}" else ""
                    val timePart = if (!item.updatedAtIso.isNullOrBlank()) " @ ${item.updatedAtIso}" else ""
                    val autoPart = if (item.autoVerified) " | Auto: ${item.autoEvidence}" else ""
                    appendLine("[${item.status.name}] ${item.definition.id} (${item.definition.featureId}) — ${item.definition.title}$timePart$notePart$hintPart$autoPart")
                }
            }
            appendLine()
            appendLine("--- manifest.json ---")
            appendLine(manifestJson)
            appendLine()
            appendLine("--- capabilities.json ---")
            appendLine(capabilitiesJson)
            appendLine()
            appendLine("--- Full Redacted Logs (logs.jsonl: ${logsSlice.size}/${sanitizedLogs.size} entries${if (omitted > 0) ", $omitted oldest omitted for clipboard safety" else ""}) ---")
            logsSlice.forEach { entry ->
                append(compactJson.encodeToString(LogEntry.serializer(), entry))
                append('\n')
            }
            appendLine()
            appendLine("--- Capability Audit Events (last ${sanitizedAudit.size}, redacted) ---")
            if (sanitizedAudit.isEmpty()) {
                appendLine("(none)")
            } else {
                sanitizedAudit.forEach { ev ->
                    appendLine("${ev.timestampIso} [${ev.outcome.name}] ${ev.domain.name}/${ev.capabilityId} ${ev.action} actor=${ev.actor} risk=${ev.riskTier.name}${ev.errorCode?.let { " code=$it" } ?: ""}${if (ev.detail.isNotBlank()) " detail=${ev.detail}" else ""}")
                }
            }
            appendLine()
            appendLine("--- Section SHA-256 Checksums ---")
            append(checksums)
        }

        var includedLogs = sanitizedLogs
        var rendered = render(includedLogs)
        if (maxBytes != null && rendered.toByteArray(Charsets.UTF_8).size > maxBytes) {
            var keep = sanitizedLogs.size
            while (keep > 0 && rendered.toByteArray(Charsets.UTF_8).size > maxBytes) {
                keep = if (keep > 50) keep - 50 else (keep / 2)
                includedLogs = sanitizedLogs.takeLast(keep)
                rendered = render(includedLogs)
            }
        }

        when (val validation = DiagnosticSchemaValidator.validate(manifest, rendered)) {
            is AppResult.Failure -> return validation
            is AppResult.Success -> Unit
        }
        val bytes = rendered.toByteArray(Charsets.UTF_8)
        return AppResult.Success(
            BuiltAgentReport(
                text = rendered,
                sha256 = Sha256.digestHex(bytes),
                byteSize = bytes.size,
                includedLogCount = includedLogs.size,
                totalLogCount = sanitizedLogs.size,
                omittedLogCount = sanitizedLogs.size - includedLogs.size,
                manifest = manifest,
            ),
        )
    }

    private fun buildSubsystems(input: DiagnosticBundleInput): Map<String, DiagnosticSubsystemStatus> = mapOf(
        "workspace" to if (input.workspaceSnapshot != null) {
            DiagnosticSubsystemStatus(
                status = if (input.workspaceSnapshot.lastIntegrityReport?.healthy == false) "ATTENTION" else "READY",
                detail = "schema=v${input.workspaceSnapshot.schemaVersion}; files=${input.workspaceSnapshot.totalFileCount}; " +
                    "usedBytes=${input.workspaceSnapshot.totalUsedBytes}; quotaBytes=${input.workspaceSnapshot.quotaBytes}; " +
                    "safGrants=${input.workspaceSnapshot.safGrantCount}",
            )
        } else {
            DiagnosticSubsystemStatus("UNKNOWN", "Workspace snapshot unavailable")
        },
        "lifecycle_tasks" to DiagnosticSubsystemStatus(
            status = input.taskSnapshot.status.name,
            detail = "kind=${input.taskSnapshot.kind.name}; progress=${input.taskSnapshot.progressPercent}%",
        ),
        "linux_userspace" to if (input.execution != null) {
            DiagnosticSubsystemStatus(
                status = if (input.execution.installedRootfsCount > 0) "READY" else "L0_ONLY",
                detail = "engine=${input.execution.engineId}; tier=${input.execution.engineTier}; " +
                    "isolation=${input.execution.isolationLevel}; rootfs=${input.execution.installedRootfsCount}; " +
                    "pageSize=${input.execution.pageSizeBytes}B (runtime OS page size); spike=${input.execution.spikeStatus}",
            )
        } else {
            DiagnosticSubsystemStatus(
                status = "L0_ONLY",
                detail = "L1 zproot/PRoot engine pending isolated device spike (ADR-0002)",
            )
        },
        "terminal_pty" to if (input.execution != null) {
            DiagnosticSubsystemStatus(
                status = if (input.execution.engineAvailable) "AVAILABLE" else "UNAVAILABLE",
                detail = "activeSessions=${input.execution.activeSessions}; tracked=${input.execution.totalSessionsTracked}; " +
                    "lastExit=${input.execution.lastExitCode ?: "none"}",
            )
        } else {
            DiagnosticSubsystemStatus("UNKNOWN", "Execution telemetry unavailable")
        },
        "hardware_compute_broker" to if (input.hardwareRuntime != null) {
            val hr = input.hardwareRuntime
            DiagnosticSubsystemStatus(
                status = "AVAILABLE",
                detail = "cpu=${hr.cpuSimd}; vkGfx=${hr.vulkanGraphicsQueue}; vkCompute=${hr.vulkanComputeQueue}; " +
                    "npu=${hr.npuStatus}; nnapiExcluded=${hr.nnapiDefaultExcluded}",
            )
        } else {
            DiagnosticSubsystemStatus(
                status = "AVAILABLE",
                detail = "M3 RuntimeBroker registered (no snapshot captured yet)",
            )
        },
        "local_ai" to if (input.aiPlatform != null) {
            val ai = input.aiPlatform
            DiagnosticSubsystemStatus(
                status = "M4_OFFLINE_FOUNDATION",
                detail = "models=${ai.modelsCount} (${ai.modelsTotalBytes}B); emb=${ai.embeddingsBackendStatus}; " +
                    "text=${ai.textGenBackendStatus}; vision=${ai.visionOcrStatus}; speech=${ai.speechAudioStatus}; " +
                    "offlineOnly=${ai.offlineOnly}; paused=${ai.agentsPaused}; decisions=${ai.agentDecisionsRecorded}" +
                    (ai.llmBackend?.let { "; llmBackend=$it" } ?: "") +
                    (ai.gpuLatchState?.let { "; gpuLatch=$it" } ?: "") +
                    (ai.llmCoherence?.let { "; coherence=$it" } ?: ""),
            )
        } else {
            DiagnosticSubsystemStatus(
                status = "NOT_IMPLEMENTED",
                detail = "Scheduled for M4 per ADR-0005",
            )
        },
        "local_hosting" to DiagnosticSubsystemStatus(
            status = "DISABLED",
            detail = "Scheduled for M7 per ADR-0011; zero open listeners",
        ),
    )

    fun formatPlainTextSummary(
        manifest: DiagnosticManifest,
        sanitizedLogs: List<LogEntry>,
        checklistItems: List<QualificationCheckItem> = emptyList(),
    ): String = buildString {
        appendLine("DroidNux Diagnostic Summary (Schema v${manifest.schemaVersion})")
        appendLine("Exported: ${manifest.exportedAtIso}")
        appendLine("App: ${manifest.app.applicationId} ${manifest.app.versionName} (code ${manifest.app.versionCode}, ${manifest.app.buildVariant})")
        appendLine("Build: commit=${manifest.build.sourceCommit} workflow=${manifest.build.workflow} run=${manifest.build.runId}")
        appendLine("Device: ${manifest.device.manufacturer} ${manifest.device.model} | Android ${manifest.device.androidRelease} (API ${manifest.device.androidApi}) | ABI ${manifest.device.primaryAbi}")
        appendLine("RAM: ${manifest.device.availableRamMb}/${manifest.device.totalRamMb} MB | Free storage: ${manifest.device.workspacePartitionFreeMb} MB | Thermal: ${manifest.device.thermalStatus}")
        manifest.execution?.let { ex ->
            appendLine("Execution: engine=${ex.engineId} tier=${ex.engineTier} available=${ex.engineAvailable} isolation=${ex.isolationLevel} osPageSize=${ex.pageSizeBytes}B (ELF LOAD alignment checked separately in CI) activeSessions=${ex.activeSessions} rootfs=${ex.installedRootfsCount} lastExit=${ex.lastExitCode ?: "none"}")
        }
        manifest.hardwareRuntime?.let { hr ->
            appendLine("HardwareRuntime: cpu=${hr.cpuAbi}/${hr.cpuCores}c (${hr.cpuSimd}, native=${hr.cpuNativeKernelLoaded}) | gles=${hr.glesVersion.ifBlank { "n/a" }} | vkLoader=${hr.vulkanLoaderPresent} vkApi=${hr.vulkanApiVersion.ifBlank { "n/a" }} vkGfx=${hr.vulkanGraphicsQueue} vkCompute=${hr.vulkanComputeQueue} | npu=${hr.npuStatus} (hint=${hr.npuHintDetected}, nnapiExcluded=${hr.nnapiDefaultExcluded})")
            hr.lastSelectionReason?.let { appendLine("RuntimeSelection: $it") }
            hr.lastFallbackReason?.let { appendLine("RuntimeFallback: $it") }
            hr.benchmarkSummary?.let { appendLine("Benchmarks: $it") }
        }
        manifest.aiPlatform?.let { ai ->
            appendLine("AiPlatform: models=${ai.modelsCount} (${ai.modelsTotalBytes}B) | emb=${ai.embeddingsBackendStatus} text=${ai.textGenBackendStatus} vision=${ai.visionOcrStatus} speech=${ai.speechAudioStatus} multi=${ai.multimodalStatus} | offlineOnly=${ai.offlineOnly} paused=${ai.agentsPaused} decisions=${ai.agentDecisionsRecorded}")
            ai.lastGgufHeaderSummary?.let { appendLine("LastGgufHeader: $it") }
            if (ai.llmBackend != null || ai.gpuLatchState != null) {
                appendLine(
                    "LlmBackend: ${ai.llmBackend ?: "unknown"} | gpuOffloadBundled=${ai.gpuOffloadBundled ?: "unknown"} " +
                        "| latch=${ai.gpuLatchState ?: "unknown"}" +
                        (ai.gpuLatchReason?.let { " ($it)" } ?: "") +
                        (ai.llmCoherence?.let { " | coherence=$it" } ?: ""),
                )
            }
        }
        appendLine("Errors: ${manifest.diagnostics.errors.size} | Logs: ${sanitizedLogs.size} | Redactions: ${manifest.redactionsApplied.joinToString().ifEmpty { "none" }}")
        if (checklistItems.isNotEmpty()) {
            val passed = checklistItems.count { it.status == QualificationCheckStatus.PASS }
            val failed = checklistItems.count { it.status == QualificationCheckStatus.FAIL }
            val skipped = checklistItems.count { it.status == QualificationCheckStatus.SKIPPED }
            val pending = checklistItems.count { it.status == QualificationCheckStatus.PENDING }
            val auto = checklistItems.count { it.autoVerified }
            appendLine(
                "Checklist: pass=$passed (auto=$auto) fail=$failed skipped=$skipped " +
                    "pending=$pending total=${checklistItems.size}",
            )
        }
        manifest.benchmarks?.let { bench ->
            appendLine(
                "--- Benchmarks (extended suite): preset=${bench.preset} ranAt=${bench.ranAtIso} " +
                    "durationMs=${bench.durationMillis} ---",
            )
            appendLine(
                "Suite: cases=${bench.casesTotal} verified=${bench.verifiedCount} passed=${bench.passedCount} " +
                    "failed=${bench.failedCount} unsupported=${bench.unsupportedCount} " +
                    "unavailable=${bench.unavailableCount} notTested=${bench.notTestedCount} " +
                    "cancelled=${bench.cancelled} thermal=${bench.thermalBefore}->${bench.thermalAfter} " +
                    "stability=${bench.stabilityOk}",
            )
            bench.cases.forEach { appendLine(DiagnosticBenchmarkMapping.formatRow(it)) }
            if (bench.omittedCaseCount > 0) {
                appendLine("Omitted: ${bench.omittedCaseCount} case(s) beyond the export bound")
            }
            bench.limitations.forEach { appendLine("Limit: $it") }
        }
        appendLine("--- Subsystems ---")
        manifest.diagnostics.subsystems.forEach { (k, v) ->
            appendLine("$k: ${v.status} (${v.detail})")
        }
        appendLine("--- Recent Logs (redacted, last 25) ---")
        sanitizedLogs.takeLast(25).forEach { entry ->
            appendLine("${entry.timestampIso} [${entry.level}/${entry.tag}] ${entry.message}${entry.errorCode?.let { " (code=$it)" } ?: ""}")
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply {
            // Deterministic epoch timestamp avoids leaking unrelated host clock noise in entry headers.
            time = 0L
        }
        zip.putNextEntry(entry)
        zip.write(data)
        zip.closeEntry()
    }

    /**
     * Redacts every free-text capability field before serialization.
     *
     * Capability details are probe-generated today, but probes interpolate device/provider
     * strings; encoding them raw into `capabilities.json` (ZIP bundle and full agent report)
     * would ship a sentinel credential if one ever reached a detail/limitations/title field.
     * Structured fields (id, domain, status, risk tier, API level) are untouched.
     */
    private fun sanitizedCapabilities(capabilities: List<CapabilityDescriptor>): List<CapabilityDescriptor> =
        capabilities.map { descriptor ->
            descriptor.copy(
                title = LogRedactor.redact(descriptor.title).sanitized,
                detail = LogRedactor.redact(descriptor.detail).sanitized,
                limitations = LogRedactor.redact(descriptor.limitations).sanitized,
                evidenceLevel = LogRedactor.redact(descriptor.evidenceLevel).sanitized,
            )
        }

    private fun computeAppliedRules(input: DiagnosticBundleInput): List<String> {
        val rules = linkedSetOf<String>()
        rules.addAll(input.redactionRulesApplied)
        input.logs.forEach { entry ->
            rules.addAll(LogRedactor.redact(entry.tag).appliedRules)
            rules.addAll(LogRedactor.redact(entry.message).appliedRules)
        }
        input.capabilities.forEach { descriptor ->
            rules.addAll(LogRedactor.redact(descriptor.title).appliedRules)
            rules.addAll(LogRedactor.redact(descriptor.detail).appliedRules)
            rules.addAll(LogRedactor.redact(descriptor.limitations).appliedRules)
            rules.addAll(LogRedactor.redact(descriptor.evidenceLevel).appliedRules)
        }
        input.checklistItems.forEach { item ->
            rules.addAll(LogRedactor.redact(item.note).appliedRules)
            item.observedHint?.let { rules.addAll(LogRedactor.redact(it).appliedRules) }
            rules.addAll(LogRedactor.redact(item.autoEvidence).appliedRules)
        }
        input.auditEvents.forEach { ev ->
            rules.addAll(LogRedactor.redact(ev.actor).appliedRules)
            rules.addAll(LogRedactor.redact(ev.capabilityId).appliedRules)
            rules.addAll(LogRedactor.redact(ev.action).appliedRules)
            rules.addAll(LogRedactor.redact(ev.detail).appliedRules)
        }
        return rules.sorted()
    }
}
