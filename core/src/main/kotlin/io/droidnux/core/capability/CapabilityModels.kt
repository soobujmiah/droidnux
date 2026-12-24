package io.droidnux.core.capability

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.DroidNuxError
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.ErrorSeverity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Strictly separated capability domains per ADR-0001 and ADR-0014.
 * Grants never transfer between ANDROID_NATIVE and WORKSTATION.
 */
@Serializable
enum class CapabilityDomain {
    ANDROID_NATIVE,
    WORKSTATION,
}

@Serializable
enum class RiskTier {
    R0,
    R1,
    R2,
    R3,
    R4,
}

@Serializable
enum class CapabilityStatus {
    AVAILABLE,
    PERMISSION_REQUIRED,
    DENIED,
    REVOKED,
    UNAVAILABLE,
    NOT_CONFIGURED,
    NOT_IMPLEMENTED,
}

@Serializable
enum class CapabilityProviderType {
    PUBLIC_SDK,
    SPECIAL_ACCESS,
    OPTIONAL_ADAPTER,
    FUTURE_WORKSTATION,
}

@Serializable
data class CapabilityDescriptor(
    @SerialName("id") val id: String,
    @SerialName("domain") val domain: CapabilityDomain,
    @SerialName("title") val title: String,
    @SerialName("provider") val provider: CapabilityProviderType,
    @SerialName("status") val status: CapabilityStatus,
    @SerialName("risk_tier") val riskTier: RiskTier,
    @SerialName("required_api_level") val requiredApiLevel: Int,
    @SerialName("is_optional") val isOptional: Boolean,
    @SerialName("is_user_grantable") val isUserGrantable: Boolean,
    @SerialName("detail") val detail: String,
    @SerialName("limitations") val limitations: String,
    @SerialName("evidence_level") val evidenceLevel: String,
    @SerialName("last_checked_epoch_ms") val lastCheckedEpochMillis: Long,
)

@Serializable
data class DomainCapabilitySummary(
    val domain: CapabilityDomain,
    val totalCount: Int,
    val availableCount: Int,
    val attentionCount: Int,
    val notImplementedCount: Int,
)

interface CapabilityProbe {
    val id: String
    val domain: CapabilityDomain
    suspend fun inspect(): CapabilityDescriptor
}

interface CapabilityBroker {
    suspend fun inspectAll(): List<CapabilityDescriptor>
    suspend fun inspectByDomain(domain: CapabilityDomain): List<CapabilityDescriptor>
    suspend fun inspect(capabilityId: String, expectedDomain: CapabilityDomain): AppResult<CapabilityDescriptor>
    suspend fun verifyExecutionAllowed(capabilityId: String, expectedDomain: CapabilityDomain): AppResult<CapabilityDescriptor>
    suspend fun summarize(): List<DomainCapabilitySummary>
}

class DefaultCapabilityBroker(
    probes: List<CapabilityProbe>,
) : CapabilityBroker {

    private val probeMap: Map<String, CapabilityProbe> = probes.associateBy { it.id }

    override suspend fun inspectAll(): List<CapabilityDescriptor> =
        probeMap.values.map { it.inspect() }.sortedWith(compareBy({ it.domain.ordinal }, { it.id }))

    override suspend fun inspectByDomain(domain: CapabilityDomain): List<CapabilityDescriptor> =
        probeMap.values
            .filter { it.domain == domain }
            .map { it.inspect() }
            .sortedBy { it.id }

    override suspend fun inspect(
        capabilityId: String,
        expectedDomain: CapabilityDomain,
    ): AppResult<CapabilityDescriptor> {
        val probe = probeMap[capabilityId]
            ?: return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.CAPABILITY_UNAVAILABLE,
                    message = "Capability not registered: $capabilityId",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "capability-broker",
                ),
            )
        // Enforce strict domain isolation: callers must specify the owning domain.
        if (probe.domain != expectedDomain) {
            return AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.PERMISSION_DENIED,
                    message = "Cross-domain capability lookup denied for $capabilityId",
                    severity = ErrorSeverity.ERROR,
                    subsystem = "capability-broker",
                ),
            )
        }
        return AppResult.Success(probe.inspect())
    }

    override suspend fun verifyExecutionAllowed(
        capabilityId: String,
        expectedDomain: CapabilityDomain,
    ): AppResult<CapabilityDescriptor> {
        val descriptor = when (val result = inspect(capabilityId, expectedDomain)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return result
        }
        return when (descriptor.status) {
            CapabilityStatus.AVAILABLE -> AppResult.Success(descriptor)
            CapabilityStatus.NOT_IMPLEMENTED -> AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.CAPABILITY_NOT_IMPLEMENTED,
                    message = "Capability $capabilityId is planned for a future milestone and is not implemented in M1",
                    severity = ErrorSeverity.INFO,
                    subsystem = "capability-broker",
                ),
            )
            CapabilityStatus.DENIED -> AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.PERMISSION_DENIED,
                    message = "Permission denied for capability $capabilityId",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "capability-broker",
                ),
            )
            CapabilityStatus.REVOKED -> AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.PERMISSION_REVOKED,
                    message = "Permission was revoked for capability $capabilityId",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "capability-broker",
                ),
            )
            CapabilityStatus.PERMISSION_REQUIRED -> AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.PERMISSION_DENIED,
                    message = "Explicit user authorization is required for capability $capabilityId",
                    severity = ErrorSeverity.WARNING,
                    subsystem = "capability-broker",
                ),
            )
            CapabilityStatus.UNAVAILABLE,
            CapabilityStatus.NOT_CONFIGURED,
            -> AppResult.Failure(
                DroidNuxError(
                    code = ErrorCode.CAPABILITY_UNAVAILABLE,
                    message = "Capability $capabilityId is currently ${descriptor.status.name.lowercase()}",
                    severity = ErrorSeverity.INFO,
                    subsystem = "capability-broker",
                ),
            )
        }
    }

    override suspend fun summarize(): List<DomainCapabilitySummary> {
        val all = inspectAll()
        return CapabilityDomain.entries.map { domain ->
            val items = all.filter { it.domain == domain }
            DomainCapabilitySummary(
                domain = domain,
                totalCount = items.size,
                availableCount = items.count { it.status == CapabilityStatus.AVAILABLE },
                attentionCount = items.count {
                    it.status == CapabilityStatus.PERMISSION_REQUIRED ||
                        it.status == CapabilityStatus.DENIED ||
                        it.status == CapabilityStatus.REVOKED
                },
                notImplementedCount = items.count {
                    it.status == CapabilityStatus.NOT_IMPLEMENTED ||
                        it.status == CapabilityStatus.NOT_CONFIGURED
                },
            )
        }
    }
}

object CapabilityIds {
    const val ANDROID_APP_WORKSPACE = "android.app_private_workspace"
    const val ANDROID_SAF_DOCUMENTS = "android.saf_document_picker"
    const val ANDROID_NOTIFICATIONS = "android.post_notifications"
    const val ANDROID_BATTERY_STATUS = "android.battery_doze_inspection"
    const val ANDROID_THERMAL_STATUS = "android.thermal_status"
    const val ANDROID_EXACT_ALARM_STATUS = "android.exact_alarm_status"
    const val ANDROID_OVERLAY_STATUS = "android.overlay_status"
    const val ANDROID_KEYSTORE = "android.keystore_availability"
    const val ANDROID_SHIZUKU_OPTIONAL = "android.shizuku_optional_adapter"
    const val ANDROID_ACCESSIBILITY_EXCLUDED = "android.accessibility_agent_excluded"

    const val WORKSTATION_LINUX_USERSPACE = "workstation.linux_userspace"
    const val WORKSTATION_TERMINAL_PTY = "workstation.terminal_pty"
    const val WORKSTATION_COMPUTE_BROKER = "workstation.compute_broker"
    const val WORKSTATION_LOCAL_AI = "workstation.local_ai_runtime"
    const val WORKSTATION_LOCAL_HOSTING = "workstation.local_hosting"
}

class StaticCapabilityProbe(
    private val descriptorProvider: () -> CapabilityDescriptor,
) : CapabilityProbe {
    private val initial = descriptorProvider()
    override val id: String = initial.id
    override val domain: CapabilityDomain = initial.domain
    override suspend fun inspect(): CapabilityDescriptor = descriptorProvider()
}

fun buildFutureWorkstationProbes(nowEpochMillisProvider: () -> Long): List<CapabilityProbe> = listOf(
    StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_LINUX_USERSPACE,
            domain = CapabilityDomain.WORKSTATION,
            title = "Independent Linux Userspace",
            provider = CapabilityProviderType.FUTURE_WORKSTATION,
            status = CapabilityStatus.NOT_IMPLEMENTED,
            riskTier = RiskTier.R2,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "Planned for M2 (ADR-0002). No Termux or PRoot app dependency.",
            limitations = "Engine selection (Bionic baseline vs zproot vs PRoot reference) requires M2 device spike.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = nowEpochMillisProvider(),
        )
    },
    StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_TERMINAL_PTY,
            domain = CapabilityDomain.WORKSTATION,
            title = "Native Terminal & PTY",
            provider = CapabilityProviderType.FUTURE_WORKSTATION,
            status = CapabilityStatus.NOT_IMPLEMENTED,
            riskTier = RiskTier.R2,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "Planned for M2. Process supervisor and interactive terminal are not included in M1.",
            limitations = "Unavailable until M2 execution milestone.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = nowEpochMillisProvider(),
        )
    },
    StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_COMPUTE_BROKER,
            domain = CapabilityDomain.WORKSTATION,
            title = "CPU / GPU / NPU Runtime Broker",
            provider = CapabilityProviderType.FUTURE_WORKSTATION,
            status = CapabilityStatus.NOT_IMPLEMENTED,
            riskTier = RiskTier.R1,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Planned for M3 (ADR-0004). No accelerator execution or NPU claim is made in M1.",
            limitations = "SoC specs do not prove third-party compute access.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = nowEpochMillisProvider(),
        )
    },
    StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_LOCAL_AI,
            domain = CapabilityDomain.WORKSTATION,
            title = "Local AI & Tool Orchestrator",
            provider = CapabilityProviderType.FUTURE_WORKSTATION,
            status = CapabilityStatus.NOT_IMPLEMENTED,
            riskTier = RiskTier.R3,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Planned for M4 (ADR-0005, ADR-0014). Models remain untrusted and require separate permission grants.",
            limitations = "No model runtime or weights are bundled in M1.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = nowEpochMillisProvider(),
        )
    },
    StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_LOCAL_HOSTING,
            domain = CapabilityDomain.WORKSTATION,
            title = "Local Hosting & Network Services",
            provider = CapabilityProviderType.FUTURE_WORKSTATION,
            status = CapabilityStatus.NOT_IMPLEMENTED,
            riskTier = RiskTier.R4,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Planned for M7 (ADR-0011). Disabled by default; no listening sockets exist in M1.",
            limitations = "Loopback-only default when implemented; zero network exposure in M1.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = nowEpochMillisProvider(),
        )
    },
)
