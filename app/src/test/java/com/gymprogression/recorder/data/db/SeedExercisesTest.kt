package com.gymprogression.recorder.data.db

import com.gymprogression.recorder.data.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedExercisesTest {

    @Test
    fun namesAreUniqueIgnoringCase() {
        val names = SeedExercises.all.map { it.name.lowercase() }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun everyMuscleGroupHasExercises() {
        MuscleGroup.entries.forEach { group ->
            assertTrue("$group has no exercises", SeedExercises.all.any { it.muscleGroup == group })
        }
    }

    @Test
    fun seedExercisesAreBuiltIn() {
        assertFalse(SeedExercises.all.any { it.isCustom })
    }
}
