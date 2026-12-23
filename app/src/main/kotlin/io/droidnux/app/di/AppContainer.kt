package io.droidnux.app.di

import android.content.Context
import io.droidnux.app.data.AndroidDiagnosticExporter
import io.droidnux.app.data.AppDiagnosticsPersistence
import io.droidnux.app.data.DataStoreSettingsRepository
import io.droidnux.app.data.SafDocumentAdapter
import io.droidnux.app.platform.AndroidBuildInfoProvider
import io.droidnux.app.platform.AndroidCapabilityProbes
import io.droidnux.app.platform.AndroidDeviceInfoProvider
import io.droidnux.app.platform.AndroidNotificationHelper
import io.droidnux.app.platform.BuildInfoProvider
import io.droidnux.app.platform.DeviceInfoProvider
import io.droidnux.app.platform.WorkManagerTaskScheduler
import io.droidnux.core.audit.AuditLogRepository
import io.droidnux.core.audit.BoundedAuditLogStore
import io.droidnux.core.capability.CapabilityBroker
import io.droidnux.core.capability.DefaultCapabilityBroker
import io.droidnux.core.capability.buildFutureWorkstationProbes
import io.droidnux.core.lifecycle.TaskScheduler
import io.droidnux.core.logging.BoundedLogStore
import io.droidnux.core.logging.LogStore
import io.droidnux.core.model.SystemClock
import io.droidnux.core.settings.SettingsRepository
import io.droidnux.core.workspace.LocalWorkspaceManager
import io.droidnux.core.workspace.WorkspaceLayout
import io.droidnux.core.workspace.WorkspaceRepository
import kotlinx.coroutines.flow.first

/**
 * Explicit manual constructor-based dependency container for M1.
 * Chosen over Hilt/KSP to keep M1 builds fast, reflection-free, deterministic,
 * zero annotation-processor churn across AGP 9/Kotlin 2.5, and trivially testable.
 */
interface AppContainer {
    val buildInfoProvider: BuildInfoProvider
    val deviceInfoProvider: DeviceInfoProvider
    val settingsRepository: SettingsRepository
    val workspaceRepository: WorkspaceRepository
    val safDocumentAdapter: SafDocumentAdapter
    val capabilityProbes: AndroidCapabilityProbes
    val capabilityBroker: CapabilityBroker
    val taskScheduler: TaskScheduler
    val notificationHelper: AndroidNotificationHelper
    val logStore: LogStore
    val auditLogStore: AuditLogRepository
    val diagnosticExporter: AndroidDiagnosticExporter
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val diagnosticsPersistence = AppDiagnosticsPersistence(
        appContext.filesDir.toPath().resolve("diagnostics"),
    )

    override val buildInfoProvider: BuildInfoProvider = AndroidBuildInfoProvider()

    override val deviceInfoProvider: DeviceInfoProvider = AndroidDeviceInfoProvider(appContext)

    override val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)

    override val logStore: LogStore = BoundedLogStore(
        initialMaxEntries = 500,
        clock = SystemClock,
        onPersist = diagnosticsPersistence::saveLogsAsync,
    ).apply {
        seed(diagnosticsPersistence.loadLogs())
    }

    override val auditLogStore: AuditLogRepository = BoundedAuditLogStore(
        maxEvents = 250,
        clock = SystemClock,
        onPersist = diagnosticsPersistence::saveAuditEventsAsync,
    ).apply {
        seed(diagnosticsPersistence.loadAuditEvents())
    }

    override val workspaceRepository: WorkspaceRepository = LocalWorkspaceManager(
        workspaceRoot = appContext.filesDir.toPath().resolve(WorkspaceLayout.ROOT_DIR_NAME),
        clock = SystemClock,
        freeSpaceBytesProvider = { deviceInfoProvider.workspacePartitionFreeBytes() },
    )

    override val safDocumentAdapter: SafDocumentAdapter = SafDocumentAdapter(
        context = appContext,
        workspaceRepository = workspaceRepository,
        clock = SystemClock,
    )

    override val capabilityProbes: AndroidCapabilityProbes = AndroidCapabilityProbes(
        context = appContext,
        clock = SystemClock,
        deviceInfoProvider = deviceInfoProvider,
    )

    override val capabilityBroker: CapabilityBroker = DefaultCapabilityBroker(
        probes = capabilityProbes.buildAll() + buildFutureWorkstationProbes { SystemClock.nowEpochMillis() },
    )

    override val notificationHelper: AndroidNotificationHelper = AndroidNotificationHelper(appContext)

    override val taskScheduler: TaskScheduler = WorkManagerTaskScheduler(
        context = appContext,
        quotaBytesProvider = {
            settingsRepository.settings.first().workspaceQuotaMb * 1024L * 1024L
        },
    )

    override val diagnosticExporter: AndroidDiagnosticExporter = AndroidDiagnosticExporter(appContext)
}
