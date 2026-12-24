package io.droidnux.app

import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.droidnux.app.ui.DroidNuxApp
import io.droidnux.app.ui.DroidNuxViewModel
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.AppSettings
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: DroidNuxViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as DroidNuxApplication
        viewModel = ViewModelProvider(
            this,
            DroidNuxViewModel.Factory(app.container),
        )[DroidNuxViewModel::class.java]

        val activeDisplay = getCurrentDisplay()
        val modes = activeDisplay?.supportedModes.orEmpty()
        val maxSupportedFps = modes
            .maxOfOrNull { it.refreshRate.roundToInt() }
            ?.coerceIn(60, AppSettings.MAX_MANUAL_FPS)
            ?: 60
        viewModel.setMaxSupportedRefreshRate(maxSupportedFps)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.settings.targetFps) {
                applyPreferredRefreshRate(state.settings.targetFps, activeDisplay)
            }
            DroidNuxTheme(
                themeMode = state.settings.themeMode,
                dynamicColor = state.settings.dynamicColorEnabled,
            ) {
                DroidNuxApp(state = state, viewModel = viewModel)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getCurrentDisplay(): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        }

    private fun applyPreferredRefreshRate(targetFps: Int, activeDisplay: Display?) {
        val params = window.attributes
        if (targetFps <= 0) {
            params.preferredRefreshRate = 0f
            params.preferredDisplayModeId = 0
        } else {
            val clamped = targetFps.coerceIn(AppSettings.MIN_MANUAL_FPS, AppSettings.MAX_MANUAL_FPS)
            val currentMode = activeDisplay?.mode
            val modes = activeDisplay?.supportedModes.orEmpty()
            val sameResModes = if (currentMode != null) {
                modes.filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
            } else {
                emptyList()
            }
            val candidates = sameResModes.ifEmpty { modes.toList() }
            val bestMode = candidates.minByOrNull { abs(it.refreshRate - clamped.toFloat()) }
            params.preferredRefreshRate = clamped.toFloat()
            params.preferredDisplayModeId = bestMode?.modeId ?: 0
        }
        window.attributes = params
    }
}
