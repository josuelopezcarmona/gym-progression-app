package com.gymprogression.recorder.data.model

import java.util.Locale

/** Parsing and formatting for the weight and reps text fields. */
object SetInput {
    const val MAX_WEIGHT = 2000.0
    const val MAX_REPS = 1000

    /** Accepts "60", "62.5" or "62,5". Returns null for anything that isn't a weight from 0 up. */
    fun parseWeight(text: String): Double? {
        val value = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it >= 0.0 && it <= MAX_WEIGHT && !it.isNaN() }
    }

    /** Accepts whole numbers from 1 up. */
    fun parseReps(text: String): Int? =
        text.trim().toIntOrNull()?.takeIf { it in 1..MAX_REPS }

    /** Formats a number for a text field without trailing zeros, e.g. 60.0 -> "60", 62.50 -> "62.5". */
    fun formatForInput(value: Double): String {
        val rounded = Math.round(value * 100) / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }
}
