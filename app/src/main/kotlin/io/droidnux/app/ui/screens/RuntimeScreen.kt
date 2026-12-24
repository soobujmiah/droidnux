package io.droidnux.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.formatBytes
import io.droidnux.core.hardware.BackendPreference
import io.droidnux.core.hardware.HardwareCapabilityEntry
import io.droidnux.core.hardware.HardwareCapabilityState
import java.util.Locale

@Composable
fun RuntimeScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSelectPreference: (BackendPreference) -> Unit,
    onVerifyCompute: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onOpenChecklist: () -> Unit = {},
    onRunSyntheticFallbackDrill: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snapshot = state.hardwareSnapshot
    val lastTrace = state.lastComputeTrace
    val bench = state.lastBenchmarkReport

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("runtime_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.runtime_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onRefresh,
                    enabled = !state.isRunningRuntimeTask,
                ) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
            InfoBanner(
                title = stringResource(R.string.runtime_honesty_title),
                body = stringResource(R.string.runtime_honesty_body),
            )
        }

        item {
            SectionHeader(stringResource(R.string.runtime_controls_title))
            DroidNuxCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedBackendPreference == BackendPreference.AUTO,
                        onClick = { onSelectPreference(BackendPreference.AUTO) },
                        label = { Text(stringResource(R.string.runtime_mode_auto)) },
                    )
                    FilterChip(
                        selected = state.selectedBackendPreference == BackendPreference.CPU_ONLY,
                        onClick = { onSelectPreference(BackendPreference.CPU_ONLY) },
                        label = { Text(stringResource(R.string.runtime_mode_cpu_only)) },
                    )
                    FilterChip(
                        selected = state.selectedBackendPreference == BackendPreference.PREFER_GPU,
                        onClick = { onSelectPreference(BackendPreference.PREFER_GPU) },
                        modifier = Modifier.testTag("runtime_mode_prefer_gpu"),
                        label = { Text(stringResource(R.string.runtime_mode_prefer_gpu)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onVerifyCompute,
                        enabled = !state.isRunningRuntimeTask,
                        modifier = Modifier.testTag("runtime_verify_button"),
                    ) {
                        Text(stringResource(R.string.runtime_verify_compute))
                    }
                    OutlinedButton(
                        onClick = onRunBenchmarks,
                        enabled = !state.isRunningRuntimeTask,
                        modifier = Modifier.testTag("runtime_benchmark_button"),
                    ) {
                        Text(stringResource(R.string.runtime_run_benchmarks))
                    }
                    if (state.isRunningRuntimeTask) {
                        CircularProgressIndicator()
                    }
                }
                HorizontalDivider()
                Text(
                    text = stringResource(R.string.runtime_qualification_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenChecklist) {
                    Text(stringResource(R.string.runtime_open_checklist))
                }
                OutlinedButton(
                    onClick = onRunSyntheticFallbackDrill,
                    enabled = !state.isRunningRuntimeTask,
                    modifier = Modifier.testTag("runtime_synthetic_fallback_button"),
                ) {
                    Text(stringResource(R.string.runtime_test_fallback_synthetic))
                }
            }
        }

        if (lastTrace != null) {
            item {
                SectionHeader(stringResource(R.string.runtime_trace_title))
                DroidNuxCard {
                    KeyValueRow("Backend", "${lastTrace.backendId} (${lastTrace.backendKind.name})")
                    KeyValueRow("Provider", lastTrace.providerUsed)
                    KeyValueRow("Evidence tier", lastTrace.evidenceTier.name)
                    KeyValueRow("Latency", String.format(Locale.US, "%.3f ms", lastTrace.elapsedNanos / 1_000_000.0))
                    KeyValueRow("Output check", if (lastTrace.verified) "BIT_EXACT_MATCH" else "FAILED")
                    KeyValueRow("Threads used", lastTrace.threadsUsed.toString())
                    lastTrace.selectionReason?.let { KeyValueRow("Selection", it, monospaceValue = false) }
                    lastTrace.fallbackReason?.let { KeyValueRow("Fallback", it, monospaceValue = false) }
                    if (lastTrace.rejectedCandidates.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Rejected: ${lastTrace.rejectedCandidates.joinToString("; ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (snapshot != null) {
            item {
                SectionHeader(stringResource(R.string.runtime_device_summary))
                DroidNuxCard {
                    KeyValueRow("Device / API", "${snapshot.deviceModel} (API ${snapshot.androidApi})")
                    KeyValueRow("Thermal policy", snapshot.thermalLevel.name)
                    KeyValueRow(
                        "Memory budget",
                        "${snapshot.memory.availableRamMb}/${snapshot.memory.totalRamMb} MiB (cap ${formatBytes(snapshot.memory.maxComputeBufferBytes)})",
                    )
                    KeyValueRow("CPU native lib", if (snapshot.cpu.nativeKernelLoaded) "LOADED" else "JVM_ONLY")
                    KeyValueRow("Graphics GLES", snapshot.graphicsApi.glesVersion.ifBlank { "unavailable" })
                    KeyValueRow(
                        "Vulkan queues",
                        "gfx=${snapshot.vulkan.graphicsQueueSupported} / compute=${snapshot.vulkan.computeQueueSupported}",
                    )
                    KeyValueRow(
                        "NPU adapter",
                        "UNAVAILABLE (hint=${snapshot.npu.hardwareHintDetected}, nnapiExcluded=${snapshot.npu.nnapiDefaultExcluded})",
                    )
                }
            }

            item {
                SectionHeader(stringResource(R.string.runtime_registry_title))
            }

            items(snapshot.entries, key = { it.id }) { entry ->
                HardwareEntryCard(entry)
            }
        }

        if (bench != null) {
            item {
                SectionHeader(stringResource(R.string.runtime_benchmark_title))
                DroidNuxCard {
                    KeyValueRow("Commit", bench.sourceCommit.take(12))
                    KeyValueRow("Thermal", "${bench.thermalBefore.name} → ${bench.thermalAfter.name}")
                    KeyValueRow("Stability (10x)", if (bench.stabilityPassed) "PASS" else "FAIL")
                    KeyValueRow("Cancellation", if (bench.cancellationLatencyOk) "PASS" else "FAIL")
                    HorizontalDivider()
                    bench.workloads.forEach { w ->
                        KeyValueRow(
                            label = w.workloadId,
                            value = "${w.backendId} • med=${String.format(Locale.US, "%.2f", w.medianMs)}ms p95=${String.format(Locale.US, "%.2f", w.p95Ms)}ms (${w.throughputLabel})${if (w.fallbackUsed) " [FALLBACK]" else ""}",
                        )
                    }
                    Text(
                        text = bench.limitation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HardwareEntryCard(entry: HardwareCapabilityEntry) {
    val (bg, fg) = when (entry.state) {
        HardwareCapabilityState.QUALIFIED, HardwareCapabilityState.SUPPORTED ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        HardwareCapabilityState.AVAILABLE, HardwareCapabilityState.DETECTED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        HardwareCapabilityState.FAILED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        HardwareCapabilityState.UNAVAILABLE, HardwareCapabilityState.UNSUPPORTED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    DroidNuxCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${entry.id} • ${entry.backendKind.name} • ${entry.evidenceTier.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusBadge(label = entry.state.name, containerColor = bg, contentColor = fg)
        }
        KeyValueRow("API / Provider", entry.apiOrProvider, monospaceValue = false)
        KeyValueRow("Driver / Info", entry.driverOrVersion)
        Text(entry.detail, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text(
            text = entry.limitation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
