package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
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
import com.gymprogression.recorder.data.ExerciseCatalog
import com.gymprogression.recorder.data.ExerciseRepository
import com.gymprogression.recorder.data.model.CatalogExercise
import com.gymprogression.recorder.data.model.CatalogSearch
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogRow(val exercise: CatalogExercise, val alreadyAdded: Boolean)

data class AddExerciseUiState(
    val loading: Boolean = true,
    val query: String = "",
    val group: MuscleGroup? = null,
    val rows: List<CatalogRow> = emptyList(),
)

class AddExerciseViewModel(
    initialGroup: MuscleGroup?,
    private val catalog: ExerciseCatalog,
    private val repository: ExerciseRepository,
) : ViewModel() {

    /**
     * The search text. Kept in Compose state and read directly by the text field, so typing is never
     * delayed by the search. Routing it through the async results flow made the cursor lag (issue #5).
     */
    var query by mutableStateOf("")
        private set

    private val group = MutableStateFlow(initialGroup)
    private val all = MutableStateFlow<List<CatalogExercise>?>(null)

    val state: StateFlow<AddExerciseUiState> = combine(
        snapshotFlow { query }, group, all, repository.observeNames(),
    ) { q, g, exercises, names ->
        if (exercises == null) {
            AddExerciseUiState(loading = true, query = q, group = g)
        } else {
            val added = names.map { it.lowercase() }.toSet()
            AddExerciseUiState(
                loading = false,
                query = q,
                group = g,
                rows = CatalogSearch.search(exercises, q, g).map {
                    CatalogRow(it, alreadyAdded = it.name.lowercase() in added)
                },
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddExerciseUiState(group = initialGroup))

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { all.value = catalog.all() }
    }

    fun onQueryChange(text: String) {
        query = text
    }

    fun setGroup(value: MuscleGroup?) {
        group.value = value
    }

    /** Tapping an exercise adds it; tapping one that's already added removes it again. */
    fun toggle(row: CatalogRow) {
        val exercise = row.exercise
        viewModelScope.launch {
            val message = if (row.alreadyAdded) {
                when (repository.removeByName(exercise.name)) {
                    DeleteExerciseResult.Deleted, DeleteExerciseResult.NotInList ->
                        "Removed ${exercise.name} from your list"
                    DeleteExerciseResult.HiddenKeepingHistory ->
                        "Removed ${exercise.name}. Its past workouts are kept"
                    DeleteExerciseResult.BuiltIn ->
                        "${exercise.name} is a built-in exercise and stays in your list"
                }
            } else {
                when (val result = repository.addFromCatalog(exercise)) {
                    is AddExerciseResult.Added -> "Added ${exercise.name} to ${result.group.label}"
                    is AddExerciseResult.Restored ->
                        "${exercise.name} is back in ${result.group.label} with its past workouts"
                    AddExerciseResult.AlreadyInList -> "${exercise.name} is already in your list"
                }
            }
            _messages.send(message)
        }
    }
}

@Composable
fun AddExerciseScreen(initialGroup: MuscleGroup?, showMessage: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: AddExerciseViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AddExerciseViewModel(initialGroup, app.container.exerciseCatalog, app.container.exerciseRepository)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { showMessage(it) }
    }

    // Start each category at the top of its list.
    LaunchedEffect(state.group) {
        listState.scrollToItem(0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        OutlinedTextField(
            value = viewModel.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text("Search exercises") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (viewModel.query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            FilterChip(
                selected = state.group == null,
                onClick = { viewModel.setGroup(null) },
                label = { Text("All") },
            )
            MuscleGroup.entries.forEach { option ->
                FilterChip(
                    selected = state.group == option,
                    onClick = { viewModel.setGroup(option) },
                    label = { Text(option.label) },
                )
            }
        }
        Text(
            when {
                state.loading -> ""
                state.group == null -> "${state.rows.size} exercises"
                else -> "${state.rows.size} exercises, main ${state.group!!.label.lowercase()} focus first"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        HorizontalDivider(Modifier.padding(top = 8.dp))

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.rows.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No exercises match. Try another word or the All filter.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            else -> LazyColumn(state = listState) {
                items(state.rows, key = { it.exercise.id }) { row ->
                    CatalogItem(row, onToggle = { viewModel.toggle(row) })
                }
            }
        }
    }
}

@Composable
private fun CatalogItem(row: CatalogRow, onToggle: () -> Unit) {
    val exercise = row.exercise
    val details = buildList {
        add(muscleSummary(exercise.primary, exercise.secondary))
        if (exercise.equipment.isNotBlank()) add(exercise.equipment.replaceFirstChar { it.uppercase() })
    }.filter { it.isNotEmpty() }.joinToString("\n")
    ListItem(
        headlineContent = { Text(exercise.name) },
        supportingContent = { Text(details) },
        trailingContent = {
            if (row.alreadyAdded) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "In your list. Tap to remove",
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(Icons.Filled.AddCircleOutline, contentDescription = "Add ${exercise.name}")
            }
        },
        modifier = Modifier.clickable(onClick = onToggle),
    )
}
