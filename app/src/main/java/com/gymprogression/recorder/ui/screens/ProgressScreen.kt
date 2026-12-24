package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.gymprogression.recorder.data.model.Period
import com.gymprogression.recorder.data.model.PeriodComparison
import com.gymprogression.recorder.data.model.PeriodMath
import com.gymprogression.recorder.data.model.ProgressMath
import com.gymprogression.recorder.data.model.StrengthIndex
import com.gymprogression.recorder.data.model.Timeline
import com.gymprogression.recorder.data.model.WorkoutCalendar
import com.gymprogression.recorder.data.model.percentChange
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.ChartSeries
import com.gymprogression.recorder.ui.components.ChartView
import com.gymprogression.recorder.ui.components.LARGE_TEXT
import com.gymprogression.recorder.ui.components.LineChart
import com.gymprogression.recorder.ui.components.PeriodChart
import com.gymprogression.recorder.ui.components.PeriodCharts
import com.gymprogression.recorder.ui.components.PeriodLegend
import com.gymprogression.recorder.ui.components.PeriodLine
import com.gymprogression.recorder.ui.components.SegmentedToggle
import com.gymprogression.recorder.ui.components.WorkoutCalendarCard
import com.gymprogression.recorder.ui.components.valueRange
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import com.gymprogression.recorder.ui.theme.ComparisonTheme
import com.gymprogression.recorder.ui.theme.LocalReducedMotion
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

/** Everything logged for one exercise, oldest first. The screen cuts out the days it shows. */
data class ExerciseSeries(
    val exercise: ExerciseOption,
    /** Thousands of pounds. */
    val volume: List<ChartPoint>,
    /** In the user's unit. */
    val oneRepMax: List<ChartPoint>,
)

data class ProgressUiState(
    val loading: Boolean = true,
    val timeline: Timeline = Timeline.MONTH,
    val unit: WeightUnit = WeightUnit.KG,
    val today: LocalDate = LocalDate.now(),
    val hasWorkouts: Boolean = false,

    // 1. The current period against the previous one
    /** Null on Overall until there are two separate four-week periods. */
    val comparison: PeriodComparison? = null,
    /** The day Overall can start comparing, while it can't yet. */
    val overallReadyDay: Long? = null,
    val liftNames: Map<Long, String> = emptyMap(),

    // 2. Exercise progression
    val exercises: List<ExerciseOption> = emptyList(),
    val selected: ExerciseSeries? = null,
    /** A second exercise to set beside [selected], if the user picked one. */
    val other: ExerciseSeries? = null,

    // 3. Body weight, in the user's unit
    val weighIns: List<ChartPoint> = emptyList(),
    val weightAverage: List<ChartPoint> = emptyList(),

    // 4. Overall Strength Index
    val strengthLifts: List<StrengthLift> = emptyList(),
    /** Null when there isn't enough history to calculate it. */
    val strengthIndex: StrengthIndex? = null,
    /** The index inside the timeline. */
    val strengthShown: List<ChartPoint> = emptyList(),

    // 5. Calendar
    val calendar: Map<Long, CalendarDay> = emptyMap(),
)

private data class Selection(val timeline: Timeline, val exerciseId: Long?, val otherId: Long? = null)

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

        // History is newest first, so the default exercise is the one trained most recently.
        val exercises = logs.distinctBy { it.exercise.id }
            .map { ExerciseOption(it.exercise.id, it.exercise.name, it.exercise.movement) }
        val selected = exercises.firstOrNull { it.id == sel.exerciseId } ?: exercises.firstOrNull()
        val other = exercises.firstOrNull { it.id == sel.otherId && it.id != selected?.id }
        fun series(exercise: ExerciseOption): ExerciseSeries {
            val sessions = logs.filter { it.exercise.id == exercise.id }.map { it.toSession() }
            return ExerciseSeries(
                exercise = exercise,
                volume = ProgressMath.volumeByDay(sessions).map { it.copy(value = kgToThousandLb(it.value)) },
                oneRepMax = ProgressMath.oneRepMaxByDay(sessions).map { it.copy(value = unit.fromKg(it.value)) },
            )
        }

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

        // Overall starts at the first workout, or the first weigh-in when no workout is logged.
        val firstDay = logs.minOfOrNull { it.log.epochDay } ?: weighIns.minOfOrNull { it.epochDay }
        val periods = PeriodMath.periodsFor(sel.timeline, firstDay, today)
        val compoundIds = compoundLogs.map { it.exercise.id }.toSet()

        ProgressUiState(
            loading = false,
            timeline = sel.timeline,
            unit = unit,
            today = today,
            hasWorkouts = logs.isNotEmpty(),
            comparison = periods?.let {
                PeriodMath.compare(it, logs.map { log -> log.toSession() }, weighIns, compoundIds, compoundIds - excluded)
            },
            overallReadyDay = if (periods == null) firstDay?.let(PeriodMath::overallReadyDay) else null,
            liftNames = exercises.associate { it.id to it.name },
            exercises = exercises.sortedBy { it.name.lowercase() },
            selected = selected?.let(::series),
            other = other?.let(::series),
            weighIns = allWeighIns,
            // Averaged over every weigh-in, so the first days of a period still use earlier ones.
            weightAverage = ProgressMath.rollingAverage(allWeighIns),
            strengthLifts = strengthLifts,
            strengthIndex = index,
            strengthShown = index?.let { ProgressMath.inTimeline(it.points, sel.timeline, today) }.orEmpty(),
            calendar = calendarDays(logs),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState())

    fun setTimeline(timeline: Timeline) {
        selection.value = selection.value.copy(timeline = timeline)
    }

    fun setExercise(id: Long) {
        selection.value = selection.value.copy(exerciseId = id)
    }

    /** Sets a second exercise beside the selected one, or null to go back to comparing periods. */
    fun setOtherExercise(id: Long?) {
        // Pins the selected exercise too, so logging another one can't swap it out.
        val current = selection.value
        selection.value = current.copy(exerciseId = current.exerciseId ?: state.value.selected?.exercise?.id, otherId = id)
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

    val names = PeriodNames.of(state.timeline)
    val stacked = LocalDensity.current.fontScale > LARGE_TEXT
    val metrics = state.comparison?.let { metricsFor(it, state.liftNames, state.unit) }.orEmpty()
    val differences = metrics.filter { it.percent != null }
    var view by rememberSaveable { mutableStateOf(ChartView.SIDE_BY_SIDE) }
    val blocks = blocksFor(state, metrics, differences, stacked)

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    fun goTo(block: Block) {
        val index = blocks.indexOf(block)
        if (index < 0) return
        scope.launch { if (reducedMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index) }
    }
    val actions = BentoActions(
        onStrength = { goTo(Block.INDEX_TITLE) },
        onExercise = { id ->
            viewModel.setExercise(id)
            viewModel.setOtherExercise(null)
            goTo(Block.EXERCISE_TITLE)
        },
        onBodyWeight = { goTo(Block.WEIGHT_TITLE) },
        onWorkouts = { goTo(Block.CALENDAR) },
    )

    val content: @Composable (Block) -> Unit = { block ->
        val comparison = state.comparison
        when (block) {
            Block.HEADER -> Header(state, names, viewModel::setTimeline)
            Block.BADGE -> comparison?.strength?.let { ResultBadge(it) }
            Block.BENTO -> comparison?.let { BentoGrid(it, names, state.liftNames, state.unit, stacked, actions) }
            Block.PERIODS_TITLE -> SectionTitle("Period by period")
            Block.COLUMNS -> comparison?.let {
                val (previous, current) = periodSides(it, metrics, names, state.today)
                PeriodColumns(previous, current)
            }
            Block.PREVIOUS_HEADER -> comparison?.let { PeriodSideHeader(periodSides(it, metrics, names, state.today).first) }
            Block.PREVIOUS -> comparison?.let {
                PeriodSideCard(periodSides(it, metrics, names, state.today).first, showHeader = false)
            }
            Block.CURRENT_HEADER -> comparison?.let { PeriodSideHeader(periodSides(it, metrics, names, state.today).second) }
            Block.CURRENT -> comparison?.let {
                PeriodSideCard(periodSides(it, metrics, names, state.today).second, showHeader = false)
            }
            Block.DIFFERENCE_TITLE -> SectionTitle("What changed")
            Block.DIFFERENCE -> DifferenceCard(differences, names)
            Block.VIEW_TOGGLE -> SegmentedToggle(ChartView.entries, view, { it.label }, { view = it })
            Block.EXERCISE_TITLE -> SectionTitle("Exercise progression")
            Block.EXERCISE -> ExerciseSection(state, names, view, viewModel, onLogWorkout)
            Block.WEIGHT_TITLE -> SectionTitle("Body weight")
            Block.WEIGHT -> BodyWeightCard(state, names, view, onLogBodyWeight)
            Block.INDEX_TITLE -> SectionTitle("Overall Strength Index")
            Block.INDEX -> StrengthCard(state, onLogWorkout, viewModel::setInStrengthIndex)
            Block.CALENDAR -> WorkoutCalendarCard(
                days = state.calendar,
                unit = state.unit,
                today = state.today,
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
            )
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    ) {
        blocks.forEach { block ->
            if (stacked && block.pinsWhenStacked) {
                stickyHeader(key = block.name) { _ ->
                    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp)) {
                        content(block)
                    }
                }
            } else {
                item(key = block.name) { content(block) }
            }
        }
    }
}

/**
 * The parts of the page, top to bottom. With large text the period columns are stacked and their
 * labels stay pinned while you scroll. Later titles pin as well, or "Current" would stay up there
 * over parts of the page it has nothing to do with.
 */
private enum class Block(val pinsWhenStacked: Boolean = false) {
    HEADER,
    BADGE,
    BENTO,
    PERIODS_TITLE,
    COLUMNS,
    PREVIOUS_HEADER(true),
    PREVIOUS,
    CURRENT_HEADER(true),
    CURRENT,
    DIFFERENCE_TITLE(true),
    DIFFERENCE,
    VIEW_TOGGLE,
    EXERCISE_TITLE(true),
    EXERCISE,
    WEIGHT_TITLE(true),
    WEIGHT,
    INDEX_TITLE(true),
    INDEX,
    CALENDAR,
}

/** Leaves out every part that has no data behind it. */
private fun blocksFor(
    state: ProgressUiState,
    metrics: List<Metric>,
    differences: List<Metric>,
    stacked: Boolean,
): List<Block> = buildList {
    add(Block.HEADER)
    val comparison = state.comparison
    if (comparison?.strength != null) add(Block.BADGE)
    if (comparison != null && comparison.hasSummary) add(Block.BENTO)
    if (metrics.isNotEmpty()) {
        add(Block.PERIODS_TITLE)
        if (stacked) {
            addAll(listOf(Block.PREVIOUS_HEADER, Block.PREVIOUS, Block.CURRENT_HEADER, Block.CURRENT))
        } else {
            add(Block.COLUMNS)
        }
    }
    if (differences.isNotEmpty()) {
        add(Block.DIFFERENCE_TITLE)
        add(Block.DIFFERENCE)
    }
    // Without two things to draw there is nothing to switch between.
    if (state.other != null || differences.isNotEmpty()) add(Block.VIEW_TOGGLE)
    addAll(
        listOf(
            Block.EXERCISE_TITLE, Block.EXERCISE, Block.WEIGHT_TITLE, Block.WEIGHT,
            Block.INDEX_TITLE, Block.INDEX, Block.CALENDAR,
        ),
    )
}

private val PeriodComparison.hasSummary: Boolean
    get() = strength != null || bestRecord != null || topImproving != null ||
        (previous.hasWorkouts && current.hasWorkouts) ||
        (previous.bodyWeightKg != null && current.bodyWeightKg != null)

/** Names the comparison, picks the range, and says plainly when a period has nothing in it. */
@Composable
private fun Header(state: ProgressUiState, names: PeriodNames, onTimeline: (Timeline) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(names.title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        SegmentedToggle(Timeline.entries, state.timeline, { it.label }, onTimeline)
        val comparison = state.comparison
        if (comparison != null) {
            PeriodKey(comparison, names, state.today)
            val missing = listOfNotNull(
                names.inPrevious.takeUnless { comparison.previous.hasWorkouts },
                names.inCurrent.takeUnless { comparison.current.hasWorkouts },
            )
            if (state.hasWorkouts && missing.isNotEmpty()) {
                Note("No workouts logged ${missing.joinToString(" or ")}.")
            }
        } else {
            state.overallReadyDay?.let {
                Note(
                    "Overall compares your first 4 weeks with your latest 4. You need 8 weeks of history for that, " +
                        "which you'll have on ${formatDay(LocalDate.ofEpochDay(it))}.",
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun EmptyCard(message: String, action: String?, onAction: () -> Unit) {
    Panel {
        Note(message)
        if (action != null) FilledTonalButton(onClick = onAction) { Text(action) }
    }
}

/** A dropdown of exercises. With [noneLabel] it can also be left empty. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePicker(
    label: String,
    options: List<ExerciseOption>,
    selected: ExerciseOption?,
    onSelect: (Long?) -> Unit,
    noneLabel: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    fun pick(id: Long?) {
        onSelect(id)
        expanded = false
    }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.name ?: noneLabel.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (noneLabel != null) DropdownMenuItem(text = { Text(noneLabel) }, onClick = { pick(null) })
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option.name) }, onClick = { pick(option.id) })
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
private fun ExerciseSection(
    state: ProgressUiState,
    names: PeriodNames,
    view: ChartView,
    viewModel: ProgressViewModel,
    onLogWorkout: () -> Unit,
) {
    val selected = state.selected
    if (selected == null) {
        EmptyCard("Log a workout to see your progress for each exercise.", "Log a workout", onLogWorkout)
        return
    }
    val exercise = selected.exercise
    val other = state.other
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ExercisePicker("Exercise", state.exercises, exercise, { id -> id?.let(viewModel::setExercise) })
        if (state.exercises.size > 1) {
            ExercisePicker(
                label = "Compare with another exercise",
                options = state.exercises.filter { it.id != exercise.id },
                selected = other?.exercise,
                onSelect = viewModel::setOtherExercise,
                noneLabel = "None",
            )
        }
        MovementRow(exercise) { viewModel.setMovement(exercise.id, it) }
        VolumeCard(state, names, view, selected, other)
        // Estimated maxes are for compound lifts only, so both exercises have to be.
        if (listOfNotNull(selected, other).all { it.exercise.movement == Movement.COMPOUND }) {
            OneRepMaxCard(state, names, view, selected, other)
        } else if (other != null) {
            Note("Estimated one-rep max can only be compared between two compound lifts.")
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    headline: String?,
    subline: String?,
    content: @Composable () -> Unit,
) {
    Panel(spacing = 6.dp) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        headline?.let { Text(it, style = MaterialTheme.typography.headlineMedium) }
        subline?.let { Note(it) }
        content()
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** How one kind of value is written and summed up on its charts. */
private class ChartFormat(
    val value: (Double) -> String,
    val axis: (Double) -> String,
    /** One number for a whole period, read out by TalkBack. */
    val summary: (List<ChartPoint>) -> Double,
) {
    val readout: (ChartPoint) -> String = { "${value(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay))}" }

    /** "Bench press e1RM: 205 lb last month, 215 lb this month, up 4.9%". */
    fun describe(name: String, previous: List<ChartPoint>, current: List<ChartPoint>, names: PeriodNames): String {
        val before = previous.takeIf { it.isNotEmpty() }?.let(summary)
        val now = current.takeIf { it.isNotEmpty() }?.let(summary)
        return "$name: " + listOfNotNull(
            before?.let { "${value(it)} ${names.inPrevious}" },
            now?.let { "${value(it)} ${names.inCurrent}" },
            percentChange(before, now)?.let(::spokenPercent),
        ).joinToString(", ")
    }
}

private val volumeFormat = ChartFormat(
    value = ::formatThousandLb,
    axis = { String.format(Locale.US, "%.1fk", it) },
    summary = { points -> points.sumOf { it.value } },
)

private fun weightFormat(unit: WeightUnit, axis: String, summary: (List<ChartPoint>) -> Double) = ChartFormat(
    value = { "${String.format(Locale.US, "%.1f", it)} ${unit.symbol}" },
    axis = { String.format(Locale.US, axis, it) },
    summary = summary,
)

private fun List<ChartPoint>.within(period: Period): List<ChartPoint> = filter { it.epochDay in period }

/**
 * The previous and the current period of one series. A period without data is named in a sentence
 * instead of drawn. Overall also shows the whole history, since its two periods skip the middle.
 */
@Composable
private fun PeriodSeriesCharts(
    state: ProgressUiState,
    names: PeriodNames,
    view: ChartView,
    name: String,
    /** What is missing when a period is empty, such as "Bench Press sessions". */
    entries: String,
    points: List<ChartPoint>,
    format: ChartFormat,
    /** The joined-up line when it isn't simply the points, such as a rolling average. */
    average: List<ChartPoint>? = null,
) {
    val colors = ComparisonTheme.colors
    state.comparison?.periods?.let { periods ->
        val previous = PeriodLine(
            names.previous, periods.previous, points.within(periods.previous), colors.previous,
            line = (average ?: points).within(periods.previous), dashed = true,
        )
        val current = PeriodLine(
            names.current, periods.current, points.within(periods.current), colors.current,
            line = (average ?: points).within(periods.current),
        )
        val description = format.describe(name, previous.dots, current.dots, names)
        val top = Modifier.padding(top = 4.dp)
        val drawn = listOf(previous, current).filter { it.dots.isNotEmpty() }
        when (drawn.size) {
            2 -> PeriodCharts(previous, current, view, format.axis, format.readout, description, top)
            1 -> {
                PeriodLegend(drawn, top)
                PeriodChart(drawn, valueRange(drawn), format.axis, description, formatReadout = format.readout)
            }
        }
        if (previous.dots.isEmpty()) Note("No $entries ${names.inPrevious}.")
        if (current.dots.isEmpty()) Note("No $entries ${names.inCurrent}.")
    }
    if (state.timeline == Timeline.ALL && points.isNotEmpty()) {
        Text("Whole history", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        val series = if (average == null) {
            listOf(ChartSeries(points, colors.current))
        } else {
            // Weigh-ins first, so taps read actual weigh-ins.
            listOf(
                ChartSeries(points, colors.current.copy(alpha = 0.55f), showLine = false),
                ChartSeries(average, colors.neutral, showDots = false, strokeWidth = 3.dp),
            )
        }
        LineChart(
            series = series,
            formatY = format.axis,
            formatReadout = format.readout,
            description = "$name, whole history, latest ${format.value(points.last().value)}",
            endDay = state.today.toEpochDay(),
        )
    }
}

/** Two exercises over the same days, in place of two periods of one exercise. */
@Composable
private fun TwoExerciseCharts(
    state: ProgressUiState,
    names: PeriodNames,
    view: ChartView,
    first: Pair<String, List<ChartPoint>>,
    second: Pair<String, List<ChartPoint>>,
    format: ChartFormat,
) {
    // On Overall that is the whole history.
    val start = state.timeline.startDay(state.today)
        ?: (first.second + second.second).minOfOrNull { it.epochDay }
        ?: return
    val period = Period(start, state.today.toEpochDay())
    val inRange = if (state.timeline == Timeline.ALL) "overall" else names.inCurrent
    val lines = listOf(
        PeriodLine(first.first, period, first.second.within(period), ComparisonTheme.colors.current),
        PeriodLine(second.first, period, second.second.within(period), ComparisonTheme.colors.neutral, dashed = true),
    )
    val drawn = lines.filterNot { it.isEmpty }
    val description = drawn.joinToString(", ") { "${it.label}: ${format.value(format.summary(it.dots))} $inRange" }
    when (drawn.size) {
        2 -> PeriodCharts(lines[0], lines[1], view, format.axis, format.readout, description, Modifier.padding(top = 4.dp))
        1 -> {
            PeriodLegend(drawn, Modifier.padding(top = 4.dp))
            PeriodChart(drawn, valueRange(drawn), format.axis, description, formatReadout = format.readout)
        }
    }
    lines.filter { it.isEmpty }.forEach { Note("No ${it.label} sessions $inRange.") }
}

/** "+1.2k lb since Dec 1" style change line, or null with fewer than two points. */
private fun changeLine(points: List<ChartPoint>, format: (Double) -> String): String? {
    if (points.size < 2) return null
    val change = points.last().value - points.first().value
    val sign = if (change >= 0) "+" else "\u2212"
    return "$sign${format(abs(change))} since ${formatShortDay(LocalDate.ofEpochDay(points.first().epochDay))}"
}

@Composable
private fun VolumeCard(
    state: ProgressUiState,
    names: PeriodNames,
    view: ChartView,
    selected: ExerciseSeries,
    other: ExerciseSeries?,
) {
    val name = selected.exercise.name
    val shown = ProgressMath.inTimeline(selected.volume, state.timeline, state.today)
    ChartCard(
        title = "Total volume",
        headline = shown.lastOrNull()?.takeIf { other == null }?.let { formatThousandLb(it.value) },
        subline = changeLine(shown, ::formatThousandLb).takeIf { other == null },
    ) {
        if (other == null) {
            PeriodSeriesCharts(state, names, view, "$name total volume", "$name sessions", selected.volume, volumeFormat)
        } else {
            TwoExerciseCharts(
                state, names, view, name to selected.volume, other.exercise.name to other.volume, volumeFormat,
            )
        }
        Caption("Sets × reps × weight, added up over every set each day, in thousands of pounds.")
    }
}

@Composable
private fun OneRepMaxCard(
    state: ProgressUiState,
    names: PeriodNames,
    view: ChartView,
    selected: ExerciseSeries,
    other: ExerciseSeries?,
) {
    val name = selected.exercise.name
    val format = weightFormat(state.unit, "%.0f") { points -> points.maxOf { it.value } }
    val shown = ProgressMath.inTimeline(selected.oneRepMax, state.timeline, state.today)
    ChartCard(
        title = "Estimated one-rep max (e1RM)",
        headline = shown.lastOrNull()?.takeIf { other == null }?.let { format.value(it.value) },
        subline = changeLine(shown, format.value).takeIf { other == null },
    ) {
        if (other == null) {
            PeriodSeriesCharts(state, names, view, "$name e1RM", "weighted $name sets", selected.oneRepMax, format)
        } else {
            TwoExerciseCharts(
                state, names, view, name to selected.oneRepMax, other.exercise.name to other.oneRepMax, format,
            )
        }
        Caption("Epley formula on your best set each day: weight × (1 + reps ÷ 30). Shown for compound lifts only.")
    }
}

@Composable
private fun BodyWeightCard(state: ProgressUiState, names: PeriodNames, view: ChartView, onLogBodyWeight: () -> Unit) {
    if (state.weighIns.isEmpty()) {
        EmptyCard("Log your weight on the Body tab to see it here.", "Log body weight", onLogBodyWeight)
        return
    }
    val format = weightFormat(state.unit, "%.1f") { points -> points.map { it.value }.average() }
    val weighIns = ProgressMath.inTimeline(state.weighIns, state.timeline, state.today)
    val average = ProgressMath.inTimeline(state.weightAverage, state.timeline, state.today)
    ChartCard(
        title = "Weigh-ins and 7-day average",
        headline = average.lastOrNull()?.let { "${format.value(it.value)} avg" },
        subline = weighIns.lastOrNull()?.let {
            "Last weigh-in ${format.value(it.value)} · ${formatDay(LocalDate.ofEpochDay(it.epochDay), state.today)}"
        },
    ) {
        PeriodSeriesCharts(
            state, names, view, "Average body weight", "weigh-ins", state.weighIns, format, average = state.weightAverage,
        )
        Caption(
            "Dots are weigh-ins and the line is the 7-day average: each day uses your weigh-ins from that day " +
                "and the six days before it.",
        )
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
                Note("Log some compound lifts to build your strength index.")
                FilledTonalButton(onClick = onLogWorkout) { Text("Log a workout") }
            }
            index == null -> Note(notEnoughMessage(state.strengthLifts))
            shown.isEmpty() -> Note("No compound sessions ${rangePhrase(state.timeline)}. Try a longer range.")
            else -> LineChart(
                series = listOf(ChartSeries(shown, ComparisonTheme.colors.current)),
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
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun rangePhrase(timeline: Timeline): String = when (timeline) {
    Timeline.WEEK -> "in the last 7 days"
    Timeline.MONTH -> "in the last 30 days"
    Timeline.YEAR -> "in the last year"
    Timeline.ALL -> "yet"
}
