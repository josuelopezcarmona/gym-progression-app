package com.gymprogression.recorder.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymprogression.recorder.data.model.Movement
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

/**
 * Version 3 to 4: classifies every exercise as compound or isolation, from its name and muscles.
 * Users can change the classification later from the Progress tab.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN movement TEXT NOT NULL DEFAULT 'ISOLATION'")
        val rows = mutableListOf<Pair<Long, Movement>>()
        db.query("SELECT id, name, primary_muscles, secondary_muscles FROM exercises").use { cursor ->
            while (cursor.moveToNext()) {
                val movement = Movement.classify(
                    name = cursor.getString(1),
                    primary = Muscle.decode(cursor.getString(2)),
                    secondary = Muscle.decode(cursor.getString(3)),
                )
                rows += cursor.getLong(0) to movement
            }
        }
        rows.forEach { (id, movement) ->
            db.execSQL("UPDATE exercises SET movement = ? WHERE id = ?", arrayOf<Any>(movement.name, id))
        }
    }
}

/** Version 2 to 3: lets users remove exercises from their list while keeping past workouts. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN is_hidden INTEGER NOT NULL DEFAULT 0")
    }
}
