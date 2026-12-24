package io.droidnux.app.ui

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.droidnux.app.di.AppContainer
import io.droidnux.core.audit.AuditEvent
import io.droidnux.core.audit.AuditOutcome
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.DomainCapabilitySummary
import io.droidnux.core.capability.RiskTier
import io.droidnux.core.diagnostics.DiagnosticBundleInput
import io.droidnux.core.diagnostics.DiagnosticExportPreview
import io.droidnux.core.diagnostics.DiagnosticExportResult
import io.droidnux.core.lifecycle.TaskConstraintsSpec
import io.droidnux.core.lifecycle.TaskSnapshot
import io.droidnux.core.logging.LogEntry
import io.droidnux.core.logging.LogLevel
import io.droidnux.core.model.AppLanguage
import io.droidnux.core.model.AppResult
import io.droidnux.core.model.AppSettings
import io.droidnux.core.model.BuildInfo
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.ThemeMode
import io.droidnux.core.workspace.SafGrantRecord
import io.droidnux.core.workspace.WorkspaceEntry
import io.droidnux.core.workspace.WorkspaceSnapshot
import io.droidnux.core.workspace.WorkspaceStorageClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val taskSnapshot: TaskSnapshot = TaskSnapshot(),
    val logEntries: List<LogEntry> = emptyList(),
    val logFilter: LogLevel? = null,
    val auditEvents: List<AuditEvent> = emptyList(),
    val exportPreview: DiagnosticExportPreview? = null,
    val lastExport: DiagnosticExportResult? = null,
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
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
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
            refreshDiagnosticsAndAudit()
        }
    }

    private suspend fun refreshWorkspaceAndLists(settings: AppSettings) {
        val quotaBytes = settings.workspaceQuotaMb * 1024L * 1024L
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
            )
        }
    }

    private fun refreshDiagnosticsAndAudit() {
        val filter = _uiState.value.logFilter
        val logs = if (filter == null) {
            container.logStore.snapshot(LogLevel.DEBUG).reversed()
        } else {
            container.logStore.snapshot(filter).reversed()
        }
        _uiState.update {
            it.copy(
                logEntries = logs,
                auditEvents = container.auditLogStore.recent(100),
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
        val quotaBytes = _uiState.value.settings.workspaceQuotaMb * 1024L * 1024L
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
        val quotaBytes = _uiState.value.settings.workspaceQuotaMb * 1024L * 1024L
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
        val input = buildDiagnosticInput()
        val preview = container.diagnosticExporter.preview(input)
        _uiState.update { it.copy(exportPreview = preview) }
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
                is AppResult.Success -> showBanner("Quota set to $quotaMb MiB", isError = false)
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

    fun clearBannerMessage() {
        _uiState.update { it.copy(statusMessage = null, isErrorMessage = false) }
    }

    private fun showBanner(message: String, isError: Boolean) {
        _uiState.update { it.copy(statusMessage = message, isErrorMessage = isError) }
    }

    private fun buildDiagnosticInput(): DiagnosticBundleInput {
        val state = _uiState.value
        val build = state.buildInfo ?: container.buildInfoProvider.getBuildInfo()
        val device = container.deviceInfoProvider.captureProfile()
        return DiagnosticBundleInput(
            buildInfo = build,
            deviceProfile = device,
            capabilities = state.capabilities,
            workspaceSnapshot = state.workspaceSnapshot,
            taskSnapshot = state.taskSnapshot,
            logs = container.logStore.snapshot(LogLevel.DEBUG),
            redactionRulesApplied = container.logStore.appliedRedactionRules(),
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(DroidNuxViewModel::class.java))
            return DroidNuxViewModel(container) as T
        }
    }
}
