package com.gymprogression.recorder.data

import com.gymprogression.recorder.data.db.BodyWeightDao
import com.gymprogression.recorder.data.db.BodyWeightEntity
import com.gymprogression.recorder.data.model.WeighIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BodyWeightRepository(private val dao: BodyWeightDao) {

    /** All weigh-ins, oldest first. */
    fun observeAll(): Flow<List<WeighIn>> =
        dao.observeAll().map { list -> list.map { WeighIn(it.epochDay, it.weightKg) } }

    /** Saves a day's weight in kg. Logging the same day again replaces that day's value. */
    suspend fun save(epochDay: Long, weightKg: Double) {
        dao.upsert(BodyWeightEntity(epochDay = epochDay, weightKg = weightKg))
    }

    suspend fun delete(epochDay: Long) = dao.deleteDay(epochDay)
}
