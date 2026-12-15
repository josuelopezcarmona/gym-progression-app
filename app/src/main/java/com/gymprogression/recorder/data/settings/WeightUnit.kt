package com.gymprogression.recorder.data.settings

import java.util.Locale

/**
 * The unit weights are shown in. All weights are stored in kilograms internally,
 * so switching units never changes the user's saved history.
 */
enum class WeightUnit(val symbol: String) {
    KG("kg"),
    LB("lb");

    /** Converts a stored kilogram value into this unit for display. */
    fun fromKg(kg: Double): Double = when (this) {
        KG -> kg
        LB -> kg / KG_PER_LB
    }

    /** Converts a value the user typed in this unit into kilograms for storage. */
    fun toKg(value: Double): Double = when (this) {
        KG -> value
        LB -> value * KG_PER_LB
    }

    /** Formats a stored kilogram value for display, e.g. "100 kg" or "220.5 lb". */
    fun format(kg: Double): String {
        val value = fromKg(kg)
        val rounded = Math.round(value * 10) / 10.0
        val number = if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
        return "$number $symbol"
    }

    companion object {
        /** Exact definition of the international pound. */
        const val KG_PER_LB = 0.45359237
    }
}
