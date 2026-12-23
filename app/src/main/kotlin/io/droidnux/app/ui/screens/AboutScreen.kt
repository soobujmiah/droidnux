package io.droidnux.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.DroidNuxCard
import io.droidnux.app.ui.components.KeyValueRow
import io.droidnux.app.ui.components.SectionHeader

@Composable
fun AboutScreen(
    state: MainUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val build = state.buildInfo

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }

        if (build != null) {
            item {
                DroidNuxCard {
                    SectionHeader(stringResource(R.string.about_section_build))
                    KeyValueRow("Application ID", build.applicationId)
                    KeyValueRow("Version Name", build.versionName)
                    KeyValueRow("Version Code", build.versionCode.toString())
                    KeyValueRow("Build Variant", build.buildVariant)
                    KeyValueRow("Debuggable", build.isDebuggable.toString())
                    KeyValueRow("Build Origin", build.buildOrigin)
                    KeyValueRow("Source Commit", build.sourceCommit)
                    KeyValueRow("CI Workflow", build.ciWorkflow)
                    KeyValueRow("CI Run ID", build.ciRunId)
                    if (build.ciRunUrl.isNotBlank()) {
                        KeyValueRow("CI Run URL", build.ciRunUrl)
                    }
                    KeyValueRow("Built At", build.buildTimestamp)
                }
            }

            item {
                DroidNuxCard {
                    SectionHeader(stringResource(R.string.about_section_sdk))
                    KeyValueRow("minSdk", "API ${build.minSdk} (Android 10)")
                    KeyValueRow("targetSdk", "API ${build.targetSdk} (Android 16)")
                    KeyValueRow("compileSdk", build.compileSdk)
                    KeyValueRow("Gradle", build.gradleVersion)
                    KeyValueRow("AGP", build.agpVersion)
                    KeyValueRow("Kotlin", build.kotlinVersion)
                    KeyValueRow("Compose BOM", build.composeBom)
                }
            }
        }

        item {
            DroidNuxCard {
                SectionHeader(stringResource(R.string.about_section_invariants))
                Text(
                    text = stringResource(R.string.about_invariants_body),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            DroidNuxCard {
                SectionHeader(stringResource(R.string.about_section_licenses))
                Text(
                    text = stringResource(R.string.about_licenses_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
