package com.gymprogression.recorder.data.model

/**
 * An exercise from the bundled catalog. [primary] lists the main muscles with the main focus first;
 * [secondary] lists the supporting muscles.
 */
data class CatalogExercise(
    val id: String,
    val name: String,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val equipment: String,
    /**
     * True for compound movements: several muscle groups working across two or more joints at
     * once (squat, bench press, row). False for isolation movements (curl, leg extension).
     */
    val isCompound: Boolean = false,
) {
    /** The muscle the exercise mainly targets. */
    val mainMuscle: Muscle? get() = primary.firstOrNull() ?: secondary.firstOrNull()

    /** The group the exercise is filed under in the user's list. */
    val mainGroup: MuscleGroup get() = mainMuscle?.group ?: MuscleGroup.OTHER

    /**
     * The muscles used for categorising: the main focus muscle plus the next two most used.
     * Any further muscles are ignored, so a hack squat (quads; glutes, hamstrings, calves) counts
     * only as Legs.
     */
    val categoryMuscles: List<Muscle>
        get() = (primary + Muscle.byInvolvement(secondary.filterNot { it in primary }))
            .distinct()
            .take(CATEGORY_MUSCLES)

    companion object {
        const val CATEGORY_MUSCLES = 3
    }
}

/** Search and ranking for the Add Exercise view. Pure Kotlin so it can be unit tested. */
object CatalogSearch {

    /**
     * Returns the exercises that match [query] and, if given, [group], best matches first.
     *
     * An exercise matches a group when its main muscle or one of its next two most-used muscles
     * belongs to that group. Ranking:
     * 1. Exercises whose main focus muscle is in the group (push-ups rank high in Chest).
     * 2. Exercises whose second most-used muscle is in the group.
     * 3. Exercises whose third most-used muscle is in the group.
     * Within each tier, names that start with the search text come first, then A to Z.
     */
    fun search(catalog: List<CatalogExercise>, query: String, group: MuscleGroup?): List<CatalogExercise> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val prefix = query.trim().lowercase()

        return catalog
            .filter { exercise ->
                val name = exercise.name.lowercase()
                words.all { name.contains(it) }
            }
            .mapNotNull { exercise ->
                val tier = if (group == null) 0 else tierFor(exercise, group) ?: return@mapNotNull null
                exercise to tier
            }
            .sortedWith(
                compareBy<Pair<CatalogExercise, Int>> { it.second }
                    .thenBy { if (prefix.isNotEmpty() && it.first.name.lowercase().startsWith(prefix)) 0 else 1 }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first }
    }

    /** 0, 1 or 2 as described in [search], or null when the exercise doesn't count for the group. */
    fun tierFor(exercise: CatalogExercise, group: MuscleGroup): Int? =
        exercise.categoryMuscles.indexOfFirst { it.group == group }.takeIf { it >= 0 }
}
