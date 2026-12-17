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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.LoggedSession
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.ChartSeries
import com.gymprogression.recorder.ui.components.LineChart
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import com.gymprogression.recorder.ui.formatVolume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Locale

enum class ProgressView(val label: String) { OVERALL("Overall"), EXERCISE("Exercise"), BODY("Body weight") }

enum class ExerciseMetric(val label: String) { VOLUME("Total volume"), ONE_REP_MAX("Est. max") }

data class ExerciseOption(val id: Long, val name: String)

private data class Selection(
    val view: ProgressView,
    val timeline: Timeline,
    val exerciseId: Long?,
    val metric: ExerciseMetric,
)

/** Overall strength from chest, back and legs sessions, in % change. */
fun overallStrengthPoints(logs: List<WorkoutLogWithDetails>): List<ChartPoint> =
    ProgressMath.overallStrength(
        logs.filter { it.exercise.muscleGroup.countsTowardOverallStrength }.map { it.toSession() }
    )

fun WorkoutLogWithDetails.toSession() = LoggedSession(exercise.id, log.epochDay, log.createdAtMillis, liftedSets())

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
    val view: ProgressView = ProgressView.OVERALL,
    val timeline: Timeline = Timeline.MONTH,
    val unit: WeightUnit = WeightUnit.KG,
    val exercises: List<ExerciseOption> = emptyList(),
    val selectedExercise: ExerciseOption? = null,
    val metric: ExerciseMetric = ExerciseMetric.VOLUME,
    /** Values already converted to the unit shown on the chart. */
    val main: List<ChartPoint> = emptyList(),
    /** Body weight 7-day average, when showing body weight. */
    val average: List<ChartPoint> = emptyList(),
    val emptyMessage: String? = null,
    /** Which log button to offer under [emptyMessage], if any. */
    val emptyAction: EmptyAction? = null,
)

class ProgressViewModel(
    workouts: WorkoutRepository,
    bodyWeights: BodyWeightRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val selection = MutableStateFlow(Selection(ProgressView.OVERALL, Timeline.MONTH, null, ExerciseMetric.VOLUME))

    val state: StateFlow<ProgressUiState> = combine(
        workouts.observeHistory(), bodyWeights.observeAll(), settings.weightUnit, selection,
    ) { logs, weighIns, unit, sel ->
        val exercises = logs.distinctBy { it.exercise.id }.map { ExerciseOption(it.exercise.id, it.exercise.name) }
        val selected = exercises.firstOrNull { it.id == sel.exerciseId } ?: exercises.firstOrNull()
        val base = ProgressUiState(
            loading = false,
            view = sel.view,
            timeline = sel.timeline,
            unit = unit,
            exercises = exercises,
            selectedExercise = selected,
            metric = sel.metric,
        )
        fun window(points: List<ChartPoint>) = ProgressMath.inTimeline(points, sel.timeline)
        when (sel.view) {
            ProgressView.OVERALL -> {
                val points = window(overallStrengthPoints(logs))
                base.copy(
                    main = points,
                    emptyMessage = if (points.isEmpty()) {
                        "Log chest, back or legs exercises to see your overall strength. It shows how much " +
                            "your estimated max has changed since your first session of each exercise."
                    } else {
                        null
                    },
                    emptyAction = if (points.isEmpty()) EmptyAction.LOG_WORKOUT else null,
                )
            }
            ProgressView.EXERCISE -> {
                val sessions = logs.filter { it.exercise.id == selected?.id }.map { it.toSession() }
                val raw = if (sel.metric == ExerciseMetric.VOLUME) {
                    ProgressMath.volumeByDay(sessions)
                } else {
                    ProgressMath.oneRepMaxByDay(sessions)
                }
                val points = window(raw).map { it.copy(value = unit.fromKg(it.value)) }
                base.copy(
                    main = points,
                    emptyMessage = when {
                        selected == null -> "Log a workout to see progress for each exercise."
                        points.isEmpty() -> "No ${selected.name} sessions in this period. Try a longer timeline."
                        else -> null
                    },
                    emptyAction = if (selected == null) EmptyAction.LOG_WORKOUT else null,
                )
            }
            ProgressView.BODY -> {
                val all = weighIns.map { ChartPoint(it.epochDay, unit.fromKg(it.weightKg)) }
                val points = window(all)
                // Average over all weigh-ins, so the first days of the window still use earlier ones.
                val average = window(ProgressMath.movingAverage(all))
                base.copy(
                    main = points,
                    average = average,
                    emptyMessage = if (points.isEmpty()) {
                        if (all.isEmpty()) "Log your weight on the Body tab to see it here." else "No weigh-ins in this period."
                    } else {
                        null
                    },
                    emptyAction = if (points.isEmpty()) EmptyAction.LOG_BODY_WEIGHT else null,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun setView(view: ProgressView) {
        selection.value = selection.value.copy(view = view)
    }

    fun setTimeline(timeline: Timeline) {
        selection.value = selection.value.copy(timeline = timeline)
    }

    fun setExercise(id: Long) {
        selection.value = selection.value.copy(exerciseId = id)
    }

    fun setMetric(metric: ExerciseMetric) {
        selection.value = selection.value.copy(metric = metric)
    }
}

/** The shortcut offered on an empty chart. */
enum class EmptyAction(val label: String) { LOG_WORKOUT("Log a workout"), LOG_BODY_WEIGHT("Log body weight") }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Segmented(ProgressView.entries, state.view, { it.label }, viewModel::setView)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            Timeline.entries.forEach { t ->
                FilterChip(selected = t == state.timeline, onClick = { viewModel.setTimeline(t) }, label = { Text(t.label) })
            }
        }
        if (state.view == ProgressView.EXERCISE && state.exercises.isNotEmpty()) {
            ExercisePicker(state.exercises, state.selectedExercise, viewModel::setExercise)
            Segmented(ExerciseMetric.entries, state.metric, { it.label }, viewModel::setMetric)
        }
        ChartCard(state) { action ->
            when (action) {
                EmptyAction.LOG_WORKOUT -> onLogWorkout()
                EmptyAction.LOG_BODY_WEIGHT -> onLogBodyWeight()
            }
        }
        Explanation(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
            ) { Text(label(option), maxLines = 1) }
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

@Composable
private fun ChartCard(state: ProgressUiState, onEmptyAction: (EmptyAction) -> Unit) {
    val unit = state.unit
    val formatY: (Double) -> String = when {
        state.view == ProgressView.OVERALL -> ::formatPercent
        state.view == ProgressView.EXERCISE && state.metric == ExerciseMetric.VOLUME ->
            { v -> formatVolume(unit.toKg(v), unit) }
        else -> { v -> "${String.format(Locale.US, "%.1f", v)} ${unit.symbol}" }
    }
    val title = when (state.view) {
        ProgressView.OVERALL -> "Overall strength (chest, back, legs)"
        ProgressView.EXERCISE -> "${state.selectedExercise?.name.orEmpty()}: ${state.metric.label.lowercase()}"
        ProgressView.BODY -> "Body weight"
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            val message = state.emptyMessage
            if (message != null) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.emptyAction?.let { action ->
                    FilledTonalButton(onClick = { onEmptyAction(action) }) { Text(action.label) }
                }
                return@Column
            }
            val first = state.main.first()
            val last = state.main.last()
            Text(formatY(last.value), style = MaterialTheme.typography.headlineMedium)
            if (state.main.size > 1) {
                val change = last.value - first.value
                val changeText = when (state.view) {
                    ProgressView.OVERALL -> "${formatPercent(change).removeSuffix("%")} points"
                    else -> (if (change >= 0) "+" else "\u2212") + formatY(kotlin.math.abs(change))
                }
                Text(
                    "$changeText since ${formatShortDay(LocalDate.ofEpochDay(first.epochDay))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val primary = MaterialTheme.colorScheme.primary
            val secondary = MaterialTheme.colorScheme.secondary
            val series = if (state.view == ProgressView.BODY) {
                listOf(
                    ChartSeries(state.main, primary.copy(alpha = 0.45f), showLine = false),
                    ChartSeries(state.average, secondary, showDots = false, strokeWidth = 3.dp),
                )
            } else {
                listOf(ChartSeries(state.main, primary))
            }
            LineChart(
                series = series,
                formatY = formatY,
                formatReadout = { point ->
                    "${formatY(point.value)} · ${formatDay(LocalDate.ofEpochDay(point.epochDay))}"
                },
                description = "$title chart, latest ${formatY(last.value)}",
                startDay = state.timeline.startDay(),
                modifier = Modifier.padding(top = 8.dp),
            )
            if (state.view == ProgressView.BODY) {
                Text(
                    "Dots are weigh-ins. The line is your 7-day average.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Explanation(state: ProgressUiState) {
    val text = when (state.view) {
        ProgressView.OVERALL ->
            "Overall strength is the average change in estimated one-rep max across your chest, back and legs " +
                "exercises, each compared with your first session of it."
        ProgressView.EXERCISE -> if (state.metric == ExerciseMetric.VOLUME) {
            "Total volume adds up weight × reps for every set on each day."
        } else {
            "Estimated max uses the Epley formula on your best set of each day: weight × (1 + reps ÷ 30)."
        }
        ProgressView.BODY -> null
    } ?: return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
