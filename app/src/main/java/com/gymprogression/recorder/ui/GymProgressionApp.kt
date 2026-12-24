package com.gymprogression.recorder.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gymprogression.recorder.ui.navigation.Routes
import com.gymprogression.recorder.ui.navigation.TopLevelDestination
import com.gymprogression.recorder.data.model.MuscleGroup
import com.gymprogression.recorder.ui.screens.AddExerciseScreen
import com.gymprogression.recorder.ui.screens.BodyScreen
import com.gymprogression.recorder.ui.screens.HomeScreen
import com.gymprogression.recorder.ui.screens.LogSetsScreen
import com.gymprogression.recorder.ui.screens.LogWorkoutScreen
import com.gymprogression.recorder.ui.screens.ProgressScreen
import com.gymprogression.recorder.ui.screens.SettingsScreen
import com.gymprogression.recorder.ui.theme.ComparisonTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymProgressionApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentTab = TopLevelDestination.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }
    val route = currentDestination?.route
    val editing = (backStackEntry?.arguments?.getLong(Routes.ARG_LOG_ID) ?: 0L) > 0L
    val detailTitle = when (route) {
        Routes.SETTINGS -> "Settings"
        Routes.ADD_EXERCISE -> "Add exercise"
        Routes.LOG_SETS -> if (editing) "Edit workout" else "Log sets"
        else -> null
    }
    val onDetail = detailTitle != null

    val snackbarHostState = remember { SnackbarHostState() }
    // Goes up by one each time Home is tapped while already on Home, to scroll it to the top.
    var homeScrollSignal by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TabTheme(currentTab) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            detailTitle
                                ?: if (currentTab == TopLevelDestination.HOME) "Gym Progression Recorder" else currentTab?.label ?: ""
                        )
                    },
                    navigationIcon = {
                        if (onDetail) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (!onDetail) {
                            IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                                Icon(Icons.Filled.Settings, contentDescription = "Settings")
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (!onDetail) {
                TabTheme(currentTab) {
                    NavigationBar {
                        TopLevelDestination.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = tab == currentTab,
                                onClick = {
                                    if (tab == currentTab) {
                                        if (tab == TopLevelDestination.HOME) homeScrollSignal++
                                    } else {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        fun goToTab(destination: TopLevelDestination) {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        val goToLog = { goToTab(TopLevelDestination.LOG) }
        val goToBody = { goToTab(TopLevelDestination.BODY) }
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                HomeScreen(
                    scrollToTopSignal = homeScrollSignal,
                    onStartWorkout = goToLog,
                    onLogBodyWeight = goToBody,
                    onLogExercise = { exerciseId -> navController.navigate(Routes.logSets(exerciseId)) },
                    onEditWorkout = { exerciseId, logId ->
                        navController.navigate(Routes.logSets(exerciseId, logId))
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    showMessage = showMessage,
                )
            }
            composable(TopLevelDestination.LOG.route) {
                LogWorkoutScreen(
                    onExerciseSelected = { exerciseId ->
                        navController.navigate(Routes.logSets(exerciseId))
                    },
                    onAddExercise = { group -> navController.navigate(Routes.addExercise(group.name)) },
                    showMessage = showMessage,
                )
            }
            composable(TopLevelDestination.PROGRESS.route) {
                ComparisonTheme { ProgressScreen(onLogWorkout = goToLog, onLogBodyWeight = goToBody) }
            }
            composable(TopLevelDestination.BODY.route) {
                BodyScreen(
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    showMessage = showMessage,
                )
            }
            composable(Routes.SETTINGS) { SettingsScreen(showMessage = showMessage) }
            composable(
                route = Routes.ADD_EXERCISE,
                arguments = listOf(
                    navArgument(Routes.ARG_GROUP) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val groupName = entry.arguments?.getString(Routes.ARG_GROUP)
                AddExerciseScreen(
                    initialGroup = MuscleGroup.entries.firstOrNull { it.name == groupName },
                    showMessage = showMessage,
                )
            }
            composable(
                route = Routes.LOG_SETS,
                arguments = listOf(
                    navArgument(Routes.ARG_EXERCISE_ID) { type = NavType.LongType },
                    navArgument(Routes.ARG_LOG_ID) {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                ),
            ) { entry ->
                val args = entry.arguments
                LogSetsScreen(
                    exerciseId = args?.getLong(Routes.ARG_EXERCISE_ID) ?: 0L,
                    logId = args?.getLong(Routes.ARG_LOG_ID) ?: 0L,
                    onDone = { message ->
                        showMessage(message)
                        navController.popBackStack()
                    },
                )
            }
        }
    }
}

/** Gives the bars around the Progress tab the same look as the tab itself. */
@Composable
private fun TabTheme(tab: TopLevelDestination?, content: @Composable () -> Unit) {
    if (tab == TopLevelDestination.PROGRESS) ComparisonTheme(content = content) else content()
}
