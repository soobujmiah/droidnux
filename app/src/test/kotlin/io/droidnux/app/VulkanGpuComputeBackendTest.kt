package io.droidnux.app

import io.droidnux.app.platform.hardware.NativeRuntimeBridge
import io.droidnux.app.platform.hardware.VulkanExecOutcome
import io.droidnux.app.platform.hardware.VulkanGpuComputeBackend
import io.droidnux.core.hardware.ComputeExecutionRequest
import io.droidnux.core.hardware.ComputeOutput
import io.droidnux.core.hardware.ComputeReferenceKernels
import io.droidnux.core.hardware.ComputeWorkload
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.ThermalPolicyLevel
import io.droidnux.core.hardware.VulkanDiscoveryInfo
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VulkanGpuComputeBackendTest {

    private val fakeSpirv = ByteArray(24) { it.toByte() }

    private fun computeProbe() = VulkanDiscoveryInfo(
        loaderPresent = true,
        instanceCreated = true,
        deviceCount = 1,
        deviceName = "TestVulkanGPU",
        deviceType = "INTEGRATED_GPU",
        apiVersion = "1.3.0",
        driverVersion = "42",
        graphicsQueueSupported = true,
        computeQueueSupported = true,
        maxComputeWorkGroupX = 65535,
        maxPushConstantsBytes = 128,
    )

    @Test
    fun graphicsOnlyVulkanDevice_isRejectedForCompute() {
        val backend = VulkanGpuComputeBackend(
            spirvLoader = { fakeSpirv },
            vulkanProbeProvider = { computeProbe().copy(computeQueueSupported = false) },
            vulkanExecProvider = { _, _ -> error("must not dispatch without compute queue") },
        )
        val init = backend.initialize()
        assertTrue(init is AppResult.Failure)
        assertEquals(ErrorCode.COMPUTE_BACKEND_UNAVAILABLE, (init as AppResult.Failure).error.code)
        assertFalse(backend.descriptor().available)
        assertEquals(EvidenceTier.NONE, backend.descriptor().evidenceTier)
    }

    @Test
    fun validComputeReadback_promotesToCorrectExecution() {
        val input = intArrayOf(0, 1, 5, 42, 0x12345678)
        val expected = input.map { ComputeReferenceKernels.vecTransformElement(it) }.toIntArray()
        val backend = VulkanGpuComputeBackend(
            spirvLoader = { fakeSpirv },
            vulkanProbeProvider = { computeProbe() },
            vulkanExecProvider = { _, data ->
                VulkanExecOutcome(data.map { ComputeReferenceKernels.vecTransformElement(it) }.toIntArray(), null)
            },
        )
        val res = backend.execute(ComputeExecutionRequest(ComputeWorkload.VecTransformI32(input)))
        assertTrue(res is AppResult.Success)
        val ok = (res as AppResult.Success).value
        assertEquals(EvidenceTier.CORRECT_EXECUTION, ok.evidenceTier)
        assertArrayEquals(expected, (ok.output as ComputeOutput.IntVector).data)
        backend.teardown()
    }

    @Test
    fun corruptedGpuReadback_failsValidationAndDoesNotPromoteTier() {
        val backend = VulkanGpuComputeBackend(
            spirvLoader = { fakeSpirv },
            vulkanProbeProvider = { computeProbe() },
            vulkanExecProvider = { _, data -> VulkanExecOutcome(IntArray(data.size) { 999 }, null) },
        )
        val res = backend.execute(ComputeExecutionRequest(ComputeWorkload.VecTransformI32(intArrayOf(1, 2, 3))))
        assertTrue(res is AppResult.Failure)
        assertEquals(ErrorCode.COMPUTE_VALIDATION_FAILED, (res as AppResult.Failure).error.code)
        assertTrue(backend.descriptor().evidenceTier.rank < EvidenceTier.CORRECT_EXECUTION.rank)
    }

    @Test
    fun syncFailureAndThermalThrottle_mapToExplicitErrorCodes() {
        val syncFail = VulkanGpuComputeBackend(
            spirvLoader = { fakeSpirv },
            vulkanProbeProvider = { computeProbe() },
            vulkanExecProvider = { _, _ -> VulkanExecOutcome(null, "rc=-7: vkWaitForFences timeout") },
        )
        val r1 = syncFail.execute(ComputeExecutionRequest(ComputeWorkload.VecTransformI32(intArrayOf(1, 2))))
        assertEquals(ErrorCode.COMPUTE_SYNC_FAILED, (r1 as AppResult.Failure).error.code)

        val r2 = syncFail.execute(
            ComputeExecutionRequest(
                workload = ComputeWorkload.VecTransformI32(intArrayOf(1, 2)),
                thermalLevel = ThermalPolicyLevel.CRITICAL,
            ),
        )
        assertEquals(ErrorCode.COMPUTE_THERMAL_THROTTLED, (r2 as AppResult.Failure).error.code)
    }

    @Test
    fun parseVulkanProbe_handlesPipeDelimitedNativeOutput() {
        val parsed = NativeRuntimeBridge.parseVulkanProbe(
            "1|1|1|SampleGPU|INTEGRATED_GPU|0x5143|0x1234|1.3.0|77|1|1|65535|256|VK_KHR_surface,VK_KHR_swapchain|",
        )
        assertTrue(parsed.loaderPresent)
        assertTrue(parsed.instanceCreated)
        assertEquals("SampleGPU", parsed.deviceName)
        assertEquals("1.3.0", parsed.apiVersion)
        assertTrue(parsed.graphicsQueueSupported)
        assertTrue(parsed.computeQueueSupported)
        assertEquals(2, parsed.extensionsSample.size)
        assertEquals(null, parsed.probeError)
    }

    @Test
    fun syncDiscovery_reportsDiscoveredWithoutClaimingInitializedOrVerified() {
        val backend = VulkanGpuComputeBackend(
            spirvLoader = { fakeSpirv },
            vulkanProbeProvider = { computeProbe() },
            vulkanExecProvider = { _, _ -> error("must not execute during syncDiscovery") },
        )
        backend.syncDiscovery(computeProbe())
        val desc = backend.descriptor()
        assertFalse(desc.available)
        assertEquals(EvidenceTier.DISCOVERED, desc.evidenceTier)
        assertTrue(desc.detail.contains("not yet initialized"))
    }
}
