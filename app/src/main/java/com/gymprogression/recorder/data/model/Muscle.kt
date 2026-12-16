package com.gymprogression.recorder.data.model

/**
 * Individual muscles, using the same names as the bundled exercise catalog
 * (Free Exercise DB). Each muscle belongs to one [MuscleGroup].
 */
enum class Muscle(val key: String, val label: String, val group: MuscleGroup) {
    CHEST("chest", "Chest", MuscleGroup.CHEST),
    LATS("lats", "Lats", MuscleGroup.BACK),
    MIDDLE_BACK("middle back", "Middle back", MuscleGroup.BACK),
    LOWER_BACK("lower back", "Lower back", MuscleGroup.BACK),
    TRAPS("traps", "Traps", MuscleGroup.BACK),
    QUADRICEPS("quadriceps", "Quads", MuscleGroup.LEGS),
    HAMSTRINGS("hamstrings", "Hamstrings", MuscleGroup.LEGS),
    GLUTES("glutes", "Glutes", MuscleGroup.LEGS),
    CALVES("calves", "Calves", MuscleGroup.LEGS),
    ADDUCTORS("adductors", "Adductors", MuscleGroup.LEGS),
    ABDUCTORS("abductors", "Abductors", MuscleGroup.LEGS),
    BICEPS("biceps", "Biceps", MuscleGroup.ARMS),
    TRICEPS("triceps", "Triceps", MuscleGroup.ARMS),
    FOREARMS("forearms", "Forearms", MuscleGroup.ARMS),
    SHOULDERS("shoulders", "Shoulders", MuscleGroup.OTHER),
    ABDOMINALS("abdominals", "Abs", MuscleGroup.OTHER),
    NECK("neck", "Neck", MuscleGroup.OTHER),
    ;

    companion object {
        private val byKey = entries.associateBy { it.key }

        fun fromKey(key: String): Muscle? = byKey[key.trim().lowercase()]

        /** Stored form: comma-separated keys, e.g. "chest,shoulders". */
        fun encode(muscles: List<Muscle>): String = muscles.joinToString(",") { it.key }

        fun decode(value: String): List<Muscle> =
            value.split(',').mapNotNull { if (it.isBlank()) null else fromKey(it) }
    }
}
