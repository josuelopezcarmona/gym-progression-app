package com.gymprogression.recorder

import android.app.Application
import com.gymprogression.recorder.data.BodyWeightRepository
import com.gymprogression.recorder.data.ExerciseCatalog
import com.gymprogression.recorder.data.ExerciseRepository
import com.gymprogression.recorder.data.WorkoutRepository
import com.gymprogression.recorder.data.db.GymDatabase
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.settingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Application class. Holds the app-wide dependencies so screens can reach them.
 * This is a small manual container for now; it can be swapped for Hilt once the database lands.
 */
class GymApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    /** Lives as long as the app; used for one-off work such as seeding the database. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: GymDatabase by lazy { GymDatabase.build(app, appScope) }

    val exerciseRepository: ExerciseRepository by lazy {
        ExerciseRepository(database.exerciseDao())
    }

    val exerciseCatalog: ExerciseCatalog by lazy { ExerciseCatalog(app) }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(database.workoutDao(), database.exerciseDao())
    }

    val bodyWeightRepository: BodyWeightRepository by lazy {
        BodyWeightRepository(database.bodyWeightDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(app.settingsDataStore)
    }
}
