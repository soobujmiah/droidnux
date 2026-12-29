package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.ResponsiveActionRow
import io.droidnux.app.ui.components.ResponsiveTwoColumn
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.ai.CompatibilityVerdict
import io.droidnux.core.ai.ModelCompatibility
import io.droidnux.core.ai.ModelCompatibilityEstimator
import io.droidnux.core.ai.ModelStoreCatalog
import io.droidnux.core.ai.StoreCategory
import io.droidnux.core.ai.StoreEntry

/**
 * E17 model store: curated open-source downloads categorized by runtime/type, plus a custom
 * direct-URL field. Everything here is inert while the master network opt-in is off; downloads
 * stream into the same quota- and SHA-enforced registry as SAF imports.
 */
@Composable
fun AiModelStoreTab(
    state: MainUiState,
    onSetNetworkOptIn: (Boolean) -> Unit,
    onDownloadEntry: (String) -> Unit,
    onDownloadCustomUrl: (String, String) -> Unit,
    onCancelDownload: () -> Unit,
) {
    // E19 filters: ALL / RECOMMENDED (computed for this device) / NPU / a StoreCategory name.
    var selectedFilter by remember { mutableStateOf("ALL") }
    var customUrl by remember { mutableStateOf("") }
    var customSha256 by remember { mutableStateOf("") }
    // NET-02 lite (E21): large downloads ask first (exact size shown) so a tap on a multi-GB
    // entry can never silently burn mobile data. Small files download immediately.
    var pendingDownload by remember { mutableStateOf<StoreEntry?>(null) }
    val optIn = state.settings.networkOptIn
    val download = state.storeDownload
    val usedBytes = state.registeredModels.sumOf { it.sizeBytes }
    val deviceTotalRamMb = state.deviceProfile?.totalRamMb ?: 0L
    val deviceAvailableRamMb = state.deviceProfile?.availableRamMb ?: 0L
    val visibleEntries = when (selectedFilter) {
        "ALL" -> ModelStoreCatalog.entries
        "RECOMMENDED" -> ModelStoreCatalog.entries.filter {
            ModelStoreCatalog.recommendation(it, deviceTotalRamMb) != null
        }
        "NPU" -> ModelStoreCatalog.npuSupportedEntries()
        else -> ModelStoreCatalog.entriesFor(StoreCategory.valueOf(selectedFilter))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_store_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.ai_store_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.ai_store_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                        Switch(
                            checked = optIn,
                            onCheckedChange = onSetNetworkOptIn,
                            modifier = Modifier.testTag("ai_store_optin_switch"),
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.ai_store_quota_line,
                            formatBytes(usedBytes),
                            formatBytes(state.effectiveModelQuotaBytes),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            ResponsiveActionRow(spacing = 6.dp) {
                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text(stringResource(R.string.ai_store_cat_all)) },
                    modifier = Modifier.testTag("ai_store_cat_all"),
                )
                FilterChip(
                    selected = selectedFilter == "RECOMMENDED",
                    onClick = { selectedFilter = "RECOMMENDED" },
                    label = { Text(stringResource(R.string.ai_store_cat_recommended)) },
                    modifier = Modifier.testTag("ai_store_cat_recommended"),
                )
                StoreCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedFilter == category.name,
                        onClick = { selectedFilter = category.name },
                        label = { Text(storeCategoryLabel(category)) },
                        modifier = Modifier.testTag("ai_store_cat_${category.name.lowercase()}"),
                    )
                }
                FilterChip(
                    selected = selectedFilter == "NPU",
                    onClick = { selectedFilter = "NPU" },
                    label = { Text(stringResource(R.string.ai_store_cat_npu)) },
                    modifier = Modifier.testTag("ai_store_cat_npu"),
                )
            }
        }

        if (!optIn) {
            item {
                Text(
                    text = stringResource(R.string.ai_store_optin_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(visibleEntries, key = { it.id }) { entry ->
            val isDownloaded = state.registeredModels.any { it.fileName == entry.fileName }
            val isThisDownload = download?.entryId == entry.id
            StoreEntryCard(
                entry = entry,
                recommendation = ModelStoreCatalog.recommendation(entry, deviceTotalRamMb),
                compatibility = ModelCompatibilityEstimator.forStoreEntry(
                    entry = entry,
                    totalRamMb = deviceTotalRamMb,
                    availableRamMb = deviceAvailableRamMb,
                    gpuBundled = state.llamaGpuOffloadBundled,
                ),
                isDownloaded = isDownloaded,
                isThisDownload = isThisDownload,
                downloadEnabled = optIn && download == null && !isDownloaded,
                downloadedBytes = if (isThisDownload) download?.downloadedBytes ?: 0L else 0L,
                totalBytes = if (isThisDownload) download?.totalBytes else null,
                onDownload = {
                    val bytes = entry.sizeBytes
                    if (bytes != null && bytes >= DOWNLOAD_CONFIRM_THRESHOLD_BYTES) {
                        pendingDownload = entry
                    } else {
                        onDownloadEntry(entry.id)
                    }
                },
                onCancel = onCancelDownload,
            )
        }

        // Categories without curated entries (diffusion / TFLite today) still work through a
        // direct URL — the registry infers format/modality from the file name.
        item {
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.ai_store_custom_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.ai_store_custom_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it.take(600) },
                    label = { Text(stringResource(R.string.ai_store_custom_url_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_store_custom_url"),
                )
                OutlinedTextField(
                    value = customSha256,
                    onValueChange = { customSha256 = it.take(64) },
                    label = { Text(stringResource(R.string.ai_store_custom_sha256_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_store_custom_sha256"),
                )
                Button(
                    onClick = {
                        onDownloadCustomUrl(customUrl, customSha256)
                        customUrl = ""
                        customSha256 = ""
                    },
                    enabled = optIn && customUrl.isNotBlank() && customSha256.isNotBlank() && download == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_store_custom_download"),
                ) {
                    Text(stringResource(R.string.ai_store_custom_download))
                }
                Text(
                    text = stringResource(R.string.ai_store_footnote),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    pendingDownload?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDownload = null },
            title = { Text(stringResource(R.string.ai_store_download_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.ai_store_download_confirm_message,
                        entry.displayName,
                        entry.sizeLabel(),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDownload = null
                        onDownloadEntry(entry.id)
                    },
                    modifier = Modifier.testTag("ai_store_download_confirm_ok"),
                ) {
                    Text(stringResource(R.string.ai_store_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDownload = null }) {
                    Text(stringResource(R.string.ai_store_cancel))
                }
            },
        )
    }
}

/** Downloads at or above this size confirm first (NET-02 lite, E21). */
private const val DOWNLOAD_CONFIRM_THRESHOLD_BYTES = 256L * 1024L * 1024L

@Composable
private fun StoreEntryCard(
    entry: StoreEntry,
    recommendation: ModelStoreCatalog.Recommendation?,
    compatibility: ModelCompatibility,
    isDownloaded: Boolean,
    isThisDownload: Boolean,
    downloadEnabled: Boolean,
    downloadedBytes: Long,
    totalBytes: Long?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            ResponsiveTwoColumn(
                minColumnWidth = 180.dp,
                spacing = 6.dp,
                first = {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                second = {
                    Text(
                        text = entry.sizeLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
            Text(
                text = buildString {
                    append(entry.publisher)
                    append(" · ")
                    append(entry.license)
                    if (entry.quantization.isNotEmpty()) {
                        append(" · ")
                        append(entry.quantization)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = storeCategoryLabel(entry.category) + " — " + entry.category.runtimeLabel +
                    if (entry.category.runnableToday) "" else " · " + stringResource(R.string.ai_store_runtime_planned),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // AI-12 pre-flight line (E21): what this device would actually do with the file.
            // RUNTIME_PLANNED is already said by the category line above, so it is not repeated.
            val compatLabelRes = when (compatibility.verdict) {
                CompatibilityVerdict.GPU_RECOMMENDED -> R.string.ai_store_compat_gpu
                CompatibilityVerdict.CPU_ONLY -> R.string.ai_store_compat_cpu
                CompatibilityVerdict.TOO_LARGE_FOR_RAM -> R.string.ai_store_compat_large
                CompatibilityVerdict.RUNTIME_PLANNED -> null
            }
            if (compatLabelRes != null) {
                Text(
                    text = stringResource(compatLabelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (compatibility.verdict == CompatibilityVerdict.TOO_LARGE_FOR_RAM) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (recommendation != null || entry.npuSupported || entry.variant.isNotEmpty()) {
                ResponsiveActionRow(spacing = 6.dp) {
                    if (recommendation == ModelStoreCatalog.Recommendation.RECOMMENDED) {
                        StoreBadge(
                            text = stringResource(R.string.ai_store_recommended),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (recommendation == ModelStoreCatalog.Recommendation.GOOD_FIT) {
                        StoreBadge(
                            text = stringResource(R.string.ai_store_good_fit),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    if (entry.npuSupported) {
                        StoreBadge(
                            text = stringResource(R.string.ai_store_npu_supported),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.variant.isNotEmpty()) {
                        Text(
                            text = entry.variant,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            when {
                isDownloaded -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        Text(
                            text = stringResource(R.string.ai_store_downloaded),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                isThisDownload -> {
                    val fraction = totalBytes?.takeIf { it > 0L }?.let {
                        (downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f)
                    }
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_store_progress_${entry.id}"),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    ResponsiveTwoColumn(
                        minColumnWidth = 180.dp,
                        spacing = 6.dp,
                        first = {
                            Text(
                                text = stringResource(R.string.ai_store_downloading, formatBytes(downloadedBytes)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        second = {
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_store_cancel_${entry.id}"),
                            ) {
                                Text(stringResource(R.string.ai_store_cancel))
                            }
                        },
                    )
                }
                else -> {
                    OutlinedButton(
                        onClick = onDownload,
                        enabled = downloadEnabled,
                        modifier = Modifier.testTag("ai_store_download_${entry.id}"),
                    ) {
                        Text(stringResource(R.string.ai_store_download))
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreBadge(text: String, containerColor: androidx.compose.ui.graphics.Color, contentColor: androidx.compose.ui.graphics.Color) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun storeCategoryLabel(category: StoreCategory): String = stringResource(
    when (category) {
        StoreCategory.LLM_LLAMA -> R.string.ai_store_cat_llm
        StoreCategory.EMBEDDING -> R.string.ai_store_cat_embedding
        StoreCategory.VISION -> R.string.ai_store_cat_vision
        StoreCategory.DIFFUSION -> R.string.ai_store_cat_diffusion
        StoreCategory.ONNX -> R.string.ai_store_cat_onnx
        StoreCategory.TFLITE -> R.string.ai_store_cat_tflite
    },
)
