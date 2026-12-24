package io.droidnux.core.diagnostics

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
        assertEquals(4, preview.schemaVersion)
        assertEquals(1, preview.errorCount)
        assertTrue(preview.redactionsApplied.contains("email_address"))

        val bundle = builder.buildBundle(input).getOrNull()
        assertNotNull(bundle)
        assertEquals(Sha256.digestHex(bundle!!.zipBytes), bundle.sha256)
        assertTrue(bundle.plainTextSummary.contains("Schema v4"))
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
        assertEquals(4, parsed.schemaVersion)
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
}
