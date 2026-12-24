package io.droidnux.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.diagnostics_share_chooser)
    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearBannerMessage()
    }

    val navigateTo: (DroidNuxDestination) -> Unit = { dest ->
        if (dest.topLevel) {
            navController.navigate(dest.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(dest.route) {
                launchSingleTop = true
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
                    val isSubPage = currentRoute == DroidNuxDestination.SETTINGS.route ||
                        currentRoute == DroidNuxDestination.RUNTIME.route ||
                        currentRoute == DroidNuxDestination.AI.route
                    TopAppBar(
                        expandedHeight = 44.dp,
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
                        actions = {
                            if (currentRoute != DroidNuxDestination.SETTINGS.route) {
                                IconButton(
                                    onClick = { navigateTo(DroidNuxDestination.SETTINGS) },
                                    modifier = Modifier.testTag("nav_settings"),
                                ) {
                                    Icon(
                                        DroidNuxDestination.SETTINGS.icon,
                                        contentDescription = stringResource(R.string.nav_settings),
                                    )
                                }
                            }
                        },
                    )
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (state.isErrorMessage) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseSurface
                        },
                        contentColor = if (state.isErrorMessage) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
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
                                selected = currentRoute == dest.route,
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
                                selected = currentRoute == dest.route,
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

                NavHost(
                    navController = navController,
                    startDestination = DroidNuxDestination.HOME.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(DroidNuxDestination.HOME.route) {
                        HomeScreen(
                            state = state,
                            onDismissOnboarding = viewModel::dismissOnboarding,
                            onRunIntegrityCheck = viewModel::runIntegrityCheck,
                            onCancelIntegrityCheck = viewModel::cancelIntegrityCheck,
                            onNavigateTerminal = { navigateTo(DroidNuxDestination.TERMINAL) },
                            onNavigateWorkspace = { navigateTo(DroidNuxDestination.WORKSPACE) },
                            onNavigateCapabilities = { navigateTo(DroidNuxDestination.CAPABILITIES) },
                            onNavigateDiagnostics = { navigateTo(DroidNuxDestination.DIAGNOSTICS) },
                            onNavigateRuntime = { navigateTo(DroidNuxDestination.RUNTIME) },
                            onNavigateAi = { navigateTo(DroidNuxDestination.AI) },
                            onNavigateAbout = { navigateTo(DroidNuxDestination.ABOUT) },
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
                            onGenerateLlamaText = { prompt, maxTokens ->
                                viewModel.generateTextWithLlama(prompt, maxTokens)
                            },
                            onCancelLlamaGeneration = viewModel::cancelLlamaGeneration,
                            onRunEmbeddingRerank = viewModel::runEmbeddingRerank,
                            onRunNeuralRerank = viewModel::runNeuralEmbeddingRerank,
                            onCancelInferenceSession = viewModel::cancelInferenceSession,
                            onToggleOfflineOnly = viewModel::setAgentOfflineOnly,
                            onToggleAgentsPaused = viewModel::setAgentsPaused,
                            onEvaluateAgentDrill = viewModel::evaluateAgentDrill,
                            onClearAgentHistory = viewModel::clearAgentHistory,
                            onOpenChecklist = { navigateTo(DroidNuxDestination.DIAGNOSTICS) },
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
                            onSelectMaxLogs = viewModel::updateMaxLogEntries,
                            onToggleTaskNotifications = viewModel::updateTaskNotifications,
                            onSelectTargetFps = viewModel::updateTargetFps,
                            onResetOnboarding = viewModel::resetOnboarding,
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
            }
        }
    }
}
