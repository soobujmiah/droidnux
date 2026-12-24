package io.droidnux.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.ChatMessage
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.ai.GgufModelCategory
import io.droidnux.core.ai.ModelFormat
import io.droidnux.core.ai.ModelModality
import java.util.Locale

@Composable
fun AiPlatformScreen(
    state: MainUiState,
    onImportModelUri: (Uri, ModelModality) -> Unit,
    onVerifyModel: (String) -> Unit,
    onRemoveModel: (String) -> Unit,
    onLoadLlamaModel: (String) -> Unit,
    onUnloadLlamaModel: () -> Unit,
    onGenerateLlamaText: (String, Int) -> Unit,
    onCancelLlamaGeneration: () -> Unit,
    onClearChat: () -> Unit = {},
    onRunEmbeddingRerank: (String) -> Unit,
    onRunNeuralRerank: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedModality by remember { mutableStateOf(ModelModality.TEXT) }
    var llmPromptInput by remember { mutableStateOf("") }
    var maxTokens by remember { mutableIntStateOf(128) }
    var queryInput by remember { mutableStateOf("vulkan gpu fallback") }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportModelUri(uri, selectedModality)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.loadedLlamaModelName ?: stringResource(R.string.ai_no_model_badge),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(
                    label = if (state.agentOfflineOnly) "OFFLINE" else "CUSTOM",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (state.agentsPaused) {
                    StatusBadge(
                        label = "PAUSED",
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
        }

        when (selectedTab) {
            0 -> AiChatTab(
                state = state,
                promptInput = llmPromptInput,
                onPromptChange = { llmPromptInput = it },
                maxTokens = maxTokens,
                onMaxTokensChange = { maxTokens = it },
                onSend = {
                    val prompt = llmPromptInput.trim()
                    if (prompt.isNotEmpty()) {
                        onGenerateLlamaText(prompt, maxTokens)
                        llmPromptInput = ""
                    }
                },
                onStop = onCancelLlamaGeneration,
                onClearChat = onClearChat,
                onUnloadModel = onUnloadLlamaModel,
                onOpenModelsTab = { selectedTab = 1 },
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
            )
            else -> AiSearchTab(
                state = state,
                queryInput = queryInput,
                onQueryChange = { queryInput = it },
                onRunHash = { onRunEmbeddingRerank(queryInput) },
                onRunNeural = { onRunNeuralRerank(queryInput) },
            )
        }
    }
}

@Composable
private fun AiChatTab(
    state: MainUiState,
    promptInput: String,
    onPromptChange: (String) -> Unit,
    maxTokens: Int,
    onMaxTokensChange: (Int) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onClearChat: () -> Unit,
    onUnloadModel: () -> Unit,
    onOpenModelsTab: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.chatMessages.size, state.llamaOutputText.length) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.loadedLlamaModelId == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                DroidNuxCard {
                    Text(
                        text = stringResource(R.string.ai_chat_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.ai_chat_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onOpenModelsTab) {
                        Text(stringResource(R.string.ai_open_models_button))
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.llamaStatsSummary.ifBlank { "llama.cpp v1.2.0 • CPU" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (state.chatMessages.isNotEmpty() && !state.isGeneratingText) {
                    TextButton(onClick = onClearChat) {
                        Text(stringResource(R.string.terminal_clear))
                    }
                }
                if (!state.isGeneratingText) {
                    TextButton(onClick = onUnloadModel) {
                        Text(stringResource(R.string.ai_llm_unload_button))
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.chatMessages.isEmpty()) {
                    item {
                        DroidNuxCard {
                            Text(
                                text = stringResource(R.string.ai_chat_ready_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(state.chatMessages, key = { it.id }) { msg ->
                        ChatBubble(message = msg)
                    }
                }
                item { Spacer(Modifier.height(4.dp)) }
            }
        }

        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ai_llm_max_tokens_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    listOf(64, 128, 256, 512).forEach { cap ->
                        FilterChip(
                            selected = maxTokens == cap,
                            onClick = { onMaxTokensChange(cap) },
                            label = { Text("$cap") },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = onPromptChange,
                        maxLines = 3,
                        placeholder = { Text(stringResource(R.string.ai_llm_prompt_placeholder)) },
                        enabled = state.loadedLlamaModelId != null && !state.isLoadingLlama,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_llm_prompt_input"),
                    )
                    if (state.isGeneratingText) {
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier.testTag("ai_llm_stop_button"),
                        ) {
                            Text(stringResource(R.string.ai_llm_stop_button))
                        }
                    } else {
                        Button(
                            onClick = onSend,
                            enabled = state.loadedLlamaModelId != null &&
                                promptInput.isNotBlank() &&
                                !state.isLoadingLlama,
                            modifier = Modifier.testTag("ai_llm_generate_button"),
                        ) {
                            Text(stringResource(R.string.ai_send_button))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            contentColor = if (message.isUser) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp,
            ),
            tonalElevation = if (message.isUser) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .then(if (!message.isUser) Modifier.testTag("ai_llm_output_text") else Modifier),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = message.text.ifEmpty { "…" },
                    style = MaterialTheme.typography.bodyMedium,
                )
                message.stats?.let { stats ->
                    Text(
                        text = stats,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.cancelled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = model.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        item {
            SectionHeader(stringResource(R.string.ai_adapters_title))
            DroidNuxCard {
                state.inferenceAdapters.forEachIndexed { idx, adapter ->
                    if (idx > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(adapter.modality.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = adapter.providerLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
                    }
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
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.ai_workbench_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.ai_query_label)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_query_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRunHash,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_run_rerank_button"),
                    ) {
                        Text(stringResource(R.string.ai_run_rerank_button))
                    }
                    OutlinedButton(
                        onClick = onRunNeural,
                        enabled = state.loadedLlamaModelId != null &&
                            !state.isRunningNeuralRerank &&
                            !state.isGeneratingText &&
                            !state.isLoadingLlama,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_run_neural_rerank_button"),
                    ) {
                        Text(stringResource(R.string.ai_run_neural_rerank_button))
                    }
                }
                if (state.lastRankedModeLabel.isNotBlank()) {
                    Text(
                        text = state.lastRankedModeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (state.lastRankedDocs.isNotEmpty()) {
            items(state.lastRankedDocs.withIndex().toList(), key = { it.value.id }) { (index, doc) ->
                DroidNuxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "#${index + 1} ${doc.title}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = String.format(Locale.US, "%.3f", doc.cosineScore),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { doc.cosineScore.toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
