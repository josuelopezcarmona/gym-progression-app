package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.gymprogression.recorder.data.ExerciseRepository
import com.gymprogression.recorder.data.WorkoutRepository
import com.gymprogression.recorder.data.db.WorkoutLogWithDetails
import com.gymprogression.recorder.data.liftedSets
import com.gymprogression.recorder.data.model.CalendarDay
import com.gymprogression.recorder.data.model.CalendarExercise
import com.gymprogression.recorder.data.model.ChartPoint
import com.gymprogression.recorder.data.model.LoggedSession
import com.gymprogression.recorder.data.model.Movement
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.StrengthIndex
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.data.model.WorkoutCalendar
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.ChartSeries
import com.gymprogression.recorder.ui.components.LineChart
import com.gymprogression.recorder.ui.components.WorkoutCalendarCard
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

fun WorkoutLogWithDetails.toSession() = LoggedSession(exercise.id, log.epochDay, log.createdAtMillis, liftedSets())

/**
 * The Overall Strength Index from the user's compound lifts, leaving out [excluded] ones.
 * Null when there isn't enough history yet.
 */
fun strengthIndexFor(logs: List<WorkoutLogWithDetails>, excluded: Set<Long> = emptySet()): StrengthIndex? =
    ProgressMath.strengthIndex(
        logs.filter { it.exercise.movement == Movement.COMPOUND && it.exercise.id !in excluded }.map { it.toSession() }
    )

/** "+5.0%" or "−2.3%". */
fun formatPercent(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    val sign = when {
        rounded > 0 -> "+"
        rounded < 0 -> "\u2212"
        else -> ""
    }
    return "$sign${String.format(Locale.US, "%.1f", abs(rounded))}%"
}

/** Kilograms to thousands of pounds, the unit of the volume chart. */
fun kgToThousandLb(kg: Double): Double = kg / WeightUnit.KG_PER_LB / 1000.0

/** "12.4k lb". */
fun formatThousandLb(value: Double): String = "${String.format(Locale.US, "%.1f", value)}k lb"

data class ExerciseOption(val id: Long, val name: String, val movement: Movement)

/** A compound lift that can go into the strength index. */
data class StrengthLift(val id: Long, val name: String, val sessions: Int, val included: Boolean)

data class ProgressUiState(
    val loading: Boolean = true,
    val timeline: Timeline = Timeline.MONTH,
    val unit: WeightUnit = WeightUnit.KG,
    val today: LocalDate = LocalDate.now(),
    val hasWorkouts: Boolean = false,

    // 1. Exercise progression
    val exercises: List<ExerciseOption> = emptyList(),
    val selectedExercise: ExerciseOption? = null,
    /** Thousands of pounds, inside the timeline. */
    val volume: List<ChartPoint> = emptyList(),
    /** In the user's unit, inside the timeline. Only for compound exercises. */
    val oneRepMax: List<ChartPoint> = emptyList(),

    // 2. Body weight, in the user's unit, inside the timeline
    val hasWeighIns: Boolean = false,
    val weighIns: List<ChartPoint> = emptyList(),
    val weightAverage: List<ChartPoint> = emptyList(),

    // 3. Overall Strength Index
    val strengthLifts: List<StrengthLift> = emptyList(),
    /** Null when there isn't enough history to calculate it. */
    val strengthIndex: StrengthIndex? = null,
    /** The index inside the timeline. */
    val strengthShown: List<ChartPoint> = emptyList(),

    // 4. Calendar
    val calendar: Map<Long, CalendarDay> = emptyMap(),
)

private data class Selection(val timeline: Timeline, val exerciseId: Long?)

class ProgressViewModel(
    workouts: WorkoutRepository,
    bodyWeights: BodyWeightRepository,
    private val exerciseRepository: ExerciseRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val selection = MutableStateFlow(Selection(Timeline.MONTH, null))

    val state: StateFlow<ProgressUiState> = combine(
        workouts.observeHistory(), bodyWeights.observeAll(), settings.weightUnit, settings.strengthExcluded, selection,
    ) { logs, weighIns, unit, excluded, sel ->
        val today = LocalDate.now()
        fun window(points: List<ChartPoint>) = ProgressMath.inTimeline(points, sel.timeline, today)

        // History is newest first, so the default exercise is the one trained most recently.
        val exercises = logs.distinctBy { it.exercise.id }
            .map { ExerciseOption(it.exercise.id, it.exercise.name, it.exercise.movement) }
        val selected = exercises.firstOrNull { it.id == sel.exerciseId } ?: exercises.firstOrNull()
        val sessions = logs.filter { it.exercise.id == selected?.id }.map { it.toSession() }

        val allWeighIns = weighIns.map { ChartPoint(it.epochDay, unit.fromKg(it.weightKg)) }

        val compoundLogs = logs.filter { it.exercise.movement == Movement.COMPOUND }
        val strengthLifts = compoundLogs.groupBy { it.exercise.id }.map { (id, list) ->
            StrengthLift(
                id = id,
                name = list.first().exercise.name,
                sessions = ProgressMath.oneRepMaxByDay(list.map { it.toSession() }).size,
                included = id !in excluded,
            )
        }.sortedBy { it.name.lowercase() }
        val index = strengthIndexFor(logs, excluded)

        ProgressUiState(
            loading = false,
            timeline = sel.timeline,
            unit = unit,
            today = today,
            hasWorkouts = logs.isNotEmpty(),
            exercises = exercises.sortedBy { it.name.lowercase() },
            selectedExercise = selected,
            volume = window(ProgressMath.volumeByDay(sessions)).map { it.copy(value = kgToThousandLb(it.value)) },
            oneRepMax = if (selected?.movement == Movement.COMPOUND) {
                window(ProgressMath.oneRepMaxByDay(sessions)).map { it.copy(value = unit.fromKg(it.value)) }
            } else {
                emptyList()
            },
            hasWeighIns = allWeighIns.isNotEmpty(),
            weighIns = window(allWeighIns),
            // Averaged over every weigh-in, so the first days of the window still use earlier ones.
            weightAverage = window(ProgressMath.rollingAverage(allWeighIns)),
            strengthLifts = strengthLifts,
            strengthIndex = index,
            strengthShown = index?.let { window(it.points) }.orEmpty(),
            calendar = calendarDays(logs),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun setTimeline(timeline: Timeline) {
        selection.value = selection.value.copy(timeline = timeline)
    }

    fun setExercise(id: Long) {
        selection.value = selection.value.copy(exerciseId = id)
    }

    fun setMovement(exerciseId: Long, movement: Movement) {
        viewModelScope.launch { exerciseRepository.setMovement(exerciseId, movement) }
    }

    fun setInStrengthIndex(exerciseId: Long, included: Boolean) {
        viewModelScope.launch { settings.setInStrengthIndex(exerciseId, included) }
    }

    private fun calendarDays(logs: List<WorkoutLogWithDetails>): Map<Long, CalendarDay> =
        WorkoutCalendar.byDay(
            // Oldest first, so each day lists exercises in the order they were logged.
            logs.sortedWith(compareBy({ it.log.epochDay }, { it.log.createdAtMillis })).map { log ->
                log.log.epochDay to CalendarExercise(
                    logId = log.log.id,
                    exerciseId = log.exercise.id,
                    name = log.exercise.name,
                    group = log.exercise.muscleGroup,
                    primaryMuscles = log.exercise.primaryMuscles,
                    sets = log.liftedSets(),
                )
            }
        )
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
                    app.container.exerciseRepository,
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
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            Timeline.entries.forEach { t ->
                FilterChip(selected = t == state.timeline, onClick = { viewModel.setTimeline(t) }, label = { Text(t.label) })
            }
        }

        // 1. Exercise progression: total volume, then estimated 1RM for compound lifts.
        SectionTitle("Exercise progression")
        if (state.exercises.isEmpty()) {
            EmptyCard("Log a workout to see your progress for each exercise.", "Log a workout", onLogWorkout)
        } else {
            ExercisePicker(state.exercises, state.selectedExercise, viewModel::setExercise)
            state.selectedExercise?.let { exercise ->
                MovementRow(exercise) { viewModel.setMovement(exercise.id, it) }
                VolumeCard(state, exercise)
                if (exercise.movement == Movement.COMPOUND) OneRepMaxCard(state, exercise)
            }
        }

        // 2. Body weight: weigh-ins as dots and a 7-day rolling average.
        SectionTitle("Body weight")
        BodyWeightCard(state, onLogBodyWeight)

        // 3. Overall Strength Index.
        SectionTitle("Overall Strength Index")
        StrengthCard(state, onLogWorkout, viewModel::setInStrengthIndex)

        // 4. Workout calendar.
        WorkoutCalendarCard(days = state.calendar, unit = state.unit, today = state.today)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun EmptyCard(message: String, action: String?, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null) FilledTonalButton(onClick = onAction) { Text(action) }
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

/** Shows whether the exercise is compound or isolation, and lets the user change it. */
@Composable
private fun MovementRow(exercise: ExerciseOption, onChange: (Movement) -> Unit) {
    val other = if (exercise.movement == Movement.COMPOUND) Movement.ISOLATION else Movement.COMPOUND
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${exercise.movement.label} movement",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { onChange(other) }) { Text("Mark as ${other.label.lowercase()}") }
    }
}

@Composable
private fun ChartCard(
    title: String,
    headline: String?,
    subline: String?,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            headline?.let { Text(it, style = MaterialTheme.typography.headlineMedium) }
            subline?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun Placeholder(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** "+1.2k lb since Dec 1" style change line, or null with fewer than two points. */
private fun changeLine(points: List<ChartPoint>, format: (Double) -> String): String? {
    if (points.size < 2) return null
    val change = points.last().value - points.first().value
    val sign = if (change >= 0) "+" else "\u2212"
    return "$sign${format(abs(change))} since ${formatShortDay(LocalDate.ofEpochDay(points.first().epochDay))}"
}

@Composable
private fun VolumeCard(state: ProgressUiState, exercise: ExerciseOption) {
    val points = state.volume
    ChartCard(
        title = "Total volume",
        headline = points.lastOrNull()?.let { formatThousandLb(it.value) },
        subline = changeLine(points, ::formatThousandLb),
    ) {
        if (points.isEmpty()) {
            Placeholder("No ${exercise.name} sessions ${rangePhrase(state.timeline)}. Try a longer range.")
        } else {
            LineChart(
                series = listOf(ChartSeries(points, MaterialTheme.colorScheme.primary)),
                formatY = { String.format(Locale.US, "%.1fk", it) },
                formatReadout = { "${formatThousandLb(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay))}" },
                description = "${exercise.name} total volume chart, latest ${formatThousandLb(points.last().value)}",
                startDay = state.timeline.startDay(state.today),
                endDay = state.today.toEpochDay(),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Caption("Sets × reps × weight, added up over every set each day, in thousands of pounds.")
    }
}

@Composable
private fun OneRepMaxCard(state: ProgressUiState, exercise: ExerciseOption) {
    val points = state.oneRepMax
    val format: (Double) -> String = { "${String.format(Locale.US, "%.1f", it)} ${state.unit.symbol}" }
    ChartCard(
        title = "Estimated one-rep max",
        headline = points.lastOrNull()?.let { format(it.value) },
        subline = changeLine(points, format),
    ) {
        if (points.isEmpty()) {
            Placeholder("No weighted ${exercise.name} sets ${rangePhrase(state.timeline)}.")
        } else {
            LineChart(
                series = listOf(ChartSeries(points, MaterialTheme.colorScheme.tertiary)),
                formatY = { String.format(Locale.US, "%.0f", it) },
                formatReadout = { "${format(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay))}" },
                description = "${exercise.name} estimated one-rep max chart, latest ${format(points.last().value)}",
                startDay = state.timeline.startDay(state.today),
                endDay = state.today.toEpochDay(),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Caption("Epley formula on your best set each day: weight × (1 + reps ÷ 30). Shown for compound lifts only.")
    }
}

@Composable
private fun BodyWeightCard(state: ProgressUiState, onLogBodyWeight: () -> Unit) {
    if (!state.hasWeighIns) {
        EmptyCard("Log your weight on the Body tab to see it here.", "Log body weight", onLogBodyWeight)
        return
    }
    val format: (Double) -> String = { "${String.format(Locale.US, "%.1f", it)} ${state.unit.symbol}" }
    val average = state.weightAverage
    ChartCard(
        title = "Weigh-ins and 7-day average",
        headline = average.lastOrNull()?.let { "${format(it.value)} avg" },
        subline = state.weighIns.lastOrNull()?.let {
            "Last weigh-in ${format(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay), state.today)}"
        },
    ) {
        if (state.weighIns.isEmpty() && average.isEmpty()) {
            Placeholder("No weigh-ins ${rangePhrase(state.timeline)}.")
        } else {
            val dotColor = MaterialTheme.colorScheme.primary
            LineChart(
                // Weigh-ins first, so taps read actual weigh-ins.
                series = listOf(
                    ChartSeries(state.weighIns, dotColor.copy(alpha = 0.55f), showLine = false),
                    ChartSeries(average, MaterialTheme.colorScheme.secondary, showDots = false, strokeWidth = 3.dp),
                ),
                formatY = { String.format(Locale.US, "%.1f", it) },
                formatReadout = { "${format(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay))}" },
                description = "Body weight chart with 7-day average",
                startDay = state.timeline.startDay(state.today),
                endDay = state.today.toEpochDay(),
                modifier = Modifier.padding(top = 4.dp),
            )
            Legend(listOf(dotColor.copy(alpha = 0.55f) to "Weigh-in", MaterialTheme.colorScheme.secondary to "7-day average"))
        }
        Caption("The average on each day uses your weigh-ins from that day and the six days before it.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrengthCard(
    state: ProgressUiState,
    onLogWorkout: () -> Unit,
    onToggle: (Long, Boolean) -> Unit,
) {
    val index = state.strengthIndex
    val shown = state.strengthShown
    val format: (Double) -> String = { String.format(Locale.US, "%.1f", it) }
    ChartCard(
        title = "Strength index (100 = your starting point)",
        headline = index?.points?.lastOrNull()?.let { format(it.value) },
        subline = index?.points?.lastOrNull()?.let { "${formatPercent(it.value - 100.0)} vs. your baselines" },
    ) {
        when {
            !state.hasWorkouts -> {
                Placeholder("Log some compound lifts to build your strength index.")
                FilledTonalButton(onClick = onLogWorkout) { Text("Log a workout") }
            }
            index == null -> Placeholder(notEnoughMessage(state.strengthLifts))
            shown.isEmpty() -> Placeholder("No compound sessions ${rangePhrase(state.timeline)}. Try a longer range.")
            else -> LineChart(
                series = listOf(ChartSeries(shown, MaterialTheme.colorScheme.primary)),
                formatY = { String.format(Locale.US, "%.0f", it) },
                formatReadout = { "${format(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay))}" },
                description = "Strength index chart, latest ${format(shown.last().value)}",
                startDay = state.timeline.startDay(state.today),
                endDay = state.today.toEpochDay(),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (state.strengthLifts.isNotEmpty()) {
            Text("Lifts in the index", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.strengthLifts.forEach { lift ->
                    FilterChip(
                        selected = lift.included,
                        onClick = { onToggle(lift.id, !lift.included) },
                        label = { Text("${lift.name} (${lift.sessions})") },
                    )
                }
            }
        }
        Caption(
            "Each compound lift is compared with its own first session (its baseline), so heavy and light " +
                "lifts count equally. The index averages those changes. A lift needs " +
                "${ProgressMath.MIN_SESSIONS_PER_LIFT} sessions to count, and the index needs " +
                "${ProgressMath.MIN_LIFTS_FOR_INDEX} such lifts. Numbers in brackets are sessions logged.",
        )
    }
}

private fun notEnoughMessage(lifts: List<StrengthLift>): String {
    val ready = lifts.count { it.included && it.sessions >= ProgressMath.MIN_SESSIONS_PER_LIFT }
    return "Not enough history yet. The index needs at least ${ProgressMath.MIN_LIFTS_FOR_INDEX} compound lifts " +
        "with ${ProgressMath.MIN_SESSIONS_PER_LIFT}+ sessions each. You have $ready."
}

@Composable
private fun Legend(items: List<Pair<Color, String>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { (color, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(10.dp)) { drawCircle(color) }
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun rangePhrase(timeline: Timeline): String = when (timeline) {
    Timeline.WEEK -> "in the last 7 days"
    Timeline.MONTH -> "in the last 30 days"
    Timeline.YEAR -> "in the last year"
    Timeline.YTD -> "this year"
    Timeline.ALL -> "yet"
}
