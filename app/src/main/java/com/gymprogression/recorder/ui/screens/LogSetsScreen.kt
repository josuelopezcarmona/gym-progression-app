package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gymprogression.recorder.GymApp
import com.gymprogression.recorder.data.WorkoutRepository
import com.gymprogression.recorder.data.liftedSets
import com.gymprogression.recorder.data.model.LiftedSet
import com.gymprogression.recorder.data.model.Muscle
import com.gymprogression.recorder.data.model.MuscleGroup
import com.gymprogression.recorder.data.model.SessionCompare
import com.gymprogression.recorder.data.model.SessionDelta
import com.gymprogression.recorder.data.model.SetInput
import com.gymprogression.recorder.data.model.StrengthMath
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.components.BodyFigure
import com.gymprogression.recorder.ui.components.PlateStack
import com.gymprogression.recorder.ui.formatDay
import com.gymprogression.recorder.ui.formatShortDay
import com.gymprogression.recorder.ui.formatVolume
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One editable row: the text the user typed, in their chosen unit. */
data class SetRow(val key: Int, val weight: String = "", val reps: String = "")

data class Session(val date: LocalDate, val sets: List<LiftedSet>)

/** The last session of this exercise and how it compares to the one before it. */
data class PreviousPerformance(val latest: Session, val delta: SessionDelta?)

data class LogSetsUiState(
    val loading: Boolean = true,
    val exerciseName: String = "",
    val muscleGroup: MuscleGroup = MuscleGroup.OTHER,
    val date: LocalDate = LocalDate.now(),
    val rows: List<SetRow> = listOf(SetRow(key = 0)),
    val notes: String = "",
    val unit: WeightUnit = WeightUnit.KG,
    val primaryMuscles: List<Muscle> = emptyList(),
    val secondaryMuscles: List<Muscle> = emptyList(),
    val previous: PreviousPerformance? = null,
    val isEdit: Boolean = false,
    val showErrors: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
) {
    /** Rows the user has typed anything into. Fully blank rows are skipped on save. */
    val filledRows: List<SetRow> get() = rows.filter { it.weight.isNotBlank() || it.reps.isNotBlank() }

    fun isRowValid(row: SetRow): Boolean =
        SetInput.parseWeight(row.weight) != null && SetInput.parseReps(row.reps) != null

    /** Valid sets converted to kilograms. */
    val validSetsKg: List<LiftedSet>
        get() = filledRows.mapNotNull { row ->
            val weight = SetInput.parseWeight(row.weight) ?: return@mapNotNull null
            val reps = SetInput.parseReps(row.reps) ?: return@mapNotNull null
            LiftedSet(unit.toKg(weight), reps)
        }
}

class LogSetsViewModel(
    private val exerciseId: Long,
    private val logId: Long,
    private val workouts: WorkoutRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LogSetsUiState(isEdit = logId > 0))
    val state: StateFlow<LogSetsUiState> = _state.asStateFlow()

    private val _done = Channel<String>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    private var nextKey = 1

    init {
        viewModelScope.launch {
            val unit = settings.weightUnit.first()
            val exercise = workouts.getExercise(exerciseId)
            val existing = if (logId > 0) workouts.getLog(logId) else null
            val recent = workouts.recentFor(exerciseId, excludeLogId = logId, limit = 2)

            val rows = existing?.liftedSets()?.map { set ->
                SetRow(
                    key = nextKey++,
                    weight = SetInput.formatForInput(unit.fromKg(set.weightKg)),
                    reps = set.reps.toString(),
                )
            }?.ifEmpty { null } ?: listOf(SetRow(key = nextKey++))

            _state.update {
                it.copy(
                    loading = false,
                    exerciseName = exercise?.name ?: "Exercise",
                    muscleGroup = exercise?.muscleGroup ?: MuscleGroup.OTHER,
                    date = existing?.log?.epochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now(),
                    rows = rows,
                    notes = existing?.log?.notes.orEmpty(),
                    unit = unit,
                    primaryMuscles = exercise?.primaryMuscles.orEmpty(),
                    secondaryMuscles = exercise?.secondaryMuscles.orEmpty(),
                    previous = recent.firstOrNull()?.let { latest ->
                        PreviousPerformance(
                            latest = Session(LocalDate.ofEpochDay(latest.log.epochDay), latest.liftedSets()),
                            delta = recent.getOrNull(1)?.let { before ->
                                SessionCompare.compare(latest.liftedSets(), before.liftedSets())
                            },
                        )
                    },
                )
            }
        }
    }

    fun setDate(date: LocalDate) = _state.update { it.copy(date = date) }

    fun setNotes(notes: String) = _state.update { it.copy(notes = notes) }

    fun updateRow(key: Int, weight: String? = null, reps: String? = null) = _state.update { s ->
        s.copy(
            rows = s.rows.map { row ->
                if (row.key != key) row else row.copy(weight = weight ?: row.weight, reps = reps ?: row.reps)
            },
            error = null,
        )
    }

    /** Adds a set, pre-filled with the previous set's values to save typing. */
    fun addRow() = _state.update { s ->
        val previous = s.rows.lastOrNull()
        s.copy(rows = s.rows + SetRow(key = nextKey++, weight = previous?.weight.orEmpty(), reps = previous?.reps.orEmpty()))
    }

    fun removeRow(key: Int) = _state.update { s ->
        if (s.rows.size <= 1) s else s.copy(rows = s.rows.filterNot { it.key == key })
    }

    /** Replaces the rows with the sets from the last session for this exercise. */
    fun copyLastTime() = _state.update { s ->
        val last = s.previous?.latest ?: return@update s
        s.copy(
            rows = last.sets.map { set ->
                SetRow(
                    key = nextKey++,
                    weight = SetInput.formatForInput(s.unit.fromKg(set.weightKg)),
                    reps = set.reps.toString(),
                )
            },
            error = null,
        )
    }

    /** Deletes the workout being edited. */
    fun delete() {
        if (logId <= 0) return
        val name = _state.value.exerciseName
        viewModelScope.launch {
            workouts.delete(logId)
            _done.send("Deleted $name")
        }
    }

    fun save() {
        val s = _state.value
        if (s.saving || s.loading) return
        val filled = s.filledRows
        val error = when {
            filled.isEmpty() -> "Enter the weight and reps for at least one set"
            filled.any { !s.isRowValid(it) } ->
                "Check the highlighted sets. Weight can be 0 for bodyweight moves, and reps must be at least 1"
            s.date.isAfter(LocalDate.now()) -> "The date can't be in the future"
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(showErrors = true, error = error) }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            workouts.save(
                exerciseId = exerciseId,
                epochDay = s.date.toEpochDay(),
                notes = s.notes,
                sets = s.validSetsKg,
                existingLogId = logId.takeIf { it > 0 },
            )
            val count = s.validSetsKg.size
            val setsWord = if (count == 1) "set" else "sets"
            _done.send(
                if (s.isEdit) "Updated ${s.exerciseName}" else "Saved $count $setsWord of ${s.exerciseName}"
            )
        }
    }
}

@Composable
fun LogSetsScreen(exerciseId: Long, logId: Long, onDone: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: LogSetsViewModel = viewModel(
        key = "log_sets_${exerciseId}_$logId",
        factory = viewModelFactory {
            initializer {
                LogSetsViewModel(
                    exerciseId = exerciseId,
                    logId = logId,
                    workouts = app.container.workoutRepository,
                    settings = app.container.settingsRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.done.collect { onDone(it) }
    }

    if (state.loading) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
        }
        return
    }

    LogSetsContent(
        state = state,
        onDateChange = viewModel::setDate,
        onNotesChange = viewModel::setNotes,
        onWeightChange = { key, text -> viewModel.updateRow(key, weight = text) },
        onRepsChange = { key, text -> viewModel.updateRow(key, reps = text) },
        onAddRow = viewModel::addRow,
        onRemoveRow = viewModel::removeRow,
        onCopyLastTime = viewModel::copyLastTime,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
    )
}

@Composable
private fun LogSetsContent(
    state: LogSetsUiState,
    onDateChange: (LocalDate) -> Unit,
    onNotesChange: (String) -> Unit,
    onWeightChange: (Int, String) -> Unit,
    onRepsChange: (Int, String) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: (Int) -> Unit,
    onCopyLastTime: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.exerciseName, style = MaterialTheme.typography.headlineSmall)
                    val muscles = muscleSummary(state.primaryMuscles, state.secondaryMuscles)
                    Text(
                        muscles.ifEmpty { state.muscleGroup.label },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BodyFigure(
                    primary = state.primaryMuscles,
                    secondary = state.secondaryMuscles,
                    figureHeight = 120.dp,
                )
            }
        }
        item {
            OutlinedButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(formatDay(state.date))
            }
        }
        state.previous?.let { previous ->
            item {
                PreviousPerformanceCard(previous, state.unit, onCopy = onCopyLastTime)
            }
        }
        item {
            Text("Sets", style = MaterialTheme.typography.titleMedium)
        }
        itemsIndexed(state.rows, key = { _, row -> row.key }) { index, row ->
            val filled = row.weight.isNotBlank() || row.reps.isNotBlank()
            val weightError = state.showErrors && filled && SetInput.parseWeight(row.weight) == null
            val repsError = state.showErrors && filled && SetInput.parseReps(row.reps) == null
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.width(24.dp),
                )
                OutlinedTextField(
                    value = row.weight,
                    onValueChange = { onWeightChange(row.key, it) },
                    label = { Text("Weight (${state.unit.symbol})") },
                    isError = weightError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = row.reps,
                    onValueChange = { text -> onRepsChange(row.key, text.filter(Char::isDigit)) },
                    label = { Text("Reps") },
                    isError = repsError,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(0.7f),
                )
                IconButton(onClick = { onRemoveRow(row.key) }, enabled = state.rows.size > 1) {
                    Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = "Remove set ${index + 1}")
                }
            }
        }
        item {
            TextButton(onClick = onAddRow) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add set")
            }
        }
        item {
            val volume = StrengthMath.totalVolumeKg(state.validSetsKg)
            Text(
                "Total volume: ${formatVolume(volume, state.unit)}",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        item {
            OutlinedTextField(
                value = state.notes,
                onValueChange = onNotesChange,
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
        }
        state.error?.let { message ->
            item {
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Button(
                onClick = onSave,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isEdit) "Save changes" else "Save workout")
            }
        }
        if (state.isEdit) {
            item {
                Button(
                    onClick = { confirmDelete = true },
                    enabled = !state.saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Delete")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete workout?") },
            text = { Text("This removes ${state.exerciseName} and all its sets. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (showDatePicker) {
        WorkoutDatePicker(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onPicked = {
                onDateChange(it)
                showDatePicker = false
            },
        )
    }
}

@Composable
private fun PreviousPerformanceCard(previous: PreviousPerformance, unit: WeightUnit, onCopy: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("Previous performance", style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatShortDay(previous.latest.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                previous.delta?.let { delta ->
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                        DeltaText(delta.sets, if (kotlin.math.abs(delta.sets) == 1) "set" else "sets")
                        DeltaText(delta.reps, if (kotlin.math.abs(delta.reps) == 1) "rep" else "reps")
                        Text(
                            "vs session before",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                previous.latest.sets.forEach { set ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlateStack(
                            weightKg = set.weightKg,
                            label = if (set.weightKg <= 0.0) "BW" else unit.format(set.weightKg),
                        )
                        Text(
                            "for ${set.reps} ${if (set.reps == 1) "rep" else "reps"}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
            TextButton(onClick = onCopy, modifier = Modifier.align(Alignment.End)) {
                Text("Copy these sets")
            }
        }
    }
}

/** "+1 set" in green, "−4 reps" in red, "±0 reps" in grey. */
@Composable
private fun DeltaText(value: Int, unitWord: String) {
    val (text, color) = when {
        value > 0 -> "+$value $unitWord" to IncreaseGreen
        value < 0 -> "\u2212${-value} $unitWord" to MaterialTheme.colorScheme.error
        else -> "\u00B10 $unitWord" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
}

private val IncreaseGreen = Color(0xFF2E7D32)

private const val MILLIS_PER_DAY = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutDatePicker(initial: LocalDate, onDismiss: () -> Unit, onPicked: (LocalDate) -> Unit) {
    // The date picker works in UTC midnight milliseconds.
    val todayMillis = LocalDate.now().toEpochDay() * MILLIS_PER_DAY
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * MILLIS_PER_DAY,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int): Boolean = year <= LocalDate.now().year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { onPicked(LocalDate.ofEpochDay(it / MILLIS_PER_DAY)) }
                        ?: onDismiss()
                },
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}
