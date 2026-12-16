package com.gymprogression.recorder.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymprogression.recorder.data.model.Muscle

/**
 * Version 1 to 2: adds target muscles to exercises and the Arms group.
 * Existing workouts and custom exercises are kept. Built-in exercises get their muscles and,
 * where needed, move to the group of their main muscle (for example curls move to Arms).
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN primary_muscles TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE exercises ADD COLUMN secondary_muscles TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE exercises ADD COLUMN catalog_id TEXT")
        SeedExercises.all.forEach { seed ->
            db.execSQL(
                "UPDATE exercises SET muscle_group = ?, primary_muscles = ?, secondary_muscles = ? " +
                    "WHERE is_custom = 0 AND name = ?",
                arrayOf<Any>(
                    seed.muscleGroup.name,
                    Muscle.encode(seed.primaryMuscles),
                    Muscle.encode(seed.secondaryMuscles),
                    seed.name,
                ),
            )
        }
    }
}
