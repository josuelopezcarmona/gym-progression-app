package com.gymprogression.recorder.data

import com.gymprogression.recorder.data.db.ExerciseDao
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.model.CatalogExercise
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.flow.Flow

/** Result of trying to add an exercise from the catalog. */
sealed interface AddExerciseResult {
    data class Added(val group: MuscleGroup) : AddExerciseResult
    data object AlreadyInList : AddExerciseResult
}

/** Result of trying to delete an exercise. */
sealed interface DeleteExerciseResult {
    data object Deleted : DeleteExerciseResult
    data object BuiltIn : DeleteExerciseResult
    data class HasLogs(val count: Int) : DeleteExerciseResult
}

class ExerciseRepository(private val dao: ExerciseDao) {

    fun observeByGroup(group: MuscleGroup): Flow<List<ExerciseEntity>> = dao.observeByGroup(group)

    /** Names already in the user's list, used to mark catalog entries as added. */
    fun observeNames(): Flow<List<String>> = dao.observeNames()

    /**
     * Adds a catalog exercise to the user's list, filed under the group of its main muscle.
     * New exercises can only come from the catalog, so every exercise has known target muscles.
     */
    suspend fun addFromCatalog(exercise: CatalogExercise): AddExerciseResult {
        if (dao.countWithName(exercise.name) > 0) return AddExerciseResult.AlreadyInList
        val group = exercise.mainGroup
        dao.insert(
            ExerciseEntity(
                name = exercise.name,
                muscleGroup = group,
                isCustom = true,
                primaryMuscles = exercise.primary,
                secondaryMuscles = exercise.secondary,
                catalogId = exercise.id,
            )
        )
        return AddExerciseResult.Added(group)
    }

    /** Only exercises the user added, with no logged workouts, can be deleted, so history is never lost. */
    suspend fun delete(exercise: ExerciseEntity): DeleteExerciseResult {
        if (!exercise.isCustom) return DeleteExerciseResult.BuiltIn
        val logs = dao.countLogsFor(exercise.id)
        if (logs > 0) return DeleteExerciseResult.HasLogs(logs)
        dao.delete(exercise)
        return DeleteExerciseResult.Deleted
    }
}
