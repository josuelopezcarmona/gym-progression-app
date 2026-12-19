package com.gymprogression.recorder.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.gymprogression.recorder.data.model.Movement
import com.gymprogression.recorder.data.model.Muscle
import com.gymprogression.recorder.data.model.MuscleGroup

/**
 * An exercise such as "Bench Press". Built-in exercises are seeded on first launch; users add more
 * from the bundled catalog. [primaryMuscles] has the main focus muscle first.
 */
@Entity(
    tableName = "exercises",
    indices = [Index(value = ["name"], unique = true)],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "muscle_group") val muscleGroup: MuscleGroup,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean = false,
    @ColumnInfo(name = "primary_muscles") val primaryMuscles: List<Muscle> = emptyList(),
    @ColumnInfo(name = "secondary_muscles") val secondaryMuscles: List<Muscle> = emptyList(),
    /** The catalog entry this was added from, or null for built-in exercises. */
    @ColumnInfo(name = "catalog_id") val catalogId: String? = null,
    /**
     * Removed from the user's list but kept so past workouts still show. Hidden exercises don't
     * appear on the Log tab; adding the same exercise again brings it back with its history.
     */
    @ColumnInfo(name = "is_hidden", defaultValue = "0") val isHidden: Boolean = false,
    /**
     * Compound or isolation. Only compound exercises get an estimated 1RM chart and count toward
     * the Overall Strength Index.
     */
    @ColumnInfo(name = "movement", defaultValue = "'ISOLATION'") val movement: Movement = Movement.ISOLATION,
)

/** One exercise performed on one day. Its sets live in [SetEntryEntity]. */
@Entity(
    tableName = "workout_logs",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("exercise_id"), Index("epoch_day")],
)
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "exercise_id") val exerciseId: Long,
    /** The date, as days since 1970-01-01 (java.time.LocalDate.toEpochDay()). */
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAtMillis: Long,
)

/** One set within a workout log. Each set has its own weight and reps. */
@Entity(
    tableName = "set_entries",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["log_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("log_id")],
)
data class SetEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "log_id") val logId: Long,
    @ColumnInfo(name = "set_number") val setNumber: Int,
    /** Always stored in kilograms; converted for display using the user's unit setting. */
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    val reps: Int,
)

/** A dated body weight entry, used for the weight gain/loss chart. */
@Entity(
    tableName = "body_weights",
    indices = [Index(value = ["epoch_day"], unique = true)],
)
data class BodyWeightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
)

/** A workout log together with its exercise and sets, for history and charts. */
data class WorkoutLogWithDetails(
    @Embedded val log: WorkoutLogEntity,
    @Relation(parentColumn = "exercise_id", entityColumn = "id")
    val exercise: ExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "log_id")
    val sets: List<SetEntryEntity>,
)
