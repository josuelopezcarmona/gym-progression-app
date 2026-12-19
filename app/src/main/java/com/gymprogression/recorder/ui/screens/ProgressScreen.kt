package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.gymprogression.recorder.data.model.CalendarExercise
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.LoggedSession
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.data.model.WorkoutDay
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.ChartSeries
import com.gymprogression.recorder.ui.components.LineChart
import com.gymprogression.recorder.ui.components.WorkoutCalendar
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import com.gymprogression.recorder.ui.formatThousands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Locale

data class ExerciseOption(val id: Long, val name: String, val isCompound: Boolean)

/**
 * Strength Index points (100 = where you started) from compound chest, back and legs exercises.
 * Empty when there isn't enough history yet.
 */
fun strengthIndexPoints(logs: List<WorkoutLogWithDetails>): List<ChartPoint> =
    ProgressMath.strengthIndex(
        logs.filter { it.exercise.isCompound && it.exercise.muscleGroup.countsTowardOverallStrength }
            .map { it.toSession() }
    )

fun WorkoutLogWithDetails.toSession() = LoggedSession(exercise.id, log.epochDay, log.createdAtMillis, liftedSets())

/** Groups logs by day for the workout calendar, exercises in the order they were logged. */
fun calendarDays(logs: List<WorkoutLogWithDetails>): Map<Long, WorkoutDay> =
    logs.groupBy { it.log.epochDay }.mapValues { (day, list) ->
        WorkoutDay(
            day,
            list.sortedBy { it.log.createdAtMillis }.map {
                CalendarExercise(
                    name = it.exercise.name,
                    group = it.exercise.muscleGroup,
                    primary = it.exercise.primaryMuscles,
                    secondary = it.exercise.secondaryMuscles,
                    sets = it.liftedSets(),
                )
            },
        )
    }

/** "+5.0%" or "−2.3%". */
fun formatPercent(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    val sign = when {
        rounded > 0 -> "+"
        rounded < 0 -> "\u2212"
        else -> ""
    }
    return "$sign${String.format(Locale.US, "%.1f", kotlin.math.abs(rounded))}%"
}

data class ProgressUiState(
    val loading: Boolean = true,
    val timeline: Timeline = Timeline.MONTH,
    val unit: WeightUnit = WeightUnit.KG,
    val exercises: List<ExerciseOption> = emptyList(),
    val selectedExercise: ExerciseOption? = null,
    /** Total volume per day in thousands of [unit], inside the time range. */
    val volume: List<ChartPoint> = emptyList(),
    /** Estimated one-rep max per day in [unit], inside the time range. */
    val oneRepMax: List<ChartPoint> = emptyList(),
    /** Weigh-ins in [unit], inside the time range. */
    val weighIns: List<ChartPoint> = emptyList(),
    val weightAverage: List<ChartPoint> = emptyList(),
    val hasAnyWeighIns: Boolean = false,
    /** Strength Index inside the time range; empty when there isn't enough history. */
    val strengthIndex: List<ChartPoint> = emptyList(),
    /** The latest Strength Index over all time, or null without enough history. */
    val strengthIndexNow: Double? = null,
    val days: Map<Long, WorkoutDay> = emptyMap(),
)

private data class Selection(val timeline: Timeline, val exerciseId: Long?)

class ProgressViewModel(
    workouts: WorkoutRepository,
    bodyWeights: BodyWeightRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val selection = MutableStateFlow(Selection(Timeline.MONTH, null))

    val state: StateFlow<ProgressUiState> = combine(
        workouts.observeHistory(), bodyWeights.observeAll(), settings.weightUnit, selection,
    ) { logs, weighIns, unit, sel ->
        val exercises = logs.distinctBy { it.exercise.id }
            .map { ExerciseOption(it.exercise.id, it.exercise.name, it.exercise.isCompound) }
        val selected = exercises.firstOrNull { it.id == sel.exerciseId } ?: exercises.firstOrNull()
        fun window(points: List<ChartPoint>) = ProgressMath.inTimeline(points, sel.timeline)

        val sessions = logs.filter { it.exercise.id == selected?.id }.map { it.toSession() }
        val allWeights = weighIns.map { ChartPoint(it.epochDay, unit.fromKg(it.weightKg)) }
        // Index and average use all history, so the start of the range still has its baseline.
        val index = strengthIndexPoints(logs)

        ProgressUiState(
            loading = false,
            timeline = sel.timeline,
            unit = unit,
            exercises = exercises,
            selectedExercise = selected,
            volume = window(ProgressMath.volumeByDay(sessions)).map { it.copy(value = unit.fromKg(it.value) / 1000.0) },
            oneRepMax = if (selected?.isCompound == true) {
                window(ProgressMath.oneRepMaxByDay(sessions)).map { it.copy(value = unit.fromKg(it.value)) }
            } else {
                emptyList()
            },
            weighIns = window(allWeights),
            weightAverage = window(ProgressMath.movingAverage(allWeights)),
            hasAnyWeighIns = allWeights.isNotEmpty(),
            strengthIndex = window(index),
            strengthIndexNow = index.lastOrNull()?.value,
            days = calendarDays(logs),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun setTimeline(timeline: Timeline) {
        selection.value = selection.value.copy(timeline = timeline)
    }

    fun setExercise(id: Long) {
        selection.value = selection.value.copy(exerciseId = id)
    }
}

/**
 * The progress dashboard, top to bottom: exercise progression (total volume, then estimated
 * 1RM for compound exercises), body weight, the Strength Index, and the workout calendar.
 */
@Composable
fun ProgressScreen(onLogWorkout: () -> Unit, onLogBodyWeight: () -> Unit) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: ProgressViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProgressViewModel(
                    app.container.workoutRepository,
                    app.container.bodyWeightRepository,
                    app.container.settingsRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) return
    val unit = state.unit
    val startDay = state.timeline.startDay()
    val rangeEmpty = "Nothing logged in this range. Try a longer one."

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            Timeline.entries.forEach { t ->
                FilterChip(selected = t == state.timeline, onClick = { viewModel.setTimeline(t) }, label = { Text(t.label) })
            }
        }

        // 1. Exercise progression
        SectionTitle("Exercise progression")
        val exercise = state.selectedExercise
        if (exercise == null) {
            EmptyCard("Log a workout to see how each exercise progresses.", "Log a workout", onLogWorkout)
        } else {
            ExercisePicker(state.exercises, exercise, viewModel::setExercise)
            val formatK: (Double) -> String = { formatThousands(it, unit) }
            ChartCard(
                title = "Total volume",
                points = state.volume,
                formatY = formatK,
                startDay = startDay,
                emptyText = rangeEmpty,
                footnote = "Weight × reps added up over every set, in thousands of ${unit.symbol}.",
            )
            if (exercise.isCompound) {
                val formatW: (Double) -> String = { "${String.format(Locale.US, "%.1f", it)} ${unit.symbol}" }
                ChartCard(
                    title = "Estimated one-rep max",
                    points = state.oneRepMax,
                    formatY = formatW,
                    startDay = startDay,
                    emptyText = rangeEmpty,
                    footnote = "Epley formula on your best set of each day: weight × (1 + reps ÷ 30).",
                )
            } else {
                Text(
                    "${exercise.name} is an isolation exercise, so there's no estimated one-rep max chart. " +
                        "It's shown for compound lifts, which work several muscle groups across two or more joints.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 2. Body weight
        SectionTitle("Body weight")
        if (!state.hasAnyWeighIns) {
            EmptyCard("Log your weight on the Body tab to see it here.", "Log body weight", onLogBodyWeight)
        } else {
            val primary = MaterialTheme.colorScheme.primary
            val secondary = MaterialTheme.colorScheme.secondary
            val formatW: (Double) -> String = { "${String.format(Locale.US, "%.1f", it)} ${unit.symbol}" }
            ChartCard(
                title = "Weigh-ins and 7-day average",
                points = state.weighIns,
                series = listOf(
                    ChartSeries(state.weighIns, primary.copy(alpha = 0.5f), showLine = false),
                    ChartSeries(state.weightAverage, secondary, showDots = false, strokeWidth = 3.dp),
                ),
                formatY = formatW,
                startDay = startDay,
                emptyText = "No weigh-ins in this range.",
                footnote = "Dots are weigh-ins. The line averages your weigh-ins from each day and the six days before it.",
            )
        }

        // 3. Strength Index
        SectionTitle("Overall Strength Index")
        val now = state.strengthIndexNow
        if (now == null) {
            Card(Modifier.fillMaxWidth()) {
                Text(
                    "Not enough history yet. Log at least ${ProgressMath.MIN_SESSIONS_FOR_INDEX} sessions of a compound " +
                        "chest, back or legs exercise (like bench press, rows or squats) to start your index.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            ChartCard(
                title = "Strength Index",
                points = state.strengthIndex,
                formatY = { String.format(Locale.US, "%.1f", it) },
                startDay = startDay,
                emptyText = rangeEmpty,
                headline = String.format(Locale.US, "%.1f", now),
                subtitle = "${formatPercent(now - 100.0)} vs. your starting baseline",
                footnote = "100 is where you started. Each compound chest, back and legs exercise is compared with " +
                    "its own first session (estimated one-rep max), then averaged.",
            )
        }

        // 4. Workout calendar
        SectionTitle("Workout calendar")
        Card(Modifier.fillMaxWidth()) {
            WorkoutCalendar(state.days, unit, Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun EmptyCard(message: String, action: String, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}

/**
 * One chart with its latest value, change over the range, and a note. [points] drives the
 * headline; [series] defaults to a single line through [points].
 */
@Composable
private fun ChartCard(
    title: String,
    points: List<ChartPoint>,
    formatY: (Double) -> String,
    startDay: Long?,
    emptyText: String,
    footnote: String,
    series: List<ChartSeries>? = null,
    headline: String? = null,
    subtitle: String? = null,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (points.isEmpty()) {
                headline?.let { Text(it, style = MaterialTheme.typography.headlineMedium) }
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val first = points.first()
            val last = points.last()
            Text(headline ?: formatY(last.value), style = MaterialTheme.typography.headlineMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (points.size > 1) {
                val change = last.value - first.value
                val sign = if (change >= 0) "+" else "\u2212"
                Text(
                    "$sign${formatY(kotlin.math.abs(change))} since ${formatShortDay(LocalDate.ofEpochDay(first.epochDay))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LineChart(
                series = series ?: listOf(ChartSeries(points, MaterialTheme.colorScheme.primary)),
                formatY = formatY,
                formatReadout = { p -> "${formatY(p.value)} · ${formatDay(LocalDate.ofEpochDay(p.epochDay))}" },
                description = "$title chart, latest ${formatY(last.value)}",
                startDay = startDay,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(footnote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePicker(options: List<ExerciseOption>, selected: ExerciseOption?, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Exercise") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        onSelect(option.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

