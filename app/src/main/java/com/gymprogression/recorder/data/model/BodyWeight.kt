package com.gymprogression.recorder.data.model

import kotlin.math.pow

/** One day's body weight, in kilograms. */
data class WeighIn(val epochDay: Long, val weightKg: Double)

/** A weigh-in with the change since the one before it (null for the first). */
data class WeighInWithChange(val weighIn: WeighIn, val changeKg: Double?)

object BodyWeightMath {
    const val MIN_KG = 20.0
    const val MAX_KG = 400.0

    fun isValidKg(kg: Double): Boolean = kg in MIN_KG..MAX_KG

    /** Weigh-ins newest first, each with its change from the previous day logged. */
    fun withChanges(entries: List<WeighIn>): List<WeighInWithChange> {
        val ascending = entries.sortedBy { it.epochDay }
        return ascending.mapIndexed { i, entry ->
            WeighInWithChange(entry, if (i == 0) null else entry.weightKg - ascending[i - 1].weightKg)
        }.reversed()
    }

    /** Body mass index: weight (kg) divided by height (m) squared. */
    fun bmi(weightKg: Double, heightCm: Double): Double? =
        if (heightCm <= 0.0) null else weightKg / (heightCm / 100.0).pow(2)

    /** Standard adult BMI categories. */
    fun bmiCategory(bmi: Double): String = when {
        bmi < 18.5 -> "Underweight"
        bmi < 25.0 -> "Healthy weight"
        bmi < 30.0 -> "Overweight"
        else -> "Obese"
    }
}
