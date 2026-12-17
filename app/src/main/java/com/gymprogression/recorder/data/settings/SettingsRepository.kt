package com.gymprogression.recorder.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Reads and writes user preferences: weight unit, profile, and Home page choices. */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val weightUnit: Flow<WeightUnit> = dataStore.data.map { prefs ->
        prefs[WEIGHT_UNIT]
            ?.let { stored -> WeightUnit.entries.firstOrNull { it.name == stored } }
            ?: WeightUnit.KG
    }

    /** True once the user has picked kg or lb themselves (used by the Get started checklist). */
    val unitChosen: Flow<Boolean> = dataStore.data.map { it[WEIGHT_UNIT] != null }

    suspend fun setWeightUnit(unit: WeightUnit) {
        dataStore.edit { prefs -> prefs[WEIGHT_UNIT] = unit.name }
    }

    val profile: Flow<Profile> = dataStore.data.map { prefs ->
        Profile(
            name = prefs[NAME].orEmpty(),
            heightCm = prefs[HEIGHT_CM],
            birthYear = prefs[BIRTH_YEAR],
        )
    }

    suspend fun setProfile(profile: Profile) {
        dataStore.edit { prefs ->
            val name = profile.name.trim()
            if (name.isEmpty()) prefs.remove(NAME) else prefs[NAME] = name
            profile.heightCm?.let { prefs[HEIGHT_CM] = it } ?: prefs.remove(HEIGHT_CM)
            profile.birthYear?.let { prefs[BIRTH_YEAR] = it } ?: prefs.remove(BIRTH_YEAR)
        }
    }

    val checklistDismissed: Flow<Boolean> = dataStore.data.map { it[CHECKLIST_DISMISSED] ?: false }

    suspend fun dismissChecklist() {
        dataStore.edit { it[CHECKLIST_DISMISSED] = true }
    }

    private companion object {
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val NAME = stringPreferencesKey("profile_name")
        val HEIGHT_CM = doublePreferencesKey("profile_height_cm")
        val BIRTH_YEAR = intPreferencesKey("profile_birth_year")
        val CHECKLIST_DISMISSED = booleanPreferencesKey("home_checklist_dismissed")
    }
}
