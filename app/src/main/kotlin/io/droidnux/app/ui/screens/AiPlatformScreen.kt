package io.droidnux.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.ChatMessage
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.AssistantCore
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.DroidNuxIcons
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.ResponsiveActionRow
import io.droidnux.app.ui.components.ResponsiveTrailingRow
import io.droidnux.app.ui.components.ResponsiveTwoColumn
import io.droidnux.app.ui.components.SubsystemHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.ai.ChatContentBlock
import io.droidnux.core.ai.ChatMarkdownParser
import io.droidnux.core.ai.ChatStatusText
import io.droidnux.core.ai.ChatUsageLevel
import io.droidnux.core.ai.RemoteChatProviders
import io.droidnux.core.ai.GgufModelCategory
import io.droidnux.core.ai.ModelFormat
import io.droidnux.core.ai.ModelModality
import io.droidnux.core.model.AppSettings
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPlatformScreen(
    state: MainUiState,
    onImportModelUri: (Uri, ModelModality) -> Unit,
    onVerifyModel: (String) -> Unit,
    onRemoveModel: (String) -> Unit,
    onLoadLlamaModel: (String) -> Unit,
    onUnloadLlamaModel: () -> Unit,
    onGenerateLlamaText: (String) -> Unit,
    onCancelLlamaGeneration: () -> Unit,
    onClearChat: () -> Unit = {},
    onNewChatSession: () -> Unit = {},
    onSwitchChatSession: (String) -> Unit = {},
    onDeleteChatSession: (String) -> Unit = {},
    onRenameChatSession: (String, String) -> Unit = { _, _ -> },
    onUpdateChatConfig: (Int, Int, Float, Int, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateAiSampling: (Int, Float, Float) -> Unit = { _, _, _ -> },
    onUpdateAiPromptPolicy: (io.droidnux.core.ai.AssistantPrompt.Policy) -> Unit = {},
    onCopyText: (String, String) -> Unit = { _, _ -> },
    onRunEmbeddingRerank: (String) -> Unit,
    onRunNeuralRerank: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenRuntime: () -> Unit = {},
    onToggleGpuOffload: (Boolean) -> Unit = {},
    onResetGpuLatch: () -> Unit = {},
    onSetNetworkOptIn: (Boolean) -> Unit = {},
    onUpdateRemoteChat: (providerId: String, model: String, baseUrl: String, apiKey: String, enabled: Boolean) -> Unit = { _, _, _, _, _ -> },
    onFetchRemoteModels: (providerId: String, baseUrl: String, apiKey: String) -> Unit = { _, _, _ -> },
    // E24 key ring (per-provider multiple keys + failsafe rotation), edited in the chat-settings sheet.
    onLoadRemoteKeys: (String) -> Unit = {},
    onAddRemoteKey: (String, String) -> Unit = { _, _ -> },
    onRemoveRemoteKey: (String, Int) -> Unit = { _, _ -> },
    onDownloadStoreEntry: (String) -> Unit = {},
    onDownloadCustomUrl: (String, String) -> Unit = { _, _ -> },
    onCancelStoreDownload: () -> Unit = {},
    onConfirmModelSwitch: () -> Unit = {},
    onDismissModelSwitch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedModality by remember { mutableStateOf(ModelModality.TEXT) }
    var llmPromptInput by remember { mutableStateOf("") }
    var queryInput by remember { mutableStateOf("vulkan gpu fallback") }
    var showChatSettingsSheet by remember { mutableStateOf(false) }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportModelUri(uri, selectedModality)
        }
    }

    val isModelLoaded = state.loadedLlamaModelId != null
    // E17: the header shows the engine that will actually answer — the configured remote
    // provider when remote chat is on, else the loaded GGUF model's real backend (GPU only
    // when ggml-vulkan took layers). The old badge hard-coded "CPU" in both states (E16).
    val remoteActive = state.settings.networkOptIn && state.settings.remoteChatEnabled
    val remotePreset = remember(state.settings.remoteProviderId) {
        RemoteChatProviders.byId(state.settings.remoteProviderId)
    }
    val remoteModelLabel = RemoteChatProviders.effectiveModel(remotePreset, state.settings.remoteModelName)
    val headerBackend = when {
        remoteActive -> io.droidnux.core.ai.ChatBackend.API
        state.loadedBackendIsGpu -> io.droidnux.core.ai.ChatBackend.GPU
        else -> io.droidnux.core.ai.ChatBackend.CPU
    }
    val chatReady = isModelLoaded || remoteActive
    val statusBadgeText = when {
        state.isLoadingLlama -> stringResource(R.string.ai_status_loading)
        state.isGeneratingText -> when (headerBackend) {
            io.droidnux.core.ai.ChatBackend.GPU -> stringResource(R.string.ai_status_running_gpu)
            io.droidnux.core.ai.ChatBackend.API -> stringResource(R.string.ai_status_running_api)
            io.droidnux.core.ai.ChatBackend.CPU -> stringResource(R.string.ai_status_running_cpu)
        }
        remoteActive -> stringResource(R.string.ai_status_ready_api)
        isModelLoaded && state.loadedBackendIsGpu -> stringResource(R.string.ai_status_ready_gpu)
        isModelLoaded -> stringResource(R.string.ai_status_ready_cpu)
        else -> stringResource(R.string.ai_status_idle)
    }
    val headerTitle = when {
        remoteActive -> "${remotePreset.displayName} · $remoteModelLabel"
        isModelLoaded -> state.loadedLlamaModelName ?: stringResource(R.string.ai_no_model_badge)
        else -> stringResource(R.string.ai_no_model_badge)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SubsystemHeader(
            title = stringResource(R.string.ai_title),
            subtitle = stringResource(R.string.ai_subtitle),
            actionLabel = stringResource(R.string.action_open_settings),
            onAction = onOpenSettings,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        // Compact, unambiguous model header (replaces confusing bare OFFLINE badge).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (chatReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            ResponsiveActionRow {
                StatusBadge(
                    label = statusBadgeText,
                    containerColor = when {
                        state.isGeneratingText || state.isLoadingLlama -> MaterialTheme.colorScheme.tertiaryContainer
                        isModelLoaded -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = when {
                        state.isGeneratingText || state.isLoadingLlama -> MaterialTheme.colorScheme.onTertiaryContainer
                        isModelLoaded -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (state.agentsPaused) {
                    StatusBadge(
                        label = stringResource(R.string.assistant_state_paused),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.ai_tab_chat)) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.ai_tab_models)) },
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.ai_tab_search)) },
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(stringResource(R.string.ai_tab_store)) },
            )
        }

        when (selectedTab) {
            0 -> AiChatTab(
                state = state,
                promptInput = llmPromptInput,
                onPromptChange = { llmPromptInput = it },
                onSend = {
                    val prompt = llmPromptInput.trim()
                    if (prompt.isNotEmpty()) {
                        onGenerateLlamaText(prompt)
                        llmPromptInput = ""
                    }
                },
                onStop = onCancelLlamaGeneration,
                onClearChat = onClearChat,
                onNewChatSession = onNewChatSession,
                onSwitchChatSession = onSwitchChatSession,
                onDeleteChatSession = onDeleteChatSession,
                onRenameChatSession = onRenameChatSession,
                onOpenModelsTab = { selectedTab = 1 },
                onOpenChatSettings = { showChatSettingsSheet = true },
                onCopyText = onCopyText,
            )
            1 -> AiModelsTab(
                state = state,
                selectedModality = selectedModality,
                onSelectModality = { selectedModality = it },
                onImportClick = { modelPicker.launch(arrayOf("*/*")) },
                onLoadModel = {
                    onLoadLlamaModel(it)
                    selectedTab = 0
                },
                onUnloadModel = onUnloadLlamaModel,
                onVerifyModel = onVerifyModel,
                onRemoveModel = onRemoveModel,
                onOpenSettings = onOpenSettings,
                onOpenRuntime = onOpenRuntime,
                onToggleGpuOffload = onToggleGpuOffload,
                onResetGpuLatch = onResetGpuLatch,
            )
            2 -> AiSearchTab(
                state = state,
                queryInput = queryInput,
                onQueryChange = { queryInput = it },
                onRunHash = { onRunEmbeddingRerank(queryInput) },
                onRunNeural = { onRunNeuralRerank(queryInput) },
            )
            else -> AiModelStoreTab(
                state = state,
                onSetNetworkOptIn = onSetNetworkOptIn,
                onDownloadEntry = onDownloadStoreEntry,
                onDownloadCustomUrl = onDownloadCustomUrl,
                onCancelDownload = onCancelStoreDownload,
            )
        }
    }

    // E17 mid-chat switch confirmation: tapping Load on another model while an answer is
    // streaming used to be silently ignored. Now the user decides; confirming stops the answer
    // (it stays in the transcript as "(Stopped)") and loads the new model, keeping history.
    if (state.pendingModelSwitchId != null) {
        AlertDialog(
            onDismissRequest = onDismissModelSwitch,
            title = { Text(stringResource(R.string.ai_switch_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.ai_switch_body,
                        state.pendingModelSwitchName.ifBlank { state.pendingModelSwitchId.orEmpty() },
                    ),
                )
            },
            confirmButton = {
                Button(onClick = onConfirmModelSwitch) {
                    Text(stringResource(R.string.ai_switch_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissModelSwitch) {
                    Text(stringResource(R.string.ai_switch_keep))
                }
            },
        )
    }

    if (showChatSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showChatSettingsSheet = false },
            sheetState = sheetState,
        ) {
            AiChatSettingsSheetContent(
                state = state,
                onApply = { draft ->
                    onUpdateChatConfig(
                        draft.contextSize,
                        draft.maxOutputTokens,
                        draft.temperature,
                        draft.threads,
                        draft.systemPrompt,
                        draft.reloadModel,
                    )
                    onUpdateAiSampling(draft.topK, draft.topP, draft.repeatPenalty)
                    showChatSettingsSheet = false
                },
                onPromptPolicyChange = onUpdateAiPromptPolicy,
                onUnloadModel = {
                    showChatSettingsSheet = false
                    onUnloadLlamaModel()
                },
                onDismiss = { showChatSettingsSheet = false },
                onSetNetworkOptIn = onSetNetworkOptIn,
                onUpdateRemoteChat = onUpdateRemoteChat,
                onFetchRemoteModels = onFetchRemoteModels,
                onLoadRemoteKeys = onLoadRemoteKeys,
                onAddRemoteKey = onAddRemoteKey,
                onRemoveRemoteKey = onRemoveRemoteKey,
                onOpenRuntime = {
                    showChatSettingsSheet = false
                    onOpenRuntime()
                },
            )
        }
    }
}

@Composable
private fun AiChatTab(
    state: MainUiState,
    promptInput: String,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onClearChat: () -> Unit,
    onNewChatSession: () -> Unit = {},
    onSwitchChatSession: (String) -> Unit = {},
    onDeleteChatSession: (String) -> Unit = {},
    onRenameChatSession: (String, String) -> Unit = { _, _ -> },
    onOpenModelsTab: () -> Unit,
    onOpenChatSettings: () -> Unit,
    onCopyText: (String, String) -> Unit,
) {
    var showChatSessions by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(state.chatMessages.size, state.llamaOutputText.length) {
        if (state.chatMessages.isNotEmpty()) {
            // Pin the transcript to its very bottom while it streams. Scrolling the *last item to the top*
            // (the previous behaviour) pushed the tail of a long or growing answer underneath the composer,
            // which is exactly the "generated text scrolls below the input box" defect. scrollBy clamps to
            // the end of the content, so a large value means "stay at the newest line".
            listState.scrollBy(1_000_000f)
        }
    }

    val effectiveCtx = if (state.loadedLlamaContextSize > 0) {
        state.loadedLlamaContextSize
    } else {
        state.settings.aiContextSize
    }
    val roughUsedTokens = remember(state.chatMessages, state.lastPromptTokens) {
        if (state.lastPromptTokens > 0) {
            state.lastPromptTokens
        } else {
            state.chatMessages.sumOf { ChatMarkdownParser.estimateTokensRough(it.text) }
        }
    }
    val usageLabel = ChatStatusText.usage(roughUsedTokens, effectiveCtx)
    val usageLevel = ChatStatusText.usageLevel(roughUsedTokens, effectiveCtx)
    val remoteChatActive = state.settings.networkOptIn && !state.settings.offlineMode && state.settings.remoteChatEnabled
    val ctxLabel = ChatMarkdownParser.formatContextLabel(effectiveCtx)
    val outLabel = ChatMarkdownParser.formatContextLabel(state.settings.aiMaxOutputTokens)

    // imePadding keeps the composer and the newest lines above the on-screen keyboard instead of
    // letting them slide underneath it.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        AssistantCore(
            state = state,
            compact = true,
            entitySize = 88.dp,
            onCancelGeneration = if (state.isGeneratingText) onStop else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("ai_assistant_presence"),
        )

        // Compact status & action strip above the message composer. Stats and actions wrap as
        // a group on narrow screens instead of forcing a fixed row to overflow. A hairline usage
        // meter runs under the strip instead of colouring bare text.
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                val usageColor = when (usageLevel) {
                    ChatUsageLevel.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
                    ChatUsageLevel.WARN -> MaterialTheme.colorScheme.tertiary
                    ChatUsageLevel.CRITICAL -> MaterialTheme.colorScheme.error
                }
                ResponsiveActionRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    spacing = 8.dp,
                ) {
                    StatPill {
                        AnimatedStatValue(
                            label = "Ctx",
                            value = ctxLabel,
                            modifier = Modifier.testTag("ai_chat_config_caption"),
                        )
                    }
                    if (usageLabel != null && state.chatMessages.isNotEmpty()) {
                        StatPill {
                            AnimatedStatValue(
                                label = "",
                                value = usageLabel,
                                color = usageColor,
                                fontWeight = if (usageLevel == ChatUsageLevel.NORMAL) FontWeight.Normal else FontWeight.SemiBold,
                                modifier = Modifier.testTag("ai_chat_usage_caption"),
                            )
                        }
                    }
                    StatPill {
                        AnimatedStatValue(label = "Out", value = outLabel)
                    }
                    IconButton(
                        onClick = { showChatSessions = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.List,
                            contentDescription = stringResource(R.string.ai_chat_sessions_title),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onClearChat,
                        enabled = state.chatMessages.isNotEmpty() && !state.isGeneratingText,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.action_clear),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (usageLabel != null && state.chatMessages.isNotEmpty() && effectiveCtx > 0) {
                    LinearProgressIndicator(
                        progress = { (roughUsedTokens.toFloat() / effectiveCtx.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = usageColor,
                        trackColor = Color.Transparent,
                    )
                }
            }
        }

        if (showChatSessions) {
            ChatSessionsDialog(
                state = state,
                onDismiss = { showChatSessions = false },
                onNew = {
                    onNewChatSession()
                    showChatSessions = false
                },
                onSwitch = { sessionId ->
                    onSwitchChatSession(sessionId)
                    showChatSessions = false
                },
                onDelete = onDeleteChatSession,
                onRename = onRenameChatSession,
            )
        }

        if (state.contextClampNotice.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.contextClampNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }
        }

        HorizontalDivider()

        if (state.isLoadingLlama) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Chat transcript area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (state.chatMessages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val remoteReady = state.settings.networkOptIn && state.settings.remoteChatEnabled
                    val chatReadyNow = state.loadedLlamaModelId != null || remoteReady
                    Text(
                        text = when {
                            remoteReady -> stringResource(R.string.ai_chat_remote_hint)
                            !chatReadyNow -> stringResource(R.string.ai_chat_empty_body)
                            else -> stringResource(R.string.ai_chat_ready_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (remoteReady) {
                            stringResource(R.string.ai_remote_privacy_note)
                        } else {
                            stringResource(R.string.ai_privacy_footer)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!chatReadyNow) {
                        Button(onClick = onOpenModelsTab) {
                            Text(stringResource(R.string.ai_open_models_button))
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item { Spacer(Modifier.height(6.dp)) }
                    items(state.chatMessages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            onCopyText = onCopyText,
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }

        HorizontalDivider()

        // Responsive composer: the input keeps its full width when the action group moves below it.
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ResponsiveTrailingRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                minLeadingWidth = 160.dp,
                minTrailingWidth = 96.dp,
                spacing = 8.dp,
                leading = {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = onPromptChange,
                        placeholder = {
                            Text(
                                text = stringResource(
                                    if (remoteChatActive) R.string.ai_llm_prompt_placeholder_remote
                                    else R.string.ai_llm_prompt_placeholder,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_llm_prompt_input"),
                    )
                },
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenChatSettings,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ai_chat_tune_button"),
                        ) {
                            Icon(
                                imageVector = DroidNuxIcons.Tune,
                                contentDescription = stringResource(R.string.ai_chat_settings_title),
                            )
                        }
                        if (state.isGeneratingText) {
                            FilledIconButton(
                                onClick = onStop,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("ai_llm_stop_button"),
                            ) {
                                Icon(
                                    imageVector = DroidNuxIcons.Stop,
                                    contentDescription = stringResource(R.string.ai_llm_stop_button),
                                )
                            }
                        } else {
                            FilledIconButton(
                                onClick = onSend,
                                enabled = (state.loadedLlamaModelId != null ||
                                    (state.settings.networkOptIn && state.settings.remoteChatEnabled)) &&
                                    !state.isLoadingLlama && promptInput.isNotBlank(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("ai_llm_send_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.ai_send_button),
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}

private fun formatEpochMinute(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(epochMs))
}

/** E27/E28: multiple-conversation picker — newest first, with title, last-message preview,
 *  message count + date, a "Current" badge on the open chat, and rename/delete actions. */
@Composable
private fun ChatSessionsDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onNew: () -> Unit,
    onSwitch: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRename: (String, String) -> Unit = { _, _ -> },
) {
    var renamingId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_chat_sessions_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onNew,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_chat_new_button"),
                ) {
                    Text(stringResource(R.string.ai_chat_new_session))
                }
                Spacer(Modifier.height(10.dp))
                if (state.chatSessions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ai_chat_sessions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.chatSessions.forEach { meta ->
                            val isActive = meta.id == state.activeChatSessionId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                tonalElevation = if (isActive) 2.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSwitch(meta.id) }
                                    .testTag("ai_chat_session_row_${meta.id}"),
                            ) {
                                ResponsiveTrailingRow(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    minLeadingWidth = 180.dp,
                                    minTrailingWidth = 72.dp,
                                    spacing = 8.dp,
                                    leading = {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = meta.title.ifBlank { stringResource(R.string.ai_chat_new_session) },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (isActive) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.ai_chat_session_current),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (meta.preview.isNotBlank()) {
                                                Text(
                                                    text = meta.preview,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.testTag("ai_chat_session_preview_${meta.id}"),
                                                )
                                            }
                                            Text(
                                                text = stringResource(
                                                    R.string.ai_chat_session_meta,
                                                    meta.messageCount,
                                                    formatEpochMinute(meta.createdEpochMs),
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    trailing = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    renamingId = meta.id
                                                    renameText = meta.title
                                                },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("ai_chat_session_rename_${meta.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Edit,
                                                    contentDescription = stringResource(R.string.ai_chat_rename_session),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDelete(meta.id) },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("ai_chat_session_delete_${meta.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = stringResource(R.string.ai_chat_delete_session),
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )

    renamingId?.let { sessionId ->
        AlertDialog(
            onDismissRequest = { renamingId = null },
            title = { Text(stringResource(R.string.ai_chat_rename_session)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(60) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_chat_rename_field"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(sessionId, renameText)
                        renamingId = null
                    },
                    modifier = Modifier.testTag("ai_chat_rename_save"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onCopyText: (String, String) -> Unit,
) {
    var copiedFull by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(copiedFull) {
        if (copiedFull) {
            delay(1500L)
            copiedFull = false
        }
    }

    val bubbleAlignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor = when {
        message.isUser -> MaterialTheme.colorScheme.primaryContainer
        message.cancelled -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        message.isUser -> MaterialTheme.colorScheme.onPrimaryContainer
        message.cancelled -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val shape = if (message.isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .align(bubbleAlignment)
                .widthIn(max = if (message.isUser) 320.dp else 560.dp),
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = shape,
                border = if (message.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (message.text.isEmpty() && !message.isUser) {
                        Text(
                            text = "…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else if (message.isUser) {
                        SelectionContainer {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else {
                        val blocks = remember(message.text) { ChatMarkdownParser.parse(message.text) }
                        val linkColor = MaterialTheme.colorScheme.primary
                        blocks.forEach { block ->
                            when (block) {
                                is ChatContentBlock.Prose -> {
                                    val styled = remember(block.text, linkColor) { formatInlineMarkdown(block.text, linkColor) }
                                    SelectionContainer {
                                        Text(
                                            text = styled,
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                        )
                                    }
                                }
                                is ChatContentBlock.Heading -> {
                                    val styled = remember(block.text, linkColor) { formatInlineMarkdown(block.text, linkColor) }
                                    SelectionContainer {
                                        Text(
                                            text = styled,
                                            style = when (block.level) {
                                                1 -> MaterialTheme.typography.titleLarge
                                                2 -> MaterialTheme.typography.titleMedium
                                                else -> MaterialTheme.typography.titleSmall
                                            },
                                            fontWeight = if (block.level <= 2) FontWeight.Bold else FontWeight.SemiBold,
                                        )
                                    }
                                }
                                is ChatContentBlock.Divider -> {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    )
                                }
                                is ChatContentBlock.Quote -> QuoteBlock(text = block.text)
                                is ChatContentBlock.ListItems -> MarkdownListBlock(entries = block.entries)
                                is ChatContentBlock.Table -> MarkdownTableBlock(table = block)
                                is ChatContentBlock.Code -> {
                                    CodeBlockCard(
                                        language = block.language,
                                        code = block.code,
                                        title = block.title,
                                        onCopy = { code -> onCopyText("DroidNux Code", code) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // A failed answer is labelled, never shown as a normal reply (E7 shipped a stale
            // GPU-garbled answer with no indication that the guard had rejected it).
            if (!message.isUser && !message.qualityOk) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.testTag("ai_chat_quality_warning"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.ai_chat_quality_warning,
                            message.qualityIssues ?: stringResource(R.string.ai_answer_quality_unknown),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Message metadata + quick copy action bar; long backend/stat pills wrap safely.
            ResponsiveActionRow(
                spacing = 6.dp,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                if (message.text.isNotEmpty() && (!message.isUser || message.text.length > 18)) {
                    Surface(
                        onClick = {
                            onCopyText("DroidNux Chat", message.text)
                            copiedFull = true
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (copiedFull) Icons.Filled.Check else DroidNuxIcons.Copy,
                                contentDescription = stringResource(R.string.action_copy),
                                tint = if (copiedFull) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (copiedFull) {
                                    stringResource(R.string.ai_copied_label)
                                } else {
                                    stringResource(R.string.action_copy)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copiedFull) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                // E27: backend + generation stats as tidy pills (dot colour = compute path),
                // matching the copy chip so the whole metadata row reads as one unit.
                if (!message.isUser && message.backend != null) {
                    val backendText = message.backend
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.testTag("ai_chat_backend_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            backendText.contains("GPU") -> MaterialTheme.colorScheme.primary
                                            backendText.contains("API") -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    ),
                            )
                            Text(
                                text = backendText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (!message.stats.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = message.stats,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    onCopy: (String) -> Unit,
    title: String = "",
) {
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500L)
            copied = false
        }
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        // E27: a fence title (usually a file name from an agent-style answer)
                        // leads the header; otherwise the language label as before.
                        text = when {
                            title.isNotBlank() -> title
                            language.isNotBlank() -> language.uppercase(Locale.US)
                            else -> "CODE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        onClick = {
                            onCopy(code)
                            copied = true
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Filled.Check else DroidNuxIcons.Copy,
                                contentDescription = stringResource(R.string.ai_copy_code),
                                tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (copied) {
                                    stringResource(R.string.ai_copied_label)
                                } else {
                                    stringResource(R.string.ai_copy_code)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            SelectionContainer {
                Text(
                    text = code,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun QuoteBlock(text: String) {
    val linkColor = MaterialTheme.colorScheme.primary
    val styled = remember(text, linkColor) { formatInlineMarkdown(text, linkColor) }
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                text = styled,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp, fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MarkdownListBlock(entries: List<ChatContentBlock.ListEntry>) {
    val linkColor = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        entries.forEach { entry ->
            val styled = remember(entry.text, linkColor) { formatInlineMarkdown(entry.text, linkColor) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = if (entry.ordered) "${entry.number ?: ""}." else "•",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(22.dp),
                )
                SelectionContainer(modifier = Modifier.weight(1f)) {
                    Text(
                        text = styled,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableBlock(table: ChatContentBlock.Table) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                table.header.forEach { cell ->
                    Text(
                        text = cell,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(min = 72.dp),
                    )
                }
            }
            table.rows.forEach { row ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    row.forEach { cell ->
                        Text(
                            text = cell,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            maxLines = 2,
                            modifier = Modifier.widthIn(min = 72.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline Markdown -> styled text (E26): `***bold-italic***`, `**bold**`, `*italic*`,
 * `~~strike~~`, `` `code` `` and `[label](url)` links. Nested markers recurse; unclosed
 * markers render literally so live-streamed text never loses characters.
 */
private fun formatInlineMarkdown(raw: String, linkColor: Color): AnnotatedString =
    buildAnnotatedString { appendInlineMarkdown(raw, linkColor) }

private fun AnnotatedString.Builder.appendInlineMarkdown(raw: String, linkColor: Color) {
    var i = 0
    while (i < raw.length) {
        when {
            raw.startsWith("***", i) || raw.startsWith("___", i) -> {
                val marker = raw.substring(i, i + 3)
                val end = raw.indexOf(marker, i + 3)
                if (end > i + 3) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    appendInlineMarkdown(raw.substring(i + 3, end), linkColor)
                    pop()
                    i = end + 3
                } else {
                    append(marker)
                    i += 3
                }
            }
            raw.startsWith("**", i) -> {
                val end = raw.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    appendInlineMarkdown(raw.substring(i + 2, end), linkColor)
                    pop()
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            raw.startsWith("~~", i) -> {
                val end = raw.indexOf("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    appendInlineMarkdown(raw.substring(i + 2, end), linkColor)
                    pop()
                    i = end + 2
                } else {
                    append("~~")
                    i += 2
                }
            }
            raw[i] == '`' -> {
                val end = raw.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium))
                    append(raw.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }
            raw[i] == '*' && i + 1 < raw.length && raw[i + 1] != ' ' && raw[i + 1] != '\n' && raw[i + 1] != '*' -> {
                var end = -1
                var j = i + 1
                while (j < raw.length) {
                    if (raw[j] == '*' && raw[j - 1] != ' ' && raw[j - 1] != '\n' && !raw.startsWith("**", j)) {
                        end = j
                        break
                    }
                    j++
                }
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendInlineMarkdown(raw.substring(i + 1, end), linkColor)
                    pop()
                    i = end + 1
                } else {
                    append('*')
                    i++
                }
            }
            raw[i] == '[' -> {
                val close = raw.indexOf("](", i + 1)
                val endParen = if (close > i + 1) raw.indexOf(')', close + 2) else -1
                if (close > i + 1 && endParen > close + 2) {
                    pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    append(raw.substring(i + 1, close))
                    pop()
                    i = endParen + 1
                } else {
                    append('[')
                    i++
                }
            }
            else -> {
                append(raw[i])
                i++
            }
        }
    }
}

/** E26: fixed-anchor pill shell for one status-strip stat (stable width, no jumping). */
@Composable
private fun StatPill(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
/**
 * One `label value` pair whose value cross-fades when it changes.
 *
 * The 0.5.8-m4 header printed a pre-formatted `Ctx 8K · Out 1K` string, so a context change made the
 * whole caption flicker and both numbers sat on the same side. Numbers now animate individually and
 * the pair is split to the two edges of the row (owner request).
 */
@Composable
private fun AnimatedStatValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight: FontWeight = FontWeight.Medium,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
        AnimatedContent(
            targetState = value,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "stat-$label",
        ) { current ->
            Text(
                text = current,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                fontWeight = fontWeight,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One-tap combination of the four sampling knobs shown in the sheet. */
private data class SamplingPreset(
    val labelRes: Int,
    val temp: Float,
    val k: Int,
    val p: Float,
    val r: Float,
)

/**
 * Everything the settings sheet can change, collected so the sheet keeps one apply action.
 */
private data class AiChatSettingsDraft(
    val contextSize: Int,
    val maxOutputTokens: Int,
    val temperature: Float,
    val topK: Int,
    val topP: Float,
    val repeatPenalty: Float,
    val threads: Int,
    val systemPrompt: String,
    val reloadModel: Boolean,
)

@Composable
private fun AiChatSettingsSheetContent(
    state: MainUiState,
    onApply: (AiChatSettingsDraft) -> Unit,
    onPromptPolicyChange: (io.droidnux.core.ai.AssistantPrompt.Policy) -> Unit,
    onUnloadModel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRuntime: () -> Unit,
    onSetNetworkOptIn: (Boolean) -> Unit = {},
    onUpdateRemoteChat: (providerId: String, model: String, baseUrl: String, apiKey: String, enabled: Boolean) -> Unit = { _, _, _, _, _ -> },
    onFetchRemoteModels: (providerId: String, baseUrl: String, apiKey: String) -> Unit = { _, _, _ -> },
    onLoadRemoteKeys: (String) -> Unit = {},
    onAddRemoteKey: (String, String) -> Unit = { _, _ -> },
    onRemoveRemoteKey: (String, Int) -> Unit = { _, _ -> },
) {
    var showUnloadConfirm by remember { mutableStateOf(false) }
    var ctxText by remember { mutableStateOf(state.settings.aiContextSize.toString()) }
    var outText by remember { mutableStateOf(state.settings.aiMaxOutputTokens.toString()) }
    var temperature by remember { mutableFloatStateOf(state.settings.aiTemperature) }
    var topK by remember { mutableFloatStateOf(state.settings.aiTopK.toFloat()) }
    var topP by remember { mutableFloatStateOf(state.settings.aiTopP) }
    var repeatPenalty by remember { mutableFloatStateOf(state.settings.aiRepeatPenalty) }
    var threads by remember { mutableIntStateOf(state.settings.aiThreads) }
    var sysPrompt by remember { mutableStateOf(state.settings.aiSystemPrompt) }
    // E17 remote-provider drafts (saved by their own button; the key field starts from the
    // stored value so saving without typing keeps it, and an empty field clears it).
    var remoteProviderId by remember(state.settings.remoteProviderId) { mutableStateOf(state.settings.remoteProviderId) }
    var remoteModelDraft by remember(state.settings.remoteModelName) { mutableStateOf(state.settings.remoteModelName) }
    var remoteBaseUrlDraft by remember(state.settings.remoteBaseUrl) { mutableStateOf(state.settings.remoteBaseUrl) }
    var remoteApiKeyDraft by remember(state.settings.remoteApiKey) { mutableStateOf(state.settings.remoteApiKey) }
    var newRemoteKeyDraft by remember { mutableStateOf("") }
    var remoteEnabledDraft by remember(state.settings.remoteChatEnabled) { mutableStateOf(state.settings.remoteChatEnabled) }
    val remotePresetDraft = remember(remoteProviderId) { RemoteChatProviders.byId(remoteProviderId) }
    // E19: providers and fetched models live behind single-line selectors (the old wall of
    // provider chips was the complaint) — the chosen value stays collapsed on one line.
    var showProviderPicker by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    val fetchedModels = if (state.remoteModelsProviderId == remoteProviderId) state.remoteModels else emptyList()
    val detectedProviderId = remember(remoteApiKeyDraft) {
        RemoteChatProviders.detectProviderIdFromApiKey(remoteApiKeyDraft)
    }
    // E24: the key-ring editor follows the draft provider selection.
    LaunchedEffect(remoteProviderId) {
        onLoadRemoteKeys(remoteProviderId)
    }

    // Selecting a provider auto-fills its endpoint when the field is blank or still holds the
    // previous provider's URL; a hand-typed custom endpoint is never overwritten.
    fun selectProvider(presetId: String) {
        val next = RemoteChatProviders.byId(presetId)
        val previous = remotePresetDraft
        remoteProviderId = presetId
        if (remoteBaseUrlDraft.isBlank() ||
            remoteBaseUrlDraft.trim().trimEnd('/') == previous.baseUrl.trimEnd('/')
        ) {
            remoteBaseUrlDraft = next.baseUrl
        }
    }

    val parsedCtx = ctxText.toIntOrNull()?.coerceIn(AppSettings.MIN_AI_CONTEXT_SIZE, AppSettings.MAX_AI_CONTEXT_SIZE)
        ?: state.settings.aiContextSize
    val parsedOut = outText.toIntOrNull()?.coerceIn(AppSettings.MIN_AI_MAX_OUTPUT_TOKENS, AppSettings.MAX_AI_MAX_OUTPUT_TOKENS)
        ?: state.settings.aiMaxOutputTokens
    val needsReload = state.loadedLlamaModelId != null &&
        (parsedCtx != state.settings.aiContextSize || threads != state.settings.aiThreads)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.ai_chat_settings_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        // Loaded model + the single Unload action for the chat side. The Models tab keeps its own
        // Unload button for the model list; this one exists because the header button was removed so
        // that every control lives in exactly one place.
        val loadedModelName = state.loadedLlamaModelName
            ?.takeIf { it.isNotBlank() }
            ?: state.loadedLlamaModelId.orEmpty()
        // E17: prefer the structured backend of the live handle; the summary parse is a fallback.
        val loadedBackend = if (state.loadedBackendIsGpu) {
            ChatStatusText.messageBackendLabel(io.droidnux.core.ai.ChatBackend.GPU)
        } else {
            parseLoadedBackend(state.loadedLlamaSummary)
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.ai_chat_loaded_model_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                if (state.loadedLlamaModelId == null) {
                    Text(
                        text = stringResource(R.string.ai_chat_loaded_model_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = loadedModelName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("ai_chat_loaded_model_name"),
                    )
                    Text(
                        text = ChatStatusText.contextAndOutput(
                            if (state.loadedLlamaContextSize > 0) state.loadedLlamaContextSize else state.settings.aiContextSize,
                            state.settings.aiMaxOutputTokens,
                        ) + " · " + loadedBackend,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.loadedLlamaSummary.isNotBlank()) {
                        Text(
                            text = state.loadedLlamaSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    // Last-generation pipeline diagnostics: the prompt the model actually received and the
                    // model's own top-5 logits for the first token. This is what makes a garbage answer
                    // diagnosable from the phone instead of from a guess.
                    if (state.lastLlmDiagnostics.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.ai_pipeline_diagnostics_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        SelectionContainer {
                            Text(
                                text = state.lastLlmDiagnostics,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("ai_pipeline_diagnostics"),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showUnloadConfirm = true },
                        enabled = !state.isLoadingLlama && !state.isGeneratingText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_chat_unload_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.ai_llm_unload_button),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        // E17 online section: the master opt-in gates every network path (remote chat + model
        // store). Default OFF keeps the app fully offline; the sections below only appear when
        // the user deliberately turns it on.
        HorizontalDivider()
        SettingsSectionHeader(
            title = stringResource(R.string.ai_online_section),
            subtitle = null,
        )
        ResponsiveTrailingRow(
            minLeadingWidth = 180.dp,
            minTrailingWidth = 56.dp,
            leading = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.ai_online_master_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.ai_online_master_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            trailing = {
                Switch(
                    checked = state.settings.networkOptIn,
                    onCheckedChange = onSetNetworkOptIn,
                    modifier = Modifier.testTag("ai_network_optin_switch"),
                )
            },
        )
        if (state.settings.networkOptIn) {
            ResponsiveTrailingRow(
                minLeadingWidth = 180.dp,
                minTrailingWidth = 56.dp,
                leading = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.ai_remote_enabled_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = stringResource(R.string.ai_remote_enabled_helper),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                trailing = {
                    Switch(
                        checked = remoteEnabledDraft,
                        onCheckedChange = { remoteEnabledDraft = it },
                        modifier = Modifier.testTag("ai_remote_enabled_switch"),
                    )
                },
            )
            Text(
                text = stringResource(R.string.ai_remote_provider_label),
                style = MaterialTheme.typography.labelLarge,
            )
            OutlinedButton(
                onClick = { showProviderPicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_provider_button"),
            ) {
                Text(
                    text = remotePresetDraft.displayName + "  ▾",
                    modifier = Modifier.weight(1f),
                )
            }
            if (remotePresetDraft.hint.isNotEmpty()) {
                Text(
                    text = remotePresetDraft.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                value = remoteBaseUrlDraft,
                onValueChange = { remoteBaseUrlDraft = it.take(300) },
                label = { Text(stringResource(R.string.ai_remote_base_url_label)) },
                placeholder = { Text(remotePresetDraft.baseUrl) },
                supportingText = { Text(stringResource(R.string.ai_remote_base_url_helper)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_base_url_field"),
            )
            OutlinedTextField(
                value = remoteApiKeyDraft,
                onValueChange = { remoteApiKeyDraft = it.take(512) },
                label = { Text(stringResource(R.string.ai_remote_api_key_label)) },
                supportingText = {
                    Text(
                        if (remoteApiKeyDraft.isBlank()) {
                            stringResource(R.string.ai_remote_api_key_empty)
                        } else {
                            stringResource(R.string.ai_remote_api_key_set)
                        },
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_api_key_field"),
            )
            if (detectedProviderId != null && detectedProviderId != remoteProviderId) {
                TextButton(
                    onClick = { selectProvider(detectedProviderId) },
                    modifier = Modifier.testTag("ai_remote_detected_provider"),
                ) {
                    Text(
                        stringResource(
                            R.string.ai_remote_detected,
                            RemoteChatProviders.byId(detectedProviderId).displayName,
                        ),
                    )
                }
            }
            // E24 key ring: several keys per provider with automatic failsafe rotation.
            // The editor edits the DRAFT provider's ring; the plain key field above remains
            // the legacy single key (saved by the Save button and auto-joined to the ring).
            Text(
                text = stringResource(R.string.ai_remote_keys_title, remotePresetDraft.displayName),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("ai_remote_keys_title"),
            )
            Text(
                text = stringResource(R.string.ai_remote_keys_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val ringEntries = if (state.remoteKeyProviderId == remoteProviderId) {
                state.remoteKeyEntries
            } else {
                emptyList()
            }
            if (ringEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_remote_keys_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ringEntries.forEachIndexed { index, entry ->
                    val coolingMinutes = ((entry.cooldownUntilEpochMs - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0L)
                    ResponsiveTrailingRow(
                        modifier = Modifier.testTag("ai_remote_key_row_$index"),
                        minLeadingWidth = 140.dp,
                        minTrailingWidth = 48.dp,
                        leading = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = entry.maskedLabel(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = if (coolingMinutes > 0L) {
                                        stringResource(R.string.ai_remote_key_cooldown, coolingMinutes)
                                    } else {
                                        stringResource(R.string.ai_remote_key_ready)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (coolingMinutes > 0L) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        },
                        trailing = {
                            IconButton(
                                onClick = { onRemoveRemoteKey(remoteProviderId, index) },
                                modifier = Modifier.testTag("ai_remote_key_remove_$index"),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.ai_remote_key_remove),
                                )
                            }
                        },
                    )
                }
            }
            ResponsiveTwoColumn(
                spacing = 8.dp,
                first = {
                    OutlinedTextField(
                        value = newRemoteKeyDraft,
                        onValueChange = { newRemoteKeyDraft = it.take(512) },
                        label = { Text(stringResource(R.string.ai_remote_key_add_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_remote_key_add_field"),
                    )
                },
                second = {
                    Button(
                        onClick = {
                            onAddRemoteKey(remoteProviderId, newRemoteKeyDraft)
                            newRemoteKeyDraft = ""
                        },
                        enabled = newRemoteKeyDraft.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_remote_key_add_button"),
                    ) {
                        Text(stringResource(R.string.ai_remote_key_add_button))
                    }
                },
            )
            OutlinedButton(
                onClick = { onFetchRemoteModels(remoteProviderId, remoteBaseUrlDraft, remoteApiKeyDraft) },
                enabled = !state.remoteModelsLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_fetch_models"),
            ) {
                Text(
                    if (state.remoteModelsLoading) {
                        stringResource(R.string.ai_remote_fetching)
                    } else {
                        stringResource(R.string.ai_remote_fetch_models)
                    },
                )
            }
            when {
                state.remoteModelsLoading -> Text(
                    text = stringResource(R.string.ai_remote_fetching),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.remoteModelsError.isNotBlank() -> Text(
                    text = state.remoteModelsError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("ai_remote_models_error"),
                )
                fetchedModels.isNotEmpty() -> Text(
                    text = stringResource(R.string.ai_remote_models_count, fetchedModels.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (fetchedModels.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showModelPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_remote_model_picker_button"),
                ) {
                    Text(
                        text = remoteModelDraft.ifBlank { remotePresetDraft.defaultModel }
                            .ifBlank { stringResource(R.string.ai_remote_model_pick) } + "  ▾",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            OutlinedTextField(
                value = remoteModelDraft,
                onValueChange = { remoteModelDraft = it.take(120) },
                label = { Text(stringResource(R.string.ai_remote_model_optional_label)) },
                placeholder = { Text(remotePresetDraft.defaultModel.ifBlank { stringResource(R.string.ai_remote_model_hint) }) },
                supportingText = { Text(stringResource(R.string.ai_remote_model_optional_helper)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_model_field"),
            )
            Text(
                text = stringResource(R.string.ai_remote_key_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = {
                    onUpdateRemoteChat(
                        remoteProviderId,
                        remoteModelDraft,
                        remoteBaseUrlDraft,
                        remoteApiKeyDraft,
                        remoteEnabledDraft,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_remote_save_button"),
            ) {
                Text(stringResource(R.string.ai_remote_save))
            }
            if (showProviderPicker) {
                AlertDialog(
                    onDismissRequest = { showProviderPicker = false },
                    title = { Text(stringResource(R.string.ai_remote_provider_label)) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            RemoteChatProviders.presets.forEach { preset ->
                                TextButton(
                                    onClick = {
                                        selectProvider(preset.id)
                                        showProviderPicker = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_remote_provider_${preset.id}"),
                                ) {
                                    Text(
                                        text = (if (preset.id == remoteProviderId) "✓  " else "") + preset.displayName,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showProviderPicker = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
            if (showModelPicker) {
                AlertDialog(
                    onDismissRequest = { showModelPicker = false },
                    title = { Text(stringResource(R.string.ai_remote_model_pick)) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            fetchedModels.forEach { modelId ->
                                TextButton(
                                    onClick = {
                                        remoteModelDraft = modelId
                                        showModelPicker = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_remote_model_$modelId"),
                                ) {
                                    Text(
                                        text = (if (modelId == remoteModelDraft) "✓  " else "") + modelId,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showModelPicker = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
        } else {
            Text(
                text = stringResource(R.string.ai_online_off_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // E27 (owner): with remote (API) chat drafted on, the local-model sections
        // collapse behind this one row so the sheet stays short; tap to expand again.
        var localSectionsExpanded by remember(remoteEnabledDraft) { mutableStateOf(!remoteEnabledDraft) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.ai_local_sections_header),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { localSectionsExpanded = !localSectionsExpanded }) {
                Icon(
                    imageVector = if (localSectionsExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.ai_local_sections_header),
                )
            }
        }
        if (localSectionsExpanded) {
        SettingsSectionHeader(
            title = stringResource(R.string.ai_output_section),
            subtitle = null,
        )

        // Context Window (2K up to 1M + custom, auto-clamped to model n_ctx_train & RAM)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.ai_context_window_label),
                style = MaterialTheme.typography.labelLarge,
            )
            if (state.loadedLlamaTrainContext > 0) {
                Text(
                    text = "Loaded: ${ChatMarkdownParser.formatContextLabel(state.loadedLlamaContextSize)} • Model max: ${ChatMarkdownParser.formatContextLabel(state.loadedLlamaTrainContext)} (${state.loadedLlamaTrainContext} tok)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = stringResource(R.string.ai_context_cap_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppSettings.AI_CONTEXT_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = parsedCtx == preset,
                        onClick = { ctxText = preset.toString() },
                        label = { Text(ChatMarkdownParser.formatContextLabel(preset)) },
                    )
                }
            }
            OutlinedTextField(
                value = ctxText,
                onValueChange = { s -> ctxText = s.filter { it.isDigit() }.take(7) },
                label = { Text(stringResource(R.string.ai_custom_tokens_label)) },
                supportingText = { Text("256 – 1,048,576 (1M)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        HorizontalDivider()

        // Max Output Tokens (256 up to 32K presets + custom up to 1M)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.ai_llm_max_tokens_label),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppSettings.AI_OUTPUT_TOKEN_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = parsedOut == preset,
                        onClick = { outText = preset.toString() },
                        label = { Text(ChatMarkdownParser.formatContextLabel(preset)) },
                    )
                }
            }
            OutlinedTextField(
                value = outText,
                onValueChange = { s -> outText = s.filter { it.isDigit() }.take(7) },
                label = { Text(stringResource(R.string.ai_custom_max_output_label)) },
                supportingText = { Text("8 – 1,048,576 (capped to free context)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        HorizontalDivider()

        SettingsSectionHeader(
            title = stringResource(R.string.ai_sampling_section),
            subtitle = stringResource(R.string.ai_sampling_section_note),
        )

        // Temperature: presets for the common cases plus a slider for everything in between.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsValueRow(
                label = stringResource(R.string.ai_temperature_label),
                value = String.format(java.util.Locale.US, "%.2f", temperature),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val labels = listOf(
                    0.0f to "0.0 Precise",
                    0.3f to "0.3 Balanced",
                    0.6f to "0.6 Creative",
                    0.9f to "0.9 Diverse",
                )
                labels.forEach { (value, label) ->
                    FilterChip(
                        selected = kotlin.math.abs(temperature - value) < 0.05f,
                        onClick = { temperature = value },
                        label = { Text(label) },
                    )
                }
            }
            Slider(
                value = temperature,
                onValueChange = { temperature = it.coerceIn(0.0f, 1.5f) },
                valueRange = 0.0f..1.5f,
                steps = 29,
                modifier = Modifier.testTag("ai_temperature_slider"),
            )
        }

        // Top-K
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsValueRow(
                label = stringResource(R.string.ai_top_k_label),
                value = if (topK <= 0f) "off" else topK.toInt().toString(),
            )
            Slider(
                value = topK,
                onValueChange = { topK = it },
                valueRange = 0f..AppSettings.MAX_AI_TOP_K.toFloat(),
                steps = 24,
                modifier = Modifier.testTag("ai_top_k_slider"),
            )
            Text(
                text = stringResource(R.string.ai_top_k_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Top-P
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsValueRow(
                label = stringResource(R.string.ai_top_p_label),
                value = String.format(java.util.Locale.US, "%.2f", topP),
            )
            Slider(
                value = topP,
                onValueChange = { topP = it.coerceIn(0.05f, 1.0f) },
                valueRange = 0.05f..1.0f,
                steps = 18,
                modifier = Modifier.testTag("ai_top_p_slider"),
            )
            Text(
                text = stringResource(R.string.ai_top_p_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Repetition penalty
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsValueRow(
                label = stringResource(R.string.ai_repeat_penalty_label),
                value = String.format(java.util.Locale.US, "%.2f", repeatPenalty),
            )
            Slider(
                value = repeatPenalty,
                onValueChange = { repeatPenalty = it },
                valueRange = AppSettings.MIN_AI_REPEAT_PENALTY..AppSettings.MAX_AI_REPEAT_PENALTY,
                steps = 9,
                modifier = Modifier.testTag("ai_repeat_penalty_slider"),
            )
            Text(
                text = stringResource(R.string.ai_repeat_penalty_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // One-tap presets: sets all four sampling knobs at once, so a user who does not want to think
        // about top-k still gets a coherent configuration.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val presets = listOf(
                SamplingPreset(R.string.ai_preset_precise, 0.20f, 20, 0.80f, 1.25f),
                SamplingPreset(R.string.ai_preset_balanced, AppSettings.DEFAULT_AI_TEMPERATURE, AppSettings.DEFAULT_AI_TOP_K, AppSettings.DEFAULT_AI_TOP_P, AppSettings.DEFAULT_AI_REPEAT_PENALTY),
                SamplingPreset(R.string.ai_preset_creative, 0.80f, 60, 0.95f, 1.10f),
            )
            presets.forEach { preset ->
                val selected = kotlin.math.abs(temperature - preset.temp) < 0.05f &&
                    topK.toInt() == preset.k &&
                    kotlin.math.abs(topP - preset.p) < 0.02f
                FilterChip(
                    selected = selected,
                    onClick = {
                        temperature = preset.temp
                        topK = preset.k.toFloat()
                        topP = preset.p
                        repeatPenalty = preset.r
                    },
                    label = { Text(stringResource(preset.labelRes)) },
                )
            }
        }

        TextButton(
            onClick = {
                temperature = AppSettings.DEFAULT_AI_TEMPERATURE
                topK = AppSettings.DEFAULT_AI_TOP_K.toFloat()
                topP = AppSettings.DEFAULT_AI_TOP_P
                repeatPenalty = AppSettings.DEFAULT_AI_REPEAT_PENALTY
                threads = AppSettings.DEFAULT_AI_THREADS
            },
            modifier = Modifier.testTag("ai_sampling_reset"),
        ) {
            Text(stringResource(R.string.ai_sampling_reset))
        }

        HorizontalDivider()

        SettingsSectionHeader(
            title = stringResource(R.string.ai_performance_section),
            subtitle = null,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.ai_threads_label),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppSettings.AI_THREAD_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = threads == preset,
                        onClick = { threads = preset },
                        label = { Text(if (preset == 0) "Auto" else "$preset") },
                    )
                }
            }
        }

        HorizontalDivider()

        // Honest Inference Backend Selector
            val accelLoadedOnGpu = state.loadedLlamaModelId != null && state.loadedBackendIsGpu
            val accelLoadedOnCpu = state.loadedLlamaModelId != null && !state.loadedBackendIsGpu
            val accelGpuTripped = state.gpuOffloadState.startsWith("TRIPPED")
            val accelGpuBadge = when {
                !state.llamaGpuOffloadBundled -> "NOT BUNDLED"
                !state.llamaGpuOffload -> "NO DEVICE"
                accelLoadedOnGpu -> "ACTIVE"
                accelGpuTripped && accelLoadedOnCpu -> "FALLBACK"
                accelGpuTripped -> "LATCHED"
                state.aiGpuOffloadEnabled -> "READY"
                else -> "OFF"
            }
            val accelGpuBadgeColor = if (accelGpuBadge == "ACTIVE") {
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            } else if (accelGpuBadge == "FALLBACK" || accelGpuBadge == "LATCHED") {
                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
            val accelCpuBadge = when {
                accelLoadedOnCpu -> "ACTIVE"
                !state.llamaRuntimeAvailable -> "MISSING"
                else -> "READY"
            }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.ai_runtime_selector_title),
                style = MaterialTheme.typography.labelLarge,
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ResponsiveTrailingRow(
                    modifier = Modifier.padding(10.dp),
                    minLeadingWidth = 160.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("CPU • llama.cpp v1.2.0", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    accelLoadedOnGpu -> "Fallback engine — CPU takes over automatically if GPU fails."
                                    accelLoadedOnCpu -> "Active on-device engine (NEON/DotProd)"
                                    else -> "Local engine — a loaded model runs here or on GPU per the auto priority below."
                                },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailing = {
                        StatusBadge(
                            label = accelCpuBadge,
                            containerColor = if (accelCpuBadge == "ACTIVE") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (accelCpuBadge == "ACTIVE") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ResponsiveTrailingRow(
                    modifier = Modifier.padding(10.dp),
                    minLeadingWidth = 160.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("GPU • Vulkan (ggml-vulkan)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (state.llamaGpuOffloadBundled) {
                                    "ggml-vulkan is bundled in this build. Offload is opt-in per model load and guarded by a crash latch."
                                } else {
                                    stringResource(R.string.ai_gpu_not_bundled_note)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.gpuOffloadReason.isNotBlank()) {
                                Text(
                                    text = state.gpuOffloadReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (state.llamaGpuOffloadBundled) {
                                Text(
                                    when {
                                        accelLoadedOnGpu -> "ACTIVE — the loaded model is running on ggml-vulkan right now."
                                        accelGpuTripped && accelLoadedOnCpu -> "Previous GPU attempt failed its coherence check — this session fell back to CPU."
                                        state.aiGpuOffloadEnabled -> "Auto-acceleration ON (AI → Models): GPU is tried first, CPU on failure."
                                        else -> "Auto-acceleration OFF — generation runs on CPU."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    trailing = {
                        StatusBadge(
                            label = accelGpuBadge,
                            containerColor = accelGpuBadgeColor.first,
                            contentColor = accelGpuBadgeColor.second,
                        )
                    },
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ResponsiveTrailingRow(
                    modifier = Modifier.padding(10.dp),
                    minLeadingWidth = 160.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("NPU • Qualcomm QNN / LiteRT", style = MaterialTheme.typography.bodyMedium)
                            Text("Vendor SDK unbundled • NNAPI excluded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    trailing = {
                        StatusBadge("UNAVAILABLE", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
            }
            Text(
                text = stringResource(R.string.ai_accel_priority_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onOpenRuntime) {
                Text(stringResource(R.string.ai_open_hardware_runtime))
            }
        }

        SettingsSectionHeader(
            title = stringResource(R.string.ai_behaviour_section),
            subtitle = null,
        )

        // Open vs guarded assistant. OPEN is the default and the app adds no rules of its own: if the
        // checkpoint declines, that is the model's decision, not the software's.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.ai_prompt_policy_label),
                style = MaterialTheme.typography.labelLarge,
            )
            ResponsiveActionRow(spacing = 6.dp) {
                FilterChip(
                    selected = state.settings.aiPromptPolicy ==
                        io.droidnux.core.ai.AssistantPrompt.Policy.OPEN,
                    onClick = { onPromptPolicyChange(io.droidnux.core.ai.AssistantPrompt.Policy.OPEN) },
                    label = { Text(stringResource(R.string.ai_prompt_policy_open)) },
                    modifier = Modifier.testTag("ai_prompt_policy_open"),
                )
                FilterChip(
                    selected = state.settings.aiPromptPolicy ==
                        io.droidnux.core.ai.AssistantPrompt.Policy.GUARDED,
                    onClick = { onPromptPolicyChange(io.droidnux.core.ai.AssistantPrompt.Policy.GUARDED) },
                    label = { Text(stringResource(R.string.ai_prompt_policy_guarded)) },
                    modifier = Modifier.testTag("ai_prompt_policy_guarded"),
                )
            }
            Text(
                text = stringResource(
                    if (state.settings.aiPromptPolicy ==
                        io.droidnux.core.ai.AssistantPrompt.Policy.OPEN
                    ) {
                        R.string.ai_prompt_policy_open_helper
                    } else {
                        R.string.ai_prompt_policy_guarded_helper
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedTextField(
            value = sysPrompt,
            onValueChange = { sysPrompt = it.take(AppSettings.MAX_AI_SYSTEM_PROMPT_CHARS) },
            label = { Text(stringResource(R.string.ai_system_prompt_label)) },
            placeholder = { Text(stringResource(R.string.ai_prompt_placeholder)) },
            supportingText = { Text(stringResource(R.string.ai_prompt_helper)) },
            maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.ai_answer_language_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        }
        ResponsiveActionRow {
            OutlinedButton(
                onClick = onDismiss,
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    // E27 (owner E25 report): the primary button persists the remote draft
                    // too — toggling "Use remote chat" and tapping Apply/Save must be
                    // enough; previously only the remote section's own small Save did.
                    onUpdateRemoteChat(
                        remoteProviderId,
                        remoteModelDraft,
                        remoteBaseUrlDraft,
                        remoteApiKeyDraft,
                        remoteEnabledDraft,
                    )
                    onApply(
                        AiChatSettingsDraft(
                            contextSize = parsedCtx,
                            maxOutputTokens = parsedOut,
                            temperature = temperature,
                            topK = topK.toInt(),
                            topP = topP,
                            repeatPenalty = repeatPenalty,
                            threads = threads,
                            systemPrompt = sysPrompt,
                            reloadModel = needsReload,
                        ),
                    )
                },
            ) {
                Text(
                    if (needsReload) {
                        stringResource(R.string.ai_apply_reload_button)
                    } else {
                        stringResource(R.string.ai_apply_save_button)
                    },
                )
            }
        }
    }

    if (showUnloadConfirm) {
        AlertDialog(
            onDismissRequest = { showUnloadConfirm = false },
            title = { Text(stringResource(R.string.ai_chat_unload_confirm_title)) },
            text = { Text(stringResource(R.string.ai_chat_unload_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnloadConfirm = false
                        onUnloadModel()
                    },
                ) {
                    Text(stringResource(R.string.ai_llm_unload_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnloadConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** Reads `backend=...` out of the native model summary; falls back to an honest unknown label. */
internal fun parseLoadedBackend(summary: String): String {
    val raw = summary.substringAfter("backend=", "").substringBefore(';').trim()
    return when {
        raw.startsWith("GPU") -> raw
        raw == "CPU" -> "CPU"
        else -> "backend unknown"
    }
}

@Composable
private fun AiModelsTab(
    state: MainUiState,
    selectedModality: ModelModality,
    onSelectModality: (ModelModality) -> Unit,
    onImportClick: () -> Unit,
    onLoadModel: (String) -> Unit,
    onUnloadModel: () -> Unit,
    onVerifyModel: (String) -> Unit,
    onRemoveModel: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRuntime: () -> Unit,
    onToggleGpuOffload: (Boolean) -> Unit = {},
    onResetGpuLatch: () -> Unit = {},
) {
    val usedBytes = state.registeredModels.sumOf { it.sizeBytes }
    val quotaRatio = if (state.effectiveModelQuotaBytes > 0L) {
        (usedBytes.toFloat() / state.effectiveModelQuotaBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_platform_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            DroidNuxCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_model_storage_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.ai_manage_quota))
                    }
                }
                LinearProgressIndicator(
                    progress = { quotaRatio },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = buildString {
                        append("${state.registeredModels.size} models • ${formatBytes(usedBytes)} / ${formatBytes(state.effectiveModelQuotaBytes)}")
                        if (state.settings.modelStorageQuotaMb == 0L) append(" (Auto)")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ResponsiveActionRow(spacing = 6.dp) {
                    ModelModality.entries.forEach { mod ->
                        FilterChip(
                            selected = selectedModality == mod,
                            onClick = { onSelectModality(mod) },
                            label = { Text(mod.name) },
                        )
                    }
                }
                Button(
                    onClick = onImportClick,
                    enabled = !state.isImportingModel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_import_model_button"),
                ) {
                    Text(
                        if (state.isImportingModel) {
                            stringResource(R.string.ai_importing_label)
                        } else {
                            stringResource(R.string.ai_import_button)
                        },
                    )
                }
            }
        }

        if (state.registeredModels.isNotEmpty()) {
            items(state.registeredModels, key = { it.id }) { model ->
                val hdr = model.ggufHeader
                val isLoaded = state.loadedLlamaModelId == model.id
                val canLoadInLlama = model.format == ModelFormat.GGUF &&
                    (hdr == null || hdr.isLlamaLoadable)
                DroidNuxCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = model.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        StatusBadge(
                            label = when (hdr?.category) {
                                GgufModelCategory.DIFFUSION_SD -> "DIFFUSION"
                                GgufModelCategory.VLM_MMPROJ -> "MMPROJ"
                                GgufModelCategory.EMBEDDING -> "EMBEDDING"
                                GgufModelCategory.LLM -> "LLM"
                                else -> model.format.name
                            },
                            containerColor = when (hdr?.category) {
                                GgufModelCategory.DIFFUSION_SD, GgufModelCategory.VLM_MMPROJ ->
                                    MaterialTheme.colorScheme.tertiaryContainer
                                GgufModelCategory.LLM, GgufModelCategory.EMBEDDING ->
                                    MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when (hdr?.category) {
                                GgufModelCategory.DIFFUSION_SD, GgufModelCategory.VLM_MMPROJ ->
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                GgufModelCategory.LLM, GgufModelCategory.EMBEDDING ->
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    KeyValueRow("Size", formatBytes(model.sizeBytes))
                    KeyValueRow("SHA-256", "${model.sha256.take(16)}… • ${model.provenanceStatus.name}")
                    hdr?.let {
                        val arch = it.architecture?.let { a -> "arch=$a • " }.orEmpty()
                        KeyValueRow("GGUF", "v${it.version} • ${arch}tensors=${it.tensorCount} • kv=${it.metadataKvCount}")
                    }
                    Text(
                        text = model.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ResponsiveActionRow {
                        if (isLoaded) {
                            OutlinedButton(onClick = onUnloadModel) {
                                Text(stringResource(R.string.ai_llm_unload_button))
                            }
                        } else if (model.format == ModelFormat.GGUF) {
                            Button(
                                onClick = { onLoadModel(model.id) },
                                enabled = canLoadInLlama && state.llamaRuntimeAvailable && !state.isLoadingLlama && !state.isGeneratingText,
                            ) {
                                Text(
                                    if (canLoadInLlama) {
                                        stringResource(R.string.ai_llm_load_button)
                                    } else {
                                        stringResource(R.string.ai_model_unsupported_runtime)
                                    },
                                )
                            }
                        }
                        FilledTonalButton(onClick = { onVerifyModel(model.id) }) {
                            Text(stringResource(R.string.ai_verify_button))
                        }
                        TextButton(onClick = { onRemoveModel(model.id) }) {
                            Text(stringResource(R.string.action_delete))
                        }
                    }
                }
            }
        }

        // Honest Compute & Acceleration Runtimes Matrix
        item {
            val accelLoadedOnGpu = state.loadedLlamaModelId != null && state.loadedBackendIsGpu
            val accelLoadedOnCpu = state.loadedLlamaModelId != null && !state.loadedBackendIsGpu
            val accelGpuTripped = state.gpuOffloadState.startsWith("TRIPPED")
            val accelGpuBadge = when {
                !state.llamaGpuOffloadBundled -> "NOT BUNDLED"
                !state.llamaGpuOffload -> "NO DEVICE"
                accelLoadedOnGpu -> "ACTIVE"
                accelGpuTripped && accelLoadedOnCpu -> "FALLBACK"
                accelGpuTripped -> "LATCHED"
                state.aiGpuOffloadEnabled -> "READY"
                else -> "OFF"
            }
            val accelGpuBadgeColor = if (accelGpuBadge == "ACTIVE") {
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            } else if (accelGpuBadge == "FALLBACK" || accelGpuBadge == "LATCHED") {
                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
            val accelCpuBadge = when {
                accelLoadedOnCpu -> "ACTIVE"
                !state.llamaRuntimeAvailable -> "MISSING"
                else -> "READY"
            }
            SectionHeader(stringResource(R.string.ai_runtime_selector_title))
            DroidNuxCard {
                ResponsiveTrailingRow(
                    minLeadingWidth = 180.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("llama.cpp v1.2.0 (CPU)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    accelLoadedOnGpu -> "Fallback engine — taken over automatically when GPU fails. Local LLM & embeddings (multi-turn, up to 1M ctx clamped to model)."
                                    accelLoadedOnCpu -> "Active local LLM & neural embeddings engine (multi-turn, up to 1M ctx clamped to model)."
                                    else -> "Local LLM & neural embeddings engine — used directly, or as the fallback when GPU fails."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailing = {
                        StatusBadge(
                            label = accelCpuBadge,
                            containerColor = if (accelCpuBadge == "ACTIVE") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else if (accelCpuBadge == "MISSING") {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (accelCpuBadge == "ACTIVE") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else if (accelCpuBadge == "MISSING") {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                )
                HorizontalDivider()
                ResponsiveTrailingRow(
                    minLeadingWidth = 180.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("GPU Vulkan (ggml-vulkan)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    !state.llamaGpuOffloadBundled -> stringResource(R.string.ai_gpu_not_bundled_note)
                                    !state.llamaGpuOffload -> "Backend compiled, but no Vulkan device was registered by ggml."
                                    accelLoadedOnGpu -> "ACTIVE — the loaded model's layers are running on ggml-vulkan right now."
                                    accelGpuTripped && accelLoadedOnCpu -> "Last GPU attempt failed its coherence check; this session is answering on CPU."
                                    state.aiGpuOffloadEnabled -> "Ready — auto-acceleration tries the GPU first on the next model load, CPU on failure."
                                    else -> "Backend compiled and a Vulkan device is registered, but auto-acceleration is off."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailing = {
                        StatusBadge(
                            label = accelGpuBadge,
                            containerColor = accelGpuBadgeColor.first,
                            contentColor = accelGpuBadgeColor.second,
                        )
                    },
                )
                if (state.llamaGpuOffloadBundled) {
                    if (state.gpuOffloadReason.isNotBlank()) {
                        Text(
                            text = state.gpuOffloadReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ResponsiveTrailingRow(
                        minLeadingWidth = 180.dp,
                        minTrailingWidth = 56.dp,
                        leading = {
                            Text(
                                if (state.aiGpuOffloadEnabled) {
                                    "Auto-acceleration: GPU first, CPU fallback (experimental)"
                                } else {
                                    "Auto-acceleration off — generation runs on CPU"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        trailing = {
                            Switch(
                                checked = state.aiGpuOffloadEnabled,
                                onCheckedChange = onToggleGpuOffload,
                                enabled = state.gpuOffloadState == "ALLOWED" ||
                                    state.gpuOffloadState == "DISABLED_BY_USER",
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        },
                    )
                    if (state.gpuOffloadState == "TRIPPED_PREVIOUS_CRASH" ||
                        state.gpuOffloadState == "TRIPPED_PREVIOUS_FAILURE"
                    ) {
                        TextButton(onClick = onResetGpuLatch) {
                            Text("Reset GPU crash latch")
                        }
                    }
                }
                HorizontalDivider()
                ResponsiveTrailingRow(
                    minLeadingWidth = 180.dp,
                    minTrailingWidth = 110.dp,
                    leading = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("NPU (Qualcomm QNN / LiteRT)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Vendor NPU SDK is not bundled; Android NNAPI is excluded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailing = {
                        StatusBadge(
                            label = "UNAVAILABLE",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
                Text(
                    text = stringResource(R.string.ai_accel_priority_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenRuntime) {
                    Text(stringResource(R.string.ai_open_hardware_runtime))
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.ai_adapters_title))
            DroidNuxCard {
                state.inferenceAdapters.forEachIndexed { idx, adapter ->
                    if (idx > 0) HorizontalDivider()
                    ResponsiveTrailingRow(
                        minLeadingWidth = 180.dp,
                        minTrailingWidth = 110.dp,
                        leading = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(adapter.modality.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = adapter.providerLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailing = {
                            StatusBadge(
                                label = if (adapter.available) "READY" else "PLANNED",
                                containerColor = if (adapter.available) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (adapter.available) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AiSearchTab(
    state: MainUiState,
    queryInput: String,
    onQueryChange: (String) -> Unit,
    onRunHash: () -> Unit,
    onRunNeural: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            DroidNuxCard {
                Text(
                    text = stringResource(R.string.ai_workbench_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.ai_workbench_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    label = { Text(stringResource(R.string.ai_query_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ResponsiveTwoColumn(
                    spacing = 8.dp,
                    first = {
                        FilledTonalButton(
                            onClick = onRunHash,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_run_rerank_button"),
                        ) {
                            Text(stringResource(R.string.ai_run_rerank_button))
                        }
                    },
                    second = {
                        Button(
                            onClick = onRunNeural,
                            enabled = state.loadedLlamaModelId != null && !state.isRunningNeuralRerank && !state.isGeneratingText,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.ai_run_neural_rerank_button))
                        }
                    },
                )
                if (state.isRunningNeuralRerank) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (state.lastRankedModeLabel.isNotBlank()) {
                    Text(
                        text = state.lastRankedModeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                state.lastRankedDocs.forEach { doc ->
                    val scoreFmt = String.format(Locale.US, "%.3f", doc.cosineScore)
                    KeyValueRow(doc.title, "$scoreFmt • ${doc.snippet.take(64)}")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** Section title inside the chat settings sheet: one icon-free line plus an optional explanation. */
@Composable
private fun SettingsSectionHeader(title: String, subtitle: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Label            value" row used above every slider so the current number is always readable. */
@Composable
private fun SettingsValueRow(label: String, value: String) {
    ResponsiveTwoColumn(
        spacing = 8.dp,
        first = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        second = {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
