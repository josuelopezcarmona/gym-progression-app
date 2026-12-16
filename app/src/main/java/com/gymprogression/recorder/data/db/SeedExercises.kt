package com.gymprogression.recorder.data.db

import com.gymprogression.recorder.data.model.MuscleGroup

/** Built-in exercises added the first time the app opens. Users can add their own on top. */
object SeedExercises {
    val all: List<ExerciseEntity> = buildList {
        fun add(group: MuscleGroup, vararg names: String) =
            names.forEach { add(ExerciseEntity(name = it, muscleGroup = group)) }

        add(
            MuscleGroup.CHEST,
            "Bench Press", "Incline Bench Press", "Decline Bench Press",
            "Dumbbell Bench Press", "Incline Dumbbell Press", "Chest Fly",
            "Cable Crossover", "Push-Up", "Chest Dip", "Machine Chest Press",
        )
        add(
            MuscleGroup.BACK,
            "Deadlift", "Pull-Up", "Chin-Up", "Barbell Row", "Dumbbell Row",
            "Lat Pulldown", "Seated Cable Row", "T-Bar Row", "Face Pull", "Back Extension",
        )
        add(
            MuscleGroup.LEGS,
            "Back Squat", "Front Squat", "Leg Press", "Romanian Deadlift",
            "Bulgarian Split Squat", "Lunge", "Leg Extension", "Leg Curl",
            "Hip Thrust", "Standing Calf Raise",
        )
        add(
            MuscleGroup.OTHER,
            "Overhead Press", "Dumbbell Shoulder Press", "Lateral Raise",
            "Barbell Curl", "Dumbbell Curl", "Hammer Curl", "Tricep Pushdown",
            "Skull Crusher", "Plank", "Cable Crunch",
        )
    }
}
