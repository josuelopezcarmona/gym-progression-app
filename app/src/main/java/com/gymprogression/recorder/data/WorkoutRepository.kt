package com.gymprogression.recorder.data

import com.gymprogression.recorder.data.db.ExerciseDao
import com.gymprogression.recorder.data.db.ExerciseEntity
import com.gymprogression.recorder.data.db.SetEntryEntity
import com.gymprogression.recorder.data.db.WorkoutDao
import com.gymprogression.recorder.data.db.WorkoutLogEntity
import com.gymprogression.recorder.data.db.WorkoutLogWithDetails
import com.gymprogression.recorder.data.model.LiftedSet
import kotlinx.coroutines.flow.Flow

/** Converts stored sets into the plain model used by the formulas. */
fun WorkoutLogWithDetails.liftedSets(): List<LiftedSet> =
    sets.sortedBy { it.setNumber }.map { LiftedSet(it.weightKg, it.reps) }

class WorkoutRepository(
    private val workoutDao: WorkoutDao,
    private val exerciseDao: ExerciseDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observeHistory(): Flow<List<WorkoutLogWithDetails>> = workoutDao.observeHistory()

    suspend fun getExercise(id: Long): ExerciseEntity? = exerciseDao.getById(id)

    suspend fun getLog(logId: Long): WorkoutLogWithDetails? = workoutDao.getLog(logId)

    /** The two most recent sessions of an exercise, newest first, skipping [excludeLogId]. */
    suspend fun recentFor(exerciseId: Long, excludeLogId: Long = 0, limit: Int = 2): List<WorkoutLogWithDetails> =
        workoutDao.getRecentForExercise(exerciseId, excludeLogId, limit)

    /**
     * Saves a workout. Pass [existingLogId] to update a saved one instead of creating a new one.
     * [sets] must already be in kilograms.
     */
    suspend fun save(
        exerciseId: Long,
        epochDay: Long,
        notes: String,
        sets: List<LiftedSet>,
        existingLogId: Long? = null,
    ) {
        require(sets.isNotEmpty()) { "A workout needs at least one set" }
        val entries = sets.map { SetEntryEntity(logId = 0, setNumber = 0, weightKg = it.weightKg, reps = it.reps) }
        val existing = existingLogId?.let { workoutDao.getLog(it)?.log }
        if (existing != null) {
            workoutDao.updateLogWithSets(existing.copy(epochDay = epochDay, notes = notes.trim()), entries)
        } else {
            workoutDao.insertLogWithSets(
                WorkoutLogEntity(
                    exerciseId = exerciseId,
                    epochDay = epochDay,
                    notes = notes.trim(),
                    createdAtMillis = clock(),
                ),
                entries,
            )
        }
    }

    suspend fun delete(logId: Long) = workoutDao.deleteLog(logId)
}
