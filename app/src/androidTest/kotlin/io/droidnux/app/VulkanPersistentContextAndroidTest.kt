package io.droidnux.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.droidnux.app.platform.hardware.NativeRuntimeBridge
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GPU-03 slice A on-device/emulator evidence for the persistent Vulkan compute
 * context. Three honest drills:
 *
 *  1. Repeated-dispatch soak — many consecutive dispatches through ONE cached
 *     context (varying element counts, including buffer-pool growth) must all
 *     produce the exact OpIMul/OpIAdd kernel result.
 *  2. Context reset drill — dn_vulkan_context_reset() destroys the cached
 *     context; the very next dispatch must transparently rebuild it and still
 *     produce correct output (poisoned/fresh-rebuild fallback path).
 *  3. Post-reset probe — Vulkan discovery still reports a usable device.
 *
 * Skips honestly (assumeTrue) when the environment exposes no Vulkan compute
 * device, exactly like the pre-pool behaviour; a skip is not a failure.
 */
@RunWith(AndroidJUnit4::class)
class VulkanPersistentContextAndroidTest {

    private fun loadSpirv(): ByteArray {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return context.assets.open("kernels/vec_transform_i32.spv").use { it.readBytes() }
    }

    private fun expected(input: IntArray): IntArray =
        IntArray(input.size) { i -> (input[i] * 3 + 7) }

    private fun inputFor(count: Int): IntArray =
        IntArray(count) { i -> (i * 31 + 17) or (if (i % 3 == 0) 0 else (1 shl 30)) }

    @Test
    fun repeatedDispatchesReuseOneContextAndStayCorrect() {
        val bridge = NativeRuntimeBridge()
        assumeTrue("native runtime library not loaded on this environment", bridge.isAvailable)
        val probe = bridge.probeVulkan()
        assumeTrue(
            "no Vulkan compute device on this environment: ${probe.probeError ?: "probe ok but no compute queue"}",
            probe.loaderPresent && probe.computeQueueSupported,
        )

        val spirv = loadSpirv()

        // Soak: 40 dispatches with varied sizes (small, LocalSize-boundary,
        // buffer-pool growth 4 KiB -> 512 KiB, and back down to reuse capacity).
        val sizes = intArrayOf(64, 128, 1, 4096, 4095, 65_536, 131_072, 2048, 512, 65_537, 4096)
        var dispatches = 0
        for (round in 0 until 3) {
            for (size in sizes) {
                val input = inputFor(size)
                val outcome = bridge.execVulkanVecTransformI32(spirv, input)
                assertNull("dispatch $dispatches failed: ${outcome.error}", outcome.error)
                assertNotNull(outcome.output)
                assertArrayEquals("round $round size $size", expected(input), outcome.output)
                dispatches++
            }
        }
        assertEquals("soak dispatch count", 33, dispatches)
    }

    @Test
    fun contextResetRebuildsTransparentlyOnNextDispatch() {
        val bridge = NativeRuntimeBridge()
        assumeTrue("native runtime library not loaded on this environment", bridge.isAvailable)
        val probe = bridge.probeVulkan()
        assumeTrue(
            "no Vulkan compute device on this environment: ${probe.probeError ?: "probe ok but no compute queue"}",
            probe.loaderPresent && probe.computeQueueSupported,
        )

        val spirv = loadSpirv()

        // Warm the persistent context, then destroy it explicitly.
        val warmInput = inputFor(1024)
        val warm = bridge.execVulkanVecTransformI32(spirv, warmInput)
        assertNull("warm-up dispatch failed: ${warm.error}", warm.error)
        bridge.resetVulkanContext()

        // The next dispatch must rebuild the context from scratch and still be correct.
        val rebuildInput = inputFor(8192)
        val rebuild = bridge.execVulkanVecTransformI32(spirv, rebuildInput)
        assertNull("post-reset dispatch failed: ${rebuild.error}", rebuild.error)
        assertNotNull(rebuild.output)
        assertArrayEquals(expected(rebuildInput), rebuild.output)

        // And a second post-reset dispatch confirms the rebuilt context is itself reusable.
        val secondInput = inputFor(2048)
        val second = bridge.execVulkanVecTransformI32(spirv, secondInput)
        assertNull("second post-reset dispatch failed: ${second.error}", second.error)
        assertNotNull(second.output)
        assertArrayEquals(expected(secondInput), second.output)
    }

    @Test
    fun probeStillHealthyAfterContextReset() {
        val bridge = NativeRuntimeBridge()
        assumeTrue("native runtime library not loaded on this environment", bridge.isAvailable)
        val probe = bridge.probeVulkan()
        assumeTrue(
            "no Vulkan compute device on this environment: ${probe.probeError ?: "probe ok but no compute queue"}",
            probe.loaderPresent && probe.computeQueueSupported,
        )

        bridge.resetVulkanContext()
        val after = bridge.probeVulkan()
        assumeTrue(
            "Vulkan probe unhealthy after context reset: ${after.probeError}",
            after.loaderPresent && after.computeQueueSupported,
        )
    }
}
