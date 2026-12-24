package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import io.droidnux.core.hardware.BackendPreference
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
    modifier: Modifier = Modifier,
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.runtime_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                TextButton(onClick = onRefresh) {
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onVerifyCompute,
                        enabled = !state.isRunningRuntimeTask,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.runtime_verify_compute))
                    }
                    OutlinedButton(
                        onClick = onRunBenchmarks,
                        enabled = !state.isRunningRuntimeTask,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.runtime_run_benchmarks))
                    }
                }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(trace.backendId, style = MaterialTheme.typography.titleSmall)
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
                    }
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
