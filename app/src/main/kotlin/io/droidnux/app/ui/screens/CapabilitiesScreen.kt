package io.droidnux.app.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.CapabilityStatusBadge
import io.droidnux.app.ui.components.ConfirmActionDialog
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.InfoBanner
import io.droidnux.app.ui.components.SectionHeader
import io.droidnux.core.capability.CapabilityDescriptor
import io.droidnux.core.capability.CapabilityDomain
import io.droidnux.core.capability.CapabilityIds
import io.droidnux.core.capability.CapabilityStatus

@Composable
fun CapabilitiesScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onClearAuditLog: () -> Unit,
    onOpenRuntime: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedDomain by rememberSaveable { mutableStateOf(CapabilityDomain.ANDROID_NATIVE) }
    var showNotifyRationale by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionResult(granted)
    }

    val filtered = state.capabilities.filter { it.domain == selectedDomain }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("capabilities_list")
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
                    text = stringResource(R.string.capabilities_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRefresh) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
            InfoBanner(
                title = stringResource(
                    if (selectedDomain == CapabilityDomain.ANDROID_NATIVE) {
                        R.string.domain_android_native
                    } else {
                        R.string.domain_workstation
                    },
                ),
                body = stringResource(R.string.capabilities_separation_note),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedDomain == CapabilityDomain.ANDROID_NATIVE,
                    onClick = { selectedDomain = CapabilityDomain.ANDROID_NATIVE },
                    label = { Text(stringResource(R.string.domain_android_native)) },
                )
                FilterChip(
                    selected = selectedDomain == CapabilityDomain.WORKSTATION,
                    onClick = { selectedDomain = CapabilityDomain.WORKSTATION },
                    label = { Text(stringResource(R.string.domain_workstation)) },
                )
                OutlinedButton(
                    onClick = onOpenRuntime,
                    modifier = Modifier.testTag("open_runtime_button"),
                ) {
                    Text(stringResource(R.string.nav_runtime))
                }
            }
        }

        items(filtered, key = { it.id }) { cap ->
            CapabilityCard(
                capability = cap,
                onAuthorizeNotifications = { showNotifyRationale = true },
                onOpenAppNotificationSettings = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(fallback)
                    }
                },
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(stringResource(R.string.capabilities_audit_title))
                if (state.auditEvents.isNotEmpty()) {
                    TextButton(onClick = onClearAuditLog) {
                        Text(stringResource(R.string.capabilities_clear_audit))
                    }
                }
            }
        }

        if (state.auditEvents.isEmpty()) {
            item {
                DroidNuxCard {
                    Text(
                        text = stringResource(R.string.capabilities_audit_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(state.auditEvents, key = { it.id }) { event ->
                DroidNuxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${event.action} (${event.riskTier.name})",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = event.outcome.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "${event.domain.name} • ${event.capabilityId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (event.detail.isNotBlank()) {
                        Text(event.detail, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = event.timestampIso,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showNotifyRationale) {
        ConfirmActionDialog(
            title = stringResource(R.string.capabilities_notification_rationale_title),
            body = stringResource(R.string.capabilities_notification_rationale_body),
            confirmLabel = stringResource(R.string.action_request_permission),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showNotifyRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onPermissionResult(true)
                }
            },
            onDismiss = { showNotifyRationale = false },
        )
    }
}

@Composable
private fun CapabilityCard(
    capability: CapabilityDescriptor,
    onAuthorizeNotifications: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit,
) {
    DroidNuxCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(capability.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${capability.id} • ${capability.riskTier.name} • ${capability.evidenceLevel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CapabilityStatusBadge(capability.status)
        }
        Text(capability.detail, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text(
            text = capability.limitations,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (capability.id == CapabilityIds.ANDROID_NOTIFICATIONS) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (capability.status == CapabilityStatus.PERMISSION_REQUIRED) {
                    Button(onClick = onAuthorizeNotifications) {
                        Text(stringResource(R.string.action_request_permission))
                    }
                }
                OutlinedButton(onClick = onOpenAppNotificationSettings) {
                    Text(stringResource(R.string.action_open_settings))
                }
            }
        }
    }
}
