package io.droidnux.core.capability

import io.droidnux.core.model.AppResult
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.errorOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultCapabilityBrokerTest {

    private fun probe(
        id: String,
        domain: CapabilityDomain,
        status: CapabilityStatus,
    ) = StaticCapabilityProbe {
        CapabilityDescriptor(
            id = id,
            domain = domain,
            title = id,
            provider = if (domain == CapabilityDomain.ANDROID_NATIVE) {
                CapabilityProviderType.PUBLIC_SDK
            } else {
                CapabilityProviderType.FUTURE_WORKSTATION
            },
            status = status,
            riskTier = RiskTier.R0,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = true,
            detail = "test",
            limitations = "none",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = 100L,
        )
    }

    @Test
    fun verifyExecutionAllowed_enforcesDomainIsolationAndStatusGates() = runTest {
        val broker = DefaultCapabilityBroker(
            probes = listOf(
                probe("android.ok", CapabilityDomain.ANDROID_NATIVE, CapabilityStatus.AVAILABLE),
                probe("android.denied", CapabilityDomain.ANDROID_NATIVE, CapabilityStatus.DENIED),
                probe("android.revoked", CapabilityDomain.ANDROID_NATIVE, CapabilityStatus.REVOKED),
                probe("android.req", CapabilityDomain.ANDROID_NATIVE, CapabilityStatus.PERMISSION_REQUIRED),
                probe("workstation.m2", CapabilityDomain.WORKSTATION, CapabilityStatus.NOT_IMPLEMENTED),
            ),
        )

        assertTrue(broker.verifyExecutionAllowed("android.ok", CapabilityDomain.ANDROID_NATIVE) is AppResult.Success)
        // Cross-domain lookup must fail closed.
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            broker.verifyExecutionAllowed("android.ok", CapabilityDomain.WORKSTATION).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            broker.verifyExecutionAllowed("android.denied", CapabilityDomain.ANDROID_NATIVE).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.PERMISSION_REVOKED,
            broker.verifyExecutionAllowed("android.revoked", CapabilityDomain.ANDROID_NATIVE).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            broker.verifyExecutionAllowed("android.req", CapabilityDomain.ANDROID_NATIVE).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.CAPABILITY_NOT_IMPLEMENTED,
            broker.verifyExecutionAllowed("workstation.m2", CapabilityDomain.WORKSTATION).errorOrNull()?.code,
        )
        assertEquals(
            ErrorCode.CAPABILITY_UNAVAILABLE,
            broker.verifyExecutionAllowed("missing.cap", CapabilityDomain.ANDROID_NATIVE).errorOrNull()?.code,
        )
    }

    @Test
    fun futureWorkstationProbes_areHonestlyNotImplemented() = runTest {
        val broker = DefaultCapabilityBroker(buildFutureWorkstationProbes { 123L })
        val items = broker.inspectByDomain(CapabilityDomain.WORKSTATION)
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { it.status == CapabilityStatus.NOT_IMPLEMENTED })
        assertTrue(items.all { it.evidenceLevel == "E0" })

        val summary = broker.summarize().first { it.domain == CapabilityDomain.WORKSTATION }
        assertEquals(items.size, summary.notImplementedCount)
        assertEquals(0, summary.availableCount)
    }
}
