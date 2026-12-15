package com.gymprogression.recorder

import android.app.Application
import com.gymprogression.recorder.data.settings.SettingsRepository
import com.gymprogression.recorder.data.settings.settingsDataStore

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
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(app.settingsDataStore)
    }
}
