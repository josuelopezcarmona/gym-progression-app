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

/** Screens opened on top of a tab, with a back arrow and no bottom bar. */
object Routes {
    const val SETTINGS = "settings"

    const val ARG_EXERCISE_ID = "exerciseId"
    const val ARG_LOG_ID = "logId"

    /** Log sets for an exercise. A logId above 0 edits that saved workout instead. */
    const val LOG_SETS = "log_sets/{$ARG_EXERCISE_ID}?$ARG_LOG_ID={$ARG_LOG_ID}"

    fun logSets(exerciseId: Long, logId: Long = 0L) = "log_sets/$exerciseId?$ARG_LOG_ID=$logId"

    const val ARG_GROUP = "group"

    /** Pick a new exercise from the catalog, starting on a muscle group filter. */
    const val ADD_EXERCISE = "add_exercise?$ARG_GROUP={$ARG_GROUP}"

    fun addExercise(group: String) = "add_exercise?$ARG_GROUP=$group"
}
