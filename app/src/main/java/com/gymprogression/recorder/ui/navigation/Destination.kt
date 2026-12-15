package com.gymprogression.recorder.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.ui.graphics.vector.ImageVector

/** Top-level tabs shown in the bottom navigation bar. */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Filled.Home),
    LOG("log", "Log", Icons.Filled.FitnessCenter),
    PROGRESS("progress", "Progress", Icons.AutoMirrored.Filled.ShowChart),
    BODY("body", "Body", Icons.Filled.MonitorWeight),
}

/** Screens reached from the top bar rather than the bottom bar. */
object Routes {
    const val SETTINGS = "settings"
}
