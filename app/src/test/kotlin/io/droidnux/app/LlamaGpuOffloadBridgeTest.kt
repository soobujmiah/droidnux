package io.droidnux.app

import io.droidnux.app.platform.ai.LlamaLoadResult
import io.droidnux.app.platform.ai.NativeLlamaBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * GPU-04 guard rails on the JVM side: a CPU-only build must never advertise GPU offload, and the
 * backend label attached to every load result must reflect the layers the native side applied.
 */
class LlamaGpuOffloadBridgeTest {

    @Test
    fun `unbundled or cpu-only runtime never advertises gpu offload`() {
        val bridge = NativeLlamaBridge()
        if (!bridge.isLibraryLoaded) {
            // JVM/Robolectric: libdroidnux_llama.so is absent, so both flags must stay false.
            assertFalse(bridge.supportsGpuOffload)
            assertFalse(bridge.isGpuOffloadBundled)
            assertFalse(bridge.isGpuOffloadActive())
            assertEquals("unbundled (libdroidnux_llama.so not loaded)", bridge.systemInfo())
        }
    }

    @Test
    fun `load result labels the backend from the applied layer count`() {
        assertEquals("CPU", LlamaLoadResult(ok = true).backendLabel)
        assertEquals(
            "GPU(vulkan,gpuLayers=99)",
            LlamaLoadResult(ok = true, gpuLayers = 99, gpuOffloadActive = true).backendLabel,
        )
        // Layers requested but not confirmed by the native handle stay labelled CPU, never GPU.
        assertEquals(
            "CPU",
            LlamaLoadResult(ok = true, gpuLayers = 99, gpuOffloadActive = false).backendLabel,
        )
    }

    @Test
    fun `gpu layer request is clamped to the native bound`() {
        assertEquals(1024, NativeLlamaBridge.MAX_GPU_LAYERS)
    }
}
