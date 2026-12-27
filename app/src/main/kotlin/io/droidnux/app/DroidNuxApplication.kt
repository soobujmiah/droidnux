package io.droidnux.app

import android.app.Application
import io.droidnux.app.di.AppContainer
import io.droidnux.app.di.DefaultAppContainer
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.ErrorCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DroidNuxApplication : Application() {

    lateinit var container: AppContainer
        internal set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (!::container.isInitialized) {
            container = DefaultAppContainer(this)
        }
        installRedactedCrashLogger()
        container.notificationHelper.ensureChannels()

        val buildInfo = container.buildInfoProvider.getBuildInfo()
        container.logStore.append(
            LogLevel.INFO,
            "bootstrap",
            "DroidNux started v${buildInfo.versionName} (${buildInfo.versionCode}) variant=${buildInfo.buildVariant} commit=${buildInfo.sourceCommit.take(12)}",
        )
        // E24: seed the Vulkan tuning mode before anything can load a model — ggml-vulkan
        // reads its GGML_VK_DISABLE_* envs exactly once, at device enumeration (first backend
        // init). A device whose precision-safe GPU load already passed the coherence probe
        // starts in fast mode (fp16/MMVQ/dot-product/ubatch32); everyone else precision-safe.
        runCatching {
            val fastVerified = container.isGpuFastModeVerified()
            container.llamaBridge.setVulkanPrecisionSafe(!fastVerified)
            container.logStore.append(
                LogLevel.INFO,
                "bootstrap",
                "Vulkan tuning mode seeded: ${if (fastVerified) "fast (device-verified)" else "precision-safe"}",
            )
        }
        appScope.launch {
            container.workspaceRepository.initialize()
        }
    }

    private fun installRedactedCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                container.logStore.append(
                    level = LogLevel.ERROR,
                    tag = "crash",
                    message = "Uncaught ${throwable.javaClass.simpleName} on thread=${thread.name}: ${throwable.message.orEmpty()}",
                    errorCode = ErrorCode.UNEXPECTED_ERROR.name,
                )
            } catch (_: Exception) {
                // Never mask the original exception handler.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
