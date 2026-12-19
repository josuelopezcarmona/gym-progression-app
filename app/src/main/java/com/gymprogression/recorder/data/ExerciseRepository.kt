package com.gymprogression.recorder.data

import com.gymprogression.recorder.data.db.ExerciseDao
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.model.CatalogExercise
import com.gymprogression.recorder.data.model.Movement
import com.gymprogression.recorder.data.model.Muscle
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.flow.Flow

/** Result of trying to add an exercise from the catalog. */
sealed interface AddExerciseResult {
    data class Added(val group: MuscleGroup) : AddExerciseResult
    /** It was removed before; it is back in the list with its past workouts. */
    data class Restored(val group: MuscleGroup) : AddExerciseResult
    data object AlreadyInList : AddExerciseResult
}

/** Result of trying to remove an exercise from the user's list. */
sealed interface DeleteExerciseResult {
    /** Removed completely (it had no logged workouts). */
    data object Deleted : DeleteExerciseResult
    /** Removed from the list; its past workouts are kept. */
    data object HiddenKeepingHistory : DeleteExerciseResult
    data object BuiltIn : DeleteExerciseResult
    data object NotInList : DeleteExerciseResult
}

class ExerciseRepository(private val dao: ExerciseDao) {

    fun observeByGroup(group: MuscleGroup): Flow<List<ExerciseEntity>> = dao.observeByGroup(group)

    /** Names currently in the user's list, used to mark catalog entries as added. */
    fun observeNames(): Flow<List<String>> = dao.observeNames()

    /**
     * Adds a catalog exercise to the user's list, filed under the group of its main muscle.
     * New exercises can only come from the catalog, so every exercise has known target muscles.
     * Adding one that was removed earlier brings it back with its history.
     */
    suspend fun addFromCatalog(exercise: CatalogExercise): AddExerciseResult {
        val existing = dao.getByName(exercise.name)
        if (existing != null) {
            if (!existing.isHidden) return AddExerciseResult.AlreadyInList
            dao.setHidden(existing.id, false)
            return AddExerciseResult.Restored(existing.muscleGroup)
        }
        val group = exercise.mainGroup
        dao.insert(
            ExerciseEntity(
                name = exercise.name,
                muscleGroup = group,
                isCustom = true,
                primaryMuscles = exercise.primary,
                secondaryMuscles = Muscle.byInvolvement(exercise.secondary),
                catalogId = exercise.id,
                movement = Movement.classify(exercise.name, exercise.primary, exercise.secondary),
            )
        )
        return AddExerciseResult.Added(group)
    }

    /** Marks an exercise as compound or isolation. */
    suspend fun setMovement(exerciseId: Long, movement: Movement) = dao.setMovement(exerciseId, movement)

    /** Removes a catalog exercise from the list, found by name (used when deselecting it). */
    suspend fun removeByName(name: String): DeleteExerciseResult {
        val existing = dao.getByName(name)?.takeIf { !it.isHidden } ?: return DeleteExerciseResult.NotInList
        return delete(existing)
    }

    /**
     * Removes an exercise the user added. If workouts were logged with it, it is only hidden so
     * that history and progress stay intact. Built-in exercises always stay.
     */
    suspend fun delete(exercise: ExerciseEntity): DeleteExerciseResult {
        if (!exercise.isCustom) return DeleteExerciseResult.BuiltIn
        return if (dao.countLogsFor(exercise.id) > 0) {
            dao.setHidden(exercise.id, true)
            DeleteExerciseResult.HiddenKeepingHistory
        } else {
            dao.delete(exercise)
            DeleteExerciseResult.Deleted
        }
    }
}
