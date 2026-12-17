package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.gymprogression.recorder.data.DeleteExerciseResult
import com.gymprogression.recorder.data.ExerciseRepository
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.model.Muscle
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

    fun deleteExercise(exercise: ExerciseEntity) {
        viewModelScope.launch {
            val message = when (repository.delete(exercise)) {
                DeleteExerciseResult.Deleted -> "Removed ${exercise.name} from your list"
                DeleteExerciseResult.HiddenKeepingHistory ->
                    "Removed ${exercise.name}. Its past workouts are kept"
                DeleteExerciseResult.BuiltIn -> "Built-in exercises can't be removed"
                DeleteExerciseResult.NotInList -> "${exercise.name} isn't in your list"
            }
            _messages.send(message)
        }
    }
}

/** "Chest · also Shoulders, Triceps" */
fun muscleSummary(primary: List<Muscle>, secondary: List<Muscle>): String {
    val main = primary.joinToString { it.label }
    val also = secondary.joinToString { it.label }
    return when {
        main.isEmpty() && also.isEmpty() -> ""
        also.isEmpty() -> main
        main.isEmpty() -> "Also $also"
        else -> "$main · also $also"
    }
}

@Composable
fun LogWorkoutScreen(
    onExerciseSelected: (Long) -> Unit,
    onAddExercise: (MuscleGroup) -> Unit,
    showMessage: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: LogWorkoutViewModel = viewModel(
        factory = viewModelFactory {
            initializer { LogWorkoutViewModel(app.container.exerciseRepository) }
        }
    )
    val group by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { showMessage(it) }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddExercise(group) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add exercise") },
            )
        },
        // The app-level Scaffold already handles system bar insets.
        contentWindowInsets = WindowInsets(0),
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
                onTap = { onExerciseSelected(it.id) },
                onDelete = viewModel::deleteExercise,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuscleGroupPicker(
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
                Text(option.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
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
                "No exercises here yet. Tap Add exercise to pick one from the exercise list.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        else -> LazyColumn(
            // Leave room at the bottom so the last item isn't hidden behind the button.
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            items(exercises, key = { it.id }) { exercise ->
                val muscles = muscleSummary(exercise.primaryMuscles, exercise.secondaryMuscles)
                ListItem(
                    headlineContent = { Text(exercise.name) },
                    supportingContent = if (muscles.isNotEmpty()) {
                        { Text(muscles) }
                    } else {
                        null
                    },
                    trailingContent = if (exercise.isCustom) {
                        {
                            IconButton(onClick = { onDelete(exercise) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove ${exercise.name}")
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
