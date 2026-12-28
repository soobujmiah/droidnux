package io.droidnux.app.platform

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.CapabilityProbe
import io.droidnux.core.capability.CapabilityProviderType
import io.droidnux.core.capability.CapabilityStatus
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.capability.StaticCapabilityProbe
import io.droidnux.core.model.Clock
import io.droidnux.core.model.SystemClock
import java.security.KeyStore

/**
 * Real read-only public-SDK capability probes for the Android Native domain.
 * Zero privileged APIs, zero Shizuku requirement, zero AccessibilityService agent tool.
 */
class AndroidCapabilityProbes(
    context: Context,
    private val clock: Clock = SystemClock,
    private val deviceInfoProvider: DeviceInfoProvider,
) {
    private val appContext = context.applicationContext

    fun buildAll(): List<CapabilityProbe> = listOf(
        workspaceProbe(),
        safProbe(),
        notificationProbe(),
        batteryStatusProbe(),
        thermalProbe(),
        exactAlarmStatusProbe(),
        overlayStatusProbe(),
        keystoreProbe(),
        shizukuOptionalProbe(),
        accessibilityExcludedProbe(),
    )

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }
    }

    private fun workspaceProbe() = StaticCapabilityProbe {
        val freeBytes = deviceInfoProvider.workspacePartitionFreeBytes()
        val freeMb = if (freeBytes >= 0L) freeBytes / (1024L * 1024L) else -1L
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_APP_WORKSPACE,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "App-Private Workspace Storage",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = if (freeBytes > 0L) CapabilityStatus.AVAILABLE else CapabilityStatus.UNAVAILABLE,
            riskTier = RiskTier.R1,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "Private internal files/workspace/ sandbox; ${if (freeMb >= 0) "$freeMb MB free" else "free space unavailable"}.",
            limitations = "No broad shared storage or SD-card scanning.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun safProbe() = StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_SAF_DOCUMENTS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Storage Access Framework (SAF)",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = CapabilityStatus.AVAILABLE,
            riskTier = RiskTier.R1,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = true,
            detail = "System document picker active for explicit file import and diagnostic ZIP saving.",
            limitations = "Access applies only to user-selected URIs and can be revoked anytime.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun notificationProbe() = StaticCapabilityProbe {
        val runtimeGranted = hasNotificationPermission()
        val notificationsEnabled = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        val status = when {
            runtimeGranted && notificationsEnabled -> CapabilityStatus.AVAILABLE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !runtimeGranted -> CapabilityStatus.PERMISSION_REQUIRED
            else -> CapabilityStatus.DENIED
        }
        val detail = when (status) {
            CapabilityStatus.AVAILABLE -> "Optional task-completion notices are authorized."
            CapabilityStatus.PERMISSION_REQUIRED -> "POST_NOTIFICATIONS not granted (Android 13+). App works normally without it."
            else -> "Notifications disabled in system app settings."
        }
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_NOTIFICATIONS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Optional Task Notifications",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = status,
            riskTier = RiskTier.R0,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = true,
            detail = detail,
            limitations = "Notifications expose status only and never lock a background process in memory.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun batteryStatusProbe() = StaticCapabilityProbe {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoring = pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        val powerSave = pm?.isPowerSaveMode ?: false
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_BATTERY_STATUS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Battery & Doze Policy (Read-Only)",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = CapabilityStatus.AVAILABLE,
            riskTier = RiskTier.R0,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "Power save mode: ${if (powerSave) "ON" else "OFF"}; battery optimization exempted: ${if (ignoring) "YES" else "NO"}.",
            limitations = "Read-only inspection; DroidNux does not request battery-optimization exemption.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun thermalProbe() = StaticCapabilityProbe {
        val profile = deviceInfoProvider.captureProfile()
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_THERMAL_STATUS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Thermal Status API",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = if (profile.thermalStatus != "UNKNOWN") CapabilityStatus.AVAILABLE else CapabilityStatus.UNAVAILABLE,
            riskTier = RiskTier.R0,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "Current thermal state: ${profile.thermalStatus}.",
            limitations = "Coarse OS state only; M3 compute backends apply thread-cap/deferral thermal policy using this snapshot.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun exactAlarmStatusProbe() = StaticCapabilityProbe {
        val canSchedule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_EXACT_ALARM_STATUS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Exact Alarms (Not Requested)",
            provider = CapabilityProviderType.SPECIAL_ACCESS,
            status = CapabilityStatus.NOT_CONFIGURED,
            riskTier = RiskTier.R2,
            requiredApiLevel = 31,
            isOptional = true,
            isUserGrantable = false,
            detail = "Not declared (WorkManager only). OS exact-alarm permission state: ${if (canSchedule) "allowed" else "not granted"}.",
            limitations = "Deferred to M5 only for justified user-facing exact schedules.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun overlayStatusProbe() = StaticCapabilityProbe {
        val granted = Settings.canDrawOverlays(appContext)
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_OVERLAY_STATUS,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Display Over Other Apps (Not Requested)",
            provider = CapabilityProviderType.SPECIAL_ACCESS,
            status = if (granted) CapabilityStatus.AVAILABLE else CapabilityStatus.NOT_CONFIGURED,
            riskTier = RiskTier.R3,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Not declared or used. Shown strictly for transparency.",
            limitations = "Never used as a background-launch workaround.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun keystoreProbe() = StaticCapabilityProbe {
        val available = try {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null, null)
            true
        } catch (_: Exception) {
            false
        }
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_KEYSTORE,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Android Keystore",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = if (available) CapabilityStatus.AVAILABLE else CapabilityStatus.UNAVAILABLE,
            riskTier = RiskTier.R2,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = if (available) "AndroidKeyStore provider available; the M1 remote-credential source slice uses this provider." else "Provider unavailable on this build.",
            limitations = "Provider availability is not encryption/runtime qualification. Remote credential remediation is IN_PROGRESS; the broader secret vault is NOT_STARTED.",
            evidenceLevel = "E1",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun shizukuOptionalProbe() = StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_SHIZUKU_OPTIONAL,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "Shizuku Privileged Adapter (Optional)",
            provider = CapabilityProviderType.OPTIONAL_ADAPTER,
            status = CapabilityStatus.NOT_CONFIGURED,
            riskTier = RiskTier.R3,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Not bundled and not required (ADR-0001). Historical fork thedjchi/Shizuku is maintenance-paused.",
            limitations = "Provider selection remains deferred; app operates normally without Shizuku or root.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }

    private fun accessibilityExcludedProbe() = StaticCapabilityProbe {
        CapabilityDescriptor(
            id = CapabilityIds.ANDROID_ACCESSIBILITY_EXCLUDED,
            domain = CapabilityDomain.ANDROID_NATIVE,
            title = "AccessibilityService (Excluded Policy)",
            provider = CapabilityProviderType.SPECIAL_ACCESS,
            status = CapabilityStatus.UNAVAILABLE,
            riskTier = RiskTier.R4,
            requiredApiLevel = 29,
            isOptional = true,
            isUserGrantable = false,
            detail = "Intentionally excluded from autonomous AI-agent tools per Google Play policy and ADR-0001/ADR-0014.",
            limitations = "No AccessibilityService is declared in AndroidManifest.xml.",
            evidenceLevel = "E0",
            lastCheckedEpochMillis = clock.nowEpochMillis(),
        )
    }
}
