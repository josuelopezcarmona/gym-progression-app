package com.gymprogression.recorder.data.model

import com.gymprogression.recorder.data.db.SeedExercises
import org.junit.Assert.assertEquals
import org.junit.Test

class MovementTest {

    private fun classify(name: String, primary: List<Muscle> = emptyList(), secondary: List<Muscle> = emptyList()) =
        Movement.classify(name, primary, secondary)

    @Test
    fun builtInExercisesAreClassified() {
        val compound = setOf(
            "Bench Press", "Incline Bench Press", "Decline Bench Press", "Dumbbell Bench Press",
            "Incline Dumbbell Press", "Push-Up", "Chest Dip", "Machine Chest Press", "Deadlift", "Pull-Up",
            "Chin-Up", "Barbell Row", "Dumbbell Row", "Lat Pulldown", "Seated Cable Row", "T-Bar Row", "Face Pull",
            "Back Squat", "Front Squat", "Leg Press", "Romanian Deadlift", "Bulgarian Split Squat", "Lunge",
            "Hip Thrust", "Overhead Press", "Dumbbell Shoulder Press",
        )
        SeedExercises.all.forEach { exercise ->
            val expected = if (exercise.name in compound) Movement.COMPOUND else Movement.ISOLATION
            assertEquals(exercise.name, expected, exercise.movement)
        }
    }

    @Test
    fun namesDecideFirst() {
        assertEquals(Movement.ISOLATION, classify("Leg Press Calf Raise"))
        assertEquals(Movement.ISOLATION, classify("Triceps Pressdown"))
        assertEquals(Movement.COMPOUND, classify("Close-Grip Barbell Bench Press"))
        assertEquals(Movement.COMPOUND, classify("Barbell Squats"))
        assertEquals(Movement.ISOLATION, classify("Dumbbell Flyes"))
    }

    @Test
    fun musclesDecideWhenTheNameDoesNot() {
        assertEquals(Movement.COMPOUND, classify("Sled Drag", listOf(Muscle.QUADRICEPS), listOf(Muscle.MIDDLE_BACK)))
        // Forearms and abs alone don't make it compound.
        assertEquals(Movement.ISOLATION, classify("Zottman Hold", listOf(Muscle.BICEPS), listOf(Muscle.FOREARMS)))
    }
}
