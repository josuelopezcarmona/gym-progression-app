package com.gymprogression.recorder.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Reads and writes user preferences such as the weight unit. */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val weightUnit: Flow<WeightUnit> = dataStore.data.map { prefs ->
        prefs[WEIGHT_UNIT]
            ?.let { stored -> WeightUnit.entries.firstOrNull { it.name == stored } }
            ?: WeightUnit.KG
    }

    suspend fun setWeightUnit(unit: WeightUnit) {
        dataStore.edit { prefs -> prefs[WEIGHT_UNIT] = unit.name }
    }

    private companion object {
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
    }
}
