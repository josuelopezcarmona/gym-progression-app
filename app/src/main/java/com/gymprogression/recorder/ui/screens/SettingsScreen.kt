package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    val weightUnit: StateFlow<WeightUnit> = repository.weightUnit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightUnit.KG)

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch { repository.setWeightUnit(unit) }
    }
}

@Composable
fun SettingsScreen() {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(app.container.settingsRepository) }
        }
    )
    val unit by viewModel.weightUnit.collectAsStateWithLifecycle()
    SettingsContent(unit = unit, onUnitSelected = viewModel::setWeightUnit)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsContent(unit: WeightUnit, onUnitSelected: (WeightUnit) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Weight unit", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            WeightUnit.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == unit,
                    onClick = { onUnitSelected(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, WeightUnit.entries.size),
                ) {
                    Text(if (option == WeightUnit.KG) "Kilograms (kg)" else "Pounds (lb)")
                }
            }
        }
        Text(
            "Example: 100 kg shows as ${unit.format(100.0)}. Your saved history is never changed when you switch.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
