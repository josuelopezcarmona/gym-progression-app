package com.gymprogression.recorder.ui.theme

import androidx.compose.ui.graphics.Color
import com.gymprogression.recorder.data.model.MuscleGroup

val Navy = Color(0xFF1E3A5F)
val NavyLight = Color(0xFFA9C7F0)
val Ember = Color(0xFFE4572E)
val EmberLight = Color(0xFFFFB59E)

/**
 * One colour per muscle group, used by the workout calendar. Mid-tone hues that read on both
 * light and dark backgrounds; labels are always written next to them too.
 */
fun groupColor(group: MuscleGroup): Color = when (group) {
    MuscleGroup.CHEST -> Color(0xFFE4572E)
    MuscleGroup.BACK -> Color(0xFF3B82C4)
    MuscleGroup.LEGS -> Color(0xFF2E9E5B)
    MuscleGroup.ARMS -> Color(0xFFD99A1E)
    MuscleGroup.OTHER -> Color(0xFF8A5CC7)
}
