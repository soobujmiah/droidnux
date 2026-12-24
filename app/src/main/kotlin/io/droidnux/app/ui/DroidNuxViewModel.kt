package io.droidnux.app.ui

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.droidnux.app.di.AppContainer
import io.droidnux.core.agent.AgentDecisionRecord
import io.droidnux.core.agent.AgentToolRequest
import io.droidnux.core.ai.InferenceAdapterDescriptor
import io.droidnux.core.ai.InferenceSessionManager
import io.droidnux.core.ai.InferenceSessionSnapshot
import io.droidnux.core.ai.ModelManifest
import io.droidnux.core.ai.ModelModality
import io.droidnux.core.ai.ScoredDocument
import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.DomainCapabilitySummary
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.diagnostics.DiagnosticAiPlatformSection
import io.droidnux.core.diagnostics.DiagnosticBackendSummary
import io.droidnux.core.diagnostics.DiagnosticBundleInput
import io.droidnux.core.diagnostics.DiagnosticExecutionSection
import io.droidnux.core.diagnostics.DiagnosticExportPreview
import io.droidnux.core.diagnostics.DiagnosticExportResult
import io.droidnux.core.diagnostics.DiagnosticHardwareRuntimeSection
import io.droidnux.core.diagnostics.QualificationCheckEntry
import io.droidnux.core.diagnostics.QualificationCheckItem
import io.droidnux.core.diagnostics.QualificationCheckStatus
import io.droidnux.core.diagnostics.QualificationChecklistCatalog
import io.droidnux.core.hardware.BackendKind
import io.droidnux.core.hardware.BackendPreference
import io.droidnux.core.hardware.ComputeExecutionRequest
import io.droidnux.core.hardware.ComputeOutput
import io.droidnux.core.hardware.ComputeReferenceKernels
import io.droidnux.core.hardware.ComputeWorkload
import io.droidnux.core.hardware.EvidenceTier
import io.droidnux.core.hardware.HardwareCapabilitySnapshot
import io.droidnux.core.hardware.RuntimeBenchmarkReport
import io.droidnux.core.hardware.RuntimeBenchmarkSuite
import io.droidnux.core.hardware.ThermalPolicyLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.droidnux.core.execution.ExecutionEngineDescriptor
import io.droidnux.core.execution.ManagedSessionSnapshot
import io.droidnux.core.execution.ProcessSignal
import io.droidnux.core.execution.ProcessSpec
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.execution.PtyDimensions
import io.droidnux.core.execution.RootfsManifest
import io.droidnux.core.lifecycle.TaskConstraintsSpec
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.SystemClock
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.model.nowIsoUtc
import io.droidnux.core.terminal.TerminalRenderedLine
import io.droidnux.core.workspace.SafGrantRecord
import io.droidnux.core.workspace.WorkspaceEntry
import io.droidnux.core.workspace.WorkspaceSnapshot
import io.droidnux.core.workspace.WorkspaceStorageClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ComputeTraceUi(
    val backendId: String,
    val backendKind: BackendKind,
    val providerUsed: String,
    val evidenceTier: EvidenceTier,
    val elapsedNanos: Long,
    val threadsUsed: Int,
    val verified: Boolean,
    val selectionReason: String?,
    val fallbackReason: String?,
    val rejectedCandidates: List<String>,
)

data class FilePreviewState(
    val relativePath: String,
    val content: String,
)

data class MainUiState(
    val isLoading: Boolean = true,
    val buildInfo: BuildInfo? = null,
    val deviceProfile: DeviceProfile? = null,
    val settings: AppSettings = AppSettings(),
    val workspaceSnapshot: WorkspaceSnapshot? = null,
    val selectedStorageClass: WorkspaceStorageClass = WorkspaceStorageClass.PROJECTS,
    val workspaceEntries: List<WorkspaceEntry> = emptyList(),
    val safGrants: List<SafGrantRecord> = emptyList(),
    val filePreview: FilePreviewState? = null,
    val capabilities: List<CapabilityDescriptor> = emptyList(),
    val capabilitySummaries: List<DomainCapabilitySummary> = emptyList(),
    val executionEngines: List<ExecutionEngineDescriptor> = emptyList(),
    val terminalSessions: List<ManagedSessionSnapshot> = emptyList(),
    val activeTerminalSessionId: String? = null,
    val installedRootfs: List<RootfsManifest> = emptyList(),
    val packageBackendName: String = "none",
    val ptyPageSizeBytes: Int = 4096,
    val hardwareSnapshot: HardwareCapabilitySnapshot? = null,
    val selectedBackendPreference: BackendPreference = BackendPreference.AUTO,
    val lastComputeTrace: ComputeTraceUi? = null,
    val lastBenchmarkReport: RuntimeBenchmarkReport? = null,
    val isRunningRuntimeTask: Boolean = false,
    val taskSnapshot: TaskSnapshot = TaskSnapshot(),
    val logEntries: List<LogEntry> = emptyList(),
    val logFilter: LogLevel? = null,
    val auditEvents: List<AuditEvent> = emptyList(),
    val exportPreview: DiagnosticExportPreview? = null,
    val lastExport: DiagnosticExportResult? = null,
    val checklistItems: List<QualificationCheckItem> = emptyList(),
    val maxSupportedRefreshRate: Int = 60,
    val registeredModels: List<ModelManifest> = emptyList(),
    val isImportingModel: Boolean = false,
    val effectiveQuotaBytes: Long = AppSettings.DEFAULT_WORKSPACE_QUOTA_MB * 1024L * 1024L,
    val inferenceAdapters: List<InferenceAdapterDescriptor> = emptyList(),
    val inferenceSessions: List<InferenceSessionSnapshot> = emptyList(),
    val lastRankedDocs: List<ScoredDocument> = emptyList(),
    val lastRankedModeLabel: String = "",
    val isRunningNeuralRerank: Boolean = false,
    val agentOfflineOnly: Boolean = true,
    val agentsPaused: Boolean = false,
    val agentDecisions: List<AgentDecisionRecord> = emptyList(),
    val llamaRuntimeAvailable: Boolean = false,
    val llamaGpuOffload: Boolean = false,
    val llamaRuntimeInfo: String = "unbundled",
    val loadedLlamaModelId: String? = null,
    val loadedLlamaModelName: String? = null,
    val loadedLlamaSummary: String = "",
    val isLoadingLlama: Boolean = false,
    val isGeneratingText: Boolean = false,
    val llamaOutputText: String = "",
    val llamaStatsSummary: String = "",
    val statusMessage: String? = null,
    val isErrorMessage: Boolean = false,
)

class DroidNuxViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(
            buildInfo = container.buildInfoProvider.getBuildInfo(),
            deviceProfile = container.deviceInfoProvider.captureProfile(),
            executionEngines = container.executionEngines.map { it.descriptor },
            packageBackendName = container.packageManagerBridge.backendName,
            ptyPageSizeBytes = container.ptyBridge.pageSizeBytes(),
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private var checklistEntries: List<QualificationCheckEntry> = container.loadQualificationChecklist()
    private val autoClosingSessionIds = mutableSetOf<String>()
    private var lastObservedExitCode: Int? = null
    private var llamaGenerationJob: kotlinx.coroutines.Job? = null

    private fun resolveEffectiveQuotaBytes(settings: AppSettings = _uiState.value.settings): Long =
        AppSettings.resolveQuotaBytes(
            quotaMb = settings.workspaceQuotaMb,
            partitionFreeBytes = container.workspaceRootPath.toFile().usableSpace,
        )

    init {
        viewModelScope.launch {
            container.processSupervisor.sessions.collect { sessions ->
                val cleanExits = sessions.filter {
                    it.state == ProcessState.EXITED &&
                        (it.exitCode ?: 0) == 0 &&
                        it.sessionId !in autoClosingSessionIds
                }
                if (cleanExits.isNotEmpty()) {
                    lastObservedExitCode = 0
                    cleanExits.forEach { exited ->
                        autoClosingSessionIds.add(exited.sessionId)
                        viewModelScope.launch {
                            container.processSupervisor.closeSession(exited.sessionId)
                            autoClosingSessionIds.remove(exited.sessionId)
                            refreshDiagnosticsAndAudit()
                        }
                    }
                }
                val visibleSessions = sessions.filterNot {
                    it.state == ProcessState.EXITED && (it.exitCode ?: 0) == 0
                }
                _uiState.update { state ->
                    val activeId = when {
                        state.activeTerminalSessionId != null && visibleSessions.any { it.sessionId == state.activeTerminalSessionId } -> state.activeTerminalSessionId
                        visibleSessions.isNotEmpty() -> visibleSessions.last().sessionId
                        else -> null
                    }
                    state.copy(
                        terminalSessions = visibleSessions,
                        activeTerminalSessionId = activeId,
                    )
                }
            }
        }
        refreshHardwareSnapshot()
        refreshAiPlatformState()
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.logStore.updateMaxEntries(settings.maxLogEntries)
                _uiState.update { it.copy(settings = settings) }
                refreshWorkspaceAndLists(settings)
            }
        }
        viewModelScope.launch {
            container.taskScheduler.observeIntegrityCheck().collect { snapshot ->
                _uiState.update { it.copy(taskSnapshot = snapshot) }
                if (snapshot.status.name == "SUCCEEDED" || snapshot.status.name == "FAILED") {
                    refreshWorkspaceAndLists(_uiState.value.settings)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            val device = container.deviceInfoProvider.captureProfile()
            val caps = container.capabilityBroker.inspectAll()
            val summaries = container.capabilityBroker.summarize()
            _uiState.update {
                it.copy(
                    deviceProfile = device,
                    capabilities = caps,
                    capabilitySummaries = summaries,
                    isLoading = false,
                )
            }
            refreshWorkspaceAndLists(_uiState.value.settings)
            refreshExecutionState()
            refreshDiagnosticsAndAudit()
        }
    }

    fun refreshExecutionState() {
        viewModelScope.launch {
            val rootfs = when (val list = container.rootfsStore.listInstalled()) {
                is AppResult.Success -> list.value
                is AppResult.Failure -> emptyList()
            }
            _uiState.update {
                it.copy(
                    executionEngines = container.executionEngines.map { engine -> engine.descriptor },
                    installedRootfs = rootfs,
                    packageBackendName = container.packageManagerBridge.backendName,
                    ptyPageSizeBytes = container.ptyBridge.pageSizeBytes(),
                )
            }
        }
    }

    fun startTerminalSession() {
        viewModelScope.launch {
            val title = "Shell ${_uiState.value.terminalSessions.size + 1}"
            val cwd = container.workspaceRootPath.resolve("projects")
            val env = withContext(Dispatchers.IO) {
                val base = linkedMapOf("PS1" to "$ ")
                // Android's /system/bin/sh (mksh) sources /system/etc/mkshrc which overwrites PS1.
                // Setting ENV runs our app-private rc file afterwards so the prompt stays clean "$ ".
                runCatching {
                    val rcFile = container.workspaceRootPath.resolve(".droidnux_mkshrc").toFile()
                    rcFile.parentFile?.mkdirs()
                    rcFile.writeText("PS1='\$ '\nexport PS1\n", Charsets.UTF_8)
                    base["ENV"] = rcFile.absolutePath
                }
                base.toMap()
            }
            when (
                val res = container.processSupervisor.startSession(
                    title = title,
                    executable = "/system/bin/sh",
                    args = listOf("-i"),
                    workingDirectory = cwd,
                    environment = env,
                    engineId = ProcessSpec.DEFAULT_L0_ENGINE_ID,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(activeTerminalSessionId = res.value) }
                    refreshDiagnosticsAndAudit()
                }
                is AppResult.Failure -> {
                    showBanner(res.error.message, isError = true)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
    }

    fun selectTerminalSession(sessionId: String) {
        viewModelScope.launch { container.processSupervisor.selectSession(sessionId) }
        _uiState.update { it.copy(activeTerminalSessionId = sessionId) }
    }

    fun closeTerminalSession(sessionId: String) {
        viewModelScope.launch {
            container.processSupervisor.closeSession(sessionId)
            refreshDiagnosticsAndAudit()
        }
    }

    fun stopAllTerminalSessions() {
        viewModelScope.launch {
            container.processSupervisor.stopAll(
                reason = ProcessState.TERMINATED_BY_LIFECYCLE,
                trigger = "user_stop_all",
            )
            showBanner("Stopped active sessions", isError = false)
            refreshDiagnosticsAndAudit()
        }
    }

    fun sendTerminalCommand(sessionId: String, command: String) {
        viewModelScope.launch {
            when (val res = container.processSupervisor.writeCommandLine(sessionId, command)) {
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
                is AppResult.Success -> Unit
            }
        }
    }

    fun sendTerminalRaw(sessionId: String, bytes: ByteArray) {
        viewModelScope.launch {
            container.processSupervisor.writeRawInput(sessionId, bytes)
        }
    }

    fun sendTerminalSignal(sessionId: String, signal: ProcessSignal) {
        viewModelScope.launch {
            container.processSupervisor.sendSignal(sessionId, signal)
            refreshDiagnosticsAndAudit()
        }
    }

    fun resizeTerminalSession(sessionId: String, dimensions: PtyDimensions) {
        viewModelScope.launch {
            container.processSupervisor.resizeSession(sessionId, dimensions)
        }
    }

    fun clearTerminalBuffer(sessionId: String) {
        viewModelScope.launch {
            container.processSupervisor.clearBuffer(sessionId)
        }
    }

    fun getTerminalRenderedLines(sessionId: String): List<TerminalRenderedLine> =
        container.processSupervisor.getTerminalBuffer(sessionId)?.renderedLines().orEmpty()

    fun verifyRootfs(rootfsId: String) {
        viewModelScope.launch {
            when (val res = container.rootfsStore.verify(rootfsId)) {
                is AppResult.Success -> {
                    val m = res.value
                    showBanner(
                        "Rootfs ${m.id}: ${m.status.name} (${m.fileCount} files)",
                        isError = m.status.name != "READY",
                    )
                    refreshExecutionState()
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun removeRootfs(rootfsId: String) {
        viewModelScope.launch {
            when (val res = container.rootfsStore.remove(rootfsId)) {
                is AppResult.Success -> {
                    showBanner("Removed rootfs $rootfsId", isError = false)
                    refreshExecutionState()
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun saveTextExportToSaf(label: String, content: String, uri: Uri) {
        viewModelScope.launch {
            when (val res = container.diagnosticExporter.writeTextToSafUri(content, uri)) {
                is AppResult.Success -> showBanner("Saved $label", isError = false)
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    private suspend fun refreshWorkspaceAndLists(settings: AppSettings) {
        val quotaBytes = resolveEffectiveQuotaBytes(settings)
        container.workspaceRepository.reconcileSafGrants { uri ->
            container.safDocumentAdapter.isUriPermissionPersisted(uri)
        }
        val snapshot = when (val s = container.workspaceRepository.snapshot(quotaBytes)) {
            is AppResult.Success -> s.value
            is AppResult.Failure -> null
        }
        val selected = _uiState.value.selectedStorageClass
        val entries = when (val list = container.workspaceRepository.listEntries(selected)) {
            is AppResult.Success -> list.value
            is AppResult.Failure -> emptyList()
        }
        val grants = when (val g = container.workspaceRepository.listSafGrants()) {
            is AppResult.Success -> g.value
            is AppResult.Failure -> emptyList()
        }
        _uiState.update {
            it.copy(
                workspaceSnapshot = snapshot,
                workspaceEntries = entries,
                safGrants = grants,
                effectiveQuotaBytes = quotaBytes,
            )
        }
    }

    private fun refreshDiagnosticsAndAudit() {
        val state = _uiState.value
        val filter = state.logFilter
        val allLogs = container.logStore.snapshot(LogLevel.DEBUG)
        val logs = if (filter == null) {
            allLogs.reversed()
        } else {
            container.logStore.snapshot(filter).reversed()
        }
        val hrHintSection = state.hardwareSnapshot?.let { snap ->
            DiagnosticHardwareRuntimeSection(
                cpuAbi = snap.cpu.primaryAbi,
                cpuCores = snap.cpu.onlineCores,
                cpuSimd = snap.cpu.simdLabel,
                cpuNativeKernelLoaded = snap.cpu.nativeKernelLoaded,
                glesVersion = snap.graphicsApi.glesVersion,
                glesRenderer = snap.graphicsApi.glesRenderer,
                vulkanLoaderPresent = snap.vulkan.loaderPresent,
                vulkanApiVersion = snap.vulkan.apiVersion,
                vulkanDeviceName = snap.vulkan.deviceName,
                vulkanGraphicsQueue = snap.vulkan.graphicsQueueSupported,
                vulkanComputeQueue = snap.vulkan.computeQueueSupported,
                npuHintDetected = snap.npu.hardwareHintDetected,
                npuStatus = "UNAVAILABLE",
                nnapiDefaultExcluded = true,
                lastSelectionReason = state.lastComputeTrace?.selectionReason,
                lastFallbackReason = state.lastComputeTrace?.fallbackReason,
                lastGpuError = container.vulkanComputeBackend.lastError,
                thermalLevel = snap.thermalLevel.name,
                benchmarkSummary = formatBenchmarkSummary(state.lastBenchmarkReport),
            )
        }
        val hints = QualificationChecklistCatalog.evaluateHints(allLogs, hrHintSection)
        val mergedChecklist = QualificationChecklistCatalog.merge(checklistEntries, hints)
        _uiState.update {
            it.copy(
                logEntries = logs,
                auditEvents = container.auditLogStore.recent(100),
                checklistItems = mergedChecklist,
            )
        }
    }

    fun selectStorageClass(storageClass: WorkspaceStorageClass) {
        _uiState.update { it.copy(selectedStorageClass = storageClass) }
        viewModelScope.launch {
            refreshWorkspaceAndLists(_uiState.value.settings)
        }
    }

    fun createWorkspaceNote(rawName: String, content: String) {
        val trimmed = rawName.trim()
        val safeRelative = "${_uiState.value.selectedStorageClass.directoryName}/$trimmed"
        val quotaBytes = resolveEffectiveQuotaBytes()
        viewModelScope.launch {
            when (val result = container.workspaceRepository.writeTextAtomic(safeRelative, content, quotaBytes)) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "workspace", "Saved ${result.value.relativePath} (${result.value.sizeBytes} B)")
                    container.auditLogStore.record(
                        actor = "owner",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "write_file",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = result.value.relativePath,
                    )
                    showBanner("Saved ${result.value.name}", isError = false)
                    refreshWorkspaceAndLists(_uiState.value.settings)
                    refreshDiagnosticsAndAudit()
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.WARN, "workspace", result.error.message, result.error.code.name)
                    showBanner(result.error.message, isError = true)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
    }

    fun openFilePreview(entry: WorkspaceEntry) {
        if (entry.isDirectory) return
        viewModelScope.launch {
            when (val res = container.workspaceRepository.readText(entry.relativePath)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(filePreview = FilePreviewState(entry.relativePath, res.value))
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun closeFilePreview() {
        _uiState.update { it.copy(filePreview = null) }
    }

    fun deleteWorkspaceEntry(entry: WorkspaceEntry) {
        viewModelScope.launch {
            when (val res = container.workspaceRepository.deleteEntry(entry.relativePath)) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "workspace", "Deleted ${entry.relativePath}")
                    container.auditLogStore.record(
                        actor = "owner",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "delete_file",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = entry.relativePath,
                    )
                    showBanner("Deleted ${entry.name}", isError = false)
                    refreshWorkspaceAndLists(_uiState.value.settings)
                    refreshDiagnosticsAndAudit()
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.WARN, "workspace", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
    }

    fun clearCacheAndEphemeral() {
        viewModelScope.launch {
            when (val res = container.workspaceRepository.clearCacheAndEphemeral()) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "workspace", "Cleared cache & ephemeral (${res.value} B)")
                    showBanner("Cleared ${res.value} bytes", isError = false)
                    refreshWorkspaceAndLists(_uiState.value.settings)
                    refreshDiagnosticsAndAudit()
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun importSafDocument(uri: Uri) {
        val quotaBytes = resolveEffectiveQuotaBytes()
        viewModelScope.launch {
            when (val res = container.safDocumentAdapter.importSelectedDocument(uri, quotaBytes)) {
                is AppResult.Success -> {
                    val (grant, entry) = res.value
                    container.logStore.append(LogLevel.INFO, "saf", "Imported ${entry.name} (${entry.sizeBytes} B)")
                    container.auditLogStore.record(
                        actor = "owner",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_SAF_DOCUMENTS,
                        action = "import_document",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = grant.displayName,
                    )
                    showBanner("Imported ${entry.name}", isError = false)
                    refreshWorkspaceAndLists(_uiState.value.settings)
                    refreshDiagnosticsAndAudit()
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.WARN, "saf", res.error.message, res.error.code.name)
                    container.auditLogStore.record(
                        actor = "owner",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_SAF_DOCUMENTS,
                        action = "import_document",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.FAILED,
                        errorCode = res.error.code.name,
                        detail = res.error.message,
                    )
                    showBanner(res.error.message, isError = true)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
    }

    fun revokeSafGrant(record: SafGrantRecord) {
        viewModelScope.launch {
            container.safDocumentAdapter.releaseAndRevokeGrant(record)
            container.auditLogStore.record(
                actor = "owner",
                domain = CapabilityDomain.ANDROID_NATIVE,
                capabilityId = CapabilityIds.ANDROID_SAF_DOCUMENTS,
                action = "revoke_grant",
                riskTier = RiskTier.R1,
                outcome = AuditOutcome.REVOKED,
                detail = record.displayName,
            )
            container.logStore.append(LogLevel.INFO, "saf", "Revoked SAF grant ${record.displayName}")
            showBanner("Revoked grant for ${record.displayName}", isError = false)
            refreshWorkspaceAndLists(_uiState.value.settings)
            refreshDiagnosticsAndAudit()
        }
    }

    fun runIntegrityCheck() {
        viewModelScope.launch {
            val notify = _uiState.value.settings.taskNotificationsEnabled
            when (
                val res = container.taskScheduler.enqueueIntegrityCheck(
                    constraints = TaskConstraintsSpec(requiresBatteryNotLow = false, requiresStorageNotLow = true),
                    notifyOnComplete = notify,
                )
            ) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "lifecycle", "Enqueued integrity check id=${res.value}")
                    showBanner("Integrity check scheduled", isError = false)
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.ERROR, "lifecycle", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                }
            }
            refreshDiagnosticsAndAudit()
        }
    }

    fun cancelIntegrityCheck() {
        viewModelScope.launch {
            when (val res = container.taskScheduler.cancelIntegrityCheck()) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "lifecycle", "Cancelled integrity check")
                    showBanner("Cancellation requested", isError = false)
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
            refreshDiagnosticsAndAudit()
        }
    }

    fun recordNotificationPermissionResult(granted: Boolean) {
        container.auditLogStore.record(
            actor = "owner",
            domain = CapabilityDomain.ANDROID_NATIVE,
            capabilityId = CapabilityIds.ANDROID_NOTIFICATIONS,
            action = "request_permission",
            riskTier = RiskTier.R0,
            outcome = if (granted) AuditOutcome.ALLOWED else AuditOutcome.DENIED,
            detail = if (granted) "POST_NOTIFICATIONS granted" else "POST_NOTIFICATIONS denied",
        )
        container.logStore.append(
            if (granted) LogLevel.INFO else LogLevel.WARN,
            "permissions",
            "Notification permission result granted=$granted",
        )
        viewModelScope.launch {
            if (granted) {
                container.settingsRepository.updateTaskNotificationsEnabled(true)
            }
            refreshAll()
        }
    }

    fun setLogFilter(level: LogLevel?) {
        _uiState.update { it.copy(logFilter = level) }
        refreshDiagnosticsAndAudit()
    }

    fun clearLogs() {
        container.logStore.clear()
        refreshDiagnosticsAndAudit()
        showBanner("Logs cleared", isError = false)
    }

    fun clearAuditLog() {
        container.auditLogStore.clear()
        refreshDiagnosticsAndAudit()
        showBanner("Audit log cleared", isError = false)
    }

    fun prepareDiagnosticPreview() {
        viewModelScope.launch {
            val input = buildDiagnosticInput()
            val preview = container.diagnosticExporter.preview(input)
            _uiState.update { it.copy(exportPreview = preview) }
        }
    }

    fun dismissDiagnosticPreview() {
        _uiState.update { it.copy(exportPreview = null) }
    }

    fun generateDiagnosticExport(onReady: (DiagnosticExportResult) -> Unit = {}) {
        viewModelScope.launch {
            val input = buildDiagnosticInput()
            when (val res = container.diagnosticExporter.exportToAppPrivateZip(input)) {
                is AppResult.Success -> {
                    val result = res.value
                    container.auditLogStore.record(
                        actor = "owner",
                        domain = CapabilityDomain.ANDROID_NATIVE,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "export_diagnostics",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = "file=${result.fileName}; bytes=${result.byteSize}",
                    )
                    container.logStore.append(LogLevel.INFO, "diagnostics", "Generated export ${result.fileName} (${result.byteSize} B)")
                    _uiState.update { it.copy(lastExport = result, exportPreview = null) }
                    refreshDiagnosticsAndAudit()
                    showBanner("Diagnostic ZIP ready", isError = false)
                    onReady(result)
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.ERROR, "diagnostics", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                    refreshDiagnosticsAndAudit()
                }
            }
        }
    }

    fun saveExportToSaf(uri: Uri) {
        val export = _uiState.value.lastExport ?: return
        viewModelScope.launch {
            when (val res = container.diagnosticExporter.copyExportToSafUri(export.outputPath, uri)) {
                is AppResult.Success -> showBanner("Saved ${export.fileName}", isError = false)
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun buildShareIntent(chooserTitle: String) =
        _uiState.value.lastExport?.let { container.diagnosticExporter.buildShareIntent(it, chooserTitle) }

    fun updateChecklistItem(
        id: String,
        status: QualificationCheckStatus,
        note: String? = null,
    ) {
        val current = checklistEntries.associateBy { it.id }.toMutableMap()
        val prev = current[id]
        val next = QualificationChecklistCatalog.sanitizeEntry(
            QualificationCheckEntry(
                id = id,
                status = status,
                note = note ?: prev?.note.orEmpty(),
                updatedAtIso = SystemClock.nowIsoUtc(),
            ),
        )
        current[id] = next
        checklistEntries = current.values.toList()
        container.saveQualificationChecklist(checklistEntries)
        container.logStore.append(
            LogLevel.INFO,
            "checklist",
            "Updated $id status=${status.name}${if (next.note.isNotBlank()) " (note saved)" else ""}",
        )
        refreshDiagnosticsAndAudit()
    }

    fun resetChecklist() {
        checklistEntries = emptyList()
        container.saveQualificationChecklist(emptyList())
        refreshDiagnosticsAndAudit()
        showBanner("Checklist reset", isError = false)
    }

    private fun refreshChecklist() {
        refreshDiagnosticsAndAudit()
    }

    fun copyFullDiagnosticReport(onCopy: (String) -> Unit) {
        viewModelScope.launch {
            val input = buildDiagnosticInput()
            when (val res = withContext(Dispatchers.Default) {
                container.diagnosticExporter.buildFullAgentReport(input, maxBytes = CLIPBOARD_SAFE_MAX_BYTES)
            }) {
                is AppResult.Success -> {
                    val report = res.value
                    onCopy(report.text)
                    val kb = (report.byteSize + 1023) / 1024
                    val msg = if (report.omittedLogCount > 0) {
                        "Copied full report (${kb} KB, ${report.includedLogCount}/${report.totalLogCount} logs; save .txt for all)"
                    } else {
                        "Copied full report (${kb} KB, ${report.includedLogCount} logs, checklist + JSON)"
                    }
                    showBanner(msg, isError = false)
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun saveFullDiagnosticReportToUri(uri: Uri) {
        viewModelScope.launch {
            val input = buildDiagnosticInput()
            when (val res = withContext(Dispatchers.Default) {
                container.diagnosticExporter.buildFullAgentReport(input, maxBytes = null)
            }) {
                is AppResult.Success -> {
                    when (val write = container.diagnosticExporter.writeTextToSafUri(res.value.text, uri)) {
                        is AppResult.Success -> showBanner("Saved full report (${res.value.totalLogCount} logs)", isError = false)
                        is AppResult.Failure -> showBanner(write.error.message, isError = true)
                    }
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun dismissOnboarding() {
        viewModelScope.launch { container.settingsRepository.markOnboardingCompleted() }
    }

    fun resetOnboarding() {
        viewModelScope.launch { container.settingsRepository.resetOnboarding() }
    }

    fun updateTheme(mode: ThemeMode) {
        viewModelScope.launch { container.settingsRepository.updateThemeMode(mode) }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.updateDynamicColorEnabled(enabled) }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.settingsRepository.updateLanguage(language)
            val locales = if (language.tag.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language.tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun updateQuotaMb(quotaMb: Long) {
        viewModelScope.launch {
            when (val res = container.settingsRepository.updateWorkspaceQuotaMb(quotaMb)) {
                is AppResult.Success -> {
                    val label = if (quotaMb == AppSettings.UNLIMITED_WORKSPACE_QUOTA_MB) {
                        "Auto (device free space)"
                    } else {
                        "$quotaMb MiB"
                    }
                    showBanner("Quota set to $label", isError = false)
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun updateMaxLogEntries(maxEntries: Int) {
        viewModelScope.launch {
            when (val res = container.settingsRepository.updateMaxLogEntries(maxEntries)) {
                is AppResult.Success -> showBanner("Log cap set to $maxEntries", isError = false)
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun updateTaskNotifications(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.updateTaskNotificationsEnabled(enabled) }
    }

    fun setMaxSupportedRefreshRate(maxHz: Int) {
        val clamped = maxHz.coerceIn(60, AppSettings.MAX_MANUAL_FPS)
        _uiState.update { it.copy(maxSupportedRefreshRate = clamped) }
    }

    fun updateTargetFps(fps: Int) {
        val clamped = if (fps <= 0) {
            0
        } else {
            fps.coerceIn(AppSettings.MIN_MANUAL_FPS, _uiState.value.maxSupportedRefreshRate)
        }
        viewModelScope.launch {
            when (val res = container.settingsRepository.updateTargetFps(clamped)) {
                is AppResult.Success -> {
                    val label = if (clamped == 0) "Auto" else "$clamped Hz"
                    showBanner("Display target set to $label", isError = false)
                }
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun updateTerminalKeyLayout(rowCount: Int, sizeLevel: Int, extraKeys: List<String>) {
        viewModelScope.launch {
            when (val res = container.settingsRepository.updateTerminalKeyLayout(rowCount, sizeLevel, extraKeys)) {
                is AppResult.Success -> showBanner("Terminal keys updated", isError = false)
                is AppResult.Failure -> showBanner(res.error.message, isError = true)
            }
        }
    }

    fun clearBannerMessage() {
        _uiState.update { it.copy(statusMessage = null, isErrorMessage = false) }
    }

    fun refreshHardwareSnapshot() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.Default) {
                val captured = container.hardwareDiscovery.captureSnapshot(
                    cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
                    gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
                    gpuComputeError = container.vulkanComputeBackend.lastError,
                )
                container.vulkanComputeBackend.syncDiscovery(captured.vulkan)
                captured
            }
            _uiState.update { it.copy(hardwareSnapshot = snap) }
            refreshChecklist()
            container.logStore.append(
                LogLevel.INFO,
                "runtime",
                "Hardware snapshot: cpu=${snap.cpu.simdLabel} vkGfx=${snap.vulkan.graphicsQueueSupported} vkCompute=${snap.vulkan.computeQueueSupported} npuHint=${snap.npu.hardwareHintDetected}",
            )
        }
    }

    fun setBackendPreference(preference: BackendPreference) {
        _uiState.update { it.copy(selectedBackendPreference = preference) }
    }

    fun runComputeVerification() {
        if (_uiState.value.isRunningRuntimeTask) return
        _uiState.update { it.copy(isRunningRuntimeTask = true) }
        viewModelScope.launch {
            val pref = _uiState.value.selectedBackendPreference
            val snapBefore = _uiState.value.hardwareSnapshot ?: withContext(Dispatchers.Default) {
                container.hardwareDiscovery.captureSnapshot(
                    cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
                    gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
                    gpuComputeError = container.vulkanComputeBackend.lastError,
                )
            }
            val execResult = withContext(Dispatchers.Default) {
                val input = ComputeReferenceKernels.deterministicIntInput(4096)
                val expected = (ComputeReferenceKernels.vecTransformI32(input) as AppResult.Success).value
                val res = container.runtimeBroker.execute(
                    ComputeExecutionRequest(
                        workload = ComputeWorkload.VecTransformI32(input),
                        preference = pref,
                        thermalLevel = snapBefore.thermalLevel,
                        maxMemoryBytes = snapBefore.memory.maxComputeBufferBytes,
                    ),
                )
                res to expected
            }
            val (res, expected) = execResult
            when (res) {
                is AppResult.Success -> {
                    val out = res.value
                    val vecOut = out.output as? ComputeOutput.IntVector
                    val verified = vecOut != null && vecOut.data.contentEquals(expected)
                    val trace = ComputeTraceUi(
                        backendId = out.backendId,
                        backendKind = out.backendKind,
                        providerUsed = out.providerUsed,
                        evidenceTier = out.evidenceTier,
                        elapsedNanos = out.elapsedNanos,
                        threadsUsed = out.threadsUsed,
                        verified = verified,
                        selectionReason = out.selection?.reason,
                        fallbackReason = out.fallback?.let { "${it.fromBackendId} -> ${it.toBackendId} (${it.errorCode.name}): ${it.reason}" },
                        rejectedCandidates = out.selection?.rejectedCandidates.orEmpty(),
                    )
                    val snapAfter = withContext(Dispatchers.Default) {
                        container.hardwareDiscovery.captureSnapshot(
                            cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
                            gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
                            gpuComputeError = container.vulkanComputeBackend.lastError,
                        )
                    }
                    val freshCaps = container.capabilityBroker.inspectAll()
                    val freshSummaries = container.capabilityBroker.summarize()
                    _uiState.update {
                        it.copy(
                            hardwareSnapshot = snapAfter,
                            capabilities = freshCaps,
                            capabilitySummaries = freshSummaries,
                            lastComputeTrace = trace,
                            isRunningRuntimeTask = false,
                        )
                    }
                    container.logStore.append(
                        LogLevel.INFO,
                        "runtime",
                        "Verified compute backend=${out.backendId} tier=${out.evidenceTier.name} ok=$verified fallback=${out.fallback?.fromBackendId ?: "none"}",
                    )
                    container.auditLogStore.record(
                        actor = "runtime-broker",
                        domain = CapabilityDomain.WORKSTATION,
                        capabilityId = CapabilityIds.WORKSTATION_COMPUTE_BROKER,
                        action = "VERIFY_COMPUTE",
                        riskTier = RiskTier.R1,
                        outcome = if (verified) AuditOutcome.SUCCEEDED else AuditOutcome.FAILED,
                        detail = "backend=${out.backendId}; tier=${out.evidenceTier.name}; fallback=${out.fallback?.errorCode?.name ?: "none"}",
                    )
                    showBanner(
                        "Compute verified on ${out.backendId} (${out.evidenceTier.name})" +
                            (if (out.fallback != null) " [fallback]" else ""),
                        isError = !verified,
                    )
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(isRunningRuntimeTask = false) }
                    showBanner(res.error.message, isError = true)
                }
            }
        }
    }

    fun runRuntimeBenchmarks() {
        if (_uiState.value.isRunningRuntimeTask) return
        _uiState.update { it.copy(isRunningRuntimeTask = true) }
        viewModelScope.launch {
            val state = _uiState.value
            val build = state.buildInfo ?: container.buildInfoProvider.getBuildInfo()
            val pref = state.selectedBackendPreference
            val report = withContext(Dispatchers.Default) {
                val suite = RuntimeBenchmarkSuite(
                    broker = container.runtimeBroker,
                    clock = io.droidnux.core.model.SystemClock,
                )
                suite.runStandardSuite(
                    buildInfo = build,
                    deviceModel = "${state.deviceProfile?.manufacturer.orEmpty()} ${state.deviceProfile?.model.orEmpty()}".trim().ifEmpty { "Unknown" },
                    androidApi = state.deviceProfile?.androidApi ?: 0,
                    thermalBeforeProvider = { ThermalPolicyLevel.fromPlatformLabel(container.deviceInfoProvider.captureProfile().thermalStatus) },
                    thermalAfterProvider = { ThermalPolicyLevel.fromPlatformLabel(container.deviceInfoProvider.captureProfile().thermalStatus) },
                    preference = pref,
                    maxMemoryBytes = state.hardwareSnapshot?.memory?.maxComputeBufferBytes
                        ?: ComputeExecutionRequest.DEFAULT_MAX_MEMORY_BYTES,
                )
            }
            if (report.stabilityPassed) {
                container.cpuComputeBackend.markSustainedStabilityPassed()
            }
            val snapAfter = withContext(Dispatchers.Default) {
                container.hardwareDiscovery.captureSnapshot(
                    cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
                    gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
                    gpuComputeError = container.vulkanComputeBackend.lastError,
                )
            }
            val freshCaps = container.capabilityBroker.inspectAll()
            val freshSummaries = container.capabilityBroker.summarize()
            _uiState.update {
                it.copy(
                    hardwareSnapshot = snapAfter,
                    capabilities = freshCaps,
                    capabilitySummaries = freshSummaries,
                    lastBenchmarkReport = report,
                    isRunningRuntimeTask = false,
                )
            }
            container.logStore.append(
                LogLevel.INFO,
                "runtime",
                "Benchmarks completed: stability=${report.stabilityPassed} cancel=${report.cancellationLatencyOk} workloads=${report.workloads.size}",
            )
            showBanner(
                "Benchmarks complete: stability=${if (report.stabilityPassed) "PASS" else "FAIL"}",
                isError = !report.stabilityPassed,
            )
        }
    }

    private fun showBanner(message: String, isError: Boolean) {
        _uiState.update { it.copy(statusMessage = message, isErrorMessage = isError) }
    }

    private suspend fun buildDiagnosticInput(): DiagnosticBundleInput {
        val state = _uiState.value
        val build = state.buildInfo ?: container.buildInfoProvider.getBuildInfo()
        val device = container.deviceInfoProvider.captureProfile()
        val activeSessions = state.terminalSessions.count { it.state == ProcessState.RUNNING }
        val lastFinished = state.terminalSessions.lastOrNull { it.finishedAtEpochMillis != null }
        val lastElapsed = lastFinished?.let {
            ((it.finishedAtEpochMillis ?: it.startedAtEpochMillis) - it.startedAtEpochMillis).coerceAtLeast(0L)
        }
        val l0 = state.executionEngines.firstOrNull { it.id == ProcessSpec.DEFAULT_L0_ENGINE_ID }
        // Re-inspect capabilities at export time so capabilities.json matches live manifest.json backend evidence.
        val freshCaps = container.capabilityBroker.inspectAll()
        val allLogs = container.logStore.snapshot(LogLevel.DEBUG)
        val hardwareSection = buildHardwareRuntimeSection()
        val hints = QualificationChecklistCatalog.evaluateHints(allLogs, hardwareSection)
        val checklistItems = QualificationChecklistCatalog.merge(checklistEntries, hints)
        return DiagnosticBundleInput(
            buildInfo = build,
            deviceProfile = device,
            capabilities = freshCaps,
            workspaceSnapshot = state.workspaceSnapshot,
            taskSnapshot = state.taskSnapshot,
            logs = allLogs,
            redactionRulesApplied = container.logStore.appliedRedactionRules(),
            execution = DiagnosticExecutionSection(
                engineId = l0?.id ?: ProcessSpec.DEFAULT_L0_ENGINE_ID,
                engineTier = l0?.tier?.name ?: "L0_BIONIC",
                isolationLevel = l0?.isolationLevel?.name ?: "APP_SANDBOX_ONLY",
                engineAvailable = l0?.availability?.name == "AVAILABLE",
                pageSizeBytes = state.ptyPageSizeBytes,
                activeSessions = activeSessions,
                totalSessionsTracked = state.terminalSessions.size,
                installedRootfsCount = state.installedRootfs.size,
                lastExitCode = lastFinished?.exitCode ?: lastObservedExitCode,
                lastElapsedMs = lastElapsed,
                engineCommit = l0?.pinnedCommit ?: "builtin-m2",
                rootfsSha256 = state.installedRootfs.firstOrNull()?.archiveSha256,
                seccompFailures = 0,
                spikeStatus = "PENDING_DEVICE_SPIKE (zproot MIT 12de5d196953 vs PRoot GPL-2.0 v5.5.0)",
            ),
            hardwareRuntime = hardwareSection,
            aiPlatform = buildAiPlatformSection(),
            checklistItems = checklistItems,
            auditEvents = container.auditLogStore.recent(50),
        )
    }

    private fun buildHardwareRuntimeSection(): DiagnosticHardwareRuntimeSection {
        val state = _uiState.value
        val snap = state.hardwareSnapshot ?: container.hardwareDiscovery.captureSnapshot(
            cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
            gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
            gpuComputeError = container.vulkanComputeBackend.lastError,
        ).also { container.vulkanComputeBackend.syncDiscovery(it.vulkan) }
        val trace = state.lastComputeTrace
        val bench = state.lastBenchmarkReport
        return DiagnosticHardwareRuntimeSection(
            cpuAbi = snap.cpu.primaryAbi,
            cpuCores = snap.cpu.onlineCores,
            cpuSimd = snap.cpu.simdLabel,
            cpuNativeKernelLoaded = snap.cpu.nativeKernelLoaded,
            glesVersion = snap.graphicsApi.glesVersion,
            glesRenderer = snap.graphicsApi.glesRenderer,
            vulkanLoaderPresent = snap.vulkan.loaderPresent,
            vulkanApiVersion = snap.vulkan.apiVersion,
            vulkanDeviceName = snap.vulkan.deviceName,
            vulkanGraphicsQueue = snap.vulkan.graphicsQueueSupported,
            vulkanComputeQueue = snap.vulkan.computeQueueSupported,
            npuHintDetected = snap.npu.hardwareHintDetected,
            npuStatus = "UNAVAILABLE",
            nnapiDefaultExcluded = true,
            lastSelectionReason = trace?.selectionReason,
            lastFallbackReason = trace?.fallbackReason,
            lastGpuError = container.vulkanComputeBackend.lastError,
            thermalLevel = snap.thermalLevel.name,
            backends = container.runtimeBroker.allDescriptors().map { b ->
                DiagnosticBackendSummary(
                    id = b.id,
                    kind = b.kind.name,
                    available = b.available,
                    evidenceTier = b.evidenceTier.name,
                    provider = b.providerLabel,
                    detail = b.detail,
                )
            },
            benchmarkSummary = formatBenchmarkSummary(bench),
        )
    }

    fun runSyntheticGpuFallbackDrill() {
        if (_uiState.value.isRunningRuntimeTask) return
        _uiState.update { it.copy(isRunningRuntimeTask = true) }
        viewModelScope.launch {
            val snapBefore = _uiState.value.hardwareSnapshot ?: withContext(Dispatchers.Default) {
                container.hardwareDiscovery.captureSnapshot(
                    cpuEvidenceTier = container.cpuComputeBackend.descriptor().evidenceTier,
                    gpuComputeEvidenceTier = container.vulkanComputeBackend.descriptor().evidenceTier,
                    gpuComputeError = container.vulkanComputeBackend.lastError,
                )
            }
            val resultPair = withContext(Dispatchers.Default) {
                val input = ComputeReferenceKernels.deterministicIntInput(4096)
                val expected = (ComputeReferenceKernels.vecTransformI32(input) as AppResult.Success).value
                val res = container.runtimeBroker.executeWithSyntheticGpuFault(
                    ComputeExecutionRequest(
                        workload = ComputeWorkload.VecTransformI32(input),
                        preference = BackendPreference.PREFER_GPU,
                        thermalLevel = snapBefore.thermalLevel,
                        maxMemoryBytes = snapBefore.memory.maxComputeBufferBytes,
                    ),
                )
                res to expected
            }
            val (res, expected) = resultPair
            when (res) {
                is AppResult.Success -> {
                    val out = res.value
                    val vecOut = out.output as? ComputeOutput.IntVector
                    val verified = vecOut != null && vecOut.data.contentEquals(expected)
                    val fbText = out.fallback?.let { "${it.fromBackendId} -> ${it.toBackendId} (${it.errorCode.name}): ${it.reason}" }
                    _uiState.update {
                        it.copy(
                            lastComputeTrace = ComputeTraceUi(
                                backendId = out.backendId,
                                backendKind = out.backendKind,
                                providerUsed = out.providerUsed,
                                evidenceTier = out.evidenceTier,
                                elapsedNanos = out.elapsedNanos,
                                threadsUsed = out.threadsUsed,
                                verified = verified,
                                selectionReason = out.selection?.reason,
                                fallbackReason = fbText,
                                rejectedCandidates = out.selection?.rejectedCandidates.orEmpty(),
                            ),
                            isRunningRuntimeTask = false,
                        )
                    }
                    container.logStore.append(
                        LogLevel.INFO,
                        "runtime",
                        "Synthetic GPU fallback drill ok=$verified fallback=${fbText ?: "none"}",
                    )
                    refreshChecklist()
                    showBanner(
                        "Synthetic fallback drill: ${if (verified) "PASS" else "FAIL"} (${out.backendId})",
                        isError = !verified,
                    )
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(isRunningRuntimeTask = false) }
                    showBanner(res.error.message, isError = true)
                }
            }
        }
    }

    fun refreshAiPlatformState() {
        viewModelScope.launch {
            val models = withContext(Dispatchers.IO) { container.modelRegistryStore.listModels() }
            val hasGguf = models.any { it.ggufHeader != null }
            val llamaAvail = container.llamaBridge.isAvailable
            val llamaGpu = container.llamaBridge.supportsGpuOffload
            val llamaInfo = container.llamaBridge.systemInfo()
            val quotaBytes = withContext(Dispatchers.IO) { resolveEffectiveQuotaBytes() }
            _uiState.update {
                it.copy(
                    registeredModels = models,
                    effectiveQuotaBytes = quotaBytes,
                    llamaRuntimeAvailable = llamaAvail,
                    llamaGpuOffload = llamaGpu,
                    llamaRuntimeInfo = llamaInfo,
                    inferenceAdapters = container.inferenceSessionManager.adapterDescriptors(
                        hasGgufInspected = hasGguf,
                        textRuntimeAvailable = llamaAvail,
                        textRuntimeLabel = if (llamaAvail) "llama.cpp v1.2.0 (CPU)" else "unbundled (llama.cpp not included)",
                        textGpuOffload = llamaGpu,
                    ),
                    inferenceSessions = container.inferenceSessionManager.listSessions(),
                    agentOfflineOnly = container.agentPolicyBroker.offlineOnly,
                    agentsPaused = container.agentPolicyBroker.paused,
                    agentDecisions = container.agentPolicyBroker.history(),
                )
            }
        }
    }

    fun loadModelIntoLlama(modelId: String) {
        if (_uiState.value.isLoadingLlama || _uiState.value.isGeneratingText) return
        viewModelScope.launch {
            val model = withContext(Dispatchers.IO) {
                container.modelRegistryStore.listModels().firstOrNull { it.id == modelId }
            }
            val blobPath = withContext(Dispatchers.IO) { container.modelRegistryStore.getBlobPath(modelId) }
            if (model == null || blobPath == null) {
                showBanner("Model blob not found in private storage.", isError = true)
                return@launch
            }
            if (!container.llamaBridge.isAvailable) {
                showBanner("llama.cpp native engine is not available in this build.", isError = true)
                return@launch
            }
            val thermal = ThermalPolicyLevel.fromPlatformLabel(
                _uiState.value.deviceProfile?.thermalStatus ?: "UNKNOWN",
            )
            if (thermal == ThermalPolicyLevel.CRITICAL || thermal == ThermalPolicyLevel.EMERGENCY) {
                showBanner("Model load deferred due to device thermal state (${thermal.name}).", isError = true)
                return@launch
            }
            _uiState.update { it.copy(isLoadingLlama = true, llamaStatsSummary = "Loading ${model.displayName}…") }
            val startMs = System.nanoTime() / 1_000_000L
            val res = withContext(Dispatchers.IO) {
                container.llamaBridge.loadModel(modelPath = blobPath, contextSize = 2048)
            }
            val elapsedMs = ((System.nanoTime() / 1_000_000L) - startMs).coerceAtLeast(1L)
            if (res.ok) {
                container.logStore.append(
                    LogLevel.INFO,
                    "ai-llm",
                    "Loaded model=${model.fileName} elapsed=${elapsedMs}ms ${res.summary}",
                )
                container.auditLogStore.record(
                    actor = "llama-cpp",
                    domain = CapabilityDomain.WORKSTATION,
                    capabilityId = CapabilityIds.WORKSTATION_LOCAL_AI,
                    action = "LOAD_GGUF_MODEL",
                    riskTier = RiskTier.R1,
                    outcome = AuditOutcome.SUCCEEDED,
                    detail = "model=${model.fileName}; elapsedMs=$elapsedMs; ${res.summary}",
                )
                _uiState.update {
                    it.copy(
                        isLoadingLlama = false,
                        loadedLlamaModelId = model.id,
                        loadedLlamaModelName = model.displayName,
                        loadedLlamaSummary = res.summary,
                        llamaStatsSummary = "Loaded in ${elapsedMs} ms",
                        llamaOutputText = "",
                    )
                }
                refreshAiPlatformState()
                refreshDiagnosticsAndAudit()
                showBanner("Loaded ${model.displayName} into llama.cpp (${elapsedMs} ms)", isError = false)
            } else {
                container.logStore.append(LogLevel.ERROR, "ai-llm", "Load failed model=${model.fileName}: ${res.error}")
                _uiState.update { it.copy(isLoadingLlama = false, llamaStatsSummary = res.error) }
                showBanner(res.error, isError = true)
            }
        }
    }

    fun unloadLlamaModel() {
        val jobToWait = llamaGenerationJob
        if (_uiState.value.isGeneratingText) {
            cancelLlamaGeneration()
        }
        val prevName = _uiState.value.loadedLlamaModelName
        viewModelScope.launch {
            jobToWait?.join()
            withContext(Dispatchers.IO) { container.llamaBridge.unloadModel() }
            if (prevName != null) {
                container.logStore.append(LogLevel.INFO, "ai-llm", "Unloaded model=$prevName")
            }
            _uiState.update {
                it.copy(
                    loadedLlamaModelId = null,
                    loadedLlamaModelName = null,
                    loadedLlamaSummary = "",
                    llamaStatsSummary = "",
                )
            }
            refreshAiPlatformState()
            showBanner("Model unloaded from RAM", isError = false)
        }
    }

    fun generateTextWithLlama(prompt: String, maxTokens: Int = 128, temperature: Float = 0.6f) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            showBanner("Enter a prompt first.", isError = true)
            return
        }
        if (_uiState.value.isGeneratingText || _uiState.value.isLoadingLlama) return
        if (_uiState.value.loadedLlamaModelId == null || !container.llamaBridge.isModelLoaded()) {
            showBanner("Load an imported GGUF model first.", isError = true)
            return
        }
        val thermalBefore = ThermalPolicyLevel.fromPlatformLabel(
            _uiState.value.deviceProfile?.thermalStatus ?: "UNKNOWN",
        )
        if (thermalBefore == ThermalPolicyLevel.CRITICAL || thermalBefore == ThermalPolicyLevel.EMERGENCY) {
            showBanner("Generation deferred due to thermal state (${thermalBefore.name}).", isError = true)
            return
        }
        _uiState.update {
            it.copy(
                isGeneratingText = true,
                llamaOutputText = "",
                llamaStatsSummary = "Generating on CPU (max $maxTokens tokens)…",
            )
        }
        llamaGenerationJob = viewModelScope.launch {
            val acc = StringBuilder()
            var lastPushMs = 0L
            val res = withContext(Dispatchers.Default) {
                container.llamaBridge.generate(
                    userPrompt = cleanPrompt,
                    maxTokens = maxTokens,
                    temperature = temperature,
                    onToken = { piece ->
                        synchronized(acc) {
                            acc.append(piece)
                            val nowMs = System.nanoTime() / 1_000_000L
                            if (nowMs - lastPushMs >= 45L || piece.contains('\n')) {
                                lastPushMs = nowMs
                                val snap = acc.toString()
                                _uiState.update { state -> state.copy(llamaOutputText = snap) }
                            }
                        }
                    },
                )
            }
            val finalText = synchronized(acc) { acc.toString() }.ifEmpty { res.text }
            val thermalAfter = ThermalPolicyLevel.fromPlatformLabel(
                _uiState.value.deviceProfile?.thermalStatus ?: "UNKNOWN",
            )
            if (res.ok) {
                val tps = String.format(java.util.Locale.US, "%.2f", res.tokensPerSecond)
                val statusPrefix = if (res.cancelled) "Cancelled" else "Generated"
                val stats = buildString {
                    if (res.cancelled) append("Cancelled • ")
                    append("${res.generatedTokens} tok • ${res.elapsedMs} ms • $tps tok/s • CPU • ${thermalBefore.name}→${thermalAfter.name}")
                }
                // Log metadata only — never persist raw user prompt text in diagnostic logs.
                container.logStore.append(
                    LogLevel.INFO,
                    "ai-llm",
                    "$statusPrefix tokens=${res.generatedTokens} elapsed=${res.elapsedMs}ms tokPerSec=$tps backend=CPU thermal=${thermalBefore.name}->${thermalAfter.name}",
                )
                _uiState.update {
                    it.copy(
                        isGeneratingText = false,
                        llamaOutputText = finalText,
                        llamaStatsSummary = stats,
                    )
                }
            } else {
                container.logStore.append(LogLevel.WARN, "ai-llm", "Generation stopped: ${res.error}")
                _uiState.update {
                    it.copy(
                        isGeneratingText = false,
                        llamaOutputText = finalText,
                        llamaStatsSummary = res.error,
                    )
                }
                showBanner(res.error, isError = true)
            }
        }
    }

    fun cancelLlamaGeneration() {
        container.llamaBridge.requestCancel()
        container.logStore.append(LogLevel.INFO, "ai-llm", "Generation cancel requested by user")
    }

    fun importModelUri(uri: Uri, modality: ModelModality) {
        if (_uiState.value.isImportingModel) return
        _uiState.update { it.copy(isImportingModel = true) }
        viewModelScope.launch {
            val maxQuota = withContext(Dispatchers.IO) { resolveEffectiveQuotaBytes() }
            val res = container.safModelImportAdapter.importModelUri(
                uri = uri,
                modality = modality,
                maxQuotaBytes = maxQuota,
            )
            _uiState.update { it.copy(isImportingModel = false) }
            when (res) {
                is AppResult.Success -> {
                    val m = res.value
                    container.logStore.append(
                        LogLevel.INFO,
                        "ai-models",
                        "Imported model=${m.fileName} format=${m.format.name} bytes=${m.sizeBytes} sha=${m.sha256.take(12)} gguf=${m.ggufHeader != null}",
                    )
                    container.auditLogStore.record(
                        actor = "model-registry",
                        domain = CapabilityDomain.WORKSTATION,
                        capabilityId = CapabilityIds.ANDROID_APP_WORKSPACE,
                        action = "IMPORT_MODEL",
                        riskTier = RiskTier.R1,
                        outcome = AuditOutcome.SUCCEEDED,
                        detail = "format=${m.format.name}; bytes=${m.sizeBytes}; sha256=${m.sha256.take(16)}",
                    )
                    refreshAiPlatformState()
                    refreshDiagnosticsAndAudit()
                    showBanner("Imported ${m.displayName} (${m.format.name})", isError = false)
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.WARN, "ai-models", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                }
            }
        }
    }

    fun verifyModel(modelId: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { container.modelRegistryStore.verifyIntegrity(modelId) }
            when (res) {
                is AppResult.Success -> {
                    container.logStore.append(LogLevel.INFO, "ai-models", "Verified SHA-256 for ${res.value.fileName}")
                    showBanner("Integrity VERIFIED: ${res.value.displayName}", isError = false)
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.ERROR, "ai-models", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                }
            }
            refreshAiPlatformState()
        }
    }

    fun removeModel(modelId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { container.modelRegistryStore.removeModel(modelId) }
            container.logStore.append(LogLevel.INFO, "ai-models", "Removed model id=$modelId")
            refreshAiPlatformState()
            showBanner("Model removed", isError = false)
        }
    }

    fun runEmbeddingRerank(query: String) {
        viewModelScope.launch {
            val thermal = ThermalPolicyLevel.fromPlatformLabel(
                _uiState.value.deviceProfile?.thermalStatus ?: "UNKNOWN",
            )
            val res = withContext(Dispatchers.Default) {
                container.inferenceSessionManager.runEmbeddingRerank(
                    query = query,
                    documents = InferenceSessionManager.DEFAULT_WORKSPACE_DOCS,
                    topK = 4,
                    thermalLevel = thermal,
                )
            }
            when (res) {
                is AppResult.Success -> {
                    val (session, ranked) = res.value
                    container.logStore.append(
                        LogLevel.INFO,
                        "ai-inference",
                        "Embedding session=${session.sessionId} elapsed=${session.elapsedMs}ms ${session.summary}",
                    )
                    _uiState.update {
                        it.copy(
                            lastRankedDocs = ranked,
                            lastRankedModeLabel = "Lexical 128-dim hash • ${session.elapsedMs} ms",
                            inferenceSessions = container.inferenceSessionManager.listSessions(),
                        )
                    }
                    showBanner("Reranked ${ranked.size} docs in ${session.elapsedMs} ms", isError = false)
                }
                is AppResult.Failure -> {
                    container.logStore.append(LogLevel.WARN, "ai-inference", res.error.message, res.error.code.name)
                    showBanner(res.error.message, isError = true)
                }
            }
        }
    }

    fun runNeuralEmbeddingRerank(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            showBanner("Enter a query first.", isError = true)
            return
        }
        if (_uiState.value.isRunningNeuralRerank || _uiState.value.isGeneratingText || _uiState.value.isLoadingLlama) return
        if (_uiState.value.loadedLlamaModelId == null || !container.llamaBridge.isModelLoaded()) {
            showBanner("Load an imported GGUF model first for neural embeddings.", isError = true)
            return
        }
        _uiState.update { it.copy(isRunningNeuralRerank = true, lastRankedModeLabel = "Computing neural embeddings…") }
        viewModelScope.launch {
            val startMs = System.nanoTime() / 1_000_000L
            val docs = InferenceSessionManager.DEFAULT_WORKSPACE_DOCS
            val outcome = withContext(Dispatchers.Default) {
                val qVec = container.llamaBridge.embedText(cleanQuery) ?: return@withContext null
                val dVecs = docs.map { (_, title, body) ->
                    container.llamaBridge.embedText("$title: $body") ?: return@withContext null
                }
                Pair(
                    qVec.size,
                    io.droidnux.core.ai.NeuralCosineReranker.rerank(qVec, docs, dVecs, topK = 4),
                )
            }
            val elapsedMs = ((System.nanoTime() / 1_000_000L) - startMs).coerceAtLeast(1L)
            if (outcome != null && outcome.second.isNotEmpty()) {
                val (dim, ranked) = outcome
                // Metadata only — never log raw user query text.
                container.logStore.append(
                    LogLevel.INFO,
                    "ai-inference",
                    "Neural embedding rerank dim=$dim docs=${docs.size} elapsed=${elapsedMs}ms topScore=${String.format(java.util.Locale.US, "%.3f", ranked.first().cosineScore)} backend=CPU",
                )
                _uiState.update {
                    it.copy(
                        isRunningNeuralRerank = false,
                        lastRankedDocs = ranked,
                        lastRankedModeLabel = "Neural $dim-dim (llama.cpp CPU) • ${elapsedMs} ms",
                    )
                }
                showBanner("Neural rerank ($dim-dim) completed in $elapsedMs ms", isError = false)
            } else {
                container.logStore.append(LogLevel.WARN, "ai-inference", "Neural embedding extraction failed or returned null")
                _uiState.update {
                    it.copy(
                        isRunningNeuralRerank = false,
                        lastRankedModeLabel = "Neural embeddings unavailable for current model",
                    )
                }
                showBanner("Neural embedding extraction failed.", isError = true)
            }
        }
    }

    fun cancelInferenceSession(sessionId: String) {
        container.inferenceSessionManager.cancelSession(sessionId)
        refreshAiPlatformState()
    }

    fun setAgentOfflineOnly(enabled: Boolean) {
        container.agentPolicyBroker.setOfflineOnly(enabled)
        container.logStore.append(LogLevel.INFO, "agent-broker", "offlineOnly=$enabled")
        refreshAiPlatformState()
    }

    fun setAgentsPaused(paused: Boolean) {
        container.agentPolicyBroker.setPaused(paused)
        container.logStore.append(LogLevel.INFO, "agent-broker", "paused=$paused")
        refreshAiPlatformState()
    }

    fun evaluateAgentDrill(request: AgentToolRequest) {
        val record = container.agentPolicyBroker.evaluate(request)
        container.logStore.append(
            LogLevel.INFO,
            "agent-broker",
            "tool=${record.toolId} risk=${record.riskTier.name} outcome=${record.outcome.name}",
            record.errorCode?.name,
        )
        container.auditLogStore.record(
            actor = "agent-broker",
            domain = request.callerDomain,
            capabilityId = CapabilityIds.WORKSTATION_COMPUTE_BROKER,
            action = "EVALUATE_${request.toolId}",
            riskTier = record.riskTier,
            outcome = if (record.outcome.name == "ALLOWED") AuditOutcome.SUCCEEDED else AuditOutcome.DENIED,
            detail = "outcome=${record.outcome.name}",
        )
        refreshAiPlatformState()
        refreshDiagnosticsAndAudit()
        showBanner("${record.toolId} → ${record.outcome.name}", isError = record.outcome.name != "ALLOWED")
    }

    fun clearAgentHistory() {
        container.agentPolicyBroker.clearHistory()
        refreshAiPlatformState()
    }

    private fun buildAiPlatformSection(): DiagnosticAiPlatformSection {
        val models = container.modelRegistryStore.listModels()
        val hasGguf = models.any { it.ggufHeader != null }
        val llamaAvail = container.llamaBridge.isAvailable
        val llamaGpu = container.llamaBridge.supportsGpuOffload
        val adapters = container.inferenceSessionManager.adapterDescriptors(
            hasGgufInspected = hasGguf,
            textRuntimeAvailable = llamaAvail,
            textRuntimeLabel = if (llamaAvail) "llama.cpp v1.2.0 (CPU)" else "unbundled (llama.cpp not included)",
            textGpuOffload = llamaGpu,
        ).associateBy { it.modality }
        val lastGguf = models.lastOrNull { it.ggufHeader != null }?.ggufHeader?.let {
            "v${it.version} tensors=${it.tensorCount} kv=${it.metadataKvCount}"
        }
        val textStatus = when {
            llamaAvail && container.llamaBridge.isModelLoaded() -> "READY_CPU_LOADED"
            llamaAvail -> "AVAILABLE_CPU"
            else -> "UNBUNDLED"
        }
        return DiagnosticAiPlatformSection(
            modelsCount = models.size,
            modelsTotalBytes = models.sumOf { it.sizeBytes },
            embeddingsBackendStatus = adapters[ModelModality.EMBEDDING]?.evidenceTier?.name ?: "NONE",
            textGenBackendStatus = textStatus,
            visionOcrStatus = if (adapters[ModelModality.VISION_OCR]?.available == true) "READY" else "UNBUNDLED",
            speechAudioStatus = if (adapters[ModelModality.SPEECH_AUDIO]?.available == true) "READY" else "UNBUNDLED",
            multimodalStatus = if (adapters[ModelModality.MULTIMODAL]?.available == true) "READY" else "UNBUNDLED",
            activeInferenceSessions = container.inferenceSessionManager.activeCount(),
            offlineOnly = container.agentPolicyBroker.offlineOnly,
            agentsPaused = container.agentPolicyBroker.paused,
            agentDecisionsRecorded = container.agentPolicyBroker.history().size,
            lastGgufHeaderSummary = lastGguf,
        )
    }

    private fun formatBenchmarkSummary(bench: RuntimeBenchmarkReport?): String? = bench?.let { r ->
        "stability=${r.stabilityPassed}; cancel=${r.cancellationLatencyOk}; thermal=${r.thermalBefore.name}->${r.thermalAfter.name}; " +
            r.workloads.joinToString(" | ") { w ->
                "${w.workloadId}:${w.backendId}=${w.throughputLabel} " +
                    "(med=${String.format(java.util.Locale.US, "%.2f", w.medianMs)}ms," +
                    "p95=${String.format(java.util.Locale.US, "%.2f", w.p95Ms)}ms," +
                    "iters=${w.iterations},warmup=${w.warmupIterations}," +
                    "fallback=${if (w.fallbackUsed) w.fallbackReason ?: "yes" else "none"})"
            }
    }

    override fun onCleared() {
        container.llamaBridge.requestCancel()
        container.llamaBridge.unloadModel()
        super.onCleared()
    }

    companion object {
        // Stay comfortably below Android's ~1 MiB Binder transaction limit when copying to ClipboardManager.
        private const val CLIPBOARD_SAFE_MAX_BYTES = 380_000
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(DroidNuxViewModel::class.java))
            return DroidNuxViewModel(container) as T
        }
    }
}
