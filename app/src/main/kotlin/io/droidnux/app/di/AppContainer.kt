package io.droidnux.app.di

import android.content.Context
import io.droidnux.app.BuildConfig
import io.droidnux.app.data.AndroidDiagnosticExporter
import io.droidnux.app.data.AppDiagnosticsPersistence
import io.droidnux.app.data.DataStoreSettingsRepository
import io.droidnux.app.data.SafDocumentAdapter
import io.droidnux.app.data.SafModelImportAdapter
import io.droidnux.app.platform.AndroidBuildInfoProvider
import io.droidnux.app.platform.AndroidCapabilityProbes
import io.droidnux.app.platform.AndroidDeviceInfoProvider
import io.droidnux.app.platform.AndroidNotificationHelper
import io.droidnux.app.platform.BuildInfoProvider
import io.droidnux.app.platform.DeviceInfoProvider
import io.droidnux.app.platform.WorkManagerTaskScheduler
import io.droidnux.app.platform.ai.NativeLlamaBridge
import io.droidnux.app.platform.ai.RemoteChatHttpClient
import io.droidnux.app.platform.execution.BionicExecutionEngine
import io.droidnux.app.platform.execution.SpikeEngineDescriptors
import io.droidnux.app.platform.execution.UnbundledSpikeEngine
import io.droidnux.app.platform.hardware.AndroidHardwareDiscovery
import io.droidnux.app.platform.hardware.NativeRuntimeBridge
import io.droidnux.app.platform.hardware.VulkanGpuComputeBackend
import io.droidnux.app.platform.pty.NativePtyBridge
import io.droidnux.app.platform.pty.PtyBridge
import io.droidnux.core.audit.AuditLogRepository
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.audit.BoundedAuditLogStore
import io.droidnux.core.capability.CapabilityBroker
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.CapabilityProviderType
import io.droidnux.core.capability.CapabilityStatus
import io.droidnux.core.capability.DefaultCapabilityBroker
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.capability.StaticCapabilityProbe
import io.droidnux.core.capability.buildFutureWorkstationProbes
import io.droidnux.core.diagnostics.QualificationCheckEntry
import io.droidnux.core.agent.AgentPolicyBroker
import io.droidnux.core.ai.GpuLatchStore
import io.droidnux.core.ai.GpuOffloadGuard
import io.droidnux.core.ai.InferenceSessionManager
import io.droidnux.core.ai.LocalHashEmbeddingEngine
import io.droidnux.core.ai.ModelRegistryStore
import io.droidnux.core.hardware.CpuComputeBackend
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.RuntimeBroker
import io.droidnux.core.hardware.UnbundledNpuRuntimeAdapter
import io.droidnux.core.execution.EngineAvailability
import io.droidnux.core.execution.ExecutionEngine
import io.droidnux.core.execution.LocalRootfsStore
import io.droidnux.core.execution.PackageManagerBridge
import io.droidnux.core.execution.ProcessSpec
import io.droidnux.core.execution.ProcessSupervisor
import io.droidnux.core.execution.RootfsStore
import io.droidnux.core.execution.UnconfiguredPackageManagerBridge
import io.droidnux.core.lifecycle.TaskScheduler
import io.droidnux.core.logging.BoundedLogStore
import io.droidnux.core.model.AppSettings
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.logging.LogStore
import io.droidnux.core.model.SystemClock
import io.droidnux.core.settings.SettingsRepository
import io.droidnux.core.workspace.LocalWorkspaceManager
import io.droidnux.core.workspace.WorkspaceLayout
import io.droidnux.core.workspace.WorkspaceRepository
import kotlinx.coroutines.flow.first

/**
 * Explicit manual constructor-based dependency container for M1/M2.
 * Chosen over Hilt/KSP to keep builds fast, reflection-free, deterministic,
 * and trivially substitutable in Robolectric tests.
 */
interface AppContainer {
    val workspaceRootPath: java.nio.file.Path
    val buildInfoProvider: BuildInfoProvider
    val deviceInfoProvider: DeviceInfoProvider
    val settingsRepository: SettingsRepository
    val workspaceRepository: WorkspaceRepository
    val rootfsStore: RootfsStore
    val packageManagerBridge: PackageManagerBridge
    val ptyBridge: PtyBridge
    val executionEngines: List<ExecutionEngine>
    val processSupervisor: ProcessSupervisor
    val safDocumentAdapter: SafDocumentAdapter
    val capabilityProbes: AndroidCapabilityProbes
    val capabilityBroker: CapabilityBroker
    val taskScheduler: TaskScheduler
    val notificationHelper: AndroidNotificationHelper
    val logStore: LogStore
    val auditLogStore: AuditLogRepository
    val diagnosticExporter: AndroidDiagnosticExporter
    val nativeRuntimeBridge: NativeRuntimeBridge
    val hardwareDiscovery: AndroidHardwareDiscovery
    val cpuComputeBackend: CpuComputeBackend
    val vulkanComputeBackend: VulkanGpuComputeBackend
    val npuRuntimeAdapter: UnbundledNpuRuntimeAdapter
    val runtimeBroker: RuntimeBroker
    val modelRegistryStore: ModelRegistryStore
    val safModelImportAdapter: SafModelImportAdapter
    val inferenceSessionManager: InferenceSessionManager
    val agentPolicyBroker: AgentPolicyBroker
    val llamaBridge: NativeLlamaBridge
        get() = NativeLlamaBridge()
    val gpuOffloadGuard: GpuOffloadGuard
        get() = GpuOffloadGuard(InMemoryGpuLatchStoreAdapter())

    /**
     * E24: device-verified GPU fast-mode flag. Set once a precision-safe GPU load passes the
     * coherence probe on this device; cleared again if a fast-mode load ever fails the probe.
     * The flag only steers the *next* process (ggml-vulkan freezes its env-gated feature flags
     * at first enumeration). Interface/preview default: false (precision-safe).
     */
    fun isGpuFastModeVerified(): Boolean = false
    fun setGpuFastModeVerified(verified: Boolean) {}

    /**
     * E27: per-quantization-class GPU tuning verdicts, persisted as lines
     * (`fast:<class>` / `safe:<class>` / `failed:<class>`). A fast-mode failure for one
     * class (owner E25: 1.5B Q4_K_M) must not revoke fast mode for classes already
     * proven (0.5B Q4_0), and a failed class loads precision-safe next time instead of
     * repeating the failure every launch.
     */
    fun isGpuFastVerifiedFor(quant: String): Boolean = false
    fun isGpuSafeVerifiedFor(quant: String): Boolean = false
    fun isGpuFastFailedFor(quant: String): Boolean = false
    fun markGpuSafeVerified(quant: String) {}
    fun markGpuFastVerified(quant: String) {}
    fun markGpuFastFailed(quant: String) {}

    /**
     * E28: per-model GPU load-crash marks (`crash:<fileName>` lines in the same store). Owner
     * E27 export: the 1.5B Q4_K_M died natively during its GPU load while the 0.5B Q4_0 ran fine
     * — the global latch then blocked GPU for every model until a manual reset. A crash-marked
     * model now loads on CPU automatically (never re-crashes the process), other models keep
     * offloading, and the user reset clears the marks for one retry.
     */
    fun isGpuLoadCrashedFor(fileName: String): Boolean = false
    fun markGpuLoadCrashedFor(fileName: String) {}
    fun clearGpuLoadCrashMarks() {}
    val remoteChatHttpClient: RemoteChatHttpClient
        get() = RemoteChatHttpClient()
    fun loadQualificationChecklist(): List<QualificationCheckEntry> = emptyList()
    fun saveQualificationChecklist(entries: List<QualificationCheckEntry>) {}
    fun loadLastSelfTestReportJson(): String? = null
    fun saveLastSelfTestReportJson(jsonText: String) {}
    fun inspectManifestPermissions(): List<String> = emptyList()
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext
    private val workspaceRoot = appContext.filesDir.toPath().resolve(WorkspaceLayout.ROOT_DIR_NAME)
    override val workspaceRootPath: java.nio.file.Path get() = workspaceRoot

    private val diagnosticsPersistence = AppDiagnosticsPersistence(
        appContext.filesDir.toPath().resolve("diagnostics"),
    )

    override fun loadQualificationChecklist(): List<QualificationCheckEntry> =
        diagnosticsPersistence.loadChecklist()

    override fun saveQualificationChecklist(entries: List<QualificationCheckEntry>) {
        diagnosticsPersistence.saveChecklistAsync(entries)
    }

    override fun loadLastSelfTestReportJson(): String? =
        diagnosticsPersistence.loadSelfTestReportJson()

    override fun saveLastSelfTestReportJson(jsonText: String) {
        diagnosticsPersistence.saveSelfTestReportAsync(jsonText)
    }

    @Suppress("DEPRECATION")
    override fun inspectManifestPermissions(): List<String> = try {
        val pm = appContext.packageManager
        val pkgInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                appContext.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(android.content.pm.PackageManager.GET_PERMISSIONS.toLong()),
            )
        } else {
            pm.getPackageInfo(appContext.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        }
        pkgInfo.requestedPermissions?.toList().orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    override val buildInfoProvider: BuildInfoProvider = AndroidBuildInfoProvider()

    override val deviceInfoProvider: DeviceInfoProvider = AndroidDeviceInfoProvider(appContext)

    override val settingsRepository: SettingsRepository = DataStoreSettingsRepository(
        appContext,
        defaultGpuOffloadEnabled = BuildConfig.GPU_LLM_OFFLOAD_BUILD,
    )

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
        workspaceRoot = workspaceRoot,
        clock = SystemClock,
        freeSpaceBytesProvider = { deviceInfoProvider.workspacePartitionFreeBytes() },
    )

    override val rootfsStore: RootfsStore = LocalRootfsStore(
        workspaceRoot = workspaceRoot,
        clock = SystemClock,
        freeSpaceBytesProvider = { deviceInfoProvider.workspacePartitionFreeBytes() },
    )

    override val packageManagerBridge: PackageManagerBridge = UnconfiguredPackageManagerBridge()

    override val ptyBridge: PtyBridge = NativePtyBridge()

    private val bionicEngine: ExecutionEngine = BionicExecutionEngine(
        ptyBridge = ptyBridge,
        clock = SystemClock,
    )

    override val executionEngines: List<ExecutionEngine> = listOf(
        bionicEngine,
        UnbundledSpikeEngine(SpikeEngineDescriptors.zproot),
        UnbundledSpikeEngine(SpikeEngineDescriptors.prootReference),
    )

    override val processSupervisor: ProcessSupervisor = ProcessSupervisor(
        workspaceRoot = workspaceRoot,
        engines = executionEngines,
        allowedExecutablesProvider = { engineId ->
            if (engineId == ProcessSpec.DEFAULT_L0_ENGINE_ID) BionicExecutionEngine.ALLOWED_EXECUTABLES else emptySet()
        },
        clock = SystemClock,
        onEvent = { level, tag, message, code ->
            val logLevel = runCatching { LogLevel.valueOf(level) }.getOrDefault(LogLevel.INFO)
            logStore.append(logLevel, tag, message, code)
        },
        onAudit = { action, outcome, detail ->
            val auditOutcome = runCatching { AuditOutcome.valueOf(outcome) }.getOrDefault(AuditOutcome.SUCCEEDED)
            auditLogStore.record(
                actor = "execution-supervisor",
                domain = CapabilityDomain.WORKSTATION,
                capabilityId = CapabilityIds.WORKSTATION_TERMINAL_PTY,
                action = action,
                riskTier = RiskTier.R2,
                outcome = auditOutcome,
                detail = detail,
            )
        },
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

    private val m2WorkstationProbes = listOf(
        StaticCapabilityProbe {
            val desc = bionicEngine.descriptor
            CapabilityDescriptor(
                id = CapabilityIds.WORKSTATION_TERMINAL_PTY,
                domain = CapabilityDomain.WORKSTATION,
                title = "Native Terminal & PTY (L0 Bionic)",
                provider = CapabilityProviderType.PUBLIC_SDK,
                status = if (desc.availability == EngineAvailability.AVAILABLE) {
                    CapabilityStatus.AVAILABLE
                } else {
                    CapabilityStatus.UNAVAILABLE
                },
                riskTier = RiskTier.R2,
                requiredApiLevel = 29,
                isOptional = false,
                isUserGrantable = false,
                detail = desc.detail,
                limitations = desc.limitations,
                evidenceLevel = if (desc.availability == EngineAvailability.AVAILABLE) "E1" else "E0",
                lastCheckedEpochMillis = SystemClock.nowEpochMillis(),
            )
        },
        StaticCapabilityProbe {
            CapabilityDescriptor(
                id = CapabilityIds.WORKSTATION_LINUX_USERSPACE,
                domain = CapabilityDomain.WORKSTATION,
                title = "Linux Userspace Rootfs Engine (L1)",
                provider = CapabilityProviderType.FUTURE_WORKSTATION,
                status = CapabilityStatus.NOT_CONFIGURED,
                riskTier = RiskTier.R2,
                requiredApiLevel = 29,
                isOptional = true,
                isUserGrantable = false,
                detail = "RootfsStore ready (files/workspace/runtime/rootfs/). L1 engines (zproot MIT 12de5d196953 vs PRoot GPL-2.0 v5.5.0) await isolated device spike (ADR-0002).",
                limitations = "No external Termux/PRoot dependency bundled. Ptraced guests are not a VM security boundary.",
                evidenceLevel = "E0",
                lastCheckedEpochMillis = SystemClock.nowEpochMillis(),
            )
        },
    )

    override val nativeRuntimeBridge: NativeRuntimeBridge = NativeRuntimeBridge()

    override val hardwareDiscovery: AndroidHardwareDiscovery = AndroidHardwareDiscovery(
        context = appContext,
        deviceInfoProvider = deviceInfoProvider,
        nativeBridge = nativeRuntimeBridge,
        clock = SystemClock,
    )

    override val cpuComputeBackend: CpuComputeBackend = CpuComputeBackend(
        availableCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
        nativeExecutor = nativeRuntimeBridge,
    )

    override val vulkanComputeBackend: VulkanGpuComputeBackend = VulkanGpuComputeBackend(
        spirvLoader = { AndroidHardwareDiscovery.loadSpirvAsset(appContext) },
        vulkanProbeProvider = nativeRuntimeBridge::probeVulkan,
        vulkanExecProvider = nativeRuntimeBridge::execVulkanVecTransformI32,
    )

    override val npuRuntimeAdapter: UnbundledNpuRuntimeAdapter = UnbundledNpuRuntimeAdapter()

    override val runtimeBroker: RuntimeBroker = RuntimeBroker(
        cpuBackend = cpuComputeBackend,
        gpuBackend = vulkanComputeBackend,
        npuAdapter = npuRuntimeAdapter,
    )

    override val modelRegistryStore: ModelRegistryStore = ModelRegistryStore(
        modelsRoot = appContext.filesDir.toPath().resolve("models"),
        clock = SystemClock,
    )

    override val safModelImportAdapter: SafModelImportAdapter = SafModelImportAdapter(
        context = appContext,
        modelRegistryStore = modelRegistryStore,
    )

    override val inferenceSessionManager: InferenceSessionManager = InferenceSessionManager(
        embeddingEngine = LocalHashEmbeddingEngine(),
        clock = SystemClock,
    )

    override val agentPolicyBroker: AgentPolicyBroker = AgentPolicyBroker(
        clock = SystemClock,
    )

    override val llamaBridge: NativeLlamaBridge = NativeLlamaBridge()

    override val remoteChatHttpClient: RemoteChatHttpClient = RemoteChatHttpClient()

    override val gpuOffloadGuard: GpuOffloadGuard = GpuOffloadGuard(
        store = FileGpuLatchStore(java.io.File(appContext.noBackupFilesDir, "gpu_offload_latch.txt")),
    )

    private val gpuFastModeFile = java.io.File(appContext.noBackupFilesDir, "gpu_fast_mode.txt")

    override fun isGpuFastModeVerified(): Boolean = runCatching {
        gpuFastModeFile.readLines().any { line ->
            val t = line.trim()
            t == "fast" || t.startsWith("fast:")
        }
    }.getOrDefault(false)

    override fun setGpuFastModeVerified(verified: Boolean) {
        runCatching {
            if (verified) {
                gpuFastModeFile.writeText("fast")
            } else {
                gpuFastModeFile.delete()
            }
        }
    }

    private fun gpuFastModeLines(): MutableList<String> = runCatching {
        if (gpuFastModeFile.exists()) {
            gpuFastModeFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        } else {
            mutableListOf()
        }
    }.getOrDefault(mutableListOf())

    private fun writeGpuFastModeLines(lines: List<String>) {
        runCatching {
            if (lines.isEmpty()) gpuFastModeFile.delete() else gpuFastModeFile.writeText(lines.joinToString("\n"))
        }
    }

    private fun gpuQuantLineMatches(prefix: String, quant: String): Boolean =
        gpuFastModeLines().any { line ->
            line == "$prefix:$quant" || line == "$prefix:*" || (prefix == "fast" && line == "fast")
        }

    override fun isGpuFastVerifiedFor(quant: String): Boolean = gpuQuantLineMatches("fast", quant)

    override fun isGpuSafeVerifiedFor(quant: String): Boolean = gpuQuantLineMatches("safe", quant)

    override fun isGpuFastFailedFor(quant: String): Boolean = gpuQuantLineMatches("failed", quant)

    override fun markGpuSafeVerified(quant: String) {
        val lines = gpuFastModeLines()
        if (!lines.contains("safe:$quant")) {
            lines += "safe:$quant"
            writeGpuFastModeLines(lines)
        }
    }

    override fun markGpuFastVerified(quant: String) {
        val lines = gpuFastModeLines()
        lines.removeAll { it == "failed:$quant" }
        if (!lines.contains("fast:$quant")) lines += "fast:$quant"
        writeGpuFastModeLines(lines)
    }

    override fun isGpuLoadCrashedFor(fileName: String): Boolean =
        gpuFastModeLines().contains("crash:${fileName.lowercase()}")

    override fun markGpuLoadCrashedFor(fileName: String) {
        val lines = gpuFastModeLines()
        val line = "crash:${fileName.lowercase()}"
        if (!lines.contains(line)) {
            lines += line
            writeGpuFastModeLines(lines)
        }
    }

    override fun clearGpuLoadCrashMarks() {
        val lines = gpuFastModeLines()
        writeGpuFastModeLines(lines.filterNot { it.startsWith("crash:") })
    }

    override fun markGpuFastFailed(quant: String) {
        val lines = gpuFastModeLines()
        // Drop this class from both verified sets; a legacy bare "fast"/"fast:*" wildcard
        // also goes, so the same class is not fast-attempted again next launch.
        lines.removeAll {
            it == "fast:$quant" || it == "safe:$quant" ||
                (it == "fast" && quant != "*") || it == "fast:*"
        }
        if (!lines.contains("failed:$quant")) lines += "failed:$quant"
        writeGpuFastModeLines(lines)
    }

    private val m3ComputeBrokerProbe = StaticCapabilityProbe {
        val cpuDesc = cpuComputeBackend.descriptor()
        val gpuDesc = vulkanComputeBackend.descriptor()
        val npuDesc = npuRuntimeAdapter.descriptor()
        val evidence = when {
            gpuDesc.evidenceTier >= EvidenceTier.CORRECT_EXECUTION -> "E2"
            cpuDesc.evidenceTier >= EvidenceTier.CORRECT_EXECUTION -> "E1"
            else -> "E0"
        }
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_COMPUTE_BROKER,
            domain = CapabilityDomain.WORKSTATION,
            title = "CPU / GPU / NPU Runtime Broker",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = CapabilityStatus.AVAILABLE,
            riskTier = RiskTier.R1,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "CPU=${cpuDesc.evidenceTier.name}; GPU=${gpuDesc.evidenceTier.name} (${if (gpuDesc.available) "compute queue found" else "unavailable"}); NPU=${npuDesc.providerLabel}.",
            limitations = "Graphics API != GPU compute. NPU adapter kept unbundled (UNAVAILABLE). Physical-device qualification required before claiming VERIFIED.",
            evidenceLevel = evidence,
            lastCheckedEpochMillis = SystemClock.nowEpochMillis(),
        )
    }

    private val m4LocalAiProbe = StaticCapabilityProbe {
        val modelsResult = modelRegistryStore.listModelsOrNull()
        val registryFailed = modelsResult == null
        val models = modelsResult.orEmpty()
        val ggufCount = models.count { it.ggufHeader != null }
        val llamaReady = llamaBridge.isAvailable
        val evidence = when {
            registryFailed -> "E0"
            llamaReady && ggufCount > 0 -> "E2"
            ggufCount > 0 || llamaReady -> "E1"
            else -> "E0"
        }
        val embMode = when {
            llamaReady && llamaBridge.isModelLoaded() -> "LOCAL_HASH_128+LLAMA_CPP_NEURAL_READY"
            llamaReady -> "LOCAL_HASH_128+LLAMA_CPP_NEURAL_AVAILABLE"
            else -> "LOCAL_HASH_128"
        }
        CapabilityDescriptor(
            id = CapabilityIds.WORKSTATION_LOCAL_AI,
            domain = CapabilityDomain.WORKSTATION,
            title = "Local AI & Tool Orchestrator",
            provider = CapabilityProviderType.PUBLIC_SDK,
            status = CapabilityStatus.AVAILABLE,
            riskTier = RiskTier.R1,
            requiredApiLevel = 29,
            isOptional = false,
            isUserGrantable = false,
            detail = "M4 offline platform: registry=${if (registryFailed) "UNREADABLE" else "OK"}, models=${models.size}, gguf=$ggufCount, llamaCpp=${if (llamaReady) "READY" else "UNAVAILABLE"}, gpuOffloadBundled=${llamaBridge.isGpuOffloadBundled}, gpuOffloadRuntime=${llamaBridge.supportsGpuOffload}, llmBackend=${if (!llamaReady) "UNBUNDLED" else if (llamaBridge.isGpuOffloadActive()) "GPU(vulkan)" else "CPU"}, embeddings=$embMode, offlineOnly=${agentPolicyBroker.offlineOnly}, paused=${agentPolicyBroker.paused}.",
            // Honest, build-aware limitations: the previous text said GPU offload was "not yet bundled"
            // even while the export's own log line read backend=GPU(vulkan,gpuLayers=99).
            limitations = buildList {
                add(
                    when {
                        !llamaReady -> "llama.cpp v1.2.0 is not bundled in this build."
                        llamaBridge.isGpuOffloadActive() ->
                            "llama.cpp v1.2.0 with ggml-vulkan GPU offload active (opt-in, free-RAM gated, crash-latched)."
                        llamaBridge.isGpuOffloadBundled ->
                            "llama.cpp v1.2.0 bundled; GPU (ggml-vulkan) offload available but not active for the current model."
                        else -> "llama.cpp v1.2.0 CPU only in this build (no ggml-vulkan backend)."
                    },
                )
                add("NPU vendor SDK (QNN/LiteRT), OCR/VLM, ASR/TTS and Stable Diffusion image generation are not bundled.")
                add("Model weights are user-supplied; only app-private storage is read.")
            }.joinToString(" "),
            evidenceLevel = evidence,
            lastCheckedEpochMillis = SystemClock.nowEpochMillis(),
        )
    }

    override val capabilityBroker: CapabilityBroker = DefaultCapabilityBroker(
        probes = capabilityProbes.buildAll() + m2WorkstationProbes + listOf(m3ComputeBrokerProbe, m4LocalAiProbe) +
            buildFutureWorkstationProbes { SystemClock.nowEpochMillis() }
                .filterNot {
                    it.id == CapabilityIds.WORKSTATION_COMPUTE_BROKER ||
                        it.id == CapabilityIds.WORKSTATION_LOCAL_AI
                },
    )

    override val notificationHelper: AndroidNotificationHelper = AndroidNotificationHelper(appContext)

    override val taskScheduler: TaskScheduler = WorkManagerTaskScheduler(
        context = appContext,
        quotaBytesProvider = {
            val quotaMb = settingsRepository.settings.first().workspaceQuotaMb
            AppSettings.resolveQuotaBytes(quotaMb, workspaceRootPath.toFile().usableSpace)
        },
    )

    override val diagnosticExporter: AndroidDiagnosticExporter = AndroidDiagnosticExporter(appContext)
}

/**
 * File-backed [GpuLatchStore] living in `noBackupFilesDir`: never backed up, never synced, removed
 * on uninstall, and always writable inside the app sandbox.
 */
class FileGpuLatchStore(private val file: java.io.File) : GpuLatchStore {
    /** Append-only sidecar (`gpu_offload_latch.history`) so the marker stays a single atomic write. */
    private val historyFile = java.io.File(file.parentFile, "${file.nameWithoutExtension}.history")

    override fun readMarker(): String? = runCatching {
        if (file.isFile) file.readText().trim().ifBlank { null } else null
    }.getOrNull()

    override fun writeMarker(value: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(value)
        }
    }

    override fun clearMarker() {
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    override fun appendHistory(entry: String) {
        runCatching {
            val lines = (readHistory() + entry).takeLast(io.droidnux.core.ai.GpuOffloadGuard.MAX_HISTORY_ENTRIES)
            historyFile.parentFile?.mkdirs()
            historyFile.writeText(lines.joinToString("\n"))
        }
    }

    override fun readHistory(): List<String> = runCatching {
        if (historyFile.isFile) {
            historyFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
    }.getOrDefault(emptyList())
}

/** In-memory fallback used by the default interface implementation (tests, previews). */
class InMemoryGpuLatchStoreAdapter : GpuLatchStore {
    private var marker: String? = null

    override fun readMarker(): String? = marker

    override fun writeMarker(value: String) {
        marker = value
    }

    override fun clearMarker() {
        marker = null
    }
}
