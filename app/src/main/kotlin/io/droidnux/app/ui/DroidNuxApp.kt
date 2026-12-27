package io.droidnux.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.droidnux.app.R
import io.droidnux.app.ui.navigation.DroidNuxDestination
import io.droidnux.app.ui.screens.AboutScreen
import io.droidnux.app.ui.screens.AiPlatformScreen
import io.droidnux.app.ui.screens.CapabilitiesScreen
import io.droidnux.app.ui.screens.DiagnosticsScreen
import io.droidnux.app.ui.screens.HomeScreen
import io.droidnux.app.ui.screens.RuntimeScreen
import io.droidnux.app.ui.screens.SettingsScreen
import io.droidnux.app.ui.screens.TerminalScreen
import io.droidnux.app.ui.screens.WorkspaceScreen
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DroidNuxApp(
    state: MainUiState,
    viewModel: DroidNuxViewModel,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DroidNuxDestination.HOME.route
    val topLevelDestinations = remember { DroidNuxDestination.entries.filter { it.topLevel } }
    val settingsSubRoutes = remember {
        setOf(
            DroidNuxDestination.RUNTIME.route,
            DroidNuxDestination.CAPABILITIES.route,
            DroidNuxDestination.DIAGNOSTICS.route,
            DroidNuxDestination.ABOUT.route,
        )
    }
    val selectedTabRoute = when {
        currentRoute in settingsSubRoutes -> DroidNuxDestination.SETTINGS.route
        else -> currentRoute
    }
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.diagnostics_share_chooser)
    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    // Auto-dismissing non-blocking top banner (never obstructs chat composer or terminal input).
    LaunchedEffect(state.statusMessage, state.isErrorMessage) {
        if (state.statusMessage != null) {
            delay(if (state.isErrorMessage) 4200L else 2200L)
            viewModel.clearBannerMessage()
        }
    }

    val navigateTo: (DroidNuxDestination) -> Unit = { dest ->
        when {
            dest == DroidNuxDestination.HOME -> {
                if (currentRoute != DroidNuxDestination.HOME.route) {
                    val popped = navController.popBackStack(DroidNuxDestination.HOME.route, inclusive = false)
                    if (!popped) {
                        navController.navigate(DroidNuxDestination.HOME.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
            dest == DroidNuxDestination.SETTINGS && currentRoute in settingsSubRoutes -> {
                val popped = navController.popBackStack(DroidNuxDestination.SETTINGS.route, inclusive = false)
                if (!popped) {
                    navController.navigate(DroidNuxDestination.SETTINGS.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                        launchSingleTop = true
                    }
                }
            }
            dest.topLevel -> {
                if (currentRoute != dest.route) {
                    navController.navigate(dest.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = false
                        }
                        launchSingleTop = true
                    }
                }
            }
            else -> {
                navController.navigate(dest.route) {
                    launchSingleTop = true
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp
        val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val showBottomBar = !useNavigationRail &&
            currentRoute != DroidNuxDestination.ABOUT.route &&
            !(isImeVisible && currentRoute == DroidNuxDestination.TERMINAL.route)
        val systemAndCutout = WindowInsets.systemBars.union(WindowInsets.displayCutout)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = if (currentRoute == DroidNuxDestination.ABOUT.route) {
                systemAndCutout
            } else {
                systemAndCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            },
            topBar = {
                if (currentRoute != DroidNuxDestination.ABOUT.route) {
                    val dest = DroidNuxDestination.entries.firstOrNull { it.route == currentRoute }
                    val isSubPage = dest != null && !dest.topLevel
                    TopAppBar(
                        expandedHeight = 48.dp,
                        windowInsets = WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        title = {
                            Text(
                                text = if (dest != null) stringResource(dest.labelRes) else stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            if (isSubPage) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                    )
                                }
                            }
                        },
                    )
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        windowInsets = systemAndCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selectedTabRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
            ) {
                if (useNavigationRail && currentRoute != DroidNuxDestination.ABOUT.route) {
                    NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        topLevelDestinations.forEach { dest ->
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selectedTabRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                    VerticalDivider()
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = DroidNuxDestination.HOME.route,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    composable(DroidNuxDestination.HOME.route) {
                        HomeScreen(
                            state = state,
                            onDismissOnboarding = viewModel::dismissOnboarding,
                            onRunIntegrityCheck = viewModel::runIntegrityCheck,
                            onCancelIntegrityCheck = viewModel::cancelIntegrityCheck,
                            onNavigateTerminal = { navigateTo(DroidNuxDestination.TERMINAL) },
                            onNavigateWorkspace = { navigateTo(DroidNuxDestination.WORKSPACE) },
                            onNavigateSettings = { navigateTo(DroidNuxDestination.SETTINGS) },
                            onNavigateAi = { navigateTo(DroidNuxDestination.AI) },
                            onNavigateRuntime = { navigateTo(DroidNuxDestination.RUNTIME) },
                        )
                    }
                    composable(DroidNuxDestination.TERMINAL.route) {
                        TerminalScreen(
                            state = state,
                            renderedLinesProvider = viewModel::getTerminalRenderedLines,
                            onStartSession = viewModel::startTerminalSession,
                            onSelectSession = viewModel::selectTerminalSession,
                            onCloseSession = viewModel::closeTerminalSession,
                            onStopAll = viewModel::stopAllTerminalSessions,
                            onSendCommand = viewModel::sendTerminalCommand,
                            onSendRaw = viewModel::sendTerminalRaw,
                            onSendSignal = viewModel::sendTerminalSignal,
                            onResize = viewModel::resizeTerminalSession,
                            onClearBuffer = viewModel::clearTerminalBuffer,
                            onRefreshEnvironments = viewModel::refreshExecutionState,
                            onVerifyRootfs = viewModel::verifyRootfs,
                            onRemoveRootfs = viewModel::removeRootfs,
                            onCopyText = { text -> copyToClipboard("DroidNux Terminal", text) },
                            onUpdateKeyLayout = viewModel::updateTerminalKeyLayout,
                            onRenameSession = viewModel::renameTerminalSession,
                            onMoveSession = viewModel::moveTerminalSession,
                            onReorderSession = viewModel::reorderTerminalSession,
                            onToggleSessionLock = viewModel::toggleTerminalSessionLock,
                        )
                    }
                    composable(DroidNuxDestination.WORKSPACE.route) {
                        WorkspaceScreen(
                            state = state,
                            onSelectClass = viewModel::selectStorageClass,
                            onCreateNote = viewModel::createWorkspaceNote,
                            onOpenPreview = viewModel::openFilePreview,
                            onClosePreview = viewModel::closeFilePreview,
                            onDeleteEntry = viewModel::deleteWorkspaceEntry,
                            onClearCache = viewModel::clearCacheAndEphemeral,
                            onRunIntegrityCheck = viewModel::runIntegrityCheck,
                            onImportSafUri = viewModel::importSafDocument,
                            onRevokeSafGrant = viewModel::revokeSafGrant,
                        )
                    }
                    composable(DroidNuxDestination.CAPABILITIES.route) {
                        CapabilitiesScreen(
                            state = state,
                            onRefresh = viewModel::refreshAll,
                            onPermissionResult = viewModel::recordNotificationPermissionResult,
                            onClearAuditLog = viewModel::clearAuditLog,
                            onOpenRuntime = { navigateTo(DroidNuxDestination.RUNTIME) },
                        )
                    }
                    composable(DroidNuxDestination.RUNTIME.route) {
                        RuntimeScreen(
                            state = state,
                            onRefresh = viewModel::refreshHardwareSnapshot,
                            onSelectPreference = viewModel::setBackendPreference,
                            onVerifyCompute = viewModel::runComputeVerification,
                            onRunBenchmarks = viewModel::runRuntimeBenchmarks,
                            onOpenChecklist = { navigateTo(DroidNuxDestination.DIAGNOSTICS) },
                            onRunSyntheticFallbackDrill = viewModel::runSyntheticGpuFallbackDrill,
                            onRunExtendedBenchmarks = viewModel::runExtendedBenchmarks,
                            onCancelExtendedBenchmarks = viewModel::cancelExtendedBenchmarks,
                        )
                    }
                    composable(DroidNuxDestination.AI.route) {
                        AiPlatformScreen(
                            state = state,
                            onImportModelUri = viewModel::importModelUri,
                            onVerifyModel = viewModel::verifyModel,
                            onRemoveModel = viewModel::removeModel,
                            onLoadLlamaModel = viewModel::loadModelIntoLlama,
                            onUnloadLlamaModel = viewModel::unloadLlamaModel,
                            onGenerateLlamaText = { prompt ->
                                viewModel.generateTextWithLlama(prompt)
                            },
                            onCancelLlamaGeneration = viewModel::cancelLlamaGeneration,
                            onClearChat = viewModel::clearChatMessages,
                            onNewChatSession = viewModel::newChatSession,
                            onSwitchChatSession = viewModel::switchChatSession,
                            onDeleteChatSession = viewModel::deleteChatSession,
                            onUpdateChatConfig = viewModel::updateAiChatConfig,
                            onUpdateAiSampling = viewModel::updateAiSampling,
                            onUpdateAiPromptPolicy = viewModel::updateAiPromptPolicy,
                            onCopyText = copyToClipboard,
                            onRunEmbeddingRerank = viewModel::runEmbeddingRerank,
                            onRunNeuralRerank = viewModel::runNeuralEmbeddingRerank,
                            onOpenSettings = { navigateTo(DroidNuxDestination.SETTINGS) },
                            onOpenRuntime = { navigateTo(DroidNuxDestination.RUNTIME) },
                            onToggleGpuOffload = viewModel::setAiGpuOffloadEnabled,
                            onResetGpuLatch = viewModel::resetGpuOffloadLatch,
                            onSetNetworkOptIn = viewModel::setNetworkOptIn,
                            onUpdateRemoteChat = viewModel::updateRemoteChatSettings,
                            onFetchRemoteModels = viewModel::refreshRemoteModels,
                            onLoadRemoteKeys = viewModel::loadRemoteKeyEntries,
                            onAddRemoteKey = viewModel::addRemoteApiKey,
                            onRemoveRemoteKey = viewModel::removeRemoteApiKey,
                            onDownloadStoreEntry = viewModel::downloadStoreEntry,
                            onDownloadCustomUrl = viewModel::downloadCustomModelUrl,
                            onCancelStoreDownload = viewModel::cancelStoreDownload,
                            onConfirmModelSwitch = viewModel::confirmPendingModelSwitch,
                            onDismissModelSwitch = viewModel::dismissPendingModelSwitch,
                        )
                    }
                    composable(DroidNuxDestination.DIAGNOSTICS.route) {
                        DiagnosticsScreen(
                            state = state,
                            onRefresh = viewModel::refreshAll,
                            onSelectLogFilter = viewModel::setLogFilter,
                            onClearLogs = viewModel::clearLogs,
                            onPreparePreview = viewModel::prepareDiagnosticPreview,
                            onDismissPreview = viewModel::dismissDiagnosticPreview,
                            onGenerateAndSave = { onReady ->
                                viewModel.generateDiagnosticExport { result ->
                                    onReady(result.fileName)
                                }
                            },
                            onGenerateAndShare = {
                                viewModel.generateDiagnosticExport {
                                    viewModel.buildShareIntent(shareChooserTitle)?.let { intent ->
                                        context.startActivity(intent)
                                    }
                                }
                            },
                            onSaveExportUri = viewModel::saveExportToSaf,
                            onSaveTextExport = viewModel::saveTextExportToSaf,
                            onCopySummary = { summary -> copyToClipboard("DroidNux Diagnostics Summary", summary) },
                            onLaunchShare = {
                                viewModel.buildShareIntent(shareChooserTitle)?.let { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            onCopyFullReport = {
                                viewModel.copyFullDiagnosticReport { text ->
                                    copyToClipboard("DroidNux Full Diagnostic Report", text)
                                }
                            },
                            onSaveFullReportUri = viewModel::saveFullDiagnosticReportToUri,
                            onUpdateChecklistItem = viewModel::updateChecklistItem,
                            onResetChecklist = viewModel::resetChecklist,
                        )
                    }
                    composable(DroidNuxDestination.SETTINGS.route) {
                        SettingsScreen(
                            state = state,
                            onSelectTheme = viewModel::updateTheme,
                            onToggleDynamicColor = viewModel::updateDynamicColor,
                            onSelectLanguage = viewModel::updateLanguage,
                            onSelectQuotaMb = viewModel::updateQuotaMb,
                            onSelectModelQuotaMb = viewModel::updateModelQuotaMb,
                            onSelectMaxLogs = viewModel::updateMaxLogEntries,
                            onToggleTaskNotifications = viewModel::updateTaskNotifications,
                            onSelectTargetFps = viewModel::updateTargetFps,
                            onToggleOfflineOnly = viewModel::setAgentOfflineOnly,
                            onToggleOfflineMode = viewModel::setOfflineMode,
                            onToggleAgentsPaused = viewModel::setAgentsPaused,
                            onRunSelfTest = viewModel::runFullSelfTest,
                            onCancelSelfTest = viewModel::cancelSelfTest,
                            onSelectSelfTestFormat = viewModel::setSelfTestReportFormat,
                            onCopySelfTestReport = { text -> copyToClipboard("DroidNux Self-Test Report", text) },
                            onSaveSelfTestReportUri = viewModel::saveSelfTestReportToUri,
                            onShareSelfTestReport = { fmt ->
                                viewModel.buildSelfTestShareIntent(shareChooserTitle, fmt)?.let { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            onResetOnboarding = viewModel::resetOnboarding,
                            onNavigateRuntime = { navigateTo(DroidNuxDestination.RUNTIME) },
                            onNavigateCapabilities = { navigateTo(DroidNuxDestination.CAPABILITIES) },
                            onNavigateDiagnostics = { navigateTo(DroidNuxDestination.DIAGNOSTICS) },
                            onNavigateAbout = { navigateTo(DroidNuxDestination.ABOUT) },
                        )
                    }
                    composable(DroidNuxDestination.ABOUT.route) {
                        AboutScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    }

                    // Compact non-blocking floating top notification pill (never covers input composers).
                    val bannerText = state.statusMessage
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bannerText != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        if (bannerText != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 4.dp,
                                shadowElevation = 6.dp,
                                color = if (state.isErrorMessage) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseSurface
                                },
                                contentColor = if (state.isErrorMessage) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseOnSurface
                                },
                                modifier = Modifier
                                    .widthIn(max = 520.dp)
                                    .fillMaxWidth()
                                    .testTag("top_status_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (state.isErrorMessage) {
                                            Icons.Filled.Warning
                                        } else {
                                            Icons.Filled.CheckCircle
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = viewModel::clearBannerMessage,
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.action_close),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
