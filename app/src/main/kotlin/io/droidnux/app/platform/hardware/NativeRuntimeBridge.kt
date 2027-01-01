package io.droidnux.app.platform.hardware

import io.droidnux.core.hardware.NativeCpuKernelExecutor
import io.droidnux.core.hardware.VulkanDiscoveryInfo

data class VulkanExecOutcome(
    val output: IntArray?,
    val error: String?,
)

/**
 * Bridge to libdroidnux_runtime.so (C11 CPU kernels + dlopen Vulkan 1.x discovery & compute).
 * Degrades gracefully when native library cannot load (e.g. JVM/Robolectric unit tests).
 */
class NativeRuntimeBridge : NativeCpuKernelExecutor {

    private val loaded: Boolean = try {
        System.loadLibrary("droidnux_runtime")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    override val isAvailable: Boolean get() = loaded
    override val providerLabel: String get() = "C11 Native (libdroidnux_runtime.so)"

    override fun vecTransformI32(input: IntArray): IntArray? =
        if (!loaded) null else nativeCpuVecTransformI32(input)

    override fun vecDotF32(a: FloatArray, b: FloatArray): Float? =
        if (!loaded) null else nativeCpuVecDotF32(a, b)

    override fun gemmF32(m: Int, n: Int, k: Int, a: FloatArray, b: FloatArray): FloatArray? =
        if (!loaded) null else nativeCpuGemmF32(m, n, k, a, b)

    fun probeVulkan(): VulkanDiscoveryInfo {
        if (!loaded) {
            return VulkanDiscoveryInfo(
                loaderPresent = false,
                instanceCreated = false,
                deviceCount = 0,
                probeError = "libdroidnux_runtime.so not loaded (JVM/Robolectric test environment)",
            )
        }
        return parseVulkanProbe(nativeVulkanProbePipeDelimited())
    }

    fun execVulkanVecTransformI32(spirvBytes: ByteArray, input: IntArray): VulkanExecOutcome {
        if (!loaded) {
            return VulkanExecOutcome(null, "libdroidnux_runtime.so not loaded")
        }
        val errOut = arrayOfNulls<String>(1)
        val out = nativeVulkanExecVecTransformI32(spirvBytes, input, errOut)
        return VulkanExecOutcome(out, errOut[0])
    }

    /**
     * Destroys the persistent Vulkan compute context (GPU-03 slice A) when the
     * GPU is confirmed idle; the next dispatch rebuilds it. Quarantined
     * contexts are retained and never reused. No-op when the library is absent.
     */
    fun resetVulkanContext() {
        if (loaded) {
            nativeVulkanContextReset()
        }
    }

    private external fun nativeCpuVecTransformI32(input: IntArray): IntArray?
    private external fun nativeCpuVecDotF32(a: FloatArray, b: FloatArray): Float
    private external fun nativeCpuGemmF32(m: Int, n: Int, k: Int, a: FloatArray, b: FloatArray): FloatArray?
    private external fun nativeVulkanContextReset(): Unit
    private external fun nativeVulkanProbePipeDelimited(): String
    private external fun nativeVulkanExecVecTransformI32(
        spirvBytes: ByteArray,
        input: IntArray,
        errorOut: Array<String?>,
    ): IntArray?

    companion object {
        fun parseVulkanProbe(raw: String): VulkanDiscoveryInfo {
            val parts = raw.split('|')
            if (parts.size < 15) {
                return VulkanDiscoveryInfo(
                    loaderPresent = false,
                    instanceCreated = false,
                    deviceCount = 0,
                    probeError = "Malformed native Vulkan probe response",
                )
            }
            val exts = parts[13].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val err = parts.subList(14, parts.size).joinToString("|").trim().ifEmpty { null }
            return VulkanDiscoveryInfo(
                loaderPresent = parts[0] == "1",
                instanceCreated = parts[1] == "1",
                deviceCount = parts[2].toIntOrNull() ?: 0,
                deviceName = parts[3],
                deviceType = parts[4].ifBlank { "UNKNOWN" },
                vendorId = parts[5],
                deviceId = parts[6],
                apiVersion = parts[7],
                driverVersion = parts[8],
                graphicsQueueSupported = parts[9] == "1",
                computeQueueSupported = parts[10] == "1",
                maxComputeWorkGroupX = parts[11].toLongOrNull() ?: 0L,
                maxPushConstantsBytes = parts[12].toIntOrNull() ?: 0,
                extensionsSample = exts,
                probeError = err,
            )
        }
    }
}
