package io.droidnux.core.audit

import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.Clock
import io.droidnux.core.model.ErrorCode
import io.droidnux.core.model.errorOrNull
import io.droidnux.core.settings.DefaultSettingsValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditLogAndSettingsTest {

    @Test
    fun auditLog_redactsDetailsCapsSizeAndOrdersNewestFirst() {
        val store = BoundedAuditLogStore(maxEvents = 3, clock = Clock { 1_766_520_000_000L })
        repeat(5) { idx ->
            store.record(
                actor = "owner",
                domain = CapabilityDomain.ANDROID_NATIVE,
                capabilityId = "android.post_notifications",
                action = "action_$idx",
                riskTier = RiskTier.R1,
                outcome = AuditOutcome.ALLOWED,
                detail = "token=secret_$idx",
            )
        }
        val recent = store.recent()
        assertEquals(3, recent.size)
        assertEquals("action_4", recent.first().action)
        assertFalse(recent.first().detail.contains("secret_4"))
    }

    @Test
    fun settingsValidator_enforcesQuotaAndLogBounds() {
        assertTrue(DefaultSettingsValidator.validateQuotaMb(0L) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateQuotaMb(512L) is AppResult.Success)
        assertTrue(DefaultSettingsValidator.validateQuotaMb(99_999L) is AppResult.Success)
        assertEquals(ErrorCode.SETTINGS_INVALID, DefaultSettingsValidator.validateQuotaMb(16L).errorOrNull()?.code)
        assertEquals(ErrorCode.SETTINGS_INVALID, DefaultSettingsValidator.validateQuotaMb(2_000_000L).errorOrNull()?.code)

        assertTrue(DefaultSettingsValidator.validateMaxLogEntries(500) is AppResult.Success)
        assertEquals(ErrorCode.SETTINGS_INVALID, DefaultSettingsValidator.validateMaxLogEntries(10).errorOrNull()?.code)
        assertEquals(ErrorCode.SETTINGS_INVALID, DefaultSettingsValidator.validateMaxLogEntries(5000).errorOrNull()?.code)
    }
}
