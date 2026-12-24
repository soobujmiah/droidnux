package io.droidnux.core.hardware

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Evidence ladder per ADR-0013. Higher tiers strictly require stronger evidence.
 * Detection (DISCOVERED) never implies usable execution (CORRECT_EXECUTION)
 * or device release qualification (RELEASE_QUALIFIED).
 */
@Serializable
enum class EvidenceTier(val rank: Int) {
    NONE(0),
    DISCOVERED(1),
    INITIALIZED(2),
    CORRECT_EXECUTION(3),
    SUSTAINED_STABILITY(4),
    RELEASE_QUALIFIED(5),
}

/**
 * Fine-grained capability state avoiding misleading boolean-only flags.
 */
@Serializable
enum class HardwareCapabilityState {
    DETECTED,
    AVAILABLE,
    SUPPORTED,
    QUALIFIED,
    UNAVAILABLE,
    UNSUPPORTED,
    FAILED,
}

@Serializable
enum class BackendKind {
    CPU,
    GPU,
    NPU_DSP,
}

@Serializable
enum class ThermalPolicyLevel(val rank: Int) {
    NONE(0),
    LIGHT(1),
    MODERATE(2),
    SEVERE(3),
    CRITICAL(4),
    EMERGENCY(5),
    SHUTDOWN(6),
    UNKNOWN(-1),
    ;

    fun allowsAcceleratorDispatch(): Boolean = rank <= MODERATE.rank || this == UNKNOWN

    fun suggestedCpuThreadCap(availableCores: Int): Int {
        val cores = availableCores.coerceAtLeast(1)
        return when (this) {
            NONE, LIGHT, UNKNOWN -> cores.coerceAtMost(4)
            MODERATE -> (cores / 2).coerceIn(1, 2)
            SEVERE, CRITICAL, EMERGENCY, SHUTDOWN -> 1
        }
    }

    companion object {
        fun fromPlatformLabel(label: String): ThermalPolicyLevel =
            entries.firstOrNull { it.name.equals(label.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

@Serializable
data class CpuTopologyInfo(
    @SerialName("primary_abi") val primaryAbi: String,
    @SerialName("supported_abis") val supportedAbis: List<String>,
    @SerialName("architecture") val architecture: String,
    @SerialName("online_cores") val onlineCores: Int,
    @SerialName("isa_features") val isaFeatures: List<String>,
    @SerialName("native_kernel_loaded") val nativeKernelLoaded: Boolean,
    @SerialName("simd_label") val simdLabel: String,
    @SerialName("hardware_line") val hardwareLine: String = "",
)

@Serializable
data class GraphicsApiInfo(
    @SerialName("gles_version") val glesVersion: String,
    @SerialName("gles_vendor") val glesVendor: String,
    @SerialName("gles_renderer") val glesRenderer: String,
    @SerialName("egl_version") val eglVersion: String,
    @SerialName("probe_succeeded") val probeSucceeded: Boolean,
    @SerialName("probe_error") val probeError: String? = null,
)

@Serializable
data class VulkanDiscoveryInfo(
    @SerialName("loader_present") val loaderPresent: Boolean,
    @SerialName("instance_created") val instanceCreated: Boolean,
    @SerialName("device_count") val deviceCount: Int,
    @SerialName("device_name") val deviceName: String = "",
    @SerialName("device_type") val deviceType: String = "UNKNOWN",
    @SerialName("vendor_id") val vendorId: String = "",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("api_version") val apiVersion: String = "",
    @SerialName("driver_version") val driverVersion: String = "",
    @SerialName("graphics_queue_supported") val graphicsQueueSupported: Boolean = false,
    @SerialName("compute_queue_supported") val computeQueueSupported: Boolean = false,
    @SerialName("max_compute_work_group_x") val maxComputeWorkGroupX: Long = 0L,
    @SerialName("max_push_constants_bytes") val maxPushConstantsBytes: Int = 0,
    @SerialName("extensions_sample") val extensionsSample: List<String> = emptyList(),
    @SerialName("probe_error") val probeError: String? = null,
) {
    /**
     * Graphics queue support MUST NOT be conflated with GPU compute capability.
     */
    fun canAttemptComputeDispatch(): Boolean =
        loaderPresent && instanceCreated && deviceCount > 0 && computeQueueSupported
}

@Serializable
data class NpuDiscoveryInfo(
    @SerialName("hardware_hint_detected") val hardwareHintDetected: Boolean,
    @SerialName("hardware_hint_detail") val hardwareHintDetail: String,
    @SerialName("vendor_library_paths_found") val vendorLibraryPathsFound: List<String>,
    @SerialName("qnn_runtime_bundled") val qnnRuntimeBundled: Boolean = false,
    @SerialName("litert_npu_bundled") val litertNpuBundled: Boolean = false,
    @SerialName("nnapi_default_excluded") val nnapiDefaultExcluded: Boolean = true,
    @SerialName("app_access_verified") val appAccessVerified: Boolean = false,
    @SerialName("reason") val reason: String,
)

@Serializable
data class MemoryBudgetInfo(
    @SerialName("total_ram_mb") val totalRamMb: Long,
    @SerialName("available_ram_mb") val availableRamMb: Long,
    @SerialName("low_memory") val isLowMemory: Boolean,
    @SerialName("max_compute_buffer_bytes") val maxComputeBufferBytes: Long,
)

@Serializable
data class HardwareCapabilityEntry(
    @SerialName("id") val id: String,
    @SerialName("backend_kind") val backendKind: BackendKind,
    @SerialName("title") val title: String,
    @SerialName("state") val state: HardwareCapabilityState,
    @SerialName("evidence_tier") val evidenceTier: EvidenceTier,
    @SerialName("api_or_provider") val apiOrProvider: String,
    @SerialName("driver_or_version") val driverOrVersion: String,
    @SerialName("detail") val detail: String,
    @SerialName("limitation") val limitation: String,
)

@Serializable
data class HardwareCapabilitySnapshot(
    @SerialName("captured_at_epoch_ms") val capturedAtEpochMillis: Long,
    @SerialName("device_model") val deviceModel: String,
    @SerialName("android_api") val androidApi: Int,
    @SerialName("thermal_level") val thermalLevel: ThermalPolicyLevel,
    @SerialName("cpu") val cpu: CpuTopologyInfo,
    @SerialName("graphics_api") val graphicsApi: GraphicsApiInfo,
    @SerialName("vulkan") val vulkan: VulkanDiscoveryInfo,
    @SerialName("npu") val npu: NpuDiscoveryInfo,
    @SerialName("memory") val memory: MemoryBudgetInfo,
    @SerialName("entries") val entries: List<HardwareCapabilityEntry>,
)

object HardwareCapabilityIds {
    const val CPU_TOPOLOGY = "hw.cpu.topology"
    const val CPU_RUNTIME = "hw.cpu.compute"
    const val GPU_GLES_GRAPHICS = "hw.gpu.gles_graphics"
    const val GPU_VULKAN_GRAPHICS = "hw.gpu.vulkan_graphics"
    const val GPU_VULKAN_COMPUTE = "hw.gpu.vulkan_compute"
    const val NPU_HARDWARE_PRESENCE = "hw.npu.presence"
    const val NPU_RUNTIME_ADAPTER = "hw.npu.runtime"
}

/**
 * Pure-JVM builder keeping capability semantics strictly honest:
 * - Graphics support is always recorded separately from GPU compute.
 * - NPU presence is never converted into runtime availability or access.
 * - Nothing is marked QUALIFIED until physical-device release evidence exists.
 */
object HardwareCapabilityRegistry {
    fun buildEntries(
        cpu: CpuTopologyInfo,
        graphicsApi: GraphicsApiInfo,
        vulkan: VulkanDiscoveryInfo,
        npu: NpuDiscoveryInfo,
        cpuEvidenceTier: EvidenceTier = EvidenceTier.DISCOVERED,
        gpuComputeEvidenceTier: EvidenceTier = EvidenceTier.NONE,
        gpuComputeError: String? = null,
    ): List<HardwareCapabilityEntry> {
        val entries = mutableListOf<HardwareCapabilityEntry>()

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.CPU_TOPOLOGY,
            backendKind = BackendKind.CPU,
            title = "CPU Architecture & Topology",
            state = HardwareCapabilityState.DETECTED,
            evidenceTier = EvidenceTier.DISCOVERED,
            apiOrProvider = cpu.primaryAbi,
            driverOrVersion = "${cpu.onlineCores} cores • ${cpu.simdLabel}",
            detail = "ISA features: ${cpu.isaFeatures.joinToString().ifEmpty { "none reported" }}",
            limitation = "Topology discovery does not measure sustained thermal throughput.",
        )

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.CPU_RUNTIME,
            backendKind = BackendKind.CPU,
            title = "CPU Compute Baseline",
            state = when {
                cpuEvidenceTier >= EvidenceTier.RELEASE_QUALIFIED -> HardwareCapabilityState.QUALIFIED
                cpuEvidenceTier >= EvidenceTier.CORRECT_EXECUTION -> HardwareCapabilityState.SUPPORTED
                else -> HardwareCapabilityState.AVAILABLE
            },
            evidenceTier = if (cpuEvidenceTier == EvidenceTier.NONE) EvidenceTier.INITIALIZED else cpuEvidenceTier,
            apiOrProvider = if (cpu.nativeKernelLoaded) "C11 Native + Kotlin JVM" else "Kotlin JVM Deterministic",
            driverOrVersion = cpu.simdLabel,
            detail = "Mandatory deterministic baseline & fallback backend for M3 workloads.",
            limitation = "Executes bounded vector/matrix verification kernels only (no LLM inference in M3).",
        )

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.GPU_GLES_GRAPHICS,
            backendKind = BackendKind.GPU,
            title = "OpenGL ES Graphics API",
            state = if (graphicsApi.probeSucceeded) HardwareCapabilityState.DETECTED else HardwareCapabilityState.UNAVAILABLE,
            evidenceTier = if (graphicsApi.probeSucceeded) EvidenceTier.DISCOVERED else EvidenceTier.NONE,
            apiOrProvider = graphicsApi.glesVersion.ifBlank { "OpenGL ES" },
            driverOrVersion = "${graphicsApi.glesVendor} ${graphicsApi.glesRenderer}".trim().ifEmpty { "unknown" },
            detail = if (graphicsApi.probeSucceeded) {
                "EGL ${graphicsApi.eglVersion} graphics context created and released cleanly."
            } else {
                graphicsApi.probeError ?: "EGL/GLES graphics probe did not succeed in this environment."
            },
            limitation = "Graphics rendering capability NEVER proves GPU compute availability.",
        )

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.GPU_VULKAN_GRAPHICS,
            backendKind = BackendKind.GPU,
            title = "Vulkan Graphics Capability",
            state = when {
                vulkan.instanceCreated && vulkan.graphicsQueueSupported -> HardwareCapabilityState.DETECTED
                vulkan.loaderPresent -> HardwareCapabilityState.UNAVAILABLE
                else -> HardwareCapabilityState.UNSUPPORTED
            },
            evidenceTier = if (vulkan.instanceCreated && vulkan.graphicsQueueSupported) EvidenceTier.DISCOVERED else EvidenceTier.NONE,
            apiOrProvider = if (vulkan.apiVersion.isNotBlank()) "Vulkan ${vulkan.apiVersion}" else "Vulkan",
            driverOrVersion = vulkan.deviceName.ifBlank { vulkan.deviceType },
            detail = if (vulkan.instanceCreated && vulkan.graphicsQueueSupported) {
                "Graphics queue present on ${vulkan.deviceName} (${vulkan.deviceType}, driver=${vulkan.driverVersion})."
            } else {
                vulkan.probeError ?: "No Vulkan graphics queue discovered."
            },
            limitation = "Separated from Vulkan compute; graphics queue alone cannot run compute shaders.",
        )

        val vkComputeState = when {
            gpuComputeEvidenceTier >= EvidenceTier.RELEASE_QUALIFIED -> HardwareCapabilityState.QUALIFIED
            gpuComputeEvidenceTier >= EvidenceTier.CORRECT_EXECUTION -> HardwareCapabilityState.SUPPORTED
            gpuComputeError != null -> HardwareCapabilityState.FAILED
            vulkan.canAttemptComputeDispatch() -> HardwareCapabilityState.AVAILABLE
            vulkan.loaderPresent && vulkan.instanceCreated -> HardwareCapabilityState.UNSUPPORTED
            else -> HardwareCapabilityState.UNAVAILABLE
        }
        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.GPU_VULKAN_COMPUTE,
            backendKind = BackendKind.GPU,
            title = "Vulkan Compute (Precompiled SPIR-V)",
            state = vkComputeState,
            evidenceTier = if (gpuComputeEvidenceTier != EvidenceTier.NONE) {
                gpuComputeEvidenceTier
            } else if (vulkan.canAttemptComputeDispatch()) {
                EvidenceTier.DISCOVERED
            } else {
                EvidenceTier.NONE
            },
            apiOrProvider = if (vulkan.apiVersion.isNotBlank()) "Vulkan ${vulkan.apiVersion} + SPIR-V 1.0" else "Vulkan Compute",
            driverOrVersion = if (vulkan.deviceName.isNotBlank()) {
                "${vulkan.deviceName} (push=${vulkan.maxPushConstantsBytes}B)"
            } else {
                "not discovered"
            },
            detail = when {
                gpuComputeEvidenceTier >= EvidenceTier.CORRECT_EXECUTION ->
                    "Minimal SPIR-V integer kernel executed and verified bit-exact against CPU baseline."
                gpuComputeError != null ->
                    "Compute probe failed ($gpuComputeError); CPU fallback active."
                vulkan.canAttemptComputeDispatch() ->
                    "Compute queue discovered (maxWorkGroupX=${vulkan.maxComputeWorkGroupX}); run verification kernel to prove execution."
                else ->
                    vulkan.probeError ?: "Vulkan compute queue unavailable; CPU fallback active."
            },
            limitation = "No shaderc/runtime compiler bundled. Requires actual compute dispatch + readback for CORRECT_EXECUTION.",
        )

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.NPU_HARDWARE_PRESENCE,
            backendKind = BackendKind.NPU_DSP,
            title = "NPU / DSP Presence (Read-Only Hint)",
            state = if (npu.hardwareHintDetected) HardwareCapabilityState.DETECTED else HardwareCapabilityState.UNAVAILABLE,
            evidenceTier = if (npu.hardwareHintDetected) EvidenceTier.DISCOVERED else EvidenceTier.NONE,
            apiOrProvider = "Vendor DSP/NPU Discovery",
            driverOrVersion = if (npu.vendorLibraryPathsFound.isNotEmpty()) {
                "${npu.vendorLibraryPathsFound.size} vendor lib hint(s)"
            } else {
                "none observed"
            },
            detail = npu.hardwareHintDetail,
            limitation = "Hardware or vendor library presence NEVER proves third-party app access or model execution.",
        )

        entries += HardwareCapabilityEntry(
            id = HardwareCapabilityIds.NPU_RUNTIME_ADAPTER,
            backendKind = BackendKind.NPU_DSP,
            title = "NPU Runtime Adapter (Unbundled)",
            state = HardwareCapabilityState.UNAVAILABLE,
            evidenceTier = EvidenceTier.NONE,
            apiOrProvider = "QNN / LiteRT (Deferred) • NNAPI Excluded",
            driverOrVersion = "unbundled",
            detail = npu.reason,
            limitation = "Kept unbundled per owner decision until M4 qualifies exact runtime, model, and operators. NNAPI is not default (Android 15 deprecation).",
        )

        return entries
    }
}

/**
 * Pure parser for /proc/cpuinfo lines keeping ISA detection deterministic and testable on JVM.
 */
object CpuInfoParser {
    data class ParsedCpuInfo(
        val features: List<String>,
        val hardwareLine: String,
    )

    private val relevantFeatures = setOf(
        "fp", "asimd", "neon", "asimdhp", "asimddp", "fphp", "fp16",
        "crc32", "aes", "sha1", "sha2", "i8mm", "bf16", "sve", "sve2",
        "sse4_2", "avx", "avx2", "fma",
    )

    fun parse(cpuInfoText: String): ParsedCpuInfo {
        val foundFeatures = linkedSetOf<String>()
        var hardware = ""
        cpuInfoText.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            if ((key == "features" || key == "flags") && value.isNotEmpty()) {
                value.split(Regex("\\s+")).forEach { token ->
                    val normalized = token.lowercase()
                    if (normalized in relevantFeatures) {
                        foundFeatures += normalized
                    }
                }
            } else if (hardware.isEmpty() && (key == "hardware" || key == "model name")) {
                hardware = value
            }
        }
        return ParsedCpuInfo(
            features = foundFeatures.toList(),
            hardwareLine = hardware,
        )
    }

    fun simdLabelFor(primaryAbi: String, features: List<String>): String = when {
        primaryAbi.startsWith("arm64") -> when {
            "asimddp" in features && "i8mm" in features -> "ARM64 NEON + DotProd + I8MM"
            "asimddp" in features -> "ARM64 NEON + DotProd"
            "asimd" in features || "neon" in features -> "ARM64 NEON"
            else -> "ARM64 Baseline (no SIMD flag)"
        }
        primaryAbi.startsWith("x86_64") -> when {
            "avx2" in features -> "x86_64 AVX2"
            "sse4_2" in features -> "x86_64 SSE4.2"
            else -> "x86_64 Baseline"
        }
        else -> "$primaryAbi Scalar"
    }
}
