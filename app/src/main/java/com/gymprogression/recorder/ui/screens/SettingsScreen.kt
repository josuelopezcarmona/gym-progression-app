package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gymprogression.recorder.GymApp
import com.gymprogression.recorder.data.settings.Age
import com.gymprogression.recorder.data.settings.Height
import com.gymprogression.recorder.data.settings.Profile
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.WeightUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    val weightUnit: StateFlow<WeightUnit> = repository.weightUnit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightUnit.KG)

    /** null until loaded, so the form starts with the saved values. */
    val profile: StateFlow<Profile?> = repository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch { repository.setWeightUnit(unit) }
    }

    fun saveProfile(profile: Profile) {
        viewModelScope.launch { repository.setProfile(profile) }
    }
}

@Composable
fun SettingsScreen(showMessage: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as GymApp
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(app.container.settingsRepository) }
        }
    )
    val unit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UnitSection(unit = unit, onUnitSelected = viewModel::setWeightUnit)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        profile?.let { saved ->
            // Rebuild the form when the unit changes so height switches between cm and ft/in.
            key(unit) {
                ProfileForm(
                    saved = saved,
                    unit = unit,
                    onSave = { updated ->
                        viewModel.saveProfile(updated)
                        showMessage("Profile saved")
                    },
                    onError = showMessage,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitSection(unit: WeightUnit, onUnitSelected: (WeightUnit) -> Unit) {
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

@Composable
private fun ProfileForm(
    saved: Profile,
    unit: WeightUnit,
    onSave: (Profile) -> Unit,
    onError: (String) -> Unit,
) {
    val savedFeetInches = saved.heightCm?.let(Height::toFeetInches)
    var name by rememberSaveable { mutableStateOf(saved.name) }
    var heightCm by rememberSaveable { mutableStateOf(saved.heightCm?.let(Height::formatCmForInput).orEmpty()) }
    var feet by rememberSaveable { mutableStateOf(savedFeetInches?.first?.toString().orEmpty()) }
    var inches by rememberSaveable { mutableStateOf(savedFeetInches?.second?.toString().orEmpty()) }
    var age by rememberSaveable { mutableStateOf(saved.age()?.toString().orEmpty()) }

    Text("Profile", style = MaterialTheme.typography.titleMedium)
    Text(
        "Your name is used for the greeting on Home. Height and age are kept on this phone only.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = name,
        onValueChange = { name = it.take(40) },
        label = { Text("Name (optional)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
    if (unit == WeightUnit.KG) {
        OutlinedTextField(
            value = heightCm,
            onValueChange = { heightCm = it },
            label = { Text("Height (cm)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = feet,
                onValueChange = { feet = it.filter(Char::isDigit).take(1) },
                label = { Text("Height (ft)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = inches,
                onValueChange = { inches = it.filter(Char::isDigit).take(2) },
                label = { Text("in") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
    }
    OutlinedTextField(
        value = age,
        onValueChange = { age = it.filter(Char::isDigit).take(3) },
        label = { Text("Age") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            val height: Double? = when {
                unit == WeightUnit.KG && heightCm.isBlank() -> null
                unit == WeightUnit.KG -> heightCm.trim().replace(',', '.').toDoubleOrNull() ?: -1.0
                feet.isBlank() && inches.isBlank() -> null
                else -> Height.fromFeetInches(feet.toIntOrNull() ?: 0, inches.toDoubleOrNull() ?: 0.0)
            }
            val ageValue = age.toIntOrNull()
            when {
                height != null && !Height.isValidCm(height) ->
                    onError("Enter a height between ${Height.MIN_CM.toInt()} and ${Height.MAX_CM.toInt()} cm")
                age.isNotBlank() && (ageValue == null || !Age.isValid(ageValue)) ->
                    onError("Enter an age between ${Age.MIN} and ${Age.MAX}")
                else -> onSave(
                    Profile(
                        name = name,
                        heightCm = height,
                        // Keep the stored birth year if the age shown didn't change.
                        birthYear = when {
                            ageValue == null -> null
                            ageValue == saved.age() -> saved.birthYear
                            else -> Age.toBirthYear(ageValue)
                        },
                    )
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Save profile")
    }
}
