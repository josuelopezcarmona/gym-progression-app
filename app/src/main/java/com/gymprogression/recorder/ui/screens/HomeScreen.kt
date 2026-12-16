package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gymprogression.recorder.GymApp
import com.gymprogression.recorder.data.WorkoutRepository
import com.gymprogression.recorder.data.db.WorkoutLogWithDetails
import com.gymprogression.recorder.data.liftedSets
import com.gymprogression.recorder.data.model.StrengthMath
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatSets
import com.gymprogression.recorder.ui.formatVolume
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class HistoryItem(
    val logId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroupLabel: String,
    val setCount: Int,
    val setsText: String,
    val volumeText: String,
    val notes: String,
)

data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>)

data class WeekSummary(val workoutDays: Int, val sets: Int, val volumeText: String)

data class HomeUiState(
    val loading: Boolean = true,
    val week: WeekSummary? = null,
    val days: List<HistoryDay> = emptyList(),
)

class HomeViewModel(
    private val workouts: WorkoutRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<HomeUiState> = combine(workouts.observeHistory(), settings.weightUnit) { logs, unit ->
        HomeUiState(loading = false, week = weekSummary(logs, unit), days = groupByDay(logs, unit))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun delete(logId: Long) {
        viewModelScope.launch { workouts.delete(logId) }
    }

    private fun groupByDay(logs: List<WorkoutLogWithDetails>, unit: WeightUnit): List<HistoryDay> =
        logs.groupBy { it.log.epochDay }
            .map { (day, dayLogs) ->
                HistoryDay(
                    date = LocalDate.ofEpochDay(day),
                    items = dayLogs.map { log ->
                        val sets = log.liftedSets()
                        HistoryItem(
                            logId = log.log.id,
                            exerciseId = log.exercise.id,
                            exerciseName = log.exercise.name,
                            muscleGroupLabel = log.exercise.muscleGroup.label,
                            setCount = sets.size,
                            setsText = formatSets(sets, unit),
                            volumeText = formatVolume(StrengthMath.totalVolumeKg(sets), unit),
                            notes = log.log.notes,
                        )
                    },
                )
            }
            .sortedByDescending { it.date }

    /** Totals for the current week, Monday to today. */
    private fun weekSummary(logs: List<WorkoutLogWithDetails>, unit: WeightUnit): WeekSummary {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val thisWeek = logs.filter { it.log.epochDay >= monday }
        val sets = thisWeek.flatMap { it.liftedSets() }
        return WeekSummary(
            workoutDays = thisWeek.map { it.log.epochDay }.distinct().size,
            sets = sets.size,
            volumeText = formatVolume(StrengthMath.totalVolumeKg(sets), unit),
        )
    }
}

@Composable
fun HomeScreen(
    onEditWorkout: (exerciseId: Long, logId: Long) -> Unit,
    onStartLogging: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer { HomeViewModel(app.container.workoutRepository, app.container.settingsRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    when {
        state.loading -> Unit
        state.days.isEmpty() -> EmptyHistory(onStartLogging)
        else -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            state.week?.let { week -> item { WeekCard(week) } }
            state.days.forEach { day ->
                item(key = "day_${day.date}") {
                    Text(
                        formatDay(day.date),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(day.items, key = { it.logId }) { item ->
                    HistoryCard(
                        item = item,
                        onClick = { onEditWorkout(item.exerciseId, item.logId) },
                        onDelete = { pendingDelete = item.logId },
                    )
                }
            }
        }
    }

    pendingDelete?.let { logId ->
        val name = state.days.flatMap { it.items }.firstOrNull { it.logId == logId }?.exerciseName ?: "this workout"
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete workout?") },
            text = { Text("This removes $name and all its sets. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(logId)
                    pendingDelete = null
                    showMessage("Deleted $name")
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WeekCard(week: WeekSummary) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("This week", style = MaterialTheme.typography.labelLarge)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Stat(week.workoutDays.toString(), if (week.workoutDays == 1) "workout day" else "workout days")
                Stat(week.sets.toString(), if (week.sets == 1) "set" else "sets")
                Stat(week.volumeText, "volume")
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HistoryCard(item: HistoryItem, onClick: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.exerciseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${item.muscleGroupLabel} · ${item.setCount} ${if (item.setCount == 1) "set" else "sets"} · ${item.volumeText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(item.setsText, style = MaterialTheme.typography.bodyMedium)
                if (item.notes.isNotBlank()) {
                    Text(
                        item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${item.exerciseName}")
            }
        }
    }
}

@Composable
private fun EmptyHistory(onStartLogging: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No workouts yet", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Log your first workout and it will show up here, grouped by day.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onStartLogging) { Text("Log a workout") }
    }
}
