package com.gymprogression.recorder.data.model

/** One performed set. Weight is always in kilograms. */
data class LiftedSet(val weightKg: Double, val reps: Int)

/** Formulas used by the progress charts. Pure Kotlin so they are easy to test and reuse. */
object StrengthMath {

    /** Total volume: the sum of weight x reps over every set. This is the first chart view. */
    fun totalVolumeKg(sets: List<LiftedSet>): Double =
        sets.sumOf { it.weightKg * it.reps }

    /**
     * Estimated one-rep max using the Epley formula: weight x (1 + reps / 30).
     * A single rep returns the weight itself. Zero reps returns 0.
     */
    fun epleyOneRepMaxKg(set: LiftedSet): Double = when {
        set.reps <= 0 -> 0.0
        set.reps == 1 -> set.weightKg
        else -> set.weightKg * (1 + set.reps / 30.0)
    }

    /** The best estimated one-rep max across a day's sets. This is the second chart view. */
    fun bestEpleyOneRepMaxKg(sets: List<LiftedSet>): Double =
        sets.maxOfOrNull(::epleyOneRepMaxKg) ?: 0.0
}
