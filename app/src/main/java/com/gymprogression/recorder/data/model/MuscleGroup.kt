package com.gymprogression.recorder.data.model

/**
 * The muscle groups a user picks from when logging. Overall strength is calculated from
 * [countsTowardOverallStrength] groups only (chest, back and legs).
 */
enum class MuscleGroup(val label: String, val countsTowardOverallStrength: Boolean) {
    CHEST("Chest", true),
    BACK("Back", true),
    LEGS("Legs", true),
    ARMS("Arms", false),
    OTHER("Other", false),
}
