package io.droidnux.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import io.droidnux.app.R

enum class DroidNuxDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val topLevel: Boolean,
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home, topLevel = true),
    TERMINAL("terminal", R.string.nav_terminal, Icons.Filled.PlayArrow, topLevel = true),
    AI("ai", R.string.nav_ai, Icons.Filled.Star, topLevel = true),
    WORKSPACE("workspace", R.string.nav_workspace, Icons.AutoMirrored.Filled.List, topLevel = true),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, topLevel = true),

    // Focused sub-screens opened from Settings or Home quick cards.
    RUNTIME("runtime", R.string.nav_runtime, Icons.Filled.Build, topLevel = false),
    CAPABILITIES("capabilities", R.string.nav_capabilities, Icons.Filled.Lock, topLevel = false),
    DIAGNOSTICS("diagnostics", R.string.nav_diagnostics, Icons.Filled.Build, topLevel = false),
    ABOUT("about", R.string.nav_about, Icons.Filled.Info, topLevel = false),
}
