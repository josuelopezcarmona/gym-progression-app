package com.gymprogression.recorder.data.db

import com.gymprogression.recorder.data.model.Muscle
import com.gymprogression.recorder.data.model.Muscle.ABDOMINALS
import com.gymprogression.recorder.data.model.Muscle.BICEPS
import com.gymprogression.recorder.data.model.Muscle.CALVES
import com.gymprogression.recorder.data.model.Muscle.CHEST
import com.gymprogression.recorder.data.model.Muscle.FOREARMS
import com.gymprogression.recorder.data.model.Muscle.GLUTES
import com.gymprogression.recorder.data.model.Muscle.HAMSTRINGS
import com.gymprogression.recorder.data.model.Muscle.LATS
import com.gymprogression.recorder.data.model.Muscle.LOWER_BACK
import com.gymprogression.recorder.data.model.Muscle.MIDDLE_BACK
import com.gymprogression.recorder.data.model.Muscle.QUADRICEPS
import com.gymprogression.recorder.data.model.Muscle.SHOULDERS
import com.gymprogression.recorder.data.model.Muscle.TRAPS
import com.gymprogression.recorder.data.model.Muscle.TRICEPS

/**
 * Built-in exercises added the first time the app opens. Each is filed under the group of its
 * main focus muscle (the first primary muscle).
 */
object SeedExercises {

    private fun ex(name: String, primary: List<Muscle>, secondary: List<Muscle> = emptyList()) =
        ExerciseEntity(
            name = name,
            muscleGroup = primary.first().group,
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            isCompound = name in compound,
        )

    /** Built-ins that are compound movements; the rest are isolation movements. */
    private val compound = setOf(
        "Bench Press", "Incline Bench Press", "Decline Bench Press", "Dumbbell Bench Press",
        "Incline Dumbbell Press", "Push-Up", "Chest Dip", "Machine Chest Press",
        "Deadlift", "Pull-Up", "Chin-Up", "Barbell Row", "Dumbbell Row", "Lat Pulldown",
        "Seated Cable Row", "T-Bar Row", "Face Pull",
        "Back Squat", "Front Squat", "Leg Press", "Romanian Deadlift", "Bulgarian Split Squat",
        "Lunge", "Hip Thrust",
        "Overhead Press", "Dumbbell Shoulder Press",
    )

    private val press = listOf(SHOULDERS, TRICEPS)

    val all: List<ExerciseEntity> = listOf(
        // Chest
        ex("Bench Press", listOf(CHEST), press),
        ex("Incline Bench Press", listOf(CHEST), press),
        ex("Decline Bench Press", listOf(CHEST), press),
        ex("Dumbbell Bench Press", listOf(CHEST), press),
        ex("Incline Dumbbell Press", listOf(CHEST), press),
        ex("Chest Fly", listOf(CHEST), listOf(SHOULDERS)),
        ex("Cable Crossover", listOf(CHEST), listOf(SHOULDERS)),
        ex("Push-Up", listOf(CHEST), press),
        ex("Chest Dip", listOf(CHEST), press),
        ex("Machine Chest Press", listOf(CHEST), press),
        // Back
        ex("Deadlift", listOf(LOWER_BACK), listOf(GLUTES, HAMSTRINGS, QUADRICEPS, TRAPS, FOREARMS)),
        ex("Pull-Up", listOf(LATS), listOf(BICEPS, MIDDLE_BACK)),
        ex("Chin-Up", listOf(LATS), listOf(BICEPS, MIDDLE_BACK)),
        ex("Barbell Row", listOf(MIDDLE_BACK), listOf(LATS, BICEPS, SHOULDERS)),
        ex("Dumbbell Row", listOf(MIDDLE_BACK), listOf(LATS, BICEPS)),
        ex("Lat Pulldown", listOf(LATS), listOf(BICEPS, MIDDLE_BACK)),
        ex("Seated Cable Row", listOf(MIDDLE_BACK), listOf(LATS, BICEPS)),
        ex("T-Bar Row", listOf(MIDDLE_BACK), listOf(LATS, BICEPS)),
        ex("Face Pull", listOf(SHOULDERS), listOf(TRAPS, MIDDLE_BACK)),
        ex("Back Extension", listOf(LOWER_BACK), listOf(GLUTES, HAMSTRINGS)),
        // Legs
        ex("Back Squat", listOf(QUADRICEPS), listOf(GLUTES, HAMSTRINGS, LOWER_BACK)),
        ex("Front Squat", listOf(QUADRICEPS), listOf(GLUTES, ABDOMINALS)),
        ex("Leg Press", listOf(QUADRICEPS), listOf(GLUTES, HAMSTRINGS)),
        ex("Romanian Deadlift", listOf(HAMSTRINGS), listOf(GLUTES, LOWER_BACK)),
        ex("Bulgarian Split Squat", listOf(QUADRICEPS), listOf(GLUTES, HAMSTRINGS)),
        ex("Lunge", listOf(QUADRICEPS), listOf(GLUTES, HAMSTRINGS)),
        ex("Leg Extension", listOf(QUADRICEPS)),
        ex("Leg Curl", listOf(HAMSTRINGS), listOf(CALVES)),
        ex("Hip Thrust", listOf(GLUTES), listOf(HAMSTRINGS)),
        ex("Standing Calf Raise", listOf(CALVES)),
        // Arms
        ex("Barbell Curl", listOf(BICEPS), listOf(FOREARMS)),
        ex("Dumbbell Curl", listOf(BICEPS), listOf(FOREARMS)),
        ex("Hammer Curl", listOf(BICEPS), listOf(FOREARMS)),
        ex("Tricep Pushdown", listOf(TRICEPS)),
        ex("Skull Crusher", listOf(TRICEPS)),
        // Other
        ex("Overhead Press", listOf(SHOULDERS), listOf(TRICEPS)),
        ex("Dumbbell Shoulder Press", listOf(SHOULDERS), listOf(TRICEPS)),
        ex("Lateral Raise", listOf(SHOULDERS)),
        ex("Plank", listOf(ABDOMINALS), listOf(SHOULDERS)),
        ex("Cable Crunch", listOf(ABDOMINALS)),
    )
}
