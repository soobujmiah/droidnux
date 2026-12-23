package io.droidnux.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.droidnux.app.ui.DroidNuxApp
import io.droidnux.app.ui.DroidNuxViewModel
import io.droidnux.app.ui.theme.DroidNuxTheme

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

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            DroidNuxTheme(
                themeMode = state.settings.themeMode,
                dynamicColor = state.settings.dynamicColorEnabled,
            ) {
                DroidNuxApp(state = state, viewModel = viewModel)
            }
        }
    }
}
