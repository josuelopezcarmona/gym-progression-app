package com.gymprogression.recorder.data.db

import androidx.room.TypeConverter
import com.gymprogression.recorder.data.model.Movement
import com.gymprogression.recorder.data.model.Muscle
import com.gymprogression.recorder.data.model.MuscleGroup

class Converters {
    @TypeConverter
    fun muscleGroupToString(group: MuscleGroup): String = group.name

    @TypeConverter
    fun stringToMuscleGroup(value: String): MuscleGroup =
        MuscleGroup.entries.firstOrNull { it.name == value } ?: MuscleGroup.OTHER

    @TypeConverter
    fun movementToString(movement: Movement): String = movement.name

    @TypeConverter
    fun stringToMovement(value: String): Movement = Movement.fromName(value)

    @TypeConverter
    fun musclesToString(muscles: List<Muscle>): String = Muscle.encode(muscles)

    @TypeConverter
    fun stringToMuscles(value: String): List<Muscle> = Muscle.decode(value)
}
