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
