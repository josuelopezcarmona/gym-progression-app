package com.gymprogression.recorder.data.db

import androidx.room.TypeConverter
import com.gymprogression.recorder.data.model.MuscleGroup

class Converters {
    @TypeConverter
    fun muscleGroupToString(group: MuscleGroup): String = group.name

    @TypeConverter
    fun stringToMuscleGroup(value: String): MuscleGroup =
        MuscleGroup.entries.firstOrNull { it.name == value } ?: MuscleGroup.OTHER
}
