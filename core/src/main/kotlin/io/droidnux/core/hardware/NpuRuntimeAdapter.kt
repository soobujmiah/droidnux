package io.droidnux.core.hardware

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class NpuProviderKind {
    NONE_UNBUNDLED,
    QUALCOMM_QNN_HTP,
    LITERT_NPU_DELEGATE,
    NNAPI_LEGACY_EXCLUDED,
}

@Serializable
enum class NpuAvailabilityStatus {
    UNAVAILABLE,
    NOT_CONFIGURED,
    NOT_QUALIFIED,
}

@Serializable
data class NpuAvailabilityReport(
    @SerialName("status") val status: NpuAvailabilityStatus,
    @SerialName("provider_kind") val providerKind: NpuProviderKind,
    @SerialName("hardware_hint_detected") val hardwareHintDetected: Boolean,
    @SerialName("app_access_verified") val appAccessVerified: Boolean,
    @SerialName("nnapi_default_excluded") val nnapiDefaultExcluded: Boolean = true,
    @SerialName("reason") val reason: String,
    @SerialName("qualification_requirements") val qualificationRequirements: List<String>,
)

/**
 * Future model/operator integration boundary for NPU/DSP accelerators (NPU-01..03).
 *
 * Per ADR-0004 and owner decision:
 * - NNAPI MUST NOT be used as the default runtime (deprecated in Android 15).
 * - Hardware presence (e.g. Hexagon DSP or vendor .so hint) NEVER implies app access.
 * - M3 keeps NpuRuntimeAdapter unbundled and reports UNAVAILABLE honestly.
 */
interface NpuRuntimeAdapter : ComputeBackend {
    fun availabilityReport(discovery: NpuDiscoveryInfo): NpuAvailabilityReport
}

class UnbundledNpuRuntimeAdapter : NpuRuntimeAdapter {

    override fun availabilityReport(discovery: NpuDiscoveryInfo): NpuAvailabilityReport =
        NpuAvailabilityReport(
            status = NpuAvailabilityStatus.UNAVAILABLE,
            providerKind = NpuProviderKind.NONE_UNBUNDLED,
            hardwareHintDetected = discovery.hardwareHintDetected,
            appAccessVerified = false,
            nnapiDefaultExcluded = true,
            reason = if (discovery.hardwareHintDetected) {
                "UNAVAILABLE: Vendor DSP/NPU hint detected read-only, but runtime adapter is intentionally unbundled in M3 (presence != app access)."
            } else {
                "UNAVAILABLE: No qualified NPU runtime adapter bundled in M3 (NNAPI excluded as default per Android 15 deprecation)."
            },
            qualificationRequirements = listOf(
                "Select target model and required operator set in M4 (ADR-0005).",
                "Confirm QNN AI Engine Direct / LiteRT NPU SDK licensing, APK size impact, and Android 16 ABI support.",
                "Verify physical-device placement, numerical correctness, cancellation, thermal stability, and fallback.",
            ),
        )

    override fun descriptor(): BackendDescriptor = BackendDescriptor(
        id = BACKEND_ID,
        displayName = "NPU / DSP Adapter (Unbundled)",
        kind = BackendKind.NPU_DSP,
        supportedOperations = emptySet(),
        available = false,
        evidenceTier = EvidenceTier.NONE,
        providerLabel = "UNAVAILABLE (QNN / LiteRT Deferred)",
        detail = "Unbundled per ADR-0004 & owner decision; zero NPU execution claimed in M3.",
        limitation = "NNAPI excluded as default (deprecated in Android 15). Hardware presence does not grant app access.",
    )

    override fun initialize(): AppResult<Unit> = computeFailure(
        code = ErrorCode.COMPUTE_BACKEND_UNAVAILABLE,
        subsystem = BACKEND_ID,
        message = "NPU runtime adapter is unbundled in M3 (status=UNAVAILABLE).",
    )

    override fun execute(request: ComputeExecutionRequest): AppResult<ComputeExecutionResult> = computeFailure(
        code = ErrorCode.COMPUTE_BACKEND_UNAVAILABLE,
        subsystem = BACKEND_ID,
        message = "NPU execution unavailable in M3; falling back to qualified backend.",
    )

    override fun teardown() {
        // Zero native handles held when unbundled.
    }

    companion object {
        const val BACKEND_ID = "npu-unbundled"
    }
}
