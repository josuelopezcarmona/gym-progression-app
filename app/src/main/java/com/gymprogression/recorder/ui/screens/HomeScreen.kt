package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import com.gymprogression.recorder.data.BodyWeightRepository
import com.gymprogression.recorder.data.WorkoutRepository
import com.gymprogression.recorder.data.db.WorkoutLogWithDetails
import com.gymprogression.recorder.data.liftedSets
import com.gymprogression.recorder.data.model.BestSet
import com.gymprogression.recorder.data.model.BodyWeightMath
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.ui.components.Sparkline
import com.gymprogression.recorder.data.model.WeighIn
import com.gymprogression.recorder.data.model.LiftedSet
import com.gymprogression.recorder.data.settings.Profile
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.formatDay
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
    /** The highest-volume set, e.g. "100 kg for 8 reps". */
    val bestSetText: String,
    val notes: String,
)

data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>)

/** A workout is a day with at least one logged exercise. */
data class WeekSummary(val workouts: Int)

data class LastWorkout(val date: LocalDate, val muscles: List<String>)

data class RecentExercise(val id: Long, val name: String)

/** Overall Strength Index change since the baselines, and recent points for a small chart. */
data class StrengthSummary(val changeText: String, val recent: List<ChartPoint>)

data class BodyWeightSummary(val weightText: String, val changeText: String?, val date: LocalDate)

/** The Get started checklist. */
data class GetStarted(
    val unitChosen: Boolean,
    val profileDone: Boolean,
    val firstWorkout: Boolean,
    val bodyWeight: Boolean,
) {
    val allDone: Boolean get() = unitChosen && profileDone && firstWorkout && bodyWeight
}

/** Settings values the Home page needs, grouped to keep the combine below readable. */
private data class HomeSettings(
    val unit: WeightUnit,
    val profile: Profile,
    val unitChosen: Boolean,
    val dismissed: Boolean,
    val strengthExcluded: Set<Long>,
)

data class HomeUiState(
    val loading: Boolean = true,
    val name: String = "",
    val recent: List<RecentExercise> = emptyList(),
    val week: WeekSummary? = null,
    val lastWorkout: LastWorkout? = null,
    val bodyWeight: BodyWeightSummary? = null,
    val strength: StrengthSummary? = null,
    val getStarted: GetStarted? = null,
    val days: List<HistoryDay> = emptyList(),
)

class HomeViewModel(
    private val workouts: WorkoutRepository,
    bodyWeights: BodyWeightRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val homeSettings = combine(
        settings.weightUnit,
        settings.profile,
        settings.unitChosen,
        settings.checklistDismissed,
        settings.strengthExcluded,
    ) { unit, profile, unitChosen, dismissed, excluded ->
        HomeSettings(unit, profile, unitChosen, dismissed, excluded)
    }

    val state: StateFlow<HomeUiState> = combine(
        workouts.observeHistory(),
        bodyWeights.observeAll(),
        homeSettings,
    ) { logs, weighIns, s ->
        build(logs, weighIns, s.unit, s.profile, s.unitChosen, s.dismissed, s.strengthExcluded)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun delete(logId: Long) {
        viewModelScope.launch { workouts.delete(logId) }
    }

    fun dismissChecklist() {
        viewModelScope.launch { settings.dismissChecklist() }
    }

    private fun build(
        logs: List<WorkoutLogWithDetails>,
        weighIns: List<WeighIn>,
        unit: WeightUnit,
        profile: Profile,
        unitChosen: Boolean,
        dismissed: Boolean,
        strengthExcluded: Set<Long>,
    ): HomeUiState {
        val checklist = GetStarted(unitChosen, profile.isComplete, logs.isNotEmpty(), weighIns.isNotEmpty())
        val latestWeight = BodyWeightMath.withChanges(weighIns).firstOrNull()
        return HomeUiState(
            loading = false,
            name = profile.name,
            recent = logs.filterNot { it.exercise.isHidden }.distinctBy { it.exercise.id }.take(MAX_RECENT).map { RecentExercise(it.exercise.id, it.exercise.name) },
            week = if (logs.isEmpty()) null else weekSummary(logs),
            lastWorkout = logs.firstOrNull()?.let { latest ->
                val day = latest.log.epochDay
                LastWorkout(
                    date = LocalDate.ofEpochDay(day),
                    // The main focus muscle of each exercise that day, e.g. "Chest, Triceps".
                    muscles = logs.filter { it.log.epochDay == day }
                        .map { it.exercise.primaryMuscles.firstOrNull()?.label ?: it.exercise.muscleGroup.label }
                        .distinct(),
                )
            },
            bodyWeight = latestWeight?.let {
                BodyWeightSummary(
                    weightText = unit.format(it.weighIn.weightKg),
                    changeText = it.changeKg?.let { change -> formatWeightChange(change, unit) },
                    date = LocalDate.ofEpochDay(it.weighIn.epochDay),
                )
            },
            strength = strengthIndexFor(logs, strengthExcluded)?.points?.takeIf { it.size >= 2 }?.let { points ->
                StrengthSummary(
                    // The index is 100 at the baselines, so 112 reads as +12%.
                    changeText = formatPercent(points.last().value - 100.0),
                    recent = ProgressMath.inTimeline(points, Timeline.YEAR).ifEmpty { points },
                )
            },
            getStarted = if (dismissed || checklist.allDone) null else checklist,
            days = groupByDay(logs, unit),
        )
    }

    private fun groupByDay(logs: List<WorkoutLogWithDetails>, unit: WeightUnit): List<HistoryDay> =
        logs.groupBy { it.log.epochDay }
            .map { (day, dayLogs) ->
                HistoryDay(
                    date = LocalDate.ofEpochDay(day),
                    items = dayLogs.map { log ->
                        HistoryItem(
                            logId = log.log.id,
                            exerciseId = log.exercise.id,
                            exerciseName = log.exercise.name,
                            bestSetText = BestSet.highestVolume(log.liftedSets())?.let { formatBestSet(it, unit) }.orEmpty(),
                            notes = log.log.notes,
                        )
                    },
                )
            }
            .sortedByDescending { it.date }

    /** Workouts this week, Monday to today. */
    private fun weekSummary(logs: List<WorkoutLogWithDetails>): WeekSummary {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        return WeekSummary(workouts = logs.filter { it.log.epochDay >= monday }.map { it.log.epochDay }.distinct().size)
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
    onLogBodyWeight: () -> Unit,
    onLogExercise: (exerciseId: Long) -> Unit,
    onEditWorkout: (exerciseId: Long, logId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    showMessage: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    app.container.workoutRepository,
                    app.container.bodyWeightRepository,
                    app.container.settingsRepository,
                )
            }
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
        item(key = "log_weight") {
            OutlinedButton(
                onClick = onLogBodyWeight,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Filled.MonitorWeight, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log body weight")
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
                    onBodyWeight = onLogBodyWeight,
                    onDismiss = viewModel::dismissChecklist,
                )
            }
        }
        if (state.week != null || state.lastWorkout != null || state.bodyWeight != null || state.strength != null) {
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
                SwipeToDeleteHistoryCard(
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
            "Log your lifts.",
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
    onBodyWeight: () -> Unit,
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
            ChecklistRow("Log your body weight", checklist.bodyWeight, onBodyWeight)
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
                    Text(week.workouts.toString(), style = MaterialTheme.typography.displaySmall)
                    Text(if (week.workouts == 1) "workout" else "workouts", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        state.strength?.let { strength ->
            item(key = "strength") {
                SummaryCard("Strength") {
                    Text(strength.changeText, style = MaterialTheme.typography.titleLarge)
                    Text("since you started", style = MaterialTheme.typography.bodySmall)
                    Sparkline(
                        points = strength.recent,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .padding(top = 4.dp),
                    )
                }
            }
        }
        state.bodyWeight?.let { weight ->
            item(key = "weight") {
                SummaryCard("Body weight") {
                    Text(weight.weightText, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(weight.changeText ?: "First weigh-in", style = MaterialTheme.typography.bodyMedium)
                    Text(formatDay(weight.date), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        state.lastWorkout?.let { last ->
            item(key = "last") {
                SummaryCard("Last workout") {
                    Text(formatDay(last.date), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(
                        last.muscles.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteHistoryCard(item: HistoryItem, onClick: () -> Unit, onDelete: () -> Unit) {
    // Swiping left asks for confirmation; the card always springs back until the user confirms.
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        modifier = Modifier.padding(horizontal = 16.dp),
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.error, MaterialTheme.shapes.medium)
                    .padding(end = 24.dp),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onError)
            }
        },
    ) {
        HistoryCard(item, onClick)
    }
}

@Composable
private fun HistoryCard(item: HistoryItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(item.exerciseName, style = MaterialTheme.typography.titleLarge)
            if (item.bestSetText.isNotEmpty()) {
                Text(item.bestSetText, style = MaterialTheme.typography.bodyLarge)
            }
            if (item.notes.isNotBlank()) {
                Text(
                    item.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "100 kg for 8 reps", or "Bodyweight for 12 reps" for 0 kg sets. */
fun formatBestSet(set: LiftedSet, unit: WeightUnit): String {
    val weight = if (set.weightKg <= 0.0) "Bodyweight" else unit.format(set.weightKg)
    return "$weight for ${set.reps} ${if (set.reps == 1) "rep" else "reps"}"
}
