package com.gymprogression.recorder.data

import com.gymprogression.recorder.data.db.ExerciseDao
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.flow.Flow

/** Result of trying to add a custom exercise. */
sealed interface AddExerciseResult {
    data object Added : AddExerciseResult
    data object Blank : AddExerciseResult
    data object Duplicate : AddExerciseResult
}

/** Result of trying to delete an exercise. */
sealed interface DeleteExerciseResult {
    data object Deleted : DeleteExerciseResult
    data object BuiltIn : DeleteExerciseResult
    data class HasLogs(val count: Int) : DeleteExerciseResult
}

class ExerciseRepository(private val dao: ExerciseDao) {

    fun observeByGroup(group: MuscleGroup): Flow<List<ExerciseEntity>> = dao.observeByGroup(group)

    suspend fun addCustom(name: String, group: MuscleGroup): AddExerciseResult {
        val trimmed = name.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return AddExerciseResult.Blank
        if (dao.countWithName(trimmed) > 0) return AddExerciseResult.Duplicate
        dao.insert(ExerciseEntity(name = trimmed, muscleGroup = group, isCustom = true))
        return AddExerciseResult.Added
    }

    /** Only custom exercises with no logged workouts can be deleted, so history is never lost. */
    suspend fun delete(exercise: ExerciseEntity): DeleteExerciseResult {
        if (!exercise.isCustom) return DeleteExerciseResult.BuiltIn
        val logs = dao.countLogsFor(exercise.id)
        if (logs > 0) return DeleteExerciseResult.HasLogs(logs)
        dao.delete(exercise)
        return DeleteExerciseResult.Deleted
    }
}
