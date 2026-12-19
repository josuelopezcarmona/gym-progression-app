package com.gymprogression.recorder.data

import android.content.Context
import com.gymprogression.recorder.data.model.CatalogExercise
import com.gymprogression.recorder.data.model.Muscle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * The list of exercises users can add, loaded once from assets/exercise_catalog.json.
 *
 * Source: Free Exercise DB (https://github.com/yuhonas/free-exercise-db), released into the
 * public domain. Only strength, powerlifting, olympic weightlifting, strongman and plyometric
 * exercises are included.
 */
class ExerciseCatalog(private val context: Context) {
    private val mutex = Mutex()
    private var cached: List<CatalogExercise>? = null

    suspend fun all(): List<CatalogExercise> = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) { load() }.also { cached = it }
    }

    private fun load(): List<CatalogExercise> {
        val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            CatalogExercise(
                id = item.getString("id"),
                name = item.getString("name"),
                primary = item.getJSONArray("primary").toMuscles(),
                secondary = Muscle.byInvolvement(item.getJSONArray("secondary").toMuscles()),
                equipment = item.optString("equipment"),
                isCompound = item.optBoolean("compound"),
            )
        }
    }

    private fun JSONArray.toMuscles(): List<Muscle> =
        List(length()) { getString(it) }.mapNotNull(Muscle::fromKey)

    private companion object {
        const val ASSET = "exercise_catalog.json"
    }
}
