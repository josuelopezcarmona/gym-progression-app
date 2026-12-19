package com.gymprogression.recorder.data.db

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymprogression.recorder.data.model.Muscle
import org.json.JSONArray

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

/** Version 2 to 3: lets users remove exercises from their list while keeping past workouts. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN is_hidden INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Version 3 to 4: marks exercises as compound or isolation. Built-ins use [SeedExercises];
 * exercises added from the catalog use the catalog's classification.
 */
fun migration3To4(context: Context) = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN is_compound INTEGER NOT NULL DEFAULT 0")
        SeedExercises.all.filter { it.isCompound }.forEach { seed ->
            db.execSQL("UPDATE exercises SET is_compound = 1 WHERE catalog_id IS NULL AND name = ?", arrayOf<Any>(seed.name))
        }
        val catalog = JSONArray(context.assets.open("exercise_catalog.json").bufferedReader().use { it.readText() })
        for (i in 0 until catalog.length()) {
            val item = catalog.getJSONObject(i)
            if (item.optBoolean("compound")) {
                db.execSQL("UPDATE exercises SET is_compound = 1 WHERE catalog_id = ?", arrayOf<Any>(item.getString("id")))
            }
        }
    }
}
