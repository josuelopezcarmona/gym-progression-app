package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gymprogression.recorder.GymApp
import com.gymprogression.recorder.data.AddExerciseResult
import com.gymprogression.recorder.data.DeleteExerciseResult
import com.gymprogression.recorder.data.ExerciseRepository
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class LogWorkoutViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val _selectedGroup = MutableStateFlow(MuscleGroup.CHEST)
    val selectedGroup: StateFlow<MuscleGroup> = _selectedGroup.asStateFlow()

    /** null while the first load is in progress. */
    val exercises: StateFlow<List<ExerciseEntity>?> = _selectedGroup
        .flatMapLatest { repository.observeByGroup(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun selectGroup(group: MuscleGroup) {
        _selectedGroup.value = group
    }

    /** Returns true when the dialog can close. */
    fun addExercise(name: String, group: MuscleGroup, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            when (repository.addCustom(name, group)) {
                AddExerciseResult.Added -> {
                    _selectedGroup.value = group
                    _messages.send("Added ${name.trim()} to ${group.label}")
                    onDone(true)
                }
                AddExerciseResult.Blank -> {
                    _messages.send("Type a name for the exercise")
                    onDone(false)
                }
                AddExerciseResult.Duplicate -> {
                    _messages.send("An exercise with that name already exists")
                    onDone(false)
                }
            }
        }
    }

    fun deleteExercise(exercise: ExerciseEntity) {
        viewModelScope.launch {
            val message = when (val result = repository.delete(exercise)) {
                DeleteExerciseResult.Deleted -> "Deleted ${exercise.name}"
                DeleteExerciseResult.BuiltIn -> "Built-in exercises can't be deleted"
                is DeleteExerciseResult.HasLogs ->
                    "${exercise.name} has ${result.count} logged workouts, so it can't be deleted"
            }
            _messages.send(message)
        }
    }

    fun onExerciseTapped(exercise: ExerciseEntity) {
        viewModelScope.launch {
            _messages.send("Logging sets for ${exercise.name} arrives in the next update")
        }
    }
}

@Composable
fun LogWorkoutScreen() {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: LogWorkoutViewModel = viewModel(
        factory = viewModelFactory {
            initializer { LogWorkoutViewModel(app.container.exerciseRepository) }
        }
    )
    val group by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add exercise") },
            )
        },
        // The app-level Scaffold already handles system bar insets.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Text(
                "Pick a muscle group",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
            MuscleGroupPicker(
                selected = group,
                onSelected = viewModel::selectGroup,
                modifier = Modifier.padding(16.dp),
            )
            HorizontalDivider()
            ExerciseList(
                exercises = exercises,
                onTap = viewModel::onExerciseTapped,
                onDelete = viewModel::deleteExercise,
            )
        }
    }

    if (showAddDialog) {
        AddExerciseDialog(
            initialGroup = group,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, chosenGroup ->
                viewModel.addExercise(name, chosenGroup) { close -> if (close) showAddDialog = false }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuscleGroupPicker(
    selected: MuscleGroup,
    onSelected: (MuscleGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        MuscleGroup.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelected(option) },
                shape = SegmentedButtonDefaults.itemShape(index, MuscleGroup.entries.size),
                icon = {},
            ) {
                Text(option.label, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ExerciseList(
    exercises: List<ExerciseEntity>?,
    onTap: (ExerciseEntity) -> Unit,
    onDelete: (ExerciseEntity) -> Unit,
) {
    when {
        exercises == null -> Unit
        exercises.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No exercises here yet. Tap Add exercise to create one.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        else -> LazyColumn(
            // Leave room at the bottom so the last item isn't hidden behind the button.
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            items(exercises, key = { it.id }) { exercise ->
                ListItem(
                    headlineContent = { Text(exercise.name) },
                    supportingContent = if (exercise.isCustom) {
                        { Text("Custom") }
                    } else {
                        null
                    },
                    trailingContent = if (exercise.isCustom) {
                        {
                            IconButton(onClick = { onDelete(exercise) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${exercise.name}")
                            }
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.clickable { onTap(exercise) },
                )
            }
        }
    }
}

@Composable
private fun AddExerciseDialog(
    initialGroup: MuscleGroup,
    onDismiss: () -> Unit,
    onConfirm: (String, MuscleGroup) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(initialGroup) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add exercise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Muscle group", style = MaterialTheme.typography.labelLarge)
                MuscleGroupPicker(selected = group, onSelected = { group = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, group) }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
