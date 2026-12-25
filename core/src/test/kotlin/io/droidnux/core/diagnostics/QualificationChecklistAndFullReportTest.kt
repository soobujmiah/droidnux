package io.droidnux.core.diagnostics

import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityProviderType
import io.droidnux.core.capability.CapabilityStatus
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.Clock
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.model.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualificationChecklistAndFullReportTest {

    private val buildInfo = BuildInfo(
        applicationId = "io.droidnux.app.debug",
        versionName = "0.3.0-m3-debug",
        versionCode = 4,
        buildVariant = "debug",
        sourceCommit = "4bef1487e02e394ea71d6ca3772caa5ce03ed837",
        ciWorkflow = "Android M3 CI",
        ciRunId = "51558212318",
        ciRunUrl = "https://github.com/soobujmiah/droidnux/actions/runs/51558212318",
        buildOrigin = "github-actions",
        buildTimestamp = "2026-12-24T09:44:37Z",
        minSdk = 29,
        targetSdk = 36,
        compileSdk = "37.2",
        gradleVersion = "9.6.0",
        agpVersion = "9.5.3",
        kotlinVersion = "2.5.0",
        composeBom = "2026.11.01",
        isDebuggable = true,
    )

    private val device = DeviceProfile(
        manufacturer = "Xiaomi",
        model = "25053RT47C",
        androidRelease = "16",
        androidApi = 36,
        primaryAbi = "arm64-v8a",
        supportedAbis = listOf("arm64-v8a"),
        totalRamMb = 11233,
        availableRamMb = 3408,
        isLowMemory = false,
        thermalStatus = "NONE",
        isPowerSaveMode = false,
        workspacePartitionFreeMb = 58105,
    )

    private val cap = CapabilityDescriptor(
        id = "workstation.compute_broker",
        domain = CapabilityDomain.WORKSTATION,
        title = "CPU / GPU / NPU Runtime Broker",
        provider = CapabilityProviderType.PUBLIC_SDK,
        status = CapabilityStatus.AVAILABLE,
        riskTier = RiskTier.R1,
        requiredApiLevel = 29,
        isOptional = false,
        isUserGrantable = false,
        detail = "CPU=CORRECT_EXECUTION; GPU=DISCOVERED",
        limitations = "Unbundled NPU",
        evidenceLevel = "E1",
        lastCheckedEpochMillis = 100L,
    )

    @Test
    fun checklist_hasUniqueIds_manualOnlyNeverAutoPasses_andRedactsNotes() {
        val defs = QualificationChecklistCatalog.definitions
        assertEquals(defs.size, defs.map { it.id }.distinct().size)
        assertTrue(defs.filter { it.featureId == "TERM-01" }.all { it.manualOnly })

        val logs = listOf(
            LogEntry("2026-12-24T12:00:00Z", LogLevel.INFO, "runtime", "Verified compute backend=gpu-vulkan-spirv ok=true"),
            LogEntry("2026-12-24T12:00:01Z", LogLevel.INFO, "supervisor", "Stopped 1 active session(s) reason=TERMINATED_BY_LIFECYCLE trigger=user_stop_all"),
        )
        val hints = QualificationChecklistCatalog.evaluateHints(logs, null)
        assertTrue(hints["GPU-01"]?.contains("gpu-vulkan-spirv ok=true") == true)
        assertTrue(hints["SYS-01"]?.contains("stopAll=yes") == true)

        val persisted = listOf(
            QualificationChecklistCatalog.sanitizeEntry(
                QualificationCheckEntry(
                    id = "TERM-01b",
                    status = QualificationCheckStatus.PASS,
                    note = "Bangla worked; secret Bearer my-token-123 and user@example.com",
                    updatedAtIso = "2026-12-24T12:05:00Z",
                ),
            ),
        )
        val merged = QualificationChecklistCatalog.merge(persisted, hints)
        val gpu = merged.first { it.definition.id == "GPU-01" }
        assertEquals(QualificationCheckStatus.PENDING, gpu.status)
        assertNotNull(gpu.observedHint)

        val bangla = merged.first { it.definition.id == "TERM-01b" }
        assertEquals(QualificationCheckStatus.PASS, bangla.status)
        assertNull(bangla.observedHint)
        assertFalse(bangla.note.contains("my-token-123"))
        assertFalse(bangla.note.contains("user@example.com"))
    }

    @Test
    fun machineEvidenceAutoPassesOnlyProvableChecks_andOwnerStatusWins() {
        // Reproduces the E5 complaint: five exports showed pass=0 pending=16 while logs.jsonl already
        // proved GPU compute, NPU refusal, model import, embeddings and a GPU-offloaded load.
        val logs = listOf(
            LogEntry("2026-12-25T14:11:59Z", LogLevel.INFO, "runtime", "Verified compute backend=gpu-vulkan-spirv tier=CORRECT_EXECUTION ok=true fallback=none"),
            LogEntry("2026-12-25T14:12:05Z", LogLevel.INFO, "runtime", "Verified compute backend=gpu-vulkan-spirv tier=CORRECT_EXECUTION ok=true fallback=none"),
            LogEntry("2026-12-25T14:12:09Z", LogLevel.INFO, "runtime", "Verified compute backend=gpu-vulkan-spirv tier=CORRECT_EXECUTION ok=true fallback=none"),
            LogEntry("2026-12-25T14:13:15Z", LogLevel.INFO, "ai-models", "Imported model=qwen2.5-0.5b-instruct-q4_0.gguf format=GGUF bytes=428730208 sha=7671c0c304e6 gguf=true"),
            LogEntry("2026-12-25T14:14:29Z", LogLevel.INFO, "ai-llm", "Loaded model=qwen2.5-0.5b-instruct-q4_0.gguf elapsed=716ms params=630M; backend=CPU"),
            LogEntry("2026-12-25T14:16:07Z", LogLevel.INFO, "ai-inference", "Embedding session=inf-bcc6cf7c elapsed=5ms docs=4; topK=4; topScore=0.461; dim=128"),
        )
        val hardware = DiagnosticHardwareRuntimeSection(
            cpuAbi = "arm64-v8a",
            cpuCores = 8,
            cpuSimd = "ARM64 NEON + DotProd + I8MM",
            cpuNativeKernelLoaded = true,
            glesVersion = "OpenGL ES 3.2",
            glesRenderer = "Adreno (TM) 825",
            vulkanLoaderPresent = true,
            vulkanApiVersion = "1.3.284",
            vulkanDeviceName = "Adreno (TM) 825",
            vulkanGraphicsQueue = true,
            vulkanComputeQueue = true,
            npuHintDetected = true,
            npuStatus = "UNAVAILABLE",
            nnapiDefaultExcluded = true,
            thermalLevel = "NONE",
        )
        val evidence = QualificationChecklistCatalog.broadcastMachineEvidence(logs, hardware)
        assertTrue(evidence.containsKey("GPU-01"))
        assertTrue(evidence.containsKey("GPU-02"))
        assertTrue(evidence.containsKey("NPU-03"))
        assertTrue(evidence.containsKey("AI-01"))
        assertTrue(evidence.containsKey("AI-05"))
        // No generation line in E5 -> AI-04 must stay pending, never be auto-passed.
        assertFalse(evidence.containsKey("AI-04"))

        val ownerEntry = QualificationChecklistCatalog.sanitizeEntry(
            QualificationCheckEntry(id = "GPU-01", status = QualificationCheckStatus.FAIL, note = "owner saw artifacts"),
        )
        val merged = QualificationChecklistCatalog.merge(listOf(ownerEntry), emptyMap(), evidence)
        val gpu01 = merged.first { it.definition.id == "GPU-01" }
        assertEquals(QualificationCheckStatus.FAIL, gpu01.status) // owner wins
        assertFalse(gpu01.autoVerified)
        val ai01 = merged.first { it.definition.id == "AI-01" }
        assertEquals(QualificationCheckStatus.PASS, ai01.status)
        assertTrue(ai01.autoVerified)
        assertTrue(ai01.autoEvidence.contains("import"))
        // Manual-only checks can never auto-pass, even with evidence present.
        val term = merged.first { it.definition.id == "TERM-01b" }
        assertEquals(QualificationCheckStatus.PENDING, term.status)
        assertFalse(term.autoVerified)
        // AI-04 has no generation evidence in this snapshot.
        assertEquals(QualificationCheckStatus.PENDING, merged.first { it.definition.id == "AI-04" }.status)
    }

    @Test
    fun buildFullAgentReport_includesAllLogsJsonChecklistAuditAndChecksums() {
        val builder = DiagnosticBundleBuilder(clock = Clock { 1_766_520_000_000L })
        val logs = (1..40).map { i ->
            LogEntry(
                timestampIso = "2026-12-24T12:00:${(i % 60).toString().padStart(2, '0')}Z",
                level = LogLevel.INFO,
                tag = "test",
                message = if (i == 5) "entry-$i Bearer leaked-secret-xyz" else "entry-$i",
            )
        }
        val checklist = QualificationChecklistCatalog.merge(
            listOf(
                QualificationCheckEntry("TERM-01a", QualificationCheckStatus.PASS, "IME live preview OK"),
            ),
        )
        val audit = listOf(
            AuditEvent(
                id = "a1",
                timestampIso = "2026-12-24T12:00:00Z",
                actor = "owner",
                domain = CapabilityDomain.WORKSTATION,
                capabilityId = "workstation.compute_broker",
                action = "VERIFY_COMPUTE",
                riskTier = RiskTier.R1,
                outcome = AuditOutcome.SUCCEEDED,
                detail = "token email=me@example.com",
            ),
        )
        val input = DiagnosticBundleInput(
            buildInfo = buildInfo,
            deviceProfile = device,
            capabilities = listOf(cap),
            workspaceSnapshot = null,
            taskSnapshot = TaskSnapshot(),
            logs = logs,
            redactionRulesApplied = emptySet(),
            checklistItems = checklist,
            auditEvents = audit,
        )

        val report = builder.buildFullAgentReport(input).getOrNull()
        assertNotNull(report)
        assertEquals(40, report!!.includedLogCount)
        assertEquals(0, report.omittedLogCount)
        assertTrue(report.text.contains("entry-1"))
        assertTrue(report.text.contains("entry-40"))
        assertTrue(report.text.contains("--- manifest.json ---"))
        assertTrue(report.text.contains("--- capabilities.json ---"))
        assertTrue(report.text.contains("--- Qualification Checklist Details ---"))
        assertTrue(report.text.contains("IME live preview OK"))
        assertTrue(report.text.contains("--- Capability Audit Events"))
        assertTrue(report.text.contains("--- Section SHA-256 Checksums ---"))
        assertFalse(report.text.contains("leaked-secret-xyz"))
        assertFalse(report.text.contains("me@example.com"))

        // Clipboard size cap trims oldest log lines while keeping report valid.
        val capped = builder.buildFullAgentReport(input, maxBytes = 8_000).getOrNull()
        assertNotNull(capped)
        assertTrue(capped!!.omittedLogCount > 0)
        assertTrue(capped.text.contains("--- Section SHA-256 Checksums ---"))

        // Privacy filter still rejects leaked PEM private key header.
        val rejected = builder.buildFullAgentReport(
            input.copy(logs = listOf(LogEntry("t", LogLevel.ERROR, "k", "-----BEGIN PRIVATE KEY-----"))),
        )
        assertEquals(ErrorCode.DIAGNOSTIC_SCHEMA_INVALID, rejected.errorOrNull()?.code)
    }
}
