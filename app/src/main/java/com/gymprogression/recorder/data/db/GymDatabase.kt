package com.gymprogression.recorder.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutLogEntity::class,
        SetEntryEntity::class,
        BodyWeightEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun bodyWeightDao(): BodyWeightDao

    companion object {
        /** Builds the database and seeds the built-in exercises when it is first created. */
        fun build(context: Context, scope: CoroutineScope): GymDatabase {
            lateinit var database: GymDatabase
            database = Room.databaseBuilder(context, GymDatabase::class.java, "gym-progression.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        scope.launch { database.exerciseDao().insertAll(SeedExercises.all) }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, migration3To4(context))
                .build()
            return database
        }
    }
}
