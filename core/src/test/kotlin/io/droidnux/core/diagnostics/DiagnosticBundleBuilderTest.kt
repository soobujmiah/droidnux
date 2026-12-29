package io.droidnux.core.diagnostics

import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityProviderType
import io.droidnux.core.capability.CapabilityStatus
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.lifecycle.TaskStatus
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.Sha256
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.model.getOrNull
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticBundleBuilderTest {

    private val sampleBuildInfo = BuildInfo(
        applicationId = "io.droidnux.app.debug",
        versionName = "0.1.0-m1-debug",
        versionCode = 1,
        buildVariant = "debug",
        sourceCommit = "abcdef123456",
        ciWorkflow = "Android M1 CI",
        ciRunId = "42",
        ciRunUrl = "https://github.com/soobujmiah/droidnux/actions/runs/42",
        buildOrigin = "github-actions",
        buildTimestamp = "2026-12-23T20:00:00Z",
        minSdk = 29,
        targetSdk = 36,
        compileSdk = "37.2",
        gradleVersion = "9.6.0",
        agpVersion = "9.5.3",
        kotlinVersion = "2.5.0",
        composeBom = "2026.11.01",
        isDebuggable = true,
    )

    private val sampleDevice = DeviceProfile(
        manufacturer = "Xiaomi",
        model = "25053RT47C",
        androidRelease = "16",
        androidApi = 36,
        primaryAbi = "arm64-v8a",
        supportedAbis = listOf("arm64-v8a"),
        totalRamMb = 12288,
        availableRamMb = 6144,
        isLowMemory = false,
        thermalStatus = "NONE",
        isPowerSaveMode = false,
        workspacePartitionFreeMb = 50000,
    )

    private val sampleCap = CapabilityDescriptor(
        id = "android.app_private_workspace",
        domain = CapabilityDomain.ANDROID_NATIVE,
        title = "App-Private Workspace",
        provider = CapabilityProviderType.PUBLIC_SDK,
        status = CapabilityStatus.AVAILABLE,
        riskTier = RiskTier.R1,
        requiredApiLevel = 29,
        isOptional = false,
        isUserGrantable = false,
        detail = "Private storage ready",
        limitations = "App-private only",
        evidenceLevel = "E1",
        lastCheckedEpochMillis = 100L,
    )

    @Test
    fun buildBundle_producesValidZipMatchingChecksumsAndPrivacyRules() {
        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val input = DiagnosticBundleInput(
            buildInfo = sampleBuildInfo,
            deviceProfile = sampleDevice,
            capabilities = listOf(sampleCap),
            workspaceSnapshot = null,
            taskSnapshot = TaskSnapshot(status = TaskStatus.SUCCEEDED, progressPercent = 100),
            logs = listOf(
                LogEntry(
                    timestampIso = "2026-12-23T20:00:00Z",
                    level = LogLevel.ERROR,
                    tag = "test",
                    message = "failed with Bearer super-secret-token and email=me@example.com",
                    errorCode = ErrorCode.WORKSPACE_IO_ERROR.name,
                    redacted = false,
                ),
            ),
            redactionRulesApplied = setOf("bearer_token"),
            execution = DiagnosticExecutionSection(
                engineId = "l0-bionic-sh",
                engineTier = "L0_BIONIC",
                isolationLevel = "APP_SANDBOX_ONLY",
                engineAvailable = true,
                pageSizeBytes = 16384,
                activeSessions = 1,
                totalSessionsTracked = 2,
                installedRootfsCount = 0,
                lastExitCode = 0,
                lastElapsedMs = 42L,
            ),
        )

        val preview = builder.buildPreview(input)
        assertEquals(5, preview.schemaVersion)
        assertEquals(1, preview.errorCount)
        assertTrue(preview.redactionsApplied.contains("email_address"))

        val bundle = builder.buildBundle(input).getOrNull()
        assertNotNull(bundle)
        assertEquals(Sha256.digestHex(bundle!!.zipBytes), bundle.sha256)
        assertTrue(bundle.plainTextSummary.contains("Schema v5"))
        assertTrue(bundle.plainTextSummary.contains("l0-bionic-sh"))
        assertFalse(bundle.plainTextSummary.contains("super-secret-token"))

        val files = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bundle.zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                files[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        assertEquals(
            setOf(
                DiagnosticSchema.MANIFEST_FILE,
                DiagnosticSchema.CAPABILITIES_FILE,
                DiagnosticSchema.LOGS_FILE,
                DiagnosticSchema.SUMMARY_FILE,
                DiagnosticSchema.CHECKSUMS_FILE,
            ),
            files.keys,
        )

        val manifestRaw = String(files[DiagnosticSchema.MANIFEST_FILE]!!, Charsets.UTF_8)
        val logsRaw = String(files[DiagnosticSchema.LOGS_FILE]!!, Charsets.UTF_8)
        assertFalse(logsRaw.contains("super-secret-token"))
        assertFalse(logsRaw.contains("me@example.com"))

        val parsed = Json.decodeFromString(DiagnosticManifest.serializer(), manifestRaw)
        assertEquals(5, parsed.schemaVersion)
        assertEquals("abcdef123456", parsed.build.sourceCommit)
        assertEquals("42", parsed.build.runId)
        assertEquals(36, parsed.device.androidApi)
        assertEquals(16384, parsed.execution?.pageSizeBytes)

        val checksumLines = String(files[DiagnosticSchema.CHECKSUMS_FILE]!!, Charsets.UTF_8)
            .trim()
            .lines()
        assertEquals(4, checksumLines.size)
        checksumLines.forEach { line ->
            val (expectedHash, name) = line.split("  ")
            assertEquals(expectedHash, Sha256.digestHex(files[name]!!))
        }
    }

    @Test
    fun schemaValidator_rejectsBadVersionBlankCommitAndLeakedKey() {
        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val validManifest = builder.buildBundle(
            DiagnosticBundleInput(
                buildInfo = sampleBuildInfo,
                deviceProfile = sampleDevice,
                capabilities = listOf(sampleCap),
                workspaceSnapshot = null,
                taskSnapshot = TaskSnapshot(),
                logs = emptyList(),
                redactionRulesApplied = emptySet(),
            ),
        ).getOrNull()!!.manifest

        assertEquals(
            ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            DiagnosticSchemaValidator.validate(validManifest.copy(schemaVersion = 99), "{}").errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            DiagnosticSchemaValidator.validate(
                validManifest.copy(build = validManifest.build.copy(sourceCommit = "")),
                "{}",
            ).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            DiagnosticSchemaValidator.validate(validManifest, "-----BEGIN PRIVATE KEY-----").errorOrNull()?.code,
        )
    }

    @Test
    fun qualificationChecklist_emitsReadOnlyM4HintsFromLogs() {
        val logs = listOf(
            LogEntry("2026-12-24T17:31:50Z", LogLevel.INFO, "runtime", "Synthetic GPU fallback drill ok=true fallback=synthetic_test_fault"),
            LogEntry("2026-12-24T17:34:09Z", LogLevel.INFO, "ai-inference", "Embedding session=inf-1 elapsed=13ms"),
            LogEntry("2026-12-24T17:35:00Z", LogLevel.INFO, "ai-models", "Imported model=demo.gguf format=GGUF"),
            LogEntry("2026-12-24T17:35:10Z", LogLevel.INFO, "agent-broker", "tool=workspace.files.read risk=R0 outcome=BLOCKED_PROMPT_INJECTION"),
        )
        val hints = QualificationChecklistCatalog.evaluateHints(logs, null)
        assertNotNull(hints["GPU-02-DRILL"])
        assertNotNull(hints["AI-01"])
        assertNotNull(hints["AI-05"])
        assertNotNull(hints["AGT-05"])
    }

    private val sampleBenchmarkSection = DiagnosticBenchmarkSection(
        suiteSchemaVersion = 1,
        preset = "Standard (60 s sustained)",
        ranAtIso = "2026-12-25T10:00:00Z",
        durationMillis = 69_195,
        casesTotal = 3,
        verifiedCount = 1,
        passedCount = 1,
        failedCount = 0,
        unsupportedCount = 1,
        unavailableCount = 0,
        notTestedCount = 0,
        cancelled = false,
        thermalBefore = "NONE",
        thermalAfter = "NONE",
        stabilityOk = true,
        scoringPolicy = "no composite score",
        limitations = listOf("Sustained run is bounded by the preset."),
        cases = listOf(
            DiagnosticBenchmarkCase(
                caseId = "gpu_int_vector_1048576_ops",
                category = "GPU_COMPUTE",
                title = "GPU integer vector transform (1048576)",
                status = "VERIFIED",
                backendId = "gpu-vulkan-spirv",
                provider = "Vulkan 1.3.284 (Adreno (TM) 825)",
                workload = "vec_transform_i32 n=1048576 via SPIR-V",
                metric = "OPERATIONS_PER_SECOND",
                value = 1234.5,
                formattedValue = "1234.50 MOps/s",
                medianMs = 1.7,
                p95Ms = 1.9,
                sampleCount = 5,
                correct = true,
                verifiedExecution = true,
            ),
            DiagnosticBenchmarkCase(
                caseId = "gpu_supported_vector_cap",
                category = "GPU_COMPUTE",
                title = "Largest configured GPU size that dispatched",
                status = "PASSED",
                backendId = "gpu-vulkan-spirv",
                provider = "Vulkan 1.3.284 (Adreno (TM) 825)",
                workload = "probe over 4096/65536/262144/1048576 elements",
                metric = "NONE",
                value = 1048576.0,
                formattedValue = "1048576 ints",
                correct = true,
                verifiedExecution = true,
            ),
            DiagnosticBenchmarkCase(
                caseId = "gpu_gemm_fp32_unsupported",
                category = "GPU_COMPUTE",
                title = "GPU FP32 GEMM",
                status = "UNSUPPORTED",
                backendId = "none",
                provider = "none",
                workload = "n/a",
                metric = "NONE",
                value = 0.0,
                formattedValue = "unsupported",
                reason = "No shaderc/glslc toolchain is bundled",
            ),
        ),
    )

    @Test
    fun exportIncludesPerCaseBenchmarkRowsAndTheirReasons() {
        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val input = DiagnosticBundleInput(
            buildInfo = sampleBuildInfo,
            deviceProfile = sampleDevice,
            capabilities = listOf(sampleCap),
            workspaceSnapshot = null,
            taskSnapshot = TaskSnapshot(),
            logs = emptyList(),
            redactionRulesApplied = emptySet(),
            benchmarks = sampleBenchmarkSection,
        )

        val bundle = builder.buildBundle(input).getOrNull()
        assertNotNull(bundle)
        val summary = bundle!!.plainTextSummary
        assertTrue(summary.contains("--- Benchmarks (extended suite)"))
        assertTrue(summary.contains("Suite: cases=3 verified=1 passed=1 failed=0 unsupported=1"))
        assertTrue(summary.contains("gpu_int_vector_1048576_ops"))
        assertTrue(summary.contains("backend=gpu-vulkan-spirv"))
        assertTrue(summary.contains("med=1.70ms p95=1.90ms n=5"))
        // The reason for a non-verified row must survive into the summary, not just the JSON.
        assertTrue(summary.contains("reason=No shaderc/glslc toolchain is bundled"))

        val parsed = Json.decodeFromString(DiagnosticManifest.serializer(), bundle.manifest.let {
            Json.encodeToString(DiagnosticManifest.serializer(), it)
        })
        assertEquals(3, parsed.benchmarks?.casesTotal)
        assertEquals("gpu-vulkan-spirv", parsed.benchmarks?.cases?.first()?.backendId)
        assertEquals("UNSUPPORTED", parsed.benchmarks?.cases?.last()?.status)
        assertEquals(0, parsed.benchmarks?.omittedCaseCount)
    }

    @Test
    fun schemaValidatorRejectsInconsistentBenchmarkCounts() {
        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val manifest = builder.buildBundle(
            DiagnosticBundleInput(
                buildInfo = sampleBuildInfo,
                deviceProfile = sampleDevice,
                capabilities = listOf(sampleCap),
                workspaceSnapshot = null,
                taskSnapshot = TaskSnapshot(),
                logs = emptyList(),
                redactionRulesApplied = emptySet(),
                benchmarks = sampleBenchmarkSection,
            ),
        ).getOrNull()!!.manifest

        val badCounts = manifest.copy(
            benchmarks = sampleBenchmarkSection.copy(casesTotal = 9),
        )
        assertEquals(
            ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            DiagnosticSchemaValidator.validate(badCounts, "{}").errorOrNull()?.code,
        )

        val badRows = manifest.copy(
            benchmarks = sampleBenchmarkSection.copy(cases = emptyList(), omittedCaseCount = 0),
        )
        assertEquals(
            ErrorCode.DIAGNOSTIC_SCHEMA_INVALID,
            DiagnosticSchemaValidator.validate(badRows, "{}").errorOrNull()?.code,
        )
    }

    /**
     * Canary regression (SEC-01/M1-SEC-06 defense in depth): sentinel credentials planted in
     * every free-text surface that reaches an export — log tag/message, capability
     * title/detail/limitations, checklist note/hint/auto-evidence and audit fields — must not
     * appear in any ZIP entry, the plain-text summary, or the full agent report. Before the
     * capability-redaction fix, `capabilities.json` was encoded raw, so an `sk-…` sentinel in a
     * capability detail shipped verbatim (the schema validator only blocks PEM/GitHub/AKIA).
     */
    @Test
    fun canaryCredentialsNeverReachAnyExportSurface() {
        val apiKeyCanary = "sk-CANARYAPIKEY0001abcdef"
        val githubCanary = "ghp_" + "CANARYGITHUBTOKEN123456"
        val bearerCanary = "CANARYBEARERTOKEN123456"

        val poisonedCapability = sampleCap.copy(
            title = "Workspace $apiKeyCanary",
            detail = "provider key $apiKeyCanary ready",
            limitations = "last failure used Bearer $bearerCanary",
        )
        val poisonedLog = LogEntry(
            timestampIso = "2026-12-23T20:00:00Z",
            level = LogLevel.ERROR,
            tag = "test-$apiKeyCanary",
            message = "failed key=$apiKeyCanary github=$githubCanary bearer=Bearer $bearerCanary",
            errorCode = ErrorCode.WORKSPACE_IO_ERROR.name,
            redacted = false,
        )
        val poisonedChecklist = QualificationCheckItem(
            definition = QualificationCheckDefinition(
                id = "CANARY-01",
                featureId = "SEC-02",
                title = "Canary checklist item",
                instructions = "synthetic",
            ),
            status = QualificationCheckStatus.PENDING,
            note = "note $apiKeyCanary",
            observedHint = "hint $githubCanary",
            autoVerified = true,
            autoEvidence = "auto Bearer $bearerCanary",
        )
        val poisonedAudit = AuditEvent(
            id = "audit-canary",
            timestampIso = "2026-12-23T20:00:00Z",
            actor = "actor-$apiKeyCanary",
            domain = CapabilityDomain.ANDROID_NATIVE,
            capabilityId = "android.app_private_workspace",
            action = "check-$githubCanary",
            riskTier = RiskTier.R1,
            outcome = AuditOutcome.FAILED,
            detail = "detail Bearer $bearerCanary",
        )

        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val input = DiagnosticBundleInput(
            buildInfo = sampleBuildInfo,
            deviceProfile = sampleDevice,
            capabilities = listOf(poisonedCapability),
            workspaceSnapshot = null,
            taskSnapshot = TaskSnapshot(),
            logs = listOf(poisonedLog),
            redactionRulesApplied = emptySet(),
            checklistItems = listOf(poisonedChecklist),
            auditEvents = listOf(poisonedAudit),
        )

        val preview = builder.buildPreview(input)
        assertTrue(preview.redactionsApplied.contains("api_key_prefix"))
        assertTrue(preview.redactionsApplied.contains("github_token"))
        assertTrue(preview.redactionsApplied.contains("bearer_token"))

        val sentinels = listOf(apiKeyCanary, githubCanary, bearerCanary)

        val bundle = builder.buildBundle(input).getOrNull()
        assertNotNull("bundle with redacted canaries must pass the privacy validator", bundle)
        val zipTexts = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bundle!!.zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                zipTexts += zip.readBytes().decodeToString()
                zip.closeEntry()
            }
        }
        val bundleSurface = (zipTexts + listOf(bundle.plainTextSummary, bundle.sanitizedLogsText))
            .joinToString("\n")
        sentinels.forEach { sentinel ->
            assertFalse("canary leaked into bundle surface: $sentinel", bundleSurface.contains(sentinel))
        }
        assertTrue(bundleSurface.contains("[REDACTED_API_KEY]"))

        val report = builder.buildFullAgentReport(input).getOrNull()
        assertNotNull(report)
        sentinels.forEach { sentinel ->
            assertFalse("canary leaked into full report: $sentinel", report!!.text.contains(sentinel))
        }
    }
}
