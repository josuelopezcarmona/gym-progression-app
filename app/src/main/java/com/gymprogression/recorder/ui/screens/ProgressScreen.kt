package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import com.gymprogression.recorder.data.liftedSets
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.ExerciseMetric
import com.gymprogression.recorder.data.model.ExerciseSession
import com.gymprogression.recorder.data.model.MuscleGroup
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.TimeRange
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.LineChart
import com.gymprogression.recorder.ui.formatVolume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/** The three charts the Progress tab can show. */
enum class ProgressView(val label: String) {
    STRENGTH("Overall"),
    EXERCISE("Exercise"),
    BODY_WEIGHT("Body weight"),
}

data class ExerciseOption(val id: Long, val name: String, val group: MuscleGroup)

data class ProgressSelection(
    val view: ProgressView = ProgressView.STRENGTH,
    val range: TimeRange = TimeRange.MONTH,
    val metric: ExerciseMetric = ExerciseMetric.ESTIMATED_MAX,
    /** Null means the most recently logged exercise. */
    val exerciseId: Long? = null,
)

data class ProgressUiState(
    val loading: Boolean = true,
    val unit: WeightUnit = WeightUnit.KG,
    val selection: ProgressSelection = ProgressSelection(),
    /** Exercises with at least one log, by name. */
    val exercises: List<ExerciseOption> = emptyList(),
    val exercise: ExerciseOption? = null,
    /** Every point of the chosen chart, all time. Kilograms, or percent for overall strength. */
    val allPoints: List<ChartPoint> = emptyList(),
    val hasWorkouts: Boolean = false,
    val today: Long = LocalDate.now().toEpochDay(),
) {
    val startDay: Long? get() = selection.range.startDay(today)
    val shownPoints: List<ChartPoint> get() = ProgressMath.inRange(allPoints, startDay)
    val change: Double? get() = ProgressMath.changeOverRange(allPoints, startDay)
}

class ProgressViewModel(
    workouts: WorkoutRepository,
    bodyWeights: BodyWeightRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val selection = MutableStateFlow(ProgressSelection())

    val state: StateFlow<ProgressUiState> = combine(
        workouts.observeHistory(), bodyWeights.observeAll(), settings.weightUnit, selection,
    ) { history, weighIns, unit, chosen ->
        // History comes newest first, so the first log is the most recent exercise.
        val exercisesById = LinkedHashMap<Long, ExerciseOption>()
        history.forEach { log ->
            exercisesById.getOrPut(log.exercise.id) {
                ExerciseOption(log.exercise.id, log.exercise.name, log.exercise.muscleGroup)
            }
        }
        val exercise = chosen.exerciseId?.let(exercisesById::get) ?: exercisesById.values.firstOrNull()
        val sessions = history.map {
            ExerciseSession(it.exercise.id, it.exercise.muscleGroup, it.log.epochDay, it.liftedSets())
        }
        val points = when (chosen.view) {
            ProgressView.STRENGTH -> ProgressMath.overallStrengthSeries(sessions)
            ProgressView.EXERCISE -> exercise?.let { option ->
                ProgressMath.exerciseSeries(sessions.filter { it.exerciseId == option.id }, chosen.metric)
            }.orEmpty()
            ProgressView.BODY_WEIGHT -> weighIns.sortedBy { it.epochDay }.map { ChartPoint(it.epochDay, it.weightKg) }
        }
        ProgressUiState(
            loading = false,
            unit = unit,
            selection = chosen,
            exercises = exercisesById.values.sortedBy { it.name.lowercase() },
            exercise = exercise,
            allPoints = points,
            hasWorkouts = history.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun setView(view: ProgressView) = selection.update { it.copy(view = view) }
    fun setRange(range: TimeRange) = selection.update { it.copy(range = range) }
    fun setMetric(metric: ExerciseMetric) = selection.update { it.copy(metric = metric) }
    fun setExercise(id: Long) = selection.update { it.copy(exerciseId = id) }
}

/** "+12.5%" or "−3.0%". */
fun formatPercent(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    return when {
        rounded > 0 -> "+${String.format(Locale.US, "%.1f", rounded)}%"
        rounded < 0 -> "−${String.format(Locale.US, "%.1f", -rounded)}%"
        else -> "0%"
    }
}

/** "in the last 7 days", "in the last 30 days", "in the last year" or "since you started". */
private fun TimeRange.phrase(): String = when (this) {
    TimeRange.WEEK -> "in the last 7 days"
    TimeRange.MONTH -> "in the last 30 days"
    TimeRange.YEAR -> "in the last year"
    TimeRange.ALL -> "since you started"
}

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
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Choice(ProgressView.entries, state.selection.view, { it.label }, viewModel::setView)

        if (state.selection.view == ProgressView.EXERCISE && state.exercises.isNotEmpty()) {
            ExercisePicker(state.exercises, state.exercise, onPicked = { viewModel.setExercise(it.id) })
            Choice(ExerciseMetric.entries, state.selection.metric, { it.label }, viewModel::setMetric)
        }

        Choice(TimeRange.entries, state.selection.range, { it.label }, viewModel::setRange)

        ChartCard(state, onLogWorkout, onLogBodyWeight)

        Text(
            explanation(state),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun explanation(state: ProgressUiState): String = when (state.selection.view) {
    ProgressView.STRENGTH ->
        "Overall strength is the average change in estimated one-rep max across your chest, back and " +
            "legs exercises, each measured against its first session. Tap the chart to read a day."
    ProgressView.EXERCISE -> when (state.selection.metric) {
        ExerciseMetric.ESTIMATED_MAX ->
            "Estimated one-rep max uses the Epley formula on your best set of the day. Tap the chart to read a day."
        ExerciseMetric.VOLUME ->
            "Volume is weight × reps added up over every set that day. Tap the chart to read a day."
    }
    ProgressView.BODY_WEIGHT -> "Your weigh-ins from the Body tab. Tap the chart to read a day."
}

@Composable
private fun ChartCard(state: ProgressUiState, onLogWorkout: () -> Unit, onLogBodyWeight: () -> Unit) {
    val view = state.selection.view
    val unit = state.unit
    val formatValue: (Double) -> String = when {
        view == ProgressView.STRENGTH -> ::formatPercent
        view == ProgressView.EXERCISE && state.selection.metric == ExerciseMetric.VOLUME -> { v -> formatVolume(v, unit) }
        else -> unit::format
    }
    val formatChange: (Double) -> String = when {
        view == ProgressView.STRENGTH -> ::formatPercent
        view == ProgressView.EXERCISE && state.selection.metric == ExerciseMetric.VOLUME -> { v ->
            when {
                abs(unit.fromKg(v)) < 0.5 -> "No change"
                v > 0 -> "+${formatVolume(v, unit)}"
                else -> "−${formatVolume(-v, unit)}"
            }
        }
        else -> { v -> formatWeightChange(v, unit) }
    }
    val title = when (view) {
        ProgressView.STRENGTH -> "Overall strength"
        ProgressView.EXERCISE -> state.exercise?.let { "${it.name} · ${state.selection.metric.label}" } ?: "Exercise"
        ProgressView.BODY_WEIGHT -> "Body weight"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)

            val empty = emptyMessage(state)
            if (empty != null) {
                Text(empty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.allPoints.isEmpty()) {
                    if (view == ProgressView.BODY_WEIGHT) {
                        Button(onClick = onLogBodyWeight) { Text("Log body weight") }
                    } else {
                        Button(onClick = onLogWorkout) { Text("Log a workout") }
                    }
                }
                return@Column
            }

            val shown = state.shownPoints
            Text(formatValue(shown.last().value), style = MaterialTheme.typography.headlineMedium)
            state.change?.let { change ->
                Text(
                    "${formatChange(change)} ${state.selection.range.phrase()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        // For body weight neither direction is "good", so it stays neutral.
                        view == ProgressView.BODY_WEIGHT -> MaterialTheme.colorScheme.onSurfaceVariant
                        change > 1e-9 -> MaterialTheme.colorScheme.primary
                        change < -1e-9 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            LineChart(
                points = shown,
                firstDay = state.startDay ?: shown.first().epochDay,
                lastDay = maxOf(state.today, shown.last().epochDay),
                formatValue = formatValue,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** What to say instead of a chart, or null when there is something to draw. */
private fun emptyMessage(state: ProgressUiState): String? = when {
    state.selection.view != ProgressView.BODY_WEIGHT && !state.hasWorkouts ->
        "No workouts yet. Log one and your progress will show here."
    state.selection.view == ProgressView.BODY_WEIGHT && state.allPoints.isEmpty() ->
        "No weigh-ins yet. Log your body weight and the trend will show here."
    state.selection.view == ProgressView.STRENGTH && state.allPoints.isEmpty() ->
        "Log a chest, back or legs exercise with weight to see your overall strength."
    state.allPoints.isEmpty() -> "Nothing logged for this exercise yet."
    state.shownPoints.isEmpty() -> "Nothing logged ${state.selection.range.phrase()}. Try a longer range."
    else -> null
}

@Composable
private fun <T> Choice(options: List<T>, selected: T, label: (T) -> String, onSelected: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelected(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                label = { Text(label(option), maxLines = 1) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePicker(options: List<ExerciseOption>, selected: ExerciseOption?, onPicked: (ExerciseOption) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.name ?: "",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Exercise") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        onPicked(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
