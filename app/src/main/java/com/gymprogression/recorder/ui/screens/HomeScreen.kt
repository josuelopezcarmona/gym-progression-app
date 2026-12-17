package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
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
import com.gymprogression.recorder.data.model.LoggedSession
import com.gymprogression.recorder.data.model.PersonalBests
import com.gymprogression.recorder.data.model.StrengthMath
import com.gymprogression.recorder.data.settings.Profile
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
import java.time.LocalTime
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

data class LastWorkout(val date: LocalDate, val exercises: List<String>)

data class BestSummary(val exerciseName: String, val date: LocalDate, val maxText: String, val gainText: String)

data class RecentExercise(val id: Long, val name: String)

/** The Get started checklist. Body weight joins it once the Body tab can log weight. */
data class GetStarted(val unitChosen: Boolean, val profileDone: Boolean, val firstWorkout: Boolean) {
    val allDone: Boolean get() = unitChosen && profileDone && firstWorkout
}

data class HomeUiState(
    val loading: Boolean = true,
    val name: String = "",
    val recent: List<RecentExercise> = emptyList(),
    val week: WeekSummary? = null,
    val lastWorkout: LastWorkout? = null,
    val best: BestSummary? = null,
    val getStarted: GetStarted? = null,
    val days: List<HistoryDay> = emptyList(),
)

class HomeViewModel(
    private val workouts: WorkoutRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<HomeUiState> = combine(
        workouts.observeHistory(),
        settings.weightUnit,
        settings.profile,
        settings.unitChosen,
        settings.checklistDismissed,
    ) { logs, unit, profile, unitChosen, dismissed ->
        build(logs, unit, profile, unitChosen, dismissed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun delete(logId: Long) {
        viewModelScope.launch { workouts.delete(logId) }
    }

    fun dismissChecklist() {
        viewModelScope.launch { settings.dismissChecklist() }
    }

    private fun build(
        logs: List<WorkoutLogWithDetails>,
        unit: WeightUnit,
        profile: Profile,
        unitChosen: Boolean,
        dismissed: Boolean,
    ): HomeUiState {
        val checklist = GetStarted(unitChosen, profile.isComplete, logs.isNotEmpty())
        return HomeUiState(
            loading = false,
            name = profile.name,
            recent = logs.distinctBy { it.exercise.id }.take(MAX_RECENT).map { RecentExercise(it.exercise.id, it.exercise.name) },
            week = if (logs.isEmpty()) null else weekSummary(logs, unit),
            lastWorkout = logs.firstOrNull()?.let { latest ->
                val day = latest.log.epochDay
                LastWorkout(
                    date = LocalDate.ofEpochDay(day),
                    exercises = logs.filter { it.log.epochDay == day }.map { it.exercise.name }.distinct(),
                )
            },
            best = bestSummary(logs, unit),
            getStarted = if (dismissed || checklist.allDone) null else checklist,
            days = groupByDay(logs, unit),
        )
    }

    private fun bestSummary(logs: List<WorkoutLogWithDetails>, unit: WeightUnit): BestSummary? {
        val sessions = logs.map { LoggedSession(it.exercise.id, it.log.epochDay, it.log.createdAtMillis, it.liftedSets()) }
        val best = PersonalBests.latest(sessions) ?: return null
        val name = logs.firstOrNull { it.exercise.id == best.exerciseId }?.exercise?.name ?: return null
        return BestSummary(
            exerciseName = name,
            date = LocalDate.ofEpochDay(best.epochDay),
            maxText = unit.format(best.oneRepMaxKg),
            gainText = "+" + unit.format(best.oneRepMaxKg - best.previousBestKg),
        )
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

    private companion object {
        const val MAX_RECENT = 8
    }
}

/** "Good morning" before noon, "Good afternoon" until 6 PM, then "Good evening". */
fun greeting(time: LocalTime = LocalTime.now(), name: String = ""): String {
    val part = when (time.hour) {
        in 0..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    return if (name.isBlank()) part else "$part, ${name.trim()}"
}

@Composable
fun HomeScreen(
    scrollToTopSignal: Int,
    onStartWorkout: () -> Unit,
    onLogExercise: (exerciseId: Long) -> Unit,
    onEditWorkout: (exerciseId: Long, logId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer { HomeViewModel(app.container.workoutRepository, app.container.settingsRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    // Tapping Home while already on Home scrolls back to the top.
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.animateScrollToItem(0)
    }

    if (state.loading) return

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") { Header(state.name) }
        item(key = "start") {
            Button(
                onClick = onStartWorkout,
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Filled.FitnessCenter, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start workout", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (state.recent.isNotEmpty()) {
            item(key = "recent") { RecentExercises(state.recent, onLogExercise) }
        }
        state.getStarted?.let { checklist ->
            item(key = "checklist") {
                GetStartedCard(
                    checklist = checklist,
                    onUnit = onOpenSettings,
                    onProfile = onOpenSettings,
                    onWorkout = onStartWorkout,
                    onDismiss = viewModel::dismissChecklist,
                )
            }
        }
        if (state.week != null || state.lastWorkout != null || state.best != null) {
            item(key = "cards") { SummaryCards(state) }
        }
        if (state.days.isEmpty() && state.getStarted == null) {
            item(key = "empty") {
                Text(
                    "No workouts yet. Tap Start workout to log your first one.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        if (state.days.isNotEmpty()) {
            item(key = "history_title") {
                Text(
                    "History",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
            }
        }
        state.days.forEach { day ->
            item(key = "day_${day.date}") {
                Text(
                    formatDay(day.date),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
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
private fun Header(name: String) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(greeting(name = name), style = MaterialTheme.typography.headlineMedium)
        Text(
            "Log your lifts. Watch your strength climb.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RecentExercises(recent: List<RecentExercise>, onLogExercise: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Jump back in",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(recent, key = { it.id }) { exercise ->
                AssistChip(onClick = { onLogExercise(exercise.id) }, label = { Text(exercise.name) })
            }
        }
    }
}

@Composable
private fun GetStartedCard(
    checklist: GetStarted,
    onUnit: () -> Unit,
    onProfile: () -> Unit,
    onWorkout: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 12.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Get started", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Hide Get started")
                }
            }
            ChecklistRow("Choose kg or lb", checklist.unitChosen, onUnit)
            ChecklistRow("Add your height and age", checklist.profileDone, onProfile)
            ChecklistRow("Log your first workout", checklist.firstWorkout, onWorkout)
        }
    }
}

@Composable
private fun ChecklistRow(label: String, done: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !done, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Icon(
            if (done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = if (done) "Done" else "Not done",
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (done) TextDecoration.LineThrough else null,
        )
    }
}

@Composable
private fun SummaryCards(state: HomeUiState) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.week?.let { week ->
            item(key = "week") {
                SummaryCard("This week") {
                    Text("${week.workoutDays} ${if (week.workoutDays == 1) "day" else "days"}", style = MaterialTheme.typography.titleLarge)
                    Text("${week.sets} ${if (week.sets == 1) "set" else "sets"}", style = MaterialTheme.typography.bodyMedium)
                    Text("${week.volumeText} volume", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        state.lastWorkout?.let { last ->
            item(key = "last") {
                SummaryCard("Last workout") {
                    Text(formatDay(last.date), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(
                        last.exercises.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        state.best?.let { best ->
            item(key = "best") {
                SummaryCard("New personal best") {
                    Text(best.maxText, style = MaterialTheme.typography.titleLarge)
                    Text(best.exerciseName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${best.gainText} est. max · ${formatDay(best.date)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .width(168.dp)
            .height(124.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            content()
        }
    }
}

@Composable
private fun HistoryCard(item: HistoryItem, onClick: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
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
