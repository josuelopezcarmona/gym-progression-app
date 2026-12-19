package com.gymprogression.recorder.data.db

import com.gymprogression.recorder.data.model.Muscle
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the bundled exercise catalog file is complete and uses muscles the app knows. */
class CatalogAssetTest {

    private val catalog: JSONArray by lazy {
        JSONArray(File("src/main/assets/exercise_catalog.json").readText())
    }

    @Test
    fun catalogHasExercises() {
        assertTrue(catalog.length() > 500)
    }

    @Test
    fun everyExerciseHasAKnownMainMuscle() {
        for (i in 0 until catalog.length()) {
            val item = catalog.getJSONObject(i)
            val primary = item.getJSONArray("primary")
            assertTrue("${item.getString("name")} has no primary muscle", primary.length() > 0)
            for (field in listOf("primary", "secondary")) {
                val muscles = item.getJSONArray(field)
                for (j in 0 until muscles.length()) {
                    assertNotNull("Unknown muscle ${muscles.getString(j)}", Muscle.fromKey(muscles.getString(j)))
                }
            }
        }
    }

    @Test
    fun idsAndNamesAreUnique() {
        val ids = (0 until catalog.length()).map { catalog.getJSONObject(it).getString("id") }
        val names = (0 until catalog.length()).map { catalog.getJSONObject(it).getString("name").lowercase() }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun seedExercisesAllHaveMuscles() {
        SeedExercises.all.forEach {
            assertTrue("${it.name} has no primary muscle", it.primaryMuscles.isNotEmpty())
            assertEquals(it.primaryMuscles.first().group, it.muscleGroup)
        }
    }

    @Test
    fun everyExerciseIsClassifiedCompoundOrIsolation() {
        var compound = 0
        for (i in 0 until catalog.length()) {
            val item = catalog.getJSONObject(i)
            assertTrue("${item.getString("name")} has no classification", item.has("compound"))
            if (item.getBoolean("compound")) compound++
        }
        assertTrue(compound in 1 until catalog.length())
    }

    @Test
    fun seedClassificationMatchesCommonSense() {
        val byName = SeedExercises.all.associateBy { it.name }
        listOf("Bench Press", "Deadlift", "Back Squat", "Barbell Row", "Overhead Press").forEach {
            assertTrue("$it should be compound", byName.getValue(it).isCompound)
        }
        listOf("Barbell Curl", "Leg Extension", "Lateral Raise", "Chest Fly", "Tricep Pushdown").forEach {
            assertTrue("$it should be isolation", !byName.getValue(it).isCompound)
        }
    }
}
