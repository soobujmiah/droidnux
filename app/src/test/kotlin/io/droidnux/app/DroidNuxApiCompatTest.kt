package io.droidnux.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.droidnux.app.platform.AndroidBuildInfoProvider
import io.droidnux.app.platform.AndroidDeviceInfoProvider
import io.droidnux.core.capability.CapabilityIds
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * QUAL-01 automated multi-API compatibility checks (API 29, 31, 33, 35) via Robolectric.
 * NOTE: Robolectric validates SDK guard branches on JVM only — it does NOT substitute
 * for physical-device hardware qualification on Android 10–15 devices.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 31, 33, 35], application = DroidNuxApplication::class)
class DroidNuxApiCompatTest {

    @Test
    fun coreProvidersAndCapabilityProbes_succeedAcrossApi29To35() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>() as DroidNuxApplication
        WorkManagerTestInitHelper.initializeTestWorkManager(context)

        val buildInfo = AndroidBuildInfoProvider().getBuildInfo()
        assertEquals(29, buildInfo.minSdk)
        assertEquals(36, buildInfo.targetSdk)

        val profile = AndroidDeviceInfoProvider(context).captureProfile()
        assertTrue(profile.androidApi in 29..35)
        assertTrue(profile.primaryAbi.isNotBlank())

        val caps = context.container.capabilityBroker.inspectAll()
        assertTrue(caps.any { it.id == CapabilityIds.ANDROID_APP_WORKSPACE })
        assertTrue(caps.any { it.id == CapabilityIds.ANDROID_THERMAL_STATUS })
        assertTrue(caps.any { it.id == CapabilityIds.ANDROID_EXACT_ALARM_STATUS })
        assertTrue(caps.any { it.id == CapabilityIds.ANDROID_NOTIFICATIONS })
        assertTrue(caps.any { it.id == CapabilityIds.WORKSTATION_TERMINAL_PTY })
        assertTrue(caps.none { it.detail.contains("in M1") || it.limitations.contains("in M1") })
    }
}
