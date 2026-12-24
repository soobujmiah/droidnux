package io.droidnux.app.platform.hardware

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import io.droidnux.app.platform.DeviceInfoProvider
import io.droidnux.core.hardware.CpuInfoParser
import io.droidnux.core.hardware.CpuTopologyInfo
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.GraphicsApiInfo
import io.droidnux.core.hardware.HardwareCapabilityRegistry
import io.droidnux.core.hardware.HardwareCapabilitySnapshot
import io.droidnux.core.hardware.MemoryBudgetInfo
import io.droidnux.core.hardware.NpuDiscoveryInfo
import io.droidnux.core.hardware.ThermalPolicyLevel
import io.droidnux.core.model.Clock
import java.io.File

/**
 * Android-native hardware capability discovery (HW-01, NPU-01).
 *
 * Strictly separates:
 * - CPU topology & ISA vs usable CPU compute baseline
 * - OpenGL ES / Vulkan graphics vs Vulkan compute
 * - Read-only NPU/DSP vendor hints vs app-level NPU runtime access (never claimed from SoC name)
 */
class AndroidHardwareDiscovery(
    private val context: Context,
    private val deviceInfoProvider: DeviceInfoProvider,
    private val nativeBridge: NativeRuntimeBridge,
    private val clock: Clock,
) {

    fun captureSnapshot(
        cpuEvidenceTier: EvidenceTier = EvidenceTier.INITIALIZED,
        gpuComputeEvidenceTier: EvidenceTier = EvidenceTier.NONE,
        gpuComputeError: String? = null,
    ): HardwareCapabilitySnapshot {
        val profile = deviceInfoProvider.captureProfile()
        val thermal = ThermalPolicyLevel.fromPlatformLabel(profile.thermalStatus)
        val cpu = probeCpu(profile.primaryAbi, profile.supportedAbis)
        val gles = probeEglGles()
        val vulkan = nativeBridge.probeVulkan()
        val npu = probeNpuHintsReadOnly()
        val mem = probeMemoryBudget()

        return HardwareCapabilitySnapshot(
            capturedAtEpochMillis = clock.nowEpochMillis(),
            deviceModel = "${profile.manufacturer} ${profile.model}",
            androidApi = profile.androidApi,
            thermalLevel = thermal,
            cpu = cpu,
            graphicsApi = gles,
            vulkan = vulkan,
            npu = npu,
            memory = mem,
            entries = HardwareCapabilityRegistry.buildEntries(
                cpu = cpu,
                graphicsApi = gles,
                vulkan = vulkan,
                npu = npu,
                cpuEvidenceTier = cpuEvidenceTier,
                gpuComputeEvidenceTier = gpuComputeEvidenceTier,
                gpuComputeError = gpuComputeError,
            ),
        )
    }

    private fun probeCpu(primaryAbi: String, supportedAbis: List<String>): CpuTopologyInfo {
        val rawCpuInfo = try {
            File("/proc/cpuinfo").takeIf { it.canRead() }?.readText().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val parsed = CpuInfoParser.parse(rawCpuInfo)
        val arch = System.getProperty("os.arch").orEmpty().ifBlank { primaryAbi }
        return CpuTopologyInfo(
            primaryAbi = primaryAbi,
            supportedAbis = supportedAbis,
            architecture = arch,
            onlineCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            isaFeatures = parsed.features,
            nativeKernelLoaded = nativeBridge.isAvailable,
            simdLabel = CpuInfoParser.simdLabelFor(primaryAbi, parsed.features),
            hardwareLine = parsed.hardwareLine,
        )
    }

    private fun probeEglGles(): GraphicsApiInfo {
        var display: EGLDisplay? = null
        var contextEgl: EGLContext? = null
        var surface: EGLSurface? = null
        return try {
            val noDisplay = EGL14.EGL_NO_DISPLAY
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (d == null || d == noDisplay) {
                return GraphicsApiInfo("", "", "", "", false, "EGL_DEFAULT_DISPLAY unavailable")
            }
            display = d
            val version = IntArray(2)
            if (!EGL14.eglInitialize(d, version, 0, version, 1)) {
                return GraphicsApiInfo("", "", "", "", false, "eglInitialize returned false")
            }
            val eglVer = "${version[0]}.${version[1]}"
            val cfgAttr = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numCfg = IntArray(1)
            if (!EGL14.eglChooseConfig(d, cfgAttr, 0, configs, 0, 1, numCfg, 0) || numCfg[0] == 0 || configs[0] == null) {
                return GraphicsApiInfo("", "", "", eglVer, false, "No EGL ES2 pbuffer config available")
            }
            val ctxAttr = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            val ctx = EGL14.eglCreateContext(d, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0)
            if (ctx == null || ctx == EGL14.EGL_NO_CONTEXT) {
                return GraphicsApiInfo("", "", "", eglVer, false, "eglCreateContext failed")
            }
            contextEgl = ctx
            val surfAttr = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val surf = EGL14.eglCreatePbufferSurface(d, configs[0], surfAttr, 0)
            if (surf == null || surf == EGL14.EGL_NO_SURFACE) {
                return GraphicsApiInfo("", "", "", eglVer, false, "eglCreatePbufferSurface failed")
            }
            surface = surf
            if (!EGL14.eglMakeCurrent(d, surf, surf, ctx)) {
                return GraphicsApiInfo("", "", "", eglVer, false, "eglMakeCurrent failed")
            }
            val glesVer = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
            val glesVendor = GLES20.glGetString(GLES20.GL_VENDOR).orEmpty()
            val glesRenderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
            GraphicsApiInfo(
                glesVersion = glesVer,
                glesVendor = glesVendor,
                glesRenderer = glesRenderer,
                eglVersion = eglVer,
                probeSucceeded = glesVer.isNotBlank(),
                probeError = if (glesVer.isBlank()) "glGetString(GL_VERSION) returned empty" else null,
            )
        } catch (t: Throwable) {
            GraphicsApiInfo(
                glesVersion = "",
                glesVendor = "",
                glesRenderer = "",
                eglVersion = "",
                probeSucceeded = false,
                probeError = t.message ?: t::class.java.simpleName,
            )
        } finally {
            try {
                val d = display
                if (d != null && d != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    surface?.takeIf { it != EGL14.EGL_NO_SURFACE }?.let { EGL14.eglDestroySurface(d, it) }
                    contextEgl?.takeIf { it != EGL14.EGL_NO_CONTEXT }?.let { EGL14.eglDestroyContext(d, it) }
                    EGL14.eglTerminate(d)
                }
            } catch (_: Throwable) {
                // Best-effort EGL teardown.
            }
        }
    }

    /**
     * Strictly read-only vendor library existence probe for informational discovery ONLY.
     * NEVER loads proprietary DSP/QNN binaries and NEVER treats presence as app access.
     */
    private fun probeNpuHintsReadOnly(): NpuDiscoveryInfo {
        val candidatePaths = listOf(
            "/vendor/lib64/libcdsprpc.so",
            "/vendor/lib64/libQnnHtp.so",
            "/vendor/lib64/libQnnSystem.so",
            "/system/lib64/libneuralnetworks.so",
        )
        val found = candidatePaths.filter { path ->
            try {
                File(path).exists()
            } catch (_: Exception) {
                false
            }
        }
        val socLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }
        val hintDetected = found.isNotEmpty()
        val detail = if (hintDetected) {
            "Read-only check observed ${found.size} vendor/OS library hint(s)" +
                if (socLabel.isNotBlank()) " (SOC_MODEL=$socLabel)." else "."
        } else {
            "No DSP/NPU vendor libraries observable from app sandbox" +
                if (socLabel.isNotBlank()) " (SOC_MODEL=$socLabel)." else "."
        }
        return NpuDiscoveryInfo(
            hardwareHintDetected = hintDetected,
            hardwareHintDetail = detail,
            vendorLibraryPathsFound = found,
            qnnRuntimeBundled = false,
            litertNpuBundled = false,
            nnapiDefaultExcluded = true,
            appAccessVerified = false,
            reason = "UNAVAILABLE: NpuRuntimeAdapter kept unbundled per ADR-0004 & owner decision until M4 qualifies exact runtime/model/operators. NNAPI is excluded as default (deprecated in Android 15).",
        )
    }

    private fun probeMemoryBudget(): MemoryBudgetInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalMb = (info.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        val availMb = (info.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        // Conservative compute buffer ceiling: min(64 MiB, 25% of currently available RAM), floor 4 MiB.
        val quarterAvail = (info.availMem / 4L).coerceAtLeast(4L * 1024L * 1024L)
        val capBytes = quarterAvail.coerceAtMost(64L * 1024L * 1024L)
        return MemoryBudgetInfo(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            isLowMemory = info.lowMemory,
            maxComputeBufferBytes = capBytes,
        )
    }

    companion object {
        const val SPIRV_ASSET_PATH = "kernels/vec_transform_i32.spv"

        fun loadSpirvAsset(context: Context): ByteArray? = try {
            context.assets.open(SPIRV_ASSET_PATH).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }
}
