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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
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
import com.gymprogression.recorder.data.BodyWeightRepository
import com.gymprogression.recorder.data.model.BodyWeightMath
import com.gymprogression.recorder.data.model.SetInput
import com.gymprogression.recorder.data.model.WeighInWithChange
import com.gymprogression.recorder.data.settings.Height
import com.gymprogression.recorder.data.settings.Profile
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import com.gymprogression.recorder.ui.formatDay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class BodyUiState(
    val loading: Boolean = true,
    val unit: WeightUnit = WeightUnit.KG,
    val profile: Profile = Profile(),
    /** Newest first. */
    val weighIns: List<WeighInWithChange> = emptyList(),
)

class BodyViewModel(
    private val bodyWeights: BodyWeightRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<BodyUiState> = combine(
        bodyWeights.observeAll(), settings.weightUnit, settings.profile,
    ) { entries, unit, profile ->
        BodyUiState(loading = false, unit = unit, profile = profile, weighIns = BodyWeightMath.withChanges(entries))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BodyUiState())

    fun save(date: LocalDate, weightKg: Double) {
        viewModelScope.launch { bodyWeights.save(date.toEpochDay(), weightKg) }
    }

    fun delete(epochDay: Long) {
        viewModelScope.launch { bodyWeights.delete(epochDay) }
    }
}

/** "+0.4 kg", "−1.2 lb" or "No change". */
fun formatWeightChange(changeKg: Double, unit: WeightUnit): String {
    val value = Math.round(unit.fromKg(changeKg) * 10) / 10.0
    return when {
        value > 0 -> "+${String.format(Locale.US, "%.1f", value)} ${unit.symbol}"
        value < 0 -> "\u2212${String.format(Locale.US, "%.1f", -value)} ${unit.symbol}"
        else -> "No change"
    }
}

@Composable
fun BodyScreen(onOpenSettings: () -> Unit, showMessage: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: BodyViewModel = viewModel(
        factory = viewModelFactory {
            initializer { BodyViewModel(app.container.bodyWeightRepository, app.container.settingsRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    var epochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var weightText by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by rememberSaveable { mutableStateOf<Long?>(null) }

    if (state.loading) return

    val date = LocalDate.ofEpochDay(epochDay)
    val existing = state.weighIns.firstOrNull { it.weighIn.epochDay == epochDay }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        item(key = "form") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Log body weight", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(formatDay(date))
                    }
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight (${state.unit.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (existing != null) {
                        Text(
                            "You already logged ${state.unit.format(existing.weighIn.weightKg)} for this day. Saving replaces it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            val value = SetInput.parseWeight(weightText)
                            val kg = value?.let(state.unit::toKg)
                            when {
                                kg == null || !BodyWeightMath.isValidKg(kg) -> showMessage(
                                    "Enter a weight between ${state.unit.format(BodyWeightMath.MIN_KG)} and ${state.unit.format(BodyWeightMath.MAX_KG)}"
                                )
                                date.isAfter(LocalDate.now()) -> showMessage("The date can't be in the future")
                                else -> {
                                    viewModel.save(date, kg)
                                    showMessage("Saved ${state.unit.format(kg)} for ${formatDay(date).lowercase().replaceFirstChar { it.uppercase() }}")
                                    weightText = ""
                                    epochDay = LocalDate.now().toEpochDay()
                                    focusManager.clearFocus()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (existing != null) "Update weight" else "Save weight")
                    }
                }
            }
        }
        item(key = "summary") {
            SummaryCard(state, onOpenSettings)
        }
        if (state.weighIns.isNotEmpty()) {
            item(key = "list_title") {
                Text("Weigh-ins", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
            }
            items(state.weighIns, key = { it.weighIn.epochDay }) { entry ->
                SwipeToDeleteWeighIn(
                    entry = entry,
                    unit = state.unit,
                    onClick = {
                        // Load it into the form to edit.
                        epochDay = entry.weighIn.epochDay
                        weightText = SetInput.formatForInput(state.unit.fromKg(entry.weighIn.weightKg))
                    },
                    onDelete = { pendingDelete = entry.weighIn.epochDay },
                )
            }
            item(key = "hint") {
                Text(
                    "Tap a weigh-in to change it. Swipe left to delete it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDatePicker) {
        WorkoutDatePicker(
            initial = date,
            onDismiss = { showDatePicker = false },
            onPicked = {
                epochDay = it.toEpochDay()
                showDatePicker = false
            },
        )
    }

    pendingDelete?.let { day ->
        val label = formatDay(LocalDate.ofEpochDay(day))
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete weigh-in?") },
            text = { Text("This removes the weight logged for $label. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(day)
                    pendingDelete = null
                    showMessage("Deleted weigh-in for $label")
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SummaryCard(state: BodyUiState, onOpenSettings: () -> Unit) {
    val latest = state.weighIns.firstOrNull()
    val profile = state.profile
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Stat(
                    label = "Latest",
                    value = latest?.let { state.unit.format(it.weighIn.weightKg) } ?: "—",
                    detail = latest?.changeKg?.let { formatWeightChange(it, state.unit) },
                )
                Stat("Height", profile.heightCm?.let { Height.format(it, state.unit) } ?: "—")
                Stat("Age", profile.age()?.toString() ?: "—")
            }
            val bmi = if (latest != null && profile.heightCm != null) {
                BodyWeightMath.bmi(latest.weighIn.weightKg, profile.heightCm)
            } else {
                null
            }
            if (bmi != null) {
                Text(
                    "BMI ${String.format(Locale.US, "%.1f", bmi)} · ${BodyWeightMath.bmiCategory(bmi)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!profile.isComplete) {
                Text(
                    "Add your height and age to see your BMI.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onOpenSettings, contentPadding = PaddingValues(0.dp)) {
                Text(if (profile.isComplete) "Edit height and age" else "Add height and age")
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, detail: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteWeighIn(
    entry: WeighInWithChange,
    unit: WeightUnit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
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
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    formatDay(LocalDate.ofEpochDay(entry.weighIn.epochDay)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(unit.format(entry.weighIn.weightKg), style = MaterialTheme.typography.titleMedium)
                    entry.changeKg?.let {
                        Text(
                            formatWeightChange(it, unit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
