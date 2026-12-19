package com.gymprogression.recorder.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymprogression.recorder.data.model.Movement
import com.gymprogression.recorder.data.model.MuscleGroup
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE muscle_group = :group AND is_hidden = 0 ORDER BY name COLLATE NOCASE")
    fun observeByGroup(group: MuscleGroup): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT catalog_id FROM exercises WHERE catalog_id IS NOT NULL")
    fun observeCatalogIds(): Flow<List<String>>

    /** Names of exercises currently in the user's list (not hidden). */
    @Query("SELECT name FROM exercises WHERE is_hidden = 0")
    fun observeNames(): Flow<List<String>>

    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByName(name: String): ExerciseEntity?

    @Query("UPDATE exercises SET is_hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("UPDATE exercises SET movement = :movement WHERE id = :id")
    suspend fun setMovement(id: Long, movement: Movement)

    @Query("SELECT COUNT(*) FROM exercises WHERE name = :name COLLATE NOCASE")
    suspend fun countWithName(name: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Query("SELECT COUNT(*) FROM workout_logs WHERE exercise_id = :exerciseId")
    suspend fun countLogsFor(exerciseId: Long): Int

    @Delete
    suspend fun delete(exercise: ExerciseEntity)
}

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insertLog(log: WorkoutLogEntity): Long

    @Insert
    suspend fun insertSets(sets: List<SetEntryEntity>)

    /** Saves a log and all its sets in one transaction, numbering the sets from 1. */
    @Transaction
    suspend fun insertLogWithSets(log: WorkoutLogEntity, sets: List<SetEntryEntity>): Long {
        val logId = insertLog(log)
        insertSets(sets.mapIndexed { index, set -> set.copy(logId = logId, setNumber = index + 1) })
        return logId
    }

    @Update
    suspend fun updateLog(log: WorkoutLogEntity)

    @Query("DELETE FROM set_entries WHERE log_id = :logId")
    suspend fun deleteSetsForLog(logId: Long)

    /** Replaces an existing log's date, notes and sets in one transaction. */
    @Transaction
    suspend fun updateLogWithSets(log: WorkoutLogEntity, sets: List<SetEntryEntity>) {
        updateLog(log)
        deleteSetsForLog(log.id)
        insertSets(sets.mapIndexed { index, set -> set.copy(logId = log.id, setNumber = index + 1) })
    }

    @Transaction
    @Query("SELECT * FROM workout_logs WHERE id = :logId")
    suspend fun getLog(logId: Long): WorkoutLogWithDetails?

    /** The most recent logs for an exercise, newest first, optionally skipping the one being edited. */
    @Transaction
    @Query(
        "SELECT * FROM workout_logs WHERE exercise_id = :exerciseId AND id != :excludeLogId " +
            "ORDER BY epoch_day DESC, created_at DESC LIMIT :limit"
    )
    suspend fun getRecentForExercise(exerciseId: Long, excludeLogId: Long, limit: Int): List<WorkoutLogWithDetails>

    @Transaction
    @Query("SELECT * FROM workout_logs ORDER BY epoch_day DESC, created_at DESC")
    fun observeHistory(): Flow<List<WorkoutLogWithDetails>>

    @Transaction
    @Query("SELECT * FROM workout_logs WHERE exercise_id = :exerciseId ORDER BY epoch_day ASC")
    fun observeForExercise(exerciseId: Long): Flow<List<WorkoutLogWithDetails>>

    @Query("DELETE FROM workout_logs WHERE id = :logId")
    suspend fun deleteLog(logId: Long)
}

@Dao
interface BodyWeightDao {
    @Query("SELECT * FROM body_weights ORDER BY epoch_day ASC")
    fun observeAll(): Flow<List<BodyWeightEntity>>

    /** One entry per day: logging again on the same day replaces that day's value. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BodyWeightEntity)

    @Query("DELETE FROM body_weights WHERE epoch_day = :epochDay")
    suspend fun deleteDay(epochDay: Long)
}
