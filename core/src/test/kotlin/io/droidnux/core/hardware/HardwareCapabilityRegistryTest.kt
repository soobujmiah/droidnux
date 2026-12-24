package io.droidnux.core.hardware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareCapabilityRegistryTest {

    @Test
    fun vulkanGraphicsQueue_neverImpliesComputeCapability() {
        val vkGraphicsOnly = VulkanDiscoveryInfo(
            loaderPresent = true,
            instanceCreated = true,
            deviceCount = 1,
            deviceName = "MockGPU",
            deviceType = "INTEGRATED_GPU",
            apiVersion = "1.3.0",
            graphicsQueueSupported = true,
            computeQueueSupported = false,
        )
        assertFalse(vkGraphicsOnly.canAttemptComputeDispatch())

        val entries = HardwareCapabilityRegistry.buildEntries(
            cpu = CpuTopologyInfo("arm64-v8a", listOf("arm64-v8a"), "aarch64", 8, listOf("asimd"), false, "ARM64 NEON"),
            graphicsApi = GraphicsApiInfo("OpenGL ES 3.2", "MockVendor", "MockRenderer", "1.4", true),
            vulkan = vkGraphicsOnly,
            npu = NpuDiscoveryInfo(true, "Vendor hint", listOf("/vendor/lib64/libcdsprpc.so"), reason = "Unbundled"),
        )

        val gles = entries.first { it.id == HardwareCapabilityIds.GPU_GLES_GRAPHICS }
        val vkGfx = entries.first { it.id == HardwareCapabilityIds.GPU_VULKAN_GRAPHICS }
        val vkCompute = entries.first { it.id == HardwareCapabilityIds.GPU_VULKAN_COMPUTE }
        val npuPresence = entries.first { it.id == HardwareCapabilityIds.NPU_HARDWARE_PRESENCE }
        val npuRuntime = entries.first { it.id == HardwareCapabilityIds.NPU_RUNTIME_ADAPTER }

        assertEquals(HardwareCapabilityState.DETECTED, gles.state)
        assertEquals(HardwareCapabilityState.DETECTED, vkGfx.state)
        assertEquals(HardwareCapabilityState.UNSUPPORTED, vkCompute.state)
        assertEquals(EvidenceTier.NONE, vkCompute.evidenceTier)
        assertEquals(HardwareCapabilityState.DETECTED, npuPresence.state)
        assertEquals(HardwareCapabilityState.UNAVAILABLE, npuRuntime.state)
        assertEquals(EvidenceTier.NONE, npuRuntime.evidenceTier)
    }

    @Test
    fun cpuInfoParser_extractsArm64AndX86IsaFeatures() {
        val armSample = """
            processor : 0
            Features  : fp asimd evtstrm aes pmull sha1 sha2 crc32 asimddp i8mm bf16
            Hardware  : Generic SoC
        """.trimIndent()
        val parsed = CpuInfoParser.parse(armSample)
        assertTrue("asimddp" in parsed.features)
        assertTrue("i8mm" in parsed.features)
        assertEquals("Generic SoC", parsed.hardwareLine)
        assertEquals("ARM64 NEON + DotProd + I8MM", CpuInfoParser.simdLabelFor("arm64-v8a", parsed.features))
        assertEquals("x86_64 AVX2", CpuInfoParser.simdLabelFor("x86_64", listOf("avx2", "fma")))
    }

    @Test
    fun thermalPolicy_capsThreadsAndDisablesAcceleratorUnderSevereHeat() {
        assertEquals(4, ThermalPolicyLevel.NONE.suggestedCpuThreadCap(8))
        assertEquals(2, ThermalPolicyLevel.MODERATE.suggestedCpuThreadCap(8))
        assertEquals(1, ThermalPolicyLevel.SEVERE.suggestedCpuThreadCap(8))
        assertTrue(ThermalPolicyLevel.MODERATE.allowsAcceleratorDispatch())
        assertFalse(ThermalPolicyLevel.SEVERE.allowsAcceleratorDispatch())
        assertEquals(ThermalPolicyLevel.UNKNOWN, ThermalPolicyLevel.fromPlatformLabel("bogus"))
    }
}
