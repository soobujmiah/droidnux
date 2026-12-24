package io.droidnux.app.platform

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import io.droidnux.app.BuildConfig
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.DeviceProfile
import java.io.File

interface BuildInfoProvider {
    fun getBuildInfo(): BuildInfo
}

class AndroidBuildInfoProvider : BuildInfoProvider {
    override fun getBuildInfo(): BuildInfo = BuildInfo(
        applicationId = BuildConfig.APPLICATION_ID,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        buildVariant = BuildConfig.BUILD_TYPE,
        sourceCommit = BuildConfig.SOURCE_COMMIT,
        ciWorkflow = BuildConfig.CI_WORKFLOW,
        ciRunId = BuildConfig.CI_RUN_ID,
        ciRunUrl = BuildConfig.CI_RUN_URL,
        buildOrigin = BuildConfig.BUILD_ORIGIN,
        buildTimestamp = BuildConfig.BUILD_TIMESTAMP,
        minSdk = BuildConfig.MIN_SDK_INT,
        targetSdk = BuildConfig.TARGET_SDK_INT,
        compileSdk = BuildConfig.COMPILE_SDK_LABEL,
        gradleVersion = BuildConfig.GRADLE_VERSION_PIN,
        agpVersion = BuildConfig.AGP_VERSION_PIN,
        kotlinVersion = BuildConfig.KOTLIN_VERSION_PIN,
        composeBom = BuildConfig.COMPOSE_BOM_PIN,
        isDebuggable = BuildConfig.DEBUG,
    )
}

interface DeviceInfoProvider {
    fun captureProfile(): DeviceProfile
    fun workspacePartitionFreeBytes(): Long
}

class AndroidDeviceInfoProvider(
    context: Context,
) : DeviceInfoProvider {
    private val appContext = context.applicationContext

    override fun captureProfile(): DeviceProfile {
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)

        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalLabel = when (powerManager?.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "NONE"
            PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
            PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
            PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
            PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
            else -> "UNKNOWN"
        }

        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val primaryAbi = supportedAbis.firstOrNull().orEmpty().ifBlank { "unknown" }
        val freeBytes = workspacePartitionFreeBytes()

        return DeviceProfile(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "unknown" },
            model = Build.MODEL.orEmpty().ifBlank { "unknown" },
            androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "unknown" },
            androidApi = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            supportedAbis = supportedAbis,
            totalRamMb = memoryInfo.totalMem / (1024L * 1024L),
            availableRamMb = memoryInfo.availMem / (1024L * 1024L),
            isLowMemory = memoryInfo.lowMemory,
            thermalStatus = thermalLabel,
            isPowerSaveMode = powerManager?.isPowerSaveMode ?: false,
            workspacePartitionFreeMb = if (freeBytes >= 0L) freeBytes / (1024L * 1024L) else -1L,
        )
    }

    override fun workspacePartitionFreeBytes(): Long = try {
        val dir: File = appContext.filesDir
        StatFs(dir.absolutePath).availableBytes
    } catch (_: Exception) {
        -1L
    }
}
