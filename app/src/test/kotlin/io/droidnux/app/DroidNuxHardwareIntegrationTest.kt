package io.droidnux.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.screens.RuntimeScreen
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.diagnostics.DiagnosticBundleBuilder
import io.droidnux.core.diagnostics.DiagnosticBundleInput
import io.droidnux.core.diagnostics.DiagnosticHardwareRuntimeSection
import io.droidnux.core.diagnostics.DiagnosticSchema
import io.droidnux.core.hardware.BackendPreference
import io.droidnux.core.hardware.ComputeExecutionRequest
import io.droidnux.core.hardware.ComputeWorkload
import io.droidnux.core.hardware.CpuComputeBackend
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.HardwareCapabilityIds
import io.droidnux.core.hardware.HardwareCapabilityState
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.model.getOrNull
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp", application = DroidNuxApplication::class)
class DroidNuxHardwareIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hardwareDiscovery_andBroker_fallBackSafelyOnJvmWithoutVulkanOrNpu() {
        val app = ApplicationProvider.getApplicationContext<Context>() as DroidNuxApplication
        WorkManagerTestInitHelper.initializeTestWorkManager(app)

        val snap = app.container.hardwareDiscovery.captureSnapshot()
        assertTrue(snap.entries.any { it.id == HardwareCapabilityIds.CPU_RUNTIME })
        assertTrue(snap.entries.any { it.id == HardwareCapabilityIds.GPU_GLES_GRAPHICS })
        assertTrue(snap.entries.any { it.id == HardwareCapabilityIds.GPU_VULKAN_GRAPHICS })
        val vkCompute = snap.entries.first { it.id == HardwareCapabilityIds.GPU_VULKAN_COMPUTE }
        assertTrue(
            vkCompute.state == HardwareCapabilityState.UNAVAILABLE ||
                vkCompute.state == HardwareCapabilityState.UNSUPPORTED,
        )
        val npu = snap.entries.first { it.id == HardwareCapabilityIds.NPU_RUNTIME_ADAPTER }
        assertEquals(HardwareCapabilityState.UNAVAILABLE, npu.state)
        assertEquals(EvidenceTier.NONE, npu.evidenceTier)
        assertFalse(snap.npu.appAccessVerified)
        assertTrue(snap.npu.nnapiDefaultExcluded)

        // PREFER_GPU on Robolectric (no native libvulkan) must deterministically fall back to CPU.
        val res = app.container.runtimeBroker.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1, 2, 3, 4)),
                preference = BackendPreference.PREFER_GPU,
            ),
        )
        assertTrue(res is AppResult.Success)
        val ok = (res as AppResult.Success).value
        assertEquals(CpuComputeBackend.BACKEND_ID, ok.backendId)
        assertTrue(ok.fallback != null)

        // Diagnostic Schema v3 includes hardware_runtime summary cleanly.
        val bundleRes = DiagnosticBundleBuilder().buildBundle(
            DiagnosticBundleInput(
                buildInfo = app.container.buildInfoProvider.getBuildInfo(),
                deviceProfile = app.container.deviceInfoProvider.captureProfile(),
                capabilities = emptyList(),
                workspaceSnapshot = null,
                taskSnapshot = TaskSnapshot(),
                logs = emptyList(),
                redactionRulesApplied = emptySet(),
                hardwareRuntime = DiagnosticHardwareRuntimeSection(
                    cpuAbi = snap.cpu.primaryAbi,
                    cpuCores = snap.cpu.onlineCores,
                    cpuSimd = snap.cpu.simdLabel,
                    cpuNativeKernelLoaded = snap.cpu.nativeKernelLoaded,
                    glesVersion = snap.graphicsApi.glesVersion,
                    glesRenderer = snap.graphicsApi.glesRenderer,
                    vulkanLoaderPresent = snap.vulkan.loaderPresent,
                    vulkanApiVersion = snap.vulkan.apiVersion,
                    vulkanDeviceName = snap.vulkan.deviceName,
                    vulkanGraphicsQueue = snap.vulkan.graphicsQueueSupported,
                    vulkanComputeQueue = snap.vulkan.computeQueueSupported,
                    npuHintDetected = snap.npu.hardwareHintDetected,
                    npuStatus = "UNAVAILABLE",
                ),
            ),
        )
        assertTrue(bundleRes is AppResult.Success)
        val bundle = (bundleRes as AppResult.Success).value
        assertEquals(DiagnosticSchema.CURRENT_SCHEMA_VERSION, bundle.manifest.schemaVersion)
        assertTrue(bundle.plainTextSummary.contains("HardwareRuntime:"))
        assertTrue(bundle.plainTextSummary.contains("npu=UNAVAILABLE"))
        // Verify workstation.compute_broker capability reflects live backend evidence (not stale E0) after CPU execution.
        val brokerCap = runBlocking { app.container.capabilityBroker.inspectAll() }
            .first { it.id == io.droidnux.core.capability.CapabilityIds.WORKSTATION_COMPUTE_BROKER }
        assertTrue(brokerCap.detail.contains("CPU=CORRECT_EXECUTION") || brokerCap.detail.contains("CPU=SUSTAINED_STABILITY"))
        assertTrue(brokerCap.evidenceLevel == "E1" || brokerCap.evidenceLevel == "E2")
    }

    @Test
    fun capabilityProbes_containNoStaleM1M2BaselineStrings_andSummaryClarifiesOsPageSize() {
        val app = ApplicationProvider.getApplicationContext<Context>() as DroidNuxApplication
        val caps = runBlocking { app.container.capabilityBroker.inspectAll() }
        assertTrue(caps.none { it.detail.contains("M1–M2 baseline") || it.limitations.contains("M1–M2 baseline") })
        assertTrue(caps.none { it.limitations.contains("arrives in M3") })
        assertTrue(caps.none { it.detail.contains("in M2") || it.limitations.contains("in M2") })
        val bundle = DiagnosticBundleBuilder().buildBundle(
            DiagnosticBundleInput(
                buildInfo = app.container.buildInfoProvider.getBuildInfo(),
                deviceProfile = app.container.deviceInfoProvider.captureProfile(),
                capabilities = caps,
                workspaceSnapshot = null,
                taskSnapshot = TaskSnapshot(),
                logs = emptyList(),
                redactionRulesApplied = emptySet(),
                execution = io.droidnux.core.diagnostics.DiagnosticExecutionSection(
                    engineId = "l0-bionic-sh",
                    engineTier = "L0_BIONIC",
                    isolationLevel = "APP_SANDBOX_ONLY",
                    engineAvailable = true,
                    pageSizeBytes = 4096,
                    activeSessions = 0,
                    totalSessionsTracked = 0,
                    installedRootfsCount = 0,
                ),
            ),
        ).getOrNull()!!
        assertTrue(bundle.plainTextSummary.contains("osPageSize=4096B"))
        assertTrue(bundle.plainTextSummary.contains("ELF LOAD alignment checked separately in CI"))
    }

    @Test
    fun runtimeScreen_rendersHonestGraphicsComputeAndNpuSeparation() {
        val app = ApplicationProvider.getApplicationContext<Context>() as DroidNuxApplication
        val snap = app.container.hardwareDiscovery.captureSnapshot()

        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                RuntimeScreen(
                    state = MainUiState(hardwareSnapshot = snap),
                    onRefresh = {},
                    onSelectPreference = {},
                    onVerifyCompute = {},
                    onRunBenchmarks = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hardware Runtime Platform").assertIsDisplayed()
        composeRule.onNodeWithText("Detection ≠ Execution ≠ Qualification").assertIsDisplayed()
        composeRule.onNodeWithTag("runtime_list")
            .performScrollToNode(hasText("NPU Runtime Adapter (Unbundled)"))
        composeRule.onNodeWithText("NPU Runtime Adapter (Unbundled)").assertIsDisplayed()
    }
}
