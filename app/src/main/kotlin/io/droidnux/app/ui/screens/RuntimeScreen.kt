package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.DroidNuxViewModel
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.ResponsiveActionRow
import io.droidnux.app.ui.components.ResponsiveTwoColumn
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.app.ui.components.StatusBadge
import io.droidnux.app.ui.components.SubsystemHeader
import io.droidnux.app.ui.components.XenoOperationRibbon
import io.droidnux.core.hardware.BackendPreference
import io.droidnux.core.hardware.BenchmarkCaseResult
import io.droidnux.core.hardware.BenchmarkMetric
import io.droidnux.core.hardware.BenchmarkStatus
import io.droidnux.core.hardware.HardwareCapabilityIds
import java.util.Locale

@Composable
fun RuntimeScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSelectPreference: (BackendPreference) -> Unit,
    onVerifyCompute: () -> Unit,
    onRunBenchmarks: () -> Unit,
    onOpenChecklist: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRunSyntheticFallbackDrill: () -> Unit = {},
    onRunExtendedBenchmarks: (DroidNuxViewModel.ExtendedBenchmarkPreset) -> Unit = {},
    onCancelExtendedBenchmarks: () -> Unit = {},
    onClearBenchmarkHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedPreset by remember { mutableStateOf(DroidNuxViewModel.ExtendedBenchmarkPreset.QUICK) }
    val snap = state.hardwareSnapshot
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("runtime_list")
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            SubsystemHeader(
                title = stringResource(R.string.runtime_title),
                subtitle = stringResource(R.string.runtime_subtitle),
                actionLabel = stringResource(R.string.action_refresh),
                onAction = onRefresh,
            )
            XenoOperationRibbon(state = state)
            InfoBanner(
                title = stringResource(R.string.runtime_honesty_title),
                body = stringResource(R.string.runtime_honesty_body),
            )
        }

        item {
            SectionHeader(stringResource(R.string.runtime_controls_title))
            DroidNuxCard {
                ResponsiveActionRow {
                    BackendPreference.entries.forEach { pref ->
                        FilterChip(
                            selected = state.selectedBackendPreference == pref,
                            onClick = { onSelectPreference(pref) },
                            label = {
                                Text(
                                    when (pref) {
                                        BackendPreference.AUTO -> stringResource(R.string.runtime_mode_auto)
                                        BackendPreference.CPU_ONLY -> stringResource(R.string.runtime_mode_cpu_only)
                                        BackendPreference.PREFER_GPU -> stringResource(R.string.runtime_mode_prefer_gpu)
                                    },
                                )
                            },
                        )
                    }
                }
                if (state.isRunningRuntimeTask) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                ResponsiveTwoColumn(
                    spacing = 8.dp,
                    first = {
                        Button(
                            onClick = onVerifyCompute,
                            enabled = !state.isRunningRuntimeTask,
                        ) {
                            Text(stringResource(R.string.runtime_verify_compute))
                        }
                    },
                    second = {
                        OutlinedButton(
                            onClick = onRunBenchmarks,
                            enabled = !state.isRunningRuntimeTask,
                        ) {
                            Text(stringResource(R.string.runtime_run_benchmarks))
                        }
                    },
                )
                Text(
                    text = stringResource(R.string.runtime_selftest_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (snap != null) {
            item {
                SectionHeader(stringResource(R.string.runtime_cpu_title))
                DroidNuxCard {
                    KeyValueRow("ABI / Cores", "${snap.cpu.primaryAbi} • ${snap.cpu.onlineCores} cores")
                    KeyValueRow("SIMD", snap.cpu.simdLabel)
                    KeyValueRow("Native Kernel", if (snap.cpu.nativeKernelLoaded) "READY" else "UNAVAILABLE")
                    KeyValueRow("Thermal Policy", snap.thermalLevel.name)
                }
            }

            item {
                val vkComputeEntry = snap.entries.firstOrNull { it.id == HardwareCapabilityIds.GPU_VULKAN_COMPUTE }
                SectionHeader(stringResource(R.string.runtime_gpu_title))
                DroidNuxCard {
                    KeyValueRow("GPU / GLES", snap.graphicsApi.glesRenderer ?: snap.graphicsApi.glesVersion ?: "Unknown")
                    KeyValueRow("Vulkan Device", snap.vulkan.deviceName ?: "Unavailable")
                    KeyValueRow("Vulkan API", snap.vulkan.apiVersion ?: "N/A")
                    KeyValueRow("Compute Queue", if (snap.vulkan.computeQueueSupported) "AVAILABLE" else "UNAVAILABLE")
                    KeyValueRow("Evidence Tier", vkComputeEntry?.evidenceTier?.name ?: "NONE")
                    vkComputeEntry?.detail?.takeIf { it.isNotBlank() }?.let { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        state.lastComputeTrace?.let { trace ->
            item {
                SectionHeader(stringResource(R.string.runtime_trace_title))
                DroidNuxCard {
                    ResponsiveTwoColumn(
                        spacing = 8.dp,
                        first = {
                            Text(
                                text = trace.backendId,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        second = {
                            StatusBadge(
                                label = if (trace.verified) "VERIFIED" else "CHECK",
                                containerColor = if (trace.verified) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                },
                                contentColor = if (trace.verified) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                        },
                    )
                    KeyValueRow("Evidence", trace.evidenceTier.name)
                    KeyValueRow("Latency", "${trace.elapsedNanos / 1000L} µs")
                    trace.selectionReason?.let { KeyValueRow("Routing", it, monospaceValue = false) }
                    trace.fallbackReason?.let { KeyValueRow("Fallback", it, monospaceValue = false) }
                }
            }
        }

        state.lastBenchmarkReport?.let { report ->
            item {
                SectionHeader(stringResource(R.string.runtime_benchmark_title))
                DroidNuxCard {
                    KeyValueRow("Stability", if (report.stabilityPassed) "PASS" else "FAIL")
                    KeyValueRow("Cancellation", if (report.cancellationLatencyOk) "PASS" else "CHECK")
                    KeyValueRow("Thermal Delta", "${report.thermalBefore.name} → ${report.thermalAfter.name}")
                    HorizontalDivider()
                    report.workloads.forEach { w ->
                        KeyValueRow(
                            label = w.workloadId,
                            value = "${w.throughputLabel} (med ${String.format(Locale.US, "%.2f", w.medianMs)} ms)",
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.bench_extended_title))
            DroidNuxCard {
                Text(
                    text = stringResource(R.string.bench_extended_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ResponsiveActionRow(spacing = 6.dp) {
                    DroidNuxViewModel.ExtendedBenchmarkPreset.entries.take(2).forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            enabled = !state.isRunningExtendedBenchmark,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset.label) },
                        )
                    }
                }
                ResponsiveActionRow(spacing = 6.dp) {
                    DroidNuxViewModel.ExtendedBenchmarkPreset.entries.drop(2).forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            enabled = !state.isRunningExtendedBenchmark,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset.label) },
                        )
                    }
                }
                if (state.isRunningExtendedBenchmark) {
                    val progress = state.extendedBenchmarkProgress
                    LinearProgressIndicator(
                        progress = { progress?.fraction ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = if (progress != null) {
                            "${progress.completed}/${progress.planned} • ${progress.category.name} • ${progress.title}"
                        } else {
                            "Starting…"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ResponsiveTwoColumn(
                    spacing = 8.dp,
                    first = {
                        Button(
                            onClick = { onRunExtendedBenchmarks(selectedPreset) },
                            enabled = !state.isRunningExtendedBenchmark && !state.isRunningRuntimeTask,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.bench_run_button))
                        }
                    },
                    second = {
                        OutlinedButton(
                            onClick = onCancelExtendedBenchmarks,
                            enabled = state.isRunningExtendedBenchmark,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.bench_cancel_button))
                        }
                    },
                )
                state.lastExtendedBenchmark?.let { report ->
                    HorizontalDivider()
                    Text(
                        text = "${report.verifiedCount} verified • ${report.failedCount} failed • " +
                            "${report.unsupportedCount} unsupported • ${report.unavailableCount} unavailable • " +
                            "${report.notTestedCount} not tested",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    report.categories.forEach { summary ->
                        ResponsiveTwoColumn(
                            spacing = 8.dp,
                            first = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = summary.category.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = summary.formattedHeadline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            },
                            second = {
                                val colors = benchmarkStatusColors(summary.status)
                                StatusBadge(summary.status.name, colors.first, colors.second)
                            },
                        )
                    }
                    Text(
                        text = report.scoringPolicy,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(state.extendedBenchmarkCases, key = { it.caseId }) { case ->
            BenchmarkCaseCard(case)
        }

        // E28: durable history of completed extended runs (newest 20, survives restarts), so
        // per-build numbers can be compared without re-running the full suite every time.
        item {
            SectionHeader(stringResource(R.string.runtime_benchmark_history_title))
            DroidNuxCard {
                if (state.benchmarkHistory.isEmpty()) {
                    Text(
                        text = stringResource(R.string.runtime_benchmark_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.benchmarkHistory.forEach { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                ResponsiveTwoColumn(
                                    spacing = 6.dp,
                                    first = {
                                        Text(
                                            text = entry.presetLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                    second = {
                                        Text(
                                            text = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US)
                                                .format(java.util.Date(entry.epochMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    },
                                )
                                Text(
                                    text = entry.headline,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = "${entry.durationMs / 1000}s • thermal ${entry.thermalBefore} -> ${entry.thermalAfter}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(
                            onClick = onClearBenchmarkHistory,
                            modifier = Modifier.testTag("runtime_benchmark_history_clear"),
                        ) {
                            Text(stringResource(R.string.runtime_benchmark_history_clear))
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.runtime_npu_title))
            DroidNuxCard {
                KeyValueRow("Status", "UNAVAILABLE (NNAPI excluded)")
                KeyValueRow("SoC Hint", if (snap?.npu?.hardwareHintDetected == true) "Detected (vendor SDK required)" else "Not detected", monospaceValue = false)
                Text(
                    text = stringResource(R.string.runtime_npu_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onOpenChecklist) {
                    Text(stringResource(R.string.runtime_open_checklist))
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun benchmarkStatusColors(status: BenchmarkStatus): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (status) {
        BenchmarkStatus.VERIFIED, BenchmarkStatus.PASSED ->
            scheme.primaryContainer to scheme.onPrimaryContainer
        BenchmarkStatus.FAILED -> scheme.errorContainer to scheme.onErrorContainer
        else -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
}

@Composable
private fun BenchmarkCaseCard(case: BenchmarkCaseResult) {
    DroidNuxCard {
        ResponsiveTwoColumn(
            spacing = 8.dp,
            first = {
                Text(
                    text = case.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            second = {
                val colors = benchmarkStatusColors(case.status)
                StatusBadge(case.status.name, colors.first, colors.second)
            },
        )
        Text(
            text = case.workload,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        KeyValueRow("Result", case.formattedValue)
        if (case.metric != BenchmarkMetric.NONE) {
            KeyValueRow("Unit family", case.metric.name)
        }
        case.statistics?.let { stats ->
            if (stats.sampleCount > 0) {
                KeyValueRow(
                    "Median / P95",
                    "${String.format(Locale.US, "%.3f", stats.medianMs)} / " +
                        "${String.format(Locale.US, "%.3f", stats.p95Ms)} ms",
                )
                KeyValueRow(
                    "Min / Max / σ",
                    "${String.format(Locale.US, "%.3f", stats.minMs)} / " +
                        "${String.format(Locale.US, "%.3f", stats.maxMs)} / " +
                        "${String.format(Locale.US, "%.3f", stats.stdDevMs)} ms",
                )
                KeyValueRow("CV", "${String.format(Locale.US, "%.1f", stats.coefficientOfVariationPercent)}%")
            }
        }
        case.reason?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (case.limitation.isNotBlank()) {
            Text(
                text = case.limitation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
